package com.kigtts.next

import android.app.Activity
import android.content.ClipData
import android.content.Intent
import android.net.Uri
import android.nfc.NdefMessage
import android.nfc.NfcAdapter
import android.os.BadParcelableException
import android.os.Bundle
import androidx.core.content.IntentCompat

/** Hands off external opens without leaving a KIGTTS screen on the caller's task. */
class ExternalOpenActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        try {
            if (!isExternalOpen(intent)) return
            val forward = Intent(this, MainActivity::class.java)
                .setAction(intent.action)
                .setDataAndType(intent.data, intent.type)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
            when (intent.action) {
                Intent.ACTION_SEND -> {
                    val stream = IntentCompat.getParcelableExtra(intent, Intent.EXTRA_STREAM, Uri::class.java)
                        ?: intent.clipData?.takeIf { it.itemCount > 0 }?.getItemAt(0)?.uri
                    forward.putExtra(Intent.EXTRA_STREAM, stream)
                    if (stream?.scheme == "content") forward.clipData = ClipData.newRawUri(null, stream)
                }
                NfcAdapter.ACTION_NDEF_DISCOVERED -> {
                    val messages = IntentCompat.getParcelableArrayExtra(intent, NfcAdapter.EXTRA_NDEF_MESSAGES, NdefMessage::class.java)
                    forward.putExtra(NfcAdapter.EXTRA_NDEF_MESSAGES, messages)
                }
            }
            forward.addFlags(intent.flags and Intent.FLAG_GRANT_READ_URI_PERMISSION)
            startActivity(forward)
        } catch (_: BadParcelableException) {
            // The caller supplied an unreadable attachment.
        } finally {
            finish()
        }
    }
}

internal fun isExternalOpen(intent: Intent?): Boolean = when (intent?.action) {
    Intent.ACTION_VIEW, Intent.ACTION_SEND, NfcAdapter.ACTION_NDEF_DISCOVERED -> true
    else -> false
}
