package io.github.danielguillaumont.scout.pack

import java.util.Base64
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/**
 * Your Pack: pairing and end-to-end encrypted alerts between family phones.
 *
 * Two kinds of member, seen from this phone:
 * - a [Member.Kind.GUARDIAN] gets an alert when Scout sees a likely scam on this phone,
 * - a [Member.Kind.PROTECTED] person is someone whose alerts this phone gets.
 *
 * Pairing, both sides agreeing:
 * 1. The guardian's phone shows a QR code ([Invite]): its public key, its push token, a one-time
 *    secret and a name. It expires after [INVITE_TTL_MS].
 * 2. The protected person scans it, reads what will be shared, and agrees. Their phone sends a
 *    [Message.Hello] sealed with the invite secret, carrying a fresh pair secret.
 * 3. The guardian sees "Mom wants to add you to her pack" and agrees ([approve]). Their phone
 *    sends a [Message.Welcome]. Only then do alerts flow.
 *
 * Alerts carry the verdict, red-flag IDs (like "PR01") and the app name. Never the message: there's
 * no field for it. The relay (kennel) only ever sees a push token and ciphertext.
 * Either side can [leave] at any time, and the other phone is told.
 *
 * Everything here is pure: functions take a [PackState] and return a new one plus what to send.
 */
@Serializable
data class PackState(
    val members: List<Member> = emptyList(),
    val invites: List<OpenInvite> = emptyList(),
    /** Recent message IDs, so a captured box can't be replayed. */
    val seen: List<String> = emptyList(),
)

@Serializable
data class Member(
    val id: String,
    val kind: Kind,
    val name: String,
    val key: String,
    val token: String,
    val secret: String,
    val status: Status,
    val since: Long,
) {
    enum class Kind { GUARDIAN, PROTECTED }

    enum class Status {
        /** We agreed and sent our hello; waiting for the guardian to agree. */
        WAITING,

        /** Someone asked to join; waiting for this phone's owner to agree. */
        ASKING,
        ACTIVE,
    }
}

/** An invite this phone showed as a QR code and hasn't been used yet. */
@Serializable
data class OpenInvite(val secret: String, val expires: Long)

/** What the QR code holds. */
@Serializable
data class Invite(
    val v: Int = 1,
    val key: String,
    val token: String,
    val secret: String,
    val name: String,
    val expires: Long,
) {
    fun encode(): String = PREFIX + b64url.encodeToString(json.encodeToString(serializer(), this).toByteArray())

    companion object {
        const val PREFIX = "SCOUTPACK1:"

        /** Null for anything that isn't a valid, unexpired Scout invite. */
        fun decode(
            text: String,
            now: Long,
        ): Invite? {
            val t = text.trim()
            if (!t.startsWith(PREFIX) || t.length > 2_000) return null
            val invite =
                runCatching {
                    json.decodeFromString(serializer(), String(b64urlDec.decode(t.removePrefix(PREFIX))))
                }.getOrNull() ?: return null
            val ok =
                invite.v == 1 &&
                    keyOk(invite.key) &&
                    tokenOk(invite.token) &&
                    secretOk(invite.secret) &&
                    nameOk(invite.name) &&
                    now < invite.expires &&
                    invite.expires - now <= Pack.INVITE_TTL_MS
            return if (ok) invite else null
        }
    }
}

@Serializable
data class Alert(
    /** "SCAM" or "CAREFUL". */
    val verdict: String,
    /** Red-flag IDs, like "PR01". */
    val flags: List<String>,
    /** Where it was seen: an app name like "WhatsApp", or "Scout" for a manual check. */
    val source: String,
    val at: Long,
)

/** What a phone sends: the recipient's push token and a sealed box. The relay sees only this. */
class Outgoing(val token: String, val box: ByteArray) {
    fun boxBase64(): String = b64.encodeToString(box)
}

sealed interface Event {
    data class JoinRequest(val member: Member) : Event

    data class Joined(val member: Member) : Event

    data class AlertReceived(val member: Member, val alert: Alert) : Event

    data class Left(val member: Member) : Event

    data object TokenUpdated : Event
}

@Serializable
internal sealed class Message {
    abstract val id: String
    abstract val at: Long

    @Serializable
    @SerialName("hello")
    data class Hello(
        override val id: String,
        override val at: Long,
        val secret: String,
        val key: String,
        val token: String,
        val name: String,
    ) : Message()

    @Serializable
    @SerialName("welcome")
    data class Welcome(override val id: String, override val at: Long, val name: String) : Message()

    @Serializable
    @SerialName("alert")
    data class AlertMsg(
        override val id: String,
        override val at: Long,
        val verdict: String,
        val flags: List<String>,
        val source: String,
    ) : Message()

    @Serializable
    @SerialName("token")
    data class Token(override val id: String, override val at: Long, val token: String) : Message()

    @Serializable
    @SerialName("leave")
    data class Leave(override val id: String, override val at: Long) : Message()
}

class Pack(private val me: PackCrypto.KeyPair) {
    val publicKey: String get() = b64.encodeToString(me.publicKey)

    /** Guardian side: a fresh invite to show as a QR code. */
    fun createInvite(
        state: PackState,
        myName: String,
        myToken: String,
        now: Long,
    ): Pair<PackState, Invite> {
        require(nameOk(myName.trim())) { "name" }
        require(tokenOk(myToken)) { "token" }
        val secret = b64.encodeToString(PackCrypto.randomSecret())
        val expires = now + INVITE_TTL_MS
        val invite = Invite(key = publicKey, token = myToken, secret = secret, name = myName.trim(), expires = expires)
        val open = state.invites.filter { it.expires > now }.takeLast(MAX_OPEN_INVITES - 1) + OpenInvite(secret, expires)
        return state.copy(invites = open) to invite
    }

    /** Protected side, after the person agreed on the consent screen. */
    fun acceptInvite(
        state: PackState,
        invite: Invite,
        myName: String,
        myToken: String,
        now: Long,
    ): Pair<PackState, Outgoing> {
        require(nameOk(myName.trim())) { "name" }
        require(tokenOk(myToken)) { "token" }
        require(now < invite.expires) { "expired" }
        require(state.members.size < MAX_MEMBERS) { "pack is full" }
        require(state.members.none { it.key == invite.key }) { "already in your pack" }
        val pairSecret = b64.encodeToString(PackCrypto.randomSecret())
        val member =
            Member(
                id = newId(),
                kind = Member.Kind.GUARDIAN,
                name = invite.name,
                key = invite.key,
                token = invite.token,
                secret = pairSecret,
                status = Member.Status.WAITING,
                since = now,
            )
        val hello = Message.Hello(newId(), now, pairSecret, publicKey, myToken, myName.trim())
        val box = PackCrypto.seal(unb64(invite.key), unb64(invite.secret), encode(hello))
        return state.copy(members = state.members + member) to Outgoing(invite.token, box)
    }

    /** Guardian side: the owner agreed to someone's request to join. */
    fun approve(
        state: PackState,
        memberId: String,
        myName: String,
        now: Long,
    ): Pair<PackState, Outgoing> {
        val m = state.members.single { it.id == memberId && it.status == Member.Status.ASKING }
        val active = m.copy(status = Member.Status.ACTIVE, since = now)
        return state.copy(members = state.members.map { if (it.id == memberId) active else it }) to
            send(m, Message.Welcome(newId(), now, myName.trim()))
    }

    /** Either side: leave, or decline a request. The other phone is told. */
    fun leave(
        state: PackState,
        memberId: String,
        now: Long,
    ): Pair<PackState, Outgoing> {
        val m = state.members.single { it.id == memberId }
        return state.copy(members = state.members.filterNot { it.id == memberId }) to send(m, Message.Leave(newId(), now))
    }

    /** Protected side: tell every active guardian. Returns nothing to send if there's no one. */
    fun alert(
        state: PackState,
        verdict: String,
        flags: List<String>,
        source: String,
        now: Long,
    ): List<Outgoing> {
        val msg = Message.AlertMsg(newId(), now, verdict, flags.distinct().take(MAX_FLAGS), source.take(MAX_SOURCE))
        require(alertOk(msg)) { "bad alert" }
        return state.members
            .filter { it.kind == Member.Kind.GUARDIAN && it.status == Member.Status.ACTIVE }
            .map { send(it, msg) }
    }

    /** This phone's push token changed: tell everyone so alerts keep arriving. */
    fun tokenChanged(
        state: PackState,
        newToken: String,
        now: Long,
    ): List<Outgoing> {
        require(tokenOk(newToken)) { "token" }
        val msg = Message.Token(newId(), now, newToken)
        return state.members.filter { it.status != Member.Status.ASKING }.map { send(it, msg) }
    }

    /** A box arrived through the relay. Anything invalid, replayed or unexpected is dropped (null). */
    fun receive(
        state: PackState,
        box: ByteArray,
        now: Long,
    ): Pair<PackState, Event>? {
        if (box.size > MAX_BOX) return null
        // Boxes carry no sender ID (so the relay can't link them): try each pair secret in turn.
        for (m in state.members) {
            val plain = PackCrypto.open(me, unb64(m.secret), box) ?: continue
            val msg = decode(plain) ?: return null
            if (!fresh(state, msg, now)) return null
            val s = state.copy(seen = (state.seen + msg.id).takeLast(MAX_SEEN))
            return fromMember(s, m, msg, now)
        }
        for (inv in state.invites) {
            if (inv.expires <= now) continue
            val plain = PackCrypto.open(me, unb64(inv.secret), box) ?: continue
            val hello = decode(plain) as? Message.Hello ?: return null
            if (!fresh(state, hello, now) || !helloOk(hello)) return null
            if (state.members.size >= MAX_MEMBERS || state.members.any { it.key == hello.key }) return null
            val member =
                Member(
                    id = newId(),
                    kind = Member.Kind.PROTECTED,
                    name = hello.name,
                    key = hello.key,
                    token = hello.token,
                    secret = hello.secret,
                    status = Member.Status.ASKING,
                    since = now,
                )
            // One use per invite: a photo of the QR code can't be used to join later.
            val s =
                state.copy(
                    members = state.members + member,
                    invites = state.invites.filterNot { it.secret == inv.secret },
                    seen = (state.seen + hello.id).takeLast(MAX_SEEN),
                )
            return s to Event.JoinRequest(member)
        }
        return null
    }

    private fun fromMember(
        state: PackState,
        m: Member,
        msg: Message,
        now: Long,
    ): Pair<PackState, Event>? {
        fun replace(n: Member) = state.copy(members = state.members.map { if (it.id == m.id) n else it })
        return when (msg) {
            is Message.Welcome ->
                if (m.kind == Member.Kind.GUARDIAN && m.status == Member.Status.WAITING) {
                    val n = m.copy(status = Member.Status.ACTIVE, since = now)
                    replace(n) to Event.Joined(n)
                } else {
                    null
                }
            is Message.AlertMsg ->
                if (m.kind == Member.Kind.PROTECTED && m.status == Member.Status.ACTIVE && alertOk(msg)) {
                    state to Event.AlertReceived(m, Alert(msg.verdict, msg.flags, msg.source, msg.at))
                } else {
                    null
                }
            is Message.Token -> if (tokenOk(msg.token)) replace(m.copy(token = msg.token)) to Event.TokenUpdated else null
            is Message.Leave -> state.copy(members = state.members.filterNot { it.id == m.id }) to Event.Left(m)
            is Message.Hello -> null
        }
    }

    private fun send(
        m: Member,
        msg: Message,
    ): Outgoing = Outgoing(m.token, PackCrypto.seal(unb64(m.key), unb64(m.secret), encode(msg)))

    private fun fresh(
        state: PackState,
        msg: Message,
        now: Long,
    ): Boolean = msg.id !in state.seen && msg.at > now - MAX_AGE_MS && msg.at < now + MAX_SKEW_MS

    private fun encode(msg: Message): ByteArray = json.encodeToString(Message.serializer(), msg).toByteArray()

    private fun decode(bytes: ByteArray): Message? = runCatching { json.decodeFromString(Message.serializer(), String(bytes)) }.getOrNull()

    private fun newId(): String = b64url.encodeToString(PackCrypto.randomSecret().copyOf(16))

    companion object {
        const val INVITE_TTL_MS = 10 * 60 * 1000L
        const val MAX_MEMBERS = 10
        const val MAX_OPEN_INVITES = 3
        const val MAX_FLAGS = 12
        const val MAX_SOURCE = 30
        const val MAX_SEEN = 500
        const val MAX_BOX = 3_000

        /** Alerts older than this are dropped (push can hold a message for up to 4 weeks). */
        const val MAX_AGE_MS = 3L * 24 * 60 * 60 * 1000
        const val MAX_SKEW_MS = 10L * 60 * 1000
    }
}

private val json = Json { ignoreUnknownKeys = false }
private val b64: Base64.Encoder = Base64.getEncoder()
private val b64url: Base64.Encoder = Base64.getUrlEncoder().withoutPadding()
private val b64urlDec: Base64.Decoder = Base64.getUrlDecoder()

private fun unb64(s: String): ByteArray = Base64.getDecoder().decode(s)

private val FLAG = Regex("^P[RTYL]\\d{2}$")
private val SOURCE = Regex("^[\\p{L}\\p{N} .'&()-]{1,30}$")
private val TOKEN = Regex("^[A-Za-z0-9_:\\-]{20,400}$")

internal fun nameOk(name: String): Boolean = name.isNotBlank() && name.length <= 40 && name.none { it.isISOControl() }

internal fun tokenOk(token: String): Boolean = TOKEN.matches(token)

internal fun keyOk(key: String): Boolean = runCatching { Base64.getDecoder().decode(key).size == PackCrypto.KEY_SIZE }.getOrDefault(false)

internal fun secretOk(secret: String): Boolean = runCatching { Base64.getDecoder().decode(secret).size == PackCrypto.SECRET_SIZE }.getOrDefault(false)

private fun helloOk(h: Message.Hello): Boolean = keyOk(h.key) && tokenOk(h.token) && secretOk(h.secret) && nameOk(h.name)

private fun alertOk(a: Message.AlertMsg): Boolean =
    (a.verdict == "SCAM" || a.verdict == "CAREFUL") &&
        a.flags.size <= Pack.MAX_FLAGS &&
        a.flags.all { FLAG.matches(it) } &&
        SOURCE.matches(a.source)
