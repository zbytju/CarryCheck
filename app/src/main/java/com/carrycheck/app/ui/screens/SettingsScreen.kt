package com.carrycheck.app.ui.screens

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Backup
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.carrycheck.app.BuildConfig
import com.carrycheck.app.data.db.SafetyPresetEntity
import com.carrycheck.app.data.model.SafetyCheckPhase
import com.carrycheck.app.data.model.ThemeMode
import com.carrycheck.app.data.prefs.AppSettings
import com.carrycheck.app.ui.AiUiState

@Composable
fun SettingsScreen(
    settings: AppSettings,
    aiState: AiUiState,
    safetyPresets: List<SafetyPresetEntity>,
    onSetThemeMode: (ThemeMode) -> Unit,
    onSetOngoingNotif: (Boolean) -> Unit,
    onSaveHomeWifi: (Boolean, String, Boolean) -> Unit,
    onDetectCurrentWifi: () -> String?,
    onHasLocationPermission: () -> Boolean,
    onTestHomeNotif: () -> Unit,
    onSaveAiConfig: (String, String, String) -> Unit,
    onTestAiConnection: (String, String, String) -> Unit,
    onAddSafetyPreset: (SafetyCheckPhase, String) -> Unit,
    onDeleteSafetyPreset: (SafetyPresetEntity) -> Unit,
    onExportJson: () -> Unit,
    onImportJson: () -> Unit
) {
    var wifiEnabled by remember(settings.homeWifiReminderEnabled) { mutableStateOf(settings.homeWifiReminderEnabled) }
    var wifiSsid by remember(settings.homeWifiSsid) { mutableStateOf(settings.homeWifiSsid) }
    var fallbackAnyWifi by remember(settings.fallbackAnyWifiWhenNoLocation) { mutableStateOf(settings.fallbackAnyWifiWhenNoLocation) }
    var wifiHint by remember { mutableStateOf<String?>(null) }

    var aiBaseUrl by remember(settings.aiBaseUrl) { mutableStateOf(settings.aiBaseUrl) }
    var aiApiKey by remember(settings.aiApiKey) { mutableStateOf(settings.aiApiKey) }
    var aiModel by remember(settings.aiModel) { mutableStateOf(settings.aiModel) }
    var showApiKey by remember { mutableStateOf(false) }

    var presetPhase by remember { mutableStateOf(SafetyCheckPhase.DEPARTURE) }
    var newPresetTitle by remember { mutableStateOf("") }

    val notifPermLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) onSetOngoingNotif(true)
    }
    val locationPermLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) {
            val ssid = onDetectCurrentWifi()
            if (ssid != null) {
                wifiSsid = ssid
                wifiHint = "已读取当前 Wi-Fi：$ssid"
            } else {
                wifiHint = "未检测到已连 Wi-Fi（请确保已开启系统定位开关并连上 Wi-Fi）"
            }
        } else {
            wifiHint = "未授予定位权限，已自动退化为“连上任意 Wi-Fi / 定时提醒”模式"
        }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item(key = "set_hdr") {
            Column {
                Text("设置与扩展能力", style = MaterialTheme.typography.headlineSmall)
                Text("纯本地隐私优先，联网与权限完全按需开启", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }

        // 1. Appearance
        item(key = "set_theme") {
            SettingsCard(title = "外观主题", icon = Icons.Rounded.Palette) {
                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    ThemeMode.entries.forEachIndexed { idx, mode ->
                        SegmentedButton(
                            selected = settings.themeMode == mode,
                            onClick = { onSetThemeMode(mode) },
                            shape = SegmentedButtonDefaults.itemShape(idx, ThemeMode.entries.size)
                        ) {
                            Text(mode.label)
                        }
                    }
                }
            }
        }

        // 2. Notifications & Ongoing Status
        item(key = "set_notif") {
            SettingsCard(title = "外出状态通知与桌面小组件", icon = Icons.Rounded.NotificationsActive) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("外出期间通知栏常驻进度", style = MaterialTheme.typography.titleSmall)
                        Text("在「正在外出 / 返程清点」阶段显示已带出与待带回数量，可一键切返程", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Switch(
                        checked = settings.ongoingNotificationEnabled,
                        onCheckedChange = { checked ->
                            if (checked && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                notifPermLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                            }
                            onSetOngoingNotif(checked)
                        }
                    )
                }
                Text(
                    "提示：在手机桌面长按空白处 → 添加小组件 → 搜索「点物」，即可直接在桌面勾选带出/带回。",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        // 3. Home Wi-Fi Arrival Reminder
        item(key = "set_wifi") {
            SettingsCard(title = "到家 Wi-Fi 自动提醒返程清点", icon = Icons.Rounded.Wifi) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("启用到家自动提醒", style = MaterialTheme.typography.titleSmall)
                        Text("零 GPS 耗电；外出中连上家用 Wi-Fi 自动弹出清点通知（30分钟冷却防打扰）", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Switch(checked = wifiEnabled, onCheckedChange = {
                        wifiEnabled = it
                        onSaveHomeWifi(it, wifiSsid, fallbackAnyWifi)
                    })
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(
                        value = wifiSsid,
                        onValueChange = { wifiSsid = it },
                        label = { Text("家用 Wi-Fi 名称 (SSID)") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedButton(onClick = {
                        if (onHasLocationPermission()) {
                            val ssid = onDetectCurrentWifi()
                            if (ssid != null) {
                                wifiSsid = ssid
                                wifiHint = "已读取当前 Wi-Fi：$ssid"
                            } else {
                                wifiHint = "未读取到 SSID，请确认已连上 Wi-Fi 且开启定位服务"
                            }
                        } else {
                            locationPermLauncher.launch(Manifest.permission.ACCESS_FINE_LOCATION)
                        }
                    }) {
                        Text("读取当前")
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("无定位权限时退化为“连上任意 Wi-Fi 提醒”", style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                    Switch(checked = fallbackAnyWifi, onCheckedChange = { fallbackAnyWifi = it })
                }

                wifiHint?.let {
                    Text(it, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = { onSaveHomeWifi(wifiEnabled, wifiSsid, fallbackAnyWifi) }) {
                        Text("保存 Wi-Fi 设置")
                    }
                    OutlinedButton(onClick = {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                            notifPermLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                        }
                        onTestHomeNotif()
                    }) {
                        Text("发送测试通知")
                    }
                }
            }
        }

        // 4. BYOK AI Config
        item(key = "set_ai") {
            SettingsCard(title = "AI 智能清单配置（BYOK 可选）", icon = Icons.Rounded.AutoAwesome) {
                Text("仅在你主动点击「AI 生成清单」时调用，密钥仅保存在本机。", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    FilterChip(
                        selected = aiBaseUrl.contains("deepseek", ignoreCase = true),
                        onClick = {
                            aiBaseUrl = "https://api.deepseek.com/v1"
                            aiModel = "deepseek-chat"
                        },
                        label = { Text("DeepSeek") }
                    )
                    FilterChip(
                        selected = aiBaseUrl.contains("openai.com", ignoreCase = true),
                        onClick = {
                            aiBaseUrl = "https://api.openai.com/v1"
                            aiModel = "gpt-4o-mini"
                        },
                        label = { Text("OpenAI") }
                    )
                }
                OutlinedTextField(
                    value = aiBaseUrl,
                    onValueChange = { aiBaseUrl = it },
                    label = { Text("API Base URL") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = aiApiKey,
                    onValueChange = { aiApiKey = it },
                    label = { Text("API Key") },
                    singleLine = true,
                    visualTransformation = if (showApiKey) VisualTransformation.None else PasswordVisualTransformation(),
                    trailingIcon = {
                        TextButton(onClick = { showApiKey = !showApiKey }) {
                            Text(if (showApiKey) "隐藏" else "显示")
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = aiModel,
                    onValueChange = { aiModel = it },
                    label = { Text("模型名称（如 deepseek-chat / gpt-4o-mini）") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                aiState.testMessage?.let {
                    Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = { onSaveAiConfig(aiBaseUrl, aiApiKey, aiModel) }) {
                        Text("保存配置")
                    }
                    OutlinedButton(
                        onClick = { onTestAiConnection(aiBaseUrl, aiApiKey, aiModel) },
                        enabled = !aiState.testing
                    ) {
                        if (aiState.testing) {
                            CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp)
                            Spacer(Modifier.width(6.dp))
                        }
                        Text("测试连接")
                    }
                }
            }
        }

        // 5. Default Safety Check Presets
        item(key = "set_safety_presets") {
            SettingsCard(title = "默认安检 / 退房自查项", icon = Icons.Rounded.Shield) {
                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    SafetyCheckPhase.entries.forEachIndexed { idx, ph ->
                        SegmentedButton(
                            selected = presetPhase == ph,
                            onClick = { presetPhase = ph },
                            shape = SegmentedButtonDefaults.itemShape(idx, SafetyCheckPhase.entries.size)
                        ) {
                            Text(if (ph == SafetyCheckPhase.DEPARTURE) "出门前安检" else "返程/退房自查")
                        }
                    }
                }
                val currentPresets = safetyPresets.filter { it.phase == presetPhase.name }
                currentPresets.forEach { preset ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("• ${preset.title}", style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                        IconButton(onClick = { onDeleteSafetyPreset(preset) }, modifier = Modifier.size(30.dp)) {
                            Icon(Icons.Rounded.DeleteOutline, contentDescription = "删除预设", modifier = Modifier.size(16.dp))
                        }
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(
                        value = newPresetTitle,
                        onValueChange = { newPresetTitle = it },
                        placeholder = { Text("新增默认自查项...") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    TextButton(onClick = {
                        if (newPresetTitle.isNotBlank()) {
                            onAddSafetyPreset(presetPhase, newPresetTitle)
                            newPresetTitle = ""
                        }
                    }) { Text("添加") }
                }
            }
        }

        // 6. Backup & Restore
        item(key = "set_backup") {
            SettingsCard(title = "本地数据备份与迁移", icon = Icons.Rounded.Backup) {
                Text("将全部行程、个人物品库、场景模板、包袋与自查预设打包为 JSON 文件，换机或重装一键还原。", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    Button(onClick = onExportJson, modifier = Modifier.weight(1f), shape = RoundedCornerShape(12.dp)) {
                        Icon(Icons.Rounded.Backup, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("导出 JSON")
                    }
                    OutlinedButton(onClick = onImportJson, modifier = Modifier.weight(1f), shape = RoundedCornerShape(12.dp)) {
                        Icon(Icons.Rounded.Restore, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("导入恢复")
                    }
                }
            }
        }

        // 7. About
        item(key = "set_about") {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("点物 · CarryCheck v${BuildConfig.VERSION_NAME}", style = MaterialTheme.typography.titleSmall)
                    Text(
                        "纯本地数据存储，无强制登录、无后台广告。天气建议通过 Open-Meteo 实时查询，AI 仅在你主动触发时使用自填 API Key。",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        item(key = "set_bottom") { Spacer(Modifier.height(72.dp)) }
    }
}

@Composable
private fun SettingsCard(
    title: String,
    icon: ImageVector,
    content: @Composable () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
                Text(title, style = MaterialTheme.typography.titleMedium)
            }
            content()
        }
    }
}
