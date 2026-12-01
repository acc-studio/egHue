package app.eghue.ui.full

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.eghue.AppContainer
import app.eghue.hue.GroupUi
import app.eghue.hue.Preset
import app.eghue.hue.SceneUi
import app.eghue.ui.adaptive.LocalAdaptiveInfo
import app.eghue.ui.adaptive.TwoPaneLayout
import app.eghue.ui.components.BrightnessBar
import app.eghue.ui.components.Dot
import app.eghue.ui.components.SceneGrid
import app.eghue.ui.components.SectionTitle
import app.eghue.ui.components.groupIcon
import app.eghue.ui.detail.SceneActions
import app.eghue.ui.home.groupStatus

/** Every room's and zone's scenes in one place, with presets, editing and new scenes. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ScenesScreen(
    c: AppContainer,
    onOpenSettings: () -> Unit,
    onEdit: (String) -> Unit,
    onNew: (String) -> Unit,
    showSettingsAction: Boolean = true,
) {
    val repo = c.repository
    val adaptive = LocalAdaptiveInfo.current
    val home by repo.home.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    LaunchedEffect(repo) { repo.messages.collect { snackbar.showSnackbar(it, withDismissAction = true) } }
    var menu by remember { mutableStateOf<Pair<SceneUi, GroupUi>?>(null) }
    var selectedGroupId by rememberSaveable { mutableStateOf<String?>(null) }
    val groups = (home.rooms + home.zones).filter { it.lightIds.isNotEmpty() }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Scenes", style = MaterialTheme.typography.headlineSmall) },
                actions = {
                    if (showSettingsAction) {
                        IconButton(onClick = onOpenSettings) { Icon(Icons.Outlined.Settings, "Settings") }
                    }
                },
            )
        },
        snackbarHost = { SnackbarHost(snackbar) },
    ) { pad ->
        if (adaptive.isTwoPane && groups.isNotEmpty()) {
            val activeGroup = groups.firstOrNull { it.id == selectedGroupId }
                ?: groups.firstOrNull { it.on }
                ?: groups.first()

            TwoPaneLayout(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(
                        start = 16.dp,
                        end = 16.dp,
                        top = pad.calculateTopPadding() + 4.dp,
                        bottom = pad.calculateBottomPadding() + 12.dp,
                    ),
                preferredLeftWeight = 0.40f,
                left = {
                    LazyColumn(
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        contentPadding = PaddingValues(bottom = 12.dp),
                        modifier = Modifier.fillMaxSize(),
                    ) {
                        items(groups, key = { it.id }) { g ->
                            val selected = g.id == activeGroup.id
                            val activeScene = home.scenesFor(g.id).firstOrNull { it.active && !it.retired }
                            Surface(
                                shape = RoundedCornerShape(20.dp),
                                color = if (selected) MaterialTheme.colorScheme.surfaceContainerHighest else MaterialTheme.colorScheme.surfaceContainer,
                                border = if (selected) BorderStroke(2.dp, MaterialTheme.colorScheme.primary) else null,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(20.dp))
                                    .clickable { selectedGroupId = g.id },
                            ) {
                                Row(
                                    Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Icon(groupIcon(g.archetype, g.kind), contentDescription = null, modifier = Modifier.size(22.dp))
                                    Spacer(Modifier.size(14.dp))
                                    Column(Modifier.weight(1f)) {
                                        Text(
                                            g.name,
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        Text(
                                            activeScene?.name ?: groupStatus(g),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                    if (g.on) {
                                        Spacer(Modifier.size(8.dp))
                                        Dot(Color(g.color))
                                    }
                                }
                            }
                        }
                    }
                },
                right = {
                    val surfaceLow = MaterialTheme.colorScheme.surfaceContainerLow
                    val ambient by animateColorAsState(
                        targetValue = if (activeGroup.on) lerp(surfaceLow, Color(activeGroup.color), 0.14f) else surfaceLow,
                        animationSpec = tween(300),
                        label = "scenesAmbient",
                    )
                    val lights = activeGroup.lightIds.mapNotNull(home::light)
                    val all = home.scenesFor(activeGroup.id)
                    val presets = Preset.entries.map { p ->
                        SceneUi(p.name, p.title, activeGroup.id, p.previewColors(lights), active = all.any { it.preset == p && it.active })
                    }
                    val mine = all.filter { it.preset == null && !it.retired }

                    Surface(
                        shape = RoundedCornerShape(28.dp),
                        color = surfaceLow,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)),
                        modifier = Modifier.fillMaxSize(),
                    ) {
                        Box(
                            Modifier
                                .fillMaxSize()
                                .background(Brush.verticalGradient(0f to ambient, 0.35f to surfaceLow, 1f to surfaceLow)),
                        ) {
                            Column(
                                Modifier
                                    .fillMaxSize()
                                    .verticalScroll(rememberScrollState())
                                    .padding(horizontal = 22.dp, vertical = 18.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(groupIcon(activeGroup.archetype, activeGroup.kind), contentDescription = null, modifier = Modifier.size(26.dp))
                                    Spacer(Modifier.size(12.dp))
                                    Column(Modifier.weight(1f)) {
                                        Text(activeGroup.name, style = MaterialTheme.typography.headlineSmall)
                                        Text(groupStatus(activeGroup), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                    Switch(
                                        checked = activeGroup.on,
                                        enabled = activeGroup.groupedLightId != null,
                                        onCheckedChange = { repo.setGroupOn(activeGroup.id, it) },
                                    )
                                }
                                if (activeGroup.dimmable) {
                                    BrightnessBar(
                                        value = activeGroup.brightness,
                                        on = activeGroup.on,
                                        color = Color(activeGroup.color),
                                        enabled = activeGroup.groupedLightId != null,
                                        onChange = { repo.setGroupBrightness(activeGroup.id, it) },
                                    )
                                }
                                SectionTitle("Presets")
                                SceneGrid(presets, onRecall = { repo.applyPreset(activeGroup.id, Preset.valueOf(it)) })
                                SectionTitle("Scenes")
                                SceneGrid(
                                    mine,
                                    onRecall = repo::recallScene,
                                    onLongPress = { menu = it to activeGroup },
                                    addLabel = "New scene",
                                    onAdd = { onNew(activeGroup.id) },
                                )
                            }
                        }
                    }
                },
            )
        } else {
            LazyColumn(
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = pad.calculateTopPadding() + 4.dp, bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(20.dp),
                modifier = Modifier.fillMaxSize(),
            ) {
                items(groups, key = { it.id }) { g ->
                    val lights = g.lightIds.mapNotNull(home::light)
                    val all = home.scenesFor(g.id)
                    val presets = Preset.entries.map { p ->
                        SceneUi(p.name, p.title, g.id, p.previewColors(lights), active = all.any { it.preset == p && it.active })
                    }
                    val mine = all.filter { it.preset == null && !it.retired }
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(start = 4.dp)) {
                            Icon(groupIcon(g.archetype, g.kind), contentDescription = null, modifier = Modifier.size(20.dp))
                            Spacer(Modifier.size(10.dp))
                            Text(g.name, style = MaterialTheme.typography.titleMedium)
                        }
                        SceneGrid(presets, onRecall = { repo.applyPreset(g.id, Preset.valueOf(it)) })
                        SceneGrid(
                            mine,
                            onRecall = repo::recallScene,
                            onLongPress = { menu = it to g },
                            addLabel = "New scene",
                            onAdd = { onNew(g.id) },
                        )
                    }
                }
                if (groups.isEmpty()) item {
                    Text("No rooms or zones with lights yet.", color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(32.dp))
                }
            }
        }
    }
    menu?.let { (s, g) -> SceneActions(s, g, repo, onDismiss = { menu = null }, onEdit = onEdit) }
}
