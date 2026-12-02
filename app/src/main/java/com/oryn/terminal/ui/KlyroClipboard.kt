package com.oryn.terminal.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast

internal fun copyKlyroText(context: Context, label: String, text: String, success: String) {
    val copied = runCatching {
        context.getSystemService(ClipboardManager::class.java)?.let {
            it.setPrimaryClip(ClipData.newPlainText(label, text))
            true
        } ?: false
    }.getOrDefault(false)
    Toast.makeText(context, if (copied) success else "Clipboard unavailable", Toast.LENGTH_SHORT).show()
}
