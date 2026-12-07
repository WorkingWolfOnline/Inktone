package com.inktone.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.OpenInNew
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.TextButton
import com.inktone.app.data.AiKeyStore
import com.inktone.app.data.AiPrefs
import com.inktone.app.data.VideoStore
import com.inktone.app.data.AiProvider
import com.inktone.app.data.AiProviders
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.heightIn
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.launch
import com.inktone.app.data.ExportService
import com.inktone.app.data.ImportService
import com.inktone.app.data.MemoryStore
import com.inktone.app.data.TtsPlayer
import com.inktone.app.data.TtsPrefs
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Icon
import androidx.compose.material3.Switch
import androidx.compose.material3.Icon
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.inktone.app.data.SettingsStore
import com.inktone.app.ui.components.GlassTopBar
import com.inktone.app.ui.theme.AppThemes

private const val AFDIAN_URL = "https://afdian.com/a/Kaiyu_132"
private const val GITHUB_URL = "https://github.com/WorkingWolfOnline"

private fun openUrl(context: android.content.Context, url: String) {
    runCatching {
        context.startActivity(
            android.content.Intent(android.content.Intent.ACTION_VIEW, android.net.Uri.parse(url))
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    themeIndex: Int,
    onThemeChange: (Int) -> Unit,
    darkMode: Int,
    onDarkModeChange: (Int) -> Unit,
    onOpenDrawer: () -> Unit
) {
    val context = LocalContext.current
    val appVersion = remember {
        runCatching {
            context.packageManager.getPackageInfo(context.packageName, 0).versionName
        }.getOrNull() ?: "1.0"
    }
    var speed by remember { mutableStateOf(SettingsStore.readingSpeed(context)) }
    var aiSummary by remember { mutableStateOf(AiPrefs.summaryEnabled(context)) }
    var keyDialogFor by remember { mutableStateOf<AiProvider?>(null) }
    var keyDraft by remember { mutableStateOf("") }
    var keyVersion by remember { mutableStateOf(0) }
    var showDiaries by remember { mutableStateOf(false) }
    var showExport by remember { mutableStateOf<String?>(null) }
    val exportScope = rememberCoroutineScope()

    // 加密偏好读取很慢（要解密），只在 keyVersion 变化时读一次，不要在列表滚动时反复读
    val aiStatus = remember(keyVersion) {
        AiProviders.all.associate { p ->
            p.id to (AiKeyStore.hasKey(context, p.id) to AiKeyStore.currentModel(context, p))
        }
    }
    val ttsState = remember(keyVersion) {
        TtsState(
            engine = TtsPrefs.engine(context),
            appId = TtsPrefs.appId(context),
            token = TtsPrefs.token(context),
            speaker = TtsPrefs.speaker(context),
            rate = TtsPrefs.rate(context)
        )
    }
    val importPicker = androidx.activity.compose.rememberLauncherForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            exportScope.launch {
                val r = runCatching { ImportService.import(context, uri) }.getOrNull()
                showExport = if (r == null) "导入失败：文件可能不是墨音导出的 zip"
                else "导入完成：${r.summary()}"
            }
        }
    }

    var autoPageTurn by remember { mutableStateOf(SettingsStore.autoPageTurn(context)) }
    var pointerEnabled by remember { mutableStateOf(SettingsStore.pointerEnabled(context)) }
    var focusMusic by remember { mutableStateOf(SettingsStore.focusMusic(context)) }
    var focusMode by remember { mutableStateOf(SettingsStore.focusModeEnabled(context)) }
    var meteorStyleIndex by remember { mutableStateOf(SettingsStore.meteorStyleIndex(context)) }
    var reminderEnabled by remember { mutableStateOf(SettingsStore.reminderEnabled(context)) }
    var reminderMinutes by remember { mutableStateOf(SettingsStore.reminderMinutes(context)) }
    var reminderUseCustom by remember { mutableStateOf(!listOf(15, 25, 30, 45, 60).contains(reminderMinutes)) }
    var reminderCustom by remember { mutableStateOf(reminderMinutes.toFloat().coerceIn(5f, 120f)) }

    Column(Modifier.fillMaxSize().statusBarsPadding()) {
        GlassTopBar(title = "设置", onOpenDrawer = onOpenDrawer)
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))

        LazyColumn(Modifier.fillMaxSize()) {
            item { GroupHeader("阅读") }
            item {
                Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 12.dp)) {
                    Text("阅读速度", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface, modifier = Modifier.weight(1f))
                    Text("${speed.toInt()} 字/分钟", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                }
                Slider(
                    value = speed,
                    onValueChange = { speed = it; SettingsStore.setReadingSpeed(context, it) },
                    valueRange = 100f..500f,
                    modifier = Modifier.padding(horizontal = 20.dp)
                )
            }
            item { SwitchRow("自动翻页", "指针读到页末自动前进", autoPageTurn) { autoPageTurn = it; SettingsStore.setAutoPageTurn(context, it) } }
            item { SwitchRow("阅读指针", "逐字跟随、当前字高亮", pointerEnabled) { pointerEnabled = it; SettingsStore.setPointerEnabled(context, it) } }

            item { GroupHeader("显示") }
            item {
                Column(Modifier.padding(horizontal = 20.dp, vertical = 4.dp)) {
                    ChoiceRow("跟随系统", darkMode == 0) { onDarkModeChange(0) }
                    ChoiceRow("浅色模式", darkMode == 1) { onDarkModeChange(1) }
                    ChoiceRow("深色模式", darkMode == 2) { onDarkModeChange(2) }
                }
            }

            item {
                Column(Modifier.padding(horizontal = 20.dp, vertical = 8.dp)) {
                    Text(
                        "首页按钮配色",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        "「跟随背景」= 宣纸晨光用浅色按钮、水墨夜色用深色按钮；导入自定义视频时沿用导入前选的风格",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(10.dp))
                    val cardTheme = remember(keyVersion) { VideoStore.cardTheme(context) }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("跟随背景" to 0, "强制浅色" to 1, "强制深色" to 2).forEach { (label, value) ->
                            Pill(
                                text = label,
                                selected = cardTheme == value,
                                onClick = {
                                    VideoStore.setCardTheme(context, value)
                                    keyVersion++
                                }
                            )
                        }
                    }
                }
            }

            item { GroupHeader("外观") }
            item {
                Column(Modifier.padding(horizontal = 20.dp, vertical = 8.dp)) {
                    AppThemes.forEachIndexed { i, t ->
                        ThemeItem(theme = t, selected = i == themeIndex, onClick = { onThemeChange(i) })
                        Spacer(Modifier.size(8.dp))
                    }
                }
            }

            item { GroupHeader("指针颜色") }
            item {
                Column(Modifier.padding(horizontal = 20.dp, vertical = 8.dp)) {
                    MeteorStyles.forEachIndexed { i, s ->
                        MeteorStyleItem(style = s, selected = i == meteorStyleIndex, onClick = {
                            meteorStyleIndex = i
                            SettingsStore.setMeteorStyleIndex(context, i)
                        })
                        Spacer(Modifier.size(8.dp))
                    }
                }
            }

            item { GroupHeader("专注") }
            item { SwitchRow("专注模式", "长按屏幕进入专注阅读，滑动仅移动光晕", focusMode) { focusMode = it; SettingsStore.setFocusModeEnabled(context, it) } }
            item { SwitchRow("专注播放音乐", "按住屏幕时自动播放选中音景", focusMusic) { focusMusic = it; SettingsStore.setFocusMusic(context, it) } }
            item { SwitchRow("阅读提醒", "到达目标时长后，萌娘送出慰问", reminderEnabled) { reminderEnabled = it; SettingsStore.setReminderEnabled(context, it) } }
            if (reminderEnabled) {
                item {
                    Column(Modifier.padding(horizontal = 20.dp, vertical = 4.dp)) {
                        Text("目标时长", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Spacer(Modifier.height(10.dp))
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            listOf(15, 25, 30, 45, 60).forEach { m ->
                                val selected = !reminderUseCustom && reminderMinutes == m
                                Box(
                                    Modifier
                                        .clip(RoundedCornerShape(20.dp))
                                        .background(if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant)
                                        .clickable {
                                            reminderUseCustom = false
                                            reminderMinutes = m
                                            SettingsStore.setReminderMinutes(context, m)
                                        }
                                        .padding(horizontal = 16.dp, vertical = 8.dp)
                                ) {
                                    Text(
                                        "$m 分钟",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }
                            Box(
                                Modifier
                                    .clip(RoundedCornerShape(20.dp))
                                    .background(if (reminderUseCustom) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant)
                                    .clickable { reminderUseCustom = true }
                                    .padding(horizontal = 16.dp, vertical = 8.dp)
                            ) {
                                Text(
                                    "自定义",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = if (reminderUseCustom) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                        if (reminderUseCustom) {
                            Slider(
                                value = reminderCustom,
                                onValueChange = {
                                    reminderCustom = it
                                    reminderMinutes = it.toInt()
                                    SettingsStore.setReminderMinutes(context, it.toInt())
                                },
                                valueRange = 5f..120f,
                                modifier = Modifier.padding(top = 10.dp)
                            )
                            Text(
                                "${reminderCustom.toInt()} 分钟",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
            }

            item { GroupHeader("听书") }
            item {
                TtsSettingsBlock(
                    initialEngine = ttsState.engine,
                    initialAppId = ttsState.appId,
                    initialToken = ttsState.token,
                    initialSpeaker = ttsState.speaker,
                    initialRate = ttsState.rate
                )
            }

            item { GroupHeader("AI 与记忆") }
            item {
                Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 6.dp)) {
                    Text(
                        "发图识图：能看图的模型（Kimi/智谱/通义/OpenAI）直接看；不能看图的（如 DeepSeek）会自动走免费视觉链，图片会发到云端，涉密内容别用。",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(10.dp))
                    AiProviders.all.forEach { p ->
                        val configured = aiStatus[p.id]?.first ?: false
                        val currentModel = aiStatus[p.id]?.second ?: p.defaultModel
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .clickable {
                                    keyDraft = AiKeyStore.apiKey(context, p.id).orEmpty()
                                    keyDialogFor = p
                                }
                                .padding(vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(Modifier.weight(1f)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        p.name,
                                        style = MaterialTheme.typography.titleMedium,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    if (configured) {
                                        Spacer(Modifier.width(8.dp))
                                        Box(
                                            Modifier
                                                .clip(RoundedCornerShape(6.dp))
                                                .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.14f))
                                                .padding(horizontal = 6.dp, vertical = 2.dp)
                                        ) {
                                            Text(
                                                "已配置",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.primary
                                            )
                                        }
                                    }
                                }
                                Text(
                                    if (configured) p.note + " · " + currentModel
                                    else p.note,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Text(
                                "去获取 Key",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable { openUrl(context, p.buyUrl) }
                                    .padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }
                }
            }
            item {
                SwitchRow("AI 帮我整理知识卡片", "读完按设置自动生成；关掉就只做本地摘录", aiSummary) {
                    aiSummary = it
                    AiPrefs.setSummaryEnabled(context, it)
                }
            }
            if (aiSummary) {
                item {
                    Column(Modifier.padding(horizontal = 20.dp, vertical = 8.dp)) {
                        Text(
                            "自动整理范围",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Spacer(Modifier.height(8.dp))
                        val scopes = listOf(
                            "关闭" to 0,
                            "每节" to 1,
                            "每章" to 2,
                            "每 3 章" to 3,
                            "整本" to 4
                        )
                        val current = remember(keyVersion) { AiPrefs.cardScope(context) }
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            scopes.forEach { (label, value) ->
                                Pill(
                                    text = label,
                                    selected = current == value,
                                    onClick = {
                                        AiPrefs.setCardScope(context, value)
                                        keyVersion++
                                    }
                                )
                            }
                        }
                    }
                }
            }
            item {
                Column {
                    SimpleRow(
                        title = "她的日记",
                        desc = "每天她自己写一小段，不打扰你",
                        action = "查看"
                    ) { showDiaries = true }
                    SimpleRow(
                        title = "导入备份",
                        desc = "选一个之前导出的 zip；重装后用它把记忆和书找回来",
                        action = "导入"
                    ) {
                        importPicker.launch(arrayOf("application/zip", "application/octet-stream", "*/*"))
                    }
                    SimpleRow(
                        title = "导出全部（含记忆）",
                        desc = "设置、人格卡、逐日、日记、收藏、账本、会话、卡片打包成 zip",
                        action = "导出"
                    ) {
                        exportScope.launch {
                            val f = runCatching { ExportService.export(context) }.getOrNull()
                            showExport = f?.absolutePath ?: "导出失败"
                        }
                    }
                }
            }

            item { GroupHeader("关于") }
            item {
                Column(
                    Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 14.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            "墨音 Inktone",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            "版本 $appVersion",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Spacer(Modifier.height(10.dp))
                    Text(
                        "感谢你使用墨音。如果它曾带给你片刻宁静与欢喜，欢迎在爱发电上支持我，或在 GitHub 上点个 Star、反馈问题。",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(14.dp))
                    LinkCard(
                        icon = Icons.Filled.Favorite,
                        title = "爱发电",
                        subtitle = "afdian.com/a/Kaiyu_132",
                        onClick = { openUrl(context, AFDIAN_URL) }
                    )
                    Spacer(Modifier.height(10.dp))
                    LinkCard(
                        icon = Icons.Filled.Code,
                        title = "GitHub",
                        subtitle = "github.com/WorkingWolfOnline",
                        onClick = { openUrl(context, GITHUB_URL) }
                    )
                }
            }
            item { Spacer(Modifier.size(24.dp)) }
        }
    }

    if (showDiaries) {
        DiaryDialog(onDismiss = { showDiaries = false })
    }

    showExport?.let { path ->
        AlertDialog(
            onDismissRequest = { showExport = null },
            title = { Text(if (path.contains("失败")) "出错了" else if (path.startsWith("导入")) "导入" else "已导出") },
            text = {
                Text(
                    when {
                        path.contains("失败") -> path
                        path.startsWith("导入") -> path
                        else -> "存在这里：\n\n$path\n\n用文件管理器打开 墨音/导出/ 就能找到。"
                    }
                )
            },
            confirmButton = { TextButton(onClick = { showExport = null }) { Text("好") } }
        )
    }

    keyDialogFor?.let { p ->
        val saveKey: () -> Unit = {
            AiKeyStore.setApiKey(context, p.id, keyDraft)
            if (keyDraft.isNotBlank()) AiKeyStore.setCurrentProvider(context, p.id)
            keyDialogFor = null
            keyVersion++
        }
        AlertDialog(
            onDismissRequest = { keyDialogFor = null },
            title = { Text("${p.name} · API Key") },
            text = {
                Column {
                    OutlinedTextField(
                        value = keyDraft,
                        onValueChange = { keyDraft = it },
                        singleLine = true,
                        label = { Text("sk-...") },
                        modifier = Modifier.fillMaxWidth(),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                        keyboardActions = KeyboardActions(onDone = { saveKey() })
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        "Key 只存在本机。点「去获取 Key」可以注册/充值。",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = saveKey) { Text("保存") }
            },
            dismissButton = {
                TextButton(onClick = {
                    AiKeyStore.setApiKey(context, p.id, null)
                    keyDialogFor = null
                    keyVersion++
                }) { Text("清除") }
            }
        )
    }
}

@Composable
private fun GroupHeader(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp)
    )
}

@Composable
private fun SwitchRow(title: String, desc: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
            Text(desc, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Switch(
            checked = checked,
            onCheckedChange = onChange,
            colors = SwitchDefaults.colors(checkedTrackColor = MaterialTheme.colorScheme.primary)
        )
    }
}

@Composable
private fun MeteorStyleItem(style: MeteorStyle, selected: Boolean, onClick: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.08f) else MaterialTheme.colorScheme.surfaceVariant)
            .border(1.dp, if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline.copy(alpha = 0.2f), RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Box(Modifier.size(20.dp).clip(CircleShape).background(style.head))
        }
        Spacer(Modifier.width(12.dp))
        Text(style.name, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
        if (selected) {
            Spacer(Modifier.width(8.dp))
            Box(Modifier.size(8.dp).background(MaterialTheme.colorScheme.primary, CircleShape))
        }
    }
}

@Composable
private fun ChoiceRow(title: String, selected: Boolean, onClick: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.08f) else Color.Transparent)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            title,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f)
        )
        if (selected) {
            Box(Modifier.size(10.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primary))
        }
    }
}

@Composable
private fun ThemeItem(theme: com.inktone.app.ui.theme.AppTheme, selected: Boolean, onClick: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.08f) else MaterialTheme.colorScheme.surfaceVariant)
            .border(1.dp, if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline.copy(alpha = 0.2f), RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
            listOf(theme.primary, theme.secondary, theme.tertiary, theme.background, theme.surface).forEach { c ->
                Box(Modifier.size(18.dp).clip(CircleShape).background(c).border(0.5.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.4f), CircleShape))
            }
        }
        Spacer(Modifier.width(12.dp))
        Text(theme.name, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
        if (selected) {
            Spacer(Modifier.width(8.dp))
            Box(Modifier.size(8.dp).background(MaterialTheme.colorScheme.primary, CircleShape))
        }
    }
}

@Composable
private fun LinkCard(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit
) {
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(22.dp)
        )
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(
                title,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                subtitle,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Icon(
            Icons.Filled.OpenInNew,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(18.dp)
        )
    }
}

@Composable
private fun androidx.compose.foundation.layout.RowScope.Pill(
    text: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    Box(
        Modifier
            .clip(RoundedCornerShape(18.dp))
            .background(
                if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)
                else MaterialTheme.colorScheme.surfaceVariant
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 8.dp)
    ) {
        Text(
            text,
            style = MaterialTheme.typography.labelLarge,
            color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
        )
    }
}

@Composable
private fun SimpleRow(title: String, desc: String, action: String, onClick: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 20.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
            Text(desc, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Text(action, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
    }
}

@Composable
private fun DiaryDialog(onDismiss: () -> Unit) {
    val context = LocalContext.current
    val diaries = remember { MemoryStore.recentDiaries(context, 20) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("她的日记") },
        text = {
            if (diaries.isEmpty()) {
                Text("还没写过。配好 Key 之后，打开一次「听墨」她就会写今天的。")
            } else {
                Column(Modifier.heightIn(max = 420.dp).verticalScroll(rememberScrollState())) {
                    diaries.forEach { (day, text) ->
                        Text(day, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text.substringAfter("\n").trim(),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Spacer(Modifier.height(14.dp))
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("好") } }
    )
}

@Composable
private fun TtsSettingsBlock(
    initialEngine: Int,
    initialAppId: String,
    initialToken: String,
    initialSpeaker: String,
    initialRate: Float
) {
    val context = LocalContext.current
    var engine by remember { mutableStateOf(initialEngine) }
    var appId by remember { mutableStateOf(initialAppId) }
    var token by remember { mutableStateOf(initialToken) }
    var speaker by remember { mutableStateOf(initialSpeaker) }
    var rate by remember { mutableStateOf(initialRate) }
    var saved by remember { mutableStateOf(false) }

    Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 6.dp)) {
        Text(
            "让墨音把书读出来。不配任何东西也能听（手机自带朗读），想要好听的声音可以接火山引擎。",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(10.dp))

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Pill("系统朗读", engine == TtsPrefs.ENGINE_SYSTEM) {
                engine = TtsPrefs.ENGINE_SYSTEM
                TtsPrefs.setEngine(context, engine)
            }
            Pill("火山引擎", engine == TtsPrefs.ENGINE_VOLCANO) {
                engine = TtsPrefs.ENGINE_VOLCANO
                TtsPrefs.setEngine(context, engine)
            }
        }

        if (engine == TtsPrefs.ENGINE_VOLCANO) {
            Spacer(Modifier.height(10.dp))
            OutlinedTextField(
                value = appId,
                onValueChange = { appId = it; saved = false },
                label = { Text("AppID") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(
                value = token,
                onValueChange = { token = it; saved = false },
                label = { Text("Access Token") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(
                value = speaker,
                onValueChange = { speaker = it; saved = false },
                label = { Text("音色号（S_ 开头）") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Box(
                    Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.14f))
                        .clickable {
                            TtsPrefs.save(context, appId, token, speaker)
                            TtsPrefs.setEngine(context, TtsPrefs.ENGINE_VOLCANO)
                            saved = true
                        }
                        .padding(horizontal = 14.dp, vertical = 8.dp)
                ) {
                    Text(if (saved) "已保存" else "保存", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                }
                Box(
                    Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant)
                        .clickable {
                            TtsPrefs.save(context, appId, token, speaker)
                            TtsPrefs.setEngine(context, TtsPrefs.ENGINE_VOLCANO)
                            TtsPlayer.start(context, "试听", "墨音在这里，先读一句试试。")
                        }
                        .padding(horizontal = 14.dp, vertical = 8.dp)
                ) {
                    Text("试听", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurface)
                }
            }
        }

        Spacer(Modifier.height(10.dp))
        Text("语速 ${"%.1f".format(rate)}x", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Slider(
            value = rate,
            onValueChange = { rate = it; TtsPrefs.setRate(context, it) },
            valueRange = 0.7f..1.5f,
            modifier = Modifier.fillMaxWidth()
        )
    }
}

private data class TtsState(
    val engine: Int,
    val appId: String,
    val token: String,
    val speaker: String,
    val rate: Float
)
