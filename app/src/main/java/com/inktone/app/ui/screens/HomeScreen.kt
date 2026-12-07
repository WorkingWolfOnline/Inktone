package com.inktone.app.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoStories
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.Extension
import androidx.compose.material.icons.filled.LocalFlorist
import androidx.compose.material.icons.filled.LibraryMusic
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Style
import androidx.compose.material.icons.filled.Wallpaper
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.runtime.remember
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.inktone.app.data.ReminderScripts
import com.inktone.app.data.model.Book
import com.inktone.app.ui.components.VideoSurface
import com.inktone.app.ui.navigation.AppDestination
import com.inktone.app.ui.theme.Gold
import com.inktone.app.ui.theme.GoldBright
import kotlin.math.sin

/**
 * 首页（主界面）：水墨背景 + 两个主入口 + 五个小入口 + 今日专注 + 书架预览。
 */
@Composable
fun HomeScreen(
    books: List<Book>,
    focusSeconds: Long,
    homeVideoPath: String? = null,
    @androidx.annotation.RawRes homeRawRes: Int? = null,
    lightBackground: Boolean = false,
    onOpenDrawer: () -> Unit,
    onNavigate: (AppDestination) -> Unit,
    onOpenBook: (String) -> Unit,
    onImport: () -> Unit
) {
    val backdrop = remember { BackdropState() }
    val density = LocalDensity.current
    val cfg = LocalConfiguration.current
    val screenWpx = with(density) { cfg.screenWidthDp.dp.toPx() }.coerceAtLeast(1f)

    val effectiveLight = lightBackground

    Box(Modifier.fillMaxSize()) {
        if (homeRawRes != null || homeVideoPath != null) {
            VideoSurface(
                modifier = Modifier.fillMaxSize(),
                filePath = homeVideoPath,
                rawRes = homeRawRes,
                frameIntervalMs = 130L,
                onFrame = { bmp, w, _ ->
                    backdrop.update(bmp, w / screenWpx)
                }
            )
            // 压暗一层，保证文字可读
            Box(
                Modifier
                    .fillMaxSize()
                    .background(
                        if (lightBackground) Brush.verticalGradient(
                            listOf(Color(0x22FFFFFF), Color(0x55FFFFFF), Color(0xCCF4EDE0))
                        ) else Brush.verticalGradient(
                            listOf(Color(0x33000000), Color(0x66000000), Color(0xE6000000))
                        )
                    )
            )
        } else {
            InkLandscape(Modifier.fillMaxSize())
        }

        Column(
            Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 18.dp)
        ) {
            HeaderBar(onOpenDrawer = onOpenDrawer, onNavigate = onNavigate, light = effectiveLight)

            Spacer(Modifier.height(18.dp))

            Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = "一页一世界",
                    color = titleColor(effectiveLight),
                    fontSize = 22.sp,
                    letterSpacing = 8.sp,
                    fontFamily = FontFamily.Serif
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "一静一从容",
                    color = titleColor(effectiveLight),
                    fontSize = 22.sp,
                    letterSpacing = 8.sp,
                    fontFamily = FontFamily.Serif
                )
            }

            Spacer(Modifier.height(30.dp))

            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                PrimaryCard(
                    light = effectiveLight,
                    icon = Icons.Filled.AutoStories,
                    title = "开始阅读",
                    subtitle = if (books.isEmpty()) "导入第一本书" else "导入文件 · 沉浸阅读",
                    modifier = Modifier.weight(1f),
                    onClick = { if (books.isEmpty()) onImport() else onNavigate(AppDestination.Bookshelf) }
                )
                PrimaryCard(
                    light = effectiveLight,
                    icon = Icons.Filled.Explore,
                    title = "指南针拍照",
                    subtitle = "按东南西北记录空间",
                    modifier = Modifier.weight(1f),
                    onClick = { onNavigate(AppDestination.Compass) }
                )
            }

            Spacer(Modifier.height(12.dp))

            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                MiniCard(Icons.Filled.LibraryMusic, "音乐库", Modifier.weight(1f), effectiveLight) {
                    onNavigate(AppDestination.MusicLibrary)
                }
                MiniCard(Icons.Filled.Wallpaper, "壁纸中心", Modifier.weight(1f), effectiveLight) {
                    onNavigate(AppDestination.Wallpaper)
                }
                MiniCard(Icons.Filled.Extension, "拼图记忆", Modifier.weight(1f), effectiveLight) {
                    onNavigate(AppDestination.Puzzle)
                }
            }

            Spacer(Modifier.height(12.dp))

            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                MiniCard(Icons.Filled.Style, "知识卡片", Modifier.weight(1f), effectiveLight) {
                    onNavigate(AppDestination.Knowledge)
                }
                MiniCard(Icons.Filled.LocalFlorist, "拾花集", Modifier.weight(1f), effectiveLight) {
                    onNavigate(AppDestination.FlowerCollection)
                }
            }

            Spacer(Modifier.height(20.dp))

            FocusBar(
                light = effectiveLight,
                focusSeconds = focusSeconds,
                onClick = { onNavigate(AppDestination.Bookshelf) }
            )

            Spacer(Modifier.height(24.dp))

            ShelfPreview(
                light = effectiveLight,
                books = books,
                onOpenBook = onOpenBook,
                onOpenAll = { onNavigate(AppDestination.Bookshelf) },
                onImport = onImport
            )

            Spacer(Modifier.height(24.dp))

            FooterQuote(light = effectiveLight)

            Spacer(Modifier.height(48.dp))
        }
    }
}

@Composable
private fun FooterQuote(light: Boolean = false) {
    val scripts = ReminderScripts.scripts
    if (scripts.isEmpty()) return
    val day = (System.currentTimeMillis() / 86_400_000L).toInt()
    val list = scripts[day.mod(scripts.size)]
    val line = list.getOrNull(1) ?: return

    SurfacePanel(
        modifier = Modifier.fillMaxWidth(),
        corner = 18,
        light = light
    ) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 16.dp)) {
            Text("她今天说", color = Color(0x99C9A24B), fontSize = 11.sp)
            Spacer(Modifier.height(6.dp))
            Text(
                line,
                color = subColor(light),
                fontSize = 14.sp,
                lineHeight = 22.sp,
                fontFamily = FontFamily.Serif
            )
        }
    }
}

@Composable
private fun HeaderBar(onOpenDrawer: () -> Unit, onNavigate: (AppDestination) -> Unit, light: Boolean) {
    Row(
        Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconButton(onClick = onOpenDrawer, modifier = Modifier.size(34.dp)) {
            Icon(Icons.Filled.Menu, contentDescription = "打开菜单", tint = titleColor(light), modifier = Modifier.size(20.dp))
        }
        Column(Modifier.padding(start = 6.dp)) {
            Text(
                text = "墨音 Inktone",
                color = titleColor(light),
                fontSize = 25.sp,
                fontFamily = FontFamily.Serif,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = 1.sp
            )
            Text(
                text = "让阅读有声音 · 让记录有方向",
                color = if (light) Color(0xCC8A6E33) else Color(0x99C9A24B),
                fontSize = 11.sp,
                letterSpacing = 0.5.sp
            )
        }
        Spacer(Modifier.weight(1f))
        IconButton(onClick = { onNavigate(AppDestination.Bookshelf) }) {
            Icon(Icons.Filled.Search, contentDescription = "搜索", tint = titleColor(light))
        }
        IconButton(onClick = { onNavigate(AppDestination.Settings) }) {
            Icon(Icons.Filled.Settings, contentDescription = "设置", tint = titleColor(light))
        }
    }
}

@Composable
private fun PrimaryCard(
    light: Boolean = false,
    icon: ImageVector,
    title: String,
    subtitle: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    SurfacePanel(
        modifier = modifier.height(148.dp),
        corner = 22,
        light = light,
        onClick = onClick
    ) {
        Column(
            Modifier.fillMaxSize().padding(16.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(icon, contentDescription = null, tint = GoldBright, modifier = Modifier.size(30.dp))
            Spacer(Modifier.height(10.dp))
            Text(title, color = titleColor(light), fontSize = 17.sp, fontFamily = FontFamily.Serif, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(4.dp))
            Text(
                subtitle,
                color = subColor(light),
                fontSize = 11.sp,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center
            )
        }
    }
}

@Composable
private fun MiniCard(icon: ImageVector, title: String, modifier: Modifier = Modifier, light: Boolean = false, onClick: () -> Unit) {
    SurfacePanel(
        modifier = modifier.height(96.dp),
        corner = 18,
        light = light,
        onClick = onClick
    ) {
        Column(
            Modifier.fillMaxSize().padding(12.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(icon, contentDescription = null, tint = Gold, modifier = Modifier.size(24.dp))
            Spacer(Modifier.height(8.dp))
            Text(title, color = titleColor(light), fontSize = 12.sp)
        }
    }
}

@Composable
private fun FocusBar(light: Boolean = false, focusSeconds: Long, onClick: () -> Unit) {
    val hours = focusSeconds / 3600
    val minutes = (focusSeconds % 3600) / 60
    val value = if (hours > 0) "$hours 小时 $minutes 分钟" else "$minutes 分钟"
    val progress = (focusSeconds % 3600L / 3600f)

    SurfacePanel(
        modifier = Modifier.fillMaxWidth(),
        corner = 18,
        light = light,
        onClick = onClick
    ) {
        Row(
            Modifier.fillMaxWidth().padding(vertical = 14.dp, horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Canvas(Modifier.size(34.dp)) {
                drawCircle(Color(0x33C9A24B), style = Stroke(width = 3f))
                drawArc(
                    color = GoldBright,
                    startAngle = -90f,
                    sweepAngle = 360f * progress,
                    useCenter = false,
                    style = Stroke(width = 3f, cap = StrokeCap.Round)
                )
            }
            Spacer(Modifier.width(14.dp))
            Column {
                Text("今日专注", color = subColor(light), fontSize = 11.sp)
                Text(value, color = titleColor(light), fontSize = 17.sp, fontFamily = FontFamily.Serif)
            }
            Spacer(Modifier.weight(1f))
            Text("读万卷书，行万里路", color = faintColor(light), fontSize = 11.sp)
        }
    }
}

@Composable
private fun ShelfPreview(
    light: Boolean = false,
    books: List<Book>,
    onOpenBook: (String) -> Unit,
    onOpenAll: () -> Unit,
    onImport: () -> Unit
) {
    Column(Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                "我的书架",
                color = titleColor(light),
                fontSize = 16.sp,
                fontFamily = FontFamily.Serif,
                fontWeight = FontWeight.SemiBold
            )
            Spacer(Modifier.weight(1f))
            Row(
                Modifier.clickable(onClick = onOpenAll),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("全部", color = Color(0x99C9A24B), fontSize = 12.sp)
                Icon(Icons.Filled.ChevronRight, contentDescription = null, tint = Color(0x99C9A24B), modifier = Modifier.size(16.dp))
            }
        }

        Spacer(Modifier.height(12.dp))

        if (books.isEmpty()) {
            SurfacePanel(
                modifier = Modifier.fillMaxWidth(),
                corner = 16,
                light = light,
                onClick = onImport
            ) {
                Row(
                    Modifier.fillMaxWidth().padding(18.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Filled.AutoStories, contentDescription = null, tint = Gold, modifier = Modifier.size(22.dp))
                    Spacer(Modifier.width(12.dp))
                    Text("还没有书，导入一本开始", color = subColor(light), fontSize = 13.sp)
                }
            }
        } else {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                books.take(4).forEach { book ->
                    Column(
                        Modifier
                            .width(64.dp)
                            .clickable { onOpenBook(book.id) },
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Box(
                            Modifier
                                .size(width = 64.dp, height = 88.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(
                                    Brush.verticalGradient(
                                        listOf(Color(0xFF3A352B), Color(0xFF14110E))
                                    )
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                book.title.take(2),
                                color = Color(0xCCE7CB85),
                                fontSize = 15.sp,
                                fontFamily = FontFamily.Serif
                            )
                        }
                        Spacer(Modifier.height(6.dp))
                        Text(
                            book.title,
                            color = subColor(light),
                            fontSize = 10.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }
        }
    }
}

private fun titleColor(light: Boolean) = if (light) Color(0xFF2A231B) else Color(0xFFF3ECDF)
private fun subColor(light: Boolean) = if (light) Color(0x992A231B) else Color(0x99F3ECDF)
private fun faintColor(light: Boolean) = if (light) Color(0x662A231B) else Color(0x66F3ECDF)

/** 水墨山水背景：天空渐变 + 暖日光晕 + 三层山脊 + 雾带。 */
@Composable
private fun InkLandscape(modifier: Modifier = Modifier) {
    Canvas(modifier) {
        val w = size.width
        val h = size.height

        drawRect(
            Brush.verticalGradient(
                0f to Color(0xFF2A2119),
                0.42f to Color(0xFF1B1611),
                1f to Color(0xFF0B0A09)
            )
        )

        // 日光
        val sun = Offset(w * 0.76f, h * 0.085f)
        drawCircle(
            Brush.radialGradient(
                colors = listOf(Color(0x66FFE0A6), Color(0x22FFD489), Color(0x00FFD489)),
                center = sun,
                radius = w * 0.42f
            ),
            radius = w * 0.42f,
            center = sun
        )
        drawCircle(Color(0xE6F7E6C8), radius = w * 0.030f, center = sun)

        // 山脊层
        drawRidge(
            w = w,
            baseY = h * 0.42f,
            amplitude = h * 0.085f,
            color = Color(0xFF2E2419),
            seed = 1.0f,
            alpha = 0.90f
        )
        drawRidge(
            w = w,
            baseY = h * 0.56f,
            amplitude = h * 0.070f,
            color = Color(0xFF1E1811),
            seed = 2.4f,
            alpha = 0.95f
        )
        drawRidge(
            w = w,
            baseY = h * 0.72f,
            amplitude = h * 0.060f,
            color = Color(0xFF120F0C),
            seed = 4.1f,
            alpha = 0.97f
        )
        drawRidge(
            w = w,
            baseY = h * 0.88f,
            amplitude = h * 0.075f,
            color = Color(0xFF080706),
            seed = 5.7f,
            alpha = 0.99f
        )

        // 雾带
        drawRect(
            Brush.verticalGradient(
                colors = listOf(Color(0x00E8DCC8), Color(0x14E8DCC8), Color(0x00E8DCC8)),
                startY = h * 0.38f,
                endY = h * 0.56f
            ),
            topLeft = Offset(0f, h * 0.38f),
            size = Size(w, h * 0.18f)
        )
    }
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawRidge(
    w: Float,
    baseY: Float,
    amplitude: Float,
    color: Color,
    seed: Float,
    alpha: Float
) {
    val path = Path().apply {
        moveTo(0f, size.height)
        lineTo(0f, baseY)
        var x = 0f
        while (x <= w) {
            val t = x / w
            val y = baseY -
                amplitude * (0.60f + 0.40f * sin(t * 6.2f + seed).toFloat()) *
                (0.70f + 0.30f * sin(t * 15.3f + seed * 2f).toFloat()) +
                amplitude * 0.10f * sin(t * 41.0f + seed * 3f).toFloat()
            lineTo(x, y)
            x += w / 96f
        }
        lineTo(w, size.height)
        close()
    }
    drawPath(path, color.copy(alpha = alpha))
}


/** 背景帧状态：视频每隔 ~130ms 抓一张小图，卡片按自身位置从中取块放大，得到真实 backdrop blur。 */
class BackdropState {
    var image by androidx.compose.runtime.mutableStateOf<ImageBitmap?>(null)
    var scale by androidx.compose.runtime.mutableStateOf(0f)

    fun update(bitmap: android.graphics.Bitmap, k: Float) {
        scale = k
        image = bitmap.asImageBitmap()
    }
}

/** 玻璃卡片：背景是视频帧的低清模糊块，再叠染色、高光边。 */
@Composable
private fun SurfacePanel(
    modifier: Modifier = Modifier,
    corner: Int = 20,
    light: Boolean = false,
    backdrop: BackdropState? = null,
    onClick: (() -> Unit)? = null,
    content: @Composable androidx.compose.foundation.layout.BoxScope.() -> Unit
) {
    val shape = RoundedCornerShape(corner.dp)
    var pos by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(Offset.Zero) }
    var sizePx by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(IntSize.Zero) }

    val image = backdrop?.image
    val k = backdrop?.scale ?: 0f

    val tint = if (light) Color.White.copy(alpha = 0.40f) else Color.Black.copy(alpha = 0.20f)
    val rim = if (light) Color(0xAAFFFFFF) else Color(0x4DFFFFFF)

    val base = modifier
        .onGloballyPositioned { coords ->
            pos = coords.positionInRoot()
            sizePx = coords.size
        }
        .clip(shape)
        .drawBehind {
            if (image != null && k > 0f) {
                val sx = (pos.x * k).toInt().coerceIn(0, (image.width - 1).coerceAtLeast(0))
                val sy = (pos.y * k).toInt().coerceIn(0, (image.height - 1).coerceAtLeast(0))
                val sw = (size.width * k).toInt().coerceAtLeast(1).coerceAtMost(image.width - sx)
                val sh = (size.height * k).toInt().coerceAtLeast(1).coerceAtMost(image.height - sy)
                drawImage(
                    image = image,
                    srcOffset = IntOffset(sx, sy),
                    srcSize = IntSize(sw, sh),
                    dstOffset = IntOffset.Zero,
                    dstSize = IntSize(size.width.toInt(), size.height.toInt()),
                    filterQuality = FilterQuality.Low
                )
                drawRect(tint)
                drawRect(Color.White.copy(alpha = if (light) 0.10f else 0.035f))
            } else {
                drawRect(
                    Brush.verticalGradient(
                        listOf(
                            if (light) Color(0xF2FBF6EA) else Color(0x990F0C09),
                            if (light) Color(0xE6F1E7D5) else Color(0x66070504)
                        )
                    )
                )
            }
            // 顶部一抹高光
            drawRect(
                brush = Brush.verticalGradient(
                    0f to Color.White.copy(alpha = if (light) 0.30f else 0.10f),
                    0.45f to Color.Transparent,
                    endY = size.height * 0.45f
                ),
                size = Size(size.width, size.height * 0.45f)
            )
            // 细边
            drawRoundRect(
                color = rim,
                cornerRadius = CornerRadius(corner.dp.toPx()),
                style = Stroke(width = 1.dp.toPx())
            )
        }

    Box(
        modifier = if (onClick != null) base.clickable(onClick = onClick) else base
    ) {
        content()
    }
}
