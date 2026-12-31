package com.example.ui.navigation

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.example.ui.theme.LocalExpressiveAnimations
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt

data class FloatingNavItem(
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
)

/**
 * Computes the destination tab index for a horizontal touch coordinate within a bar.
 */
internal fun resolveNavIndexForX(
    x: Float,
    totalWidth: Float,
    itemCount: Int,
    isRtl: Boolean = false
): Int {
    if (itemCount <= 0) return 0
    if (totalWidth <= 0f) return 0
    val normalized = (x / totalWidth).coerceIn(0f, 0.9999f)
    val directed = if (isRtl) 1f - normalized else normalized
    return (directed * itemCount).toInt().coerceIn(0, itemCount - 1)
}

/**
 * Suspended floating pill navigation bar supporting both tap and continuous finger-drag
 * scrubbing across tabs with haptic feedback and a spring-animated highlight capsule.
 */
@Composable
fun FloatingBottomNavBar(
    items: List<FloatingNavItem>,
    selectedIndex: Int,
    onSelectIndex: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    if (items.isEmpty()) return

    val expressive = LocalExpressiveAnimations.current
    val haptics = LocalHapticFeedback.current
    val layoutDirection = LocalLayoutDirection.current
    val isRtl = layoutDirection == LayoutDirection.Rtl
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()

    val safeSelected = selectedIndex.coerceIn(0, items.lastIndex)
    val currentSelected by rememberUpdatedState(safeSelected)
    val currentOnSelectIndex by rememberUpdatedState(onSelectIndex)
    val currentExpressive by rememberUpdatedState(expressive)
    var isDragging by remember { mutableStateOf(false) }
    var dragPosition by remember { mutableStateOf<Float?>(null) }
    var scrubbedIndex by remember { mutableIntStateOf(safeSelected) }
    var trackWidthPx by remember { mutableFloatStateOf(0f) }
    val pillPosition = remember { Animatable(safeSelected.toFloat()) }

    LaunchedEffect(safeSelected, isDragging, expressive) {
        if (!isDragging) {
            if (expressive) {
                pillPosition.animateTo(
                    targetValue = safeSelected.toFloat(),
                    animationSpec = spring(
                        dampingRatio = Spring.DampingRatioLowBouncy,
                        stiffness = Spring.StiffnessMediumLow
                    )
                )
            } else {
                pillPosition.snapTo(safeSelected.toFloat())
            }
            scrubbedIndex = safeSelected
        }
    }

    val containerScale by animateFloatAsState(
        targetValue = if (isDragging && expressive) 1.025f else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "floating_nav_scale"
    )
    val elevation by animateDpAsState(
        targetValue = if (isDragging) 14.dp else 10.dp,
        animationSpec = tween(durationMillis = if (expressive) 180 else 60),
        label = "floating_nav_elevation"
    )
    val highlightColor by animateColorAsState(
        targetValue = if (isDragging) {
            MaterialTheme.colorScheme.primary.copy(alpha = 0.24f)
        } else {
            MaterialTheme.colorScheme.primaryContainer
        },
        animationSpec = tween(durationMillis = if (expressive) 160 else 60),
        label = "floating_nav_highlight"
    )

    val activeVisualIndex = if (isDragging) scrubbedIndex else safeSelected
    val touchSlopPx = with(density) { 8.dp.toPx() }
    val pillHorizontalInset = 6.dp
    val pillVerticalInset = 6.dp

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 20.dp, vertical = 14.dp)
    ) {
        Surface(
            shape = RoundedCornerShape(32.dp),
            color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.94f),
            tonalElevation = 6.dp,
            shadowElevation = elevation,
            border = BorderStroke(
                width = 1.dp,
                color = MaterialTheme.colorScheme.outlineVariant.copy(
                    alpha = if (isDragging) 0.65f else 0.36f
                )
            ),
            modifier = Modifier
                .widthIn(max = 360.dp)
                .fillMaxWidth()
                .height(64.dp)
                .scale(containerScale)
                .testTag("floating_bottom_nav")
        ) {
            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = pillHorizontalInset, vertical = pillVerticalInset)
                    .onSizeChanged { trackWidthPx = it.width.toFloat() }
                    .pointerInput(items.size, isRtl) {
                        awaitEachGesture {
                            val down = awaitFirstDown(requireUnconsumed = false)
                            val downPos = down.position
                            var dragStarted = false
                            var lastHoverIndex = resolveNavIndexForX(
                                x = downPos.x,
                                totalWidth = trackWidthPx,
                                itemCount = items.size,
                                isRtl = isRtl
                            )
                            var currentX = downPos.x
                            var canceled = false

                            while (true) {
                                val event = awaitPointerEvent()
                                val change = event.changes.firstOrNull { it.id == down.id }
                                if (change == null) {
                                    canceled = true
                                    break
                                }
                                if (!change.pressed) {
                                    currentX = change.position.x
                                    change.consume()
                                    break
                                }
                                currentX = change.position.x
                                val deltaX = abs(currentX - downPos.x)
                                if (!dragStarted && deltaX > touchSlopPx) {
                                    dragStarted = true
                                    isDragging = true
                                    scrubbedIndex = lastHoverIndex
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                }
                                if (dragStarted) {
                                    val width = trackWidthPx.coerceAtLeast(1f)
                                    val itemW = width / items.size
                                    val rawSlot = if (isRtl) {
                                        ((width - currentX - itemW * 0.5f) / itemW)
                                    } else {
                                        ((currentX - itemW * 0.5f) / itemW)
                                    }
                                    val clampedFrac = rawSlot.coerceIn(0f, (items.size - 1).toFloat())
                                    dragPosition = clampedFrac

                                    val hoverIdx = resolveNavIndexForX(
                                        x = currentX,
                                        totalWidth = width,
                                        itemCount = items.size,
                                        isRtl = isRtl
                                    )
                                    if (hoverIdx != lastHoverIndex) {
                                        lastHoverIndex = hoverIdx
                                        scrubbedIndex = hoverIdx
                                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    }
                                    if (change.positionChange() != androidx.compose.ui.geometry.Offset.Zero) {
                                        change.consume()
                                    }
                                }
                            }

                            val releaseDragPos = dragPosition
                            dragPosition = null
                            if (!canceled) {
                                val targetIdx = resolveNavIndexForX(
                                    x = currentX,
                                    totalWidth = trackWidthPx,
                                    itemCount = items.size,
                                    isRtl = isRtl
                                )
                                isDragging = false
                                scrubbedIndex = targetIdx
                                if (dragStarted || targetIdx != currentSelected) {
                                    if (!dragStarted) {
                                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    }
                                    currentOnSelectIndex(targetIdx)
                                }
                                scope.launch {
                                    if (releaseDragPos != null) {
                                        pillPosition.snapTo(releaseDragPos)
                                    }
                                    if (currentExpressive) {
                                        pillPosition.animateTo(
                                            targetValue = targetIdx.toFloat(),
                                            animationSpec = spring(
                                                dampingRatio = Spring.DampingRatioLowBouncy,
                                                stiffness = Spring.StiffnessMediumLow
                                            )
                                        )
                                    } else {
                                        pillPosition.snapTo(targetIdx.toFloat())
                                    }
                                }
                            } else {
                                isDragging = false
                                scrubbedIndex = currentSelected
                                scope.launch {
                                    if (releaseDragPos != null) {
                                        pillPosition.snapTo(releaseDragPos)
                                    }
                                    pillPosition.animateTo(
                                        targetValue = currentSelected.toFloat(),
                                        animationSpec = spring(
                                            dampingRatio = Spring.DampingRatioNoBouncy,
                                            stiffness = Spring.StiffnessMedium
                                        )
                                    )
                                }
                            }
                        }
                    }
            ) {
                val itemWidth = maxWidth / items.size
                val itemWidthPx = with(density) { itemWidth.toPx() }
                val activePillPos = dragPosition ?: pillPosition.value
                val indicatorOffsetX = (activePillPos * itemWidthPx).roundToInt()

                // Sliding active highlight capsule
                Box(
                    modifier = Modifier
                        .offset {
                            IntOffset(
                                x = if (isRtl) -indicatorOffsetX else indicatorOffsetX,
                                y = 0
                            )
                        }
                        .width(itemWidth)
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(26.dp))
                        .background(highlightColor)
                        .testTag("floating_nav_indicator")
                )

                // Tab icons & labels (semantics on each slot; gestures handled smoothly by parent track)
                Row(
                    modifier = Modifier.fillMaxSize(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    items.forEachIndexed { index, item ->
                        val isActive = index == activeVisualIndex
                        val tint by animateColorAsState(
                            targetValue = if (isActive) {
                                MaterialTheme.colorScheme.onPrimaryContainer
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            animationSpec = tween(durationMillis = if (expressive) 180 else 60),
                            label = "floating_nav_tint_$index"
                        )
                        val iconScale by animateFloatAsState(
                            targetValue = when {
                                isDragging && isActive && expressive -> 1.14f
                                isActive && expressive -> 1.05f
                                else -> 1f
                            },
                            animationSpec = spring(
                                dampingRatio = Spring.DampingRatioMediumBouncy,
                                stiffness = Spring.StiffnessMedium
                            ),
                            label = "floating_nav_icon_scale_$index"
                        )

                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center,
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .clip(RoundedCornerShape(26.dp))
                                .semantics(mergeDescendants = true) {
                                    role = Role.Tab
                                    selected = index == safeSelected
                                    contentDescription = item.label
                                    onClick(label = item.label) {
                                        currentOnSelectIndex(index)
                                        true
                                    }
                                }
                                .testTag(item.testTag)
                        ) {
                            Icon(
                                imageVector = if (isActive) item.selectedIcon else item.unselectedIcon,
                                contentDescription = null,
                                tint = tint,
                                modifier = Modifier
                                    .size(22.dp)
                                    .scale(iconScale)
                            )
                            Text(
                                text = item.label,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontWeight = if (isActive) FontWeight.SemiBold else FontWeight.Medium
                                ),
                                color = tint,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(top = 2.dp, start = 4.dp, end = 4.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}
