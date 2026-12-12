package io.github.danielguillaumont.scout.family

import android.content.Context
import io.github.danielguillaumont.scout.engine.Verdict
import io.github.danielguillaumont.scout.net.KennelClient
import io.github.danielguillaumont.scout.pack.Event
import io.github.danielguillaumont.scout.pack.Invite
import io.github.danielguillaumont.scout.pack.Member
import io.github.danielguillaumont.scout.pack.Outgoing
import io.github.danielguillaumont.scout.pack.Pack
import io.github.danielguillaumont.scout.pack.PackCrypto
import java.util.Base64
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/** What the Pack screen shows. */
data class PackUi(
    val loaded: Boolean = false,
    val myName: String = "",
    val members: List<Member> = emptyList(),
    val feed: List<FeedItem> = emptyList(),
) {
    val guardians: List<Member> get() = members.filter { it.kind == Member.Kind.GUARDIAN }
    val protected: List<Member> get() = members.filter { it.kind == Member.Kind.PROTECTED }
}

/** Why something didn't work, in words the screen can show. */
enum class PackProblem { NO_NETWORK, NOT_SCOUT_CODE, ALREADY_IN_PACK, PACK_FULL }

/**
 * Your Pack on this phone (F8 phase B). The protocol lives in the `pack` module; this class keeps
 * its state in [PackStore], sends through kennel and reacts to push messages.
 */
class PackManager(
    private val context: Context,
    private val kennel: KennelClient,
    private val store: PackStore = PackStore(context),
    private val now: () -> Long = System::currentTimeMillis,
) {
    /** False in builds without Firebase or the server (debug builds): the screen explains. */
    val available: Boolean get() = FirebaseSetup.configured && kennel.enabled

    private val mutex = Mutex()
    private var saved: SavedPack? = null
    private val _ui = MutableStateFlow(PackUi())
    val ui: StateFlow<PackUi> = _ui.asStateFlow()

    private suspend fun current(): SavedPack = saved ?: withContext(Dispatchers.IO) {
        store.load() ?: PackCrypto.newKeyPair().let {
            SavedPack(publicKey = b64(it.publicKey), privateKey = b64(it.privateKeyBytes())).also(store::save)
        }
    }.also { saved = it }

    private suspend fun commit(s: SavedPack) {
        withContext(Dispatchers.IO) { store.save(s) }
        saved = s
        _ui.value = PackUi(true, s.myName, s.state.members, s.feed)
    }

    private fun packOf(s: SavedPack) = Pack(PackCrypto.keyPairOf(unb64(s.publicKey), unb64(s.privateKey)))

    suspend fun load() = mutex.withLock {
        val s = current()
        _ui.value = PackUi(true, s.myName, s.state.members, s.feed)
    }

    suspend fun setMyName(name: String) = mutex.withLock { commit(current().copy(myName = name.trim().take(40))) }

    /** Watcher side: a fresh QR code. Null when the phone can't register for push messages. */
    suspend fun createInvite(): Invite? = mutex.withLock {
        val s = current()
        val token = FirebaseSetup.token(context) ?: return@withLock null
        val (state, invite) = packOf(s).createInvite(s.state, s.myName, token, now())
        commit(s.copy(state = state))
        invite
    }

    /** Protected side: read a scanned code. Null means it isn't a (current) Scout pack code. */
    fun readInvite(text: String): Invite? = Invite.decode(text, now())

    /** Protected side, after the person agreed on the consent screen. */
    suspend fun accept(invite: Invite): PackProblem? = mutex.withLock {
        val s = current()
        if (s.state.members.any { it.key == invite.key }) return@withLock PackProblem.ALREADY_IN_PACK
        if (s.state.members.size >= Pack.MAX_MEMBERS) return@withLock PackProblem.PACK_FULL
        val token = FirebaseSetup.token(context) ?: return@withLock PackProblem.NO_NETWORK
        val (state, hello) = runCatching { packOf(s).acceptInvite(s.state, invite, s.myName, token, now()) }
            .getOrElse { return@withLock PackProblem.NOT_SCOUT_CODE }
        // Only remember the guardian once the hello is on its way, so a failure can simply be retried.
        if (send(hello) != KennelClient.Relay.SENT) return@withLock PackProblem.NO_NETWORK
        commit(s.copy(state = state))
        null
    }

    /** Watcher side: the owner agreed to someone's request. */
    suspend fun approve(memberId: String): PackProblem? = mutex.withLock {
        val s = current()
        val (state, welcome) = packOf(s).approve(s.state, memberId, s.myName, now())
        if (send(welcome) != KennelClient.Relay.SENT) return@withLock PackProblem.NO_NETWORK
        commit(s.copy(state = state))
        null
    }

    /** Either side: leave or decline. Works offline too; the other phone is told if possible. */
    suspend fun leave(memberId: String) = mutex.withLock {
        val s = current()
        val (state, bye) = packOf(s).leave(s.state, memberId, now())
        commit(s.copy(state = state))
        send(bye)
        if (state.members.isEmpty()) FirebaseSetup.stop(context)
    }

    /**
     * A check found a likely scam on this phone: tell the guardians. Only the verdict, red-flag IDs
     * and where it was seen go out, sealed so only they can read it. Returns how many were told.
     */
    suspend fun onVerdict(verdict: Verdict, flagIds: List<String>, source: String): Int = mutex.withLock {
        if (!available || verdict != Verdict.LIKELY_SCAM) return@withLock 0
        val s = current()
        val outs = runCatching { packOf(s).alert(s.state, "SCAM", flagIds.filter { FLAG.matches(it) }, source, now()) }
            .getOrDefault(emptyList())
        if (outs.isEmpty()) return@withLock 0
        val sent = outs.count { send(it) == KennelClient.Relay.SENT }
        if (sent > 0) {
            val names = s.state.members.filter { it.kind == Member.Kind.GUARDIAN && it.status == Member.Status.ACTIVE }
                .joinToString(", ") { it.name }
            val item = FeedItem(names, "SCAM", flagIds.take(Pack.MAX_FLAGS), source, now(), sent = true)
            commit(s.copy(feed = (listOf(item) + s.feed).take(FEED_SIZE)))
        }
        sent
    }

    /** A push message arrived. Returns what happened, for the notification. */
    suspend fun onPush(box: String): Event? = mutex.withLock {
        val s = current()
        val bytes = runCatching { unb64(box) }.getOrNull() ?: return@withLock null
        val (state, event) = packOf(s).receive(s.state, bytes, now()) ?: return@withLock null
        val feed = if (event is Event.AlertReceived) {
            val a = event.alert
            (listOf(FeedItem(event.member.name, a.verdict, a.flags, a.source, a.at, sent = false)) + s.feed).take(FEED_SIZE)
        } else {
            s.feed
        }
        commit(s.copy(state = state, feed = feed))
        if (event is Event.Left && state.members.isEmpty()) FirebaseSetup.stop(context)
        event
    }

    /** Firebase gave this phone a new token: tell the pack so alerts keep arriving. */
    suspend fun onNewToken(token: String) = mutex.withLock {
        val s = current()
        if (s.state.members.isEmpty()) return@withLock
        runCatching { packOf(s).tokenChanged(s.state, token, now()) }.getOrDefault(emptyList()).forEach { send(it) }
    }

    private suspend fun send(out: Outgoing): KennelClient.Relay = kennel.relay(out.token, out.boxBase64())

    companion object {
        const val FEED_SIZE = 50
        private val FLAG = Regex("^P[RTYL]\\d{2}$")
        private fun b64(b: ByteArray) = Base64.getEncoder().encodeToString(b)
        private fun unb64(s: String) = Base64.getDecoder().decode(s)
    }
}
