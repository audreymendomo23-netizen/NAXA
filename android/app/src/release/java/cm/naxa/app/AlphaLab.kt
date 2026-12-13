package cm.naxa.app

@androidx.compose.runtime.Composable
internal fun AlphaLab(back: () -> Unit) {
    androidx.compose.runtime.LaunchedEffect(Unit) { back() }
}
