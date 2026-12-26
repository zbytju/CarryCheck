package com.carrycheck.app.data.model

import kotlinx.serialization.Serializable

@Serializable
enum class OutingType(val label: String) {
    DAILY("日常出门"),
    TRIP("旅行出差")
}

@Serializable
enum class OutingStage(val label: String, val shortLabel: String) {
    PACKING("准备出发", "准备中"),
    OUTING("正在外出", "外出中"),
    RETURNING("返程清点", "清点中"),
    ARCHIVED("已归档", "已结束")
}

@Serializable
enum class ReturnStatus(val label: String) {
    PENDING("待带回"),
    RETURNED("已带回"),
    CONSUMED("消耗免带回"),
    LEFT_BEHIND("遗留某处"),
    LOST("已遗失"),
    LENT("已借出");

    val isIssue: Boolean
        get() = this == LEFT_BEHIND || this == LOST || this == LENT

    val isDoneForReturn: Boolean
        get() = this == RETURNED || this == CONSUMED
}

@Serializable
enum class SafetyCheckPhase(val label: String) {
    DEPARTURE("出门前居家安检"),
    LEAVE_RETURN("返程 / 退房离开自查")
}

@Serializable
enum class GroupMode(val label: String) {
    CATEGORY("按分类"),
    BAG("按包袋"),
    STATUS("按状态")
}

@Serializable
enum class ItemCategory(val label: String, val shortTag: String, val accentHex: Long) {
    ESSENTIAL("证件必带", "必带", 0xFFDC2626),
    DIGITAL("数码线材", "数码", 0xFF2563EB),
    CLOTHING("衣物鞋帽", "衣物", 0xFF7C3AED),
    TOILETRIES("洗漱护肤", "洗漱", 0xFF0891B2),
    HEALTH("药品防护", "健康", 0xFF059669),
    WORK_STUDY("办公学习", "办公", 0xFFD97706),
    OUTDOOR("运动户外", "户外", 0xFFEA580C),
    FOOD_DRINK("饮水零食", "饮食", 0xFF65A30D),
    OTHER("其他杂物", "其他", 0xFF64748B);

    companion object {
        fun fromNameOrDefault(raw: String?): ItemCategory =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) || it.label == raw } ?: OTHER
    }
}

@Serializable
enum class ThemeMode(val label: String) {
    SYSTEM("跟随系统"),
    LIGHT("浅色清爽"),
    DARK("深色护眼")
}
