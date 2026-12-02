package com.kigtts.engines.recognitionservice

import android.speech.SpeechRecognizer
import com.kigtts.plugin.api.EngineError
import com.kigtts.plugin.api.EngineException
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.withTimeoutOrNull

internal class SystemRecognitionInterrupted : Exception()

/** Temporary service failures are recoverable for every live microphone session. */
internal fun shouldRetrySystemRecognition(error: Int): Boolean = when (error) {
    SpeechRecognizer.ERROR_CLIENT, SpeechRecognizer.ERROR_RECOGNIZER_BUSY,
    SpeechRecognizer.ERROR_SERVER_DISCONNECTED,
    SpeechRecognizer.ERROR_AUDIO, SpeechRecognizer.ERROR_NETWORK, SpeechRecognizer.ERROR_NETWORK_TIMEOUT,
    SpeechRecognizer.ERROR_SERVER -> true
    else -> false
}

internal suspend fun retryLiveSystemRecognition(
    stop: Deferred<Unit>,
    notReadyMessage: () -> String,
    onRetry: suspend () -> Unit = {},
    start: suspend () -> String,
): String {
    val retryDelays = longArrayOf(250, 1_000, 3_000)
    for (attempt in 0..retryDelays.size) {
        if (stop.isCompleted) return ""
        try {
            return start()
        } catch (_: SystemRecognitionInterrupted) {
            if (stop.isCompleted) return ""
            if (attempt == retryDelays.size) throw EngineException(EngineError.UNAVAILABLE, notReadyMessage())
            onRetry()
            withTimeoutOrNull(retryDelays[attempt]) { stop.await() }
        }
    }
    return ""
}
