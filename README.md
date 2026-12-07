# 墨音 Inktone

> 让阅读有声音，让记录有方向。

一个安卓上的沉浸式阅读器：按住屏幕才开始读，松手就停。带本地音乐、动态壁纸、萌娘陪伴、知识卡片和听书。

**v2.0.0** · Kotlin + Jetpack Compose · minSdk 26 / targetSdk 34

![首页](docs/screenshots/home.png)

---

## 它能干什么

### 读
- 导入 **TXT / EPUB / DOCX / PDF**，自动解析目录，记住上次读到哪
- **按住才读**：手指按在屏幕上，音乐淡入、页面微微变亮、光晕跟着走；松手音乐淡出、计时暂停
- **阅读指针**：像眼动仪一样一个字一个字跟着走，读完自动翻页
- 深色水墨 / 浅色宣纸两套动态背景，可导入自己的竖屏视频当背景

### 记
- **拾花集**：读够时长解锁花朵
- **指南针拍照**：按东南西北归档照片，看房、装修、巡检记录都顺手
- **拼图记忆**：把照片做成拼图

### 听（v2.0 新增）
- **听书**：选中某一章 / 某一节 / 整本，墨音读给你听
- 两档引擎：手机自带朗读（免费、零配置）/ 火山引擎豆包 TTS（自备 AppID + Token + 复音色号，音质好）
- 退出阅读页继续播，通知栏可控

### 聊（v2.0 新增）
- **听墨**：和「墨音」说话。她记得你说过的话，也记得你在读哪本书、哪一章、哪一段
- **书内讨论**：选「第几章 · 第几节 · 第几段」，带着原文聊
- **发图识图**：能看图的模型直接看；不能看图的（如 DeepSeek）自动走免费视觉链
- **多模型**：DeepSeek / Kimi / 智谱 GLM / 通义千问 / 豆包 / OpenAI
- **记忆**：人格卡、逐日原话、日记、收藏、账本，全是本地 Markdown 文件
- **导出**：一键打包记忆 + 会话 + 卡片 + 书，换手机能导回来

---

## 隐私

- 阅读、罗盘、壁纸、音乐 **全程离线**
- 只有你主动用 AI 时才会联网，用的是你自己配的 Key
- Key 加密存在本机（Android Keystore），不上传
- 记忆是 `Android/data/com.inktone.app/files/墨音/记忆/` 下的普通 Markdown，随时能看能删能带走

> 发图识图如果走的是免费视觉链，图片会发送到云端（OVH 匿名端点），涉密内容别用。

---

## 构建

需要 **JDK 17** 和 **Android SDK 34**。

```bash
# 1. 在根目录建 local.properties
echo "sdk.dir=/path/to/Android/Sdk" > local.properties

# 2. 打包
./gradlew :app:assembleRelease
# 或
gradle :app:assembleRelease
```

输出的 APK 在 `app/build/outputs/apk/release/`。

### 关于签名

仓库里**不含签名文件**。要用自己的签名：

```bash
mkdir -p keystore
cp your-release.jks keystore/inktone.jks

# 可选：用环境变量覆盖默认口令
export INKTONE_STORE_PASSWORD=xxx
export INKTONE_KEY_ALIAS=xxx
export INKTONE_KEY_PASSWORD=xxx
```

没有 keystore 时，release 会构建成未签名包，只有 `assembleDebug` 能直接装。

### 国内构建

依赖默认走阿里云镜像（`settings.gradle.kts` 里已配），
JDK 可以从清华 Adoptium 镜像取，SDK 从腾讯镜像取。

---

## 目录

```
app/src/main/java/com/inktone/app/
├── data/           书籍解析、存储、AI 客户端、记忆、TTS
├── ui/screens/     首页、阅读、书架、听墨、设置…
├── ui/components/  玻璃卡片、顶栏、侧边栏
└── ui/theme/       水墨 / 宣纸配色
```

---

## 更新

- **v2.0.0** — 听墨对话、书内讨论、发图识图、听书、记忆与日记、导出导入
- v1.x — 按住才读、阅读指针、拾花集、指南针、动态壁纸

## 许可

MIT
