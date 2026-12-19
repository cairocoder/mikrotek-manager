package com.cairocoder.mikrotekmanager

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.Devices
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.cairocoder.mikrotekmanager.ui.BlockedScreen
import com.cairocoder.mikrotekmanager.ui.ConnectionBadge
import com.cairocoder.mikrotekmanager.ui.DeviceDetailSheet
import com.cairocoder.mikrotekmanager.ui.DevicesScreen
import com.cairocoder.mikrotekmanager.ui.MainViewModel
import com.cairocoder.mikrotekmanager.ui.MikrotekTheme
import com.cairocoder.mikrotekmanager.ui.PendingScreen
import com.cairocoder.mikrotekmanager.ui.SettingsScreen

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            MikrotekTheme {
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                    MikrotekApp()
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MikrotekApp(vm: MainViewModel = viewModel()) {
    val state by vm.uiState.collectAsState()
    var currentTab by remember { mutableIntStateOf(0) }
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(state.snackbarMessage) {
        val msg = state.snackbarMessage
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            vm.consumeSnackbar()
        }
    }

    val pendingCount = state.pendingDevices.size

    state.selectedDevice?.let { device ->
        DeviceDetailSheet(
            device = device,
            onDismiss = { vm.selectDevice(null) },
            onRename = { vm.renameDevice(device, it) },
            onSetSpeedLimit = { vm.setSpeedLimit(device, it) },
            onResetCounters = { vm.resetCounters(device) },
            onBlock = { vm.rejectDevice(device) }
        )
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                title = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = "Mikrotek Manager",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(Modifier.width(8.dp))
                        ConnectionBadge(route = state.activeRoute)
                    }
                },
                actions = {
                    if (state.isLoading || state.isActionRunning) {
                        CircularProgressIndicator(
                            modifier = Modifier
                                .padding(end = 12.dp)
                                .size(22.dp),
                            strokeWidth = 2.dp
                        )
                    } else {
                        IconButton(onClick = { vm.refresh() }) {
                            Icon(Icons.Default.Refresh, contentDescription = "تحديث")
                        }
                    }
                }
            )
        },
        bottomBar = {
            NavigationBar {
                NavigationBarItem(
                    selected = currentTab == 0,
                    onClick = { currentTab = 0 },
                    label = { Text("الطلبات") },
                    icon = {
                        BadgedBox(
                            badge = {
                                if (pendingCount > 0) {
                                    Badge { Text(pendingCount.toString()) }
                                }
                            }
                        ) {
                            Icon(Icons.Default.NotificationsActive, contentDescription = "الطلبات")
                        }
                    }
                )
                NavigationBarItem(
                    selected = currentTab == 1,
                    onClick = { currentTab = 1 },
                    label = { Text("الأجهزة") },
                    icon = { Icon(Icons.Default.Devices, contentDescription = "الأجهزة") }
                )
                NavigationBarItem(
                    selected = currentTab == 2,
                    onClick = { currentTab = 2 },
                    label = { Text("المرفوضة") },
                    icon = { Icon(Icons.Default.Block, contentDescription = "المرفوضة") }
                )
                NavigationBarItem(
                    selected = currentTab == 3,
                    onClick = { currentTab = 3 },
                    label = { Text("الإعدادات") },
                    icon = { Icon(Icons.Default.Settings, contentDescription = "الإعدادات") }
                )
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            when (currentTab) {
                0 -> PendingScreen(
                    state = state,
                    onApprove = { vm.approveDevice(it) },
                    onReject = { vm.rejectDevice(it) },
                    onRefresh = { vm.refresh() }
                )
                1 -> DevicesScreen(
                    state = state,
                    onSearchChange = { vm.setSearchQuery(it) },
                    onSortChange = { vm.setSortOption(it) },
                    onDeviceClick = { vm.selectDevice(it.ip) },
                    onRefresh = { vm.refresh() }
                )
                2 -> BlockedScreen(
                    state = state,
                    onUnblockAndApprove = { vm.approveDevice(it) },
                    onRefresh = { vm.refresh() }
                )
                3 -> SettingsScreen(
                    state = state,
                    onSaveSettings = { vm.updateSettings(it) },
                    onTestConnection = { vm.testConnection() },
                    onToggleDefaultBlock = { vm.toggleDefaultBlock(it) }
                )
            }
        }
    }
}
