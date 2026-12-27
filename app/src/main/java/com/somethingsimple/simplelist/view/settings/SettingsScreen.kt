package com.somethingsimple.simplelist.view.settings

import android.os.Build
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.somethingsimple.simplelist.BuildConfig
import com.somethingsimple.simplelist.R
import com.somethingsimple.simplelist.data.Appearance
import com.somethingsimple.simplelist.data.ThemeMode
import com.somethingsimple.simplelist.ui.LayoutTokens
import com.somethingsimple.simplelist.ui.SimpleListTheme
import kotlinx.coroutines.launch

@Composable
fun SettingsRoute(model: SettingsViewModel, appearance: Appearance, onBack: () -> Unit) {
    val error by model.storageError.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    val message = stringResource(R.string.settings_error)
    LaunchedEffect(error) {
        if (error) {
            snackbar.showSnackbar(message)
            model.dismissError()
        }
    }
    SettingsScreen(appearance, model::setTheme, model::setDynamicColors, onBack, snackbar)
}

@Composable
private fun SettingsScreen(
    appearance: Appearance,
    onTheme: (ThemeMode) -> Unit,
    onDynamicColors: (Boolean) -> Unit,
    onBack: () -> Unit,
    snackbar: SnackbarHostState = remember { SnackbarHostState() },
) {
    val colors = MaterialTheme.colorScheme
    Scaffold(
        containerColor = colors.surface,
        snackbarHost = { SnackbarHost(snackbar) },
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.settings), style = MaterialTheme.typography.headlineSmall) },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("settingsBack")) {
                        Icon(painterResource(R.drawable.ic_arrow_back_24dp), stringResource(R.string.back))
                    }
                },
            )
        },
    ) { padding ->
        Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.TopCenter) {
            Column(
                Modifier.widthIn(max = 600.dp).fillMaxWidth()
                    .verticalScroll(rememberScrollState()).padding(LayoutTokens.gutter),
                verticalArrangement = Arrangement.spacedBy(LayoutTokens.gap),
            ) {
                SectionTitle(stringResource(R.string.theme))
                val largeText = LocalDensity.current.fontScale > 1.3f
                FlowRow(
                    Modifier.fillMaxWidth().selectableGroup(),
                    maxItemsInEachRow = if (largeText) 1 else 3,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    ThemeMode.entries.forEach { mode ->
                        ThemeChoice(mode, appearance.theme == mode, { onTheme(mode) }, Modifier.weight(1f), largeText)
                    }
                }
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    Row(
                        Modifier.fillMaxWidth().clip(MaterialTheme.shapes.large)
                            .background(colors.surfaceContainer)
                            .testTag("dynamicColors")
                            .toggleable(appearance.dynamicColors, role = Role.Switch, onValueChange = onDynamicColors)
                            .padding(horizontal = 18.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Canvas(Modifier.size(28.dp)) {
                            val radius = size.width * .28f
                            drawCircle(colors.tertiary, radius, Offset(radius, size.height - radius))
                            drawCircle(colors.secondary, radius, Offset(size.width - radius, size.height - radius))
                            drawCircle(colors.primary, radius, Offset(center.x, radius))
                        }
                        Text(stringResource(R.string.dynamic_color), Modifier.weight(1f))
                        Switch(checked = appearance.dynamicColors, onCheckedChange = null)
                    }
                }
                Spacer(Modifier.height(4.dp))
                SectionTitle(stringResource(R.string.about))
                AboutApp(snackbar)
            }
        }
    }
}

@Composable
private fun SectionTitle(title: String) {
    Text(
        title, Modifier.padding(start = 4.dp).semantics { heading() }, color = MaterialTheme.colorScheme.primary,
        style = MaterialTheme.typography.titleMedium,
    )
}

@Composable
private fun ThemeChoice(
    mode: ThemeMode,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier,
    largeText: Boolean,
) {
    val colors = MaterialTheme.colorScheme
    val shape = MaterialTheme.shapes.medium
    val label = when (mode) {
        ThemeMode.SYSTEM -> R.string.theme_system
        ThemeMode.LIGHT -> R.string.theme_light
        ThemeMode.DARK -> R.string.theme_dark
    }
    val choice = modifier.clip(shape)
        .background(if (selected) colors.primaryContainer else colors.surfaceContainer)
        .then(if (selected) Modifier.border(2.dp, colors.primary, shape) else Modifier)
        .testTag("theme-${mode.key}")
        .selectable(selected, role = Role.RadioButton, onClick = onClick)
    if (largeText) {
        Row(
            choice.heightIn(min = 56.dp).padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            RadioButton(selected, onClick = null)
            Text(stringResource(label), color = if (selected) colors.onPrimaryContainer else colors.onSurface)
        }
        return
    }
    Column(
        choice.padding(horizontal = 6.dp, vertical = 14.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Box {
            ThemeIllustration(mode)
            if (selected) {
                Icon(
                    painterResource(R.drawable.ic_done_24dp), null,
                    Modifier.align(Alignment.BottomEnd).size(22.dp)
                        .background(colors.primary, CircleShape).padding(3.dp),
                    tint = colors.onPrimary,
                )
            }
        }
        Text(
            stringResource(label), style = MaterialTheme.typography.labelMedium,
            color = if (selected) colors.onPrimaryContainer else colors.onSurface,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun ThemeIllustration(mode: ThemeMode) {
    val accent = MaterialTheme.colorScheme.primary
    Canvas(Modifier.size(54.dp, 62.dp).clip(RoundedCornerShape(10.dp))) {
        val split = when (mode) {
            ThemeMode.SYSTEM -> center.x
            ThemeMode.LIGHT -> size.width
            ThemeMode.DARK -> 0f
        }
        for (dark in listOf(false, true)) {
            clipRect(left = if (dark) split else 0f, right = if (dark) size.width else split) {
                val ink = if (dark) Color.White else Color(0xFF25232F)
                drawRect(if (dark) Color(0xFF25232F) else Color.White)
                drawLine(accent, Offset(10.dp.toPx(), 12.dp.toPx()), Offset(29.dp.toPx(), 12.dp.toPx()),
                    5.dp.toPx(), StrokeCap.Round)
                repeat(3) { row ->
                    val y = (26 + row * 10).dp.toPx()
                    drawCircle(ink.copy(alpha = .7f), 2.dp.toPx(), Offset(10.dp.toPx(), y))
                    drawLine(ink.copy(alpha = .42f), Offset(18.dp.toPx(), y), Offset(44.dp.toPx(), y),
                        3.dp.toPx(), StrokeCap.Round)
                }
            }
        }
    }
}

@Composable
private fun AboutApp(snackbar: SnackbarHostState) {
    var showPrivacy by rememberSaveable { mutableStateOf(false) }
    if (showPrivacy) {
        AlertDialog(
            onDismissRequest = { showPrivacy = false },
            title = { Text(stringResource(R.string.privacy_title)) },
            text = { Text(stringResource(R.string.privacy_text), Modifier.verticalScroll(rememberScrollState())) },
            confirmButton = {
                TextButton(onClick = { showPrivacy = false }) {
                    Text(stringResource(android.R.string.ok))
                }
            },
        )
    }

    val uriHandler = LocalUriHandler.current
    val scope = rememberCoroutineScope()
    val link = stringResource(R.string.prefs_ghub_link)
    val error = stringResource(R.string.link_error)
    val colors = MaterialTheme.colorScheme
    Column(
        Modifier.fillMaxWidth().clip(MaterialTheme.shapes.large).background(colors.surfaceContainer),
    ) {
        ListItem(
            headlineContent = { Text(stringResource(R.string.prefs_developer_title)) },
            supportingContent = { Text(stringResource(R.string.prefs_developer)) },
            colors = ListItemDefaults.colors(containerColor = Color.Transparent),
        )
        HorizontalDivider(Modifier.padding(horizontal = 16.dp), color = colors.outlineVariant)
        ListItem(
            headlineContent = { Text(stringResource(R.string.prefs_version_title)) },
            trailingContent = { Text(BuildConfig.VERSION_NAME, style = MaterialTheme.typography.bodyMedium) },
            colors = ListItemDefaults.colors(containerColor = Color.Transparent),
        )
        HorizontalDivider(Modifier.padding(horizontal = 16.dp), color = colors.outlineVariant)
        ListItem(
            headlineContent = { Text(stringResource(R.string.privacy_title), color = colors.primary) },
            colors = ListItemDefaults.colors(containerColor = Color.Transparent),
            modifier = Modifier.clickable(role = Role.Button) { showPrivacy = true },
        )
        HorizontalDivider(Modifier.padding(horizontal = 16.dp), color = colors.outlineVariant)
        ListItem(
            headlineContent = { Text(stringResource(R.string.prefs_ghub), color = colors.primary) },
            trailingContent = { Icon(painterResource(R.drawable.ic_arrow_forward_24dp), null, tint = colors.primary) },
            colors = ListItemDefaults.colors(containerColor = Color.Transparent),
            modifier = Modifier.clickable(role = Role.Button) {
                try {
                    uriHandler.openUri(link)
                } catch (_: IllegalArgumentException) {
                    scope.launch { snackbar.showSnackbar(error) }
                }
            },
        )
    }
}

@Preview(widthDp = 360, heightDp = 720, locale = "ru")
@Preview(widthDp = 320, heightDp = 720, fontScale = 1.8f, locale = "ru")
@Composable
private fun SettingsPreview() {
    SimpleListTheme(dynamic = false, darkMode = false) {
        SettingsScreen(Appearance(), {}, {}, {})
    }
}

@Preview(widthDp = 600, heightDp = 720)
@Composable
private fun DarkSettingsPreview() {
    SimpleListTheme(dynamic = false, darkMode = true) {
        SettingsScreen(Appearance(ThemeMode.DARK, false), {}, {}, {})
    }
}
