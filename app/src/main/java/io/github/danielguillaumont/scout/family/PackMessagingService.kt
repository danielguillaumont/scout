package io.github.danielguillaumont.scout.family

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage
import io.github.danielguillaumont.scout.MainActivity
import io.github.danielguillaumont.scout.R
import io.github.danielguillaumont.scout.ScoutApp
import io.github.danielguillaumont.scout.engine.RedFlags
import io.github.danielguillaumont.scout.pack.Event
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeoutOrNull

/**
 * Receives Pack messages. Each one is a sealed box: only this phone can open it, and anything that
 * doesn't open, or isn't expected, is dropped without a trace.
 */
class PackMessagingService : FirebaseMessagingService() {
    override fun onMessageReceived(message: RemoteMessage) {
        val box = message.data["box"] ?: return
        val pack = (application as ScoutApp).pack
        // This runs on a background thread that Android gives about 10 seconds.
        val event = runBlocking { withTimeoutOrNull(8_000) { runCatching { pack.onPush(box) }.getOrNull() } } ?: return
        PackNotify.show(this, event)
    }

    override fun onNewToken(token: String) {
        val pack = (application as ScoutApp).pack
        runBlocking { withTimeoutOrNull(8_000) { runCatching { pack.onNewToken(token) } } }
    }
}

/** Pack notifications. They say who and why, never a message (there isn't one to show). */
object PackNotify {
    const val ACTION_OPEN = "io.github.danielguillaumont.scout.OPEN_PACK"
    private const val CHANNEL = "pack"

    fun show(context: Context, event: Event) {
        val (title, body) = when (event) {
            is Event.AlertReceived -> {
                val why = event.alert.flags.take(2).mapNotNull { id -> runCatching { RedFlags[id].title }.getOrNull() }
                    .joinToString(", ").ifEmpty { context.getString(R.string.watch_alert_no_flags) }
                context.getString(R.string.pack_alert_title, event.member.name) to
                    context.getString(R.string.pack_alert_body, why, event.alert.source)
            }
            is Event.JoinRequest ->
                context.getString(R.string.pack_join_title, event.member.name) to context.getString(R.string.pack_join_body)
            is Event.Joined ->
                context.getString(R.string.pack_joined_title, event.member.name) to context.getString(R.string.pack_joined_body)
            is Event.Left ->
                context.getString(R.string.pack_left_title, event.member.name) to context.getString(R.string.pack_left_body)
            Event.TokenUpdated -> return
        }
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(context, android.Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            return // The Pack screen still shows it.
        }
        val nm = context.getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(
            NotificationChannel(CHANNEL, context.getString(R.string.pack_channel), NotificationManager.IMPORTANCE_HIGH)
                .apply { description = context.getString(R.string.pack_channel_body) },
        )
        val open = Intent(context, MainActivity::class.java)
            .setAction(ACTION_OPEN)
            .addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        val tap = PendingIntent.getActivity(context, 7, open, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        val n = NotificationCompat.Builder(context, CHANNEL)
            .setSmallIcon(R.drawable.ic_stat_paw)
            .setColor(ContextCompat.getColor(context, R.color.watch_accent))
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setCategory(NotificationCompat.CATEGORY_MESSAGE)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(tap)
            .build()
        try {
            NotificationManagerCompat.from(context).notify((title + body).hashCode(), n)
        } catch (e: SecurityException) {
            // Permission taken back in between.
        }
    }
}
