package cm.naxa.app

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.*
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupPositionProvider
import androidx.compose.ui.window.PopupProperties
import kotlin.math.PI
import kotlin.math.sin

@Composable
internal fun DeliverySquashToggle(checked: Boolean, onCheckedChange: (Boolean) -> Unit, enabled: Boolean) {
    val progress by animateFloatAsState(if (checked) 1f else 0f, tween(200), label = "Interrupteur de livraison")
    val colors = MaterialTheme.colorScheme
    val interactions = remember { MutableInteractionSource() }
    Box(
        Modifier.size(52.dp, 48.dp)
            .toggleable(value=checked, enabled=enabled, role=Role.Switch, interactionSource=interactions,
                indication=null, onValueChange=onCheckedChange)
            .semantics { contentDescription = "Livraison à domicile" },
        contentAlignment=Alignment.Center
    ) {
        Canvas(Modifier.size(52.dp,32.dp)) {
            val alpha = if (enabled) 1f else .45f
            val outline = colors.outline.copy(alpha=alpha)
            drawRoundRect(if (checked) colors.primary.copy(alpha=alpha) else outline,cornerRadius=CornerRadius(16.dp.toPx()))
            if (!checked) drawRoundRect(colors.surfaceVariant, Offset(2.dp.toPx(),2.dp.toPx()),
                Size(size.width-4.dp.toPx(),size.height-4.dp.toPx()),CornerRadius(14.dp.toPx()))
            val squash = sin(progress*PI).toFloat().coerceIn(0f,1f)
            val width = (16f+8f*progress+5f*squash).dp.toPx()
            val height = (16f+8f*progress-3f*squash).dp.toPx()
            val cx = (16f+20f*progress).dp.toPx()
            drawRoundRect(if (checked) colors.onPrimary.copy(alpha=alpha) else outline,
                Offset(cx-width/2,(size.height-height)/2),Size(width,height),CornerRadius(height/2))
        }
    }
}

@Composable
internal fun DeliveryPressButton(enabled: Boolean, action: () -> Unit) {
    val interaction=remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(if (pressed && enabled) .96f else 1f, tween(100),label="Appui sur Enregistrer")
    val colors=MaterialTheme.colorScheme
    val shape=MaterialTheme.shapes.extraLarge
    Box(
        Modifier.heightIn(min=48.dp)
            .clip(shape)
            .clickable(interactionSource=interaction,indication=null,enabled=enabled,role=Role.Button,onClick=action),
        contentAlignment=Alignment.Center
    ) {
        Surface(
            modifier=Modifier.graphicsLayer { scaleX=scale; scaleY=scale },
            shape=shape,
            color=if(enabled) colors.primary else colors.onSurface.copy(alpha=.12f),
            contentColor=if(enabled) colors.onPrimary else colors.onSurface.copy(alpha=.38f)
        ) {
            Text("Enregistrer la zone", Modifier.padding(horizontal=24.dp,vertical=12.dp),
                style=MaterialTheme.typography.labelLarge)
        }
    }
}

@Composable
internal fun ShortOriginMenu(expanded: Boolean,onDismissRequest: () -> Unit,content: @Composable ColumnScope.() -> Unit) {
    var retained by remember { mutableStateOf(false) }
    val fraction by animateFloatAsState(
        targetValue=if (expanded) 1f else 0f, animationSpec=tween(150), label="Transition du menu",
        finishedListener={ if (it == 0f && !expanded) retained=false }
    )
    LaunchedEffect(expanded) { if (expanded) retained=true }
    if (!expanded && !retained) return
    val gap = with(LocalDensity.current) { 4.dp.roundToPx() }
    var origin by remember { mutableStateOf(TransformOrigin(0f,0f)) }
    val position = remember(gap) {
        object : PopupPositionProvider {
            override fun calculatePosition(anchorBounds:IntRect,windowSize:IntSize,layoutDirection:LayoutDirection,
                popupContentSize:IntSize):IntOffset {
                val below=anchorBounds.bottom+gap
                val fitBelow=below+popupContentSize.height<=windowSize.height
                val start=if(layoutDirection==LayoutDirection.Ltr) anchorBounds.left else anchorBounds.right-popupContentSize.width
                val x=start.coerceIn(0,(windowSize.width-popupContentSize.width).coerceAtLeast(0))
                val y=(if(fitBelow) below else anchorBounds.top-gap-popupContentSize.height)
                    .coerceIn(0,(windowSize.height-popupContentSize.height).coerceAtLeast(0))
                origin=TransformOrigin(if(layoutDirection==LayoutDirection.Ltr) 0f else 1f,if(fitBelow) 0f else 1f)
                return IntOffset(x,y)
            }
        }
    }
    Popup(popupPositionProvider=position,onDismissRequest={ if (expanded) onDismissRequest() },
        properties=PopupProperties(focusable=expanded)) {
        val exitGuard = if (expanded) Modifier else Modifier.clearAndSetSemantics { }.pointerInput(Unit) {
            awaitPointerEventScope {
                while (true) awaitPointerEvent(PointerEventPass.Initial).changes.forEach { it.consume() }
            }
        }
        Surface(
            modifier=Modifier.then(exitGuard).widthIn(min=148.dp,max=280.dp).heightIn(max=292.dp).graphicsLayer {
                alpha=fraction
                scaleX=.94f+.06f*fraction
                scaleY=scaleX
                transformOrigin=origin
            },
            shape=MaterialTheme.shapes.extraSmall,
            color=MaterialTheme.colorScheme.surfaceContainer,
            tonalElevation=3.dp,
            shadowElevation=6.dp,
        ) {
            Column(Modifier.verticalScroll(rememberScrollState()).padding(vertical=4.dp),content=content)
        }
    }
}
