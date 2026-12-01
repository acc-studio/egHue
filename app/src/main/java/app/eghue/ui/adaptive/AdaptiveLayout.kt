package app.eghue.ui.adaptive

import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.window.layout.FoldingFeature
import androidx.window.layout.WindowInfoTracker
import androidx.window.layout.WindowLayoutInfo
import app.eghue.hue.HomeUi

enum class WidthClass { COMPACT, MEDIUM, EXPANDED }

enum class FoldPosture { NORMAL, BOOK, TABLETOP }

data class HingeInfo(
    val isVertical: Boolean,
    val isHalfOpened: Boolean,
    val isSeparating: Boolean,
    val startDp: Float,
    val sizeDp: Float,
    val splitRatio: Float,
)

data class AdaptiveInfo(
    val widthDp: Int,
    val heightDp: Int,
    val widthClass: WidthClass,
    val posture: FoldPosture,
    val hinge: HingeInfo?,
) {
    /**
     * Two-pane layout activates at 600dp+ (Galaxy Z Fold 8 inner screen in both portrait ~712dp
     * and landscape ~840dp, plus tablets and book-posture foldables).
     */
    val isTwoPane: Boolean get() = widthDp >= 600 || posture == FoldPosture.BOOK
    val isExpanded: Boolean get() = widthClass == WidthClass.EXPANDED
    val isTabletop: Boolean get() = posture == FoldPosture.TABLETOP && heightDp >= 480
    val useNavigationRail: Boolean get() = widthDp >= 600

    /**
     * Left pane weight that aligns the pane divider with a vertical fold hinge when present
     * inside the content area (accounting for a leading NavigationRail via [contentStartXInWindowDp]).
     */
    fun leftPaneWeight(
        contentWidthDp: Float,
        contentStartXInWindowDp: Float = 0f,
        preferredWeight: Float = 0.54f,
    ): Float {
        if (hinge != null && hinge.isVertical && contentWidthDp > 0f) {
            val hingeCenter = hinge.startDp + hinge.sizeDp / 2f
            val localHinge = hingeCenter - contentStartXInWindowDp
            val ratio = localHinge / contentWidthDp
            if (ratio in 0.30f..0.70f) return ratio.coerceIn(0.38f, 0.62f)
        }
        return preferredWeight.coerceIn(0.38f, 0.62f)
    }

    fun verticalHingeGapDp(): Float = if (hinge != null && hinge.isVertical) maxOf(hinge.sizeDp, 16f) else 16f

    fun horizontalHingeGapDp(): Float = if (hinge != null && !hinge.isVertical) maxOf(hinge.sizeDp, 16f) else 16f
}

/** Pure, unit-testable computation of window size class, foldable posture, and hinge geometry. */
fun computeAdaptiveInfo(
    widthDp: Int,
    heightDp: Int,
    hingeStartDp: Float?,
    hingeEndDp: Float?,
    isVerticalHinge: Boolean,
    isHalfOpened: Boolean,
    isSeparating: Boolean,
): AdaptiveInfo {
    val widthClass = when {
        widthDp < 600 -> WidthClass.COMPACT
        widthDp < 840 -> WidthClass.MEDIUM
        else -> WidthClass.EXPANDED
    }
    val hinge = if (hingeStartDp != null && hingeEndDp != null) {
        val sizeDp = (hingeEndDp - hingeStartDp).coerceAtLeast(0f)
        val axis = (if (isVerticalHinge) widthDp else heightDp).coerceAtLeast(1).toFloat()
        val splitRatio = ((hingeStartDp + sizeDp / 2f) / axis).coerceIn(0f, 1f)
        HingeInfo(
            isVertical = isVerticalHinge,
            isHalfOpened = isHalfOpened,
            isSeparating = isSeparating,
            startDp = hingeStartDp,
            sizeDp = sizeDp,
            splitRatio = splitRatio,
        )
    } else null
    val posture = when {
        hinge != null && isHalfOpened && !isVerticalHinge -> FoldPosture.TABLETOP
        hinge != null && (isHalfOpened || isSeparating) && isVerticalHinge -> FoldPosture.BOOK
        else -> FoldPosture.NORMAL
    }
    return AdaptiveInfo(
        widthDp = widthDp,
        heightDp = heightDp,
        widthClass = widthClass,
        posture = posture,
        hinge = hinge,
    )
}

/** Picks a sensible initial room/zone/light for the persistent detail pane on unfolded screens. */
fun defaultDetailTarget(home: HomeUi): String? {
    val group = home.rooms.firstOrNull { it.on }
        ?: home.rooms.firstOrNull()
        ?: home.zones.firstOrNull { it.on }
        ?: home.zones.firstOrNull()
    if (group != null) return "g:${group.id}"
    val light = home.lights.firstOrNull { it.on } ?: home.lights.firstOrNull()
    return light?.let { "l:${it.id}" }
}

/** Returns true if a detail target ("g:<id>" or "l:<id>", optionally with "|...") still exists in [home]. */
fun targetExistsIn(home: HomeUi, target: String?): Boolean {
    val current = target?.substringBefore('|') ?: return false
    return when {
        current.startsWith("g:") -> home.group(current.substring(2)) != null
        current.startsWith("l:") -> home.light(current.substring(2)) != null
        else -> false
    }
}

val LocalAdaptiveInfo = staticCompositionLocalOf {
    computeAdaptiveInfo(400, 850, null, null, false, false, false)
}

/** Observes Jetpack WindowManager folding features and live window bounds for all child composables. */
@Composable
fun ProvideAdaptiveInfo(activity: ComponentActivity, content: @Composable () -> Unit) {
    var layoutInfo by remember { mutableStateOf<WindowLayoutInfo?>(null) }
    LaunchedEffect(activity) {
        WindowInfoTracker.getOrCreate(activity).windowLayoutInfo(activity).collect { info ->
            layoutInfo = info
        }
    }
    val density = LocalDensity.current
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val widthDp = maxWidth.value.toInt()
        val heightDp = maxHeight.value.toInt()
        val feature = layoutInfo?.displayFeatures?.filterIsInstance<FoldingFeature>()?.firstOrNull()
        val isVerticalHinge = feature?.orientation == FoldingFeature.Orientation.VERTICAL
        val hingeStartDp = feature?.let {
            with(density) { (if (isVerticalHinge) it.bounds.left else it.bounds.top).toDp().value }
        }
        val hingeEndDp = feature?.let {
            with(density) { (if (isVerticalHinge) it.bounds.right else it.bounds.bottom).toDp().value }
        }
        val adaptive = computeAdaptiveInfo(
            widthDp = widthDp,
            heightDp = heightDp,
            hingeStartDp = hingeStartDp,
            hingeEndDp = hingeEndDp,
            isVerticalHinge = isVerticalHinge,
            isHalfOpened = feature?.state == FoldingFeature.State.HALF_OPENED,
            isSeparating = feature?.isSeparating == true,
        )
        CompositionLocalProvider(LocalAdaptiveInfo provides adaptive, content = content)
    }
}

/** Two-pane row that respects a vertical fold hinge when present inside its horizontal bounds. */
@Composable
fun TwoPaneLayout(
    modifier: Modifier = Modifier,
    preferredLeftWeight: Float = 0.54f,
    left: @Composable () -> Unit,
    right: @Composable () -> Unit,
) {
    val adaptive = LocalAdaptiveInfo.current
    val density = LocalDensity.current
    var contentWidthDp by remember { mutableFloatStateOf(0f) }
    var startXDp by remember { mutableFloatStateOf(0f) }
    val leftWeight = adaptive.leftPaneWeight(contentWidthDp, startXDp, preferredLeftWeight)
    val gap = adaptive.verticalHingeGapDp().dp
    Row(
        modifier
            .fillMaxSize()
            .onGloballyPositioned { coords ->
                with(density) {
                    contentWidthDp = coords.size.width.toDp().value
                    startXDp = coords.positionInWindow().x.toDp().value
                }
            },
    ) {
        Box(Modifier.weight(leftWeight).fillMaxHeight()) { left() }
        Spacer(Modifier.width(gap))
        Box(Modifier.weight(1f - leftWeight).fillMaxHeight()) { right() }
    }
}

/** Constrains and centers single-column content on wide unfolded displays so lines remain comfortable. */
@Composable
fun CenteredContent(
    modifier: Modifier = Modifier,
    maxWidth: Dp = 720.dp,
    content: @Composable () -> Unit,
) {
    Box(modifier.fillMaxWidth(), contentAlignment = Alignment.TopCenter) {
        Box(Modifier.widthIn(max = maxWidth).fillMaxWidth()) {
            content()
        }
    }
}
