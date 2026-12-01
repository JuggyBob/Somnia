package com.example.ui.settings

import androidx.annotation.DrawableRes
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.AppLocaleManager
import com.example.model.AccentOption
import com.example.model.AppLanguage
import com.example.model.AppSettings
import com.example.model.ThemeMode
import com.example.ui.components.SettingsToggleRow
import com.example.ui.theme.LocalExpressiveAnimations
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppearanceSettingsScreen(
    settings: AppSettings,
    onBack: () -> Unit,
    onLanguageChange: (AppLanguage) -> Unit,
    onThemeModeChange: (ThemeMode) -> Unit,
    onAccentOptionChange: (AccentOption) -> Unit,
    onCustomAccentChange: (Long) -> Unit,
    onOpenFontPicker: () -> Unit,
    onExpressiveAnimationsChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var showLanguageSheet by remember { mutableStateOf(false) }
    var showThemeDialog by remember { mutableStateOf(false) }
    var showAccentDialog by remember { mutableStateOf(false) }

    val resolvedSystemLanguage = remember(context, settings.appLanguage) {
        AppLocaleManager.resolvedSystemLanguage(context)
    }
    val languageRowLabel = if (settings.appLanguage == AppLanguage.SYSTEM) {
        stringResource(R.string.settings_language_row_system, resolvedSystemLanguage.nativeName)
    } else {
        settings.appLanguage.nativeName
    }
    val languageRowFlag = settings.appLanguage.flagDrawableRes ?: resolvedSystemLanguage.flagDrawableRes

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.settings_appearance)) },
                navigationIcon = {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("appearance_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = stringResource(R.string.action_back)
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent)
            )
        },
        modifier = modifier.fillMaxSize()
    ) { innerPadding ->
        Box(
            contentAlignment = Alignment.TopCenter,
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(horizontal = 16.dp)
        ) {
            LazyColumn(
                contentPadding = PaddingValues(top = 6.dp, bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier
                    .widthIn(max = 600.dp)
                    .fillMaxSize()
                    .testTag("appearance_settings_list")
            ) {
                item(key = "language_row") {
                    ResponsiveChoiceRow(
                        title = stringResource(R.string.settings_language),
                        valueLabel = languageRowLabel,
                        previewFlagRes = languageRowFlag,
                        onClick = { showLanguageSheet = true },
                        testTag = "settings_language_row"
                    )
                }

                item(key = "theme_row") {
                    ResponsiveChoiceRow(
                        title = stringResource(R.string.settings_theme),
                        valueLabel = stringResource(settings.themeMode.labelRes),
                        onClick = { showThemeDialog = true },
                        testTag = "settings_theme_row"
                    )
                }

                item(key = "accent_row") {
                    ResponsiveChoiceRow(
                        title = stringResource(R.string.settings_accent_color),
                        valueLabel = stringResource(settings.accentOption.labelRes),
                        previewColor = Color(settings.effectiveAccentArgb.toInt()),
                        onClick = { showAccentDialog = true },
                        testTag = "settings_accent_row"
                    )
                }

                item(key = "font_row") {
                    ResponsiveChoiceRow(
                        title = stringResource(R.string.settings_font),
                        valueLabel = settings.appFont.displayName,
                        onClick = onOpenFontPicker,
                        testTag = "settings_font_row"
                    )
                }

                item(key = "expressive_motion_row") {
                    SettingsToggleRow(
                        title = stringResource(R.string.settings_expressive_motion),
                        subtitle = stringResource(R.string.settings_expressive_motion_desc),
                        checked = settings.expressiveAnimations,
                        onCheckedChange = onExpressiveAnimationsChange,
                        testTag = "switch_expressive_motion"
                    )
                }
            }
        }
    }

    if (showLanguageSheet) {
        LanguagePickerSheet(
            currentLanguage = settings.appLanguage,
            resolvedSystemLanguage = resolvedSystemLanguage,
            onSelectLanguage = { chosen ->
                showLanguageSheet = false
                onLanguageChange(chosen)
            },
            onDismiss = { showLanguageSheet = false }
        )
    }

    if (showThemeDialog) {
        ThemePickerDialog(
            current = settings.themeMode,
            onSelect = { mode ->
                showThemeDialog = false
                onThemeModeChange(mode)
            },
            onDismiss = { showThemeDialog = false }
        )
    }

    if (showAccentDialog) {
        AccentPickerDialog(
            currentOption = settings.accentOption,
            customAccentArgb = settings.customAccentArgb,
            onSelectPreset = { option ->
                showAccentDialog = false
                onAccentOptionChange(option)
            },
            onApplyCustom = { argb ->
                showAccentDialog = false
                onCustomAccentChange(argb)
            },
            onDismiss = { showAccentDialog = false }
        )
    }
}

@Composable
private fun ResponsiveChoiceRow(
    title: String,
    valueLabel: String,
    onClick: () -> Unit,
    testTag: String,
    previewColor: Color? = null,
    @DrawableRes previewFlagRes: Int? = null
) {
    val fontScale = LocalDensity.current.fontScale

    Surface(
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = Modifier
            .fillMaxWidth()
            .testTag(testTag)
    ) {
        BoxWithConstraints(
            contentAlignment = Alignment.CenterStart,
            modifier = Modifier
                .fillMaxWidth()
                .defaultMinSize(minHeight = 64.dp)
                .clickable(onClick = onClick)
                .padding(horizontal = 16.dp, vertical = 14.dp)
        ) {
            val availableWidth = maxWidth
            val stackVertically = availableWidth < 310.dp || fontScale > 1.25f
            if (stackVertically) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(
                            text = title,
                            style = MaterialTheme.typography.titleMedium
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            if (previewColor != null) {
                                ColorPreviewDot(previewColor)
                            }
                            if (previewFlagRes != null) {
                                FlagBadge(drawableRes = previewFlagRes, compact = true)
                            }
                            Text(
                                text = valueLabel,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Icon(
                        imageVector = Icons.Rounded.ChevronRight,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp)
                    )
                }
            } else {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.End,
                        modifier = Modifier.widthIn(max = availableWidth * 0.56f)
                    ) {
                        if (previewColor != null) {
                            ColorPreviewDot(previewColor)
                            Spacer(modifier = Modifier.width(8.dp))
                        }
                        if (previewFlagRes != null) {
                            FlagBadge(drawableRes = previewFlagRes, compact = true)
                            Spacer(modifier = Modifier.width(8.dp))
                        }
                        Text(
                            text = valueLabel,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.primary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Icon(
                            imageVector = Icons.Rounded.ChevronRight,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun LanguagePickerSheet(
    currentLanguage: AppLanguage,
    resolvedSystemLanguage: AppLanguage,
    onSelectLanguage: (AppLanguage) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = Modifier.testTag("language_picker_sheet")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 16.dp)
                .padding(bottom = 18.dp)
        ) {
            Text(
                text = stringResource(R.string.settings_language_picker_title),
                style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.padding(horizontal = 4.dp, vertical = 6.dp)
            )
            Spacer(modifier = Modifier.height(6.dp))

            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(bottom = 12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                item(key = "system_default") {
                    val isSelected = currentLanguage == AppLanguage.SYSTEM
                    LanguageOptionRow(
                        label = stringResource(R.string.settings_language_system_default),
                        subtitle = stringResource(
                            R.string.settings_language_follows_device,
                            resolvedSystemLanguage.nativeName
                        ),
                        flagDrawableRes = null,
                        isSelected = isSelected,
                        onClick = { onSelectLanguage(AppLanguage.SYSTEM) },
                        testTag = "language_option_system"
                    )
                }

                items(
                    items = AppLanguage.selectableLanguages,
                    key = { it.name }
                ) { language ->
                    LanguageOptionRow(
                        label = language.nativeName,
                        subtitle = null,
                        flagDrawableRes = language.flagDrawableRes,
                        isSelected = currentLanguage == language,
                        onClick = { onSelectLanguage(language) },
                        testTag = "language_option_${language.name.lowercase()}"
                    )
                }
            }
        }
    }
}

@Composable
private fun LanguageOptionRow(
    label: String,
    subtitle: String?,
    @DrawableRes flagDrawableRes: Int?,
    isSelected: Boolean,
    onClick: () -> Unit,
    testTag: String
) {
    val containerColor = if (isSelected) {
        MaterialTheme.colorScheme.surfaceContainerHigh
    } else {
        MaterialTheme.colorScheme.surfaceContainer
    }
    val borderStroke = if (isSelected) {
        BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.85f))
    } else {
        BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.3f))
    }

    Surface(
        shape = MaterialTheme.shapes.medium,
        color = containerColor,
        border = borderStroke,
        modifier = Modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.medium)
            .clickable(role = Role.RadioButton, onClick = onClick)
            .semantics { selected = isSelected }
            .testTag(testTag)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .defaultMinSize(minHeight = 56.dp)
                .padding(horizontal = 14.dp, vertical = 12.dp)
        ) {
            if (flagDrawableRes != null) {
                FlagBadge(drawableRes = flagDrawableRes, compact = false)
            } else {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(width = 32.dp, height = 22.dp)
                        .clip(RoundedCornerShape(4.dp))
                        .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f))
                        .border(
                            width = 0.75.dp,
                            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f),
                            shape = RoundedCornerShape(4.dp)
                        )
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Language,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.size(15.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.width(14.dp))

            Column(
                verticalArrangement = Arrangement.spacedBy(2.dp),
                modifier = Modifier.weight(1f)
            ) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.bodyLarge.copy(
                        fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal
                    ),
                    color = if (isSelected) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.onSurface
                    }
                )
                if (!subtitle.isNullOrBlank()) {
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            if (isSelected) {
                Spacer(modifier = Modifier.width(10.dp))
                Icon(
                    imageVector = Icons.Rounded.Check,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}

@Composable
private fun FlagBadge(
    @DrawableRes drawableRes: Int,
    compact: Boolean
) {
    val width = if (compact) 22.dp else 32.dp
    val height = if (compact) 15.dp else 22.dp
    val radius = if (compact) 3.dp else 4.dp

    Image(
        painter = painterResource(drawableRes),
        contentDescription = null,
        contentScale = ContentScale.Crop,
        modifier = Modifier
            .size(width = width, height = height)
            .clip(RoundedCornerShape(radius))
            .border(
                width = 0.75.dp,
                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f),
                shape = RoundedCornerShape(radius)
            )
    )
}

@Composable
private fun ColorPreviewDot(color: Color) {
    Box(
        modifier = Modifier
            .size(18.dp)
            .clip(CircleShape)
            .background(color)
            .border(
                width = 1.dp,
                color = MaterialTheme.colorScheme.outline.copy(alpha = 0.5f),
                shape = CircleShape
            )
    )
}

@Composable
private fun ThemePickerDialog(
    current: ThemeMode,
    onSelect: (ThemeMode) -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.settings_theme)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                ThemeMode.entries.forEach { mode ->
                    val selected = mode == current
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { onSelect(mode) }
                            .padding(horizontal = 4.dp, vertical = 10.dp)
                            .testTag("theme_option_${mode.name.lowercase()}")
                    ) {
                        RadioButton(
                            selected = selected,
                            onClick = { onSelect(mode) }
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stringResource(mode.labelRes),
                                style = MaterialTheme.typography.bodyLarge
                            )
                            if (mode == ThemeMode.AMOLED) {
                                Text(
                                    text = stringResource(R.string.settings_theme_amoled_note),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.presets_cancel))
            }
        }
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AccentPickerDialog(
    currentOption: AccentOption,
    customAccentArgb: Long,
    onSelectPreset: (AccentOption) -> Unit,
    onApplyCustom: (Long) -> Unit,
    onDismiss: () -> Unit
) {
    var editingCustom by remember { mutableStateOf(currentOption == AccentOption.CUSTOM) }

    val initialColor = Color(customAccentArgb.toInt())
    val hsv = remember(customAccentArgb) {
        val out = FloatArray(3)
        android.graphics.Color.colorToHSV(initialColor.toArgb(), out)
        out
    }
    var hue by remember { mutableFloatStateOf(hsv[0]) }
    var saturation by remember { mutableFloatStateOf(hsv[1].coerceIn(0.25f, 0.95f)) }
    var value by remember { mutableFloatStateOf(hsv[2].coerceIn(0.55f, 0.98f)) }
    val previewColor = Color(android.graphics.Color.HSVToColor(floatArrayOf(hue, saturation, value)))

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.settings_accent_color)) },
        text = {
            Column(
                verticalArrangement = Arrangement.spacedBy(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
            ) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    AccentOption.entries.filter { it != AccentOption.CUSTOM }.forEach { option ->
                        val selected = !editingCustom && currentOption == option
                        val optionLabel = stringResource(option.labelRes)
                        val optionCd = stringResource(R.string.settings_accent_color_cd, optionLabel)
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .clickable { onSelectPreset(option) }
                                .padding(4.dp)
                                .testTag("accent_${option.name.lowercase()}")
                                .semantics { contentDescription = optionCd }
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .size(42.dp)
                                    .clip(CircleShape)
                                    .background(Color(option.argb.toInt()))
                                    .then(
                                        if (selected) {
                                            Modifier.border(
                                                width = 2.5.dp,
                                                color = MaterialTheme.colorScheme.onSurface,
                                                shape = CircleShape
                                            )
                                        } else {
                                            Modifier
                                        }
                                    )
                            ) {
                                if (selected) {
                                    Icon(
                                        imageVector = Icons.Rounded.Check,
                                        contentDescription = null,
                                        tint = Color(0xFF0E121D),
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = optionLabel,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { editingCustom = true }
                            .padding(4.dp)
                            .testTag("accent_custom")
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(42.dp)
                                .clip(CircleShape)
                                .background(
                                    if (editingCustom) previewColor else MaterialTheme.colorScheme.surfaceContainerHighest
                                )
                                .then(
                                    if (editingCustom) {
                                        Modifier.border(
                                            width = 2.5.dp,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            shape = CircleShape
                                        )
                                    } else {
                                        Modifier
                                    }
                                )
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Palette,
                                contentDescription = stringResource(R.string.settings_accent_custom),
                                tint = if (editingCustom) Color(0xFF0E121D) else MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = stringResource(R.string.settings_accent_custom),
                            style = MaterialTheme.typography.labelSmall,
                            color = if (editingCustom) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                val expressive = LocalExpressiveAnimations.current
                AnimatedVisibility(
                    visible = editingCustom,
                    enter = if (expressive) expandVertically(tween(200)) + fadeIn(tween(180)) else fadeIn(tween(60)),
                    exit = if (expressive) shrinkVertically(tween(160)) + fadeOut(tween(140)) else fadeOut(tween(60))
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(36.dp)
                                .clip(MaterialTheme.shapes.small)
                                .background(previewColor)
                        )
                        Text(
                            text = stringResource(R.string.settings_accent_hue, hue.roundToInt()),
                            style = MaterialTheme.typography.labelMedium
                        )
                        Slider(
                            value = hue,
                            onValueChange = { hue = it },
                            valueRange = 0f..360f,
                            modifier = Modifier.testTag("custom_color_hue_slider")
                        )
                        Text(
                            text = stringResource(
                                R.string.settings_accent_saturation,
                                (saturation * 100).roundToInt()
                            ),
                            style = MaterialTheme.typography.labelMedium
                        )
                        Slider(
                            value = saturation,
                            onValueChange = { saturation = it },
                            valueRange = 0.2f..0.95f,
                            modifier = Modifier.testTag("custom_color_sat_slider")
                        )
                        Text(
                            text = stringResource(
                                R.string.settings_accent_brightness,
                                (value * 100).roundToInt()
                            ),
                            style = MaterialTheme.typography.labelMedium
                        )
                        Slider(
                            value = value,
                            onValueChange = { value = it },
                            valueRange = 0.5f..0.98f,
                            modifier = Modifier.testTag("custom_color_val_slider")
                        )
                    }
                }
            }
        },
        confirmButton = {
            if (editingCustom) {
                Button(
                    onClick = {
                        val argb = previewColor.toArgb().toLong() and 0xFFFFFFFFL
                        onApplyCustom(argb)
                    },
                    modifier = Modifier.testTag("custom_color_apply_button")
                ) {
                    Text(stringResource(R.string.action_apply))
                }
            } else {
                TextButton(onClick = onDismiss) {
                    Text(stringResource(R.string.presets_cancel))
                }
            }
        },
        dismissButton = {
            if (editingCustom) {
                TextButton(onClick = onDismiss) {
                    Text(stringResource(R.string.presets_cancel))
                }
            }
        }
    )
}
