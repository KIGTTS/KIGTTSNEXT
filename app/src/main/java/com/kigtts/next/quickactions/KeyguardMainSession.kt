package com.kigtts.next.quickactions

import android.app.Application
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.widget.Toast
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import com.kigtts.next.manager.HostPluginRuntime
import com.kigtts.next.state.CameraSaveQueue
import com.kigtts.next.ui.cards.camera.PolaroidCameraCapture
import com.kigtts.next.ui.sketch.SketchState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import java.util.UUID

internal class KeyguardMainSession(private val application: Application) : AndroidViewModel(application) {
    var target by mutableStateOf(LockScreenTarget.HOME)
    var text by mutableStateOf("")
    var drawing by mutableStateOf(SketchState())
        private set
    var visit by mutableStateOf(UUID.randomUUID().toString())
        private set
    val album = KeyguardCameraAlbum()
    val cameraSaves by lazy { keyguardCameraSaves(application) }

    fun begin(route: LockScreenTarget) {
        album.begin()
        text = ""
        drawing = SketchState()
        visit = UUID.randomUUID().toString()
        target = route
    }

    fun capture(photo: PolaroidCameraCapture) = cameraSaves.enqueue(listOf(photo), onSaved = album.capture())
}

internal class KeyguardCameraAlbum {
    var items by mutableStateOf<List<Uri>>(emptyList())
        private set
    private var generation = 0L

    fun begin() {
        generation++
        items = emptyList()
    }

    fun capture(): (Uri) -> Unit {
        val owner = generation
        return { uri -> if (owner == generation && uri !in items) items = listOf(uri) + items }
    }
}

private val captureScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
private var captures: CameraSaveQueue? = null

@Synchronized
private fun keyguardCameraSaves(app: Application): CameraSaveQueue {
    captures?.let { return it }
    val runtime = HostPluginRuntime.get(app)
    val main = Handler(Looper.getMainLooper())
    return CameraSaveQueue(runtime.cards, runtime.stickers, captureScope, { message ->
        main.post { Toast.makeText(app, message, Toast.LENGTH_SHORT).show() }
    }).also { captures = it }
}
