package app.eghue.ui.adaptive

import app.eghue.hue.GroupKind
import app.eghue.hue.GroupUi
import app.eghue.hue.HomeUi
import app.eghue.hue.LightUi
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AdaptiveLayoutTest {

    @Test fun fold8CoverScreenIsCompactSinglePane() {
        val info = computeAdaptiveInfo(
            widthDp = 384,
            heightDp = 854,
            hingeStartDp = null,
            hingeEndDp = null,
            isVerticalHinge = false,
            isHalfOpened = false,
            isSeparating = false,
        )
        assertEquals(WidthClass.COMPACT, info.widthClass)
        assertEquals(FoldPosture.NORMAL, info.posture)
        assertFalse(info.isTwoPane)
        assertFalse(info.isTabletop)
        assertFalse(info.useNavigationRail)
    }

    @Test fun fold8InnerPortraitIsTwoPaneWithAlignedHingeWeight() {
        val info = computeAdaptiveInfo(
            widthDp = 712,
            heightDp = 840,
            hingeStartDp = 356f,
            hingeEndDp = 356f,
            isVerticalHinge = true,
            isHalfOpened = false,
            isSeparating = false,
        )
        assertEquals(WidthClass.MEDIUM, info.widthClass)
        assertEquals(FoldPosture.NORMAL, info.posture)
        assertTrue(info.isTwoPane)
        assertTrue(info.useNavigationRail)
        assertFalse(info.isTabletop)
        assertEquals(0.5f, info.leftPaneWeight(contentWidthDp = 712f, contentStartXInWindowDp = 0f), 0.001f)
        // Full mode has an ~80dp NavigationRail on the left, shifting the content start X rightwards.
        val expectedWithRail = (356f - 80f) / 632f
        assertEquals(expectedWithRail, info.leftPaneWeight(contentWidthDp = 632f, contentStartXInWindowDp = 80f), 0.001f)
    }

    @Test fun fold8InnerLandscapeIsExpandedTwoPane() {
        val info = computeAdaptiveInfo(
            widthDp = 840,
            heightDp = 712,
            hingeStartDp = 356f,
            hingeEndDp = 356f,
            isVerticalHinge = false,
            isHalfOpened = false,
            isSeparating = false,
        )
        assertEquals(WidthClass.EXPANDED, info.widthClass)
        assertEquals(FoldPosture.NORMAL, info.posture)
        assertTrue(info.isTwoPane)
        assertTrue(info.isExpanded)
        assertFalse(info.isTabletop)
        assertEquals(0.52f, info.leftPaneWeight(contentWidthDp = 760f, contentStartXInWindowDp = 80f, preferredWeight = 0.52f), 0.001f)
    }

    @Test fun bookPostureTriggersTwoPane() {
        val info = computeAdaptiveInfo(
            widthDp = 712,
            heightDp = 840,
            hingeStartDp = 356f,
            hingeEndDp = 356f,
            isVerticalHinge = true,
            isHalfOpened = true,
            isSeparating = true,
        )
        assertEquals(FoldPosture.BOOK, info.posture)
        assertTrue(info.isTwoPane)
        assertFalse(info.isTabletop)
    }

    @Test fun tabletopPostureTriggersFlexLayout() {
        val info = computeAdaptiveInfo(
            widthDp = 840,
            heightDp = 712,
            hingeStartDp = 350f,
            hingeEndDp = 362f,
            isVerticalHinge = false,
            isHalfOpened = true,
            isSeparating = true,
        )
        assertEquals(FoldPosture.TABLETOP, info.posture)
        assertTrue(info.isTabletop)
        assertEquals(16f, info.horizontalHingeGapDp(), 0.001f)
    }

    @Test fun narrowMultiWindowStaysCompact() {
        val info = computeAdaptiveInfo(
            widthDp = 340,
            heightDp = 712,
            hingeStartDp = null,
            hingeEndDp = null,
            isVerticalHinge = false,
            isHalfOpened = false,
            isSeparating = false,
        )
        assertEquals(WidthClass.COMPACT, info.widthClass)
        assertFalse(info.isTwoPane)
        assertFalse(info.useNavigationRail)
    }

    @Test fun extremeHingeOffsetClampsSafely() {
        val info = computeAdaptiveInfo(
            widthDp = 712,
            heightDp = 840,
            hingeStartDp = 240f,
            hingeEndDp = 240f,
            isVerticalHinge = true,
            isHalfOpened = false,
            isSeparating = false,
        )
        assertEquals(0.38f, info.leftPaneWeight(contentWidthDp = 712f, contentStartXInWindowDp = 0f), 0.001f)
    }

    @Test fun defaultDetailTargetPrefersLitRoomThenRoomThenZoneThenLight() {
        val offRoom = group("r1", GroupKind.ROOM, on = false)
        val litRoom = group("r2", GroupKind.ROOM, on = true)
        val litZone = group("z1", GroupKind.ZONE, on = true)
        val litLight = light("l1", on = true)
        val offLight = light("l2", on = false)

        assertEquals("g:r2", defaultDetailTarget(HomeUi(listOf(offRoom, litRoom), listOf(litZone), listOf(litLight), emptyMap(), null)))
        assertEquals("g:r1", defaultDetailTarget(HomeUi(listOf(offRoom), listOf(litZone), listOf(litLight), emptyMap(), null)))
        assertEquals("g:z1", defaultDetailTarget(HomeUi(emptyList(), listOf(litZone), listOf(litLight), emptyMap(), null)))
        assertEquals("l:l1", defaultDetailTarget(HomeUi(emptyList(), emptyList(), listOf(offLight, litLight), emptyMap(), null)))
        assertEquals("l:l2", defaultDetailTarget(HomeUi(emptyList(), emptyList(), listOf(offLight), emptyMap(), null)))
        assertNull(defaultDetailTarget(HomeUi.Empty))
    }

    @Test fun targetExistsInChecksGroupsAndLights() {
        val home = HomeUi(
            rooms = listOf(group("r1", GroupKind.ROOM, on = true)),
            zones = listOf(group("z1", GroupKind.ZONE, on = false)),
            lights = listOf(light("l1", on = true)),
            scenes = emptyMap(),
            homeGroupedLightId = null,
        )
        assertTrue(targetExistsIn(home, "g:r1"))
        assertTrue(targetExistsIn(home, "g:z1"))
        assertTrue(targetExistsIn(home, "l:l1|g:r1"))
        assertFalse(targetExistsIn(home, "g:missing"))
        assertFalse(targetExistsIn(home, "l:missing"))
        assertFalse(targetExistsIn(home, null))
    }

    private fun group(id: String, kind: GroupKind, on: Boolean) = GroupUi(
        id = id,
        kind = kind,
        name = id,
        archetype = null,
        groupedLightId = "gl-$id",
        on = on,
        brightness = if (on) 80f else 0f,
        lightIds = listOf("l1"),
        lightsOn = if (on) 1 else 0,
        reachableLights = 1,
        color = 0xFFFFD080.toInt(),
        dimmable = true,
        supportsColor = true,
        supportsCt = true,
        mirekMin = 153,
        mirekMax = 500,
        mirek = 370,
        xy = null,
        ctActive = true,
    )

    private fun light(id: String, on: Boolean) = LightUi(
        id = id,
        name = id,
        archetype = null,
        on = on,
        brightness = if (on) 75f else 0f,
        dimmable = true,
        supportsColor = true,
        supportsCt = true,
        mirek = 370,
        mirekMin = 153,
        mirekMax = 500,
        xy = null,
        ctActive = true,
        reachable = true,
        color = 0xFFFFD080.toInt(),
    )
}
