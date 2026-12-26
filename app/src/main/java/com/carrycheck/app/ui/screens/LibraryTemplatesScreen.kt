package com.carrycheck.app.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AddCircleOutline
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.Luggage
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.carrycheck.app.data.db.BagEntity
import com.carrycheck.app.data.db.LibraryItemEntity
import com.carrycheck.app.data.db.TemplateEntity
import com.carrycheck.app.data.db.TemplateItemEntity
import com.carrycheck.app.data.model.ItemCategory
import com.carrycheck.app.data.model.OutingType
import com.carrycheck.app.domain.BagWeightCalculator
import com.carrycheck.app.domain.ItemNameNormalizer
import com.carrycheck.app.ui.components.ItemPhotoThumb
import com.carrycheck.app.ui.theme.CarryColors

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun LibraryTemplatesScreen(
    libraryItems: List<LibraryItemEntity>,
    templates: List<TemplateEntity>,
    templateItems: List<TemplateItemEntity>,
    bags: List<BagEntity>,
    hasActiveOuting: Boolean,
    onQuickAddLibraryToCurrent: (LibraryItemEntity) -> Unit,
    onSaveLibraryItem: (LibraryItemEntity) -> Unit,
    onDeleteLibraryItem: (LibraryItemEntity) -> Unit,
    onApplyTemplatesToCurrent: (List<Long>, Int) -> Unit,
    onCreateCustomTemplate: (String, String, OutingType, String) -> Unit,
    onDeleteTemplate: (TemplateEntity) -> Unit,
    onSaveBag: (BagEntity) -> Unit,
    onDeleteBag: (BagEntity) -> Unit
) {
    var subTab by remember { mutableIntStateOf(0) }
    var search by remember { mutableStateOf("") }
    var catFilter by remember { mutableStateOf<ItemCategory?>(null) }

    var editingLibraryItem by remember { mutableStateOf<LibraryItemEntity?>(null) }
    var showNewLibraryDialog by remember { mutableStateOf(false) }
    var showNewTemplateDialog by remember { mutableStateOf(false) }
    var editingBag by remember { mutableStateOf<BagEntity?>(null) }
    var showNewBagDialog by remember { mutableStateOf(false) }

    val selectedTemplates = remember { mutableStateListOf<Long>() }
    var mergeDays by remember { mutableIntStateOf(1) }

    val bagMap = remember(bags) { bags.associateBy { it.id } }
    val templateItemCountMap = remember(templateItems) { templateItems.groupBy { it.templateId } }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
            listOf("个人物品库 (${libraryItems.size})", "场景模板 (${templates.size})", "包袋容器 (${bags.size})").forEachIndexed { idx, label ->
                SegmentedButton(
                    selected = subTab == idx,
                    onClick = { subTab = idx },
                    shape = SegmentedButtonDefaults.itemShape(idx, 3)
                ) {
                    Text(label, maxLines = 1)
                }
            }
        }

        when (subTab) {
            // 1. Personal Item Library
            0 -> {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(
                        value = search,
                        onValueChange = { search = it },
                        placeholder = { Text("搜索物品库...") },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.weight(1f)
                    )
                    Button(onClick = { showNewLibraryDialog = true }, shape = RoundedCornerShape(14.dp)) {
                        Icon(Icons.Rounded.Add, contentDescription = null)
                        Spacer(Modifier.width(4.dp))
                        Text("新增")
                    }
                }

                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    FilterChip(selected = catFilter == null, onClick = { catFilter = null }, label = { Text("全部") })
                    ItemCategory.entries.forEach { cat ->
                        FilterChip(
                            selected = catFilter == cat,
                            onClick = { catFilter = if (catFilter == cat) null else cat },
                            label = { Text(cat.shortTag) }
                        )
                    }
                }

                val filtered = remember(libraryItems, search, catFilter) {
                    libraryItems.filter { item ->
                        (catFilter == null || item.category == catFilter?.name) &&
                            (search.isBlank() || item.name.contains(search.trim(), ignoreCase = true))
                    }
                }

                LazyColumn(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    contentPadding = PaddingValues(bottom = 72.dp)
                ) {
                    items(filtered, key = { "lib_${it.id}" }) { item ->
                        val cat = ItemCategory.fromNameOrDefault(item.category)
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier.fillMaxWidth().clickable { editingLibraryItem = item }
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                if (item.photoPath != null) {
                                    ItemPhotoThumb(item.photoPath, sizeDp = 40)
                                } else {
                                    Box(
                                        modifier = Modifier.size(10.dp).clip(CircleShape).background(Color(cat.accentHex))
                                    )
                                }
                                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text(item.name, style = MaterialTheme.typography.titleSmall)
                                    val meta = buildList {
                                        add(cat.label)
                                        item.defaultBagId?.let { bagMap[it]?.name }?.let { add(it) }
                                        if (item.weightGrams > 0) add(BagWeightCalculator.formatWeight(item.weightGrams))
                                        add("用过 ${item.usageCount} 次")
                                        if (item.missCount > 0) add("⚠ 曾漏 ${item.missCount} 次")
                                    }.joinToString(" · ")
                                    Text(
                                        meta,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (item.missCount > 0) CarryColors.Amber else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                if (hasActiveOuting) {
                                    IconButton(onClick = { onQuickAddLibraryToCurrent(item) }) {
                                        Icon(Icons.Rounded.AddCircleOutline, contentDescription = "加入当前行程", tint = MaterialTheme.colorScheme.primary)
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // 2. Scene Templates & Multi-Template Merge
            1 -> {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Icon(Icons.Rounded.Layers, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                                Text("多模板合并套用（已选 ${selectedTemplates.size} 个）", style = MaterialTheme.typography.titleSmall)
                            }
                            TextButton(onClick = { showNewTemplateDialog = true }) { Text("+ 新建模板") }
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text("按天数换算衣物：", style = MaterialTheme.typography.bodySmall)
                                IconButton(onClick = { if (mergeDays > 1) mergeDays-- }, modifier = Modifier.size(28.dp)) {
                                    Icon(Icons.Rounded.Remove, contentDescription = null, modifier = Modifier.size(16.dp))
                                }
                                Text("${mergeDays}天", style = MaterialTheme.typography.labelLarge)
                                IconButton(onClick = { if (mergeDays < 30) mergeDays++ }, modifier = Modifier.size(28.dp)) {
                                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                                }
                            }
                            Button(
                                onClick = {
                                    onApplyTemplatesToCurrent(selectedTemplates.toList(), mergeDays)
                                    selectedTemplates.clear()
                                },
                                enabled = selectedTemplates.isNotEmpty() && hasActiveOuting,
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Text("合并导入当前清单")
                            }
                        }
                    }
                }

                LazyColumn(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    contentPadding = PaddingValues(bottom = 72.dp)
                ) {
                    items(templates, key = { "tpl_${it.id}" }) { tpl ->
                        val checked = tpl.id in selectedTemplates
                        val tplItems = templateItemCountMap[tpl.id].orEmpty()
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(
                                1.dp,
                                if (checked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
                            ),
                            modifier = Modifier.fillMaxWidth().clickable {
                                if (checked) selectedTemplates.remove(tpl.id) else selectedTemplates.add(tpl.id)
                            }
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.Top,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Checkbox(checked = checked, onCheckedChange = {
                                    if (checked) selectedTemplates.remove(tpl.id) else selectedTemplates.add(tpl.id)
                                })
                                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Text(tpl.name, style = MaterialTheme.typography.titleSmall)
                                        Text(
                                            "${tplItems.size} 件",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                    if (tpl.description.isNotBlank()) {
                                        Text(tpl.description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                    Text(
                                        tplItems.take(8).joinToString("、") { it.itemName } + if (tplItems.size > 8) "…" else "",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                if (!tpl.isBuiltIn) {
                                    IconButton(onClick = { onDeleteTemplate(tpl) }) {
                                        Icon(Icons.Rounded.DeleteOutline, contentDescription = "删除模板", tint = MaterialTheme.colorScheme.error)
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // 3. Bags / Containers Manager
            2 -> {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("管理随身口袋、背包与行李箱限重", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Button(onClick = { showNewBagDialog = true }, shape = RoundedCornerShape(12.dp)) {
                        Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("新增包袋")
                    }
                }

                LazyColumn(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    contentPadding = PaddingValues(bottom = 72.dp)
                ) {
                    items(bags, key = { "bag_mgr_${it.id}" }) { bag ->
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier.fillMaxWidth().clickable { editingBag = bag }
                        ) {
                            Row(
                                modifier = Modifier.padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Icon(Icons.Rounded.Luggage, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(bag.name, style = MaterialTheme.typography.titleSmall)
                                    val limitText = if (bag.maxWeightGrams > 0) "限重 ${BagWeightCalculator.formatWeight(bag.maxWeightGrams)}" else "无限重"
                                    Text(
                                        "空包自重 ${BagWeightCalculator.formatWeight(bag.emptyWeightGrams)} · $limitText",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                IconButton(onClick = { onDeleteBag(bag) }) {
                                    Icon(Icons.Rounded.DeleteOutline, contentDescription = "删除包袋", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    // Create / Edit Library Item Dialog
    val libDialogTarget = editingLibraryItem ?: if (showNewLibraryDialog) {
        LibraryItemEntity(name = "", normalizedName = "")
    } else null

    if (libDialogTarget != null) {
        var name by remember(libDialogTarget.id) { mutableStateOf(libDialogTarget.name) }
        var cat by remember(libDialogTarget.id) { mutableStateOf(ItemCategory.fromNameOrDefault(libDialogTarget.category)) }
        var bagId by remember(libDialogTarget.id) { mutableStateOf(libDialogTarget.defaultBagId) }
        var weight by remember(libDialogTarget.id) { mutableStateOf(if (libDialogTarget.weightGrams > 0) libDialogTarget.weightGrams.toString() else "") }
        var isConsumable by remember(libDialogTarget.id) { mutableStateOf(libDialogTarget.isConsumable) }
        var isEssential by remember(libDialogTarget.id) { mutableStateOf(libDialogTarget.isEssential) }
        var isValuable by remember(libDialogTarget.id) { mutableStateOf(libDialogTarget.isValuable) }

        AlertDialog(
            onDismissRequest = { editingLibraryItem = null; showNewLibraryDialog = false },
            title = { Text(if (libDialogTarget.id == 0L) "新增物品库记录" else "编辑物品库") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("物品名称") }, singleLine = true)
                    OutlinedTextField(
                        value = weight,
                        onValueChange = { weight = it.filter { c -> c.isDigit() } },
                        label = { Text("单件重量 (g)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true
                    )
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        ItemCategory.entries.forEach { c ->
                            FilterChip(selected = cat == c, onClick = { cat = c }, label = { Text(c.shortTag) })
                        }
                    }
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        bags.forEach { b ->
                            FilterChip(selected = bagId == b.id, onClick = { bagId = if (bagId == b.id) null else b.id }, label = { Text(b.name) })
                        }
                    }
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        FilterChip(selected = isEssential, onClick = { isEssential = !isEssential }, label = { Text("必带") })
                        FilterChip(selected = isValuable, onClick = { isValuable = !isValuable }, label = { Text("贵重") })
                        FilterChip(selected = isConsumable, onClick = { isConsumable = !isConsumable }, label = { Text("消耗品") })
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (name.isNotBlank()) {
                            onSaveLibraryItem(
                                libDialogTarget.copy(
                                    name = name.trim(),
                                    normalizedName = ItemNameNormalizer.normalize(name),
                                    category = cat.name,
                                    defaultBagId = bagId,
                                    weightGrams = weight.toIntOrNull() ?: 0,
                                    isConsumable = isConsumable,
                                    isEssential = isEssential,
                                    isValuable = isValuable
                                )
                            )
                        }
                        editingLibraryItem = null
                        showNewLibraryDialog = false
                    }
                ) { Text("保存") }
            },
            dismissButton = {
                Row {
                    if (libDialogTarget.id != 0L) {
                        TextButton(onClick = {
                            onDeleteLibraryItem(libDialogTarget)
                            editingLibraryItem = null
                        }) { Text("删除", color = MaterialTheme.colorScheme.error) }
                    }
                    TextButton(onClick = { editingLibraryItem = null; showNewLibraryDialog = false }) { Text("取消") }
                }
            }
        )
    }

    // Create Custom Template Dialog
    if (showNewTemplateDialog) {
        var tName by remember { mutableStateOf("") }
        var tDesc by remember { mutableStateOf("") }
        var tType by remember { mutableStateOf(OutingType.DAILY) }
        var tItems by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showNewTemplateDialog = false },
            title = { Text("新建自定义场景模板") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = tName, onValueChange = { tName = it }, label = { Text("模板名称（如：游泳馆、短途探亲）") }, singleLine = true)
                    OutlinedTextField(value = tDesc, onValueChange = { tDesc = it }, label = { Text("简短说明") }, singleLine = true)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutingType.entries.forEach { ot ->
                            FilterChip(selected = tType == ot, onClick = { tType = ot }, label = { Text(ot.label) })
                        }
                    }
                    OutlinedTextField(
                        value = tItems,
                        onValueChange = { tItems = it },
                        label = { Text("物品列表（逗号或换行分隔）") },
                        placeholder = { Text("泳镜, 泳帽, 泳裤, 浴巾, 洗发水") },
                        minLines = 3
                    )
                }
            },
            confirmButton = {
                Button(onClick = {
                    onCreateCustomTemplate(tName, tDesc, tType, tItems)
                    showNewTemplateDialog = false
                }) { Text("创建") }
            },
            dismissButton = { TextButton(onClick = { showNewTemplateDialog = false }) { Text("取消") } }
        )
    }

    // Create / Edit Bag Dialog
    val bagTarget = editingBag ?: if (showNewBagDialog) BagEntity(name = "", sortOrder = bags.size) else null
    if (bagTarget != null) {
        var bName by remember(bagTarget.id) { mutableStateOf(bagTarget.name) }
        var emptyG by remember(bagTarget.id) { mutableStateOf(bagTarget.emptyWeightGrams.toString()) }
        var maxG by remember(bagTarget.id) { mutableStateOf(if (bagTarget.maxWeightGrams > 0) bagTarget.maxWeightGrams.toString() else "") }
        AlertDialog(
            onDismissRequest = { editingBag = null; showNewBagDialog = false },
            title = { Text(if (bagTarget.id == 0L) "新增包袋容器" else "编辑包袋") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = bName, onValueChange = { bName = it }, label = { Text("包袋名称") }, singleLine = true)
                    OutlinedTextField(
                        value = emptyG,
                        onValueChange = { emptyG = it.filter { c -> c.isDigit() } },
                        label = { Text("空包自重 (g)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = maxG,
                        onValueChange = { maxG = it.filter { c -> c.isDigit() } },
                        label = { Text("限重阈值 (g，0或留空表示不限)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true
                    )
                }
            },
            confirmButton = {
                Button(onClick = {
                    if (bName.isNotBlank()) {
                        onSaveBag(
                            bagTarget.copy(
                                name = bName.trim(),
                                emptyWeightGrams = emptyG.toIntOrNull() ?: 0,
                                maxWeightGrams = maxG.toIntOrNull() ?: 0
                            )
                        )
                    }
                    editingBag = null
                    showNewBagDialog = false
                }) { Text("保存") }
            },
            dismissButton = {
                OutlinedButton(onClick = { editingBag = null; showNewBagDialog = false }) { Text("取消") }
            }
        )
    }
}
