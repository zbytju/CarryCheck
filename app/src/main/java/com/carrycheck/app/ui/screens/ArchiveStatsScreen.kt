package com.carrycheck.app.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.carrycheck.app.data.db.LibraryItemEntity
import com.carrycheck.app.data.db.OutingEntity
import com.carrycheck.app.data.db.OutingItemEntity
import com.carrycheck.app.data.model.OutingStage
import com.carrycheck.app.data.model.ReturnStatus
import com.carrycheck.app.domain.OutingProgressCalculator
import com.carrycheck.app.ui.theme.CarryColors
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun ArchiveStatsScreen(
    outings: List<OutingEntity>,
    allOutingItems: List<OutingItemEntity>,
    libraryItems: List<LibraryItemEntity>,
    onOpenOuting: (Long) -> Unit,
    onCreateOuting: () -> Unit,
    onSetPrimary: (Long) -> Unit,
    onDuplicateOuting: (OutingEntity) -> Unit,
    onDeleteOuting: (OutingEntity) -> Unit,
    onResolveIssue: (OutingItemEntity) -> Unit
) {
    val outingMap = remember(outings) { outings.associateBy { it.id } }
    val itemsByOuting = remember(allOutingItems) { allOutingItems.groupBy { it.outingId } }

    val unresolvedIssues = remember(allOutingItems) {
        allOutingItems.filter { item ->
            val st = runCatching { ReturnStatus.valueOf(item.returnStatus) }.getOrDefault(ReturnStatus.PENDING)
            st.isIssue && !item.issueResolved
        }
    }

    val activeOutings = remember(outings) { outings.filter { it.stage != OutingStage.ARCHIVED.name } }
    val archivedOutings = remember(outings) { outings.filter { it.stage == OutingStage.ARCHIVED.name } }

    val returnRatePct = remember(allOutingItems) {
        val packedReturnable = allOutingItems.filter { it.packedOut && !it.isConsumable }
        if (packedReturnable.isEmpty()) 100
        else (packedReturnable.count { it.returnStatus == ReturnStatus.RETURNED.name } * 100 / packedReturnable.size)
    }

    val topCarried = remember(libraryItems) {
        libraryItems.filter { it.usageCount > 0 }.sortedByDescending { it.usageCount }.take(6)
    }
    val topMissed = remember(libraryItems) {
        libraryItems.filter { it.missCount > 0 }.sortedByDescending { it.missCount }.take(5)
    }
    val dateFmt = remember { SimpleDateFormat("MM-dd HH:mm", Locale.getDefault()) }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // 1. Header
        item(key = "stats_hdr") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text("行程档案与防丢看板", style = MaterialTheme.typography.headlineSmall)
                    Text("统计带回率、追踪遗留借出、随时复刻历史清单", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Button(onClick = onCreateOuting, shape = RoundedCornerShape(12.dp)) {
                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("新建")
                }
            }
        }

        // 2. 4 KPI Cards
        item(key = "stats_kpis") {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                KpiCard("累计行程", "${outings.size}", "进行中 ${activeOutings.size}", MaterialTheme.colorScheme.primary, Modifier.weight(1f))
                KpiCard("完整带回率", "$returnRatePct%", "排除消耗品", CarryColors.Emerald, Modifier.weight(1f))
            }
        }
        item(key = "stats_kpis_2") {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                KpiCard("沉淀物品库", "${libraryItems.size}", "自动记住常带项", CarryColors.Purple, Modifier.weight(1f))
                KpiCard(
                    "待处理异常",
                    "${unresolvedIssues.size}",
                    if (unresolvedIssues.isEmpty()) "全部平安归位" else "遗留 / 借出 / 遗失",
                    if (unresolvedIssues.isEmpty()) CarryColors.Emerald else CarryColors.Amber,
                    Modifier.weight(1f)
                )
            }
        }

        // 3. Unresolved Lost / Left-behind / Lent Tracker
        if (unresolvedIssues.isNotEmpty()) {
            item(key = "sec_issues_hdr") {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Icon(Icons.Rounded.WarningAmber, contentDescription = null, tint = CarryColors.Amber, modifier = Modifier.size(20.dp))
                    Text("异常 / 未归还追踪（${unresolvedIssues.size}）", style = MaterialTheme.typography.titleMedium)
                }
            }
            items(unresolvedIssues, key = { "issue_${it.id}" }) { item ->
                val st = runCatching { ReturnStatus.valueOf(item.returnStatus) }.getOrDefault(ReturnStatus.LEFT_BEHIND)
                val outingName = outingMap[item.outingId]?.title ?: "历史行程"
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, CarryColors.Amber.copy(alpha = 0.65f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text("${item.name} · ${st.label}", style = MaterialTheme.typography.titleSmall, color = CarryColors.Amber)
                            Text(
                                "来自「$outingName」" + if (item.issueLocation.isNotBlank()) " · ${item.issueLocation}" else "",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        OutlinedButton(onClick = { onResolveIssue(item) }, shape = RoundedCornerShape(10.dp)) {
                            Icon(Icons.Rounded.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp), tint = CarryColors.Emerald)
                            Spacer(Modifier.width(4.dp))
                            Text("已找回")
                        }
                    }
                }
            }
        }

        // 4. High-frequency & Frequently Missed Charts
        if (topCarried.isNotEmpty()) {
            item(key = "sec_top_carried") {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("最常携带榜 Top ${topCarried.size}", style = MaterialTheme.typography.titleSmall)
                        val maxCount = (topCarried.firstOrNull()?.usageCount ?: 1).coerceAtLeast(1)
                        topCarried.forEach { lib ->
                            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text(lib.name, style = MaterialTheme.typography.bodySmall)
                                    Text("${lib.usageCount} 次", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                                }
                                LinearProgressIndicator(
                                    progress = { lib.usageCount.toFloat() / maxCount.toFloat() },
                                    modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(4.dp)),
                                    color = MaterialTheme.colorScheme.primary,
                                    trackColor = MaterialTheme.colorScheme.surfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        }

        if (topMissed.isNotEmpty()) {
            item(key = "sec_top_missed") {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, CarryColors.Amber.copy(alpha = 0.5f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("高频漏带 / 遗留预警榜", style = MaterialTheme.typography.titleSmall, color = CarryColors.Amber)
                        val maxMiss = (topMissed.firstOrNull()?.missCount ?: 1).coerceAtLeast(1)
                        topMissed.forEach { lib ->
                            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text(lib.name, style = MaterialTheme.typography.bodySmall)
                                    Text("曾漏 ${lib.missCount} 次", style = MaterialTheme.typography.labelSmall, color = CarryColors.Amber)
                                }
                                LinearProgressIndicator(
                                    progress = { lib.missCount.toFloat() / maxMiss.toFloat() },
                                    modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(4.dp)),
                                    color = CarryColors.Amber,
                                    trackColor = MaterialTheme.colorScheme.surfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        }

        // 5. Active Parallel Outings
        item(key = "sec_active_hdr") {
            Text("进行中的清单（${activeOutings.size}）", style = MaterialTheme.typography.titleMedium)
        }
        items(activeOutings, key = { "active_${it.id}" }) { outing ->
            val p = OutingProgressCalculator.calculate(itemsByOuting[outing.id].orEmpty())
            val st = runCatching { OutingStage.valueOf(outing.stage) }.getOrDefault(OutingStage.PACKING)
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(
                    1.dp,
                    if (outing.isPrimary) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
                ),
                modifier = Modifier.fillMaxWidth().clickable { onOpenOuting(outing.id) }
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            if (outing.isPrimary) {
                                Icon(Icons.Rounded.PushPin, contentDescription = null, modifier = Modifier.size(15.dp), tint = MaterialTheme.colorScheme.primary)
                            }
                            Text(outing.title, style = MaterialTheme.typography.titleSmall)
                            Text("· ${st.label}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                        }
                        Text(
                            "带出 ${p.packedOutCount}/${p.totalCount} · 带回 ${p.returnedCount}/${p.returnableCount} · 更新于 ${dateFmt.format(Date(outing.updatedAt))}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    if (!outing.isPrimary) {
                        IconButton(onClick = { onSetPrimary(outing.id) }) {
                            Icon(Icons.Rounded.PushPin, contentDescription = "设为主行程", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                    IconButton(onClick = { onDuplicateOuting(outing) }) {
                        Icon(Icons.Rounded.ContentCopy, contentDescription = "复刻清单", tint = MaterialTheme.colorScheme.primary)
                    }
                }
            }
        }

        // 6. Archived History Outings
        item(key = "sec_archived_hdr") {
            Text("历史归档（${archivedOutings.size}）", style = MaterialTheme.typography.titleMedium)
        }
        if (archivedOutings.isEmpty()) {
            item(key = "archived_empty") {
                Surface(shape = RoundedCornerShape(14.dp), color = MaterialTheme.colorScheme.surface, modifier = Modifier.fillMaxWidth()) {
                    Text(
                        "完成返程清点并点击“归档”后，行程将保存在这里，随时可一键复刻复用。",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(16.dp)
                    )
                }
            }
        } else {
            items(archivedOutings, key = { "arch_${it.id}" }) { outing ->
                val p = OutingProgressCalculator.calculate(itemsByOuting[outing.id].orEmpty())
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth().clickable { onOpenOuting(outing.id) }
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Text(outing.title, style = MaterialTheme.typography.titleSmall)
                            Text(
                                "带出 ${p.packedOutCount} 件 · 带回 ${p.returnedCount}/${p.returnableCount} · ${dateFmt.format(Date(outing.updatedAt))}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        IconButton(onClick = { onDuplicateOuting(outing) }) {
                            Icon(Icons.Rounded.ContentCopy, contentDescription = "一键复刻", tint = MaterialTheme.colorScheme.primary)
                        }
                        IconButton(onClick = { onDeleteOuting(outing) }) {
                            Icon(Icons.Rounded.DeleteOutline, contentDescription = "删除归档", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        }

        item(key = "arch_bottom") { Spacer(Modifier.height(72.dp)) }
    }
}

@Composable
private fun KpiCard(title: String, value: String, subtitle: String, accent: Color, modifier: Modifier = Modifier) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = modifier
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(title, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(value, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, color = accent)
            Text(subtitle, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
