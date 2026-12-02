package com.kigtts.engines.recognitionservice

import android.content.Intent
import android.content.pm.ResolveInfo
import android.content.pm.ServiceInfo
import android.os.Bundle
import android.os.Looper
import android.speech.RecognitionService
import android.speech.SpeechRecognizer
import com.kigtts.plugin.api.RecognitionConfig
import com.kigtts.plugin.api.RecognitionEvent
import kotlinx.coroutines.*
import kotlinx.coroutines.test.*
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowSpeechRecognizer

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
@OptIn(ExperimentalCoroutinesApi::class)
class AndroidSystemRecognitionLifecycleTest {
    private fun engine(): AndroidSystemRecognition {
        val context = RuntimeEnvironment.getApplication()
        shadowOf(context.packageManager).addResolveInfoForIntent(Intent(RecognitionService.SERVICE_INTERFACE),
            ResolveInfo().apply { serviceInfo = ServiceInfo().apply { packageName = "test.recognizer"; name = "Recognizer" } })
        return AndroidSystemRecognition(context) { "en" }
    }

    @Test fun cancellingLiveCaptionsDestroysThePendingSystemRecognizer() = runTest {
        val engine = engine()
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        try {
            val listening = launch { engine.listen(CompletableDeferred(), RecognitionConfig(), continuousCaptions = true).collect {} }
            runCurrent()
            val recognizer = requireNotNull(ShadowSpeechRecognizer.getLatestSpeechRecognizer())
            assertFalse(shadowOf(recognizer).isDestroyed)

            listening.cancelAndJoin()
            assertTrue(shadowOf(recognizer).isDestroyed)
            advanceUntilIdle()
            assertSame(recognizer, ShadowSpeechRecognizer.getLatestSpeechRecognizer())
        } finally {
            Dispatchers.resetMain()
        }
    }

    @Test fun voiceInputRecoversFromNetworkTimeoutAndKeepsConfirmedSentences() = runTest {
        val engine = engine()
        val stop = CompletableDeferred<Unit>()
        val received = mutableListOf<RecognitionEvent>()
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        try {
            val listening = launch { engine.listen(stop, RecognitionConfig(), continuousCaptions = false).collect(received::add) }
            val first = latestRecognizer()
            shadowOf(first).triggerOnResults(sentence("first"))
            advanceTimeBy(180)
            val interrupted = latestRecognizer()
            assertNotSame(first, interrupted)
            shadowOf(interrupted).triggerOnReadyForSpeech(Bundle())
            shadowOf(interrupted).triggerOnPartialResults(sentence("unfinished"))
            shadowOf(interrupted).triggerOnError(SpeechRecognizer.ERROR_NETWORK_TIMEOUT)
            runCurrent()
            assertTrue(listening.isActive)
            assertTrue(shadowOf(interrupted).isDestroyed)
            advanceTimeBy(250)
            val resumed = latestRecognizer()
            assertNotSame(interrupted, resumed)
            shadowOf(resumed).triggerOnReadyForSpeech(Bundle())
            stop.complete(Unit)
            latestRecognizer()
            shadowOf(resumed).triggerOnResults(sentence("last"))
            listening.join()

            assertEquals(listOf("unfinished", ""), received.filterIsInstance<RecognitionEvent.Partial>().map { it.text })
            val results = received.filterIsInstance<RecognitionEvent.Transcript>()
            assertEquals(listOf("first", "last"), results.map { it.finalized })
            assertEquals("first\nlast", results.last().committed)
            assertSame(resumed, ShadowSpeechRecognizer.getLatestSpeechRecognizer())
        } finally {
            Dispatchers.resetMain()
        }
    }

    @Test fun voiceInputRestartsAnUnresponsiveRecognizerAndStopsDuringRetryDelay() = runTest {
        val engine = engine()
        val stop = CompletableDeferred<Unit>()
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        try {
            val listening = launch { engine.listen(stop, RecognitionConfig(), continuousCaptions = false).collect {} }
            val first = latestRecognizer()
            advanceTimeBy(20_250)
            val next = latestRecognizer()
            assertTrue(shadowOf(first).isDestroyed)
            assertNotSame(first, next)

            advanceTimeBy(20_000)
            runCurrent()
            assertTrue(shadowOf(next).isDestroyed)
            assertTrue(listening.isActive)
            stop.complete(Unit)
            listening.join()
            advanceUntilIdle()
            assertSame(next, ShadowSpeechRecognizer.getLatestSpeechRecognizer())
        } finally {
            Dispatchers.resetMain()
        }
    }

    private fun TestScope.latestRecognizer(): SpeechRecognizer {
        runCurrent()
        shadowOf(Looper.getMainLooper()).idle()
        return requireNotNull(ShadowSpeechRecognizer.getLatestSpeechRecognizer())
    }

    private fun sentence(text: String) = Bundle().apply {
        putStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION, arrayListOf(text))
    }
}
