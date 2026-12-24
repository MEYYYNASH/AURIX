package com.example

import android.app.Application
import android.content.ComponentName
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import com.example.data.PreferencesManager
import com.example.playback.PlaybackService
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.RuleChain
import org.junit.rules.TestRule
import org.junit.runner.RunWith
import org.junit.runners.model.Statement
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class MainActivityLaunchTest {

  private val composeTestRule = createAndroidComposeRule<MainActivity>()

  private val robolectricServiceSetupRule = TestRule { base, _ ->
    object : Statement() {
      override fun evaluate() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val shadowApp = Shadows.shadowOf(app)
        shadowApp.setBindServiceCallsOnServiceConnectedDirectly(false)
        shadowApp.declareComponentUnbindable(ComponentName(app, PlaybackService::class.java))
        base.evaluate()
      }
    }
  }

  @get:Rule
  val ruleChain: RuleChain = RuleChain
    .outerRule(robolectricServiceSetupRule)
    .around(composeTestRule)

  @Test
  fun coldLaunch_onboardingFalse_rendersWithoutCrash() {
    composeTestRule.waitForIdle()
    composeTestRule.mainClock.advanceTimeBy(3000)
    composeTestRule.waitForIdle()
    assertTrue(true)
  }

  @Test
  fun returningUser_homeWithWhatsNewSheet_rendersWithoutCrash() = runBlocking {
    val app = ApplicationProvider.getApplicationContext<Application>()
    val prefs = PreferencesManager(app)
    prefs.setOnboardingCompleted(true)
    prefs.setLastSeenVersionCode(10801L)

    composeTestRule.activityRule.scenario.onActivity { activity ->
      activity.recreate()
    }
    composeTestRule.waitForIdle()
    composeTestRule.mainClock.advanceTimeBy(3000)
    composeTestRule.waitForIdle()
    assertTrue(true)
  }

  @Test
  fun khmerLocale_homeAndWhatsNew_rendersWithoutCrash() = runBlocking {
    val app = ApplicationProvider.getApplicationContext<Application>()
    val prefs = PreferencesManager(app)
    prefs.setOnboardingCompleted(true)
    prefs.setLanguage("km")
    prefs.setNavStyle("blur")
    prefs.setLastSeenVersionCode(0L)

    composeTestRule.activityRule.scenario.onActivity { activity ->
      activity.recreate()
    }
    composeTestRule.waitForIdle()
    composeTestRule.mainClock.advanceTimeBy(3000)
    composeTestRule.waitForIdle()
    assertTrue(true)
  }

  @Test
  fun navigateAllMainTabs_enAndKm_rendersWithoutCrash() = runBlocking {
    val app = ApplicationProvider.getApplicationContext<Application>()
    val prefs = PreferencesManager(app)
    prefs.setOnboardingCompleted(true)
    prefs.setLastSeenVersionCode(10900L)

    listOf("en", "km").forEach { lang ->
      prefs.setLanguage(lang)
      composeTestRule.activityRule.scenario.onActivity { activity ->
        activity.recreate()
      }
      composeTestRule.waitForIdle()
      composeTestRule.mainClock.advanceTimeBy(3000)
      composeTestRule.waitForIdle()

      listOf("home", "search", "library", "settings").forEach { tabKey ->
        val nodes = composeTestRule.onAllNodes(androidx.compose.ui.test.hasTestTag("nav_tab_$tabKey")).fetchSemanticsNodes()
        if (nodes.isNotEmpty()) {
          composeTestRule.onNode(androidx.compose.ui.test.hasTestTag("nav_tab_$tabKey")).performClick()
          composeTestRule.waitForIdle()
        }
      }
    }
    assertTrue(true)
  }

  @Test
  fun libraryAndSettingsGlassOverlays_clickWithoutCrash() = runBlocking {
    val app = ApplicationProvider.getApplicationContext<Application>()
    val prefs = PreferencesManager(app)
    prefs.setOnboardingCompleted(true)
    prefs.setLanguage("en")
    prefs.setLastSeenVersionCode(21500L)

    composeTestRule.activityRule.scenario.onActivity { activity ->
      activity.recreate()
    }
    composeTestRule.waitForIdle()
    composeTestRule.mainClock.advanceTimeBy(1500)
    composeTestRule.waitForIdle()

    // 1) Navigate to Library tab
    composeTestRule.onNode(androidx.compose.ui.test.hasTestTag("nav_tab_library")).performClick()
    composeTestRule.waitForIdle()
    composeTestRule.mainClock.advanceTimeBy(600)
    composeTestRule.waitForIdle()

    // 2) Click Select pill -> mounts LibraryMultiSelectActionBar (previously crashed with Haze cycle on API 31+)
    composeTestRule.onNode(androidx.compose.ui.test.hasTestTag("library_multiselect_toggle_button")).performClick()
    composeTestRule.waitForIdle()
    composeTestRule.mainClock.advanceTimeBy(500)
    composeTestRule.waitForIdle()

    assertTrue(
      "Multi-select action bar should be displayed after clicking Select",
      composeTestRule.onAllNodes(androidx.compose.ui.test.hasTestTag("library_multiselect_bar")).fetchSemanticsNodes().isNotEmpty()
    )
    composeTestRule.onNode(androidx.compose.ui.test.hasTestTag("multiselect_select_all")).performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNode(androidx.compose.ui.test.hasTestTag("multiselect_cancel")).performClick()
    composeTestRule.waitForIdle()
    composeTestRule.mainClock.advanceTimeBy(500)
    composeTestRule.waitForIdle()

    // 3) Click Filter/Tools button -> mounts LibraryToolsCrystalGlassPopover (previously crashed with Haze cycle)
    composeTestRule.onNode(androidx.compose.ui.test.hasTestTag("library_tools_menu_button")).performClick()
    composeTestRule.waitForIdle()
    composeTestRule.mainClock.advanceTimeBy(500)
    composeTestRule.waitForIdle()

    assertTrue(
      "Filter glass menu should be displayed after clicking Filter button",
      composeTestRule.onAllNodes(androidx.compose.ui.test.hasTestTag("library_tools_glass_menu")).fetchSemanticsNodes().isNotEmpty()
    )
    // Tap menu item to close popover cleanly
    composeTestRule.onNode(androidx.compose.ui.test.hasTestTag("library_multiselect_menu_item")).performClick()
    composeTestRule.waitForIdle()
    composeTestRule.mainClock.advanceTimeBy(500)
    composeTestRule.waitForIdle()
    if (composeTestRule.onAllNodes(androidx.compose.ui.test.hasTestTag("multiselect_cancel")).fetchSemanticsNodes().isNotEmpty()) {
      composeTestRule.onNode(androidx.compose.ui.test.hasTestTag("multiselect_cancel")).performClick()
      composeTestRule.waitForIdle()
      composeTestRule.mainClock.advanceTimeBy(400)
      composeTestRule.waitForIdle()
    }

    // 3b) Open Filter -> Find Official Covers -> mounts OfficialCoverFinderSheet
    composeTestRule.onNode(androidx.compose.ui.test.hasTestTag("library_tools_menu_button")).performClick()
    composeTestRule.waitForIdle()
    composeTestRule.mainClock.advanceTimeBy(450)
    composeTestRule.waitForIdle()
    composeTestRule.onNode(androidx.compose.ui.test.hasTestTag("library_find_covers_menu_item")).performClick()
    composeTestRule.waitForIdle()
    composeTestRule.mainClock.advanceTimeBy(500)
    composeTestRule.waitForIdle()
    assertTrue(
      "Official Cover Finder sheet should be displayed",
      composeTestRule.onAllNodes(androidx.compose.ui.test.hasTestTag("official_cover_finder_sheet")).fetchSemanticsNodes().isNotEmpty()
    )
    composeTestRule.onNode(androidx.compose.ui.test.hasTestTag("cover_finder_quality_3000")).performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNode(androidx.compose.ui.test.hasTestTag("cover_finder_include_existing_toggle")).performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNode(androidx.compose.ui.test.hasTestTag("cover_finder_close_button")).performClick()
    composeTestRule.waitForIdle()
    composeTestRule.mainClock.advanceTimeBy(450)
    composeTestRule.waitForIdle()

    // 4) Click Sync button
    composeTestRule.onNode(androidx.compose.ui.test.hasTestTag("library_sync_button")).performClick()
    composeTestRule.waitForIdle()

    // 5) Switch to Albums tab and open Create Album sheet -> mounts CreateAlbumBottomSheetOverlay
    composeTestRule.onNode(androidx.compose.ui.test.hasTestTag("library_tab_albums")).performClick()
    composeTestRule.waitForIdle()
    composeTestRule.mainClock.advanceTimeBy(500)
    composeTestRule.waitForIdle()
    val createBtnTag = if (
      composeTestRule.onAllNodes(androidx.compose.ui.test.hasTestTag("library_create_album_button")).fetchSemanticsNodes().isNotEmpty()
    ) {
      "library_create_album_button"
    } else {
      "empty_create_album_button"
    }
    composeTestRule.mainClock.autoAdvance = false
    composeTestRule.onNode(androidx.compose.ui.test.hasTestTag(createBtnTag)).performClick()
    repeat(40) {
      composeTestRule.mainClock.advanceTimeByFrame()
    }
    assertTrue(
      "Create Album sheet should mount cleanly",
      composeTestRule.onAllNodes(androidx.compose.ui.test.hasTestTag("create_album_title_input")).fetchSemanticsNodes().isNotEmpty()
    )
    composeTestRule.onNode(androidx.compose.ui.test.hasTestTag("create_album_cancel_button")).performClick()
    repeat(35) {
      composeTestRule.mainClock.advanceTimeByFrame()
    }
    composeTestRule.mainClock.autoAdvance = true
    composeTestRule.waitForIdle()

    // 6) Navigate to Settings and click Glass Style & Glass Tint selectors
    composeTestRule.onNode(androidx.compose.ui.test.hasTestTag("nav_tab_settings")).performClick()
    composeTestRule.waitForIdle()
    composeTestRule.mainClock.advanceTimeBy(600)
    composeTestRule.waitForIdle()

    val lyricsCategoryPill = composeTestRule.onAllNodes(androidx.compose.ui.test.hasTestTag("settings_category_lyrics")).fetchSemanticsNodes()
    if (lyricsCategoryPill.isNotEmpty()) {
      composeTestRule.onNode(androidx.compose.ui.test.hasTestTag("settings_category_lyrics")).performClick()
      composeTestRule.waitForIdle()
      composeTestRule.onNode(androidx.compose.ui.test.hasTestTag("settings_category_all")).performClick()
      composeTestRule.waitForIdle()
    }

    val glassHeaderNodes = composeTestRule.onAllNodes(androidx.compose.ui.test.hasTestTag("settings_section_header_glass")).fetchSemanticsNodes()
    if (glassHeaderNodes.isNotEmpty()) {
      if (composeTestRule.onAllNodes(androidx.compose.ui.test.hasTestTag("settings_glass_style_frosted")).fetchSemanticsNodes().isEmpty()) {
        composeTestRule.onNode(androidx.compose.ui.test.hasTestTag("settings_section_header_glass")).performClick()
        composeTestRule.waitForIdle()
        composeTestRule.mainClock.advanceTimeBy(500)
        composeTestRule.waitForIdle()
      }
      listOf("frosted", "smoked", "prism", "clear").forEach { styleId ->
        val styleNodes = composeTestRule.onAllNodes(androidx.compose.ui.test.hasTestTag("settings_glass_style_$styleId")).fetchSemanticsNodes()
        if (styleNodes.isNotEmpty()) {
          composeTestRule.onNode(androidx.compose.ui.test.hasTestTag("settings_glass_style_$styleId")).performClick()
          composeTestRule.waitForIdle()
        }
      }
      listOf("cyan", "auto").forEach { tintId ->
        val tintNodes = composeTestRule.onAllNodes(androidx.compose.ui.test.hasTestTag("settings_glass_tint_$tintId")).fetchSemanticsNodes()
        if (tintNodes.isNotEmpty()) {
          composeTestRule.onNode(androidx.compose.ui.test.hasTestTag("settings_glass_tint_$tintId")).performClick()
          composeTestRule.waitForIdle()
        }
      }
    }
    assertTrue(true)
  }
}
