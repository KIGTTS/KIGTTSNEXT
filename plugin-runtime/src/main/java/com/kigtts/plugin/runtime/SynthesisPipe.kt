package com.kigtts.plugin.runtime

import android.os.ParcelFileDescriptor
import android.os.SystemClock
import android.system.ErrnoException
import android.system.Os
import android.system.OsConstants
import android.system.StructPollfd
import com.kigtts.plugin.api.*
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.flow.flowOn
import java.io.DataInputStream
import java.io.FilterInputStream
import java.io.IOException
import java.util.UUID

internal class SynthesisDisconnected(cause: Throwable? = null) : IOException("合成进程中断", cause)
internal class SynthesisStalled : IOException("合成进程长时间未返回音频")

internal fun synthesisPipe(open: (String) -> ParcelFileDescriptor, cancel: (String) -> Unit,
    stallMillis: Long = 60_000L) = channelFlow {
    val token = UUID.randomUUID().toString()
    val pipe = open(token)
    val caller = currentCoroutineContext()
    val signal = StructPollfd().apply { fd = pipe.fileDescriptor; events = OsConstants.POLLIN.toShort() }
    val descriptors = arrayOf(signal)
    var deadline = SystemClock.elapsedRealtime() + stallMillis
    var finished = false
    try {
        val source = object : FilterInputStream(ParcelFileDescriptor.AutoCloseInputStream(pipe)) {
            private fun awaitData() {
                while (true) {
                    caller.ensureActive()
                    val remaining = deadline - SystemClock.elapsedRealtime()
                    if (remaining <= 0) throw SynthesisStalled()
                    try {
                        if (Os.poll(descriptors, remaining.coerceAtMost(200).toInt()) != 0) return
                    } catch (error: ErrnoException) {
                        if (error.errno != OsConstants.EINTR) throw SynthesisDisconnected(error)
                    }
                }
            }
            override fun read(): Int { awaitData(); return super.read() }
            override fun read(bytes: ByteArray, offset: Int, length: Int): Int {
                if (length == 0) return 0
                awaitData()
                return super.read(bytes, offset, length)
            }
        }
        DataInputStream(source.buffered()).use { input ->
            while (!finished) when (AudioWire.tag(input)) {
                null -> break
                AudioWire.START -> send(SynthesisEvent.Started)
                AudioWire.AUDIO -> {
                    val audio = AudioWire.readPcm(input)
                    send(SynthesisEvent.Audio(audio))
                    if (audio.bytes.isNotEmpty()) deadline = SystemClock.elapsedRealtime() + stallMillis
                }
                AudioWire.FINISH -> {
                    send(SynthesisEvent.Finished(AudioWire.readText(input).ifEmpty { null }))
                    finished = true
                }
                AudioWire.ERROR -> AudioWire.failure(input)
                else -> error("非法合成响应")
            }
        }
        if (!finished) throw SynthesisDisconnected()
    } catch (error: IOException) {
        caller.ensureActive()
        if (error is SynthesisDisconnected || error is SynthesisStalled) throw error
        throw SynthesisDisconnected(error)
    } finally {
        runCatching { pipe.close() }
        if (!finished) runCatching { cancel(token) }
    }
}.flowOn(Dispatchers.IO)
