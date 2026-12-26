package com.carrycheck.app.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Archive
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.BookmarkAdd
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DoneAll
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.carrycheck.app.data.db.BagEntity
import com.carrycheck.app.data.db.LibraryItemEntity
import com.carrycheck.app.data.db.OutingEntity
import com.carrycheck.app.data.db.OutingItemEntity
import com.carrycheck.app.data.db.SafetyCheckEntity
import com.carrycheck.app.data.model.GroupMode
import com.carrycheck.app.data.model.ItemCategory
import com.carrycheck.app.data.model.OutingStage
import com.carrycheck.app.data.model.ReturnStatus
import com.carrycheck.app.data.model.SafetyCheckPhase
import com.carrycheck.app.domain.BagWeightCalculator
import com.carrycheck.app.domain.ItemNameNormalizer
import com.carrycheck.app.domain.OutingProgressCalculator
import com.carrycheck.app.ui.ChecklistFilter
import com.carrycheck.app.ui.components.ItemPhotoThumb
import com.carrycheck.app.ui.theme.CarryColors

@Composable
fun ChecklistScreen(
    outings: List<OutingEntity>,
    selectedOuting: OutingEntity?,
    items: List<OutingItemEntity>,
    safetyChecks: List<SafetyCheckEntity>,
    libraryItems: List<LibraryItemEntity>,
    bags: List<BagEntity>,
    groupMode: GroupMode,
    filter: ChecklistFilter,
    onSelectOuting: (Long) -> Unit,
    onOpenCreateOuting: () -> Unit,
    onOpenSmartAssist: () -> Unit,
    onOpenLibraryPicker: () -> Unit,
    onChangeStage: (Long, OutingStage) -> Unit,
    onSetPrimary: (Long) -> Unit,
    onDuplicateOuting: (OutingEntity) -> Unit,
    onSaveAsTemplate: (String, String) -> Unit,
    onUpdateReminders: (OutingEntity, Long?, Long?) -> Unit,
    onShareText: () -> Unit,
    onShareImage: () -> Unit,
    onAddBatchQuick: (String) -> Unit,
    onQuickPickLibrary: (LibraryItemEntity) -> Unit,
    onTogglePackedOut: (OutingItemEntity) -> Unit,
    onToggleReturned: (OutingItemEntity) -> Unit,
    onEditItem: (OutingItemEntity) -> Unit,
    onMarkAllPacked: (Boolean) -> Unit,
    onMarkAllReturned: () -> Unit,
    onSetGroupMode: (GroupMode) -> Unit,
    onSetFilter: (ChecklistFilter) -> Unit,
    onToggleSafetyCheck: (SafetyCheckEntity) -> Unit,
    onAddSafetyCheck: (SafetyCheckPhase, String) -> Unit,
    onDeleteSafetyCheck: (SafetyCheckEntity) -> Unit
) {
    var quickInput by remember { mutableStateOf("") }
    var showOutingMenu by remember { mutableStateOf(false) }
    var showMoreMenu by remember { mutableStateOf(false) }
    var showShareDialog by remember { mutableStateOf(false) }
    var showSaveTemplateDialog by remember { mutableStateOf(false) }
    var showReminderDialog by remember { mutableStateOf(false) }
    var safetyExpanded by remember { mutableStateOf(true) }
    var newSafetyText by remember { mutableStateOf("") }

    val progress = remember(items) { OutingProgressCalculator.calculate(items) }
    val bagStats = remember(bags, items) { BagWeightCalculator.calculate(bags, items) }
    val bagMap = remember(bags) { bags.associateBy { it.id } }
    val existingNorms = remember(items) { items.map { ItemNameNormalizer.normalize(it.name) }.toSet() }

    val quickSuggestions = remember(libraryItems, existingNorms) {
        libraryItems.filter { it.normalizedName !in existingNorms }.take(12)
    }

    val autocompleteMatches = remember(quickInput, libraryItems) {
        val lastToken = quickInput.split(Regex("[,，、;；\\n]")).lastOrNull()?.trim().orEmpty()
        if (lastToken.isEmpty()) emptyList()
        else libraryItems.filter { it.name.contains(lastToken, ignoreCase = true) }.take(5)
    }

    val filteredItems = remember(items, filter) {
        when (filter) {
            ChecklistFilter.ALL -> items
            ChecklistFilter.PENDING_OUT -> items.filter { !it.packedOut }
            ChecklistFilter.PENDING_RETURN -> items.filter {
                it.packedOut && !it.isConsumable && it.returnStatus == ReturnStatus.PENDING.name
            }
            ChecklistFilter.ISSUES -> items.filter {
                runCatching { ReturnStatus.valueOf(it.returnStatus).isIssue }.getOrDefault(false)
            }
        }
    }

    val groupedSections = remember(filteredItems, groupMode, bagMap) {
        when (groupMode) {
            GroupMode.CATEGORY -> {
                filteredItems.groupBy { ItemCategory.fromNameOrDefault(it.category) }
                    .entries
                    .sortedBy { it.key.ordinal }
                    .map { (cat, list) -> Triple("cat_${cat.name}", cat.label, list) }
            }
            GroupMode.BAG -> {
                filteredItems.groupBy { it.bagId }
                    .entries
                    .sortedBy { (id, _) -> bagMap[id]?.sortOrder ?: 999 }
                    .map { (id, list) ->
                        val title = id?.let { bagMap[it]?.name } ?: "未分配包袋"
                        Triple("bag_${id ?: -1}", title, list)
                    }
            }
            GroupMode.STATUS -> {
                val buckets = listOf(
                    Triple("st_issue", "异常 / 未归还", filteredItems.filter {
                        runCatching { ReturnStatus.valueOf(it.returnStatus).isIssue }.getOrDefault(false)
                    }),
                    Triple("st_unpacked", "尚未带出", filteredItems.filter { !it.packedOut }),
                    Triple("st_pending_back", "已带出 · 待带回", filteredItems.filter {
                        it.packedOut && !it.isConsumable && it.returnStatus == ReturnStatus.PENDING.name
                    }),
                    Triple("st_returned", "已带回 / 消耗免带回", filteredItems.filter {
                        it.packedOut && (it.isConsumable || it.returnStatus == ReturnStatus.RETURNED.name || it.returnStatus == ReturnStatus.CONSUMED.name)
                    })
                )
                buckets.filter { it.third.isNotEmpty() }
            }
        }
    }

    if (selectedOuting == null) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Icon(Icons.Rounded.Inventory2, contentDescription = null, modifier = Modifier.size(56.dp), tint = MaterialTheme.colorScheme.primary)
                Text("还没有出门清单", style = MaterialTheme.typography.titleLarge)
                Text("点击下方按钮，3 秒记录本次随身或旅行物品", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Button(onClick = onOpenCreateOuting, shape = RoundedCornerShape(14.dp)) {
                    Icon(Icons.Rounded.Add, contentDescription = null)
                    Spacer(Modifier.width(6.dp))
                    Text("新建出门清单")
                }
            }
        }
        return
    }

    val currentStage = remember(selectedOuting.stage) {
        runCatching { OutingStage.valueOf(selectedOuting.stage) }.getOrDefault(OutingStage.PACKING)
    }
    val activeSafetyPhase = if (currentStage == OutingStage.PACKING) {
        SafetyCheckPhase.DEPARTURE
    } else {
        SafetyCheckPhase.LEAVE_RETURN
    }
    val phaseChecks = remember(safetyChecks, activeSafetyPhase) {
        safetyChecks.filter { it.phase == activeSafetyPhase.name }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // 1. Top Outing Switcher & Action Bar
        item(key = "hdr_topbar") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Box(modifier = Modifier.weight(1f)) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.clickable { showOutingMenu = true }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            if (selectedOuting.isPrimary) {
                                Icon(Icons.Rounded.PushPin, contentDescription = "主行程", modifier = Modifier.size(16.dp), tint = MaterialTheme.colorScheme.primary)
                            }
                            Text(
                                text = selectedOuting.title,
                                style = MaterialTheme.typography.titleMedium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f, fill = false)
                            )
                            Icon(Icons.Rounded.KeyboardArrowDown, contentDescription = "切换行程", modifier = Modifier.size(18.dp))
                        }
                    }

                    DropdownMenu(expanded = showOutingMenu, onDismissRequest = { showOutingMenu = false }) {
                        val activeOutings = outings.filter { it.stage != OutingStage.ARCHIVED.name }
                        activeOutings.forEach { o ->
                            val st = runCatching { OutingStage.valueOf(o.stage).shortLabel }.getOrDefault("")
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        "${if (o.isPrimary) "📌 " else ""}${o.title} ($st)",
                                        fontWeight = if (o.id == selectedOuting.id) FontWeight.Bold else FontWeight.Normal
                                    )
                                },
                                onClick = {
                                    showOutingMenu = false
                                    onSelectOuting(o.id)
                                }
                            )
                        }
                        HorizontalDivider()
                        DropdownMenuItem(
                            text = { Text("＋ 新建出门 / 旅行清单", color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.SemiBold) },
                            onClick = {
                                showOutingMenu = false
                                onOpenCreateOuting()
                            }
                        )
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onOpenSmartAssist) {
                        Icon(Icons.Rounded.AutoAwesome, contentDescription = "天气与AI助手", tint = MaterialTheme.colorScheme.primary)
                    }
                    IconButton(onClick = { showShareDialog = true }) {
                        Icon(Icons.Rounded.Share, contentDescription = "分享清单")
                    }
                    Box {
                        IconButton(onClick = { showMoreMenu = true }) {
                            Icon(Icons.Rounded.MoreVert, contentDescription = "更多操作")
                        }
                        DropdownMenu(expanded = showMoreMenu, onDismissRequest = { showMoreMenu = false }) {
                            if (!selectedOuting.isPrimary && currentStage != OutingStage.ARCHIVED) {
                                DropdownMenuItem(
                                    leadingIcon = { Icon(Icons.Rounded.PushPin, contentDescription = null) },
                                    text = { Text("置顶为主行程") },
                                    onClick = { showMoreMenu = false; onSetPrimary(selectedOuting.id) }
                                )
                            }
                            DropdownMenuItem(
                                leadingIcon = { Icon(Icons.Rounded.NotificationsActive, contentDescription = null) },
                                text = { Text("设置出发 / 返程定时提醒") },
                                onClick = { showMoreMenu = false; showReminderDialog = true }
                            )
                            DropdownMenuItem(
                                leadingIcon = { Icon(Icons.Rounded.BookmarkAdd, contentDescription = null) },
                                text = { Text("将本次清单另存为模板") },
                                onClick = { showMoreMenu = false; showSaveTemplateDialog = true }
                            )
                            DropdownMenuItem(
                                leadingIcon = { Icon(Icons.Rounded.ContentCopy, contentDescription = null) },
                                text = { Text("一键复刻再来一次") },
                                onClick = { showMoreMenu = false; onDuplicateOuting(selectedOuting) }
                            )
                            DropdownMenuItem(
                                leadingIcon = { Icon(Icons.Rounded.DoneAll, contentDescription = null) },
                                text = { Text("全部标为已带出") },
                                onClick = { showMoreMenu = false; onMarkAllPacked(true) }
                            )
                            DropdownMenuItem(
                                leadingIcon = { Icon(Icons.Rounded.CheckCircle, contentDescription = null) },
                                text = { Text("待带回物品一键全带回") },
                                onClick = { showMoreMenu = false; onMarkAllReturned() }
                            )
                            if (currentStage != OutingStage.ARCHIVED) {
                                HorizontalDivider()
                                DropdownMenuItem(
                                    leadingIcon = { Icon(Icons.Rounded.Archive, contentDescription = null) },
                                    text = { Text("结束并归档本次出行") },
                                    onClick = { showMoreMenu = false; onChangeStage(selectedOuting.id, OutingStage.ARCHIVED) }
                                )
                            }
                        }
                    }
                }
            }
        }

        // 2. Hero Stage & Dual Progress Telemetry Card
        item(key = "hdr_hero") {
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    val stages = listOf(OutingStage.PACKING, OutingStage.OUTING, OutingStage.RETURNING)
                    SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                        stages.forEachIndexed { idx, st ->
                            SegmentedButton(
                                selected = currentStage == st,
                                onClick = { onChangeStage(selectedOuting.id, st) },
                                shape = SegmentedButtonDefaults.itemShape(idx, stages.size)
                            ) {
                                Text(st.label, maxLines = 1, fontSize = 12.sp)
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("已带出", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text("${progress.packedOutCount}/${progress.totalCount}", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                            }
                            LinearProgressIndicator(
                                progress = { progress.packProgress },
                                modifier = Modifier.fillMaxWidth().height(7.dp).clip(RoundedCornerShape(4.dp)),
                                color = MaterialTheme.colorScheme.primary,
                                trackColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f)
                            )
                        }
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("已带回", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text("${progress.returnedCount}/${progress.returnableCount}", style = MaterialTheme.typography.labelLarge, color = CarryColors.Emerald)
                            }
                            LinearProgressIndicator(
                                progress = { progress.returnProgress },
                                modifier = Modifier.fillMaxWidth().height(7.dp).clip(RoundedCornerShape(4.dp)),
                                color = CarryColors.Emerald,
                                trackColor = CarryColors.EmeraldSoft.copy(alpha = 0.5f)
                            )
                        }
                    }

                    // Compact telemetry chips
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (selectedOuting.destination.isNotBlank()) {
                            StatPill("${selectedOuting.destination} · ${selectedOuting.days}天", MaterialTheme.colorScheme.surfaceVariant, MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        if (progress.totalPackedWeightGrams > 0) {
                            StatPill("已装 ${BagWeightCalculator.formatWeight(progress.totalPackedWeightGrams)}", MaterialTheme.colorScheme.surfaceVariant, MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        if (progress.consumableSkippedCount > 0) {
                            StatPill("消耗免带回 ${progress.consumableSkippedCount}", CarryColors.TealSoft.copy(alpha = 0.7f), CarryColors.Teal)
                        }
                        if (progress.unpackedEssentialCount > 0 && currentStage == OutingStage.PACKING) {
                            StatPill("⚠ ${progress.unpackedEssentialCount} 件必带未装", CarryColors.CrimsonSoft, CarryColors.Crimson)
                        }
                        if (progress.unresolvedIssueCount > 0) {
                            StatPill("⚠ ${progress.unresolvedIssueCount} 件遗留/异常", CarryColors.AmberSoft, CarryColors.Amber)
                        }
                        if (currentStage == OutingStage.RETURNING && progress.pendingReturnCount == 0 && progress.packedOutCount > 0) {
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = CarryColors.Emerald,
                                modifier = Modifier.clickable { onChangeStage(selectedOuting.id, OutingStage.ARCHIVED) }
                            ) {
                                Text(
                                    "✓ 全部归位 · 点此归档",
                                    color = Color.White,
                                    style = MaterialTheme.typography.labelMedium,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                )
                            }
                        }
                    }
                }
            }
        }

        // 3. Smart Quick Input + Autocomplete + High-Frequency Quick-Pick Chips
        item(key = "hdr_quick_input") {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedTextField(
                            value = quickInput,
                            onValueChange = { quickInput = it },
                            placeholder = { Text("输入物品自动入库（逗号批量加，如 伞, 耳机 x2）", fontSize = 13.sp) },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                            keyboardActions = KeyboardActions(onDone = {
                                if (quickInput.isNotBlank()) {
                                    onAddBatchQuick(quickInput)
                                    quickInput = ""
                                }
                            }),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.weight(1f)
                        )
                        Button(
                            onClick = {
                                if (quickInput.isNotBlank()) {
                                    onAddBatchQuick(quickInput)
                                    quickInput = ""
                                }
                            },
                            enabled = quickInput.isNotBlank(),
                            shape = RoundedCornerShape(14.dp),
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 14.dp)
                        ) {
                            Icon(Icons.Rounded.Add, contentDescription = "加入", modifier = Modifier.size(20.dp))
                        }
                    }

                    // Live autocomplete suggestions from personal library
                    if (autocompleteMatches.isNotEmpty()) {
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("联想:", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                            autocompleteMatches.forEach { lib ->
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = MaterialTheme.colorScheme.primaryContainer,
                                    modifier = Modifier.clickable {
                                        onQuickPickLibrary(lib)
                                        quickInput = ""
                                    }
                                ) {
                                    Text(
                                        "+ ${lib.name}",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                    )
                                }
                            }
                        }
                    }

                    // Frequently used one-tap quick-pick bar
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.primary.copy(alpha = 0.12f),
                            modifier = Modifier.clickable { onOpenLibraryPicker() }
                        ) {
                            Text(
                                "全库快选",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                            )
                        }
                        quickSuggestions.forEach { lib ->
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant,
                                modifier = Modifier.clickable { onQuickPickLibrary(lib) }
                            ) {
                                Text(
                                    "+ ${lib.name}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                )
                            }
                        }
                    }
                }
            }
        }

        // 4. Grouping & Filtering Control Bar + Bag Weight Alert Strip
        item(key = "hdr_controls") {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        GroupMode.entries.forEach { mode ->
                            FilterChip(
                                selected = groupMode == mode,
                                onClick = { onSetGroupMode(mode) },
                                label = { Text(mode.label, fontSize = 12.sp) }
                            )
                        }
                    }
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        ChecklistFilter.entries.forEach { f ->
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = if (filter == f) MaterialTheme.colorScheme.primary else Color.Transparent,
                                modifier = Modifier.clickable { onSetFilter(f) }
                            ) {
                                Text(
                                    f.label,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (filter == f) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)
                                )
                            }
                        }
                    }
                }

                if (groupMode == GroupMode.BAG && bagStats.isNotEmpty()) {
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        bagStats.forEach { stat ->
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = if (stat.isOverweight) CarryColors.CrimsonSoft else MaterialTheme.colorScheme.surface,
                                border = BorderStroke(
                                    1.dp,
                                    if (stat.isOverweight) CarryColors.Crimson else MaterialTheme.colorScheme.outlineVariant
                                )
                            ) {
                                Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
                                    Text(
                                        "${stat.bagName} (${stat.packedItemCount}/${stat.itemCount})",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = if (stat.isOverweight) CarryColors.Crimson else MaterialTheme.colorScheme.onSurface
                                    )
                                    val limitStr = if (stat.maxWeightGrams > 0) " / ${BagWeightCalculator.formatWeight(stat.maxWeightGrams)}" else ""
                                    Text(
                                        "${BagWeightCalculator.formatWeight(stat.totalWeightGrams)}$limitStr${if (stat.isOverweight) " 超重!" else ""}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (stat.isOverweight) CarryColors.Crimson else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // 5. Dual-Column Table Header
        item(key = "hdr_table_cols") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp, vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    "物品与位置（点行可编辑/标遗留/拍照）",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    "带出",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.width(50.dp),
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center
                )
                Text(
                    "带回",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = CarryColors.Emerald,
                    modifier = Modifier.width(58.dp),
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center
                )
            }
        }

        // 6. Grouped Dual-Check Table Sections
        if (groupedSections.isEmpty()) {
            item(key = "empty_items") {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surface,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(28.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text("当前筛选下没有物品", style = MaterialTheme.typography.titleMedium)
                        Text("可以在上方输入框添加，或点“全库快选”一键勾选", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        } else {
            groupedSections.forEach { (sectionKey, sectionTitle, sectionItems) ->
                item(key = "sec_$sectionKey") {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(top = 4.dp, start = 4.dp, end = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(sectionTitle, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface)
                        Text(
                            "带出 ${sectionItems.count { it.packedOut }}/${sectionItems.size}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                items(items = sectionItems, key = { "row_${sectionKey}_${it.id}" }) { item ->
                    DualCheckTableRow(
                        item = item,
                        bagName = item.bagId?.let { bagMap[it]?.name },
                        onToggleOut = { onTogglePackedOut(item) },
                        onToggleBack = { onToggleReturned(item) },
                        onRowClick = { onEditItem(item) }
                    )
                }
            }
        }

        // 7. Inline Collapsible Safety Check Card (Departure Home Safety / Return Checkout Inspection)
        item(key = "sec_safety_card") {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { safetyExpanded = !safetyExpanded },
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Rounded.Shield, contentDescription = null, tint = CarryColors.Amber, modifier = Modifier.size(20.dp))
                            Column {
                                Text(activeSafetyPhase.label, style = MaterialTheme.typography.titleSmall)
                                Text(
                                    "已确认 ${phaseChecks.count { it.checked }}/${phaseChecks.size}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Icon(
                            if (safetyExpanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                            contentDescription = null
                        )
                    }

                    if (safetyExpanded) {
                        phaseChecks.forEach { check ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable { onToggleSafetyCheck(check) }
                                    .padding(vertical = 2.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Checkbox(checked = check.checked, onCheckedChange = { onToggleSafetyCheck(check) })
                                Text(
                                    check.title,
                                    style = MaterialTheme.typography.bodyMedium,
                                    textDecoration = if (check.checked) TextDecoration.LineThrough else TextDecoration.None,
                                    color = if (check.checked) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.weight(1f)
                                )
                                IconButton(onClick = { onDeleteSafetyCheck(check) }, modifier = Modifier.size(28.dp)) {
                                    Icon(Icons.Rounded.DeleteOutline, contentDescription = "删除自查", modifier = Modifier.size(16.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            OutlinedTextField(
                                value = newSafetyText,
                                onValueChange = { newSafetyText = it },
                                placeholder = { Text("添加临时自查项（如：给花浇水、带垃圾下楼）", fontSize = 12.sp) },
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                            TextButton(
                                onClick = {
                                    if (newSafetyText.isNotBlank()) {
                                        onAddSafetyCheck(activeSafetyPhase, newSafetyText)
                                        newSafetyText = ""
                                    }
                                }
                            ) {
                                Text("添加")
                            }
                        }
                    }
                }
            }
        }

        item(key = "bottom_spacer") { Spacer(Modifier.height(72.dp)) }
    }

    // Share Dialog (Text or PNG Card)
    if (showShareDialog) {
        AlertDialog(
            onDismissRequest = { showShareDialog = false },
            title = { Text("分享「${selectedOuting.title}」") },
            text = { Text("可导出结构化纯文本/Markdown 给同行伙伴，或一键渲染成高清双列核对表长图。") },
            confirmButton = {
                Button(onClick = { showShareDialog = false; onShareImage() }) {
                    Icon(Icons.Rounded.Image, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("生成 PNG 长图")
                }
            },
            dismissButton = {
                OutlinedButton(onClick = { showShareDialog = false; onShareText() }) {
                    Text("分享纯文本")
                }
            }
        )
    }

    // Save as Template Dialog
    if (showSaveTemplateDialog) {
        var tplName by remember { mutableStateOf("${selectedOuting.title}模板") }
        var tplDesc by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showSaveTemplateDialog = false },
            title = { Text("另存为可复用模板") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = tplName, onValueChange = { tplName = it }, label = { Text("模板名称") }, singleLine = true)
                    OutlinedTextField(value = tplDesc, onValueChange = { tplDesc = it }, label = { Text("说明（可选）") }, singleLine = true)
                }
            },
            confirmButton = {
                Button(onClick = {
                    onSaveAsTemplate(tplName, tplDesc)
                    showSaveTemplateDialog = false
                }) { Text("保存模板") }
            },
            dismissButton = { TextButton(onClick = { showSaveTemplateDialog = false }) { Text("取消") } }
        )
    }

    // Quick Reminder Dialog
    if (showReminderDialog) {
        var depHours by remember { mutableIntStateOf(0) }
        var retHours by remember { mutableIntStateOf(0) }
        AlertDialog(
            onDismissRequest = { showReminderDialog = false },
            title = { Text("设置出发 / 返程定时提醒") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("出发前核对提醒", style = MaterialTheme.typography.labelLarge)
                    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(0 to "关闭", 1 to "1小时后", 3 to "3小时后", 12 to "12小时后", 24 to "明天此时").forEach { (h, l) ->
                            FilterChip(selected = depHours == h, onClick = { depHours = h }, label = { Text(l) })
                        }
                    }
                    Text("返程清点提醒", style = MaterialTheme.typography.labelLarge)
                    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(0 to "关闭", 4 to "4小时后", 8 to "8小时后", 24 to "24小时后", 48 to "48小时后").forEach { (h, l) ->
                            FilterChip(selected = retHours == h, onClick = { retHours = h }, label = { Text(l) })
                        }
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    val now = System.currentTimeMillis()
                    onUpdateReminders(
                        selectedOuting,
                        if (depHours > 0) now + depHours * 3600_000L else null,
                        if (retHours > 0) now + retHours * 3600_000L else null
                    )
                    showReminderDialog = false
                }) { Text("保存提醒") }
            },
            dismissButton = { TextButton(onClick = { showReminderDialog = false }) { Text("取消") } }
        )
    }
}

@Composable
private fun DualCheckTableRow(
    item: OutingItemEntity,
    bagName: String?,
    onToggleOut: () -> Unit,
    onToggleBack: () -> Unit,
    onRowClick: () -> Unit
) {
    val cat = ItemCategory.fromNameOrDefault(item.category)
    val returnStatus = runCatching { ReturnStatus.valueOf(item.returnStatus) }.getOrDefault(ReturnStatus.PENDING)
    val allComplete = item.packedOut && (item.isConsumable || returnStatus == ReturnStatus.RETURNED)

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(
            1.dp,
            when {
                returnStatus.isIssue && !item.issueResolved -> CarryColors.Amber
                item.isEssential && !item.packedOut -> CarryColors.Crimson.copy(alpha = 0.45f)
                else -> MaterialTheme.colorScheme.outlineVariant
            }
        ),
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onRowClick() }
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (item.photoPath != null) {
                ItemPhotoThumb(path = item.photoPath, sizeDp = 36)
                Spacer(Modifier.width(8.dp))
            } else {
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(Color(cat.accentHex))
                )
                Spacer(Modifier.width(8.dp))
            }

            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    Text(
                        text = item.name,
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = FontWeight.Medium,
                        color = if (allComplete) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
                        textDecoration = if (allComplete) TextDecoration.LineThrough else TextDecoration.None,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (item.quantity > 1) {
                        Text(
                            "×${item.quantity}",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    if (item.isEssential) {
                        MicroBadge("必带", CarryColors.CrimsonSoft, CarryColors.Crimson)
                    }
                    if (item.isValuable) {
                        MicroBadge("贵重", CarryColors.PurpleSoft, CarryColors.Purple)
                    }
                }

                val subMeta = buildList {
                    if (!bagName.isNullOrBlank()) add(bagName)
                    if (item.weightGrams > 0) add(BagWeightCalculator.formatWeight(item.weightGrams * item.quantity))
                    if (item.isConsumable) add("消耗免带回")
                    if (returnStatus.isIssue) {
                        val loc = if (item.issueLocation.isNotBlank()) ": ${item.issueLocation}" else ""
                        add("⚠ ${returnStatus.label}$loc")
                    } else if (item.note.isNotBlank()) {
                        add(item.note)
                    }
                }.joinToString(" · ")

                if (subMeta.isNotEmpty()) {
                    Text(
                        text = subMeta,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (returnStatus.isIssue && !item.issueResolved) CarryColors.Amber else MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            // Column 1: Packed Out Toggle (Large 46dp target)
            Box(
                modifier = Modifier
                    .width(50.dp)
                    .height(42.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .clickable { onToggleOut() },
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = if (item.packedOut) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
                    contentDescription = "带出勾选",
                    tint = if (item.packedOut) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                    modifier = Modifier.size(25.dp)
                )
            }

            // Column 2: Returned Back Toggle (Large 58dp target)
            Box(
                modifier = Modifier
                    .width(58.dp)
                    .height(42.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .clickable { onToggleBack() },
                contentAlignment = Alignment.Center
            ) {
                when {
                    !item.packedOut -> {
                        Text("—", color = MaterialTheme.colorScheme.outline, style = MaterialTheme.typography.bodyMedium)
                    }
                    item.isConsumable || returnStatus == ReturnStatus.CONSUMED -> {
                        Surface(shape = RoundedCornerShape(8.dp), color = CarryColors.TealSoft) {
                            Text(
                                "消耗",
                                style = MaterialTheme.typography.labelSmall,
                                color = CarryColors.Teal,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp)
                            )
                        }
                    }
                    returnStatus == ReturnStatus.RETURNED -> {
                        Surface(shape = CircleShape, color = CarryColors.Emerald) {
                            Icon(
                                Icons.Rounded.Check,
                                contentDescription = "已带回",
                                tint = Color.White,
                                modifier = Modifier.padding(4.dp).size(17.dp)
                            )
                        }
                    }
                    returnStatus.isIssue -> {
                        Icon(
                            Icons.Rounded.WarningAmber,
                            contentDescription = returnStatus.label,
                            tint = CarryColors.Amber,
                            modifier = Modifier.size(24.dp)
                        )
                    }
                    else -> {
                        Icon(
                            Icons.Rounded.RadioButtonUnchecked,
                            contentDescription = "待带回",
                            tint = CarryColors.Emerald.copy(alpha = 0.65f),
                            modifier = Modifier.size(25.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun StatPill(text: String, bg: Color, fg: Color) {
    Surface(shape = RoundedCornerShape(9.dp), color = bg) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            color = fg,
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
        )
    }
}

@Composable
private fun MicroBadge(text: String, bg: Color, fg: Color) {
    Surface(shape = RoundedCornerShape(5.dp), color = bg) {
        Text(
            text = text,
            fontSize = 10.sp,
            fontWeight = FontWeight.SemiBold,
            color = fg,
            modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
        )
    }
}
