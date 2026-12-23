package com.example

import android.Manifest
import android.os.Build
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Bolt
import androidx.compose.material.icons.outlined.Dashboard
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material.icons.outlined.Route
import androidx.compose.material.icons.outlined.ViewInAr
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Dashboard
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Route
import androidx.compose.material.icons.rounded.ViewInAr
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.data.FirestoreRepository
import com.example.data.configureAppCheck
import com.example.model.AlertSeverity
import com.example.model.AppTab
import com.example.ui.CloudAiViewModel
import com.example.ui.TelemetryViewModel
import com.example.ui.components.AlertToastOverlay
import com.example.ui.components.TelemetryHeader
import com.example.ui.screens.AiAssistantSheet
import com.example.ui.screens.AlertsHistoryDrawer
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.ConnectionSetupSheet
import com.example.ui.screens.EnergyScreen
import com.example.ui.screens.LoadScreen
import com.example.ui.screens.OverviewScreen
import com.example.ui.screens.RouteScreen
import com.example.ui.screens.Twin3DScreen
import com.example.ui.screens.signOutFromFirebase
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.PiezoCyan
import com.example.ui.theme.PiezoSolarBusTheme
import com.example.ui.theme.SlateBorder
import com.example.ui.theme.SlateSurface
import com.example.ui.theme.SlateSurfaceHighest
import com.example.ui.theme.TextMuted
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Configure Firebase App Check with launch Intent BEFORE setContent, ViewModels, or Firebase calls
        configureAppCheck(this, intent)

        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.light(android.graphics.Color.TRANSPARENT, android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.light(android.graphics.Color.TRANSPARENT, android.graphics.Color.TRANSPARENT)
        )
        setContent {
            PiezoSolarBusTheme {
                AppContent()
            }
        }
    }
}

@Composable
private fun AppContent() {
    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }
    var isGuestMode by remember { mutableStateOf(false) }

    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
            if (auth.currentUser != null) {
                isGuestMode = false
            }
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose {
            Firebase.auth.removeAuthStateListener(listener)
        }
    }

    when {
        currentUser != null -> {
            val uid = currentUser!!.uid
            val email = currentUser!!.email
            key(uid) {
                SmartBusApp(
                    currentUserId = uid,
                    userEmail = email,
                    isGuestMode = false,
                    onSignInFromGuest = {}
                )
            }
        }
        isGuestMode -> {
            key("guest") {
                SmartBusApp(
                    currentUserId = "guest",
                    userEmail = null,
                    isGuestMode = true,
                    onSignInFromGuest = { isGuestMode = false }
                )
            }
        }
        else -> {
            AuthScreen(
                onAuthSuccess = {
                    isGuestMode = false
                    currentUser = Firebase.auth.currentUser
                },
                onContinueAsGuest = {
                    isGuestMode = true
                }
            )
        }
    }
}

@Composable
private fun SmartBusApp(
    currentUserId: String,
    userEmail: String?,
    isGuestMode: Boolean,
    onSignInFromGuest: () -> Unit,
    vm: TelemetryViewModel = viewModel()
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val cloudAiVm: CloudAiViewModel = viewModel(
        key = currentUserId,
        factory = viewModelFactory {
            initializer {
                CloudAiViewModel(
                    firestoreRepository = if (isGuestMode) null else FirestoreRepository(context.applicationContext)
                )
            }
        }
    )

    val state by vm.telemetryState.collectAsStateWithLifecycle()
    val selectedTab by vm.selectedTab.collectAsStateWithLifecycle()
    val overlay by vm.overlayState.collectAsStateWithLifecycle()
    val cameraPreset by vm.cameraPreset.collectAsStateWithLifecycle()
    val isAlertsOpen by vm.isAlertsDrawerOpen.collectAsStateWithLifecycle()
    val isSetupOpen by vm.isSetupSheetOpen.collectAsStateWithLifecycle()
    val lastSeenAlertId by vm.lastSeenAlertId.collectAsStateWithLifecycle()
    val alertFilter by vm.selectedAlertFilter.collectAsStateWithLifecycle()
    val cloudFeedback by cloudAiVm.cloudFeedback.collectAsStateWithLifecycle()

    var isAiSheetOpen by remember { mutableStateOf(false) }

    LaunchedEffect(cloudFeedback) {
        cloudFeedback?.let { msg ->
            Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
            cloudAiVm.clearFeedback()
        }
    }

    val btPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) {
        vm.refreshBluetoothInfo()
    }

    val requestBluetoothPermissions: () -> Unit = {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            btPermissionLauncher.launch(
                arrayOf(
                    Manifest.permission.BLUETOOTH_CONNECT,
                    Manifest.permission.BLUETOOTH_SCAN
                )
            )
        } else {
            btPermissionLauncher.launch(
                arrayOf(
                    Manifest.permission.BLUETOOTH,
                    Manifest.permission.BLUETOOTH_ADMIN
                )
            )
        }
    }

    BackHandler(enabled = isAlertsOpen) {
        vm.closeAlertsDrawer()
    }
    BackHandler(enabled = !isAlertsOpen && selectedTab != AppTab.OVERVIEW) {
        vm.selectTab(AppTab.OVERVIEW)
    }

    val unreadCount = state.alertLog.count { it.id > lastSeenAlertId }
    val hasCritical = state.alertLog.any { it.id > lastSeenAlertId && it.severity == AlertSeverity.CRITICAL } ||
        state.packet.load.status == "overloaded" ||
        state.packet.battery.tempC >= 42.0 ||
        state.packet.battery.socPct <= 20

    val headerTitle = when (selectedTab) {
        AppTab.OVERVIEW -> "PiezoSolar Bus"
        AppTab.TWIN_3D -> "3D Digital Twin"
        AppTab.ENERGY -> "Energy Systems"
        AppTab.ROUTE -> "Route & GPS"
        AppTab.LOAD -> "Passenger Load"
    }
    val headerSubtitle = when (selectedTab) {
        AppTab.OVERVIEW -> "Bus #04 • Hybrid Harvesting Telemetry"
        AppTab.TWIN_3D -> "Synced • ${state.packet.piezo.pulseCount} piezo pulses"
        AppTab.ENERGY -> "Solar + Piezo → BMS (${state.packet.battery.socPct}%)"
        AppTab.ROUTE -> "Corridor CS-01 → TP-06 • ${state.packet.gps.routeProgressPct}%"
        AppTab.LOAD -> "${state.packet.load.passengers}/${state.packet.load.maxCapacity} onboard • ${state.packet.load.weightKg} kg"
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianBg)
    ) {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val useRail = maxWidth >= 720.dp

            if (useRail) {
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .windowInsetsPadding(WindowInsets.safeDrawing)
                ) {
                    NavigationRail(
                        containerColor = SlateSurface,
                        modifier = Modifier.fillMaxHeight()
                    ) {
                        AppTab.entries.forEach { tab ->
                            val selected = selectedTab == tab
                            NavigationRailItem(
                                selected = selected,
                                onClick = { vm.selectTab(tab) },
                                icon = {
                                    Icon(
                                        imageVector = tabIcon(tab, selected),
                                        contentDescription = tab.label
                                    )
                                },
                                label = { Text(tab.label, fontSize = 11.sp, maxLines = 1) },
                                colors = NavigationRailItemDefaults.colors(
                                    selectedIconColor = PiezoCyan,
                                    selectedTextColor = PiezoCyan,
                                    indicatorColor = SlateSurfaceHighest,
                                    unselectedIconColor = TextMuted,
                                    unselectedTextColor = TextMuted
                                ),
                                modifier = Modifier.testTag("nav_${tab.name.lowercase()}")
                            )
                        }
                    }
                    VerticalDivider(color = SlateBorder)
                    Column(modifier = Modifier.weight(1f).fillMaxHeight()) {
                        TelemetryHeader(
                            title = headerTitle,
                            subtitle = headerSubtitle,
                            connectionState = state.connectionState,
                            unreadAlertCount = unreadCount,
                            hasCriticalAlert = hasCritical,
                            onOpenAi = { isAiSheetOpen = true },
                            onOpenAlerts = vm::openAlertsDrawer,
                            onOpenSetup = vm::openSetupSheet
                        )
                        HorizontalDivider(color = SlateBorder.copy(alpha = 0.7f))
                        Box(modifier = Modifier.weight(1f)) {
                            TabContent(
                                tab = selectedTab,
                                state = state,
                                overlay = overlay,
                                cameraPreset = cameraPreset,
                                vm = vm
                            )
                        }
                    }
                }
            } else {
                Scaffold(
                    containerColor = ObsidianBg,
                    contentWindowInsets = WindowInsets.statusBars,
                    bottomBar = {
                        Column {
                            HorizontalDivider(color = SlateBorder)
                            NavigationBar(
                                containerColor = SlateSurface,
                                tonalElevation = 0.dp,
                                windowInsets = WindowInsets.navigationBars
                            ) {
                                AppTab.entries.forEach { tab ->
                                    val selected = selectedTab == tab
                                    NavigationBarItem(
                                        selected = selected,
                                        onClick = { vm.selectTab(tab) },
                                        icon = {
                                            Icon(
                                                imageVector = tabIcon(tab, selected),
                                                contentDescription = tab.label
                                            )
                                        },
                                        label = {
                                            Text(
                                                text = tab.label,
                                                style = MaterialTheme.typography.labelSmall,
                                                maxLines = 1
                                            )
                                        },
                                        colors = NavigationBarItemDefaults.colors(
                                            selectedIconColor = PiezoCyan,
                                            selectedTextColor = PiezoCyan,
                                            indicatorColor = SlateSurfaceHighest,
                                            unselectedIconColor = TextMuted,
                                            unselectedTextColor = TextMuted
                                        ),
                                        modifier = Modifier.testTag("nav_${tab.name.lowercase()}")
                                    )
                                }
                            }
                        }
                    }
                ) { innerPadding ->
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(innerPadding)
                    ) {
                        TelemetryHeader(
                            title = headerTitle,
                            subtitle = headerSubtitle,
                            connectionState = state.connectionState,
                            unreadAlertCount = unreadCount,
                            hasCriticalAlert = hasCritical,
                            onOpenAi = { isAiSheetOpen = true },
                            onOpenAlerts = vm::openAlertsDrawer,
                            onOpenSetup = vm::openSetupSheet
                        )
                        HorizontalDivider(color = SlateBorder.copy(alpha = 0.7f))
                        Box(modifier = Modifier.weight(1f)) {
                            TabContent(
                                tab = selectedTab,
                                state = state,
                                overlay = overlay,
                                cameraPreset = cameraPreset,
                                vm = vm
                            )
                        }
                    }
                }
            }
        }

        // Visual Toast Popup Overlay for critical & warning telemetry events
        AlertToastOverlay(
            alert = state.activeBannerAlert,
            onDismiss = vm::dismissToast,
            onViewLog = {
                vm.dismissToast()
                vm.openAlertsDrawer()
            },
            modifier = Modifier
                .align(Alignment.TopCenter)
                .windowInsetsPadding(WindowInsets.statusBars)
                .padding(top = 64.dp)
        )

        // Dedicated Slide-Over Alerts History Drawer with Cloud Archive button
        AlertsHistoryDrawer(
            visible = isAlertsOpen,
            alerts = state.alertLog,
            selectedFilter = alertFilter,
            isMuted = state.isAlertMuted,
            connectionMode = state.connectionMode,
            onSelectFilter = vm::setAlertFilter,
            onDismiss = vm::closeAlertsDrawer,
            onRemoveAlert = vm::removeAlert,
            onSaveAlertToCloud = cloudAiVm::saveAlertToCloud,
            onClearAll = vm::clearAlertLog,
            onToggleMute = vm::toggleMute,
            onTriggerOverTemp = vm::triggerOverTempDemo,
            onTriggerLowSoc = vm::triggerLowSocDemo,
            onTriggerOverload = vm::triggerOverloadDemo
        )

        // Gemini AI Bus Copilot Sheet
        if (isAiSheetOpen) {
            AiAssistantSheet(
                telemetryState = state,
                cloudAiVm = cloudAiVm,
                onDismiss = { isAiSheetOpen = false }
            )
        }

        // Hardware, Local Server, Account & Setup Guide Sheet
        if (isSetupOpen) {
            ConnectionSetupSheet(
                state = state,
                onDismiss = vm::closeSetupSheet,
                onSwitchMode = vm::switchMode,
                onConnectWs = vm::connectWebSocket,
                onConnectBt = vm::connectBluetooth,
                onDisconnect = vm::disconnectCurrent,
                onRequestBtPermission = requestBluetoothPermissions,
                onRefreshBt = vm::refreshBluetoothInfo,
                onTriggerOverload = vm::triggerOverloadDemo,
                onTriggerOverTemp = vm::triggerOverTempDemo,
                onTriggerLowSoc = vm::triggerLowSocDemo,
                onResetEnergy = vm::resetEnergyTotals,
                userEmail = userEmail,
                isGuestMode = isGuestMode,
                onSignInFromGuest = {
                    vm.closeSetupSheet()
                    onSignInFromGuest()
                },
                onSignOut = {
                    vm.closeSetupSheet()
                    signOutFromFirebase(credentialManager, scope)
                }
            )
        }
    }
}

@Composable
private fun TabContent(
    tab: AppTab,
    state: com.example.model.TelemetryUiState,
    overlay: com.example.model.TwinOverlayState,
    cameraPreset: com.example.model.CameraPreset,
    vm: TelemetryViewModel
) {
    when (tab) {
        AppTab.OVERVIEW -> OverviewScreen(
            state = state,
            onNavigate = vm::selectTab,
            onSwitchMode = vm::switchMode,
            onOpenAlertsDrawer = vm::openAlertsDrawer,
            onTriggerPiezoBurst = vm::triggerPiezoBurstDemo,
            onOpenSetup = vm::openSetupSheet
        )
        AppTab.TWIN_3D -> Twin3DScreen(
            state = state,
            overlay = overlay,
            cameraPreset = cameraPreset,
            onSelectPreset = vm::setCameraPreset,
            onUpdateOverlay = vm::toggleOverlay,
            onTriggerPiezoBurst = vm::triggerPiezoBurstDemo
        )
        AppTab.ENERGY -> EnergyScreen(
            state = state,
            onOpenAlertsDrawer = vm::openAlertsDrawer
        )
        AppTab.ROUTE -> RouteScreen(state = state)
        AppTab.LOAD -> LoadScreen(
            state = state,
            onToggleMute = vm::toggleMute,
            onOpenAlertsDrawer = vm::openAlertsDrawer
        )
    }
}

private fun tabIcon(tab: AppTab, selected: Boolean): ImageVector {
    return when (tab) {
        AppTab.OVERVIEW -> if (selected) Icons.Rounded.Dashboard else Icons.Outlined.Dashboard
        AppTab.TWIN_3D -> if (selected) Icons.Rounded.ViewInAr else Icons.Outlined.ViewInAr
        AppTab.ENERGY -> if (selected) Icons.Rounded.Bolt else Icons.Outlined.Bolt
        AppTab.ROUTE -> if (selected) Icons.Rounded.Route else Icons.Outlined.Route
        AppTab.LOAD -> if (selected) Icons.Rounded.Groups else Icons.Outlined.Groups
    }
}
