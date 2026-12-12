package io.github.danielguillaumont.scout.family

import android.content.Context
import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseOptions
import com.google.firebase.messaging.FirebaseMessaging
import io.github.danielguillaumont.scout.BuildConfig
import io.github.danielguillaumont.scout.scan.await

/**
 * Firebase is used for one thing: delivering Pack alerts (push messages). It's set up by hand from
 * build settings instead of google-services.json, and push registration stays off (no contact with
 * Google at all) until the person uses Your Pack. Leaving the last pack turns it off again.
 */
object FirebaseSetup {
    val configured: Boolean
        get() = BuildConfig.FIREBASE_APP_ID.isNotBlank() && BuildConfig.FIREBASE_API_KEY.isNotBlank()

    @Synchronized
    fun init(context: Context): Boolean {
        if (!configured) return false
        if (FirebaseApp.getApps(context).isEmpty()) {
            val options = FirebaseOptions.Builder()
                .setApplicationId(BuildConfig.FIREBASE_APP_ID)
                .setApiKey(BuildConfig.FIREBASE_API_KEY)
                .setProjectId(BuildConfig.FIREBASE_PROJECT)
                .setGcmSenderId(BuildConfig.FIREBASE_SENDER_ID)
                .build()
            FirebaseApp.initializeApp(context.applicationContext, options)
        }
        return true
    }

    /** This phone's push token, registering with Firebase if needed. Null without a network. */
    suspend fun token(context: Context): String? {
        if (!init(context)) return null
        val fm = FirebaseMessaging.getInstance()
        fm.isAutoInitEnabled = true
        return runCatching { fm.token.await() }.getOrNull()
    }

    /** Stop receiving push messages: no pack, no reason to be registered. */
    suspend fun stop(context: Context) {
        if (!init(context)) return
        val fm = FirebaseMessaging.getInstance()
        fm.isAutoInitEnabled = false
        runCatching { fm.deleteToken().await() }
    }
}
