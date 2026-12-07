package com.inktone.app.data

/**
 * AI 服务商目录。
 *
 * buyUrl 是「去获取 Key」打开的地址 —— **换成你的推广/邀请链接即可**，
 * 用户从你这里注册，你能拿返佣，他也能用你的优惠。
 * 目前先填官方控制台地址作为占位。
 */
data class AiProvider(
    val id: String,
    val name: String,
    val baseUrl: String,
    val defaultModel: String,
    val models: List<String>,
    val buyUrl: String,
    val note: String = "",
    /** 能看图的模型；null 表示这家不支持图片 */
    val visionModel: String? = null
)

object AiProviders {

    val all: List<AiProvider> = listOf(
        AiProvider(
            id = "deepseek",
            name = "DeepSeek",
            baseUrl = "https://api.deepseek.com",
            defaultModel = "deepseek-chat",
            models = listOf("deepseek-chat", "deepseek-reasoner"),
            buyUrl = "https://platform.deepseek.com/api_keys",
            note = "便宜、中文好，默认推荐"
        ),
        AiProvider(
            id = "kimi",
            name = "Kimi（月之暗面）",
            baseUrl = "https://api.moonshot.cn/v1",
            defaultModel = "moonshot-v1-8k",
            models = listOf("moonshot-v1-8k", "moonshot-v1-32k", "moonshot-v1-128k"),
            buyUrl = "https://platform.moonshot.cn/console/api-keys",
            note = "长上下文，适合整章喂进去",
            visionModel = "moonshot-v1-8k-vision-preview"
        ),
        AiProvider(
            id = "glm",
            name = "智谱 GLM",
            baseUrl = "https://open.bigmodel.cn/api/paas/v4",
            defaultModel = "glm-4-flash",
            models = listOf("glm-4-flash", "glm-4-air", "glm-4-plus"),
            buyUrl = "https://bigmodel.cn/usercenter/apikeys",
            note = "glm-4-flash 有免费额度",
            visionModel = "glm-4v-flash"
        ),
        AiProvider(
            id = "qwen",
            name = "通义千问",
            baseUrl = "https://dashscope.aliyuncs.com/compatible-mode/v1",
            defaultModel = "qwen-plus",
            models = listOf("qwen-turbo", "qwen-plus", "qwen-max"),
            buyUrl = "https://bailian.console.aliyun.com/",
            note = "阿里云百炼",
            visionModel = "qwen-vl-plus"
        ),
        AiProvider(
            id = "doubao",
            name = "豆包·火山方舟",
            baseUrl = "https://ark.cn-beijing.volces.com/api/v3",
            defaultModel = "doubao-seed-1-6-250615",
            models = listOf("doubao-seed-1-6-250615"),
            buyUrl = "https://console.volcengine.com/ark",
            note = "填的是推理接入点 ID"
        ),
        AiProvider(
            id = "openai",
            name = "OpenAI",
            baseUrl = "https://api.openai.com/v1",
            defaultModel = "gpt-4o-mini",
            models = listOf("gpt-4o-mini", "gpt-4o"),
            buyUrl = "https://platform.openai.com/api-keys",
            note = "需要网络条件",
            visionModel = "gpt-4o"
        )
    )

    fun byId(id: String?): AiProvider = all.firstOrNull { it.id == id } ?: all.first()
}
