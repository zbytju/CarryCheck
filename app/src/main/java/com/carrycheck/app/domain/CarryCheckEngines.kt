package com.carrycheck.app.domain

import com.carrycheck.app.data.db.BagEntity
import com.carrycheck.app.data.db.OutingEntity
import com.carrycheck.app.data.db.OutingItemEntity
import com.carrycheck.app.data.db.SafetyCheckEntity
import com.carrycheck.app.data.db.TemplateItemEntity
import com.carrycheck.app.data.model.ItemCategory
import com.carrycheck.app.data.model.OutingStage
import com.carrycheck.app.data.model.ReturnStatus
import com.carrycheck.app.data.model.SafetyCheckPhase
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlin.math.ceil
import kotlin.math.max

object ItemNameNormalizer {
    fun normalize(raw: String): String =
        raw.trim().replace(Regex("\\s+"), " ").lowercase()
}

data class ParsedQuickItem(
    val name: String,
    val quantity: Int = 1
)

object BatchInputParser {
    private val splitRegex = Regex("[,，、;；\\n]+")
    private val qtySuffixRegex = Regex("^(.+?)(?:\\s*[xX×*]\\s*(\\d+))$")

    fun parse(rawInput: String): List<ParsedQuickItem> {
        if (rawInput.isBlank()) return emptyList()
        val merged = LinkedHashMap<String, ParsedQuickItem>()
        rawInput.split(splitRegex).forEach { token ->
            val trimmed = token.trim()
            if (trimmed.isEmpty()) return@forEach
            val match = qtySuffixRegex.matchEntire(trimmed)
            val name = (match?.groupValues?.get(1) ?: trimmed).trim()
            val qty = (match?.groupValues?.get(2)?.toIntOrNull() ?: 1).coerceIn(1, 99)
            if (name.isEmpty()) return@forEach
            val norm = ItemNameNormalizer.normalize(name)
            val existing = merged[norm]
            if (existing == null) {
                merged[norm] = ParsedQuickItem(name = name, quantity = qty)
            } else {
                merged[norm] = existing.copy(quantity = (existing.quantity + qty).coerceIn(1, 99))
            }
        }
        return merged.values.toList()
    }
}

data class MergedTemplateItem(
    val name: String,
    val category: String,
    val defaultBagName: String?,
    val quantity: Int,
    val weightGrams: Int,
    val isConsumable: Boolean,
    val isEssential: Boolean,
    val isValuable: Boolean
)

object TemplateMerger {
    fun merge(templateItemLists: List<List<TemplateItemEntity>>, days: Int): List<MergedTemplateItem> {
        val safeDays = days.coerceIn(1, 365)
        val merged = LinkedHashMap<String, MergedTemplateItem>()
        templateItemLists.flatten().forEach { item ->
            val norm = ItemNameNormalizer.normalize(item.itemName)
            val computedQty = if (item.perDayQuantity > 0.0) {
                max(item.baseQuantity, ceil(safeDays * item.perDayQuantity).toInt())
            } else {
                item.baseQuantity
            }.coerceIn(1, 99)

            val prev = merged[norm]
            if (prev == null) {
                merged[norm] = MergedTemplateItem(
                    name = item.itemName.trim(),
                    category = item.category,
                    defaultBagName = item.defaultBagName,
                    quantity = computedQty,
                    weightGrams = item.weightGrams,
                    isConsumable = item.isConsumable,
                    isEssential = item.isEssential,
                    isValuable = item.isValuable
                )
            } else {
                merged[norm] = prev.copy(
                    quantity = max(prev.quantity, computedQty),
                    defaultBagName = prev.defaultBagName ?: item.defaultBagName,
                    weightGrams = max(prev.weightGrams, item.weightGrams),
                    isConsumable = prev.isConsumable || item.isConsumable,
                    isEssential = prev.isEssential || item.isEssential,
                    isValuable = prev.isValuable || item.isValuable
                )
            }
        }
        return merged.values.toList()
    }
}

data class OutingProgressSummary(
    val totalCount: Int,
    val packedOutCount: Int,
    val returnableCount: Int,
    val returnedCount: Int,
    val consumableSkippedCount: Int,
    val issueCount: Int,
    val unresolvedIssueCount: Int,
    val unpackedEssentialCount: Int,
    val totalPackedWeightGrams: Int
) {
    val packProgress: Float
        get() = if (totalCount == 0) 0f else packedOutCount.toFloat() / totalCount.toFloat()

    val returnProgress: Float
        get() = if (returnableCount == 0) {
            if (packedOutCount > 0) 1f else 0f
        } else {
            returnedCount.toFloat() / returnableCount.toFloat()
        }

    val pendingReturnCount: Int
        get() = (returnableCount - returnedCount - issueCount).coerceAtLeast(0)
}

object OutingProgressCalculator {
    fun calculate(items: List<OutingItemEntity>): OutingProgressSummary {
        val total = items.size
        val packed = items.count { it.packedOut }
        val packedItems = items.filter { it.packedOut }
        val consumables = packedItems.count {
            it.isConsumable || it.returnStatus == ReturnStatus.CONSUMED.name
        }
        val returnables = packedItems.filter {
            !it.isConsumable && it.returnStatus != ReturnStatus.CONSUMED.name
        }
        val returned = returnables.count { it.returnStatus == ReturnStatus.RETURNED.name }
        val issues = returnables.filter {
            runCatching { ReturnStatus.valueOf(it.returnStatus) }.getOrDefault(ReturnStatus.PENDING).isIssue
        }
        val unresolvedIssues = issues.count { !it.issueResolved }
        val unpackedEssential = items.count { it.isEssential && !it.packedOut }
        val totalWeight = packedItems.sumOf { it.weightGrams.coerceAtLeast(0) * it.quantity.coerceAtLeast(1) }

        return OutingProgressSummary(
            totalCount = total,
            packedOutCount = packed,
            returnableCount = returnables.size,
            returnedCount = returned,
            consumableSkippedCount = consumables,
            issueCount = issues.size,
            unresolvedIssueCount = unresolvedIssues,
            unpackedEssentialCount = unpackedEssential,
            totalPackedWeightGrams = totalWeight
        )
    }
}

data class BagLoadStat(
    val bag: BagEntity?,
    val bagName: String,
    val itemCount: Int,
    val packedItemCount: Int,
    val itemsWeightGrams: Int,
    val totalWeightGrams: Int,
    val maxWeightGrams: Int
) {
    val isOverweight: Boolean
        get() = maxWeightGrams > 0 && totalWeightGrams > maxWeightGrams

    val loadRatio: Float
        get() = if (maxWeightGrams <= 0) 0f else (totalWeightGrams.toFloat() / maxWeightGrams.toFloat()).coerceIn(0f, 1.5f)
}

object BagWeightCalculator {
    fun calculate(bags: List<BagEntity>, items: List<OutingItemEntity>): List<BagLoadStat> {
        val result = mutableListOf<BagLoadStat>()
        bags.forEach { bag ->
            val bagItems = items.filter { it.bagId == bag.id }
            if (bagItems.isNotEmpty()) {
                val itemsWeight = bagItems.sumOf { it.weightGrams.coerceAtLeast(0) * it.quantity.coerceAtLeast(1) }
                result.add(
                    BagLoadStat(
                        bag = bag,
                        bagName = bag.name,
                        itemCount = bagItems.size,
                        packedItemCount = bagItems.count { it.packedOut },
                        itemsWeightGrams = itemsWeight,
                        totalWeightGrams = bag.emptyWeightGrams + itemsWeight,
                        maxWeightGrams = bag.maxWeightGrams
                    )
                )
            }
        }
        val unassigned = items.filter { it.bagId == null }
        if (unassigned.isNotEmpty()) {
            val weight = unassigned.sumOf { it.weightGrams.coerceAtLeast(0) * it.quantity.coerceAtLeast(1) }
            result.add(
                BagLoadStat(
                    bag = null,
                    bagName = "未分配包袋",
                    itemCount = unassigned.size,
                    packedItemCount = unassigned.count { it.packedOut },
                    itemsWeightGrams = weight,
                    totalWeightGrams = weight,
                    maxWeightGrams = 0
                )
            )
        }
        return result
    }

    fun formatWeight(grams: Int): String {
        return if (grams >= 1000) {
            String.format("%.2f kg", grams / 1000.0)
        } else {
            "${grams}g"
        }
    }
}

data class WeatherForecastSummary(
    val cityName: String,
    val country: String,
    val minTempC: Double,
    val maxTempC: Double,
    val maxPrecipProb: Int,
    val maxWindKmh: Double,
    val summaryText: String
)

data class SuggestedPackItem(
    val name: String,
    val category: ItemCategory,
    val reason: String,
    val quantity: Int = 1,
    val isConsumable: Boolean = false
)

object WeatherAdviceEngine {
    fun recommend(forecast: WeatherForecastSummary): List<SuggestedPackItem> {
        val list = mutableListOf<SuggestedPackItem>()
        if (forecast.maxPrecipProb >= 30) {
            list += SuggestedPackItem("折叠雨伞", ItemCategory.OUTDOOR, "降雨概率 ${forecast.maxPrecipProb}%")
            if (forecast.maxPrecipProb >= 65) {
                list += SuggestedPackItem("防水鞋套", ItemCategory.OUTDOOR, "中到大雨风险", isConsumable = true)
            }
        }
        if (forecast.minTempC <= 10.0) {
            list += SuggestedPackItem("保暖厚外套", ItemCategory.CLOTHING, "最低气温 ${forecast.minTempC.toInt()}°C")
        } else if (forecast.minTempC <= 18.0 || (forecast.maxTempC - forecast.minTempC) >= 10.0) {
            list += SuggestedPackItem("薄外套", ItemCategory.CLOTHING, "昼夜温差 ${forecast.minTempC.toInt()}~${forecast.maxTempC.toInt()}°C")
        }
        if (forecast.minTempC <= 4.0) {
            list += SuggestedPackItem("围巾 / 手套", ItemCategory.CLOTHING, "低温防寒提醒")
        }
        if (forecast.maxTempC >= 28.0) {
            list += SuggestedPackItem("防晒霜", ItemCategory.TOILETRIES, "最高气温 ${forecast.maxTempC.toInt()}°C", isConsumable = true)
            list += SuggestedPackItem("墨镜", ItemCategory.CLOTHING, "强光防晒")
            list += SuggestedPackItem("瓶装饮用水", ItemCategory.FOOD_DRINK, "高温及时补水", isConsumable = true)
        }
        if (forecast.maxWindKmh >= 30.0) {
            list += SuggestedPackItem("防风外套", ItemCategory.CLOTHING, "最大风速 ${forecast.maxWindKmh.toInt()} km/h")
        }
        if (list.isEmpty()) {
            list += SuggestedPackItem("保温杯", ItemCategory.FOOD_DRINK, "天气舒适，日常补水")
        }
        return list.distinctBy { ItemNameNormalizer.normalize(it.name) }
    }
}

@Serializable
data class AiChecklistResponseItem(
    val name: String,
    val category: String = "OTHER",
    val quantity: Int = 1,
    val isConsumable: Boolean = false,
    val isEssential: Boolean = false,
    val reason: String = ""
)

@Serializable
private data class AiChecklistEnvelope(
    val items: List<AiChecklistResponseItem> = emptyList()
)

object AiChecklistParser {
    private val json = Json { ignoreUnknownKeys = true; isLenient = true }
    private val thinkBlockRegex = Regex("<think>[\\s\\S]*?</think>", RegexOption.IGNORE_CASE)

    fun parse(rawContent: String): List<SuggestedPackItem> {
        val cleaned = rawContent
            .replace(thinkBlockRegex, "")
            .replace("```json", "")
            .replace("```", "")
            .trim()

        // Try JSON object {"items":[...]}
        val objStart = cleaned.indexOf('{')
        val objEnd = cleaned.lastIndexOf('}')
        if (objStart >= 0 && objEnd > objStart) {
            val candidate = cleaned.substring(objStart, objEnd + 1)
            runCatching {
                val env = json.decodeFromString<AiChecklistEnvelope>(candidate)
                if (env.items.isNotEmpty()) {
                    return env.items.mapNotNull { toSuggested(it) }
                        .distinctBy { ItemNameNormalizer.normalize(it.name) }
                }
            }
        }

        // Try JSON array [...]
        val arrStart = cleaned.indexOf('[')
        val arrEnd = cleaned.lastIndexOf(']')
        if (arrStart >= 0 && arrEnd > arrStart) {
            val candidate = cleaned.substring(arrStart, arrEnd + 1)
            runCatching {
                val arr = json.decodeFromString<List<AiChecklistResponseItem>>(candidate)
                if (arr.isNotEmpty()) {
                    return arr.mapNotNull { toSuggested(it) }
                        .distinctBy { ItemNameNormalizer.normalize(it.name) }
                }
            }
        }

        // Graceful fallback: bulleted lines
        return cleaned.lines()
            .map { it.trim().removePrefix("-").removePrefix("*").removePrefix("•").replace(Regex("^\\d+[.)、]\\s*"), "").trim() }
            .filter { it.length in 1..30 && !it.startsWith("{") && !it.startsWith("}") }
            .map { line ->
                val parsed = BatchInputParser.parse(line).firstOrNull()
                SuggestedPackItem(
                    name = parsed?.name ?: line,
                    category = ItemCategory.OTHER,
                    reason = "AI 推荐",
                    quantity = parsed?.quantity ?: 1
                )
            }
            .distinctBy { ItemNameNormalizer.normalize(it.name) }
    }

    private fun toSuggested(item: AiChecklistResponseItem): SuggestedPackItem? {
        val name = item.name.trim()
        if (name.isEmpty()) return null
        return SuggestedPackItem(
            name = name,
            category = ItemCategory.fromNameOrDefault(item.category),
            reason = item.reason.ifBlank { if (item.isEssential) "必带推荐" else "AI 智能建议" },
            quantity = item.quantity.coerceIn(1, 99),
            isConsumable = item.isConsumable
        )
    }
}

object ChecklistTextExporter {
    fun buildShareText(
        outing: OutingEntity,
        items: List<OutingItemEntity>,
        bags: List<BagEntity>,
        safetyChecks: List<SafetyCheckEntity>
    ): String {
        val progress = OutingProgressCalculator.calculate(items)
        val bagMap = bags.associateBy { it.id }
        val stageLabel = runCatching { OutingStage.valueOf(outing.stage).label }.getOrDefault(outing.stage)
        val sb = StringBuilder()
        sb.appendLine("【点物 · 出行核对表】${outing.title}")
        if (outing.destination.isNotBlank()) {
            sb.appendLine("目的地：${outing.destination} · ${outing.days}天")
        }
        sb.appendLine("当前阶段：$stageLabel | 带出 ${progress.packedOutCount}/${progress.totalCount} | 带回 ${progress.returnedCount}/${progress.returnableCount}")
        if (progress.totalPackedWeightGrams > 0) {
            sb.appendLine("已装物品总重：${BagWeightCalculator.formatWeight(progress.totalPackedWeightGrams)}")
        }
        sb.appendLine()

        val grouped = items.groupBy { ItemCategory.fromNameOrDefault(it.category) }
        grouped.forEach { (cat, catItems) ->
            sb.appendLine("■ ${cat.label}")
            catItems.forEach { item ->
                val outMark = if (item.packedOut) "✓" else "□"
                val rStatus = runCatching { ReturnStatus.valueOf(item.returnStatus) }.getOrDefault(ReturnStatus.PENDING)
                val backMark = when {
                    !item.packedOut -> "-"
                    item.isConsumable || rStatus == ReturnStatus.CONSUMED -> "消耗"
                    rStatus == ReturnStatus.RETURNED -> "✓"
                    rStatus.isIssue -> "⚠${rStatus.label}"
                    else -> "□"
                }
                val qtyStr = if (item.quantity > 1) " ×${item.quantity}" else ""
                val bagStr = item.bagId?.let { bagMap[it]?.name }?.let { " [$it]" } ?: ""
                val issueStr = if (rStatus.isIssue && item.issueLocation.isNotBlank()) " (${item.issueLocation})" else ""
                sb.appendLine("  出[$outMark] 回[$backMark] ${item.name}$qtyStr$bagStr$issueStr")
            }
        }

        val depChecks = safetyChecks.filter { it.phase == SafetyCheckPhase.DEPARTURE.name }
        val retChecks = safetyChecks.filter { it.phase == SafetyCheckPhase.LEAVE_RETURN.name }
        if (depChecks.isNotEmpty()) {
            sb.appendLine()
            sb.appendLine("■ 出门前居家安检")
            depChecks.forEach { sb.appendLine("  [${if (it.checked) "✓" else "□"}] ${it.title}") }
        }
        if (retChecks.isNotEmpty()) {
            sb.appendLine()
            sb.appendLine("■ 返程 / 退房离开自查")
            retChecks.forEach { sb.appendLine("  [${if (it.checked) "✓" else "□"}] ${it.title}") }
        }
        return sb.toString().trim()
    }
}
