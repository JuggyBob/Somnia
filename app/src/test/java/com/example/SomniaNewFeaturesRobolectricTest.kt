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
    fun `mix and presets widgets inflate cleanly, preserve page across responsive sizes, and scroll all presets`() {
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
        // Regression guard: Android 12+ builds Compact & Wide (presetCount = 0) in the same pass as Medium/Large.
        SomniaMixWidgetProvider.buildCompact(context, widgetId, snap).apply(context, parent)
        SomniaMixWidgetProvider.buildWide(context, widgetId, snap).apply(context, parent)
        SomniaMixWidgetProvider.buildMedium(context, widgetId, snap).apply(context, parent)
        assertEquals(
            "Building Compact/Wide/Medium must not reset saved page index",
            1,
            SomniaWidgetPrefs.getPage(context, widgetId)
        )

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
        // 11 presets on page 2 fills 5 presets + Surprise across both rows.
        assertEquals(View.VISIBLE, mixLargeRoot.findViewById<View>(R.id.widget_presets_row_2).visibility)
        assertEquals(
            "Night Mix 10",
            mixLargeRoot.findViewById<TextView>(R.id.widget_preset_4).text.toString()
        )
        // With 8 presets, page 2 only fills row 1 (2 presets + Surprise) -> empty row 2 stays INVISIBLE.
        val snap8 = snap.copy(allPresets = manyPresets.take(8))
        val mixLarge8Root = SomniaMixWidgetProvider.buildLarge(context, widgetId, snap8).apply(context, parent)
        assertEquals(View.INVISIBLE, mixLarge8Root.findViewById<View>(R.id.widget_presets_row_2).visibility)

        // Verify Somnia Presets variants inflate a scrollable GridView (never squished static rows).
        val presetsCompactRoot = SomniaPresetsWidgetProvider.buildCompact(context, widgetId, snap).apply(context, parent)
        val presetsWideRoot = SomniaPresetsWidgetProvider.buildWide(context, widgetId, snap).apply(context, parent)
        val presetsLargeRoot = SomniaPresetsWidgetProvider.buildLarge(context, widgetId, snap).apply(context, parent)
        assertTrue(presetsCompactRoot.findViewById<View>(R.id.widget_presets_grid) is android.widget.GridView)
        assertTrue(presetsWideRoot.findViewById<View>(R.id.widget_presets_grid) is android.widget.GridView)
        val largeGrid = presetsLargeRoot.findViewById<android.widget.GridView>(R.id.widget_presets_grid)
        presetsLargeRoot.measure(
            View.MeasureSpec.makeMeasureSpec(360, View.MeasureSpec.EXACTLY),
            View.MeasureSpec.makeMeasureSpec(240, View.MeasureSpec.EXACTLY)
        )
        presetsLargeRoot.layout(0, 0, 360, 240)
        assertEquals(3, largeGrid.numColumns)
        assertEquals(View.VISIBLE, presetsLargeRoot.findViewById<View>(R.id.widget_footer_row).visibility)
        assertEquals(View.VISIBLE, presetsLargeRoot.findViewById<View>(R.id.widget_stop_btn).visibility)

        // Verify RemoteViewsFactory exposes all 11 presets + Surprise pill with fixed-height item layout.
        val factory = com.example.system.SomniaPresetsRemoteViewsFactory(context, widgetId)
        factory.loadFromSnapshot(snap)
        assertEquals(12, factory.count)
        val firstItemView = factory.getViewAt(0).apply(context, parent) as TextView
        assertEquals("Night Mix 1", firstItemView.text.toString())
        val lastItemView = factory.getViewAt(11).apply(context, parent) as TextView
        assertEquals(context.getString(R.string.widget_surprise), lastItemView.text.toString())

        // Verify static picker preview inflates cleanly.
        val previewRoot = android.widget.RemoteViews(context.packageName, R.layout.somnia_presets_widget_preview)
            .apply(context, parent)
        assertNotNull(previewRoot.findViewById(R.id.widget_root))

        // Verify Mix widget pager arrows emit distinct URIs and page sizes (3 and 6).
        val probeId = android.appwidget.AppWidgetManager.INVALID_APPWIDGET_ID
        val shadowApp = org.robolectric.Shadows.shadowOf(context as android.app.Application)
        SomniaMixWidgetProvider.buildMedium(context, probeId, snap).apply(context, parent)
            .findViewById<View>(R.id.widget_page_next_btn).performClick()
        SomniaMixWidgetProvider.buildLarge(context, probeId, snap).apply(context, parent)
            .findViewById<View>(R.id.widget_page_prev_btn).performClick()
        SomniaMixWidgetProvider.buildLarge(context, probeId, snap).apply(context, parent)
            .findViewById<View>(R.id.widget_page_next_btn).performClick()

        val pagerIntents = shadowApp.broadcastIntents.filter {
            it.action == "com.example.somnia.ACTION_WIDGET_PAGE_NEXT" ||
                it.action == "com.example.somnia.ACTION_WIDGET_PAGE_PREV"
        }
        val allPageSizes = pagerIntents.map { it.getIntExtra("extra_widget_page_size", -1) }
        assertTrue("Expected page sizes 3 and 6, got $allPageSizes", allPageSizes.containsAll(listOf(3, 6)))
        assertEquals(
            "Expected distinct intent data URIs for every arrow action/size",
            pagerIntents.size,
            pagerIntents.map { it.dataString }.toSet().size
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
