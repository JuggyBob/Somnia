package com.example

import android.content.Context
import android.view.View
import android.widget.FrameLayout
import android.widget.TextView
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Bookmarks
import androidx.compose.material.icons.outlined.GraphicEq
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.rounded.Bookmarks
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipe
import androidx.compose.ui.unit.LayoutDirection
import androidx.test.core.app.ApplicationProvider
import com.example.data.BuiltInPresets
import com.example.data.PresetQrCodec
import com.example.data.PresetShareCodec
import com.example.model.AppSettings
import com.example.model.MixPreset
import com.example.model.SoundLayer
import com.example.model.SoundType
import com.example.system.SomniaMixWidgetProvider
import com.example.system.SomniaPresetsWidgetProvider
import com.example.system.SomniaWidgetPrefs
import com.example.system.WidgetRenderSnapshot
import com.example.ui.navigation.FloatingBottomNavBar
import com.example.ui.navigation.FloatingNavItem
import com.example.ui.navigation.resolveNavIndexForX
import com.example.ui.onboarding.OnboardingScreen
import com.example.ui.theme.SomniaTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class SomniaNewFeaturesRobolectricTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun `qr bitmap and poster card roundtrip cleanly via ZXing`() {
        val preset = BuiltInPresets.all.first()
        val payload = PresetShareCodec.encodeQrPayload(listOf(preset))
        assertNotNull(payload)

        val qrBitmap = PresetQrCodec.encodeQrBitmap(payload!!, sizePx = 420)
        val decodedRaw = PresetQrCodec.decodeQrFromBitmap(qrBitmap)
        assertEquals(payload, decodedRaw)
        qrBitmap.recycle()

        val cardBitmap = PresetQrCodec.encodeQrCardBitmap(
            payload = payload,
            title = preset.name,
            subtitle = "Sleep mix",
            brandLabel = "Somnia",
            cardWidthPx = 640
        )
        val decodedCard = PresetQrCodec.decodeQrFromBitmap(cardBitmap)
        assertEquals(payload, decodedCard)
        cardBitmap.recycle()

        val imported = PresetShareCodec.decodeBackup(decodedCard!!)
        assertTrue(imported.isSuccess)
        assertEquals(preset.name, imported.getOrThrow().mixPresets.first().name)
    }

    @Test
    fun `mix and presets widgets inflate cleanly and paginate beyond 6 presets`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val manyPresets = (1..11).map { idx ->
            MixPreset(
                id = "custom_$idx",
                name = "Night Mix $idx",
                description = "",
                layers = listOf(SoundLayer(type = SoundType.RAIN, volume = 0.7f)),
                isBuiltIn = false
            )
        }
        val snap = WidgetRenderSnapshot(
            localized = context,
            title = "Night Mix 1",
            subtitle = "Playing · 1 layer",
            isPlaying = true,
            hasLayers = true,
            activePresetId = "custom_1",
            allPresets = manyPresets
        )

        val widgetId = 777
        SomniaWidgetPrefs.setPage(context, widgetId, 1)

        val parent = FrameLayout(context)
        val mixLargeViews = SomniaMixWidgetProvider.buildLarge(context, widgetId, snap)
        val mixLargeRoot = mixLargeViews.apply(context, parent)
        assertNotNull(mixLargeRoot.findViewById(R.id.widget_preset_1))
        assertEquals(
            "Night Mix 7",
            mixLargeRoot.findViewById<TextView>(R.id.widget_preset_1).text.toString()
        )
        assertEquals(View.VISIBLE, mixLargeRoot.findViewById<View>(R.id.widget_footer_row).visibility)
        assertEquals(
            "2 / 2",
            mixLargeRoot.findViewById<TextView>(R.id.widget_page_indicator).text.toString()
        )

        val presetsLargeViews = SomniaPresetsWidgetProvider.buildLarge(context, widgetId, snap)
        val presetsLargeRoot = presetsLargeViews.apply(context, parent)
        // Page 1 with 8 items per page shows presets 9, 10, 11 -> rows 3 and 4 should collapse with GONE.
        assertEquals(
            "Night Mix 9",
            presetsLargeRoot.findViewById<TextView>(R.id.widget_preset_1).text.toString()
        )
        assertEquals(View.VISIBLE, presetsLargeRoot.findViewById<View>(R.id.widget_presets_row_1).visibility)
        assertEquals(View.VISIBLE, presetsLargeRoot.findViewById<View>(R.id.widget_presets_row_2).visibility)
        assertEquals(View.GONE, presetsLargeRoot.findViewById<View>(R.id.widget_presets_row_3).visibility)
        assertEquals(View.GONE, presetsLargeRoot.findViewById<View>(R.id.widget_presets_row_4).visibility)

        // Verify each widget size variant keeps distinct EXTRA_PAGE_SIZE values without PendingIntent collision.
        // Using INVALID_APPWIDGET_ID records the real broadcast intent without spawning post-test IO updates.
        val probeId = android.appwidget.AppWidgetManager.INVALID_APPWIDGET_ID
        val shadowApp = org.robolectric.Shadows.shadowOf(context as android.app.Application)
        SomniaMixWidgetProvider.buildMedium(context, probeId, snap).apply(context, parent)
            .findViewById<View>(R.id.widget_page_next_btn).performClick()
        SomniaMixWidgetProvider.buildLarge(context, probeId, snap).apply(context, parent)
            .findViewById<View>(R.id.widget_page_next_btn).performClick()
        SomniaPresetsWidgetProvider.buildCompact(context, probeId, snap).apply(context, parent)
            .findViewById<View>(R.id.widget_page_next_btn).performClick()
        SomniaPresetsWidgetProvider.buildWide(context, probeId, snap).apply(context, parent)
            .findViewById<View>(R.id.widget_page_next_btn).performClick()
        SomniaPresetsWidgetProvider.buildLarge(context, probeId, snap).apply(context, parent)
            .findViewById<View>(R.id.widget_page_next_btn).performClick()

        val allPageSizes = shadowApp.broadcastIntents
            .filter { it.action == "com.example.somnia.ACTION_WIDGET_PAGE_NEXT" }
            .map { it.getIntExtra("extra_widget_page_size", -1) }
        assertTrue(
            "Expected distinct pager page sizes (3, 4, 6, and 8), got $allPageSizes",
            allPageSizes.containsAll(listOf(3, 4, 6, 8))
        )

        SomniaWidgetPrefs.clearWidget(context, widgetId)
        assertEquals(0, SomniaWidgetPrefs.getPage(context, widgetId))
    }

    @Test
    fun `floating bottom nav bar switches tabs on tap and finger drag release`() {
        var selected by mutableIntStateOf(0)
        val items = listOf(
            FloatingNavItem("Mix", Icons.Rounded.GraphicEq, Icons.Outlined.GraphicEq, "nav_mix"),
            FloatingNavItem("Presets", Icons.Rounded.Bookmarks, Icons.Outlined.Bookmarks, "nav_presets"),
            FloatingNavItem("Settings", Icons.Rounded.Settings, Icons.Outlined.Settings, "nav_settings")
        )

        composeRule.setContent {
            SomniaTheme(settings = AppSettings(expressiveAnimations = false)) {
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                    FloatingBottomNavBar(
                        items = items,
                        selectedIndex = selected,
                        onSelectIndex = { selected = it }
                    )
                }
            }
        }
        composeRule.waitForIdle()

        // Tap Presets tab
        composeRule.onNodeWithTag("nav_presets").performClick()
        composeRule.waitForIdle()
        assertEquals(1, selected)

        // Drag horizontally from left side to right side across navbar and release -> Settings (index 2)
        composeRule.onNodeWithTag("floating_bottom_nav").performTouchInput {
            swipe(
                start = Offset(width * 0.16f, height * 0.5f),
                end = Offset(width * 0.86f, height * 0.5f),
                durationMillis = 250
            )
        }
        composeRule.waitForIdle()
        assertEquals(2, selected)

        // Drag back from right to left -> Mix (index 0)
        composeRule.onNodeWithTag("floating_bottom_nav").performTouchInput {
            swipe(
                start = Offset(width * 0.85f, height * 0.5f),
                end = Offset(width * 0.12f, height * 0.5f),
                durationMillis = 250
            )
        }
        composeRule.waitForIdle()
        assertEquals(0, selected)

        // Verify RTL mapping helper
        assertEquals(2, resolveNavIndexForX(x = 10f, totalWidth = 300f, itemCount = 3, isRtl = true))
        assertEquals(0, resolveNavIndexForX(x = 290f, totalWidth = 300f, itemCount = 3, isRtl = true))
    }

    @Test
    fun `all 82 sound types resolve non-empty title and description resources`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        for (type in SoundType.entries) {
            val title = context.getString(type.titleRes)
            val desc = context.getString(type.descriptionRes)
            assertTrue("Empty title for $type", title.isNotBlank())
            assertTrue("Empty description for $type", desc.isNotBlank())
        }
    }

    @Test
    fun `onboarding supports next previous get started and skip`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        var finishCalls = 0

        composeRule.setContent {
            SomniaTheme(settings = AppSettings(expressiveAnimations = false)) {
                OnboardingScreen(onFinish = { finishCalls++ })
            }
        }
        composeRule.waitForIdle()

        // Page 1 visible
        composeRule.onNodeWithText(context.getString(R.string.onboarding_title_1)).assertIsDisplayed()
        composeRule.onNodeWithTag("onboarding_skip_button").assertIsDisplayed()

        // Next -> Page 2
        composeRule.onNodeWithTag("onboarding_next_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText(context.getString(R.string.onboarding_title_2)).assertIsDisplayed()

        // Previous -> Page 1
        composeRule.onNodeWithTag("onboarding_prev_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText(context.getString(R.string.onboarding_title_1)).assertIsDisplayed()

        // Advance to Page 3 and tap Get started
        composeRule.onNodeWithTag("onboarding_next_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("onboarding_next_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText(context.getString(R.string.onboarding_title_3)).assertIsDisplayed()

        composeRule.onNodeWithTag("onboarding_next_button").performClick()
        composeRule.waitForIdle()
        assertEquals(1, finishCalls)

        // Skip also invokes onFinish immediately
        composeRule.onNodeWithTag("onboarding_prev_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("onboarding_skip_button").performClick()
        composeRule.waitForIdle()
        assertEquals(2, finishCalls)
    }
}
