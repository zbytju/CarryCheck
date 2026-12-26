package com.carrycheck.app

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.Checklist
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import com.carrycheck.app.data.db.OutingItemEntity
import com.carrycheck.app.domain.ItemNameNormalizer
import com.carrycheck.app.ui.MainViewModel
import com.carrycheck.app.ui.components.CreateOutingSheet
import com.carrycheck.app.ui.components.LibraryPickerSheet
import com.carrycheck.app.ui.components.OutingItemDetailSheet
import com.carrycheck.app.ui.components.SmartAssistSheet
import com.carrycheck.app.ui.screens.ArchiveStatsScreen
import com.carrycheck.app.ui.screens.ChecklistScreen
import com.carrycheck.app.ui.screens.LibraryTemplatesScreen
import com.carrycheck.app.ui.screens.SettingsScreen
import com.carrycheck.app.ui.theme.CarryCheckTheme

class MainActivity : ComponentActivity() {
    private val viewModel: MainViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        handleDeepLink(intent)
        setContent {
            val settings by viewModel.settings.collectAsState()
            CarryCheckTheme(themeMode = settings.themeMode) {
                CarryCheckRoot(viewModel = viewModel)
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleDeepLink(intent)
    }

    private fun handleDeepLink(intent: Intent?) {
        val outingId = intent?.getLongExtra("outing_id", -1L) ?: -1L
        val openReturn = intent?.getBooleanExtra("open_return_stage", false) ?: false
        if (outingId > 0L) {
            viewModel.selectOuting(outingId, switchToReturnStage = openReturn)
        }
    }
}

@Composable
private fun CarryCheckRoot(viewModel: MainViewModel) {
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }

    val settings by viewModel.settings.collectAsState()
    val outings by viewModel.outings.collectAsState()
    val selectedOuting by viewModel.selectedOuting.collectAsState()
    val currentItems by viewModel.currentOutingItems.collectAsState()
    val currentSafetyChecks by viewModel.currentSafetyChecks.collectAsState()
    val allOutingItems by viewModel.allOutingItems.collectAsState()
    val libraryItems by viewModel.libraryItems.collectAsState()
    val bags by viewModel.bags.collectAsState()
    val templates by viewModel.templates.collectAsState()
    val templateItems by viewModel.templateItems.collectAsState()
    val safetyPresets by viewModel.safetyPresets.collectAsState()
    val groupMode by viewModel.groupMode.collectAsState()
    val filter by viewModel.checklistFilter.collectAsState()
    val weatherState by viewModel.weatherState.collectAsState()
    val aiState by viewModel.aiState.collectAsState()

    var currentTab by remember { mutableIntStateOf(0) }
    var showCreateOutingSheet by remember { mutableStateOf(false) }
    var showSmartAssistSheet by remember { mutableStateOf(false) }
    var showLibraryPickerSheet by remember { mutableStateOf(false) }
    var editingOutingItem by remember { mutableStateOf<OutingItemEntity?>(null) }

    LaunchedEffect(Unit) {
        viewModel.snackbar.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    val exportBackupLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) viewModel.exportBackupToUri(uri)
    }

    val importBackupLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) viewModel.importBackupFromUri(uri)
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        bottomBar = {
            NavigationBar {
                val tabs = listOf(
                    Triple(0, "核对", Icons.Rounded.Checklist),
                    Triple(1, "物品库", Icons.Rounded.Inventory2),
                    Triple(2, "档案", Icons.Rounded.BarChart),
                    Triple(3, "设置", Icons.Rounded.Settings)
                )
                tabs.forEach { (idx, label, icon) ->
                    NavigationBarItem(
                        selected = currentTab == idx,
                        onClick = { currentTab = idx },
                        icon = { Icon(icon, contentDescription = label) },
                        label = { Text(label) }
                    )
                }
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            when (currentTab) {
                0 -> ChecklistScreen(
                    outings = outings,
                    selectedOuting = selectedOuting,
                    items = currentItems,
                    safetyChecks = currentSafetyChecks,
                    libraryItems = libraryItems,
                    bags = bags,
                    groupMode = groupMode,
                    filter = filter,
                    onSelectOuting = { viewModel.selectOuting(it) },
                    onOpenCreateOuting = { showCreateOutingSheet = true },
                    onOpenSmartAssist = { showSmartAssistSheet = true },
                    onOpenLibraryPicker = { showLibraryPickerSheet = true },
                    onChangeStage = { id, st -> viewModel.setOutingStage(id, st) },
                    onSetPrimary = { viewModel.setPrimaryOuting(it) },
                    onDuplicateOuting = { viewModel.duplicateOuting(it) },
                    onSaveAsTemplate = { name, desc -> viewModel.saveCurrentAsTemplate(name, desc) },
                    onUpdateReminders = { o, dep, ret -> viewModel.updateOutingReminders(o, dep, ret) },
                    onShareText = {
                        viewModel.buildShareTextIntent()?.let { intent ->
                            context.startActivity(Intent.createChooser(intent, "分享点物清单"))
                        }
                    },
                    onShareImage = {
                        viewModel.renderShareCardIntent { intent ->
                            context.startActivity(Intent.createChooser(intent, "分享核对表长图"))
                        }
                    },
                    onAddBatchQuick = { viewModel.addBatchQuickItems(it) },
                    onQuickPickLibrary = { viewModel.quickAddFromLibrary(it) },
                    onTogglePackedOut = { viewModel.togglePackedOut(it) },
                    onToggleReturned = { viewModel.toggleReturned(it) },
                    onEditItem = { editingOutingItem = it },
                    onMarkAllPacked = { viewModel.markAllPackedOut(it) },
                    onMarkAllReturned = { viewModel.markAllReturned() },
                    onSetGroupMode = { viewModel.setGroupMode(it) },
                    onSetFilter = { viewModel.setChecklistFilter(it) },
                    onToggleSafetyCheck = { viewModel.toggleSafetyCheck(it) },
                    onAddSafetyCheck = { ph, title -> viewModel.addSafetyCheck(ph, title) },
                    onDeleteSafetyCheck = { viewModel.deleteSafetyCheck(it) }
                )

                1 -> LibraryTemplatesScreen(
                    libraryItems = libraryItems,
                    templates = templates,
                    templateItems = templateItems,
                    bags = bags,
                    hasActiveOuting = selectedOuting != null,
                    onQuickAddLibraryToCurrent = { viewModel.quickAddFromLibrary(it) },
                    onSaveLibraryItem = { viewModel.saveLibraryItem(it) },
                    onDeleteLibraryItem = { viewModel.deleteLibraryItem(it) },
                    onApplyTemplatesToCurrent = { ids, days ->
                        viewModel.applyTemplatesToCurrent(ids, days)
                        currentTab = 0
                    },
                    onCreateCustomTemplate = { n, d, t, raw -> viewModel.createCustomTemplate(n, d, t, raw) },
                    onDeleteTemplate = { viewModel.deleteTemplate(it) },
                    onSaveBag = { viewModel.saveBag(it) },
                    onDeleteBag = { viewModel.deleteBag(it) }
                )

                2 -> ArchiveStatsScreen(
                    outings = outings,
                    allOutingItems = allOutingItems,
                    libraryItems = libraryItems,
                    onOpenOuting = { id ->
                        viewModel.selectOuting(id)
                        currentTab = 0
                    },
                    onCreateOuting = { showCreateOutingSheet = true },
                    onSetPrimary = { viewModel.setPrimaryOuting(it) },
                    onDuplicateOuting = {
                        viewModel.duplicateOuting(it)
                        currentTab = 0
                    },
                    onDeleteOuting = { viewModel.deleteOuting(it) },
                    onResolveIssue = { viewModel.resolveItemIssue(it) }
                )

                3 -> SettingsScreen(
                    settings = settings,
                    aiState = aiState,
                    safetyPresets = safetyPresets,
                    onSetThemeMode = { viewModel.setThemeMode(it) },
                    onSetOngoingNotif = { viewModel.setOngoingNotification(it) },
                    onSaveHomeWifi = { en, ssid, fb -> viewModel.saveHomeWifiConfig(en, ssid, fb) },
                    onDetectCurrentWifi = { viewModel.detectCurrentWifiSsid() },
                    onHasLocationPermission = { viewModel.hasLocationPermission() },
                    onTestHomeNotif = { viewModel.triggerTestHomeNotification() },
                    onSaveAiConfig = { u, k, m -> viewModel.saveAiConfig(u, k, m) },
                    onTestAiConnection = { u, k, m -> viewModel.testAiConnection(u, k, m) },
                    onAddSafetyPreset = { ph, title -> viewModel.addSafetyPreset(ph, title) },
                    onDeleteSafetyPreset = { viewModel.deleteSafetyPreset(it) },
                    onExportJson = { exportBackupLauncher.launch("carrycheck-backup.json") },
                    onImportJson = { importBackupLauncher.launch(arrayOf("application/json", "text/plain", "*/*")) }
                )
            }
        }
    }

    if (showCreateOutingSheet) {
        CreateOutingSheet(
            templates = templates,
            onDismiss = { showCreateOutingSheet = false },
            onCreate = { title, type, dest, days, tplIds, primary, dep, ret ->
                viewModel.createOuting(title, type, dest, days, tplIds, primary, dep, ret)
                showCreateOutingSheet = false
                currentTab = 0
            }
        )
    }

    if (showSmartAssistSheet) {
        SmartAssistSheet(
            defaultCity = selectedOuting?.destination?.ifBlank { settings.lastWeatherCity } ?: settings.lastWeatherCity,
            defaultDays = selectedOuting?.days ?: 1,
            weatherState = weatherState,
            aiState = aiState,
            aiConfigured = settings.aiApiKey.isNotBlank(),
            onQueryWeather = { city, days -> viewModel.queryWeather(city, days) },
            onGenerateAi = { prompt -> viewModel.generateAiChecklist(prompt) },
            onImportSuggestions = { viewModel.addSuggestedItemsToCurrent(it) },
            onDismiss = { showSmartAssistSheet = false }
        )
    }

    if (showLibraryPickerSheet) {
        val existingNorms = remember(currentItems) { currentItems.map { ItemNameNormalizer.normalize(it.name) }.toSet() }
        LibraryPickerSheet(
            libraryItems = libraryItems,
            existingNormalizedNames = existingNorms,
            onPick = { viewModel.quickAddFromLibrary(it) },
            onDismiss = { showLibraryPickerSheet = false }
        )
    }

    editingOutingItem?.let { item ->
        OutingItemDetailSheet(
            item = item,
            bags = bags,
            onDismiss = { editingOutingItem = null },
            onSave = { updated, syncLib -> viewModel.updateOutingItem(updated, syncLib) },
            onMarkIssue = { target, st, loc -> viewModel.markItemIssue(target, st, loc) },
            onDelete = { viewModel.deleteOutingItem(it) },
            onSavePhotoUri = { uri, cb -> viewModel.savePhotoFromUri(uri, cb) }
        )
    }
}
