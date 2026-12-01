package app.eghue.ui.detail

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.outlined.Lightbulb
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.eghue.hue.ColorUtil
import app.eghue.hue.GroupKind
import app.eghue.hue.GroupUi
import app.eghue.hue.HomeUi
import app.eghue.hue.HueRepository
import app.eghue.hue.LightUi
import app.eghue.hue.Preset
import app.eghue.hue.SceneCapture
import app.eghue.hue.SceneUi
import app.eghue.hue.Xy
import app.eghue.ui.components.BrightnessBar
import app.eghue.ui.components.ColorWheel
import app.eghue.ui.components.MultiColorWheel
import app.eghue.ui.components.NameDialog
import app.eghue.ui.components.SceneGrid
import app.eghue.ui.components.SceneSwatch
import app.eghue.ui.components.SectionTitle
import app.eghue.ui.components.TemperatureBar
import app.eghue.ui.components.WheelDot
import app.eghue.ui.components.contentColorOn
import app.eghue.ui.components.groupIcon
import app.eghue.ui.components.lightIcon
import app.eghue.ui.home.LightTile
import app.eghue.ui.home.groupStatus
import app.eghue.ui.home.lightStatus
import kotlinx.coroutines.launch

/**
 * Bottom sheet with full controls for compact screens. [target] is "g:<room/zone id>" or
 * "l:<light id>", optionally followed by "|g:<id>" naming the group to go back to.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DetailSheet(
    target: String,
    home: HomeUi,
    repo: HueRepository,
    onNavigate: (String?) -> Unit,
    /** Full view: opens the scene editor. */
    onEditScene: ((String) -> Unit)? = null,
    /** Full view: show advanced controls (effects, rename, fixture type, identify). */
    full: Boolean = onEditScene != null,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val current = target.substringBefore('|')
    val id = current.substring(2)
    val group = if (current.startsWith("g:")) home.group(id) else null
    val light = if (current.startsWith("l:")) home.light(id) else null

    // The resource vanished (deleted in the Hue app): close.
    LaunchedEffect(group == null && light == null, home.isEmpty) {
        if (group == null && light == null && !home.isEmpty) onNavigate(null)
    }

    ModalBottomSheet(
        onDismissRequest = { onNavigate(null) },
        sheetState = sheetState,
        // Stop below the status bar so its icons always sit on the app's own background.
        modifier = Modifier.statusBarsPadding(),
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .navigationBarsPadding()
                .padding(bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            DetailBody(
                target = target,
                home = home,
                repo = repo,
                full = full,
                onNavigate = onNavigate,
                onEditScene = onEditScene?.let { f -> { sceneId: String -> onNavigate(null); f(sceneId) } },
                wheelMaxSize = 300.dp,
            )
        }
    }
}

/**
 * Persistent studio detail pane for unfolded foldables & tablets. Mirrors the active room or
 * light's real colour with a gentle ambient top wash.
 */
@Composable
fun DetailPane(
    target: String?,
    home: HomeUi,
    repo: HueRepository,
    onNavigate: (String?) -> Unit,
    modifier: Modifier = Modifier,
    onEditScene: ((String) -> Unit)? = null,
    full: Boolean = onEditScene != null,
    emptyTitle: String = "Select a room or light",
    emptySubtitle: String = "Tap › or long-press any tile to adjust colour, presets and scenes.",
) {
    val current = target?.substringBefore('|')
    val back = target?.substringAfter('|', "")?.ifEmpty { null }
    val id = current?.drop(2)
    val group = if (current?.startsWith("g:") == true && id != null) home.group(id) else null
    val light = if (current?.startsWith("l:") == true && id != null) home.light(id) else null

    if (back != null && (group != null || light != null)) {
        BackHandler { onNavigate(back) }
    }

    val activeColor = when {
        group != null && group.on -> Color(group.color)
        light != null && light.on -> Color(light.color)
        else -> null
    }
    val surfaceLow = MaterialTheme.colorScheme.surfaceContainerLow
    val ambientColor by animateColorAsState(
        targetValue = if (activeColor != null) lerp(surfaceLow, activeColor, 0.14f) else surfaceLow,
        animationSpec = tween(320),
        label = "detailAmbient",
    )

    Surface(
        modifier = modifier.fillMaxSize(),
        shape = RoundedCornerShape(28.dp),
        color = surfaceLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)),
    ) {
        Box(
            Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        0f to ambientColor,
                        0.38f to surfaceLow,
                        1f to surfaceLow,
                    ),
                ),
        ) {
            AnimatedContent(
                targetState = target,
                transitionSpec = { fadeIn(tween(180)) togetherWith fadeOut(tween(140)) },
                label = "detailPaneContent",
            ) { activeTarget ->
                val cur = activeTarget?.substringBefore('|')
                val curId = cur?.drop(2)
                val g = if (cur?.startsWith("g:") == true && curId != null) home.group(curId) else null
                val l = if (cur?.startsWith("l:") == true && curId != null) home.light(curId) else null
                if (activeTarget == null || (g == null && l == null)) {
                    Box(Modifier.fillMaxSize().padding(32.dp), contentAlignment = Alignment.Center) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Surface(
                                shape = RoundedCornerShape(18.dp),
                                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                modifier = Modifier.size(56.dp),
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        Icons.Outlined.Lightbulb,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(28.dp),
                                    )
                                }
                            }
                            Text(emptyTitle, style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center)
                            Text(
                                emptySubtitle,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center,
                            )
                        }
                    }
                } else {
                    Column(
                        Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState())
                            .padding(horizontal = 22.dp, vertical = 18.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        DetailBody(
                            target = activeTarget,
                            home = home,
                            repo = repo,
                            full = full,
                            onNavigate = onNavigate,
                            onEditScene = onEditScene,
                            wheelMaxSize = 256.dp,
                        )
                    }
                }
            }
        }
    }
}

/**
 * Glanceable upper-screen studio card for Flex / Tabletop posture (half-opened horizontal hinge):
 * shows the active room or light, brightness slider, and instant preset/white chips above the fold.
 */
@Composable
fun TabletopHeroPane(
    target: String?,
    home: HomeUi,
    repo: HueRepository,
    modifier: Modifier = Modifier,
) {
    val current = target?.substringBefore('|')
    val id = current?.drop(2)
    val group = if (current?.startsWith("g:") == true && id != null) home.group(id) else null
    val light = if (current?.startsWith("l:") == true && id != null) home.light(id) else null

    val activeColor = when {
        group != null && group.on -> Color(group.color)
        light != null && light.on -> Color(light.color)
        else -> null
    }
    val surfaceLow = MaterialTheme.colorScheme.surfaceContainerLow
    val ambientColor by animateColorAsState(
        targetValue = if (activeColor != null) lerp(surfaceLow, activeColor, 0.18f) else surfaceLow,
        animationSpec = tween(320),
        label = "tabletopAmbient",
    )

    Surface(
        modifier = modifier.fillMaxSize(),
        shape = RoundedCornerShape(28.dp),
        color = surfaceLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)),
    ) {
        Box(
            Modifier
                .fillMaxSize()
                .background(Brush.verticalGradient(0f to ambientColor, 0.7f to surfaceLow, 1f to surfaceLow)),
        ) {
            if (group == null && light == null) {
                Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                    Text(
                        "Tap any room or light below to control it here.",
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                    )
                }
            } else {
                Column(
                    Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 20.dp, vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    if (group != null) {
                        Header(
                            icon = groupIcon(group.archetype, group.kind),
                            title = group.name,
                            subtitle = "${if (group.kind == GroupKind.ROOM) "Room" else "Zone"} · ${groupStatus(group)}",
                            on = group.on,
                            enabled = group.groupedLightId != null && group.lightIds.isNotEmpty(),
                            onToggle = { repo.setGroupOn(group.id, it) },
                            accentColor = if (group.on) Color(group.color) else null,
                        )
                        if (group.dimmable) {
                            BrightnessBar(
                                group.brightness,
                                group.on,
                                Color(group.color),
                                enabled = group.groupedLightId != null,
                                onChange = { repo.setGroupBrightness(group.id, it) },
                            )
                        }
                        val lights = group.lightIds.mapNotNull(home::light)
                        val allScenes = home.scenesFor(group.id)
                        if (lights.isNotEmpty()) {
                            Row(
                                Modifier.horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Preset.entries.forEach { p ->
                                    val active = allScenes.any { it.preset == p && it.active }
                                    FilterChip(
                                        selected = active,
                                        onClick = { repo.applyPreset(group.id, p) },
                                        label = { Text(p.title) },
                                        leadingIcon = { SceneSwatch(p.previewColors(lights), size = 18.dp) },
                                    )
                                }
                            }
                        }
                    } else if (light != null) {
                        Header(
                            icon = lightIcon(light.on),
                            title = light.name,
                            subtitle = lightStatus(light),
                            on = light.on,
                            enabled = true,
                            onToggle = { repo.setLightOn(light.id, it) },
                            accentColor = if (light.on) Color(light.color) else null,
                        )
                        if (light.dimmable) {
                            BrightnessBar(
                                light.brightness,
                                light.on,
                                Color(light.color),
                                enabled = true,
                                onChange = { repo.setLightBrightness(light.id, it) },
                            )
                        }
                        if (light.supportsCt) {
                            WhitePresets(light.mirekMin, light.mirekMax, onMirek = { repo.setLightMirek(light.id, it) })
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DetailBody(
    target: String,
    home: HomeUi,
    repo: HueRepository,
    full: Boolean,
    onNavigate: (String?) -> Unit,
    onEditScene: ((String) -> Unit)?,
    wheelMaxSize: Dp,
) {
    val current = target.substringBefore('|')
    val back = target.substringAfter('|', "").ifEmpty { null }
    val id = current.drop(2)
    val group = if (current.startsWith("g:")) home.group(id) else null
    val light = if (current.startsWith("l:")) home.light(id) else null
    when {
        group != null -> GroupDetail(
            g = group,
            home = home,
            repo = repo,
            full = full,
            wheelMaxSize = wheelMaxSize,
            onOpenLight = { onNavigate("l:$it|g:${group.id}") },
            onEditScene = onEditScene,
        )
        light != null -> LightDetail(
            l = light,
            repo = repo,
            full = full,
            wheelMaxSize = wheelMaxSize,
            backLabel = back?.let { home.group(it.substring(2))?.name },
            onBack = { onNavigate(back) },
        )
    }
}

@Composable
private fun GroupDetail(
    g: GroupUi,
    home: HomeUi,
    repo: HueRepository,
    full: Boolean,
    wheelMaxSize: Dp,
    onOpenLight: (String) -> Unit,
    onEditScene: ((String) -> Unit)?,
) {
    Header(
        icon = groupIcon(g.archetype, g.kind),
        title = g.name,
        subtitle = "${if (g.kind == GroupKind.ROOM) "Room" else "Zone"} · ${groupStatus(g)}",
        on = g.on,
        enabled = g.groupedLightId != null && g.lightIds.isNotEmpty(),
        onToggle = { repo.setGroupOn(g.id, it) },
        accentColor = if (g.on) Color(g.color) else null,
    )
    if (g.dimmable) {
        BrightnessBar(g.brightness, g.on, Color(g.color), enabled = g.groupedLightId != null, onChange = { repo.setGroupBrightness(g.id, it) })
    }
    ColorSection(
        supportsColor = g.supportsColor,
        supportsCt = g.supportsCt,
        ctActive = g.ctActive,
        color = if (g.on) Color(g.color) else null,
        mirek = g.mirek,
        mirekMin = g.mirekMin,
        mirekMax = g.mirekMax,
        wheelMaxSize = wheelMaxSize,
        onXy = { repo.setGroupXy(g.id, it) },
        onMirek = { repo.setGroupMirek(g.id, it) },
        // Full view: a dot per colour light, each draggable on its own.
        perLight = if (full) g.lightIds.mapNotNull(home::light).filter { it.supportsColor }.takeIf { it.size > 1 } else null,
        onLightXy = { id, xy -> repo.setLightXy(id, xy) },
    )
    val lights = g.lightIds.mapNotNull { home.light(it) }
    var editPowerOn by remember { mutableStateOf(false) }
    PowerOnRow(lights, onClick = { editPowerOn = true })
    if (editPowerOn) {
        PowerOnDialog(g.name, lights, onDismiss = { editPowerOn = false }, onSave = {
            repo.setPowerOn(g.lightIds, it); editPowerOn = false
        })
    }
    g.idV1?.let { v1 -> if (lights.isNotEmpty()) SleepTimerRow(v1, repo) }
    val allScenes = home.scenesFor(g.id)
    if (lights.isNotEmpty()) {
        SectionTitle("Presets")
        val presets = Preset.entries.map { p ->
            SceneUi(
                id = p.name,
                name = p.title,
                groupId = g.id,
                colors = p.previewColors(lights),
                active = allScenes.any { it.preset == p && it.active },
            )
        }
        SceneGrid(presets, onRecall = { key -> repo.applyPreset(g.id, Preset.valueOf(key)) })
    }
    // egHue's saved presets already show above.
    val scenes = allScenes.filter { it.preset == null && !it.retired }
    var sceneMenu by remember { mutableStateOf<SceneUi?>(null) }
    var naming by remember { mutableStateOf(false) }
    if (lights.isNotEmpty() || scenes.isNotEmpty()) {
        SectionTitle("Scenes")
        SceneGrid(
            scenes,
            onRecall = repo::recallScene,
            onLongPress = { sceneMenu = it },
            addLabel = "Save current look",
            onAdd = if (lights.isNotEmpty() && g.groupedLightId != null) ({ naming = true }) else null,
        )
    }
    if (naming) {
        val scope = rememberCoroutineScope()
        NameDialog(
            title = "Save as a scene",
            message = "Saves how ${g.name}'s lights look right now.",
            initial = SceneCapture.uniqueName("My scene", allScenes.map { it.name }),
            confirmLabel = "Save",
            onDismiss = { naming = false },
            onConfirm = { name -> naming = false; scope.launch { repo.saveCurrentAsScene(g.id, name) } },
        )
    }
    sceneMenu?.let { s -> SceneActions(s, g, repo, onDismiss = { sceneMenu = null }, onEdit = onEditScene) }
    if (lights.isNotEmpty()) {
        SectionTitle("Lights")
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            lights.chunked(2).forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    row.forEach { l ->
                        LightTile(l, repo, onOpen = { onOpenLight(l.id) }, modifier = Modifier.weight(1f), compact = true)
                    }
                    if (row.size == 1) Spacer(Modifier.weight(1f))
                }
            }
        }
    }
    if (full) GroupExtras(g, repo)
}

@Composable
private fun LightDetail(
    l: LightUi,
    repo: HueRepository,
    full: Boolean,
    wheelMaxSize: Dp,
    backLabel: String?,
    onBack: () -> Unit,
) {
    if (backLabel != null) {
        Row(
            Modifier
                .clip(RoundedCornerShape(12.dp))
                .clickable(onClick = onBack)
                .padding(end = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back") }
            Text(backLabel, style = MaterialTheme.typography.labelLarge)
        }
    }
    Header(
        icon = lightIcon(l.on),
        title = l.name,
        subtitle = lightStatus(l),
        on = l.on,
        enabled = true,
        onToggle = { repo.setLightOn(l.id, it) },
        accentColor = if (l.on) Color(l.color) else null,
    )
    if (l.dimmable) {
        BrightnessBar(l.brightness, l.on, Color(l.color), enabled = true, onChange = { repo.setLightBrightness(l.id, it) })
    }
    ColorSection(
        supportsColor = l.supportsColor,
        supportsCt = l.supportsCt,
        ctActive = l.ctActive,
        color = if (l.on) Color(l.color) else null,
        mirek = l.mirek,
        mirekMin = l.mirekMin,
        mirekMax = l.mirekMax,
        wheelMaxSize = wheelMaxSize,
        onXy = { repo.setLightXy(l.id, it) },
        onMirek = { repo.setLightMirek(l.id, it) },
    )
    var editPowerOn by remember { mutableStateOf(false) }
    PowerOnRow(listOf(l), onClick = { editPowerOn = true })
    if (editPowerOn) {
        PowerOnDialog(l.name, listOf(l), onDismiss = { editPowerOn = false }, onSave = {
            repo.setPowerOn(listOf(l.id), it); editPowerOn = false
        })
    }
    if (full) LightExtras(l, repo)
    if (!l.reachable) {
        Text(
            "This light isn't responding. Check that it's powered at the wall switch.",
            color = MaterialTheme.colorScheme.error,
            style = MaterialTheme.typography.bodyMedium,
        )
    }
}

@Composable
private fun Header(
    icon: ImageVector,
    title: String,
    subtitle: String,
    on: Boolean,
    enabled: Boolean,
    onToggle: (Boolean) -> Unit,
    accentColor: Color? = null,
) {
    val badgeBg = if (on && accentColor != null) {
        lerp(MaterialTheme.colorScheme.surfaceContainerHighest, accentColor, 0.35f)
    } else {
        MaterialTheme.colorScheme.surfaceContainerHighest
    }
    val badgeTint = if (on && accentColor != null) contentColorOn(badgeBg) else MaterialTheme.colorScheme.onSurfaceVariant

    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 4.dp)) {
        Box(
            Modifier
                .size(44.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(badgeBg),
            contentAlignment = Alignment.Center,
        ) {
            Icon(icon, contentDescription = null, tint = badgeTint, modifier = Modifier.size(24.dp))
        }
        Spacer(Modifier.size(14.dp))
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.headlineSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Switch(checked = on, onCheckedChange = onToggle, enabled = enabled)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ColorSection(
    supportsColor: Boolean,
    supportsCt: Boolean,
    ctActive: Boolean,
    color: Color?,
    mirek: Int?,
    mirekMin: Int,
    mirekMax: Int,
    wheelMaxSize: Dp,
    onXy: (Xy) -> Unit,
    onMirek: (Int) -> Unit,
    perLight: List<LightUi>? = null,
    onLightXy: (String, Xy) -> Unit = { _, _ -> },
) {
    if (!supportsColor && !supportsCt) return
    var tab by rememberSaveable { mutableStateOf(if (supportsColor && !ctActive) 1 else 0) }
    if (supportsColor && supportsCt) {
        SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
            listOf("White", "Colour").forEachIndexed { i, label ->
                SegmentedButton(
                    selected = tab == i,
                    onClick = { tab = i },
                    shape = SegmentedButtonDefaults.itemShape(i, 2),
                ) { Text(label) }
            }
        }
    }
    val showColor = supportsColor && (!supportsCt || tab == 1)
    if (showColor && perLight != null) {
        Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
            MultiColorWheel(
                dots = perLight.map { WheelDot(it.id, Color(it.color), it.name, it.on) },
                onPickOne = { id, c -> onLightXy(id, ColorUtil.rgbToXy(c.toArgb())) },
                onPickAll = { onXy(ColorUtil.rgbToXy(it.toArgb())) },
                modifier = Modifier.padding(vertical = 4.dp),
                maxSize = wheelMaxSize,
            )
        }
        Text(
            "Drag a dot to change one light; tap anywhere to set them all.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    } else if (showColor) {
        Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
            ColorWheel(
                current = if (!ctActive) color else null,
                onPick = { onXy(ColorUtil.rgbToXy(it.toArgb())) },
                modifier = Modifier.padding(vertical = 4.dp),
                maxSize = wheelMaxSize,
            )
        }
    } else {
        TemperatureBar(mirek = if (ctActive) mirek else null, mirekMin = mirekMin, mirekMax = mirekMax, onChange = onMirek)
        WhitePresets(mirekMin, mirekMax, onMirek)
    }
}

private val whitePresets = listOf("Warm" to 454, "Soft" to 370, "Bright" to 250, "Daylight" to 182)

@Composable
private fun WhitePresets(mirekMin: Int, mirekMax: Int, onMirek: (Int) -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
        whitePresets.forEach { (label, m) ->
            val mk = m.coerceIn(mirekMin, mirekMax)
            val c = Color(ColorUtil.mirekToRgb(mk))
            Column(
                Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(14.dp))
                    .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                    .clickable(role = Role.Button) { onMirek(mk) }
                    .padding(vertical = 10.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Box(Modifier.size(22.dp).clip(RoundedCornerShape(11.dp)).background(c))
                Spacer(Modifier.height(6.dp))
                Text(label, style = MaterialTheme.typography.labelMedium)
            }
        }
    }
}
