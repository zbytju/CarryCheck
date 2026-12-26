package com.carrycheck.app.ui.components

import android.graphics.Bitmap
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Cloud
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.carrycheck.app.data.db.BagEntity
import com.carrycheck.app.data.db.LibraryItemEntity
import com.carrycheck.app.data.db.OutingItemEntity
import com.carrycheck.app.data.db.TemplateEntity
import com.carrycheck.app.data.model.ItemCategory
import com.carrycheck.app.data.model.OutingType
import com.carrycheck.app.data.model.ReturnStatus
import com.carrycheck.app.domain.SuggestedPackItem
import com.carrycheck.app.service.PhotoStorageHelper
import com.carrycheck.app.ui.AiUiState
import com.carrycheck.app.ui.WeatherUiState
import com.carrycheck.app.ui.theme.CarryColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
fun ItemPhotoThumb(path: String?, sizeDp: Int = 40, modifier: Modifier = Modifier) {
    var bmp by remember(path) { mutableStateOf<Bitmap?>(null) }
    LaunchedEffect(path) {
        bmp = withContext(Dispatchers.IO) { PhotoStorageHelper.loadThumbnail(path, sizeDp * 3) }
    }
    if (bmp != null) {
        Image(
            bitmap = bmp!!.asImageBitmap(),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = modifier
                .size(sizeDp.dp)
                .clip(RoundedCornerShape(10.dp))
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun CreateOutingSheet(
    templates: List<TemplateEntity>,
    onDismiss: () -> Unit,
    onCreate: (
        title: String,
        type: OutingType,
        destination: String,
        days: Int,
        templateIds: List<Long>,
        setAsPrimary: Boolean,
        departAtMillis: Long?,
        returnAtMillis: Long?
    ) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var type by remember { mutableStateOf(OutingType.DAILY) }
    var title by remember { mutableStateOf("") }
    var destination by remember { mutableStateOf("") }
    var days by remember { mutableIntStateOf(1) }
    var setAsPrimary by remember { mutableStateOf(true) }
    var departOffsetHours by remember { mutableIntStateOf(0) }
    var returnOffsetHours by remember { mutableIntStateOf(0) }
    val selectedTemplateIds = remember { mutableStateListOf<Long>() }

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text("新建出门 / 旅行清单", style = MaterialTheme.typography.titleLarge)

            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                OutingType.entries.forEachIndexed { index, option ->
                    SegmentedButton(
                        selected = type == option,
                        onClick = {
                            type = option
                            if (option == OutingType.TRIP && days == 1) days = 3
                            if (option == OutingType.DAILY) days = 1
                        },
                        shape = SegmentedButtonDefaults.itemShape(index, OutingType.entries.size)
                    ) {
                        Text(option.label)
                    }
                }
            }

            OutlinedTextField(
                value = title,
                onValueChange = { title = it },
                label = { Text("清单名称（如：今日通勤、周末杭州游）") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            if (type == OutingType.TRIP) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = destination,
                        onValueChange = { destination = it },
                        label = { Text("目的地城市（可选）") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(4.dp)) {
                            IconButton(onClick = { if (days > 1) days-- }, modifier = Modifier.size(34.dp)) {
                                Icon(Icons.Rounded.Remove, contentDescription = "减少天数")
                            }
                            Text("${days}天", style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(horizontal = 4.dp))
                            IconButton(onClick = { if (days < 60) days++ }, modifier = Modifier.size(34.dp)) {
                                Icon(Icons.Rounded.Add, contentDescription = "增加天数")
                            }
                        }
                    }
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("套用场景模板（支持多选合并去重）", style = MaterialTheme.typography.titleSmall)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    templates.forEach { tpl ->
                        val selected = tpl.id in selectedTemplateIds
                        FilterChip(
                            selected = selected,
                            onClick = {
                                if (selected) selectedTemplateIds.remove(tpl.id) else selectedTemplateIds.add(tpl.id)
                            },
                            label = { Text(tpl.name) },
                            leadingIcon = if (selected) {
                                { Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(16.dp)) }
                            } else null
                        )
                    }
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("快捷定时提醒（可选）", style = MaterialTheme.typography.titleSmall)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf(0 to "不设出发提醒", 1 to "1小时后出发", 3 to "3小时后出发", 12 to "12小时后出发").forEach { (h, label) ->
                        FilterChip(
                            selected = departOffsetHours == h,
                            onClick = { departOffsetHours = h },
                            label = { Text(label) }
                        )
                    }
                }
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf(0 to "不设返程提醒", 4 to "4小时后清点", 8 to "8小时后清点", 24 to "24小时后清点").forEach { (h, label) ->
                        FilterChip(
                            selected = returnOffsetHours == h,
                            onClick = { returnOffsetHours = h },
                            label = { Text(label) }
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("置顶为当前主行程", style = MaterialTheme.typography.titleSmall)
                    Text("同步显示到桌面小组件、通知栏和到家 Wi-Fi 提醒", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Switch(checked = setAsPrimary, onCheckedChange = { setAsPrimary = it })
            }

            Button(
                onClick = {
                    val now = System.currentTimeMillis()
                    onCreate(
                        title,
                        type,
                        destination,
                        days,
                        selectedTemplateIds.toList(),
                        setAsPrimary,
                        if (departOffsetHours > 0) now + departOffsetHours * 3600_000L else null,
                        if (returnOffsetHours > 0) now + returnOffsetHours * 3600_000L else null
                    )
                },
                modifier = Modifier.fillMaxWidth().height(50.dp),
                shape = RoundedCornerShape(14.dp)
            ) {
                Text("创建并开始核对", style = MaterialTheme.typography.titleSmall)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun OutingItemDetailSheet(
    item: OutingItemEntity,
    bags: List<BagEntity>,
    onDismiss: () -> Unit,
    onSave: (OutingItemEntity, Boolean) -> Unit,
    onMarkIssue: (OutingItemEntity, ReturnStatus, String) -> Unit,
    onDelete: (OutingItemEntity) -> Unit,
    onSavePhotoUri: (android.net.Uri, (String) -> Unit) -> Unit
) {
    val context = LocalContext.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var name by remember(item.id) { mutableStateOf(item.name) }
    var quantity by remember(item.id) { mutableIntStateOf(item.quantity) }
    var category by remember(item.id) { mutableStateOf(ItemCategory.fromNameOrDefault(item.category)) }
    var bagId by remember(item.id) { mutableStateOf(item.bagId) }
    var weightText by remember(item.id) { mutableStateOf(if (item.weightGrams > 0) item.weightGrams.toString() else "") }
    var isConsumable by remember(item.id) { mutableStateOf(item.isConsumable) }
    var isEssential by remember(item.id) { mutableStateOf(item.isEssential) }
    var isValuable by remember(item.id) { mutableStateOf(item.isValuable) }
    var note by remember(item.id) { mutableStateOf(item.note) }
    var photoPath by remember(item.id) { mutableStateOf(item.photoPath) }
    var returnStatus by remember(item.id) {
        mutableStateOf(runCatching { ReturnStatus.valueOf(item.returnStatus) }.getOrDefault(ReturnStatus.PENDING))
    }
    var issueLocation by remember(item.id) { mutableStateOf(item.issueLocation) }
    var syncToLibrary by remember { mutableStateOf(true) }
    var pendingCameraUri by remember { mutableStateOf<android.net.Uri?>(null) }

    val galleryLauncher = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) onSavePhotoUri(uri) { saved -> photoPath = saved }
    }
    val cameraLauncher = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { ok ->
        val uri = pendingCameraUri
        if (ok && uri != null) onSavePhotoUri(uri) { saved -> photoPath = saved }
    }

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("物品详情与返程状态", style = MaterialTheme.typography.titleLarge)
                IconButton(onClick = { onDelete(item); onDismiss() }) {
                    Icon(Icons.Rounded.DeleteOutline, contentDescription = "删除物品", tint = MaterialTheme.colorScheme.error)
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("物品名称") },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                Surface(shape = RoundedCornerShape(12.dp), color = MaterialTheme.colorScheme.surfaceVariant) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(4.dp)) {
                        IconButton(onClick = { if (quantity > 1) quantity-- }, modifier = Modifier.size(32.dp)) {
                            Icon(Icons.Rounded.Remove, contentDescription = "减数量")
                        }
                        Text("×$quantity", style = MaterialTheme.typography.titleSmall)
                        IconButton(onClick = { if (quantity < 99) quantity++ }, modifier = Modifier.size(32.dp)) {
                            Icon(Icons.Rounded.Add, contentDescription = "加数量")
                        }
                    }
                }
            }

            // Return status & lost/left-behind tracking
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("带回状态 / 异常追踪", style = MaterialTheme.typography.titleSmall)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        ReturnStatus.entries.forEach { st ->
                            FilterChip(
                                selected = returnStatus == st,
                                onClick = { returnStatus = st },
                                label = { Text(st.label) }
                            )
                        }
                    }
                    if (returnStatus.isIssue) {
                        OutlinedTextField(
                            value = issueLocation,
                            onValueChange = { issueLocation = it },
                            label = { Text("遗留位置 / 借给谁 / 备注说明") },
                            placeholder = { Text("例如：落在酒店 402 床头插座 / 借给同事") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }

            // Category chips
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("分类", style = MaterialTheme.typography.titleSmall)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    ItemCategory.entries.forEach { cat ->
                        FilterChip(
                            selected = category == cat,
                            onClick = { category = cat },
                            label = { Text(cat.label) }
                        )
                    }
                }
            }

            // Bag chips
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("所在包袋 / 位置", style = MaterialTheme.typography.titleSmall)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    FilterChip(
                        selected = bagId == null,
                        onClick = { bagId = null },
                        label = { Text("未指定") }
                    )
                    bags.forEach { bag ->
                        FilterChip(
                            selected = bagId == bag.id,
                            onClick = { bagId = bag.id },
                            label = { Text(bag.name) }
                        )
                    }
                }
            }

            // Tags + Weight
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(
                    value = weightText,
                    onValueChange = { weightText = it.filter { ch -> ch.isDigit() } },
                    label = { Text("单件克重 (g)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.width(135.dp)
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.weight(1f)) {
                    FilterChip(selected = isEssential, onClick = { isEssential = !isEssential }, label = { Text("必带") })
                    FilterChip(selected = isValuable, onClick = { isValuable = !isValuable }, label = { Text("贵重") })
                    FilterChip(selected = isConsumable, onClick = { isConsumable = !isConsumable }, label = { Text("消耗品免带回") })
                }
            }

            // Photo attachment
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (photoPath != null) {
                    ItemPhotoThumb(path = photoPath, sizeDp = 56)
                }
                OutlinedButton(onClick = {
                    val (_, uri) = PhotoStorageHelper.createTempCameraUri(context)
                    pendingCameraUri = uri
                    cameraLauncher.launch(uri)
                }) {
                    Icon(Icons.Rounded.CameraAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("拍照留档")
                }
                OutlinedButton(onClick = { galleryLauncher.launch("image/*") }) {
                    Icon(Icons.Rounded.PhotoLibrary, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("相册选图")
                }
                if (photoPath != null) {
                    TextButton(onClick = { photoPath = null }) { Text("移除") }
                }
            }

            OutlinedTextField(
                value = note,
                onValueChange = { note = it },
                label = { Text("备注 / 存放夹层") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("同步修改回个人物品库（下次复用）", style = MaterialTheme.typography.bodyMedium)
                Switch(checked = syncToLibrary, onCheckedChange = { syncToLibrary = it })
            }

            Button(
                onClick = {
                    val updated = item.copy(
                        name = name.trim().ifBlank { item.name },
                        quantity = quantity,
                        category = category.name,
                        bagId = bagId,
                        weightGrams = weightText.toIntOrNull() ?: 0,
                        isConsumable = isConsumable,
                        isEssential = isEssential,
                        isValuable = isValuable,
                        note = note.trim(),
                        photoPath = photoPath,
                        returnStatus = returnStatus.name,
                        issueLocation = issueLocation.trim(),
                        issueResolved = if (returnStatus == ReturnStatus.RETURNED) true else item.issueResolved
                    )
                    if (returnStatus.isIssue) {
                        onSave(updated, syncToLibrary)
                        onMarkIssue(updated, returnStatus, issueLocation)
                    } else {
                        onSave(updated, syncToLibrary)
                    }
                    onDismiss()
                },
                modifier = Modifier.fillMaxWidth().height(50.dp),
                shape = RoundedCornerShape(14.dp)
            ) {
                Text("保存修改")
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SmartAssistSheet(
    defaultCity: String,
    defaultDays: Int,
    weatherState: WeatherUiState,
    aiState: AiUiState,
    aiConfigured: Boolean,
    onQueryWeather: (String, Int) -> Unit,
    onGenerateAi: (String) -> Unit,
    onImportSuggestions: (List<SuggestedPackItem>) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var tabIndex by remember { mutableIntStateOf(0) }
    var city by remember { mutableStateOf(defaultCity) }
    var prompt by remember { mutableStateOf("") }
    val selectedNames = remember { mutableStateListOf<String>() }

    val activeSuggestions = if (tabIndex == 0) weatherState.suggestions else aiState.suggestions
    LaunchedEffect(activeSuggestions) {
        selectedNames.clear()
        selectedNames.addAll(activeSuggestions.map { it.name })
    }

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text("智能带物助手", style = MaterialTheme.typography.titleLarge)

            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                listOf("免Key天气建议" to Icons.Rounded.Cloud, "AI一句话清单" to Icons.Rounded.AutoAwesome).forEachIndexed { idx, (label, icon) ->
                    SegmentedButton(
                        selected = tabIndex == idx,
                        onClick = { tabIndex = idx },
                        shape = SegmentedButtonDefaults.itemShape(idx, 2),
                        icon = { Icon(icon, contentDescription = null, modifier = Modifier.size(16.dp)) }
                    ) {
                        Text(label)
                    }
                }
            }

            if (tabIndex == 0) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(
                        value = city,
                        onValueChange = { city = it },
                        label = { Text("输入目的地城市（如 北京、青岛、东京）") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    Button(
                        onClick = { onQueryWeather(city, defaultDays) },
                        enabled = !weatherState.loading && city.isNotBlank()
                    ) {
                        if (weatherState.loading) CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp)
                        else Text("查询")
                    }
                }
                weatherState.error?.let {
                    Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                }
                weatherState.forecast?.let { fc ->
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            fc.summaryText,
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Medium,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                }
            } else {
                if (!aiConfigured) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.7f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(modifier = Modifier.padding(12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.WarningAmber, contentDescription = null, tint = CarryColors.Amber)
                            Text("请先在「设置 → AI 智能清单」填写你的 API Key 与模型。", style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
                OutlinedTextField(
                    value = prompt,
                    onValueChange = { prompt = it },
                    label = { Text("描述行程（如：周末去海边玩两天，住酒店带相机）") },
                    minLines = 2,
                    maxLines = 4,
                    modifier = Modifier.fillMaxWidth()
                )
                Button(
                    onClick = { onGenerateAi(prompt) },
                    enabled = !aiState.loading && prompt.isNotBlank(),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    if (aiState.loading) {
                        CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp, color = Color.White)
                        Spacer(Modifier.width(8.dp))
                        Text("正在生成建议...")
                    } else {
                        Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("AI 生成带物清单")
                    }
                }
                aiState.error?.let {
                    Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                }
            }

            if (activeSuggestions.isNotEmpty()) {
                HorizontalDivider()
                Text("勾选要加入本次清单的建议（${selectedNames.size}/${activeSuggestions.size}）", style = MaterialTheme.typography.titleSmall)
                activeSuggestions.forEach { s ->
                    val checked = s.name in selectedNames
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .clickable {
                                if (checked) selectedNames.remove(s.name) else selectedNames.add(s.name)
                            }
                            .padding(vertical = 6.dp, horizontal = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Checkbox(checked = checked, onCheckedChange = {
                            if (checked) selectedNames.remove(s.name) else selectedNames.add(s.name)
                        })
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                "${s.name}${if (s.quantity > 1) " ×${s.quantity}" else ""}",
                                style = MaterialTheme.typography.bodyLarge,
                                fontWeight = FontWeight.Medium
                            )
                            Text(
                                "${s.category.label} · ${s.reason}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
                Button(
                    onClick = {
                        val chosen = activeSuggestions.filter { it.name in selectedNames }
                        onImportSuggestions(chosen)
                        onDismiss()
                    },
                    enabled = selectedNames.isNotEmpty(),
                    modifier = Modifier.fillMaxWidth().height(48.dp),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Text("一键导入已选 ${selectedNames.size} 项")
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun LibraryPickerSheet(
    libraryItems: List<LibraryItemEntity>,
    existingNormalizedNames: Set<String>,
    onPick: (LibraryItemEntity) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var query by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf<ItemCategory?>(null) }

    val filtered = remember(libraryItems, query, selectedCategory) {
        libraryItems.filter { item ->
            val matchCat = selectedCategory == null || item.category == selectedCategory?.name
            val matchQ = query.isBlank() || item.name.contains(query.trim(), ignoreCase = true)
            matchCat && matchQ
        }
    }

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text("从个人物品库快速选物", style = MaterialTheme.typography.titleLarge)
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                label = { Text("搜索历史物品") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                FilterChip(selected = selectedCategory == null, onClick = { selectedCategory = null }, label = { Text("全部") })
                ItemCategory.entries.forEach { cat ->
                    FilterChip(
                        selected = selectedCategory == cat,
                        onClick = { selectedCategory = if (selectedCategory == cat) null else cat },
                        label = { Text(cat.shortTag) }
                    )
                }
            }
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                filtered.forEach { item ->
                    val alreadyIn = item.normalizedName in existingNormalizedNames
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = if (alreadyIn) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f) else MaterialTheme.colorScheme.surfaceVariant,
                        border = BorderStroke(
                            1.dp,
                            if (alreadyIn) MaterialTheme.colorScheme.primary.copy(alpha = 0.4f) else Color.Transparent
                        ),
                        modifier = Modifier.clickable { onPick(item) }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(7.dp)
                                    .clip(CircleShape)
                                    .background(Color(ItemCategory.fromNameOrDefault(item.category).accentHex))
                            )
                            Text(item.name, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                            Text(
                                if (alreadyIn) "+1" else "${item.usageCount}次",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (alreadyIn) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
    }
}
