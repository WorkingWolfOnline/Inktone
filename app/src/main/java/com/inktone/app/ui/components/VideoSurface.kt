package com.inktone.app.ui.components

import android.graphics.Bitmap
import android.graphics.SurfaceTexture
import android.media.MediaPlayer
import android.view.Surface
import android.view.TextureView
import androidx.annotation.RawRes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import kotlinx.coroutines.delay
import java.io.File

/**
 * 循环播放一段视频，铺满容器（等比裁剪），默认静音。
 *
 * 两个关键点：
 * 1. [filePath] / [rawRes] 变化时必须重建 AndroidView —— 否则 TextureView 会一直播旧的视频
 *    （改 banner / 换背景后要重启才生效，就是这个坑）。
 * 2. 尺寸变化时重设 surface 与裁剪模式 —— 某些机型在布局二次测量后会出现画面被横向拉扁。
 */
@Composable
fun VideoSurface(
    modifier: Modifier = Modifier,
    filePath: String? = null,
    @RawRes rawRes: Int? = null,
    loop: Boolean = true,
    frameIntervalMs: Long = 0L,
    onFrame: ((Bitmap, Int, Int) -> Unit)? = null
) {
    val context = LocalContext.current
    val currentOnFrame by rememberUpdatedState(onFrame)

    // 用 key 强制在路径变化时重建整棵视图树
    key(filePath, rawRes) {
        VideoSurfaceInner(
            context = context,
            filePath = filePath,
            rawRes = rawRes,
            loop = loop,
            modifier = modifier,
            frameIntervalMs = frameIntervalMs,
            onFrame = { bmp, w, h -> currentOnFrame?.invoke(bmp, w, h) }
        )
    }
}

@Composable
private fun VideoSurfaceInner(
    context: android.content.Context,
    filePath: String?,
    @RawRes rawRes: Int?,
    loop: Boolean,
    modifier: Modifier,
    frameIntervalMs: Long,
    onFrame: (Bitmap, Int, Int) -> Unit
) {
    val holder = remember { arrayOfNulls<MediaPlayer>(1) }
    val viewRef = remember { arrayOfNulls<TextureView>(1) }

    fun release() {
        holder[0]?.let {
            runCatching { if (it.isPlaying) it.stop() }
            runCatching { it.release() }
        }
        holder[0] = null
    }

    fun applyScale() {
        holder[0]?.let {
            runCatching {
                it.setVideoScalingMode(MediaPlayer.VIDEO_SCALING_MODE_SCALE_TO_FIT_WITH_CROPPING)
            }
        }
    }

    AndroidView(
        modifier = modifier,
        factory = { ctx ->
            TextureView(ctx).apply {
                viewRef[0] = this
                surfaceTextureListener = object : TextureView.SurfaceTextureListener {
                    override fun onSurfaceTextureAvailable(st: SurfaceTexture, w: Int, h: Int) {
                        release()
                        val hasFile = !filePath.isNullOrBlank() && File(filePath).exists()
                        if (!hasFile && rawRes == null) return
                        val mp = MediaPlayer()
                        runCatching {
                            mp.setSurface(Surface(st))
                            if (hasFile) {
                                mp.setDataSource(filePath)
                            } else {
                                context.resources.openRawResourceFd(rawRes!!).use { afd ->
                                    mp.setDataSource(afd.fileDescriptor, afd.startOffset, afd.length)
                                }
                            }
                            mp.isLooping = loop
                            mp.setVolume(0f, 0f)
                            mp.setOnPreparedListener { prepared ->
                                runCatching {
                                    prepared.setVideoScalingMode(
                                        MediaPlayer.VIDEO_SCALING_MODE_SCALE_TO_FIT_WITH_CROPPING
                                    )
                                }
                                prepared.start()
                            }
                            mp.prepareAsync()
                            holder[0] = mp
                        }.onFailure { runCatching { mp.release() } }
                    }

                    override fun onSurfaceTextureSizeChanged(st: SurfaceTexture, w: Int, h: Int) {
                        // 布局二测后重挂 surface，避免画面被非等比拉伸
                        val mp = holder[0] ?: return
                        runCatching {
                            mp.setSurface(null)
                            mp.setSurface(Surface(st))
                            mp.setVideoScalingMode(MediaPlayer.VIDEO_SCALING_MODE_SCALE_TO_FIT_WITH_CROPPING)
                        }
                    }

                    override fun onSurfaceTextureDestroyed(st: SurfaceTexture): Boolean {
                        release()
                        return true
                    }

                    override fun onSurfaceTextureUpdated(st: SurfaceTexture) = Unit
                }
            }
        }
    )

    // 周期性抓帧（给「玻璃卡片」做真实背景模糊用）
    LaunchedEffect(filePath, rawRes, frameIntervalMs) {
        if (frameIntervalMs <= 0L) return@LaunchedEffect
        // 复用同一块 Bitmap，避免每 130ms 新建一张图带来的 GC 抖动
        var reusable: android.graphics.Bitmap? = null
        while (true) {
            delay(frameIntervalMs)
            val tv = viewRef[0] ?: continue
            if (!tv.isAvailable) continue
            val w = tv.width
            val h = tv.height
            if (w <= 0 || h <= 0) continue
            // 小尺寸抓取，后续按卡片位置放大，天然就是模糊的
            val sw = 64
            val sh = (64f * h / w).toInt().coerceAtLeast(1)
            val bmp = runCatching {
                if (sw == 0 || sh == 0) null
                else {
                    val target = reusable
                        ?: android.graphics.Bitmap.createBitmap(sw, sh, android.graphics.Bitmap.Config.ARGB_8888)
                            .also { reusable = it }
                    tv.getBitmap(target)
                }
            }.getOrNull()
            if (bmp == null) {
                continue
            }
            onFrame(bmp, sw, sh)
        }
    }

    DisposableEffect(filePath, rawRes) {
        onDispose { release() }
    }
}
