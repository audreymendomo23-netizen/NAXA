package cm.naxa.app

import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.*
import androidx.compose.ui.graphics.painter.BitmapPainter
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.*
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat

internal object NaxaPalette {
    val white=Color.White
    val leaf=Color(0xFF159447)
    val sun=Color(0xFFFFDF00)
    val mint=Color(0xFFE2F5E9)
    val info=Color(0xFF2878C8)
    val transit=Color(0xFF159C9A)
    val waiting=Color(0xFFE99A24)
    val danger=Color(0xFFD94C55)
    val slate=Color(0xFF64748B)
    val ink=Color(0xFF0B1D15)
    val forest=Color(0xFF096D35)
    val night=Color(0xFF0B1511)
    val panel=Color(0xFF152820)
}

// Only packaged editorial photos. No private, patient or remote content in this cache.
private val editorialPhotos=object:android.util.LruCache<String,android.graphics.Bitmap>(6*1024*1024) {
    override fun sizeOf(key:String,value:android.graphics.Bitmap)=value.allocationByteCount
}

@Composable
internal fun editorialPhoto(id:Int):androidx.compose.ui.graphics.painter.Painter {
    val res=LocalContext.current.resources
    val config=LocalConfiguration.current
    val width=(config.screenWidthDp*LocalDensity.current.density).toInt().coerceIn(320,2048)
    val path=remember(res,id,config.uiMode,config.densityDpi,config.orientation) {
        android.util.TypedValue().also { res.getValue(id,it,true) }.string?.toString().orEmpty()
    }
    if(path.isBlank() || path.endsWith(".xml")) return painterResource(id)
    // Reset immediately on a resource change, including while the previous decode is in flight.
    return key(res,id,path,width) {
        val cacheKey="$path/$width"
        var bitmap by remember { mutableStateOf(editorialPhotos.get(cacheKey)) }
        LaunchedEffect(Unit) {
            if(bitmap==null) bitmap=kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                editorialPhotos.get(cacheKey) ?: decodeEditorialPhoto(res,id,width)?.also {
                    it.prepareToDraw()
                    editorialPhotos.put(cacheKey,it)
                }
            }
        }
        val placeholder=MaterialTheme.colorScheme.surfaceVariant
        remember(bitmap,placeholder) {
            bitmap?.let { BitmapPainter(it.asImageBitmap()) }
                ?: androidx.compose.ui.graphics.painter.ColorPainter(placeholder)
        }
    }
}

private fun decodeEditorialPhoto(res:android.content.res.Resources,id:Int,width:Int):android.graphics.Bitmap? {
    val opts=android.graphics.BitmapFactory.Options().apply {
        inJustDecodeBounds=true
        inScaled=false
        inSampleSize=1
    }
    android.graphics.BitmapFactory.decodeResource(res,id,opts)
    while(opts.outWidth/(opts.inSampleSize*2)>=width && opts.outHeight/(opts.inSampleSize*2)>=width/2) {
        opts.inSampleSize*=2
    }
    opts.inJustDecodeBounds=false
    return android.graphics.BitmapFactory.decodeResource(res,id,opts)
}

@Composable internal fun Entrance(modifier:Modifier=Modifier, content:@Composable ()->Unit) {
    val progress=remember { Animatable(if(android.animation.ValueAnimator.areAnimatorsEnabled()) 0f else 1f) }
    LaunchedEffect(Unit) { if(progress.value<1f) progress.animateTo(1f,tween(310,easing=FastOutSlowInEasing)) }
    Box(modifier.graphicsLayer {
        // Avoid allocating a full-screen translucent buffer on compact devices.
        alpha=if(size.width<720f) 1f else progress.value
        translationY=(1f-progress.value)*18.dp.toPx()
    }) { content() }
}

@Composable internal fun EntryScene(age:Boolean, body:@Composable ColumnScope.()->Unit) {
    val scroll=rememberScrollState()
    val height=LocalConfiguration.current.screenHeightDp
    val window=(LocalContext.current as? android.app.Activity)?.window
    val view=LocalView.current
    val dark=MaterialTheme.colorScheme.background.luminance()<.5f
    val hero=(height*(if(age) .45f else .31f)).coerceIn(165f,460f).dp
    val motion=android.animation.ValueAnimator.areAnimatorsEnabled()
    val threshold=with(LocalDensity.current) { hero.toPx()*.61f }
    val underPhoto by remember(threshold) { derivedStateOf { scroll.value<threshold } }
    DisposableEffect(window,dark,underPhoto) {
        val controller=window?.let { WindowCompat.getInsetsController(it,view) }
        controller?.isAppearanceLightStatusBars=!dark && !underPhoto
        onDispose { controller?.isAppearanceLightStatusBars=!dark }
    }
    val base=NaxaBackground
    NaxaReadingPane(Modifier.fillMaxSize()) {
        Box(Modifier.fillMaxSize()) {
            Column(Modifier.fillMaxSize().imePadding().verticalScroll(scroll).navigationBarsPadding()) {
                Box(Modifier.fillMaxWidth().height(hero).clip(RectangleShape)) {
                    val photo=editorialPhoto(if(age) R.drawable.naxa_duty else R.drawable.naxa_welcome)
                    val readiness=if(photo is BitmapPainter) Modifier.testTag("entry_photo_ready") else Modifier
                    Image(photo,null,Modifier.fillMaxSize().then(readiness).graphicsLayer {
                            val shift=if(motion)(scroll.value/size.height.coerceAtLeast(1f)).coerceIn(0f,.9f) else 0f
                            translationY=shift*size.height*.35f
                            scaleX=1.01f+shift*.11f
                            scaleY=scaleX
                        },contentScale=ContentScale.Crop)
                    Box(Modifier.matchParentSize().background(Brush.verticalGradient(
                        0f to Color(0xAA001C10),.36f to Color.Transparent,.65f to Color.Transparent,1f to base)))
                    EntryWave(Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(48.dp),base)
                    Row(Modifier.fillMaxWidth().statusBarsPadding().padding(20.dp,12.dp),
                        horizontalArrangement=Arrangement.SpaceBetween,verticalAlignment=Alignment.CenterVertically){
                        NaxaBrandWordmark()
                        Surface(shape=CircleShape,color=base.copy(alpha=.95f)) { AppearanceButton() }
                    }
                }
                Entrance(Modifier.align(Alignment.CenterHorizontally).widthIn(max=520.dp).fillMaxWidth()) {
                    Column(Modifier.fillMaxWidth().padding(horizontal=24.dp).padding(bottom=20.dp),content=body)
                }
            }
            // Keep the hero edge-to-edge, then protect the clock as the form scrolls underneath.
            if (!underPhoto) Spacer(Modifier.fillMaxWidth().windowInsetsTopHeight(WindowInsets.statusBars).background(base))
        }
    }
}

@Composable internal fun SearchScene(offset:()->Int={0},onSearch:()->Unit) {
    val short = LocalConfiguration.current.screenHeightDp < 700
    val motion=android.animation.ValueAnimator.areAnimatorsEnabled()
    val haptic=LocalHapticFeedback.current
    Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(30.dp))) {
        val hero=editorialPhoto(R.drawable.naxa_market)
        val readiness=if(hero is BitmapPainter) Modifier.testTag("guest_photo_ready") else Modifier
        Image(hero,null,Modifier.matchParentSize().then(readiness).graphicsLayer {
            if(motion) {
                val distance=(offset()/size.height.coerceAtLeast(1f)).coerceIn(0f,1f)
                scaleX=1f+distance*.26f
                scaleY=scaleX
                translationY=distance*size.height*.12f
            }
        },contentScale=ContentScale.Crop)
        Box(Modifier.matchParentSize().background(Brush.verticalGradient(listOf(
            Color(0x1502190D),Color(0xEF021E12)))))
        Column(Modifier.fillMaxWidth().heightIn(min=(LocalConfiguration.current.screenHeightDp * (if(short) .26f else .29f)).coerceIn(158f,306f).dp)
            .padding(18.dp),verticalArrangement=Arrangement.Bottom) {
            Text("Votre pharmacie",style=if(short) MaterialTheme.typography.headlineSmall else MaterialTheme.typography.headlineLarge,color=Color.White,
                modifier=Modifier.semantics { heading() })
            Spacer(Modifier.height(16.dp))
            Surface(onClick={haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove);onSearch()},
                color=Color.White,contentColor=NaxaPalette.ink,shape=RoundedCornerShape(32.dp)) {
                Row(Modifier.fillMaxWidth().heightIn(min=56.dp).padding(start=16.dp,end=8.dp,top=6.dp,bottom=6.dp),
                    verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(10.dp)) {
                    Icon(Icons.Rounded.Search,null,tint=NaxaPalette.forest)
                    Text("Rechercher un médicament",Modifier.weight(1f),style=MaterialTheme.typography.titleSmall)
                    Icon(Icons.Rounded.ArrowForward,null,Modifier.background(NaxaPalette.sun,CircleShape).padding(9.dp))
                }
            }
        }
    }
}

@Composable internal fun DeskShortcut(title:String,icon:ImageVector,modifier:Modifier=Modifier,
                                      emphasis:Boolean=false,action:()->Unit) {
    val palette=MaterialTheme.colorScheme
    Surface(onClick=action,modifier=modifier,shape=RoundedCornerShape(24.dp),
        color=if(emphasis)palette.primary else palette.surfaceContainer,
        contentColor=if(emphasis)palette.onPrimary else palette.onSurface) {
        val tint=if(emphasis) palette.onPrimary else palette.primary
        if (LocalDensity.current.fontScale <= 1.12f && LocalConfiguration.current.screenWidthDp >= 350) {
            Row(Modifier.heightIn(min=62.dp).padding(horizontal=14.dp,vertical=10.dp),
                verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(10.dp)) {
                Icon(icon,null,Modifier.size(24.dp),tint=tint)
                Text(title,style=MaterialTheme.typography.titleMedium)
            }
        } else {
            Column(Modifier.padding(12.dp),verticalArrangement=Arrangement.spacedBy(6.dp)) {
                Icon(icon,null,Modifier.size(24.dp),tint=tint)
                Text(title,style=MaterialTheme.typography.titleMedium)
            }
        }
    }
}

// Only presentation participates in the transition. The editor and the request
// stay mounted exactly once, including when the keyboard is dismissed.
@OptIn(ExperimentalSharedTransitionApi::class)
@Composable internal fun SearchHeader(compact:Boolean, results:Boolean) {
    SharedTransitionLayout(Modifier.fillMaxWidth()) {
        AnimatedContent(targetState=compact, label="Espace de recherche",
            transitionSpec={ fadeIn(tween(200)) togetherWith fadeOut(tween(145)) }) { small ->
            val photo=Modifier.sharedElement(
                rememberSharedContentState(key="pharmacy-search"),
                animatedVisibilityScope=this,
                boundsTransform={ _,_ -> tween(320,easing=FastOutSlowInEasing) },
                renderInOverlayDuringTransition=false)
            if(small) {
                val reveal = remember { Animatable(if (transition.currentState == EnterExitState.Visible) 1f else 0f) }
                LaunchedEffect(Unit) { reveal.animateTo(1f, tween(115, delayMillis=245)) }
                Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically,
                    horizontalArrangement=Arrangement.spacedBy(14.dp)) {
                    Image(editorialPhoto(R.drawable.naxa_market),null,Modifier.size(62.dp).then(photo)
                        .clip(RoundedCornerShape(19.dp)),contentScale=ContentScale.Crop)
                    Text(if(results) "Résultats" else "Recherche",style=MaterialTheme.typography.headlineMedium,
                        modifier=Modifier.graphicsLayer { alpha = reveal.value }.background(NaxaBackground).semantics { heading() })
                }
            } else {
                Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(28.dp))) {
                    Image(editorialPhoto(R.drawable.naxa_market),null,Modifier.matchParentSize().then(photo),
                        contentScale=ContentScale.Crop)
                    Box(Modifier.matchParentSize().background(Brush.verticalGradient(listOf(
                        Color.Transparent,Color(0xE0032016)))))
                    Column(Modifier.fillMaxWidth().heightIn(min=(LocalConfiguration.current.screenHeightDp*.32f)
                        .coerceIn(176f,310f).dp).padding(20.dp),verticalArrangement=Arrangement.Bottom) {
                        Text("Trouver un médicament",style=MaterialTheme.typography.headlineLarge,
                            color=Color.White,modifier=Modifier.semantics { heading() })
                    }
                }
            }
        }
    }
}

@Composable
private fun EntryWave(modifier: Modifier, base: Color) {
    val wave = remember { Animatable(if (android.animation.ValueAnimator.areAnimatorsEnabled()) 0f else 1f) }
    LaunchedEffect(Unit) { if (wave.value < 1f) wave.animateTo(1f, tween(620)) }
    val compact=LocalConfiguration.current.screenWidthDp<400
    val span=if(compact) 512 else 1024
    val depth=if(compact) 80 else 160
    val crest=remember(base,compact) {
        val bitmap=android.graphics.Bitmap.createBitmap(span*3/2,depth,android.graphics.Bitmap.Config.ARGB_8888)
        val canvas=android.graphics.Canvas(bitmap)
        if(compact) canvas.scale(.5f,.5f)
        val paint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG)
        fun layer(y: Float, color: Color) {
            paint.color = color.toArgb()
            val path = android.graphics.Path().apply {
                moveTo(0f,160f)
                lineTo(0f,y)
                cubicTo(320f,y-96f,540f,y+90f,848f,y)
                cubicTo(1120f,y-80f,1340f,y+54f,1536f,y-16f)
                lineTo(1536f,160f)
                close()
            }
            canvas.drawPath(path,paint)
        }
        layer(76f,NaxaPalette.leaf)
        layer(86f,base)
        bitmap.prepareToDraw()
        bitmap.asImageBitmap()
    }
    Canvas(modifier) {
        drawImage(crest,srcOffset=androidx.compose.ui.unit.IntOffset((wave.value*span/2).toInt(),0),
            srcSize=androidx.compose.ui.unit.IntSize(span,depth),
            dstSize=androidx.compose.ui.unit.IntSize(size.width.toInt().coerceAtLeast(1),size.height.toInt().coerceAtLeast(1)))
    }
}

@Composable
internal fun UniverseBoard(onPharmacy: () -> Unit, onMarket: (Market) -> Unit) {
    val haptic = LocalHapticFeedback.current
    fun choose(market: Market?) {
        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        if (market == null) onPharmacy() else onMarket(market)
    }
    Column(Modifier.testTag("universe_board"),verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Surface(onClick = { choose(null) }, shape = RoundedCornerShape(24.dp),
            color = NaxaPalette.forest, contentColor = Color.White) {
            Row(Modifier.fillMaxWidth().padding(18.dp), verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Icon(Icons.Rounded.LocalPharmacy,null,Modifier.size(32.dp), tint = NaxaPalette.sun)
                Column(Modifier.weight(1f)) {
                    Text("Pharmacie", style = MaterialTheme.typography.titleLarge)
                    Text("Médicaments et pharmacies", style = MaterialTheme.typography.bodyMedium)
                }
                Icon(Icons.Rounded.ChevronRight,null)
            }
        }
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            val columns = when {
                maxWidth < 278.dp || LocalDensity.current.fontScale > 1.35f -> 1
                maxWidth >= 680.dp -> 4
                else -> 2
            }
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                publicMarketUniverses.chunked(columns).forEach { group ->
                    Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        group.forEach { market ->
                            val (icon, accent) = when (market) {
                                Market.PARA -> Icons.Rounded.Spa to NaxaPalette.leaf
                                Market.BABY -> Icons.Rounded.ChildCare to NaxaPalette.waiting
                                Market.EXAMS -> Icons.Rounded.Science to NaxaPalette.info
                                else -> Icons.Rounded.Home to NaxaPalette.transit
                            }
                            Surface(onClick = { choose(market) }, modifier = Modifier.weight(1f).fillMaxHeight(),
                                shape = RoundedCornerShape(22.dp), color = NaxaCard) {
                                Column(Modifier.padding(14.dp),verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Row(Modifier.fillMaxWidth(),verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween) {
                                        Icon(icon,null,Modifier.background(accent.copy(alpha=.17f),CircleShape).padding(8.dp),tint=NaxaInk)
                                        Icon(Icons.Rounded.ChevronRight,null,tint=NaxaMuted)
                                    }
                                    Text(market.label,style=MaterialTheme.typography.titleMedium,color=NaxaInk)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun CartRemovalButton(label: String, enabled: Boolean, requestConfirmation: () -> Unit) {
    val source = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val squeeze by animateFloatAsState(if (pressed) .74f else 1f,tween(140),label="Retrait")
    IconButton(onClick=requestConfirmation,enabled=enabled,interactionSource=source) {
        val colors = MaterialTheme.colorScheme
        Box(Modifier.graphicsLayer { scaleX=squeeze; scaleY=squeeze }
            .background(if(enabled) colors.errorContainer else colors.surfaceContainerHigh,CircleShape)
            .padding(horizontal=11.dp,vertical=7.dp)) {
            Icon(Icons.Rounded.DeleteOutline,label,Modifier.size(20.dp),
                tint=if(enabled) colors.onErrorContainer else colors.onSurfaceVariant)
        }
    }
}
