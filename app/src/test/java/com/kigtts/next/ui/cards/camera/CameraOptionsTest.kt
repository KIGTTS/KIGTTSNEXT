package com.kigtts.next.ui.cards.camera

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class CameraOptionsTest {
    private val prefs = ApplicationProvider.getApplicationContext<Context>().getSharedPreferences("camera-test", 0)
    @Before fun reset() { prefs.edit().clear().commit() }
    @Test fun scanFramesAtFourByThreeWithoutOverwritingThePhotoPreference() {
        val options = CameraOptions(prefs)
        options.chooseAspect(CameraAspect.WIDE)
        options.chooseMode(CameraMode.SCAN)
        assertEquals(.75f, options.framingAspect.ratio(400, 800), .001f)
        assertEquals(4f / 3f, options.framingAspect.ratio(800, 400), .001f)
        assertEquals(CameraAspect.WIDE, CameraOptions(prefs).aspect)
        options.chooseMode(CameraMode.PHOTO)
        assertEquals(CameraAspect.WIDE, options.framingAspect)
    }
    @Test fun cameraChoicesSurviveReopeningButTheSettingsDialogDoesNot() {
        val options = CameraOptions(prefs)
        options.setGrid(CameraGrid.SQUARE); options.setLevel(false); options.setFlash(CameraFlash.AUTO)
        options.setTimer(10); options.setProcessing(CameraProcessing.HDR); options.setFilterStrength(.4f); options.showSettings()
        val reopened = CameraOptions(prefs)
        assertEquals(CameraGrid.SQUARE, reopened.grid); assertFalse(reopened.level)
        assertEquals(CameraFlash.AUTO, reopened.flash); assertEquals(10, reopened.timerSeconds)
        assertEquals(CameraProcessing.HDR, reopened.processing)
        assertEquals(.4f, reopened.filterStrength, .001f)
        assertFalse(reopened.settingsVisible)
    }
    @Test fun exposureWarningDefaultsOnAndRemembersWhenTurnedOff() {
        val options = CameraOptions(prefs)
        assertTrue(options.exposureWarning)
        options.setExposureWarning(false)
        assertFalse(CameraOptions(prefs).exposureWarning)
        options.setExposureWarning(true)
        assertTrue(CameraOptions(prefs).exposureWarning)
    }
    @Test fun shutterSoundDefaultsOnAndRemembersWhenTurnedOff() {
        val options = CameraOptions(prefs)
        assertTrue(options.shutterSound)
        options.setShutterSound(false)
        assertFalse(CameraOptions(prefs).shutterSound)
        options.setShutterSound(true)
        assertTrue(CameraOptions(prefs).shutterSound)
    }
    @Test fun faceFocusDefaultsOffAndRemainsIndependentOfStickers() {
        val options = CameraOptions(prefs)
        assertFalse(options.faceFocus)
        options.chooseExpression("builtin.giggle")
        assertFalse(CameraOptions(prefs).faceFocus)
        options.toggleFaceFocus()
        options.chooseExpression(null)
        assertTrue(CameraOptions(prefs).faceFocus)
        assertNull(CameraOptions(prefs).expressionId)
    }
    @Test fun unknownPreferencesRecoverAndUnsupportedCountdownsAreRejected() {
        prefs.edit().putString("grid", "future").putString("flash", "future").putString("processing", "future")
            .putFloat("filter-strength", Float.NaN).putInt("timer", -3).commit()
        val options = CameraOptions(prefs)
        assertEquals(CameraGrid.THIRDS, options.grid); assertEquals(CameraFlash.OFF, options.flash)
        assertEquals(CameraProcessing.STANDARD, options.processing)
        assertEquals(1f, options.filterStrength, .001f)
        options.setFilterStrength(Float.NaN); assertEquals(1f, CameraOptions(prefs).filterStrength, .001f)
        options.setFilterStrength(10f); assertEquals(1f, CameraOptions(prefs).filterStrength, .001f)
        options.setFilterStrength(-1f); assertEquals(0f, CameraOptions(prefs).filterStrength, .001f)
        assertEquals(0, options.timerSeconds)
        assertThrows(IllegalArgumentException::class.java) { options.setTimer(4) }
        assertEquals(0, CameraOptions(prefs).timerSeconds)
    }
}
