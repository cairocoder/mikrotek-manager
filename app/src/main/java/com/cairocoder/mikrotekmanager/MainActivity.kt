package com.cairocoder.mikrotekmanager

import android.Manifest
import android.app.Activity
import android.content.pm.PackageManager
import android.graphics.BitmapFactory
import android.os.Build
import android.os.Bundle
import android.provider.OpenableColumns
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.Devices
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.HourglassTop
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.cairocoder.mikrotekmanager.notifications.NewDeviceMonitorWorker
import com.cairocoder.mikrotekmanager.notifications.NewDeviceNotifier
import com.cairocoder.mikrotekmanager.ui.ActivityTimelineSheet
import com.cairocoder.mikrotekmanager.ui.AnalyticsScreen
import com.cairocoder.mikrotekmanager.ui.CategoryManagerSheet
import com.cairocoder.mikrotekmanager.ui.SplashOverlay
import com.cairocoder.mikrotekmanager.ui.BlockedScreen
import com.cairocoder.mikrotekmanager.ui.ConnectionBadge
import com.cairocoder.mikrotekmanager.ui.DeviceDetailSheet
import com.cairocoder.mikrotekmanager.ui.DevicesScreen
import com.cairocoder.mikrotekmanager.ui.MainViewModel
import com.cairocoder.mikrotekmanager.ui.MikroGuardDuotoneIcon
import com.cairocoder.mikrotekmanager.ui.MikroGuardIcon
import com.cairocoder.mikrotekmanager.ui.MikroGuardPullToRefreshBox
import com.cairocoder.mikrotekmanager.ui.WarmGold
import com.cairocoder.mikrotekmanager.ui.WarmGoldSoft
import com.cairocoder.mikrotekmanager.ui.MikrotekTheme
import com.cairocoder.mikrotekmanager.ui.PendingScreen
import com.cairocoder.mikrotekmanager.ui.QrImportDialog
import com.cairocoder.mikrotekmanager.ui.QrShareDialog
import com.cairocoder.mikrotekmanager.ui.RoseRed
import com.cairocoder.mikrotekmanager.ui.SettingsScreen
import com.cairocoder.mikrotekmanager.ui.SetupWizardScreen
import com.cairocoder.mikrotekmanager.ui.SkyBlue
import com.cairocoder.mikrotekmanager.ui.VpnLogDialog
import com.cairocoder.mikrotekmanager.ui.VpnStatusBar
import com.cairocoder.mikrotekmanager.util.AppStrings
import com.cairocoder.mikrotekmanager.util.LocalAppStrings
import com.cairocoder.mikrotekmanager.util.QrCodeManager

class MainActivity : ComponentActivity() {
    private val viewModel: MainViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        NewDeviceNotifier.ensureChannel(this)
        NewDeviceMonitorWorker.schedule(this, true)

        setContent {
            MikrotekTheme {
                MikrotekApp(viewModel)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun MikrotekApp(vm: MainViewModel) {
    val state by vm.uiState.collectAsState()
    val strings = remember(state.language) { AppStrings.forLanguage(state.language) }
    val layoutDirection = if (strings.isArabic) LayoutDirection.Rtl else LayoutDirection.Ltr
    val snackbarHostState = remember { SnackbarHostState() }
    val context = LocalContext.current

    var selectedTab by remember { mutableIntStateOf(0) }
    var showSplash by remember { mutableStateOf(true) }
    var showCategoryManager by remember { mutableStateOf(false) }
    var showActivityTimeline by remember { mutableStateOf(false) }
    var showVpnLogs by remember { mutableStateOf(false) }
    var showQrShare by remember { mutableStateOf(false) }
    var showQrImport by remember { mutableStateOf(false) }
    var dismissedUpdateTag by remember { mutableStateOf<String?>(null) }

    val notifPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { /* optional */ }

    LaunchedEffect(Unit) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
            if (!granted) notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    val vpnPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        vm.onVpnPermissionResult(result.resultCode == Activity.RESULT_OK)
    }

    LaunchedEffect(state.pendingVpnPermissionIntent) {
        val intent = state.pendingVpnPermissionIntent ?: return@LaunchedEffect
        vm.consumeVpnPermissionIntent()
        vpnPermissionLauncher.launch(intent)
    }

    val ovpnPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            runCatching {
                val fileName = context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
                    val nameIdx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (cursor.moveToFirst() && nameIdx >= 0) cursor.getString(nameIdx) else null
                } ?: "imported.ovpn"
                val content = context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }.orEmpty()
                if (content.isNotBlank()) {
                    vm.importOvpnProfile(fileName, content, state.vpnConfig.username, state.vpnConfig.password)
                }
            }
        }
    }

    val qrImagePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.openInputStream(uri)?.use { stream ->
                    val bmp = BitmapFactory.decodeStream(stream)
                    val decoded = bmp?.let { QrCodeManager.decodeQrFromBitmap(it) }
                    vm.importQrConfig(decoded.orEmpty())
                }
            }
        }
    }

    LaunchedEffect(state.snackbarMessage) {
        val msg = state.snackbarMessage ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(msg)
        vm.consumeSnackbar()
    }

    CompositionLocalProvider(
        LocalAppStrings provides strings,
        LocalLayoutDirection provides layoutDirection
    ) {
        if (state.showSetupWizard) {
            SetupWizardScreen(
                state = state,
                onSelectLanguage = vm::setLanguage,
                onSaveSettings = { vm.updateSettings(it, triggerRefresh = false) },
                onTestConnection = vm::testConnection,
                onToggleDefaultBlock = vm::toggleDefaultBlock,
                onRunAutoVpnSetup = vm::runAutoVpnSetup,
                onFinish = vm::completeSetupWizard
            )
            return@CompositionLocalProvider
        }

        Box(modifier = Modifier.fillMaxSize()) {
        Scaffold(
            topBar = {
                TopAppBar(
                    title = {
                        Column {
                            Text(strings.appTitle, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleLarge)
                            state.routerInfo?.let { info ->
                                Text(
                                    text = "${info.identity} • ${info.version}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    },
                    actions = {
                        ConnectionBadge(status = state.routerBadgeStatus)
                        IconButton(onClick = { showActivityTimeline = true }) {
                            MikroGuardDuotoneIcon(
                                icon = MikroGuardIcon.ActivityLog,
                                active = showActivityTimeline,
                                size = 22.dp,
                                contentDescription = if (strings.isArabic) "سجل النشاط" else "Activity"
                            )
                        }
                        IconButton(onClick = { vm.refresh(silent = false) }) {
                            if (state.isLoading) {
                                CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                            } else {
                                Icon(Icons.Default.Refresh, contentDescription = strings.refresh)
                            }
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background)
                )
            },
            bottomBar = {
                NavigationBar(
                    containerColor = MaterialTheme.colorScheme.surface,
                    tonalElevation = 2.dp
                ) {
                    NavigationBarItem(
                        selected = selectedTab == 0,
                        onClick = { selectedTab = 0 },
                        icon = {
                            BadgedBox(badge = {
                                if (state.pendingDevices.isNotEmpty()) {
                                    Badge(containerColor = WarmGold, contentColor = Color.White) {
                                        Text(state.pendingDevices.size.toString())
                                    }
                                }
                            }) {
                                MikroGuardDuotoneIcon(MikroGuardIcon.Home, active = selectedTab == 0, size = 24.dp)
                            }
                        },
                        label = { Text(if (strings.isArabic) "الرئيسية" else "Home", maxLines = 1, overflow = TextOverflow.Ellipsis) }
                    )
                    NavigationBarItem(
                        selected = selectedTab == 1,
                        onClick = { selectedTab = 1 },
                        icon = { MikroGuardDuotoneIcon(MikroGuardIcon.Devices, active = selectedTab == 1, size = 24.dp) },
                        label = { Text(strings.tabDevices, maxLines = 1, overflow = TextOverflow.Ellipsis) }
                    )
                    NavigationBarItem(
                        selected = selectedTab == 2,
                        onClick = { selectedTab = 2 },
                        icon = { MikroGuardDuotoneIcon(MikroGuardIcon.Insights, active = selectedTab == 2, size = 24.dp) },
                        label = { Text(strings.tabAnalytics, maxLines = 1, overflow = TextOverflow.Ellipsis) }
                    )
                    NavigationBarItem(
                        selected = selectedTab == 3,
                        onClick = { selectedTab = 3 },
                        icon = { MikroGuardDuotoneIcon(MikroGuardIcon.PauseWifi, active = selectedTab == 3, size = 24.dp) },
                        label = { Text(strings.tabBlocked, maxLines = 1, overflow = TextOverflow.Ellipsis) }
                    )
                    NavigationBarItem(
                        selected = selectedTab == 4,
                        onClick = { selectedTab = 4 },
                        icon = { MikroGuardDuotoneIcon(MikroGuardIcon.Settings, active = selectedTab == 4, size = 24.dp) },
                        label = { Text(strings.tabSettings, maxLines = 1, overflow = TextOverflow.Ellipsis) }
                    )
                }
            },
            snackbarHost = { SnackbarHost(snackbarHostState) }
        ) { innerPadding ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                val update = state.availableUpdate
                if (update != null && dismissedUpdateTag != update.tagName) {
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 4.dp),
                        shape = RoundedCornerShape(14.dp),
                        color = SkyBlue.copy(alpha = 0.16f)
                    ) {
                        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.weight(1f)) {
                                    Icon(Icons.Default.SystemUpdate, contentDescription = null, tint = SkyBlue, modifier = Modifier.size(18.dp))
                                    Text(
                                        text = "${strings.updateAvailableBanner}: ${update.tagName}",
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.Bold,
                                        color = SkyBlue
                                    )
                                }
                                if (state.otaDownloadProgress == null) {
                                    Row {
                                        Button(
                                            onClick = { vm.startOtaUpdate() },
                                            colors = ButtonDefaults.buttonColors(containerColor = SkyBlue, contentColor = Color.White)
                                        ) {
                                            Text(strings.updateNow, style = MaterialTheme.typography.labelSmall)
                                        }
                                        TextButton(onClick = { dismissedUpdateTag = update.tagName }) {
                                            Text(strings.close, style = MaterialTheme.typography.labelSmall)
                                        }
                                    }
                                }
                            }
                            state.otaDownloadProgress?.let { progress ->
                                LinearProgressIndicator(
                                    progress = { progress },
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        }
                    }
                }

                VpnStatusBar(
                    vpnConfig = state.vpnConfig,
                    vpnState = state.vpnState,
                    assignedIp = state.vpnAssignedIp,
                    onToggleVpn = vm::toggleVpn,
                    onOpenLogs = { showVpnLogs = true },
                    onOpenVpnSettings = { selectedTab = 4 }
                )

                state.errorMessage?.let { err ->
                    Surface(
                        color = RoseRed.copy(alpha = 0.14f),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 4.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(err, style = MaterialTheme.typography.bodySmall, color = RoseRed, modifier = Modifier.weight(1f))
                            TextButton(onClick = { vm.refresh(silent = false) }) { Text(strings.retry, color = RoseRed) }
                        }
                    }
                }

                Box(modifier = Modifier.weight(1f)) {
                    when (selectedTab) {
                        0 -> MikroGuardPullToRefreshBox(
                            isRefreshing = state.isPullRefreshing,
                            onRefresh = { vm.pullToRefresh() }
                        ) {
                            PendingScreen(
                                state = state,
                                onApprove = vm::approveDevice,
                                onReject = vm::rejectDevice,
                                onSwitchTab = { selectedTab = it },
                                onOpenCategoryManager = { showCategoryManager = true },
                                onPauseCategory = { cat, pause -> vm.pauseCategoryDevices(cat, pause) },
                                onApplyCategory = vm::applyCategoryToAllDevices,
                                onToggleVpn = vm::toggleVpn,
                                onSelectDevice = { vm.selectDevice(it.ip) },
                                onSmartScan = vm::scanDeviceModels,
                                onCheckType = vm::checkDeviceType,
                                onToggleHomeWideAdultBlock = vm::setHomeWideAdultBlock
                            )
                        }
                        1 -> MikroGuardPullToRefreshBox(
                            isRefreshing = state.isPullRefreshing,
                            onRefresh = { vm.pullToRefresh() }
                        ) {
                            DevicesScreen(
                                state = state,
                                onSearchChange = vm::setSearchQuery,
                                onSelectDevice = { vm.selectDevice(it.ip) },
                                onSelectCategoryFilter = vm::selectDeviceCategoryFilter,
                                onOpenCategoryManager = { showCategoryManager = true },
                                onQuickPauseDevice = { dev -> vm.pauseDevice(dev, "1h") },
                                onQuickResumeDevice = vm::resumeDevice,
                                onScanModels = vm::scanDeviceModels,
                                onAutoNameDevices = vm::autoNameDiscoveredDevices,
                                onCheckType = vm::checkDeviceType
                            )
                        }
                        2 -> MikroGuardPullToRefreshBox(
                            isRefreshing = state.isPullRefreshing,
                            onRefresh = { vm.pullToRefresh(includeAnalyticsSync = true) }
                        ) {
                            AnalyticsScreen(
                                state = state,
                                onSelectDateRange = { from, to -> vm.setAnalyticsDateRange(from, to) },
                                onSelectPreset = vm::selectAnalyticsPreset,
                                onSelectSort = vm::setAnalyticsSort,
                                onSelectCategoryFilter = vm::selectAnalyticsCategoryFilter,
                                onSearchChange = vm::setAnalyticsSearchQuery,
                                onSyncRouter = { vm.syncRouterAnalytics(silent = false) },
                                onEnableRouterCollector = vm::enableRouterUsageCollector,
                                onExportCsvFile = { vm.exportAnalyticsCsvFile(context) },
                                onToggleTrafficFlow = vm::toggleTrafficFlow,
                                onRefreshDeepAnalytics = { vm.refreshDeepAnalytics(silent = true) },
                                onOpenDeepDrillDown = vm::openDeepDrillDown,
                                onDrillIntoCategory = vm::drillIntoCategory,
                                onDrillIntoApp = vm::drillIntoApp,
                                onDrillBack = vm::drillBack,
                                onCloseDeepDrillDown = vm::closeDeepDrillDown,
                                onRetryDeepDrillDown = vm::retryDeepDrillDown
                            )
                        }
                        3 -> MikroGuardPullToRefreshBox(
                            isRefreshing = state.isPullRefreshing,
                            onRefresh = { vm.pullToRefresh() }
                        ) {
                            BlockedScreen(
                                state = state,
                                onUnblock = vm::approveDevice,
                                onSelectDevice = { vm.selectDevice(it.ip) },
                                onCheckType = vm::checkDeviceType
                            )
                        }
                        else -> MikroGuardPullToRefreshBox(
                            isRefreshing = state.isPullRefreshing,
                            onRefresh = { vm.pullToRefresh() }
                        ) {
                            SettingsScreen(
                                state = state,
                                onSelectLanguage = vm::setLanguage,
                                onToggleNotifications = vm::setNewDeviceNotificationsEnabled,
                                onSaveSettings = { vm.updateSettings(it, triggerRefresh = true) },
                                onTestConnection = vm::testConnection,
                                onToggleDefaultBlock = vm::toggleDefaultBlock,
                                onRunAutoVpnSetup = vm::runAutoVpnSetup,
                                onSaveManualVpn = vm::saveManualVpnConfig,
                                onPickOvpnFile = { ovpnPicker.launch(arrayOf("*/*")) },
                                onUpdateVpnCredentials = vm::updateVpnCredentials,
                                onToggleVpnAutoConnect = vm::setVpnAutoConnect,
                                onToggleVpn = vm::toggleVpn,
                                onClearVpn = vm::clearVpnConfig,
                                onOpenVpnLogs = { showVpnLogs = true },
                                onOpenSetupWizard = vm::openSetupWizard,
                                onOpenQrShare = { showQrShare = true },
                                onOpenQrImport = { showQrImport = true },
                                onCheckUpdates = { vm.checkForUpdates(silent = false) },
                                onRefreshHealth = vm::refreshRouterHealth,
                                onPingRouter = vm::pingRouter,
                                onRebootRouter = vm::rebootRouter,
                                onOpenTimeline = { showActivityTimeline = true }
                            )
                        }
                    }
                }
            }
        }

        state.selectedDevice?.let { device ->
            DeviceDetailSheet(
                device = device,
                onDismiss = { vm.selectDevice(null) },
                onRename = { newName -> vm.renameDevice(device, newName) },
                onChangeDeviceType = { type -> vm.setDeviceType(device, type) },
                onSetDataQuota = { preset -> vm.setDataQuota(device, preset.bytes) },
                onResetQuota = { vm.resetDataQuota(device) },
                onPauseDevice = { dur -> vm.pauseDevice(device, dur) },
                onResumeDevice = { vm.resumeDevice(device) },
                onSetBedtime = { start, end -> vm.setBedtimeSchedule(device, start, end) },
                onRemoveBedtime = { vm.removeBedtimeSchedule(device) },
                onBlock = {
                    vm.selectDevice(null)
                    vm.rejectDevice(device)
                },
                isActionRunning = state.isActionRunning,
                isLookingUpOui = state.isLookingUpOui,
                onToggleAppBlock = { appId, block -> vm.toggleAppBlock(device, appId, block) },
                onToggleCategoryBlock = { catId, block -> vm.toggleCategoryBlock(device, catId, block) },
                onLookupOnline = { vm.lookupDeviceOnline(device) },
                categories = state.categories,
                onAssignCategory = { catId -> vm.assignDeviceCategory(device, catId) },
                onToggleSafeDns = { enabled -> vm.setDeviceSafeDns(device, enabled) },
                onAddBlockedWebsite = { dom -> vm.setDeviceCustomWebsiteBlock(device, dom, true) },
                onRemoveBlockedWebsite = { dom -> vm.setDeviceCustomWebsiteBlock(device, dom, false) },
                onApprovePending = {
                    vm.selectDevice(null)
                    vm.approveDevice(device)
                },
                onRejectPending = {
                    vm.selectDevice(null)
                    vm.rejectDevice(device)
                },
                onScanModel = vm::scanDeviceModels,
                homeWideSafeDnsEnabled = state.homeWideSafeDnsEnabled,
                isScanningModels = state.isScanningModels,
                onCheckType = { vm.checkDeviceType(device) },
                isCheckingType = device.macAddress.uppercase() in state.checkingDeviceMacs
            )
        }

        if (showCategoryManager) {
            CategoryManagerSheet(
                categories = state.categories,
                devices = state.devices,
                isBusy = state.isActionRunning,
                onCreateCategory = vm::createCategory,
                onUpdateCategory = vm::updateCategory,
                onDeleteCategory = vm::deleteCategory,
                onApplyToAllDevices = vm::applyCategoryToAllDevices,
                onPauseCategory = { cat, pause -> vm.pauseCategoryDevices(cat, pause) },
                onDismiss = { showCategoryManager = false }
            )
        }

        if (showActivityTimeline) {
            ActivityTimelineSheet(
                entries = state.activityLog,
                onClear = vm::clearActivityLog,
                onDismiss = { showActivityTimeline = false }
            )
        }

        if (showVpnLogs) {
            VpnLogDialog(
                vpnState = state.vpnState,
                sessions = state.vpnSessions,
                onClear = vm::clearVpnLogs,
                onDismiss = { showVpnLogs = false }
            )
        }

        if (showQrShare) {
            QrShareDialog(
                settings = state.settings,
                vpnConfig = state.vpnConfig,
                onDismiss = { showQrShare = false }
            )
        }

        if (showQrImport) {
            QrImportDialog(
                onPickQrImage = { qrImagePicker.launch(arrayOf("image/*")) },
                onImportCode = vm::importQrConfig,
                onDismiss = { showQrImport = false }
            )
        }

        SplashOverlay(
            visible = showSplash,
            onFinished = { showSplash = false }
        )
        } // end root Box
    }
}
