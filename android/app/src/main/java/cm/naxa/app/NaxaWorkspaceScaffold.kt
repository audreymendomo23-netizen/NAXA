package cm.naxa.app

import androidx.compose.runtime.saveable.rememberSaveable

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.HelpOutline
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch

internal data class WorkspaceDestination(
    val label: String,
    val outlined: ImageVector,
    val filled: ImageVector = outlined
)

internal data class WorkspaceAction(val label: String, val onClick: () -> Unit)

@Composable
internal fun NaxaWorkspaceScaffold(
    title: String,
    destinations: List<WorkspaceDestination>,
    selected: Int,
    onSelect: (Int) -> Unit,
    menuActions: List<WorkspaceAction>,
    drawerActions: List<WorkspaceAction> = emptyList(),
    showBottomBar: Boolean = true,
    content: @Composable (PaddingValues) -> Unit
) {
    var help by rememberSaveable { mutableStateOf(false) }
    if (help) {
        androidx.compose.ui.window.Dialog(onDismissRequest = { help=false },
            properties = androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth=false)) {
            Surface(Modifier.fillMaxSize()) { NativeHelp { help=false } }
        }
    }
    val drawer = rememberDrawerState(DrawerValue.Closed)
    val scope = rememberCoroutineScope()
    var menuOpen by remember { mutableStateOf(false) }
    val haptic = androidx.compose.ui.platform.LocalHapticFeedback.current
    fun select(index: Int) {
        if (index != selected) haptic.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.TextHandleMove)
        onSelect(index)
    }
    val primary = destinations.take(4)
    val secondary = destinations.drop(4)
    val hasDrawer = true
    ModalNavigationDrawer(
        drawerState = drawer,
        // Leave the system edge free for predictive back.
        gesturesEnabled = false,
        drawerContent = {
            ModalDrawerSheet(drawerContainerColor = NaxaBackground) {
                Column(Modifier.verticalScroll(rememberScrollState()).padding(16.dp)) {
                    Row(Modifier.fillMaxWidth().padding(bottom = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                        if (title == "NAXA+") NaxaBrandWordmark() else Text(title, Modifier.weight(1f), style = MaterialTheme.typography.titleLarge)
                        Spacer(Modifier.weight(0.1f))
                        AppearanceButton()
                    }
                    HorizontalDivider(Modifier.padding(bottom = 12.dp))
                    secondary.forEachIndexed { offset, destination ->
                        val index = offset + primary.size
                        NavigationDrawerItem(
                            label = { Text(destination.label) },
                            icon = { Icon(destination.icon(index == selected), null) },
                            selected = index == selected,
                            onClick = { select(index); scope.launch { drawer.close() } }
                        )
                    }
                    NavigationDrawerItem(label = { Text("Centre d’aide") },
                        icon = { Icon(Icons.Rounded.HelpOutline, null) }, selected = false,
                        onClick = { scope.launch { drawer.close(); help = true } })
                    (LocalModules.current + drawerActions).forEach { action ->
                        NavigationDrawerItem(
                            label = { Text(action.label) },
                            selected = false,
                            onClick = { scope.launch { drawer.close(); action.onClick() } }
                        )
                    }
                }
            }
        }
    ) {
        BoxWithConstraints(Modifier.fillMaxSize()) {
            val useRail = maxWidth >= 720.dp
            val tight = maxWidth < 360.dp
            val iconsOnly = androidx.compose.ui.platform.LocalDensity.current.fontScale > 1.25f
            Scaffold(
                containerColor = NaxaBackground,
                topBar = {
                    Row(
                        Modifier.fillMaxWidth().heightIn(min = 56.dp).padding(horizontal = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (hasDrawer) {
                            IconButton(onClick = { scope.launch { drawer.open() } }) {
                                Icon(Icons.Rounded.Menu, contentDescription = "Ouvrir le menu")
                            }
                        }
                        if (title == "NAXA+") {
                            NaxaBrandWordmark()
                        } else {
                            Text(
                                title, style = MaterialTheme.typography.titleLarge, maxLines = 1,
                                overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f)
                            )
                        }
                        if (title == "NAXA+") Spacer(Modifier.weight(1f))
                        if (menuActions.isNotEmpty()) Box {
                            IconButton(onClick = { menuOpen = true }) {
                                Icon(Icons.Rounded.MoreVert, contentDescription = "Plus d’actions")
                            }
                            DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                                menuActions.forEach { action ->
                                    DropdownMenuItem(text = { Text(action.label) }, onClick = {
                                        menuOpen = false
                                        action.onClick()
                                    })
                                }
                            }
                        }
                    }
                },
                bottomBar = {
                    if (!useRail && primary.isNotEmpty()) {
                        // Keep system padding while the navigation itself is retracted.
                        Box(Modifier.navigationBarsPadding()) {
                            AnimatedVisibility(
                                visible = showBottomBar,
                                enter = slideInVertically(navigationSpring()) { it },
                                exit = slideOutVertically(navigationSpring()) { it }
                            ) {
                                Surface(
                                    Modifier.padding(horizontal = if (tight) 4.dp else 12.dp, vertical = 6.dp),
                                    shape = RoundedCornerShape(100.dp),
                                    color = MaterialTheme.colorScheme.surfaceContainer,
                                    shadowElevation = 6.dp
                                ) {
                                    NavigationBar(
                                        containerColor = MaterialTheme.colorScheme.surfaceContainer,
                                        windowInsets = WindowInsets(0, 0, 0, 0)
                                    ) {
                                        primary.forEachIndexed { index, destination ->
                                            NavigationBarItem(
                                                selected = selected == index,
                                                onClick = { select(index) },
                                                icon = { Icon(destination.icon(selected == index), if (iconsOnly) destination.label else null) },
                                                label = if (iconsOnly) null else ({ Text(destination.label,
                                                    style = if (tight) MaterialTheme.typography.labelSmall else MaterialTheme.typography.labelMedium,
                                                    maxLines = 1, overflow = TextOverflow.Ellipsis) }),
                                                colors = NavigationBarItemDefaults.colors(
                                                    indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                                                    selectedIconColor = NaxaGreen
                                                )
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            ) { insets ->
                if (useRail && primary.isNotEmpty()) {
                    Row(Modifier.fillMaxSize().padding(insets)) {
                        NavigationRail(containerColor = NaxaCard, windowInsets = WindowInsets(0, 0, 0, 0)) {
                            primary.forEachIndexed { index, destination ->
                                NavigationRailItem(
                                    selected = selected == index,
                                    onClick = { select(index) },
                                    icon = { Icon(destination.icon(selected == index), null) },
                                    label = { Text(destination.label, maxLines = 1, overflow = TextOverflow.Ellipsis) }
                                )
                            }
                        }
                        Box(Modifier.weight(1f)) { content(PaddingValues()) }
                    }
                } else {
                    content(insets)
                }
            }
        }
    }
}

private fun WorkspaceDestination.icon(selected: Boolean) = if (selected) filled else outlined

private fun <T> navigationSpring() = spring<T>(dampingRatio = 0.8f, stiffness = Spring.StiffnessMediumLow)

@Composable
internal fun NaxaActionTile(
    title: String,
    subtitle: String,
    icon: ImageVector,
    modifier: Modifier = Modifier,
    highlighted: Boolean = false,
    onClick: () -> Unit
) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(if (pressed) 0.97f else 1f, navigationSpring(), label = "tilePress")
    val shape = MaterialTheme.shapes.large
    Surface(
        modifier.graphicsLayer { scaleX = scale; scaleY = scale },
        shape = shape,
        color = if (highlighted) MaterialTheme.colorScheme.primaryContainer else NaxaCard
    ) {
        Column(
            Modifier.fillMaxWidth().clickable(interactionSource = interaction, indication = ripple(), onClick = onClick)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(icon, contentDescription = null, tint = NaxaGreen)
            Text(title, style = MaterialTheme.typography.titleMedium, color = NaxaInk)
            Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = NaxaMuted)
        }
    }
}

@Composable
internal fun NaxaLoadingRows(modifier: Modifier = Modifier, label: String = "Chargement") {
    val motionEnabled = android.animation.ValueAnimator.areAnimatorsEnabled()
    val alpha = if (motionEnabled) {
        val animation = rememberInfiniteTransition(label = "loadingRows")
        val pulse by animation.animateFloat(
            initialValue = 0.52f,
            targetValue = 0.90f,
            animationSpec = infiniteRepeatable(tween(680), RepeatMode.Reverse),
            label = "loadingPulse"
        )
        pulse
    } else 0.75f
    Column(modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(label, style = MaterialTheme.typography.labelLarge)
        Surface(
            Modifier.fillMaxWidth().height(64.dp),
            shape = MaterialTheme.shapes.large,
            color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = alpha)
        ) {}
        Surface(
            Modifier.fillMaxWidth(.72f).height(24.dp),
            shape = MaterialTheme.shapes.medium,
            color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = alpha)
        ) {}
    }
}
