package com.carrycheck.app

import com.carrycheck.app.data.db.BagEntity
import com.carrycheck.app.data.db.OutingEntity
import com.carrycheck.app.data.db.OutingItemEntity
import com.carrycheck.app.data.db.SafetyCheckEntity
import com.carrycheck.app.data.db.TemplateItemEntity
import com.carrycheck.app.data.model.ItemCategory
import com.carrycheck.app.data.model.OutingStage
import com.carrycheck.app.data.model.ReturnStatus
import com.carrycheck.app.data.model.SafetyCheckPhase
import com.carrycheck.app.domain.AiChecklistParser
import com.carrycheck.app.domain.BagWeightCalculator
import com.carrycheck.app.domain.BatchInputParser
import com.carrycheck.app.domain.ChecklistTextExporter
import com.carrycheck.app.domain.OutingProgressCalculator
import com.carrycheck.app.domain.TemplateMerger
import com.carrycheck.app.domain.WeatherAdviceEngine
import com.carrycheck.app.domain.WeatherForecastSummary
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CarryCheckEnginesTest {

    @Test
    fun batchInputParser_splitsMergesAndParsesQuantities() {
        val result = BatchInputParser.parse("充电宝, 门禁卡、雨伞 x2\n充电宝 × 1；纸巾*3")
        assertEquals(4, result.size)
        assertEquals("充电宝", result[0].name)
        assertEquals(2, result[0].quantity)
        assertEquals("门禁卡", result[1].name)
        assertEquals(1, result[1].quantity)
        assertEquals("雨伞", result[2].name)
        assertEquals(2, result[2].quantity)
        assertEquals("纸巾", result[3].name)
        assertEquals(3, result[3].quantity)
    }

    @Test
    fun templateMerger_deduplicatesAndScalesByDays() {
        val tpl1 = listOf(
            TemplateItemEntity(templateId = 1, itemName = "手机", category = ItemCategory.ESSENTIAL.name, isEssential = true),
            TemplateItemEntity(templateId = 1, itemName = "换洗上衣", category = ItemCategory.CLOTHING.name, baseQuantity = 1, perDayQuantity = 1.0)
        )
        val tpl2 = listOf(
            TemplateItemEntity(templateId = 2, itemName = "手机", category = ItemCategory.ESSENTIAL.name, isValuable = true, weightGrams = 200),
            TemplateItemEntity(templateId = 2, itemName = "换洗裤子", category = ItemCategory.CLOTHING.name, baseQuantity = 1, perDayQuantity = 0.5)
        )
        val merged = TemplateMerger.merge(listOf(tpl1, tpl2), days = 5)
        assertEquals(3, merged.size)
        val phone = merged.first { it.name == "手机" }
        assertTrue(phone.isEssential)
        assertTrue(phone.isValuable)
        assertEquals(200, phone.weightGrams)

        val shirt = merged.first { it.name == "换洗上衣" }
        assertEquals(5, shirt.quantity)
        val pants = merged.first { it.name == "换洗裤子" }
        assertEquals(3, pants.quantity)
    }

    @Test
    fun outingProgressCalculator_skipsConsumablesAndTracksIssues() {
        val items = listOf(
            OutingItemEntity(outingId = 1, name = "手机", packedOut = true, returnStatus = ReturnStatus.RETURNED.name, isEssential = true, weightGrams = 200),
            OutingItemEntity(outingId = 1, name = "纸巾", packedOut = true, isConsumable = true, returnStatus = ReturnStatus.CONSUMED.name, weightGrams = 30),
            OutingItemEntity(outingId = 1, name = "充电头", packedOut = true, returnStatus = ReturnStatus.LEFT_BEHIND.name, issueLocation = "酒店床头", issueResolved = false, weightGrams = 100),
            OutingItemEntity(outingId = 1, name = "钥匙", packedOut = false, isEssential = true, weightGrams = 50),
            OutingItemEntity(outingId = 1, name = "雨伞", packedOut = true, returnStatus = ReturnStatus.PENDING.name, weightGrams = 250)
        )
        val summary = OutingProgressCalculator.calculate(items)
        assertEquals(5, summary.totalCount)
        assertEquals(4, summary.packedOutCount)
        assertEquals(1, summary.consumableSkippedCount)
        assertEquals(3, summary.returnableCount)
        assertEquals(1, summary.returnedCount)
        assertEquals(1, summary.issueCount)
        assertEquals(1, summary.unresolvedIssueCount)
        assertEquals(1, summary.pendingReturnCount)
        assertEquals(1, summary.unpackedEssentialCount)
        assertEquals(580, summary.totalPackedWeightGrams)
    }

    @Test
    fun bagWeightCalculator_detectsOverweightCarryOn() {
        val carryOn = BagEntity(id = 10, name = "20寸登机箱", emptyWeightGrams = 3000, maxWeightGrams = 7000)
        val items = listOf(
            OutingItemEntity(outingId = 1, name = "器材箱", bagId = 10, quantity = 2, weightGrams = 2200, packedOut = true),
            OutingItemEntity(outingId = 1, name = "散装水", bagId = null, quantity = 1, weightGrams = 500, packedOut = false)
        )
        val stats = BagWeightCalculator.calculate(listOf(carryOn), items)
        assertEquals(2, stats.size)
        val carryOnStat = stats.first { it.bagName == "20寸登机箱" }
        assertEquals(7400, carryOnStat.totalWeightGrams)
        assertTrue(carryOnStat.isOverweight)
        assertEquals("7.40 kg", BagWeightCalculator.formatWeight(carryOnStat.totalWeightGrams))

        val unassigned = stats.first { it.bag == null }
        assertFalse(unassigned.isOverweight)
        assertEquals("500g", BagWeightCalculator.formatWeight(unassigned.totalWeightGrams))
    }

    @Test
    fun weatherAdviceEngine_recommendsRainColdAndHotGear() {
        val rainyCold = WeatherForecastSummary("青岛", "中国", 6.0, 14.0, 75, 35.0, "阴雨大风")
        val advice1 = WeatherAdviceEngine.recommend(rainyCold).map { it.name }
        assertTrue("折叠雨伞" in advice1)
        assertTrue("防水鞋套" in advice1)
        assertTrue("保暖厚外套" in advice1)
        assertTrue("防风外套" in advice1)

        val hotSunny = WeatherForecastSummary("三亚", "中国", 26.0, 33.0, 10, 12.0, "晴热")
        val advice2 = WeatherAdviceEngine.recommend(hotSunny).map { it.name }
        assertTrue("防晒霜" in advice2)
        assertTrue("墨镜" in advice2)
    }

    @Test
    fun aiChecklistParser_handlesThinkingBlockAndMarkdownFence() {
        val raw = """
            <think>先分析海边旅行三天需要防晒和换洗衣物</think>
            ```json
            {"items":[
              {"name":"泳衣","category":"CLOTHING","quantity":2,"isConsumable":false,"isEssential":false,"reason":"海边下水"},
              {"name":"防晒喷雾","category":"TOILETRIES","quantity":1,"isConsumable":true,"isEssential":false,"reason":"海边紫外线强"}
            ]}
            ```
        """.trimIndent()
        val parsed = AiChecklistParser.parse(raw)
        assertEquals(2, parsed.size)
        assertEquals("泳衣", parsed[0].name)
        assertEquals(2, parsed[0].quantity)
        assertEquals(ItemCategory.CLOTHING, parsed[0].category)
        assertTrue(parsed[1].isConsumable)
    }

    @Test
    fun checklistTextExporter_formatsDualColumnsAndSafetyChecks() {
        val outing = OutingEntity(id = 1, title = "周末杭州游", destination = "杭州", days = 2, stage = OutingStage.RETURNING.name)
        val bag = BagEntity(id = 2, name = "双肩包")
        val items = listOf(
            OutingItemEntity(outingId = 1, name = "相机", category = ItemCategory.DIGITAL.name, bagId = 2, packedOut = true, returnStatus = ReturnStatus.RETURNED.name),
            OutingItemEntity(outingId = 1, name = "充电头", category = ItemCategory.DIGITAL.name, packedOut = true, returnStatus = ReturnStatus.LEFT_BEHIND.name, issueLocation = "酒店桌面")
        )
        val checks = listOf(
            SafetyCheckEntity(outingId = 1, phase = SafetyCheckPhase.LEAVE_RETURN.name, title = "拔走床头充电器", checked = true)
        )
        val text = ChecklistTextExporter.buildShareText(outing, items, listOf(bag), checks)
        assertTrue(text.contains("周末杭州游"))
        assertTrue(text.contains("出[✓] 回[✓] 相机 [双肩包]"))
        assertTrue(text.contains("⚠遗留某处"))
        assertTrue(text.contains("酒店桌面"))
        assertTrue(text.contains("[✓] 拔走床头充电器"))
    }
}
