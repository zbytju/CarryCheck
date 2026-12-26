package com.carrycheck.app.ui

import android.app.Application
import android.content.Intent
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.carrycheck.app.CarryCheckApp
import com.carrycheck.app.data.db.BagEntity
import com.carrycheck.app.data.db.LibraryItemEntity
import com.carrycheck.app.data.db.OutingEntity
import com.carrycheck.app.data.db.OutingItemEntity
import com.carrycheck.app.data.db.SafetyCheckEntity
import com.carrycheck.app.data.db.SafetyPresetEntity
import com.carrycheck.app.data.db.TemplateEntity
import com.carrycheck.app.data.db.TemplateItemEntity
import com.carrycheck.app.data.model.GroupMode
import com.carrycheck.app.data.model.ItemCategory
import com.carrycheck.app.data.model.OutingStage
import com.carrycheck.app.data.model.OutingType
import com.carrycheck.app.data.model.ReturnStatus
import com.carrycheck.app.data.model.SafetyCheckPhase
import com.carrycheck.app.data.model.ThemeMode
import com.carrycheck.app.data.prefs.AppSettings
import com.carrycheck.app.domain.ChecklistTextExporter
import com.carrycheck.app.domain.SuggestedPackItem
import com.carrycheck.app.domain.WeatherAdviceEngine
import com.carrycheck.app.domain.WeatherForecastSummary
import com.carrycheck.app.service.NotificationHelper
import com.carrycheck.app.service.PhotoStorageHelper
import com.carrycheck.app.service.ShareCardRenderer
import com.carrycheck.app.widget.CarryCheckWidgetProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

enum class ChecklistFilter(val label: String) {
    ALL("全部"),
    PENDING_OUT("待带出"),
    PENDING_RETURN("待带回"),
    ISSUES("异常/遗留")
}

data class WeatherUiState(
    val loading: Boolean = false,
    val forecast: WeatherForecastSummary? = null,
    val suggestions: List<SuggestedPackItem> = emptyList(),
    val error: String? = null
)

data class AiUiState(
    val loading: Boolean = false,
    val testing: Boolean = false,
    val testMessage: String? = null,
    val suggestions: List<SuggestedPackItem> = emptyList(),
    val error: String? = null
)

@OptIn(ExperimentalCoroutinesApi::class)
class MainViewModel(application: Application) : AndroidViewModel(application) {
    private val app = application as CarryCheckApp
    private val repo = app.repository
    private val settingsStore = app.settingsStore

    val settings: StateFlow<AppSettings> = settingsStore.settingsFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, AppSettings())

    val outings: StateFlow<List<OutingEntity>> = repo.outingsFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val allOutingItems: StateFlow<List<OutingItemEntity>> = repo.allOutingItemsFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val libraryItems: StateFlow<List<LibraryItemEntity>> = repo.libraryItemsFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val bags: StateFlow<List<BagEntity>> = repo.bagsFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val templates: StateFlow<List<TemplateEntity>> = repo.templatesFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val templateItems: StateFlow<List<TemplateItemEntity>> = repo.templateItemsFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val safetyPresets: StateFlow<List<SafetyPresetEntity>> = repo.safetyPresetsFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    private val _selectedOutingId = MutableStateFlow<Long?>(null)
    val selectedOuting: StateFlow<OutingEntity?> = combine(outings, _selectedOutingId) { list, selId ->
        list.firstOrNull { it.id == selId }
            ?: list.firstOrNull { it.isPrimary && it.stage != OutingStage.ARCHIVED.name }
            ?: list.firstOrNull { it.stage != OutingStage.ARCHIVED.name }
            ?: list.firstOrNull()
    }.stateIn(viewModelScope, SharingStarted.Eagerly, null)

    val currentOutingItems: StateFlow<List<OutingItemEntity>> = selectedOuting
        .flatMapLatest { outing ->
            if (outing == null) flowOf(emptyList()) else repo.observeOutingItems(outing.id)
        }
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val currentSafetyChecks: StateFlow<List<SafetyCheckEntity>> = selectedOuting
        .flatMapLatest { outing ->
            if (outing == null) flowOf(emptyList()) else repo.observeSafetyChecks(outing.id)
        }
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    private val _groupMode = MutableStateFlow(GroupMode.CATEGORY)
    val groupMode: StateFlow<GroupMode> = _groupMode.asStateFlow()

    private val _checklistFilter = MutableStateFlow(ChecklistFilter.ALL)
    val checklistFilter: StateFlow<ChecklistFilter> = _checklistFilter.asStateFlow()

    private val _weatherState = MutableStateFlow(WeatherUiState())
    val weatherState: StateFlow<WeatherUiState> = _weatherState.asStateFlow()

    private val _aiState = MutableStateFlow(AiUiState())
    val aiState: StateFlow<AiUiState> = _aiState.asStateFlow()

    private val _snackbar = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val snackbar = _snackbar.asSharedFlow()

    init {
        viewModelScope.launch {
            repo.ensureInitialized()
            syncExternalSurfaces()
        }
    }

    fun selectOuting(outingId: Long, switchToReturnStage: Boolean = false) {
        _selectedOutingId.value = outingId
        if (switchToReturnStage) {
            viewModelScope.launch {
                val target = repo.getOutingById(outingId)
                if (target != null && target.stage == OutingStage.OUTING.name) {
                    repo.updateOutingStage(outingId, OutingStage.RETURNING)
                    syncExternalSurfaces()
                }
            }
        }
    }

    fun setGroupMode(mode: GroupMode) {
        _groupMode.value = mode
    }

    fun setChecklistFilter(filter: ChecklistFilter) {
        _checklistFilter.value = filter
    }

    fun createOuting(
        title: String,
        type: OutingType,
        destination: String,
        days: Int,
        templateIds: List<Long>,
        setAsPrimary: Boolean,
        departAtMillis: Long?,
        returnAtMillis: Long?,
        note: String = ""
    ) {
        viewModelScope.launch {
            val id = repo.createOuting(
                title = title,
                type = type,
                destination = destination,
                days = days,
                templateIds = templateIds,
                setAsPrimary = setAsPrimary,
                departAtMillis = departAtMillis,
                returnAtMillis = returnAtMillis,
                note = note
            )
            _selectedOutingId.value = id
            val savedTitle = title.ifBlank { if (type == OutingType.TRIP) "新旅行出行" else "新日常出门" }
            NotificationHelper.scheduleOutingReminder(app, id, savedTitle, false, departAtMillis)
            NotificationHelper.scheduleOutingReminder(app, id, savedTitle, true, returnAtMillis)
            syncExternalSurfaces()
            toast("已创建行程「$savedTitle」")
        }
    }

    fun applyTemplatesToCurrent(templateIds: List<Long>, daysOverride: Int? = null) {
        val outing = selectedOuting.value ?: return
        if (templateIds.isEmpty()) return
        viewModelScope.launch {
            repo.applyTemplatesToOuting(outing.id, templateIds, daysOverride ?: outing.days)
            syncExternalSurfaces()
            toast("已合并套用 ${templateIds.size} 个模板到当前清单")
        }
    }

    fun addBatchQuickItems(rawInput: String) {
        val outing = selectedOuting.value ?: return
        if (rawInput.isBlank()) return
        viewModelScope.launch {
            val count = repo.addBatchQuickItems(outing.id, rawInput)
            if (count > 0) {
                syncExternalSurfaces()
                toast("已加入 $count 项物品，并自动记入物品库")
            }
        }
    }

    fun quickAddFromLibrary(item: LibraryItemEntity) {
        val outing = selectedOuting.value ?: return
        viewModelScope.launch {
            val addedNew = repo.addFromLibraryItem(outing.id, item)
            syncExternalSurfaces()
            toast(if (addedNew) "已加入「${item.name}」" else "「${item.name}」数量 +1")
        }
    }

    fun addSuggestedItemsToCurrent(items: List<SuggestedPackItem>) {
        val outing = selectedOuting.value ?: return
        if (items.isEmpty()) return
        viewModelScope.launch {
            val added = repo.addSuggestedItems(outing.id, items)
            syncExternalSurfaces()
            toast("已导入 $added 项新推荐物品")
        }
    }

    fun togglePackedOut(item: OutingItemEntity) {
        viewModelScope.launch {
            repo.togglePackedOut(item)
            syncExternalSurfaces()
        }
    }

    fun toggleReturned(item: OutingItemEntity) {
        viewModelScope.launch {
            repo.toggleReturned(item)
            syncExternalSurfaces()
        }
    }

    fun markItemIssue(item: OutingItemEntity, status: ReturnStatus, locationNote: String) {
        viewModelScope.launch {
            repo.markItemIssue(item, status, locationNote)
            syncExternalSurfaces()
            toast("已标记「${item.name}」为${status.label}")
        }
    }

    fun resolveItemIssue(item: OutingItemEntity) {
        viewModelScope.launch {
            repo.resolveItemIssue(item, markAsReturned = true)
            syncExternalSurfaces()
            toast("已确认「${item.name}」找回/归还")
        }
    }

    fun updateOutingItem(item: OutingItemEntity, syncToLibrary: Boolean) {
        viewModelScope.launch {
            repo.updateOutingItemDetails(item, syncToLibrary)
            syncExternalSurfaces()
            toast("已保存物品信息")
        }
    }

    fun deleteOutingItem(item: OutingItemEntity) {
        viewModelScope.launch {
            repo.deleteOutingItem(item)
            syncExternalSurfaces()
            toast("已移除「${item.name}」")
        }
    }

    fun markAllPackedOut(packed: Boolean) {
        val outing = selectedOuting.value ?: return
        viewModelScope.launch {
            repo.markAllPackedOut(outing.id, packed)
            syncExternalSurfaces()
            toast(if (packed) "已全部勾选带出" else "已重置全部带出状态")
        }
    }

    fun markAllReturned() {
        val outing = selectedOuting.value ?: return
        viewModelScope.launch {
            repo.markAllReturned(outing.id)
            syncExternalSurfaces()
            toast("已将全部待带回物品标为带回")
        }
    }

    fun setOutingStage(outingId: Long, stage: OutingStage) {
        viewModelScope.launch {
            repo.updateOutingStage(outingId, stage)
            syncExternalSurfaces()
            val msg = when (stage) {
                OutingStage.PACKING -> "已切回准备出发"
                OutingStage.OUTING -> "出发顺利！已开启外出状态"
                OutingStage.RETURNING -> "已进入返程清点模式，逐项核对带回吧"
                OutingStage.ARCHIVED -> "本次出行已归档入库"
            }
            toast(msg)
        }
    }

    fun setPrimaryOuting(outingId: Long) {
        viewModelScope.launch {
            repo.setPrimaryOuting(outingId)
            _selectedOutingId.value = outingId
            syncExternalSurfaces()
            toast("已设为当前主行程（同步至桌面小组件与到家提醒）")
        }
    }

    fun updateOutingReminders(outing: OutingEntity, departAt: Long?, returnAt: Long?) {
        viewModelScope.launch {
            repo.updateOutingMetadata(outing.copy(departAtMillis = departAt, returnAtMillis = returnAt))
            NotificationHelper.scheduleOutingReminder(app, outing.id, outing.title, false, departAt)
            NotificationHelper.scheduleOutingReminder(app, outing.id, outing.title, true, returnAt)
            toast("已更新定时提醒")
        }
    }

    fun duplicateOuting(outing: OutingEntity) {
        viewModelScope.launch {
            val newId = repo.duplicateOuting(outing)
            _selectedOutingId.value = newId
            syncExternalSurfaces()
            toast("已一键复刻「${outing.title}」")
        }
    }

    fun deleteOuting(outing: OutingEntity) {
        viewModelScope.launch {
            NotificationHelper.scheduleOutingReminder(app, outing.id, outing.title, false, null)
            NotificationHelper.scheduleOutingReminder(app, outing.id, outing.title, true, null)
            repo.deleteOuting(outing)
            syncExternalSurfaces()
            toast("已删除行程「${outing.title}」")
        }
    }

    fun saveCurrentAsTemplate(templateName: String, description: String) {
        val outing = selectedOuting.value ?: return
        viewModelScope.launch {
            repo.saveOutingAsTemplate(outing, templateName, description)
            toast("已另存为模板「${templateName.ifBlank { outing.title }}」")
        }
    }

    // --- Safety Checks ---
    fun toggleSafetyCheck(check: SafetyCheckEntity) {
        viewModelScope.launch { repo.toggleSafetyCheck(check) }
    }

    fun addSafetyCheck(phase: SafetyCheckPhase, title: String) {
        val outing = selectedOuting.value ?: return
        viewModelScope.launch { repo.addSafetyCheck(outing.id, phase, title) }
    }

    fun deleteSafetyCheck(check: SafetyCheckEntity) {
        viewModelScope.launch { repo.deleteSafetyCheck(check) }
    }

    // --- Library, Bags, Templates, Presets ---
    fun saveLibraryItem(item: LibraryItemEntity) {
        viewModelScope.launch {
            repo.saveLibraryItem(item)
            toast("物品库已保存「${item.name}」")
        }
    }

    fun deleteLibraryItem(item: LibraryItemEntity) {
        viewModelScope.launch {
            repo.deleteLibraryItem(item)
            toast("已从物品库删除「${item.name}」")
        }
    }

    fun saveBag(bag: BagEntity) {
        viewModelScope.launch {
            repo.saveBag(bag)
            toast("已保存包袋「${bag.name}」")
        }
    }

    fun deleteBag(bag: BagEntity) {
        viewModelScope.launch {
            repo.deleteBag(bag)
            toast("已删除包袋「${bag.name}」")
        }
    }

    fun createCustomTemplate(name: String, desc: String, type: OutingType, rawItems: String) {
        val names = rawItems.split(Regex("[,，、;；\\n]+")).map { it.trim() }.filter { it.isNotEmpty() }
        if (name.isBlank() || names.isEmpty()) {
            toast("请填写模板名称和至少 1 件物品")
            return
        }
        viewModelScope.launch {
            repo.createCustomTemplate(name, desc, type, names)
            toast("已创建自定义模板「$name」")
        }
    }

    fun deleteTemplate(template: TemplateEntity) {
        viewModelScope.launch {
            repo.deleteTemplate(template)
            toast("已删除模板「${template.name}」")
        }
    }

    fun addSafetyPreset(phase: SafetyCheckPhase, title: String) {
        viewModelScope.launch {
            repo.addSafetyPreset(phase, title)
            toast("已新增默认自查项")
        }
    }

    fun deleteSafetyPreset(preset: SafetyPresetEntity) {
        viewModelScope.launch { repo.deleteSafetyPreset(preset) }
    }

    // --- Weather & AI ---
    fun queryWeather(city: String, days: Int) {
        viewModelScope.launch {
            _weatherState.value = WeatherUiState(loading = true)
            settingsStore.setLastWeatherCity(city)
            val res = app.weatherService.fetchForecast(city, days)
            res.onSuccess { forecast ->
                val suggestions = WeatherAdviceEngine.recommend(forecast)
                _weatherState.value = WeatherUiState(
                    loading = false,
                    forecast = forecast,
                    suggestions = suggestions
                )
            }.onFailure { err ->
                _weatherState.value = WeatherUiState(
                    loading = false,
                    error = err.message ?: "查询天气失败"
                )
            }
        }
    }

    fun testAiConnection(baseUrl: String, apiKey: String, model: String) {
        viewModelScope.launch {
            _aiState.value = _aiState.value.copy(testing = true, testMessage = null, error = null)
            settingsStore.setAiConfig(baseUrl, apiKey, model)
            val res = app.aiService.testConnection(baseUrl, apiKey, model)
            res.onSuccess { msg ->
                _aiState.value = _aiState.value.copy(testing = false, testMessage = msg)
            }.onFailure { err ->
                _aiState.value = _aiState.value.copy(testing = false, testMessage = "失败：${err.message}")
            }
        }
    }

    fun generateAiChecklist(prompt: String) {
        val outing = selectedOuting.value
        val curSettings = settings.value
        val existingNames = currentOutingItems.value.map { it.name }
        viewModelScope.launch {
            _aiState.value = _aiState.value.copy(loading = true, error = null, suggestions = emptyList())
            val res = app.aiService.generateChecklist(
                baseUrl = curSettings.aiBaseUrl,
                apiKey = curSettings.aiApiKey,
                model = curSettings.aiModel,
                prompt = prompt,
                days = outing?.days ?: 1,
                existingNames = existingNames
            )
            res.onSuccess { list ->
                _aiState.value = _aiState.value.copy(loading = false, suggestions = list)
            }.onFailure { err ->
                _aiState.value = _aiState.value.copy(loading = false, error = err.message ?: "生成失败")
            }
        }
    }

    // --- Settings, Wi-Fi, Photo, Backup, Share ---
    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch { settingsStore.setThemeMode(mode) }
    }

    fun setOngoingNotification(enabled: Boolean) {
        viewModelScope.launch {
            settingsStore.setOngoingNotificationEnabled(enabled)
            syncExternalSurfaces()
        }
    }

    fun saveHomeWifiConfig(enabled: Boolean, ssid: String, fallbackAnyWifi: Boolean) {
        viewModelScope.launch {
            settingsStore.setHomeWifiConfig(enabled, ssid, fallbackAnyWifi)
            toast(if (enabled) "已保存家用 Wi-Fi 归家提醒设置" else "已关闭到家 Wi-Fi 自动提醒")
        }
    }

    fun detectCurrentWifiSsid(): String? = app.homeWifiMonitor.readCurrentWifiSsid()
    fun hasLocationPermission(): Boolean = app.homeWifiMonitor.hasLocationPermission()

    fun triggerTestHomeNotification() {
        val outing = selectedOuting.value
        NotificationHelper.showReminderNotification(
            context = app,
            outingId = outing?.id ?: 1L,
            title = "归家清点测试提醒",
            body = "连上家用 Wi-Fi 后就会收到这样一条通知，点击即可进入「${outing?.title ?: "当前行程"}」核对带回。",
            isHomeWifi = true
        )
        toast("已发送测试通知")
    }

    fun saveAiConfig(baseUrl: String, apiKey: String, model: String) {
        viewModelScope.launch {
            settingsStore.setAiConfig(baseUrl, apiKey, model)
            toast("AI 配置已保存")
        }
    }

    fun savePhotoFromUri(uri: Uri, onSaved: (String) -> Unit) {
        viewModelScope.launch {
            val path = withContext(Dispatchers.IO) {
                PhotoStorageHelper.saveResizedPhotoFromUri(app, uri)
            }
            if (path != null) {
                onSaved(path)
            } else {
                toast("照片保存失败，请重试")
            }
        }
    }

    fun exportBackupToUri(uri: Uri) {
        viewModelScope.launch {
            runCatching {
                val content = repo.exportBackupJson()
                withContext(Dispatchers.IO) {
                    app.contentResolver.openOutputStream(uri)?.use { os ->
                        os.write(content.toByteArray(Charsets.UTF_8))
                    } ?: error("无法写入目标文件")
                }
            }.onSuccess {
                toast("全量 JSON 备份已导出")
            }.onFailure {
                toast("导出失败：${it.message}")
            }
        }
    }

    fun importBackupFromUri(uri: Uri) {
        viewModelScope.launch {
            runCatching {
                val raw = withContext(Dispatchers.IO) {
                    app.contentResolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }
                        ?: error("无法读取文件")
                }
                repo.importBackupJson(raw).getOrThrow()
            }.onSuccess { payload ->
                syncExternalSurfaces()
                toast("已恢复 ${payload.outings.size} 条行程、${payload.libraryItems.size} 件物品库")
            }.onFailure {
                toast("导入失败：${it.message}")
            }
        }
    }

    fun buildShareTextIntent(): Intent? {
        val outing = selectedOuting.value ?: return null
        val text = ChecklistTextExporter.buildShareText(
            outing = outing,
            items = currentOutingItems.value,
            bags = bags.value,
            safetyChecks = currentSafetyChecks.value
        )
        return Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, "点物清单 · ${outing.title}")
            putExtra(Intent.EXTRA_TEXT, text)
        }
    }

    fun renderShareCardIntent(onReady: (Intent) -> Unit) {
        val outing = selectedOuting.value ?: return
        val items = currentOutingItems.value
        val curBags = bags.value
        val checks = currentSafetyChecks.value
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    ShareCardRenderer.renderChecklistPngUri(app, outing, items, curBags, checks)
                }
            }
            result.onSuccess { uri ->
                val intent = Intent(Intent.ACTION_SEND).apply {
                    type = "image/png"
                    putExtra(Intent.EXTRA_STREAM, uri)
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
                onReady(intent)
            }.onFailure {
                toast("生成长图失败：${it.message}")
            }
        }
    }

    private suspend fun syncExternalSurfaces() {
        val primary = repo.getPrimaryActiveOuting()
        val items = primary?.let { repo.getOutingItems(it.id) }.orEmpty()
        NotificationHelper.syncOngoingNotification(
            context = app,
            enabled = settingsStore.current().ongoingNotificationEnabled,
            outing = primary,
            items = items
        )
        CarryCheckWidgetProvider.requestRefresh(app)
    }

    private fun toast(msg: String) {
        _snackbar.tryEmit(msg)
    }
}
