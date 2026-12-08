package com.kigtts.next.audio

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.media.*
import android.media.AudioFormat as NativeAudioFormat
import com.kigtts.plugin.api.*
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*

class AndroidAudioPlatform(private val context: Context) : AudioPlatform {
    internal val devices = AudioDeviceRouting(context)
    override fun hasMicrophonePermission() = context.checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
    @Suppress("MissingPermission")
    override fun capture(format: AudioFormat) = flow {
        check(hasMicrophonePermission()) { "需要麦克风权限" }
        val channel = if (format.channels == 1) NativeAudioFormat.CHANNEL_IN_MONO else NativeAudioFormat.CHANNEL_IN_STEREO
        val minimum = AudioRecord.getMinBufferSize(format.sampleRate, channel, NativeAudioFormat.ENCODING_PCM_16BIT)
        check(minimum > 0) { "设备不支持此录音格式" }
        val chunkSize = format.sampleRate / 50 * format.channels * 2
        val recorder = AudioRecord.Builder().setAudioSource(MediaRecorder.AudioSource.VOICE_RECOGNITION)
            .setAudioFormat(NativeAudioFormat.Builder().setSampleRate(format.sampleRate).setEncoding(NativeAudioFormat.ENCODING_PCM_16BIT).setChannelMask(channel).build())
            .setBufferSizeInBytes(maxOf(minimum * 2, chunkSize * 4)).build()
        var noise: android.media.audiofx.NoiseSuppressor? = null
        try {
            check(recorder.state == AudioRecord.STATE_INITIALIZED) { "麦克风初始化失败" }
            devices.bind(recorder, true)
            noise = recognitionNoise(recorder.audioSessionId, devices.noiseSuppression)
            currentCoroutineContext().ensureActive()
            recorder.startRecording()
            val buffer = ByteArray(chunkSize)
            while (currentCoroutineContext().isActive) {
                val count = recorder.read(buffer, 0, buffer.size, AudioRecord.READ_NON_BLOCKING)
                check(count >= 0) { "麦克风读取失败（$count）" }
                if (count == 0) delay(10) else emit(PcmAudio(buffer.copyOf(count), format.sampleRate, format.channels))
            }
        } finally {
            runCatching { recorder.stop() }
            runCatching { noise?.release() }
            try { devices.unbind(recorder) } finally { recorder.release() }
        }
    }.flowOn(Dispatchers.IO)
    override fun player(): PcmPlayer = AndroidPcmPlayer(devices)
}

private class AndroidPcmPlayer(private val devices: AudioDeviceRouting) : PcmPlayer {
    private var track: AudioTrack? = null
    private var currentFormat: com.kigtts.plugin.api.AudioFormat? = null
    private var frames = 0L
    override suspend fun write(audio: PcmAudio) = withContext(Dispatchers.IO) {
        val format = com.kigtts.plugin.api.AudioFormat(audio.sampleRate, audio.channels)
        if (format != currentFormat) {
            finish(); close()
            val mask = if (audio.channels == 1) NativeAudioFormat.CHANNEL_OUT_MONO else NativeAudioFormat.CHANNEL_OUT_STEREO
            val minimum = AudioTrack.getMinBufferSize(audio.sampleRate, mask, NativeAudioFormat.ENCODING_PCM_16BIT)
            check(minimum > 0)
            track = AudioTrack.Builder().setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ASSISTANCE_ACCESSIBILITY)
                .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH).build())
                .setAudioFormat(NativeAudioFormat.Builder().setEncoding(NativeAudioFormat.ENCODING_PCM_16BIT).setSampleRate(audio.sampleRate).setChannelMask(mask).build())
                .setTransferMode(AudioTrack.MODE_STREAM).setBufferSizeInBytes(minimum * 2).build()
            requireNotNull(track).also { devices.bind(it, false); it.play() }
            currentFormat = format; frames = 0
        }
        val playback = speechPcmGain(audio.bytes, devices.outputGain)
        var offset = 0
        var lastWrite = android.os.SystemClock.elapsedRealtime()
        while (offset < playback.size) {
            currentCoroutineContext().ensureActive()
            val count = requireNotNull(track).write(playback, offset, playback.size - offset, AudioTrack.WRITE_NON_BLOCKING)
            check(count >= 0) { "音频播放失败（$count）" }
            offset += count
            if (count != 0) lastWrite = android.os.SystemClock.elapsedRealtime()
            else {
                if (android.os.SystemClock.elapsedRealtime() - lastWrite >= 5_000) throw playbackTimeout()
                delay(5)
            }
        }
        frames += audio.bytes.size / (2 * audio.channels)
    }
    override suspend fun finish() {
        val player = track ?: return
        var played = player.playbackHeadPosition.toLong() and 0xffffffffL
        var lastProgress = android.os.SystemClock.elapsedRealtime()
        while (played < frames) {
            delay(10)
            val next = player.playbackHeadPosition.toLong() and 0xffffffffL
            if (next != played) lastProgress = android.os.SystemClock.elapsedRealtime()
            else if (android.os.SystemClock.elapsedRealtime() - lastProgress >= 5_000) throw playbackTimeout()
            played = next
        }
    }
    private fun playbackTimeout() = com.kigtts.plugin.api.EngineException(com.kigtts.plugin.api.EngineError.TIMEOUT, "音频输出没有响应")
    override fun close() {
        val previous = track
        track = null; currentFormat = null; frames = 0
        if (previous != null) {
            try { devices.unbind(previous); runCatching { previous.stop() } }
            finally { previous.release() }
        }
    }
}
