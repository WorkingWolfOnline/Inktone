package com.inktone.app.ui.screens

import android.content.Context
import android.net.Uri
import android.util.Base64
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Headphones
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.SmartToy
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.inktone.app.R
import com.inktone.app.data.AiClient
import com.inktone.app.data.AiKeyStore
import com.inktone.app.data.AiProvider
import com.inktone.app.data.AiProviders
import com.inktone.app.data.MemoryStore
import com.inktone.app.data.ReadingContextStore
import com.inktone.app.data.VisionRouter
import com.inktone.app.ui.components.GlassTopBar
import kotlinx.coroutines.launch
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private data class Line(
    val fromUser: Boolean,
    val text: String,
    val time: String,
    val imagePath: String? = null,
    val quote: String? = null
)

private data class HistoryEntry(
    val time: String,
    val fromUser: Boolean,
    val text: String,
    val file: String
)

/**
 * 听墨：和墨音说话。
 * 头像气泡（参考小鲸鱼）、发图识图、引用、换模型、历史查询。
 */
@Composable
fun TingMoScreen(onOpenDrawer: () -> Unit, onOpenSettings: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val clipboard = LocalClipboardManager.current
    val lines = remember { mutableStateListOf<Line>() }
    var sending by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var pendingImage by remember { mutableStateOf<String?>(null) }
    var quote by remember { mutableStateOf<String?>(null) }
    var menuFor by remember { mutableStateOf<Line?>(null) }

    var provider by remember { mutableStateOf(AiProviders.byId(AiKeyStore.currentProvider(context))) }
    var model by remember { mutableStateOf(AiKeyStore.currentModel(context, provider)) }
    val hasKey = AiKeyStore.hasKey(context, provider.id)

    var showModelPicker by remember { mutableStateOf(false) }
    var showHistory by remember { mutableStateOf(false) }
    var showListen by remember { mutableStateOf(false) }
    var showContext by remember { mutableStateOf(false) }
    var ctxVersion by remember { mutableStateOf(0) }

    val imagePicker = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        if (uri != null) {
            runCatching {
                val f = File(context.cacheDir, "tingmo_${System.currentTimeMillis()}.jpg")
                context.contentResolver.openInputStream(uri)?.use { ins ->
                    f.outputStream().use { outs -> ins.copyTo(outs) }
                }
                pendingImage = f.absolutePath
            }.onFailure { error = "这张图读不出来，换一张试试" }
        }
    }

    LaunchedEffect(Unit) {
        runCatching { com.inktone.app.data.DiaryGenerator.writeIfNeeded(context) }
    }

    val listState = rememberLazyListState()
    LaunchedEffect(lines.size) {
        if (lines.isNotEmpty()) listState.animateScrollToItem(lines.size - 1)
    }

    fun send(raw: String) {
        val text = raw.trim()
        if ((text.isEmpty() && pendingImage == null) || sending || !hasKey) return

        // 「读第三章给我听」这类指令直接执行，不浪费一次模型调用
        runCatching {
            val m = Regex("(读|念)(第[一二三四五六七八九十百零0-9]+章)").find(text)
            if (m != null && text.length <= 20) {
                val cmd = m.groupValues[2]
                val book = com.inktone.app.data.BookRepository.loadAll(context)
                    .firstOrNull { it.title == ReadingContextStore.bookTitle }
                    ?: com.inktone.app.data.BookRepository.loadAll(context).firstOrNull()
                if (book != null) {
                    val doc = com.inktone.app.data.BookRepository.extractDocument(context, book)
                    val units = doc?.chapters?.filter { it.level == 1 }?.ifEmpty { doc.chapters } ?: emptyList()
                    val target = units.firstOrNull { it.title.contains(cmd) }
                        ?: units.getOrNull(cmd.filter { it.isDigit() }.toIntOrNull()?.minus(1) ?: -1)
                    if (doc != null && target != null) {
                        val idx = units.indexOf(target)
                        val st = target.startIndex
                        val en = units.getOrNull(idx + 1)?.startIndex ?: doc.total
                        com.inktone.app.data.TtsPlayer.start(
                            context, target.title, com.inktone.app.data.CardAutoService.textOf(doc, st, en)
                        )
                        lines += Line(false, "好，从「${target.title}」开始读。", nowTime())
                        return
                    }
                }
            }
        }
        val image = pendingImage
        val quoted = quote
        quote = null
        pendingImage = null
        error = null
        lines += Line(true, text, nowTime(), imagePath = image, quote = quoted)
        sending = true

        scope.launch {
            runCatching {
                val key = AiKeyStore.apiKey(context, provider.id) ?: error("缺少 Key")
                val system = MemoryStore.buildSystemPrompt(
                    context = context,
                    query = text.ifBlank { "图片" },
                    bookContext = ReadingContextStore.text.takeIf { it.isNotBlank() }
                )
                val history = lines.dropLast(1).map {
                    AiClient.Turn(if (it.fromUser) "user" else "assistant", it.text)
                }
                val payload = buildString {
                    if (quoted != null) append("（刚才那句是「${quoted.take(80)}」）\n")
                    append(text.ifBlank { "看看这张图，说说你看到了什么。" })
                }
                if (image != null) {
                    val bytes = File(image).readBytes()
                    val visionModel = provider.visionModel
                    if (visionModel != null) {
                        // 这家本身能看图：直接多模态
                        val b64 = Base64.encodeToString(bytes, Base64.NO_WRAP)
                        AiClient.chatWithImage(
                            provider = provider,
                            apiKey = key,
                            model = visionModel,
                            systemPrompt = system,
                            history = history,
                            userText = payload,
                            imageBase64 = b64
                        )
                    } else {
                        // 不能看图（如 DeepSeek）：先用免费视觉链看图，再把描述交给它
                        val seen = VisionRouter.describe(bytes)
                        if (seen == null) {
                            error = "免费识图被限流了（429）。可以等一两分钟再试，或者到「换模型」里选 Kimi / 智谱 / 通义 / OpenAI，它们能直接看图"
                            sending = false
                            return@launch
                        }
                        val enriched = buildString {
                            append("（我刚给你看了一张图，我看到的画面是这样的：）\n")
                            append(seen.take(1200))
                            append("\n\n")
                            append(payload)
                        }
                        AiClient.chat(
                            provider = provider,
                            apiKey = key,
                            model = model,
                            systemPrompt = system,
                            history = history + AiClient.Turn("user", enriched)
                        )
                    }
                } else {
                    AiClient.chat(
                        provider = provider,
                        apiKey = key,
                        model = model,
                        systemPrompt = system,
                        history = history + AiClient.Turn("user", payload)
                    )
                }
            }.onSuccess { replyRaw ->
                val reply = replyRaw.replace("小鲸鱼", "墨音")
                lines += Line(false, reply, nowTime())
                runCatching {
                    MemoryStore.appendDaily(context, text.ifBlank { "（图片）" }, reply)
                    appendSession(context, text.ifBlank { "（图片）" }, reply)
                }
            }.onFailure { e ->
                val msg = friendlyError(e)
                error = msg
                lines += Line(false, "（没连上：$msg）", nowTime())
            }
            sending = false
        }
    }

    Column(Modifier.fillMaxSize().statusBarsPadding()) {
        GlassTopBar(
            title = "听墨",
            subtitle = if (hasKey) "${provider.name} · $model" else "还没配置模型",
            onOpenDrawer = onOpenDrawer,
            actions = {
                IconButton(onClick = { showListen = true }) {
                    Icon(
                        Icons.Filled.Headphones,
                        contentDescription = "听书",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(onClick = { showHistory = true }) {
                    Icon(
                        Icons.Filled.History,
                        contentDescription = "历史",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Box(
                    Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant)
                        .clickable { if (hasKey) showModelPicker = true else onOpenSettings() }
                        .padding(horizontal = 10.dp, vertical = 6.dp)
                ) {
                    Text(
                        if (hasKey) "换模型" else "去配置",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }
        )

        val ctxText = if (ctxVersion >= 0) ReadingContextStore.label() else ""
        if (ctxText.isNotBlank()) {
            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    "正在讨论：$ctxText",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    "换",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .clickable { showContext = true }
                        .padding(horizontal = 10.dp, vertical = 4.dp)
                )
            }
        }

        if (!hasKey) {
            NoKeyState(onOpenSettings)
        } else {
            LazyColumn(
                modifier = Modifier.weight(1f).fillMaxWidth(),
                state = listState,
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                if (lines.isEmpty()) {
                    item {
                        Row(verticalAlignment = Alignment.Top) {
                            MoAvatar()
                            Spacer(Modifier.width(10.dp))
                            Bubble(text = "我在。你读到哪了？", fromUser = false)
                        }
                    }
                }
                items(lines.size) { i ->
                    val line = lines[i]
                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = if (line.fromUser) Arrangement.End else Arrangement.Start,
                        verticalAlignment = Alignment.Top
                    ) {
                        if (!line.fromUser) {
                            MoAvatar()
                            Spacer(Modifier.width(10.dp))
                        }
                        Column(horizontalAlignment = if (line.fromUser) Alignment.End else Alignment.Start) {
                            Text(
                                line.time,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                            line.quote?.let {
                                Text(
                                    "↳ ${it.take(40)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier
                                        .widthIn(max = 250.dp)
                                        .padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                            line.imagePath?.let { p ->
                                File(p).takeIf { it.exists() }?.let { f ->
                                    Image(
                                        bitmap = android.graphics.BitmapFactory.decodeFile(f.absolutePath)
                                            .asImageBitmap(),
                                        contentDescription = null,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier
                                            .widthIn(max = 200.dp)
                                            .heightIn(max = 220.dp)
                                            .clip(RoundedCornerShape(14.dp))
                                    )
                                    Spacer(Modifier.height(6.dp))
                                }
                            }
                            if (line.text.isNotBlank()) {
                                Bubble(
                                    text = line.text,
                                    fromUser = line.fromUser,
                                    onLongPress = { menuFor = line }
                                )
                            }
                        }
                        if (line.fromUser) {
                            Spacer(Modifier.width(10.dp))
                            UserAvatar()
                        }
                    }
                }
                if (sending) {
                    item {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            MoAvatar(size = 30)
                            Spacer(Modifier.width(10.dp))
                            CircularProgressIndicator(Modifier.size(14.dp), strokeWidth = 2.dp)
                            Spacer(Modifier.width(8.dp))
                            Text(
                                "墨音在想…",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            error?.let {
                Text(
                    it,
                    Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
                    style = MaterialTheme.typography.labelMedium,
                    color = Color(0xFFD05A4A)
                )
            }

            quote?.let {
                Row(
                    Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        "↳ 引用：${it.take(40)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(onClick = { quote = null }, modifier = Modifier.size(28.dp)) {
                        Icon(Icons.Filled.Close, contentDescription = "取消引用", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }

            pendingImage?.let { p ->
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        "📎 已选一张图，发送后她会看",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(onClick = { pendingImage = null }, modifier = Modifier.size(28.dp)) {
                        Icon(Icons.Filled.Close, contentDescription = "移除图片", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }

            ChatComposer(
                sending = sending,
                hasImage = pendingImage != null,
                onPickImage = {
                    imagePicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                },
                onSend = { send(it) }
            )
        }
    }

    menuFor?.let { line ->
        Dialog(onDismissRequest = { menuFor = null }) {
            Column(
                Modifier
                    .clip(RoundedCornerShape(16.dp))
                    .background(MaterialTheme.colorScheme.surface)
                    .padding(vertical = 6.dp)
            ) {
                listOf("引用", "收藏", "复制", "取消").forEach { label ->
                    Text(
                        label,
                        Modifier
                            .fillMaxWidth()
                            .clickable {
                                when (label) {
                                    "引用" -> quote = line.text
                                    "收藏" -> MemoryStore.addFavorite(context, line.text, "听墨")
                                    "复制" -> clipboard.setText(AnnotatedString(line.text))
                                }
                                menuFor = null
                            }
                            .padding(horizontal = 22.dp, vertical = 12.dp),
                        style = MaterialTheme.typography.bodyLarge,
                        color = if (label == "取消") MaterialTheme.colorScheme.onSurfaceVariant
                        else MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        }
    }

    if (showModelPicker) {
        ModelPickerDialog(
            current = provider,
            currentModel = model,
            onDismiss = { showModelPicker = false },
            onPick = { p, m ->
                provider = p
                model = m
                AiKeyStore.setCurrentProvider(context, p.id)
                AiKeyStore.setModel(context, p.id, m)
                showModelPicker = false
            }
        )
    }

    if (showContext) {
        ContextPickerDialog(onDismiss = { showContext = false }, onPicked = { ctxVersion++ })
    }

    if (showListen) {
        ListenDialog(onDismiss = { showListen = false })
    }

    if (showHistory) {
        HistoryDialog(
            onDismiss = { showHistory = false },
            onQuote = { entry ->
                quote = entry.text
                showHistory = false
            }
        )
    }
}

@Composable
private fun MoAvatar(size: Int = 40) {
    Image(
        painter = painterResource(R.drawable.moenyin_avatar),
        contentDescription = "墨音",
        contentScale = ContentScale.Crop,
        modifier = Modifier
            .size(size.dp)
            .clip(CircleShape)
    )
}

@Composable
private fun UserAvatar() {
    Box(
        Modifier
            .size(40.dp)
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)),
        contentAlignment = Alignment.Center
    ) {
        Text("我", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun Bubble(text: String, fromUser: Boolean, onLongPress: (() -> Unit)? = null) {
    val shape = if (fromUser) RoundedCornerShape(18.dp, 6.dp, 18.dp, 18.dp)
    else RoundedCornerShape(6.dp, 18.dp, 18.dp, 18.dp)
    Box(
        Modifier
            .widthIn(max = 250.dp)
            .clip(shape)
            .background(
                if (fromUser) MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)
                else MaterialTheme.colorScheme.surfaceVariant
            )
            .combinedClickable(onClick = {}, onLongClick = { onLongPress?.invoke() })
            .padding(horizontal = 14.dp, vertical = 10.dp)
    ) {
        Text(text, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurface)
    }
}

@Composable
private fun ModelPickerDialog(
    current: AiProvider,
    currentModel: String,
    onDismiss: () -> Unit,
    onPick: (AiProvider, String) -> Unit
) {
    val context = LocalContext.current
    var selected by remember { mutableStateOf(current) }
    var model by remember { mutableStateOf(currentModel) }

    Dialog(onDismissRequest = onDismiss) {
        Column(
            Modifier
                .clip(RoundedCornerShape(20.dp))
                .background(MaterialTheme.colorScheme.surface)
                .padding(18.dp)
        ) {
            Text("换模型", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
            Spacer(Modifier.height(10.dp))
            AiProviders.all.forEach { p ->
                val configured = AiKeyStore.hasKey(context, p.id)
                Row(
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .clickable(enabled = configured) {
                            selected = p
                            model = AiKeyStore.currentModel(context, p)
                        }
                        .background(
                            if (selected.id == p.id) MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)
                            else Color.Transparent
                        )
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        p.name,
                        style = MaterialTheme.typography.bodyLarge,
                        color = if (configured) MaterialTheme.colorScheme.onSurface
                        else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        if (configured) "" else "未配置",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            HorizontalDivider(Modifier.padding(vertical = 8.dp), color = MaterialTheme.colorScheme.outlineVariant)
            Text("模型", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
            Spacer(Modifier.height(6.dp))
            selected.models.forEach { m ->
                Text(
                    if (m == model) "● $m" else "○ $m",
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .clickable { model = m }
                        .padding(vertical = 8.dp, horizontal = 8.dp),
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (m == model) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                )
            }
            if (selected.visionModel != null) {
                Text(
                    "这家能看图（${selected.visionModel}）",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Spacer(Modifier.height(10.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                Text(
                    "取消",
                    Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .clickable { onDismiss() }
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    "确定",
                    Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .clickable { onPick(selected, model) }
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }
    }
}

@Composable
private fun HistoryDialog(onDismiss: () -> Unit, onQuote: (HistoryEntry) -> Unit) {
    val context = LocalContext.current
    val entries = remember { loadHistory(context) }
    var query by remember { mutableStateOf("") }
    val filtered = remember(query, entries) {
        if (query.isBlank()) entries
        else entries.filter { it.text.contains(query, true) || it.time.contains(query) }
    }

    Dialog(onDismissRequest = onDismiss) {
        Column(
            Modifier
                .clip(RoundedCornerShape(20.dp))
                .background(MaterialTheme.colorScheme.surface)
                .padding(16.dp)
        ) {
            Text("对话历史", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                modifier = Modifier.fillMaxWidth(),
                placeholder = { Text("搜说过的话、日期") },
                singleLine = true,
                textStyle = MaterialTheme.typography.bodyMedium,
                keyboardOptions = KeyboardOptions.Default
            )
            Spacer(Modifier.height(8.dp))
            Text(
                "长按对话 ← 也可以引用；这里点一条直接引用到输入框",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(6.dp))
            if (filtered.isEmpty()) {
                Text(
                    if (entries.isEmpty()) "还没有记录，聊几句就会自动存下来。" else "没搜到",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                Column(Modifier.heightIn(max = 400.dp).verticalScroll(rememberScrollState())) {
                    filtered.take(200).forEach { e ->
                        Column(
                            Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .clickable { onQuote(e) }
                                .padding(vertical = 8.dp, horizontal = 6.dp)
                        ) {
                            Text(
                                buildString {
                                    append(e.file.substringBefore(".md"))
                                    if (e.time.isNotBlank()) append(" ").append(e.time)
                                    append(" · ").append(if (e.fromUser) "你" else "墨音")
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                e.text,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 3
                            )
                        }
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                Text(
                    "关闭",
                    Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .clickable { onDismiss() }
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }
    }
}

@Composable
private fun NoKeyState(onOpenSettings: () -> Unit) {
    Column(
        Modifier.fillMaxSize().padding(24.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(
            Icons.Filled.SmartToy,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(44.dp)
        )
        Spacer(Modifier.height(14.dp))
        Text("墨音还没醒", style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.onBackground)
        Spacer(Modifier.height(8.dp))
        Text(
            "配一个 AI 的 Key，她才能陪你说话。\n在设置 → AI 与记忆 里选服务商，点「去获取 Key」。",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(18.dp))
        Box(
            Modifier
                .clip(RoundedCornerShape(14.dp))
                .background(MaterialTheme.colorScheme.primary)
                .clickable { onOpenSettings() }
                .padding(horizontal = 22.dp, vertical = 12.dp)
        ) {
            Text("去设置", color = MaterialTheme.colorScheme.onPrimary)
        }
    }
}

private fun nowTime(): String = SimpleDateFormat("HH:mm", Locale.CHINA).format(Date())

private fun sessionDir(context: Context): File =
    File(context.getExternalFilesDir(null) ?: context.filesDir, "墨音/听墨/会话").apply { mkdirs() }

private fun appendSession(context: Context, userText: String, reply: String) {
    val day = SimpleDateFormat("yyyy-MM-dd", Locale.CHINA).format(Date())
    val f = File(sessionDir(context), "$day.md")
    if (!f.exists()) f.writeText("# $day\n\n")
    f.appendText("**${nowTime()} 你**：$userText\n\n**墨音**：$reply\n\n")
}

private fun loadHistory(context: Context): List<HistoryEntry> {
    val out = mutableListOf<HistoryEntry>()
    sessionDir(context).listFiles { f -> f.name.endsWith(".md") }
        ?.sortedByDescending { it.name }
        ?.forEach { f ->
            f.readLines().forEach { raw ->
                val line = raw.trim()
                if (line.startsWith("**")) {
                    val head = line.substringAfter("**").substringBefore("**")
                    val body = line.substringAfter("**：", "")
                    if (body.isNotBlank()) {
                        out.add(
                            HistoryEntry(
                                time = head.substringBefore(" ").ifBlank { "" },
                                fromUser = head.contains("你"),
                                text = body,
                                file = f.name
                            )
                        )
                    }
                }
            }
        }
    return out
}

private fun friendlyError(e: Throwable): String {
    val raw = e.message ?: e.javaClass.simpleName
    return when {
        e is SecurityException -> "系统拦了网络请求（缺少 INTERNET 权限）"
        raw.contains("UnknownHost", true) -> "连不上服务器：检查网络，或这个服务商在你那儿被屏蔽了"
        raw.contains("timeout", true) || raw.contains("timed out", true) -> "请求超时，稍后再试"
        raw.contains("401") -> "Key 不对（401），检查有没有复制完整"
        raw.contains("402") || raw.contains("Insufficient", true) -> "账户余额不足（402）"
        raw.contains("429") -> "请求太频繁（429），等一下再发"
        raw.contains("HTTP 5") -> "服务商那边出错了（${raw.take(20)}）"
        else -> raw.take(120)
    }
}

@Composable
private fun ListenDialog(onDismiss: () -> Unit) {
    val context = LocalContext.current
    val books = remember { com.inktone.app.data.BookRepository.loadAll(context) }
    var pickedBook by remember { mutableStateOf<com.inktone.app.data.model.Book?>(null) }
    val chapters = remember(pickedBook?.id) {
        pickedBook?.let { b ->
            if (b.format == com.inktone.app.data.model.BookFormat.PDF) emptyList()
            else com.inktone.app.data.BookRepository.extractDocument(context, b)?.chapters ?: emptyList()
        } ?: emptyList()
    }
    val doc = remember(pickedBook?.id) {
        pickedBook?.let {
            if (it.format == com.inktone.app.data.model.BookFormat.PDF) null
            else com.inktone.app.data.BookRepository.extractDocument(context, it)
        }
    }

    Dialog(onDismissRequest = onDismiss) {
        Column(
            Modifier
                .clip(RoundedCornerShape(20.dp))
                .background(MaterialTheme.colorScheme.surface)
                .padding(16.dp)
        ) {
            Text(
                if (pickedBook == null) "听哪一本？" else "《${pickedBook!!.title}》读哪一章？",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(Modifier.height(8.dp))

            Column(Modifier.heightIn(max = 380.dp).verticalScroll(rememberScrollState())) {
                if (pickedBook == null) {
                    if (books.isEmpty()) {
                        Text("书架上还没有书。", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    books.forEach { b ->
                        Text(
                            b.title,
                            Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .clickable { pickedBook = b }
                                .padding(vertical = 10.dp, horizontal = 6.dp),
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                } else {
                    val d = doc
                    val unitList = if (chapters.filter { it.level == 1 }.size >= 1)
                        chapters.filter { it.level == 1 } else chapters
                    if (d == null || unitList.isEmpty()) {
                        Text(
                            "这本拿不到文本，读不了（PDF 需要文字层）。",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    unitList.forEachIndexed { i, ch ->
                        Text(
                            ch.title,
                            Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .clickable {
                                    val st = ch.startIndex
                                    val en = unitList.getOrNull(i + 1)?.startIndex ?: (d?.total ?: 0)
                                    if (d != null) {
                                        val text = com.inktone.app.data.CardAutoService.textOf(d, st, en)
                                        com.inktone.app.data.TtsPlayer.start(context, ch.title, text)
                                    }
                                    onDismiss()
                                }
                                .padding(vertical = 10.dp, horizontal = 6.dp),
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }

            Spacer(Modifier.height(8.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                Text(
                    if (pickedBook == null) "关闭" else "返回",
                    Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .clickable { if (pickedBook == null) onDismiss() else pickedBook = null }
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }
    }
}

/** 选「第几章 · 第几节 · 第几段」，把那段原文作为讨论上下文。 */
@Composable
private fun ContextPickerDialog(onDismiss: () -> Unit, onPicked: () -> Unit) {
    val context = LocalContext.current
    val books = remember { com.inktone.app.data.BookRepository.loadAll(context) }
    var book by remember {
        mutableStateOf(books.firstOrNull { it.id == ReadingContextStore.bookId } ?: books.firstOrNull())
    }
    val doc = remember(book?.id) {
        book?.let { com.inktone.app.data.BookRepository.extractDocument(context, it) }
    }
    var chapter by remember { mutableStateOf<com.inktone.app.data.Chapter?>(null) }
    var section by remember { mutableStateOf<com.inktone.app.data.Chapter?>(null) }

    val chapters = remember(doc) {
        doc?.chapters?.filter { it.level == 1 }?.ifEmpty { doc.chapters } ?: emptyList()
    }
    val sections = remember(doc, chapter) {
        val ch = chapter ?: return@remember emptyList()
        val next = chapters.getOrNull(chapters.indexOf(ch) + 1)?.startIndex ?: (doc?.total ?: 0)
        doc?.chapters?.filter { it.level >= 2 && it.startIndex >= ch.startIndex && it.startIndex < next }
            ?: emptyList()
    }
    val paragraphs = remember(doc, section, chapter) {
        val d = doc ?: return@remember emptyList()
        val start = section?.startIndex ?: chapter?.startIndex ?: 0
        val end = section?.let { s2 ->
            sections.getOrNull(sections.indexOf(s2) + 1)?.startIndex
        } ?: chapter?.let { c ->
            chapters.getOrNull(chapters.indexOf(c) + 1)?.startIndex
        } ?: d.total
        d.blocks.mapIndexedNotNull { i, b ->
            val idx = d.blockStarts[i]
            if (idx in start until end && b.level == 0 && b.text.isNotBlank()) i to b.text else null
        }
    }

    Dialog(onDismissRequest = onDismiss) {
        Column(
            Modifier
                .clip(RoundedCornerShape(20.dp))
                .background(MaterialTheme.colorScheme.surface)
                .padding(16.dp)
        ) {
            Text(
                when {
                    chapter == null -> "选书 · ${book?.title ?: "没有书"}"
                    section == null -> "《${book?.title}》选章"
                    else -> "选一段"
                },
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(Modifier.height(8.dp))
            Column(Modifier.heightIn(max = 380.dp).verticalScroll(rememberScrollState())) {
                when {
                    chapter == null -> chapters.forEach { ch ->
                        Text(
                            ch.title,
                            Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp))
                                .clickable { chapter = ch }.padding(vertical = 10.dp, horizontal = 6.dp),
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    section == null -> {
                        if (sections.isEmpty()) {
                            Text("这一章没有分节，直接选段。", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            paragraphList(paragraphs, book, chapter, null, onPicked, onDismiss)
                        } else sections.forEach { sc ->
                            Text(
                                sc.title,
                                Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp))
                                    .clickable { section = sc }.padding(vertical = 10.dp, horizontal = 6.dp),
                                style = MaterialTheme.typography.bodyLarge,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                    else -> paragraphList(paragraphs, book, chapter, section, onPicked, onDismiss)
                }
            }
            Spacer(Modifier.height(8.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                Text(
                    "关闭",
                    Modifier.clip(RoundedCornerShape(8.dp)).clickable { onDismiss() }
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }
    }
}

@Composable
private fun paragraphList(
    paragraphs: List<Pair<Int, String>>,
    book: com.inktone.app.data.model.Book?,
    chapter: com.inktone.app.data.Chapter?,
    section: com.inktone.app.data.Chapter?,
    onPicked: () -> Unit,
    onDismiss: () -> Unit
) {
    paragraphs.take(200).forEachIndexed { i, (_, text) ->
        Text(
            "${i + 1}. ${text.take(40)}",
            Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp))
                .clickable {
                    if (book != null && chapter != null) {
                        ReadingContextStore.set(book, chapter.title, section?.title ?: "", i + 1, text.take(2000))
                    }
                    onPicked()
                    onDismiss()
                }
                .padding(vertical = 10.dp, horizontal = 6.dp),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}

/**
 * 输入栏单独成一个组件：打字只重组它自己，不会带着整条消息列表一起重组。
 * 之前输入状态放在页面顶层，每敲一个字整个 LazyColumn 都重组一遍，所以卡。
 */
@Composable
private fun ChatComposer(
    sending: Boolean,
    hasImage: Boolean,
    onPickImage: () -> Unit,
    onSend: (String) -> Unit
) {
    var value by remember { mutableStateOf("") }

    Row(
        Modifier
            .fillMaxWidth()
            .imePadding()
            .navigationBarsPadding()
            .padding(horizontal = 8.dp, vertical = 8.dp),
        verticalAlignment = Alignment.Bottom
    ) {
        IconButton(onClick = onPickImage) {
            Icon(
                Icons.Filled.AddPhotoAlternate,
                contentDescription = "发图片",
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        OutlinedTextField(
            value = value,
            onValueChange = { value = it },
            modifier = Modifier.weight(1f),
            placeholder = { Text("和墨音说点什么…") },
            maxLines = 4,
            textStyle = MaterialTheme.typography.bodyLarge.copy(fontFamily = FontFamily.Serif)
        )
        Spacer(Modifier.width(4.dp))
        IconButton(
            onClick = {
                onSend(value)
                value = ""
            },
            enabled = !sending && (value.isNotBlank() || hasImage)
        ) {
            Icon(
                Icons.Filled.ArrowUpward,
                contentDescription = "发送",
                tint = if (sending || (value.isBlank() && !hasImage))
                    MaterialTheme.colorScheme.onSurfaceVariant
                else MaterialTheme.colorScheme.primary
            )
        }
    }
}
