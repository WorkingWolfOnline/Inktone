package com.inktone.app.ui.screens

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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import androidx.compose.ui.platform.LocalContext
import androidx.compose.runtime.remember
import androidx.compose.runtime.getValue
import com.inktone.app.data.VideoRepository
import com.inktone.app.data.VideoStore
import com.inktone.app.data.WallpaperStore
import com.inktone.app.ui.components.GlassTopBar
import com.inktone.app.ui.theme.AppTheme
import com.inktone.app.ui.theme.AppThemes

@Composable
fun WallpaperScreen(
    type: WallpaperStore.Type,
    dynamicKind: WallpaperStore.DynamicKind,
    themeIndex: Int,
    homeStyle: VideoStore.HomeStyle,
    homeVideoPath: String?,
    bannerVideoPath: String?,
    videoRefreshKey: Int,
    onThemeChange: (Int) -> Unit,
    onSelectType: (WallpaperStore.Type) -> Unit,
    onSelectDynamic: (WallpaperStore.DynamicKind) -> Unit,
    onSelectHomeStyle: (VideoStore.HomeStyle) -> Unit,
    onImportHomeVideo: () -> Unit,
    onImportBannerVideo: () -> Unit,
    onClearBannerVideo: () -> Unit,
    onSelectHomeFile: (String) -> Unit,
    onSelectBannerFile: (String) -> Unit,
    onImportStatic: () -> Unit,
    onOpenDrawer: () -> Unit
) {
    val context = LocalContext.current
    val homeFiles = remember(videoRefreshKey) { VideoRepository.list(context, VideoRepository.Kind.HOME) }
    val bannerFiles = remember(videoRefreshKey) { VideoRepository.list(context, VideoRepository.Kind.BANNER) }

    Column(Modifier.fillMaxSize().statusBarsPadding()) {
        GlassTopBar(title = "壁纸与主题", subtitle = "静态 / 动态 / 配色", onOpenDrawer = onOpenDrawer)
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))

        Column(
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(20.dp)
        ) {
            Text("壁纸", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
            Spacer(Modifier.size(8.dp))
            OptionCard(
                title = "默认背景",
                desc = "纯色渐变背景",
                selected = type == WallpaperStore.Type.NONE,
                onClick = { onSelectType(WallpaperStore.Type.NONE) }
            )
            Spacer(Modifier.size(10.dp))
            OptionCard(
                title = "静态壁纸",
                desc = "导入图片 / GIF / 视频作为背景",
                selected = type == WallpaperStore.Type.STATIC,
                onClick = onImportStatic
            )
            Spacer(Modifier.size(10.dp))
            OptionCard(
                title = "动态 · 流动渐变",
                desc = "柔和光晕缓慢流动",
                selected = type == WallpaperStore.Type.DYNAMIC && dynamicKind == WallpaperStore.DynamicKind.FLOW,
                onClick = {
                    onSelectType(WallpaperStore.Type.DYNAMIC)
                    onSelectDynamic(WallpaperStore.DynamicKind.FLOW)
                }
            )
            Spacer(Modifier.size(10.dp))
            OptionCard(
                title = "动态 · 粒子漂浮",
                desc = "淡蓝粒子向上漂浮",
                selected = type == WallpaperStore.Type.DYNAMIC && dynamicKind == WallpaperStore.DynamicKind.PARTICLES,
                onClick = {
                    onSelectType(WallpaperStore.Type.DYNAMIC)
                    onSelectDynamic(WallpaperStore.DynamicKind.PARTICLES)
                }
            )

            Spacer(Modifier.size(22.dp))
            Text("首页动态背景", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
            Spacer(Modifier.size(4.dp))
            Text(
                "竖屏视频 · 可在 墨音/动态/首页 文件夹里直接放",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.size(8.dp))
            listOf(VideoStore.HomeStyle.DARK, VideoStore.HomeStyle.LIGHT).forEach { style ->
                OptionCard(
                    title = style.label,
                    desc = when (style) {
                        VideoStore.HomeStyle.DARK -> "深色水墨 · 夜色山峦"
                        else -> "浅色宣纸 · 晨光留白"
                    },
                    selected = homeStyle == style,
                    onClick = { onSelectHomeStyle(style) }
                )
                Spacer(Modifier.size(10.dp))
            }

            Text(
                "自定义首页视频",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.size(6.dp))
            OptionCard(
                title = "＋ 导入视频",
                desc = "选竖屏 mp4，自动存进 墨音/动态/首页",
                selected = false,
                onClick = onImportHomeVideo
            )
            Spacer(Modifier.size(10.dp))
            homeFiles.forEach { f ->
                VideoFileRow(
                    name = f.name,
                    selected = homeVideoPath == f.absolutePath,
                    onClick = { onSelectHomeFile(f.absolutePath) }
                )
                Spacer(Modifier.size(10.dp))
            }
            if (homeFiles.isEmpty()) {
                Text(
                    "还没有自定义视频。也可以把 mp4 直接拷到：" + VideoRepository.hintPath(context, VideoRepository.Kind.HOME),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.size(10.dp))
            }

            Spacer(Modifier.size(14.dp))
            Text("抽屉横幅", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
            Spacer(Modifier.size(4.dp))
            Text(
                "横屏视频 · 墨音/动态/横幅",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.size(8.dp))
            OptionCard(
                title = "默认横幅",
                desc = "内置水墨横幅动画",
                selected = bannerVideoPath == null,
                onClick = onClearBannerVideo
            )
            Spacer(Modifier.size(10.dp))
            OptionCard(
                title = "＋ 导入横幅视频",
                desc = "选横屏 mp4，自动存进 墨音/动态/横幅",
                selected = false,
                onClick = onImportBannerVideo
            )
            Spacer(Modifier.size(10.dp))
            bannerFiles.forEach { f ->
                VideoFileRow(
                    name = f.name,
                    selected = bannerVideoPath == f.absolutePath,
                    onClick = { onSelectBannerFile(f.absolutePath) }
                )
                Spacer(Modifier.size(10.dp))
            }

            Spacer(Modifier.size(22.dp))
            Text("主题配色", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
            Spacer(Modifier.size(8.dp))
            AppThemes.forEachIndexed { i, t ->
                ThemeRow(theme = t, selected = i == themeIndex, onClick = { onThemeChange(i) })
                Spacer(Modifier.size(10.dp))
            }
            Spacer(Modifier.size(16.dp))
        }
    }
}

@Composable
private fun OptionCard(
    title: String,
    desc: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(
                if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.10f)
                else MaterialTheme.colorScheme.surfaceVariant
            )
            .border(
                1.dp,
                if (selected) MaterialTheme.colorScheme.primary
                else MaterialTheme.colorScheme.outline.copy(alpha = 0.3f),
                RoundedCornerShape(16.dp)
            )
            .clickable(onClick = onClick)
            .padding(16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
            Text(desc, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        if (selected) {
            Spacer(Modifier.width(10.dp))
            Box(Modifier.size(10.dp).background(MaterialTheme.colorScheme.primary, CircleShape))
        }
    }
}

@Composable
private fun ThemeRow(theme: AppTheme, selected: Boolean, onClick: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(
                if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.08f)
                else MaterialTheme.colorScheme.surfaceVariant
            )
            .border(
                1.dp,
                if (selected) MaterialTheme.colorScheme.primary
                else MaterialTheme.colorScheme.outline.copy(alpha = 0.3f),
                RoundedCornerShape(14.dp)
            )
            .clickable(onClick = onClick)
            .padding(14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            listOf(theme.primary, theme.secondary, theme.tertiary, theme.background, theme.surface).forEach { c ->
                Box(
                    Modifier
                        .size(18.dp)
                        .clip(CircleShape)
                        .background(c)
                        .border(0.5.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.4f), CircleShape)
                )
            }
        }
        Spacer(Modifier.width(12.dp))
        Text(theme.name, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
        if (selected) {
            Spacer(Modifier.width(8.dp))
            Box(Modifier.size(10.dp).background(MaterialTheme.colorScheme.primary, CircleShape))
        }
    }
}


@Composable
private fun VideoFileRow(name: String, selected: Boolean, onClick: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(
                if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.10f)
                else MaterialTheme.colorScheme.surfaceVariant
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = name,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            modifier = Modifier.weight(1f)
        )
        if (selected) {
            Box(Modifier.size(10.dp).background(MaterialTheme.colorScheme.primary, CircleShape))
        }
    }
}
