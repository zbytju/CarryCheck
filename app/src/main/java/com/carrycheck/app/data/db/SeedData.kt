package com.carrycheck.app.data.db

import com.carrycheck.app.data.model.ItemCategory
import com.carrycheck.app.data.model.OutingType
import com.carrycheck.app.data.model.SafetyCheckPhase
import com.carrycheck.app.domain.ItemNameNormalizer

object SeedData {

    fun defaultBags(): List<BagEntity> = listOf(
        BagEntity(name = "随身口袋", iconKey = "pocket", emptyWeightGrams = 0, maxWeightGrams = 0, sortOrder = 0),
        BagEntity(name = "双肩包", iconKey = "backpack", emptyWeightGrams = 750, maxWeightGrams = 6000, sortOrder = 1),
        BagEntity(name = "斜挎包", iconKey = "crossbody", emptyWeightGrams = 320, maxWeightGrams = 2500, sortOrder = 2),
        BagEntity(name = "手提袋", iconKey = "tote", emptyWeightGrams = 200, maxWeightGrams = 4000, sortOrder = 3),
        BagEntity(name = "20寸登机箱", iconKey = "carryon", emptyWeightGrams = 2900, maxWeightGrams = 7000, sortOrder = 4),
        BagEntity(name = "托运行李箱", iconKey = "checked", emptyWeightGrams = 4200, maxWeightGrams = 20000, sortOrder = 5)
    )

    fun defaultSafetyPresets(): List<SafetyPresetEntity> = listOf(
        SafetyPresetEntity(phase = SafetyCheckPhase.DEPARTURE.name, title = "确认门窗已反锁并关闭", sortOrder = 0),
        SafetyPresetEntity(phase = SafetyCheckPhase.DEPARTURE.name, title = "关闭空调、照明与大功率电器插头", sortOrder = 1),
        SafetyPresetEntity(phase = SafetyCheckPhase.DEPARTURE.name, title = "检查水龙头与燃气阀门已关闭", sortOrder = 2),
        SafetyPresetEntity(phase = SafetyCheckPhase.DEPARTURE.name, title = "随身携带门钥匙 / 门禁卡", sortOrder = 3),
        SafetyPresetEntity(phase = SafetyCheckPhase.LEAVE_RETURN.name, title = "拔走墙角与床头插座上的充电器/线材", sortOrder = 0),
        SafetyPresetEntity(phase = SafetyCheckPhase.LEAVE_RETURN.name, title = "翻查床单被褥、桌面与抽屉夹层", sortOrder = 1),
        SafetyPresetEntity(phase = SafetyCheckPhase.LEAVE_RETURN.name, title = "检查卫生间洗漱台、镜柜与挂钩", sortOrder = 2),
        SafetyPresetEntity(phase = SafetyCheckPhase.LEAVE_RETURN.name, title = "检查衣柜、鞋架与随身证件/房卡", sortOrder = 3)
    )

    data class SeedItemSpec(
        val name: String,
        val category: ItemCategory,
        val bagName: String,
        val weightGrams: Int,
        val isConsumable: Boolean = false,
        val isEssential: Boolean = false,
        val isValuable: Boolean = false,
        val perDay: Double = 0.0,
        val usageCount: Int = 1
    )

    fun defaultLibrarySpecs(): List<SeedItemSpec> = listOf(
        SeedItemSpec("手机", ItemCategory.ESSENTIAL, "随身口袋", 200, isEssential = true, isValuable = true, usageCount = 12),
        SeedItemSpec("钥匙", ItemCategory.ESSENTIAL, "随身口袋", 45, isEssential = true, usageCount = 11),
        SeedItemSpec("门禁卡", ItemCategory.ESSENTIAL, "随身口袋", 10, isEssential = true, usageCount = 10),
        SeedItemSpec("身份证", ItemCategory.ESSENTIAL, "随身口袋", 10, isEssential = true, isValuable = true, usageCount = 8),
        SeedItemSpec("无线耳机", ItemCategory.DIGITAL, "随身口袋", 55, isValuable = true, usageCount = 10),
        SeedItemSpec("充电宝", ItemCategory.DIGITAL, "双肩包", 230, usageCount = 9),
        SeedItemSpec("数据线", ItemCategory.DIGITAL, "双肩包", 35, usageCount = 9),
        SeedItemSpec("快充头", ItemCategory.DIGITAL, "双肩包", 95, usageCount = 7),
        SeedItemSpec("笔记本电脑", ItemCategory.DIGITAL, "双肩包", 1450, isValuable = true, usageCount = 6),
        SeedItemSpec("电脑电源", ItemCategory.DIGITAL, "双肩包", 280, usageCount = 5),
        SeedItemSpec("鼠标", ItemCategory.DIGITAL, "双肩包", 90, usageCount = 5),
        SeedItemSpec("平板电脑", ItemCategory.DIGITAL, "双肩包", 490, isValuable = true, usageCount = 5),
        SeedItemSpec("折叠雨伞", ItemCategory.OUTDOOR, "双肩包", 260, usageCount = 7),
        SeedItemSpec("保温杯", ItemCategory.FOOD_DRINK, "双肩包", 280, usageCount = 7),
        SeedItemSpec("纸巾", ItemCategory.TOILETRIES, "随身口袋", 25, isConsumable = true, usageCount = 9),
        SeedItemSpec("湿巾", ItemCategory.TOILETRIES, "双肩包", 60, isConsumable = true, usageCount = 5),
        SeedItemSpec("口罩", ItemCategory.HEALTH, "随身口袋", 10, isConsumable = true, usageCount = 5),
        SeedItemSpec("墨镜", ItemCategory.CLOTHING, "斜挎包", 35, usageCount = 4),
        SeedItemSpec("工牌 / 证件卡", ItemCategory.WORK_STUDY, "随身口袋", 25, isEssential = true, usageCount = 6),
        SeedItemSpec("笔记本与笔", ItemCategory.WORK_STUDY, "双肩包", 220, usageCount = 5),
        SeedItemSpec("银行卡 / 钱包", ItemCategory.ESSENTIAL, "随身口袋", 65, isValuable = true, usageCount = 6),
        SeedItemSpec("护照", ItemCategory.ESSENTIAL, "随身口袋", 45, isEssential = true, isValuable = true, usageCount = 2),
        SeedItemSpec("换洗上衣", ItemCategory.CLOTHING, "20寸登机箱", 240, perDay = 1.0, usageCount = 4),
        SeedItemSpec("换洗内衣袜子", ItemCategory.CLOTHING, "20寸登机箱", 90, perDay = 1.0, usageCount = 4),
        SeedItemSpec("换洗裤子", ItemCategory.CLOTHING, "20寸登机箱", 420, perDay = 0.5, usageCount = 3),
        SeedItemSpec("外套", ItemCategory.CLOTHING, "20寸登机箱", 550, usageCount = 4),
        SeedItemSpec("睡衣", ItemCategory.CLOTHING, "20寸登机箱", 280, usageCount = 3),
        SeedItemSpec("洗漱包（牙刷/洗面奶）", ItemCategory.TOILETRIES, "20寸登机箱", 260, usageCount = 4),
        SeedItemSpec("防晒霜", ItemCategory.TOILETRIES, "双肩包", 75, isConsumable = true, usageCount = 3),
        SeedItemSpec("常用药 / 创可贴", ItemCategory.HEALTH, "双肩包", 80, isConsumable = true, usageCount = 3),
        SeedItemSpec("运动服", ItemCategory.OUTDOOR, "双肩包", 260, usageCount = 3),
        SeedItemSpec("运动鞋", ItemCategory.OUTDOOR, "手提袋", 680, usageCount = 2),
        SeedItemSpec("运动毛巾", ItemCategory.OUTDOOR, "双肩包", 140, usageCount = 3),
        SeedItemSpec("瓶装饮用水", ItemCategory.FOOD_DRINK, "双肩包", 520, isConsumable = true, usageCount = 4),
        SeedItemSpec("相机", ItemCategory.DIGITAL, "斜挎包", 620, isValuable = true, usageCount = 2),
        SeedItemSpec("备用电池与存储卡", ItemCategory.DIGITAL, "斜挎包", 85, isValuable = true, usageCount = 2)
    )

    data class SeedTemplateSpec(
        val name: String,
        val iconKey: String,
        val description: String,
        val outingType: OutingType,
        val items: List<String>
    )

    fun defaultTemplates(): List<SeedTemplateSpec> = listOf(
        SeedTemplateSpec(
            name = "日常极简出门",
            iconKey = "daily",
            description = "买菜、散步、短途办事情随身必备",
            outingType = OutingType.DAILY,
            items = listOf("手机", "钥匙", "门禁卡", "无线耳机", "纸巾")
        ),
        SeedTemplateSpec(
            name = "通勤办公",
            iconKey = "work",
            description = "日常上班与移动办公标准装备",
            outingType = OutingType.DAILY,
            items = listOf("手机", "钥匙", "门禁卡", "工牌 / 证件卡", "无线耳机", "笔记本电脑", "电脑电源", "鼠标", "数据线", "保温杯", "纸巾")
        ),
        SeedTemplateSpec(
            name = "学习自习",
            iconKey = "study",
            description = "图书馆、自习室或外出学习",
            outingType = OutingType.DAILY,
            items = listOf("手机", "钥匙", "门禁卡", "无线耳机", "平板电脑", "笔记本与笔", "充电宝", "数据线", "保温杯", "纸巾")
        ),
        SeedTemplateSpec(
            name = "健身运动",
            iconKey = "fitness",
            description = "健身房、夜跑或球类运动",
            outingType = OutingType.DAILY,
            items = listOf("手机", "钥匙", "无线耳机", "运动服", "运动鞋", "运动毛巾", "瓶装饮用水", "纸巾")
        ),
        SeedTemplateSpec(
            name = "商务出差",
            iconKey = "business",
            description = "多日差旅，衣物自动按天数换算",
            outingType = OutingType.TRIP,
            items = listOf("手机", "身份证", "钥匙", "笔记本电脑", "电脑电源", "鼠标", "无线耳机", "充电宝", "快充头", "数据线", "换洗上衣", "换洗内衣袜子", "换洗裤子", "外套", "洗漱包（牙刷/洗面奶）", "纸巾")
        ),
        SeedTemplateSpec(
            name = "短途旅行 / 过夜",
            iconKey = "travel",
            description = "周末出游或住酒店，含返程防漏项",
            outingType = OutingType.TRIP,
            items = listOf("手机", "身份证", "钥匙", "银行卡 / 钱包", "无线耳机", "充电宝", "快充头", "数据线", "换洗上衣", "换洗内衣袜子", "换洗裤子", "睡衣", "洗漱包（牙刷/洗面奶）", "折叠雨伞", "常用药 / 创可贴", "防晒霜", "纸巾", "湿巾")
        ),
        SeedTemplateSpec(
            name = "户外露营 / 郊游",
            iconKey = "outdoor",
            description = "公园野餐、徒步或户外游玩",
            outingType = OutingType.DAILY,
            items = listOf("手机", "钥匙", "充电宝", "数据线", "折叠雨伞", "墨镜", "防晒霜", "保温杯", "瓶装饮用水", "常用药 / 创可贴", "湿巾", "纸巾")
        ),
        SeedTemplateSpec(
            name = "数码外拍",
            iconKey = "camera",
            description = "外出摄影与采风，重点保护贵重器材",
            outingType = OutingType.DAILY,
            items = listOf("手机", "钥匙", "相机", "备用电池与存储卡", "充电宝", "数据线", "无线耳机", "瓶装饮用水", "纸巾")
        )
    )

    suspend fun ensureSeeded(dao: CarryCheckDao) {
        if (dao.getAllBags().isEmpty()) {
            defaultBags().forEach { dao.insertBag(it) }
        }
        val bagsByName = dao.getAllBags().associateBy { it.name }

        if (dao.getAllSafetyPresets().isEmpty()) {
            dao.insertSafetyPresets(defaultSafetyPresets())
        }

        val specsByName = defaultLibrarySpecs().associateBy { it.name }
        if (dao.getAllLibraryItems().isEmpty()) {
            val now = System.currentTimeMillis()
            defaultLibrarySpecs().forEach { spec ->
                dao.insertLibraryItem(
                    LibraryItemEntity(
                        name = spec.name,
                        normalizedName = ItemNameNormalizer.normalize(spec.name),
                        category = spec.category.name,
                        defaultBagId = bagsByName[spec.bagName]?.id,
                        defaultQuantity = 1,
                        perDayQuantity = spec.perDay,
                        weightGrams = spec.weightGrams,
                        isConsumable = spec.isConsumable,
                        isEssential = spec.isEssential,
                        isValuable = spec.isValuable,
                        usageCount = spec.usageCount,
                        lastUsedAt = now - (15 - spec.usageCount) * 3600_000L
                    )
                )
            }
        }

        if (dao.getAllTemplates().isEmpty()) {
            defaultTemplates().forEach { tSpec ->
                val templateId = dao.insertTemplate(
                    TemplateEntity(
                        name = tSpec.name,
                        iconKey = tSpec.iconKey,
                        description = tSpec.description,
                        outingType = tSpec.outingType.name,
                        isBuiltIn = true
                    )
                )
                val tItems = tSpec.items.map { itemName ->
                    val spec = specsByName[itemName]
                    TemplateItemEntity(
                        templateId = templateId,
                        itemName = itemName,
                        category = (spec?.category ?: ItemCategory.OTHER).name,
                        defaultBagName = spec?.bagName,
                        baseQuantity = 1,
                        perDayQuantity = spec?.perDay ?: 0.0,
                        weightGrams = spec?.weightGrams ?: 0,
                        isConsumable = spec?.isConsumable ?: false,
                        isEssential = spec?.isEssential ?: false,
                        isValuable = spec?.isValuable ?: false
                    )
                }
                dao.insertTemplateItems(tItems)
            }
        }
    }
}
