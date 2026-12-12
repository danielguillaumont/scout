package io.github.danielguillaumont.scout.pack

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class PackTest {
    private val t0 = 1_800_000_000_000L
    private val priyaToken = "priya-token-" + "a".repeat(40)
    private val momToken = "mom-token-" + "b".repeat(40)

    /** Priya (guardian) and Mom (protected), fully paired. */
    private class Paired(
        val priya: Pack,
        val mom: Pack,
        var priyaState: PackState,
        var momState: PackState,
    )

    private fun pair(): Paired {
        val priya = Pack(PackCrypto.newKeyPair())
        val mom = Pack(PackCrypto.newKeyPair())
        val (ps1, invite) = priya.createInvite(PackState(), "Priya", priyaToken, t0)
        val scanned = assertNotNull(Invite.decode(invite.encode(), t0 + 1_000))
        assertEquals("Priya", scanned.name)

        val (ms1, hello) = mom.acceptInvite(PackState(), scanned, "Mom", momToken, t0 + 2_000)
        assertEquals(priyaToken, hello.token)
        assertEquals(Member.Status.WAITING, ms1.members.single().status)

        val (ps2, ask) = assertNotNull(priya.receive(ps1, hello.box, t0 + 3_000))
        val asking = assertIs<Event.JoinRequest>(ask).member
        assertEquals("Mom", asking.name)
        assertEquals(Member.Kind.PROTECTED, asking.kind)
        assertTrue(ps2.invites.isEmpty(), "invite is single use")

        val (ps3, welcome) = priya.approve(ps2, asking.id, "Priya", t0 + 4_000)
        assertEquals(momToken, welcome.token)
        val (ms2, joined) = assertNotNull(mom.receive(ms1, welcome.box, t0 + 5_000))
        assertIs<Event.Joined>(joined)
        assertEquals(Member.Status.ACTIVE, ms2.members.single().status)
        assertEquals(Member.Kind.GUARDIAN, ms2.members.single().kind)
        return Paired(priya, mom, ps3, ms2)
    }

    @Test
    fun `pairing needs both sides, then alerts arrive with flags and no message`() {
        val p = pair()
        val out = p.mom.alert(p.momState, "SCAM", listOf("PR01", "PY02"), "WhatsApp", t0 + 10_000).single()
        assertEquals(priyaToken, out.token)
        val (_, ev) = assertNotNull(p.priya.receive(p.priyaState, out.box, t0 + 11_000))
        val alert = assertIs<Event.AlertReceived>(ev).alert
        assertEquals("SCAM", alert.verdict)
        assertEquals(listOf("PR01", "PY02"), alert.flags)
        assertEquals("WhatsApp", alert.source)
        assertEquals("Mom", ev.member.name)
    }

    @Test
    fun `the box is opaque to the relay`() {
        val p = pair()
        val out = p.mom.alert(p.momState, "SCAM", listOf("PR01"), "WhatsApp", t0 + 10_000).single()
        val asText = String(out.box, Charsets.ISO_8859_1)
        assertFalse("PR01" in asText || "WhatsApp" in asText || "SCAM" in asText)
    }

    @Test
    fun `no alerts before the guardian agrees`() {
        val priya = Pack(PackCrypto.newKeyPair())
        val mom = Pack(PackCrypto.newKeyPair())
        val (ps1, invite) = priya.createInvite(PackState(), "Priya", priyaToken, t0)
        val (ms1, hello) = mom.acceptInvite(PackState(), invite, "Mom", momToken, t0)
        assertTrue(mom.alert(ms1, "SCAM", listOf("PR01"), "SMS", t0).isEmpty(), "mom waits for the welcome")
        val (ps2, _) = assertNotNull(priya.receive(ps1, hello.box, t0))
        // Even if Mom's phone sent one, an alert from someone still ASKING is dropped.
        val forged = Pack(PackCrypto.newKeyPair())
        val momAsGuardianView = ms1.copy(members = ms1.members.map { it.copy(status = Member.Status.ACTIVE) })
        val early = mom.alert(momAsGuardianView, "SCAM", listOf("PR01"), "SMS", t0).single()
        assertNull(priya.receive(ps2, early.box, t0 + 1))
        assertNull(forged.receive(PackState(), early.box, t0 + 1))
    }

    @Test
    fun `someone who only knows the public key and token can't send alerts`() {
        val p = pair()
        val guardianKey = p.momState.members.single().key
        val attacker = Pack(PackCrypto.newKeyPair())
        // The attacker invents a pair secret and seals a hello and an alert to Priya's key.
        val fakeMember =
            p.momState.members.single().copy(secret = java.util.Base64.getEncoder().encodeToString(PackCrypto.randomSecret()))
        val attackerState = PackState(members = listOf(fakeMember))
        val forged = attacker.alert(attackerState, "SCAM", listOf("PR01"), "SMS", t0 + 10_000).single()
        assertEquals(guardianKey, fakeMember.key)
        assertNull(p.priya.receive(p.priyaState, forged.box, t0 + 11_000))
    }

    @Test
    fun `a used or expired invite can't be used to join`() {
        val priya = Pack(PackCrypto.newKeyPair())
        val (ps1, invite) = priya.createInvite(PackState(), "Priya", priyaToken, t0)
        val (_, hello1) = Pack(PackCrypto.newKeyPair()).acceptInvite(PackState(), invite, "Mom", momToken, t0)
        val (ps2, _) = assertNotNull(priya.receive(ps1, hello1.box, t0))
        val (_, hello2) = Pack(PackCrypto.newKeyPair()).acceptInvite(PackState(), invite, "Stranger", momToken, t0)
        assertNull(priya.receive(ps2, hello2.box, t0), "second use of the same QR code")

        val (ps3, invite2) = priya.createInvite(PackState(), "Priya", priyaToken, t0)
        val (_, late) = Pack(PackCrypto.newKeyPair()).acceptInvite(PackState(), invite2, "Mom", momToken, t0)
        assertNull(priya.receive(ps3, late.box, t0 + Pack.INVITE_TTL_MS + 1), "QR code expired")
        assertNull(Invite.decode(invite2.encode(), t0 + Pack.INVITE_TTL_MS + 1))
    }

    @Test
    fun `a replayed alert is dropped`() {
        val p = pair()
        val out = p.mom.alert(p.momState, "CAREFUL", listOf("PT03"), "Messages", t0 + 10_000).single()
        val (s, _) = assertNotNull(p.priya.receive(p.priyaState, out.box, t0 + 11_000))
        assertNull(p.priya.receive(s, out.box, t0 + 12_000))
    }

    @Test
    fun `an old alert is dropped`() {
        val p = pair()
        val out = p.mom.alert(p.momState, "SCAM", listOf("PR01"), "SMS", t0 + 10_000).single()
        assertNull(p.priya.receive(p.priyaState, out.box, t0 + 10_000 + Pack.MAX_AGE_MS + 1))
    }

    @Test
    fun `a tampered box is dropped`() {
        val p = pair()
        val out = p.mom.alert(p.momState, "SCAM", listOf("PR01"), "SMS", t0 + 10_000).single()
        val bad = out.box.copyOf().also { it[it.size - 5] = (it[it.size - 5].toInt() xor 1).toByte() }
        assertNull(p.priya.receive(p.priyaState, bad, t0 + 11_000))
        assertNull(p.priya.receive(p.priyaState, ByteArray(10), t0 + 11_000))
        assertNull(p.priya.receive(p.priyaState, ByteArray(Pack.MAX_BOX + 1), t0 + 11_000))
    }

    @Test
    fun `either side can leave and the other phone is told`() {
        val p = pair()
        val momId = p.priyaState.members.single().id
        val (ps, bye) = p.priya.leave(p.priyaState, momId, t0 + 20_000)
        assertTrue(ps.members.isEmpty())
        val (ms, ev) = assertNotNull(p.mom.receive(p.momState, bye.box, t0 + 21_000))
        assertIs<Event.Left>(ev)
        assertTrue(ms.members.isEmpty())
        assertTrue(p.mom.alert(ms, "SCAM", listOf("PR01"), "SMS", t0 + 22_000).isEmpty())
    }

    @Test
    fun `the protected person can leave too`() {
        val p = pair()
        val (ms, bye) = p.mom.leave(p.momState, p.momState.members.single().id, t0 + 20_000)
        assertTrue(ms.members.isEmpty())
        val (ps, ev) = assertNotNull(p.priya.receive(p.priyaState, bye.box, t0 + 21_000))
        assertIs<Event.Left>(ev)
        assertTrue(ps.members.isEmpty())
    }

    @Test
    fun `a new push token reaches the other phone`() {
        val p = pair()
        val newToken = "priya-new-" + "c".repeat(40)
        val out = p.priya.tokenChanged(p.priyaState, newToken, t0 + 30_000).single()
        val (ms, ev) = assertNotNull(p.mom.receive(p.momState, out.box, t0 + 31_000))
        assertIs<Event.TokenUpdated>(ev)
        val next = p.mom.alert(ms, "SCAM", listOf("PR01"), "SMS", t0 + 32_000).single()
        assertEquals(newToken, next.token)
    }

    @Test
    fun `alerts only carry red-flag IDs and an app name`() {
        val p = pair()
        val tries =
            listOf(
                Triple("SCAM", listOf("Send me your PIN 4411"), "SMS"),
                Triple("SCAM", listOf("PR01"), "SMS: your account is locked, call 555"),
                Triple("LEGIT", listOf("PR01"), "SMS"),
            )
        for ((v, f, s) in tries) {
            assertTrue(runCatching { p.mom.alert(p.momState, v, f, s, t0) }.isFailure, "$v $f $s")
        }
    }

    @Test
    fun `invites reject junk`() {
        assertNull(Invite.decode("https://example.com", t0))
        assertNull(Invite.decode("SCOUTPACK1:not-base64!!", t0))
        val priya = Pack(PackCrypto.newKeyPair())
        val (_, invite) = priya.createInvite(PackState(), "Priya", priyaToken, t0)
        assertNull(Invite.decode(invite.copy(key = "AAAA").encode(), t0))
        assertNull(Invite.decode(invite.copy(expires = t0 + 365L * 24 * 3600 * 1000).encode(), t0), "too far in the future")
        assertNotNull(Invite.decode("  " + invite.encode() + "\n", t0))
    }

    @Test
    fun `keys survive being stored and loaded`() {
        val k = PackCrypto.newKeyPair()
        val again = PackCrypto.keyPairOf(k.publicKey, k.privateKeyBytes())
        val secret = PackCrypto.randomSecret()
        val box = PackCrypto.seal(k.publicKey, secret, "hi".toByteArray())
        assertEquals("hi", String(assertNotNull(PackCrypto.open(again, secret, box))))
        assertNull(PackCrypto.open(again, PackCrypto.randomSecret(), box))
    }

    @Test
    fun `state round-trips through JSON`() {
        val p = pair()
        val json = kotlinx.serialization.json.Json
        val back = json.decodeFromString(PackState.serializer(), json.encodeToString(PackState.serializer(), p.priyaState))
        assertEquals(p.priyaState, back)
    }
}
