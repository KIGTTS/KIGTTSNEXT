package com.kigtts.plugin.runtime

import android.content.*
import android.os.IBinder
import java.util.concurrent.atomic.AtomicBoolean
import com.kigtts.plugin.api.*
import kotlinx.coroutines.*
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

internal class WorkerConnection(private val context: Context, private val slot: Int, private val broker: IHostSpeechBroker? = null,
    private val quickText:IHostQuickTextBroker?=null, private val app: IHostAppBroker? = null,
    private val stickers: IHostStickerBroker? = null,
    private val uiChanged: () -> Unit = {}) {
    private val died = CompletableDeferred<Unit>()
    private val retired = AtomicBoolean(false)
    lateinit var worker: IPluginWorker
        private set
    private var connection: ServiceConnection? = null
    val alive get() = ::worker.isInitialized && !retired.get() && !died.isCompleted && worker.asBinder().isBinderAlive
    fun retire() {
        if (retired.compareAndSet(false, true) && ::worker.isInitialized && !died.isCompleted) {
            runCatching { worker.shutdown() }
        }
    }
    suspend fun connect(id: String): PluginSnapshot = try {
        withTimeoutOrNull(15_000) { initialize(id) } ?: error("插件工作进程连接超时")
    } catch (error: Exception) {
        withContext(NonCancellable) { runCatching { stop() } }
        throw error
    }

    private suspend fun initialize(id: String): PluginSnapshot {
        suspendCancellableCoroutine { continuation ->
            val service = object : ServiceConnection {
                override fun onServiceConnected(name: ComponentName, binder: IBinder) {
                    if (!continuation.isActive) return
                    try {
                        binder.linkToDeath({ died.complete(Unit) }, 0)
                        worker = IPluginWorker.Stub.asInterface(binder)
                        continuation.resume(Unit)
                    } catch (error: android.os.RemoteException) {
                        died.complete(Unit)
                        continuation.resumeWithException(error)
                    }
                }
                override fun onServiceDisconnected(name: ComponentName) { died.complete(Unit) }
                override fun onBindingDied(name: ComponentName) {
                    died.complete(Unit)
                    if (continuation.isActive) continuation.resumeWithException(IllegalStateException("插件工作进程连接已失效"))
                }
                override fun onNullBinding(name: ComponentName) { if (continuation.isActive) continuation.resumeWithException(IllegalStateException("插件工作进程不可用")) }
            }
            connection = service
            if (!context.bindService(Intent(context, workerServices[slot]), service, Context.BIND_AUTO_CREATE)) {
                connection = null
                continuation.resumeWithException(IllegalStateException("无法启动插件工作进程"))
            }
            continuation.invokeOnCancellation { unbind() }
        }
        return withContext(Dispatchers.IO) {
            worker.attachQuickTextBroker(quickText); worker.attachAppBroker(app); worker.attachStickerBroker(stickers)
            val snapshot = PluginJson.decodeFromString<PluginSnapshot>(worker.initialize(id, broker))
            worker.observeUi(object : IPluginUiObserver.Stub() { override fun changed(revision: Long) { uiChanged() } })
            snapshot
        }
    }
    suspend fun stop() {
        (quickText as? HostQuickTextBroker)?.close()
        (app as? HostAppBroker)?.close()
        (stickers as? HostStickerBroker)?.close()
        try {
            if (::worker.isInitialized && !died.isCompleted) {
                retire()
                check(withTimeoutOrNull(10_000) { died.await(); true } == true) { "插件工作进程退出超时" }
            }
        } finally {
            unbind()
            (broker as? HostSpeechBroker)?.close()
        }
    }
    private fun unbind() {
        connection?.let { runCatching { context.unbindService(it) } }
        connection = null
    }
}
