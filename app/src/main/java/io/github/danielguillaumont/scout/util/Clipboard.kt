package io.github.danielguillaumont.scout.util

import android.content.ClipboardManager
import android.content.Context

object Clipboard {
    /** Reads plain text from the clipboard. Only ever called after the user taps "Paste". */
    fun read(context: Context): String? {
        val cm = context.getSystemService(ClipboardManager::class.java) ?: return null
        val clip = cm.primaryClip ?: return null
        if (clip.itemCount == 0) return null
        return clip.getItemAt(0).coerceToText(context)?.toString()?.takeIf { it.isNotBlank() }
    }
}
