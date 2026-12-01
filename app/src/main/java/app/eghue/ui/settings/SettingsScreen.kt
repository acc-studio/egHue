package app.eghue.ui.settings

import android.content.Intent
import android.os.Build
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.eghue.AppContainer
import app.eghue.BuildConfig
import app.eghue.data.BridgeInfo
import app.eghue.data.ThemeMode
import app.eghue.data.ViewMode
import app.eghue.hue.ConnState
import app.eghue.hue.HomeUi
import app.eghue.hue.RemoteUi
import app.eghue.ui.adaptive.CenteredContent
import app.eghue.ui.adaptive.LocalAdaptiveInfo
import app.eghue.update.UpdateState
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(c: AppContainer, onBack: () -> Unit, onOpenRemote: (String) -> Unit) {
    val adaptive = LocalAdaptiveInfo.current
    val bridge by c.settings.bridge.collectAsStateWithLifecycle()
    val conn by c.repository.connection.collectAsStateWithLifecycle()
    val theme by c.settings.theme.collectAsStateWithLifecycle()
    val dynamic by c.settings.dynamicColor.collectAsStateWithLifecycle()
    val update by c.updater.state.collectAsStateWithLifecycle()
    val followPowerOn by c.settings.followPowerOn.collectAsStateWithLifecycle()
    val viewMode by c.settings.viewMode.collectAsStateWithLifecycle()
    val tileRoom by c.settings.tileRoom.collectAsStateWithLifecycle()
    val showLights by c.settings.showLights.collectAsStateWithLifecycle()
    var pickTileRoom by remember { mutableStateOf(false) }
    val home by c.repository.home.collectAsStateWithLifecycle()
    val auto by c.updater.autoUpdate.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
    var confirmDisconnect by remember { mutableStateOf(false) }
    var searching by remember { mutableStateOf(false) }
    var permissionIntent by remember { mutableStateOf(c.updater.missingPermissionIntent()) }
    LifecycleResumeEffect(Unit) {
        permissionIntent = c.updater.missingPermissionIntent()
        onPauseOrDispose { }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Settings") },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Back") } },
            )
        },
    ) { pad ->
        Column(
            Modifier
                .fillMaxSize()
                .padding(pad)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = if (adaptive.isTwoPane) 24.dp else 16.dp, vertical = 8.dp),
        ) {
            if (adaptive.isTwoPane) {
                CenteredContent(maxWidth = 960.dp) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                            BridgeCard(
                                bridge = bridge,
                                conn = conn,
                                searching = searching,
                                onReconnect = { scope.launch { searching = true; c.repository.refreshNow(); searching = false } },
                                onDisconnect = { confirmDisconnect = true },
                            )
                            AppearanceCard(
                                viewMode = viewMode,
                                showLights = showLights,
                                theme = theme,
                                dynamic = dynamic,
                                onViewMode = c.settings::setViewMode,
                                onShowLights = c.settings::setShowLights,
                                onTheme = c.settings::setTheme,
                                onDynamic = c.settings::setDynamicColor,
                            )
                        }
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                            LightsCard(
                                followPowerOn = followPowerOn,
                                home = home,
                                tileRoom = tileRoom,
                                pickTileRoom = pickTileRoom,
                                onFollowPowerOn = c.settings::setFollowPowerOn,
                                onOpenPickTileRoom = { pickTileRoom = true },
                                onClosePickTileRoom = { pickTileRoom = false },
                                onSelectTileRoom = { c.settings.setTileRoom(it); pickTileRoom = false },
                            )
                            if (home.remotes.isNotEmpty()) {
                                RemotesCard(home.remotes, onOpenRemote)
                            }
                            UpdatesCard(c, update, auto, permissionIntent)
                            AboutCard()
                        }
                    }
                }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                    BridgeCard(
                        bridge = bridge,
                        conn = conn,
                        searching = searching,
                        onReconnect = { scope.launch { searching = true; c.repository.refreshNow(); searching = false } },
                        onDisconnect = { confirmDisconnect = true },
                    )
                    LightsCard(
                        followPowerOn = followPowerOn,
                        home = home,
                        tileRoom = tileRoom,
                        pickTileRoom = pickTileRoom,
                        onFollowPowerOn = c.settings::setFollowPowerOn,
                        onOpenPickTileRoom = { pickTileRoom = true },
                        onClosePickTileRoom = { pickTileRoom = false },
                        onSelectTileRoom = { c.settings.setTileRoom(it); pickTileRoom = false },
                    )
                    if (home.remotes.isNotEmpty()) {
                        RemotesCard(home.remotes, onOpenRemote)
                    }
                    AppearanceCard(
                        viewMode = viewMode,
                        showLights = showLights,
                        theme = theme,
                        dynamic = dynamic,
                        onViewMode = c.settings::setViewMode,
                        onShowLights = c.settings::setShowLights,
                        onTheme = c.settings::setTheme,
                        onDynamic = c.settings::setDynamicColor,
                    )
                    UpdatesCard(c, update, auto, permissionIntent)
                    AboutCard()
                }
            }
        }
    }

    if (confirmDisconnect) {
        AlertDialog(
            onDismissRequest = { confirmDisconnect = false },
            title = { Text(if (conn == ConnState.Unauthorized) "Pair again?" else "Disconnect bridge?") },
            text = { Text("egHue forgets this bridge. You'll need to press the bridge button to connect again. Widgets stay on your home screen.") },
            confirmButton = {
                TextButton(onClick = { confirmDisconnect = false; c.settings.clearBridge() }) { Text("Disconnect") }
            },
            dismissButton = { TextButton(onClick = { confirmDisconnect = false }) { Text("Cancel") } },
        )
    }
}

@Composable
private fun BridgeCard(
    bridge: BridgeInfo?,
    conn: ConnState,
    searching: Boolean,
    onReconnect: () -> Unit,
    onDisconnect: () -> Unit,
) {
    Card("Bridge") {
        Text(bridge?.name ?: "Not connected", style = MaterialTheme.typography.titleMedium)
        Text(
            listOfNotNull(bridge?.host, connText(conn)).joinToString(" · "),
            style = MaterialTheme.typography.bodyMedium,
            color = if (conn is ConnState.Offline || conn == ConnState.Unauthorized) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 8.dp)) {
            FilledTonalButton(onClick = onReconnect, enabled = !searching) {
                Text(if (searching) "Reconnecting…" else "Reconnect")
            }
            OutlinedButton(onClick = onDisconnect) {
                Text(if (conn == ConnState.Unauthorized) "Pair again" else "Disconnect")
            }
        }
    }
}

@Composable
private fun LightsCard(
    followPowerOn: Boolean,
    home: HomeUi,
    tileRoom: String?,
    pickTileRoom: Boolean,
    onFollowPowerOn: (Boolean) -> Unit,
    onOpenPickTileRoom: () -> Unit,
    onClosePickTileRoom: () -> Unit,
    onSelectTileRoom: (String) -> Unit,
) {
    Card("Lights") {
        SwitchRow(
            "Switch on to power-on settings",
            if (followPowerOn) "Lights come on the way their power-on behaviour says, like with the wall switch. " +
                "Set it per light in its controls."
            else "Lights come back in their last colour and brightness.",
            followPowerOn,
            onFollowPowerOn,
        )
        val groups = home.rooms + home.zones
        val current = groups.firstOrNull { it.id == tileRoom } ?: home.rooms.firstOrNull()
        Row(
            Modifier.fillMaxWidth().clickable(onClick = onOpenPickTileRoom).padding(vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text("Quick Settings room tile", style = MaterialTheme.typography.bodyLarge)
                Text(
                    "Add the egHue tiles from your Quick Settings edit screen. The room tile toggles: ${current?.name ?: "your first room"}.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = null)
        }
        if (pickTileRoom) AlertDialog(
            onDismissRequest = onClosePickTileRoom,
            title = { Text("Room tile toggles") },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    groups.forEach { g ->
                        Text(
                            g.name,
                            style = MaterialTheme.typography.bodyLarge,
                            color = if (g.id == current?.id) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.fillMaxWidth().clickable { onSelectTileRoom(g.id) }.padding(vertical = 12.dp),
                        )
                    }
                }
            },
            confirmButton = { TextButton(onClick = onClosePickTileRoom) { Text("Close") } },
        )
    }
}

@Composable
private fun RemotesCard(remotes: List<RemoteUi>, onOpenRemote: (String) -> Unit) {
    Card("Remotes") {
        remotes.forEach { r ->
            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).clickable { onOpenRemote(r.id) }.padding(vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text(r.name, style = MaterialTheme.typography.bodyLarge)
                    Text(
                        listOfNotNull(r.productName, r.battery?.let { "battery $it%" }).joinToString(" · "),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = "Set up ${r.name}")
            }
        }
    }
}

@Composable
private fun AppearanceCard(
    viewMode: ViewMode,
    showLights: Boolean,
    theme: ThemeMode,
    dynamic: Boolean,
    onViewMode: (ViewMode) -> Unit,
    onShowLights: (Boolean) -> Unit,
    onTheme: (ThemeMode) -> Unit,
    onDynamic: (Boolean) -> Unit,
) {
    Card("Appearance") {
        Text("View", style = MaterialTheme.typography.bodyLarge)
        SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth().padding(top = 6.dp)) {
            val modes = listOf(ViewMode.LITE to "Lite", ViewMode.FULL to "Full")
            modes.forEachIndexed { i, (mode, label) ->
                SegmentedButton(
                    selected = viewMode == mode,
                    onClick = { onViewMode(mode) },
                    shape = SegmentedButtonDefaults.itemShape(i, modes.size),
                ) { Text(label) }
            }
        }
        Text(
            if (viewMode == ViewMode.LITE) "Just your rooms and lights, as fast as possible."
            else "Everything: scenes, automations, devices and more, in tabs.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        SwitchRow(
            "Show individual lights on Home",
            if (showLights) "Rooms, zones and every light" else "Just rooms and zones; lights are inside each room",
            showLights,
            onShowLights,
        )
        Spacer(Modifier.height(8.dp))
        Text("Theme", style = MaterialTheme.typography.bodyLarge)
        SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth().padding(top = 6.dp)) {
            val modes = listOf(ThemeMode.SYSTEM to "System", ThemeMode.LIGHT to "Light", ThemeMode.DARK to "Dark")
            modes.forEachIndexed { i, (mode, label) ->
                SegmentedButton(
                    selected = theme == mode,
                    onClick = { onTheme(mode) },
                    shape = SegmentedButtonDefaults.itemShape(i, modes.size),
                ) { Text(label) }
            }
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            SwitchRow("Colours from wallpaper", "Material You", dynamic, onDynamic)
        }
    }
}

@Composable
private fun UpdatesCard(c: AppContainer, update: UpdateState, auto: Boolean, permissionIntent: Intent?) {
    val context = LocalContext.current
    Card("Updates") {
        Text(c.updater.sourceDescription, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        if (c.updater.canToggleAutoUpdate) {
            SwitchRow("Automatic updates", "Download and install new versions by themselves", auto) { c.updater.setAutoUpdate(it) }
        }
        permissionIntent?.let { intent ->
            Surface(
                color = MaterialTheme.colorScheme.secondaryContainer,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth().clickable { context.startActivity(intent) },
            ) {
                Column(Modifier.padding(14.dp)) {
                    Text("Allow egHue to install its updates", style = MaterialTheme.typography.titleSmall)
                    Text("One-time permission so updates can install without extra taps.", style = MaterialTheme.typography.bodySmall)
                }
            }
        }
        UpdateStatus(update)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            when (update) {
                is UpdateState.Available, is UpdateState.ReadyToInstall ->
                    Button(onClick = c.updater::installNow) { Text("Install now") }
                else -> FilledTonalButton(
                    onClick = c.updater::checkNow,
                    enabled = update !is UpdateState.Checking && update !is UpdateState.Downloading && update !is UpdateState.Installing,
                ) { Text("Check for updates") }
            }
        }
    }
}

@Composable
private fun AboutCard() {
    Card("About") {
        Text("egHue ${BuildConfig.VERSION_NAME}", style = MaterialTheme.typography.bodyLarge)
        Text(
            "Fast, simple control for Philips Hue. Works locally with your bridge; nothing leaves your home network.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

private fun connText(conn: ConnState): String = when (conn) {
    ConnState.Connected -> "Connected"
    ConnState.Connecting -> "Connecting…"
    is ConnState.Offline -> conn.reason
    ConnState.Unauthorized -> "Access revoked, pair again"
    ConnState.NotPaired -> "Not paired"
}

@Composable
private fun UpdateStatus(s: UpdateState) {
    val text = when (s) {
        UpdateState.Idle -> null
        UpdateState.Checking -> "Checking…"
        UpdateState.UpToDate -> "You're on the latest version."
        is UpdateState.Available -> "Version ${s.version} is available."
        is UpdateState.Downloading -> "Downloading ${s.version}…"
        is UpdateState.ReadyToInstall -> "Version ${s.version} is ready. It installs when you leave the app."
        is UpdateState.Installing -> "Installing ${s.version}…"
        is UpdateState.Failed -> s.message
    }
    if (text != null) {
        Text(text, style = MaterialTheme.typography.bodyMedium, color = if (s is UpdateState.Failed) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface)
    }
    if (s is UpdateState.Downloading) {
        LinearProgressIndicator(progress = { s.progress }, modifier = Modifier.fillMaxWidth())
    }
}

@Composable
private fun Card(title: String, content: @Composable () -> Unit) {
    Surface(color = MaterialTheme.colorScheme.surfaceContainer, shape = RoundedCornerShape(24.dp)) {
        Column(Modifier.fillMaxWidth().padding(18.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(title, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
            content()
        }
    }
}

@Composable
private fun SwitchRow(title: String, subtitle: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable { onChange(!checked) }.padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Switch(checked = checked, onCheckedChange = onChange)
    }
}
