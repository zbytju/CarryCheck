package com.carrycheck.app.service

import com.carrycheck.app.domain.AiChecklistParser
import com.carrycheck.app.domain.SuggestedPackItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.util.concurrent.TimeUnit

@Serializable
private data class ChatMessage(
    val role: String,
    val content: String
)

@Serializable
private data class ChatRequest(
    val model: String,
    val messages: List<ChatMessage>,
    val max_tokens: Int = 4096,
    val temperature: Double? = null
)

@Serializable
private data class ChatResponse(
    val choices: List<ChatChoice> = emptyList()
)

@Serializable
private data class ChatChoice(
    val message: ChatChoiceMessage? = null
)

@Serializable
private data class ChatChoiceMessage(
    val content: String? = null
)

class AiChecklistService {
    private val client = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .writeTimeout(20, TimeUnit.SECONDS)
        .build()

    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = false
        explicitNulls = false
    }

    suspend fun testConnection(baseUrl: String, apiKey: String, model: String): Result<String> =
        withContext(Dispatchers.IO) {
            runCatching {
                require(baseUrl.isNotBlank()) { "请填写 API Base URL" }
                require(apiKey.isNotBlank()) { "请填写 API Key" }
                require(model.isNotBlank()) { "请填写模型名称" }

                val content = executeChat(
                    baseUrl = baseUrl,
                    apiKey = apiKey,
                    model = model,
                    messages = listOf(ChatMessage("user", "请仅回复 OK")),
                    maxTokens = 128
                )
                "连接成功：${content.take(40)}"
            }
        }

    suspend fun generateChecklist(
        baseUrl: String,
        apiKey: String,
        model: String,
        prompt: String,
        days: Int,
        existingNames: List<String>
    ): Result<List<SuggestedPackItem>> = withContext(Dispatchers.IO) {
        runCatching {
            require(baseUrl.isNotBlank() && apiKey.isNotBlank() && model.isNotBlank()) {
                "请先在「设置 → AI 智能清单配置」填写 Base URL、API Key 和模型名"
            }
            require(prompt.isNotBlank()) { "请描述你的出门或旅行计划" }

            val sysPrompt = """
                你是专业出行打包助手。根据用户的出门/旅行描述，返回严格 JSON 格式的物品清单，不要输出多余解释：
                {"items":[{"name":"物品名","category":"ESSENTIAL|DIGITAL|CLOTHING|TOILETRIES|HEALTH|WORK_STUDY|OUTDOOR|FOOD_DRINK|OTHER","quantity":1,"isConsumable":false,"isEssential":false,"reason":"简短理由"}]}
                要求：
                1. 数量控制在 6~18 件，贴合具体场景和天数（${days}天），不重复推荐已有物品。
                2. 水、纸巾、湿巾、一次性用品、防晒霜、药品标 isConsumable=true。
                3. 身份证、手机、钥匙、证件类标 isEssential=true。
            """.trimIndent()

            val userMsg = buildString {
                appendLine("出行描述：$prompt")
                appendLine("预计天数：${days}天")
                if (existingNames.isNotEmpty()) {
                    appendLine("当前清单已有：${existingNames.take(30).joinToString("、")}")
                }
            }

            val raw = executeChat(
                baseUrl = baseUrl,
                apiKey = apiKey,
                model = model,
                messages = listOf(
                    ChatMessage("system", sysPrompt),
                    ChatMessage("user", userMsg)
                ),
                maxTokens = 4096
            )
            val parsed = AiChecklistParser.parse(raw)
            if (parsed.isEmpty()) error("模型返回内容无法解析出物品，请重试或更换模型")
            parsed
        }
    }

    private fun executeChat(
        baseUrl: String,
        apiKey: String,
        model: String,
        messages: List<ChatMessage>,
        maxTokens: Int
    ): String {
        val endpoint = if (baseUrl.endsWith("/chat/completions")) {
            baseUrl
        } else {
            "${baseUrl.trimEnd('/')}/chat/completions"
        }

        val reqObj = ChatRequest(
            model = model,
            messages = messages,
            max_tokens = maxTokens
        )
        val body = json.encodeToString(reqObj)
            .toRequestBody("application/json; charset=utf-8".toMediaType())

        val request = Request.Builder()
            .url(endpoint)
            .header("Authorization", "Bearer $apiKey")
            .header("Content-Type", "application/json")
            .post(body)
            .build()

        client.newCall(request).execute().use { response ->
            val respStr = response.body?.string().orEmpty()
            if (!response.isSuccessful) {
                error("API 请求失败 (HTTP ${response.code})：${respStr.take(180)}")
            }
            val parsed = json.decodeFromString<ChatResponse>(respStr)
            return parsed.choices.firstOrNull()?.message?.content?.trim().orEmpty()
                .ifBlank { error("模型返回了空内容") }
        }
    }
}
