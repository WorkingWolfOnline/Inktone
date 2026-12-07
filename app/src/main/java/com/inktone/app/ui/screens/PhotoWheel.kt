@file:OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)

package com.inktone.app.ui.screens

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.ui.input.pointer.pointerInput
import kotlinx.coroutines.withTimeoutOrNull
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.inktone.app.data.model.Photo
import java.io.File

private val quickLabels = listOf(
    "阳台", "走廊", "电梯", "楼梯"
)

private const val TAG_PREF = "photo_tags"

private fun loadCustomTags(context: android.content.Context): List<String> {
    val raw = context.getSharedPreferences(TAG_PREF, android.content.Context.MODE_PRIVATE)
        .getString("list", "") ?: ""
    return raw.split("\n").filter { it.isNotBlank() }
}

private fun deleteCustomTag(context: android.content.Context, tag: String): List<String> {
    val next = loadCustomTags(context).filter { it != tag }
    context.getSharedPreferences(TAG_PREF, android.content.Context.MODE_PRIVATE)
        .edit().putString("list", next.joinToString("\n")).apply()
    return next
}

private fun saveCustomTag(context: android.content.Context, tag: String): List<String> {
    val list = loadCustomTags(context)
    val next = (list + tag).distinct()
    context.getSharedPreferences(TAG_PREF, android.content.Context.MODE_PRIVATE)
        .edit().putString("list", next.joinToString("\n")).apply()
    return next
}

@Composable
fun PhotoWheel(
    photos: List<Photo>,
    photoFile: (Photo) -> File,
    onOpen: (Photo) -> Unit,
    modifier: Modifier = Modifier
) {
    if (photos.isEmpty()) {
        Box(modifier, contentAlignment = Alignment.Center) {
            Text(
                text = "该方向暂无照片",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        return
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        items(photos, key = { it.fileName }) { photo ->
            PhotoRow(photo, photoFile(photo)) { onOpen(photo) }
        }
    }
}

@Composable
private fun PhotoRow(photo: Photo, file: File, onClick: () -> Unit) {
    val bitmap = rememberImageBitmap(file, 400)
    Box(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .clickable(onClick = onClick)
            .padding(12.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier
                    .size(56.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(MaterialTheme.colorScheme.surface)
            ) {
                if (bitmap != null) {
                    Image(bitmap, contentDescription = null, modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                }
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    text = photo.name,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = photo.direction.label + "方向",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
fun PhotoViewerDialog(
    photo: Photo,
    file: File,
    onRename: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var name by remember(photo.fileName) { mutableStateOf(photo.name) }
    var showCustom by remember { mutableStateOf(false) }
    var customText by remember { mutableStateOf("") }
    val ctx = androidx.compose.ui.platform.LocalContext.current
    var customTags by remember { mutableStateOf(loadCustomTags(ctx)) }
    var pendingDelete by remember { mutableStateOf<String?>(null) }
    val bitmap = rememberImageBitmap(file, 1080)

    Dialog(onDismissRequest = onDismiss) {
        Column(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(20.dp))
                .background(MaterialTheme.colorScheme.surface)
                .padding(20.dp)
        ) {
            Text("照片详情", style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.onSurface)
            Spacer(Modifier.height(12.dp))
            Box(
                Modifier
                    .fillMaxWidth()
                    .aspectRatio(4f / 3f)
                    .clip(RoundedCornerShape(12.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant)
            ) {
                if (bitmap != null) {
                    Image(bitmap, contentDescription = null, modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Fit)
                }
            }
            Spacer(Modifier.height(12.dp))
            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                label = { Text("照片名称") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(10.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                quickLabels.forEach { label ->
                    AssistChip(onClick = { name = label }, label = { Text(label) })
                }
                customTags.forEach { label ->
                    TagChip(
                        text = label,
                        onClick = { name = label },
                        onLongClick = { pendingDelete = label }
                    )
                }
                AssistChip(onClick = { showCustom = true }, label = { Text("＋ 自定义") })
            }

            if (customTags.isNotEmpty()) {
                Spacer(Modifier.height(6.dp))
                Text(
                    "长按自定义标签可删除",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            // 内联输入（不用嵌套 Dialog，避免触摸失效）
            if (showCustom) {
                Spacer(Modifier.height(10.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(
                        value = customText,
                        onValueChange = { customText = it },
                        singleLine = true,
                        label = { Text("自定义名称") },
                        placeholder = { Text("例如：3楼北墙") },
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(Modifier.width(8.dp))
                    TextButton(onClick = {
                        val t = customText.trim()
                        if (t.isNotEmpty()) {
                            name = t
                            customTags = saveCustomTag(ctx, t)
                        }
                        customText = ""
                        showCustom = false
                    }) { Text("确定") }
                }
            }

            // 内联删除确认
            pendingDelete?.let { tag ->
                Spacer(Modifier.height(8.dp))
                Row(
                    Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        "删除快捷标签「$tag」？",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.weight(1f)
                    )
                    TextButton(onClick = {
                        customTags = deleteCustomTag(ctx, tag)
                        pendingDelete = null
                    }) { Text("删除") }
                    TextButton(onClick = { pendingDelete = null }) { Text("取消") }
                }
            }

            Spacer(Modifier.height(16.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                TextButton(onClick = onDismiss) { Text("取消") }
                Spacer(Modifier.width(8.dp))
                Button(onClick = { onRename(name.trim()); onDismiss() }) { Text("保存") }
            }
        }
    }
}

@Composable
private fun rememberImageBitmap(file: File, reqWidth: Int): ImageBitmap? =
    remember(file.absolutePath) { loadScaledBitmap(file, reqWidth)?.asImageBitmap() }

private fun loadScaledBitmap(file: File, reqWidth: Int): Bitmap? {
    if (!file.exists()) return null
    return try {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.absolutePath, bounds)
        var sample = 1
        while (bounds.outWidth / (sample * 2) >= reqWidth) sample *= 2
        val opts = BitmapFactory.Options().apply { inSampleSize = sample }
        BitmapFactory.decodeFile(file.absolutePath, opts)
    } catch (e: Exception) {
        null
    }
}


/** 自定义标签：直接用 AssistChip，保证和内置标签完全同款；长按通过外层手势实现 */
@Composable
private fun TagChip(text: String, onClick: () -> Unit, onLongClick: () -> Unit) {
    var longFired by remember(text) { mutableStateOf(false) }
    AssistChip(
        onClick = {
            if (longFired) longFired = false else onClick()
        },
        label = { Text(text) },
        modifier = Modifier.pointerInput(text) {
            awaitEachGesture {
                awaitFirstDown(requireUnconsumed = false)
                val up = withTimeoutOrNull(viewConfiguration.longPressTimeoutMillis) {
                    waitForUpOrCancellation()
                }
                if (up == null) {
                    longFired = true
                    onLongClick()
                }
            }
        }
    )
}
