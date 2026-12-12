package io.github.danielguillaumont.scout.watch

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import io.github.danielguillaumont.scout.MainActivity
import io.github.danielguillaumont.scout.R
import io.github.danielguillaumont.scout.ScoutApp
import io.github.danielguillaumont.scout.engine.Verdict
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/**
 * On Watch (F10). Android hands Scout the notifications it is allowed to see; Scout checks the
 * ones from apps the user ticked, on the phone, and growls if one looks like a scam.
 * Nothing is sent anywhere and nothing is saved unless the user taps the alert.
 * Deliberately avoids the SMS permissions and AccessibilityService, which Play restricts.
 */
class WatchService : NotificationListenerService() {
    // A notification Scout can't read must never crash it in the background: skip it and move on.
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default + CoroutineExceptionHandler { _, _ -> })

    override fun onNotificationPosted(sbn: StatusBarNotification) {
        val app = application as ScoutApp
        scope.launch {
            val prefs = app.settings.settings.first().watch
            if (prefs.apps.isEmpty() || sbn.packageName !in prefs.apps) return@launch
            val posted = read(sbn) ?: return@launch
            app.watcher.consider(posted, prefs)?.let {
                WatchAlerts.post(this@WatchService, it)
                // Your Pack: the guardians hear about it too (verdict and red flags only).
                app.pack.onVerdict(it.verdict, it.flagIds, it.appLabel)
            }
        }
    }

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }

    /** The newest message in the notification, and who sent it. */
    private fun read(sbn: StatusBarNotification): Posted? {
        val n = sbn.notification ?: return null
        val messaging = NotificationCompat.MessagingStyle.extractMessagingStyleFromNotification(n)
        val last = messaging?.messages?.lastOrNull()
        val extras = n.extras
        val text = last?.text?.toString()
            ?: extras.getCharSequence(Notification.EXTRA_BIG_TEXT)?.toString()
            ?: extras.getCharSequence(Notification.EXTRA_TEXT)?.toString()
            ?: return null
        val sender = last?.person?.name?.toString() ?: extras.getCharSequence(Notification.EXTRA_TITLE)?.toString()
        return Posted(
            pkg = sbn.packageName,
            sender = sender,
            text = text,
            ongoing = sbn.isOngoing,
            groupSummary = n.flags and Notification.FLAG_GROUP_SUMMARY != 0,
        )
    }

    companion object {
        fun component(context: Context) = ComponentName(context, WatchService::class.java)

        /** True once the user has given Scout notification access in system settings. */
        fun hasAccess(context: Context): Boolean = context.packageName in NotificationManagerCompat.getEnabledListenerPackages(context)
    }
}

/** Posts Scout's growl. The alert shows who and why, never the message itself. */
object WatchAlerts {
    const val ACTION_OPEN = "io.github.danielguillaumont.scout.WATCH_ALERT"
    const val EXTRA_TEXT = "watch_text"
    private const val CHANNEL = "watch"
    private const val CHANNEL_QUIET = "watch_quiet"

    fun canPost(context: Context): Boolean = Build.VERSION.SDK_INT < 33 ||
        ContextCompat.checkSelfPermission(context, android.Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED

    fun post(context: Context, alert: Alert) {
        if (!canPost(context)) return
        ensureChannels(context)
        val open = Intent(context, MainActivity::class.java)
            .setAction(ACTION_OPEN)
            .putExtra(EXTRA_TEXT, alert.text)
            .addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        val id = alert.text.hashCode()
        val tap = PendingIntent.getActivity(context, id, open, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)

        val title = context.getString(
            if (alert.verdict == Verdict.LIKELY_SCAM) R.string.watch_alert_title else R.string.watch_alert_title_careful,
            alert.appLabel,
        )
        val why = alert.flagTitles.joinToString(", ").ifEmpty { context.getString(R.string.watch_alert_no_flags) }
        val body = if (alert.sender != null) {
            context.getString(R.string.watch_alert_body_from, alert.sender, why)
        } else {
            context.getString(R.string.watch_alert_body, why)
        }
        val notification = NotificationCompat.Builder(context, if (alert.silent) CHANNEL_QUIET else CHANNEL)
            .setSmallIcon(R.drawable.ic_stat_paw)
            .setColor(ContextCompat.getColor(context, R.color.watch_accent))
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setCategory(NotificationCompat.CATEGORY_MESSAGE)
            .setPriority(if (alert.silent) NotificationCompat.PRIORITY_LOW else NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(tap)
            .build()
        try {
            NotificationManagerCompat.from(context).notify(id, notification)
        } catch (e: SecurityException) {
            // The user took back the alert permission between the check and now.
        }
    }

    private fun ensureChannels(context: Context) {
        if (Build.VERSION.SDK_INT < 26) return
        val nm = context.getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(
            NotificationChannel(CHANNEL, context.getString(R.string.watch_channel), NotificationManager.IMPORTANCE_HIGH)
                .apply { description = context.getString(R.string.watch_channel_body) },
        )
        nm.createNotificationChannel(
            NotificationChannel(CHANNEL_QUIET, context.getString(R.string.watch_channel_quiet), NotificationManager.IMPORTANCE_LOW),
        )
    }
}
