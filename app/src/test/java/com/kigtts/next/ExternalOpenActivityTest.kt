package com.kigtts.next

import android.content.ClipData
import android.content.Intent
import android.net.Uri
import android.nfc.NdefMessage
import android.nfc.NdefRecord
import android.nfc.NfcAdapter
import com.kigtts.next.links.ExternalLinkParser
import com.kigtts.next.state.ExternalFileOpen
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [29, 35])
class ExternalOpenActivityTest {
    private val attachment = Uri.parse("content://caller.files/shared/preset.kigcards")
    private val mime = "application/vnd.kigtts.quick-cards+zip"

    @Test fun openMovesToKigttsTaskAndKeepsReadAccess() {
        val incoming = Intent(Intent.ACTION_VIEW).setDataAndType(attachment, mime)
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_CLEAR_TASK)
        val forward = forward(incoming)
        assertEquals(MainActivity::class.java.name, forward.component?.className)
        assertEquals(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP or
            Intent.FLAG_GRANT_READ_URI_PERMISSION, forward.flags)
        assertEquals(attachment, ExternalFileOpen.localUri(forward))
        assertEquals(mime, forward.type)
    }

    @Test fun shareWithClipDataKeepsTheStreamAndReadAccess() {
        val incoming = Intent(Intent.ACTION_SEND).setType(mime)
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION).apply {
                clipData = ClipData.newRawUri("Attachment", attachment)
            }
        val forward = forward(incoming)
        assertEquals(Intent.ACTION_SEND, forward.action)
        assertEquals(attachment, ExternalFileOpen.localUri(forward))
        assertEquals(attachment, forward.clipData?.getItemAt(0)?.uri)
        assertTrue(forward.flags and Intent.FLAG_GRANT_READ_URI_PERMISSION != 0)
    }

    @Test fun nfcKeepsTheLinkRecord() {
        val message = NdefMessage(NdefRecord.createUri("kigtts://open?text=hello"))
        val incoming = Intent(NfcAdapter.ACTION_NDEF_DISCOVERED)
            .putExtra(NfcAdapter.EXTRA_NDEF_MESSAGES, arrayOf(message))
        assertEquals("hello", ExternalLinkParser.from(forward(incoming))?.text)
    }

    private fun forward(intent: Intent): Intent {
        val activity = Robolectric.buildActivity(ExternalOpenActivity::class.java, intent).create().get()
        assertTrue(activity.isFinishing)
        return requireNotNull(shadowOf(activity).nextStartedActivity)
    }
}
