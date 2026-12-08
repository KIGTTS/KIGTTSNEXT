package com.kigtts.plugin.runtime

import android.os.ParcelFileDescriptor
import android.os.DeadObjectException
import com.kigtts.plugin.api.*
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.io.DataInputStream
import java.io.DataOutputStream
import java.util.UUID

/** Only wire DTOs and file descriptors live in the app process. */
internal class RemotePlugin(private val connection: WorkerConnection, initial: PluginSnapshot,
    private val onTtsChanged: (RemotePlugin) -> Unit = {},
    private val recoverTts: suspend (RemotePlugin) -> RemotePlugin? = { null },
    private val permit: suspend (String) -> Boolean = { true }) : KigPlugin {
    val generation: String = UUID.randomUUID().toString()
    val alive get() = connection.alive
    @Volatile private var snapshot = initial
    private val refreshLock = Mutex()
    private var lastContext = PluginContext("", "")
    override val descriptor get() = snapshot.descriptor
    override val localization get() = snapshot.localization
    override val contributions get() = snapshot.contributions
    override val voiceManager: VoiceManager? = initial.tts?.takeIf { it.managesVoices }?.let { object : VoiceManager {
        override suspend fun command(command: VoiceCommand): PluginOutcome = withContext(Dispatchers.IO) {
            check(permit("voice-packs")) { "语音包管理权限未授权" }
            val result = PluginJson.decodeFromString<PluginOutcome>(connection.worker.voiceCommand(PluginJson.encodeToString(command)))
            refresh(); result
        }
    } }
    override fun page(pageId: String, context: PluginContext) = snapshot.pages.firstOrNull { it.id == pageId }
    override val tts: TtsEngine? = initial.tts?.let { object : TtsEngine {
        override val info get() = requireNotNull(snapshot.tts)
        override suspend fun control(command: TtsControl) = withContext(Dispatchers.IO) {
            if (alive && info.supportsControl) connection.worker.ttsControl(PluginJson.encodeToString(command))
        }
        override fun synthesize(request: TtsRequest) = flow {
            check(permit(if (info.role == TtsRole.SERVICE) "speech-service" else "tts")) { "语音合成权限未授权" }
            val target = if (alive) this@RemotePlugin else requireNotNull(recoverTts(this@RemotePlugin))
            var sentAudio = false
            var started = false
            val retry = target.streamSpeech(request).catch { failure ->
                if (failure !is SynthesisDisconnected && failure !is DeadObjectException) throw failure
                if (sentAudio || target !== this@RemotePlugin || request.profile == TtsProfile.PREBAKE) throw failure
                val replacement = recoverTts(target) ?: throw failure
                emitAll(replacement.streamSpeech(request).filterNot { started && it is SynthesisEvent.Started })
            }
            retry.collect { event ->
                if (event is SynthesisEvent.Started) started = true
                if (event is SynthesisEvent.Audio && event.audio.bytes.isNotEmpty()) sentAudio = true
                emit(event)
            }
        }
    } }
    private fun streamSpeech(request: TtsRequest) = synthesisPipe(
        { token -> connection.worker.synthesize(PluginJson.encodeToString(request), token) },
        { token -> connection.worker.cancel(token) },
        stallMillis = if (request.profile == TtsProfile.PREBAKE) 90_000L else 30_000L).catch { failure ->
        when (failure) {
            is SynthesisStalled -> {
                connection.retire()
                throw EngineException(EngineError.TIMEOUT, failure.message.orEmpty(), failure)
            }
            is SynthesisDisconnected, is DeadObjectException -> connection.retire()
        }
        throw failure
    }
    override val asr: AsrEngine? = initial.asr?.let { object : ControlledAsrEngine {
        override suspend fun control(command: AsrControl): Boolean = withContext(Dispatchers.IO) {
            connection.worker.asrControl(PluginJson.encodeToString(command))
        }
        override val info get() = requireNotNull(snapshot.asr)
        override suspend fun recognize(audio: PcmAudio, config: RecognitionConfig): RecognitionResult =
            recognizeEvents(flowOf(audio), config, false).filterIsInstance<RecognitionEvent.Final>().last().result
        override fun recognizeStream(audio: Flow<PcmAudio>, config: RecognitionConfig) = recognizeEvents(audio, config, true)
        private fun recognizeEvents(audio: Flow<PcmAudio>, config: RecognitionConfig, streaming: Boolean) = flow {
            check(permit(if (info.role == AsrRole.SERVICE) "asr-service" else if (!streaming) "asr-batch" else if (info.streaming == StreamingKind.SEGMENTED) "asr-segmented" else "asr-incremental")) { "音频识别权限未授权" }
            emitAll(recognitionPipe(audio, config, streaming, { input, live, settings, token -> connection.worker.recognize(input, live, settings, token) },
                { token -> connection.worker.cancel(token) }))
        }
    } }
    override suspend fun execute(actionId: String, context: PluginContext): PluginOutcome = withContext(Dispatchers.IO) {
        val outcome = PluginJson.decodeFromString<PluginOutcome>(connection.worker.execute(actionId, PluginJson.encodeToString(context)))
        refresh(context)
        outcome
    }
    suspend fun refresh(context: PluginContext? = null) = withContext(Dispatchers.IO) {
        refreshLock.withLock {
            val activeContext = context ?: lastContext
            val next = PluginJson.decodeFromString<PluginSnapshot>(connection.worker.snapshot(PluginJson.encodeToString(activeContext)))
            val changed = next != snapshot
            val ttsChanged = next.tts != snapshot.tts
            lastContext = activeContext
            snapshot = next
            if (ttsChanged) onTtsChanged(this@RemotePlugin)
            changed
        }
    }
    override suspend fun close() { connection.stop() }
}
