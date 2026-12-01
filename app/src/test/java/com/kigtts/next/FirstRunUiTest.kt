package com.kigtts.next

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.provider.Settings
import android.provider.MediaStore
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.geometry.Offset
import androidx.lifecycle.ViewModelProvider
import com.github.takahirom.roborazzi.captureRoboImage
import com.kigtts.next.i18n.UiLanguage
import com.kigtts.next.state.AppViewModel
import com.kigtts.next.state.HomePanel
import com.kigtts.next.theme.ThemeMode
import com.kigtts.next.ui.onboarding.FirstRunStep
import com.kigtts.next.ui.onboarding.FirstRunStore
import com.kigtts.next.ui.onboarding.HomeTip
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.annotation.LooperMode
import java.io.File

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@LooperMode(LooperMode.Mode.PAUSED)
@Config(sdk = [35], qualifiers = "zh-rCN-w393dp-h852dp-xxhdpi")
class FirstRunUiTest {
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()

    @Test fun guideIgnoresSwipesAndRequiresConsentOnTheLastPage() {
        val model = ViewModelProvider(compose.activity)[AppViewModel::class.java]
        clearPresetReceipt(model)
        val guide = FirstRunStore(compose.activity)
        val originalItems = model.phrases.value
        val originalGroups = model.categories.value
        compose.onNodeWithTag("onboarding-welcome").assertIsDisplayed()
        compose.onNodeWithTag("onboarding-welcome-wordmark").assertIsDisplayed()
        compose.onNodeWithText("初次见面").assertIsDisplayed()
        val primaryAction = compose.onNodeWithTag("onboarding-next")
        primaryAction.assertTextEquals("开始吧")
        val language = compose.onNodeWithTag("onboarding-language")
        language.performClick()
        compose.onNodeWithTag("onboarding-language/system").assertIsSelected()
        compose.onNodeWithTag("onboarding-language/en").performClick()
        assertEquals("en", model.state.value.uiLocale)
        primaryAction.assertTextEquals("Let’s go")
        language.performClick()
        compose.onNodeWithTag("onboarding-language/zh-CN-x-casual").performClick()
        compose.onNodeWithText("你好呀").assertIsDisplayed()
        primaryAction.assertTextEquals("开始吧")
        language.performClick()
        compose.onNodeWithTag("onboarding-language/zh-TW").performClick()
        assertEquals("zh-TW", model.state.value.uiLocale)
        language.performClick()
        compose.onNodeWithTag("onboarding-language/system").performClick()
        assertTrue(model.state.value.followsSystemUiLanguage)
        compose.onNodeWithTag("onboarding-brand").assertDoesNotExist()
        compose.onNodeWithTag("onboarding-progress").assertDoesNotExist()
        val pageTop = compose.onNodeWithTag("onboarding-pages").fetchSemanticsNode().boundsInRoot.top
        val copy = compose.onNodeWithTag("onboarding-welcome-copy").assertIsDisplayed().fetchSemanticsNode().boundsInRoot
        val art = compose.onNodeWithTag("onboarding-welcome-art").assertIsDisplayed().fetchSemanticsNode().boundsInRoot
        val next = compose.onNodeWithTag("onboarding-next").fetchSemanticsNode().boundsInRoot
        assertTrue(copy.bottom < art.top)
        assertTrue(copy.left < art.left)
        assertEquals(copy.right, art.right, 1f)
        assertTrue(art.bottom <= next.top)
        assertEquals(1536f / 1024f, art.width / art.height, .01f)
        compose.onNodeWithTag("speech-editor").assertDoesNotExist()
        swipeForward()
        awaitStep(guide, FirstRunStep.WELCOME)
        val clover = compose.onNodeWithTag("onboarding-clover")
        val welcomeFlowerTop = clover.fetchSemanticsNode().boundsInRoot.top
        assertTrue("Welcome flower starts at $welcomeFlowerTop, after the copy ends at ${copy.bottom}", welcomeFlowerTop >= copy.bottom)
        compose.mainClock.autoAdvance = false
        compose.onNodeWithTag("onboarding-next").performClick()
        compose.mainClock.advanceTimeBy(160)
        val movingFlowerTop = clover.fetchSemanticsNode().boundsInRoot.top
        compose.mainClock.autoAdvance = true
        awaitStep(guide, FirstRunStep.APPEARANCE)
        val appearanceFlowerTop = clover.fetchSemanticsNode().boundsInRoot.top
        assertTrue(movingFlowerTop < welcomeFlowerTop)
        assertTrue(movingFlowerTop > appearanceFlowerTop)
        compose.onNodeWithTag("onboarding-appearance").assertIsDisplayed()
        primaryAction.assertTextEquals("就这个")
        compose.onNodeWithTag("onboarding-brand").assertIsDisplayed()
        compose.onNodeWithTag("onboarding-progress").assertIsDisplayed()
        assertEquals(pageTop, compose.onNodeWithTag("onboarding-pages").fetchSemanticsNode().boundsInRoot.top, 1f)
        compose.runOnIdle { compose.activity.onBackPressedDispatcher.onBackPressed() }
        awaitStep(guide, FirstRunStep.WELCOME)
        compose.onNodeWithTag("onboarding-welcome").assertIsDisplayed()
        compose.onNodeWithTag("onboarding-brand").assertDoesNotExist()
        compose.onNodeWithTag("onboarding-next").performClick()
        awaitStep(guide, FirstRunStep.APPEARANCE)
        assertFalse(guide.agreementAccepted())
        compose.onNodeWithText("用户协议").assertDoesNotExist()
        compose.activityRule.scenario.recreate()
        compose.onNodeWithTag("onboarding-appearance").assertIsDisplayed()
        compose.onNodeWithContentDescription("主题模式：深色").performScrollTo().performClick()
        compose.onNodeWithContentDescription("主题模式：深色").assertIsSelected()
        assertEquals(ThemeMode.DARK, model.state.value.theme.mode)
        screenshot("appearance")
        compose.onNodeWithTag("onboarding-next").performClick()
        awaitStep(guide, FirstRunStep.FEATURES)
        compose.onNodeWithTag("onboarding-features").assertIsDisplayed()
        primaryAction.assertTextEquals("继续")
        compose.onNodeWithText("最常用的三样").assertIsDisplayed()
        screenshot("features")
        swipeForward()
        awaitStep(guide, FirstRunStep.FEATURES)
        compose.onNodeWithTag("onboarding-next").performClick()
        awaitStep(guide, FirstRunStep.PRESETS)
        primaryAction.assertTextEquals("带上这些")
        compose.onNodeWithText("勾上的分组会放到底部快捷文本里，现在不添加的话之后也可以在「备份与还原」里添加和恢复")
            .assertIsDisplayed()
        screenshot("presets-copy")
        compose.onNodeWithTag("onboarding-preset/general").performScrollTo().assertIsOn()
        compose.onNodeWithTag("onboarding-preset-icon/general", useUnmergedTree = true).assertIsDisplayed()
        val generalTop = compose.onNodeWithTag("onboarding-preset/general").fetchSemanticsNode().boundsInRoot.top
        val photoTop = compose.onNodeWithTag("onboarding-preset/photo").fetchSemanticsNode().boundsInRoot.top
        val nextGroupTop = compose.onNodeWithTag("onboarding-preset/urgent").fetchSemanticsNode().boundsInRoot.top
        assertTrue(generalTop < photoTop && photoTop < nextGroupTop)
        compose.onNodeWithTag("onboarding-preset/photo").performScrollTo().assertIsOn().performClick().assertIsOff()
        compose.onNodeWithTag("onboarding-preset/urgent").performScrollTo().assertIsOff().performClick().assertIsOn()
        compose.activityRule.scenario.recreate()
        compose.onNodeWithTag("onboarding-preset/photo").performScrollTo().assertIsOff()
        compose.onNodeWithTag("onboarding-preset/urgent").performScrollTo().assertIsOn()
        val restarted = ViewModelProvider(compose.activity)[AppViewModel::class.java]
        assertEquals(originalItems, restarted.phrases.value)
        compose.onNodeWithTag("onboarding-next").performClick()
        awaitStep(guide, FirstRunStep.PERMISSIONS)
        compose.onNodeWithTag("onboarding-permissions").assertIsDisplayed()
        primaryAction.assertTextEquals("开始使用")
        compose.onNodeWithTag("speech-editor").assertDoesNotExist()
        compose.onNodeWithTag("onboarding-next").assertIsNotEnabled()
        compose.onNodeWithText("试试快捷文本").assertDoesNotExist()
        assertFalse(guide.finish(agreementConfirmed = false))
        assertNull(shadowOf(compose.activity).nextStartedActivityForResult)
        compose.onNodeWithTag("onboarding-permission-action-android.permission.SYSTEM_ALERT_WINDOW").performScrollTo().performClick()
        val overlay = shadowOf(compose.activity).nextStartedActivityForResult.intent
        assertEquals(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, overlay.action)
        assertEquals("package:${compose.activity.packageName}", overlay.dataString)
        for (document in listOf("隐私政策", "用户协议")) {
            compose.onNodeWithText(document).performScrollTo().performClick()
            compose.onNode(isDialog()).assertIsDisplayed()
            compose.onNodeWithText("关闭").performClick()
            compose.waitForIdle()
        }
        compose.onNodeWithTag("onboarding-consent").performScrollTo().assertIsOff().performClick().assertIsOn()
        compose.onNodeWithText("我已阅读隐私政策并同意用户协议").assertIsDisplayed()
        screenshot("permissions")
        compose.mainClock.autoAdvance = false
        try {
            primaryAction.performClick()
            compose.mainClock.advanceTimeBy(64)
            compose.onNodeWithTag("onboarding-permissions").assertExists()
            compose.onNodeWithTag("speech-editor").assertExists()
            compose.mainClock.advanceTimeBy(360)
        } finally {
            compose.mainClock.autoAdvance = true
        }
        compose.onNodeWithTag("onboarding-permissions").assertDoesNotExist()
        compose.onNodeWithTag("speech-editor").assertIsDisplayed()
        assertNull(model.state.value.panel)
        assertEquals(FirstRunStep.COMPLETE, guide.step())
        assertTrue(guide.agreementAccepted())
        assertEquals(listOf("常用", "应急"), restarted.categories.value.drop(originalGroups.size).map { it.substringBefore('(') })
        assertEquals(originalItems, restarted.phrases.value.take(originalItems.size))
        assertEquals(originalItems.size + 17, restarted.phrases.value.size)
        compose.waitUntil(5_000) { compose.onAllNodesWithTag("home-tip-panel").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithText("点一下或往上滑，常用的话都在这儿").assertIsDisplayed()
        assertTipClearsAnchor("home-tip-panel", "dock-main")
        compose.mainClock.autoAdvance = false
        compose.onNodeWithText("知道了").performClick()
        compose.mainClock.advanceTimeBy(32)
        compose.onNodeWithTag("home-tip-panel").assertExists()
        compose.mainClock.advanceTimeBy(160)
        compose.mainClock.autoAdvance = true
        compose.onNodeWithTag("home-tip-panel").assertDoesNotExist()
        compose.onNodeWithTag("dock-main").performClick()
        assertEquals(HomePanel.QUICK_TEXT, model.state.value.panel)
        assertTrue(guide.seen(HomeTip.PANEL))
        compose.activityRule.scenario.recreate()
        compose.onNodeWithTag("onboarding-permissions").assertDoesNotExist()
        compose.onNodeWithTag("home-tip-panel").assertDoesNotExist()
    }

    @Test fun upgradeUsesTheSameWelcomeCopyInBothChineseTonesAndStartsFromFeatures() {
        compose.runOnIdle {
            compose.activity.getSharedPreferences("first-run", Context.MODE_PRIVATE)
                .edit().putBoolean("original-upgrade", true).apply()
        }
        compose.activityRule.scenario.recreate()
        val guide = FirstRunStore(compose.activity)
        val copy = "KIGTTS 全新开始。你的快捷文本和名片都还在，先看看新样子吧~"
        val primaryAction = compose.onNodeWithTag("onboarding-next")
        compose.onNodeWithText("欢迎回来").assertIsDisplayed()
        compose.onNodeWithText(copy).assertIsDisplayed()
        compose.onNodeWithTag("onboarding-language").performClick()
        compose.onNodeWithTag("onboarding-language/zh-CN-x-casual").performClick()
        compose.onNodeWithText(copy).assertIsDisplayed()
        primaryAction.assertTextEquals("开始吧").performClick()
        awaitStep(guide, FirstRunStep.APPEARANCE)
        primaryAction.assertTextEquals("就这个").performClick()
        awaitStep(guide, FirstRunStep.FEATURES)
        val model = ViewModelProvider(compose.activity)[AppViewModel::class.java]
        compose.runOnIdle {
            model.setSubtitleAppearance(model.state.value.subtitleAppearance.copy(reducedMotion = true))
        }
        compose.mainClock.autoAdvance = false
        try {
            primaryAction.assertTextEquals("开始使用").assertIsEnabled().performClick()
            compose.mainClock.advanceTimeBy(48)
            compose.onNodeWithTag("onboarding-features").assertDoesNotExist()
        } finally {
            compose.mainClock.autoAdvance = true
        }
        awaitStep(guide, FirstRunStep.COMPLETE)
        compose.onNodeWithTag("speech-editor").assertIsDisplayed()
        compose.runOnIdle {
            model.setUiLanguage(UiLanguage.SYSTEM)
            model.setSubtitleAppearance(model.state.value.subtitleAppearance.copy(reducedMotion = false))
        }
    }

    @Test fun appearanceStepSelectsCropsAndStoresABackground() {
        val guide = FirstRunStore(compose.activity)
        val model = ViewModelProvider(compose.activity)[AppViewModel::class.java]
        compose.runOnIdle { model.theme(model.state.value.theme.copy(askBackgroundColor = false)) }
        compose.onNodeWithTag("onboarding-next").performClick()
        awaitStep(guide, FirstRunStep.APPEARANCE)
        val pageBackdrop = compose.onNodeWithTag("secondary-page-backdrop", useUnmergedTree = true)
        val cardBackdrops = compose.onAllNodesWithTag("secondary-card-backdrop", useUnmergedTree = true)
        pageBackdrop.assertDoesNotExist()
        cardBackdrops.assertCountEquals(0)

        val source = File(compose.activity.cacheDir, "onboarding-wallpaper.png")
        val bitmap = Bitmap.createBitmap(240, 320, Bitmap.Config.ARGB_8888)
        bitmap.eraseColor(0xff12858b.toInt())
        source.outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
        bitmap.recycle()
        compose.onNode(hasTestTag("appearance-background-image") and hasAnyAncestor(hasTestTag("theme-palette-settings")))
            .performScrollTo().performClick()
        var pending: org.robolectric.shadows.ShadowActivity.IntentForResult? = null
        compose.waitUntil(5_000) {
            pending = shadowOf(compose.activity).nextStartedActivityForResult
            pending != null
        }
        val request = requireNotNull(pending)
        assertEquals(MediaStore.ACTION_PICK_IMAGES, request.intent.action)
        assertEquals("image/*", request.intent.type)
        compose.runOnIdle {
            compose.activity.activityResultRegistry.dispatchResult(request.requestCode, Activity.RESULT_OK,
                Intent().setData(Uri.fromFile(source)))
        }
        compose.waitUntil(15_000) {
            compose.onAllNodes(hasTestTag("background-crop-save") and isEnabled()).fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithTag("background-crop-save").performClick()
        compose.waitUntil(15_000) { compose.onAllNodesWithTag("background-crop-square").fetchSemanticsNodes().isEmpty() }
        val key = requireNotNull(model.state.value.theme.background)
        assertNotNull(model.state.value.theme.backgroundSeed)
        assertEquals(FirstRunStep.APPEARANCE, guide.step())
        assertNotNull(com.kigtts.next.theme.AppearanceAssets(compose.activity).file(key))
        pageBackdrop.assertExists()
        compose.onNode(hasTestTag("secondary-card-backdrop") and hasAnyAncestor(hasTestTag("theme-palette-settings")),
            useUnmergedTree = true).assertExists()
        compose.onNodeWithTag("onboarding-next").performClick()
        awaitStep(guide, FirstRunStep.FEATURES)
        pageBackdrop.assertExists()
        compose.onNode(hasTestTag("secondary-card-backdrop") and hasAnyAncestor(hasTestTag("onboarding-features")),
            useUnmergedTree = true).assertExists()
        compose.runOnIdle { model.theme(model.state.value.theme.copy(secondaryPageBackground = false)) }
        pageBackdrop.assertDoesNotExist()
        cardBackdrops.assertCountEquals(0)
        compose.runOnIdle {
            model.theme(model.state.value.theme.copy(secondaryPageBackground = true))
            compose.activity.onBackPressedDispatcher.onBackPressed()
        }
        awaitStep(guide, FirstRunStep.APPEARANCE)
        compose.onNodeWithContentDescription("移除背景图片").performScrollTo().performClick()
        assertNull(model.state.value.theme.background)
        pageBackdrop.assertDoesNotExist()
    }

    @Test fun cursorAndQuickEditTipsAppearOnUseAndPersistTheirDismissalOrChoice() {
        val guide = FirstRunStore(compose.activity)
        val model = ViewModelProvider(compose.activity)[AppViewModel::class.java]
        clearPresetReceipt(model)
        val groupsBefore = model.categories.value.size
        val cardCountBefore = model.phrases.value.size
        FirstRunStep.entries.drop(1).dropLast(1).forEach { target ->
            compose.onNodeWithTag("onboarding-next").assertIsEnabled().performClick()
            awaitStep(guide, target)
        }
        compose.onNodeWithTag("onboarding-consent").performScrollTo().performClick()
        compose.onNodeWithTag("onboarding-next").performClick()
        awaitStep(guide, FirstRunStep.COMPLETE)
        compose.onNodeWithTag("speech-editor").assertIsDisplayed()
        assertEquals(listOf("常用", "拍照"), model.categories.value.drop(groupsBefore).map { it.substringBefore('(') })
        assertEquals(cardCountBefore + 14, model.phrases.value.size)
        compose.onNodeWithTag("home-tip-cursor").assertDoesNotExist()
        compose.runOnIdle { model.editing(true) }
        compose.onNodeWithTag("home-tip-cursor").assertDoesNotExist()
        compose.runOnIdle { model.text("今天想试试光标横条") }
        compose.waitUntil(5_000) { compose.onAllNodesWithTag("home-tip-cursor").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithText("在底部横条上左右滑，光标就跟着走").assertIsDisplayed()
        assertTipClearsAnchor("home-tip-cursor", "cursor-track")
        screenshot("cursor-tip")
        assertTrue(guide.seen(HomeTip.CURSOR))
        compose.onNodeWithText("知道了").performClick()
        compose.runOnIdle { model.editing(false) }
        compose.waitUntil(5_000) { compose.onAllNodesWithTag("home-tip-subtitle_menu").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithText("左上角的菜单里能改对齐、加粗，还能把这句话存成快捷文本").assertIsDisplayed()
        assertTipClearsAnchor("home-tip-subtitle_menu", "subtitle-toolbar-start")
        assertTrue(guide.seen(HomeTip.SUBTITLE_MENU))
        compose.onNode(hasText("知道了") and hasAnyAncestor(hasTestTag("home-tip-subtitle_menu"))).performClick()
        compose.runOnIdle { model.editing(true) }
        compose.onNodeWithTag("home-tip-cursor").assertDoesNotExist()
        compose.runOnIdle { model.editing(false); model.editQuickTexts() }
        compose.onNodeWithTag("quick-edit-done").assertIsDisplayed()
        compose.onNodeWithTag("home-tip-quick_edit").assertDoesNotExist()
        compose.onNodeWithTag("quick-edit-done").performClick()
        compose.waitUntil(5_000) { compose.onAllNodesWithTag("home-tip-quick_edit").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithText("长按快捷文本能编辑，按住拖动能排序。不想用了，去「操作反馈」关掉").assertIsDisplayed()
        assertTipClearsAnchor("home-tip-quick_edit", "dock-start")
        screenshot("quick-edit-tip")
        compose.onNodeWithText("开启").performClick()
        compose.waitForIdle()
        assertEquals(true, model.quickSort.enabled.value)
        assertTrue(guide.seen(HomeTip.QUICK_EDIT))
        compose.runOnIdle { model.editQuickTexts() }
        compose.onNodeWithTag("quick-edit-done").performClick()
        compose.onNodeWithTag("home-tip-quick_edit").assertDoesNotExist()
    }

    private fun clearPresetReceipt(model: AppViewModel) {
        // Separate guide scenarios share the Robolectric package's quick-text preferences.
        model.getApplication<android.app.Application>().getSharedPreferences("quick-phrases", 0)
            .edit().remove("plugin-receipts").commit()
    }

    private fun assertTipClearsAnchor(tipTag: String, anchorTag: String) {
        val tip = compose.onNodeWithTag(tipTag).assertIsDisplayed().fetchSemanticsNode().boundsInRoot
        val anchor = compose.onNodeWithTag(anchorTag, useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
        assertFalse("Tip ${tipTag} at ${tip} overlaps ${anchorTag} at ${anchor}", tip.overlaps(anchor))
    }

    private fun screenshot(step: String) = compose.onRoot().captureRoboImage("build/previews/onboarding-$step.png")

    private fun swipeForward() = compose.onNodeWithTag("onboarding-pages").performTouchInput {
        swipe(
            start = Offset(width * 0.85f, height * 0.93f),
            end = Offset(width * 0.15f, height * 0.93f),
            durationMillis = 370,
        )
    }

    private fun awaitStep(guide: FirstRunStore, step: FirstRunStep) {
        compose.waitUntil("onboarding advances to $step", 5_000) { guide.step() == step }
    }
}
