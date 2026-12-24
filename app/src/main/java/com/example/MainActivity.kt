package com.example

import android.Manifest
import android.content.Intent
import android.net.Uri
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
import androidx.compose.material.icons.outlined.ConfirmationNumber
import androidx.compose.material.icons.outlined.Dashboard
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.QrCode2
import androidx.compose.material.icons.outlined.Route
import androidx.compose.material.icons.outlined.ViewInAr
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.ConfirmationNumber
import androidx.compose.material.icons.rounded.Dashboard
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.QrCode2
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
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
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
import com.example.data.TicketShareHelper
import com.example.data.configureAppCheck
import com.example.model.AlertSeverity
import com.example.model.AppMode
import com.example.model.AppTab
import com.example.model.BusTicket
import com.example.model.PassengerTab
import com.example.ui.CloudAiViewModel
import com.example.ui.PassengerViewModel
import com.example.ui.TelemetryViewModel
import com.example.ui.components.AlertToastOverlay
import com.example.ui.components.PassengerHeader
import com.example.ui.components.ShareTicketSheet
import com.example.ui.components.SharedPassDialog
import com.example.ui.components.TelemetryHeader
import com.example.ui.components.TicketQrDialog
import com.example.ui.components.WebTicketPreviewDialog
import com.example.ui.screens.AiAssistantSheet
import com.example.ui.screens.AlertsHistoryDrawer
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.BookTicketScreen
import com.example.ui.screens.ConnectionSetupSheet
import com.example.ui.screens.EnergyScreen
import com.example.ui.screens.LoadScreen
import com.example.ui.screens.MyTicketsScreen
import com.example.ui.screens.OverviewScreen
import com.example.ui.screens.PassengerHomeScreen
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
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    private val pendingSharedLink = mutableStateOf<Uri?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Configure Firebase App Check with launch Intent BEFORE setContent, ViewModels, or Firebase calls
        configureAppCheck(this, intent)
        handleIncomingTicketIntent(intent)

        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.light(android.graphics.Color.TRANSPARENT, android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.light(android.graphics.Color.TRANSPARENT, android.graphics.Color.TRANSPARENT)
        )
        setContent {
            PiezoSolarBusTheme {
                AppContent(
                    sharedLinkUri = pendingSharedLink.value,
                    onClearSharedLink = { pendingSharedLink.value = null }
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIncomingTicketIntent(intent)
    }

    private fun handleIncomingTicketIntent(intent: Intent?) {
        val data = intent?.data ?: return
        if (TicketShareHelper.isSupportedTicketUri(data)) {
            pendingSharedLink.value = data
        }
    }
}

@Composable
private fun AppContent(
    sharedLinkUri: Uri?,
    onClearSharedLink: () -> Unit
) {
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

    Box(modifier = Modifier.fillMaxSize()) {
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

        // Read-only Shared Pass View for piezosolar://ticket deep links.
        // Rendered independently of auth/tickets so recipient passes are never modified.
        if (sharedLinkUri != null) {
            val parsedResult = remember(sharedLinkUri) {
                TicketShareHelper.parseDeepLink(sharedLinkUri)
            }
            SharedPassDialog(
                result = parsedResult,
                onDismiss = onClearSharedLink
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
    vm: TelemetryViewModel = viewModel(),
    passengerVm: PassengerViewModel = viewModel()
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val firestoreRepository = remember(currentUserId, isGuestMode) {
        if (isGuestMode) null else FirestoreRepository(context.applicationContext)
    }

    val cloudAiVm: CloudAiViewModel = viewModel(
        key = currentUserId,
        factory = viewModelFactory {
            initializer {
                CloudAiViewModel(firestoreRepository = firestoreRepository)
            }
        }
    )

    val state by vm.telemetryState.collectAsStateWithLifecycle()
    val engineerTab by vm.selectedTab.collectAsStateWithLifecycle()
    val overlay by vm.overlayState.collectAsStateWithLifecycle()
    val cameraPreset by vm.cameraPreset.collectAsStateWithLifecycle()
    val isAlertsOpen by vm.isAlertsDrawerOpen.collectAsStateWithLifecycle()
    val isSetupOpen by vm.isSetupSheetOpen.collectAsStateWithLifecycle()
    val lastSeenAlertId by vm.lastSeenAlertId.collectAsStateWithLifecycle()
    val alertFilter by vm.selectedAlertFilter.collectAsStateWithLifecycle()
    val cloudFeedback by cloudAiVm.cloudFeedback.collectAsStateWithLifecycle()

    val passengerTab by passengerVm.selectedTab.collectAsStateWithLifecycle()
    val passengerState by passengerVm.uiState.collectAsStateWithLifecycle()
    val webTicketBaseUrl by passengerVm.webTicketBaseUrl.collectAsStateWithLifecycle()

    LaunchedEffect(currentUserId, firestoreRepository) {
        if (firestoreRepository != null) {
            passengerVm.syncPendingTickets(firestoreRepository)
        }
    }

    // Passenger-first by default; single-tap toggle switches to Engineer / Judge Mode
    var appMode by remember { mutableStateOf(AppMode.PASSENGER) }
    var isAiSheetOpen by remember { mutableStateOf(false) }
    var viewingTicket by remember { mutableStateOf<BusTicket?>(null) }
    var sharingTicket by remember { mutableStateOf<BusTicket?>(null) }
    var previewingWebTicket by remember { mutableStateOf<BusTicket?>(null) }
    val snackbarHostState = remember { SnackbarHostState() }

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

    // Intuitive back navigation across both modes
    BackHandler(enabled = isAlertsOpen) {
        vm.closeAlertsDrawer()
    }
    BackHandler(enabled = !isAlertsOpen && appMode == AppMode.ENGINEER && engineerTab != AppTab.OVERVIEW) {
        vm.selectTab(AppTab.OVERVIEW)
    }
    BackHandler(enabled = !isAlertsOpen && appMode == AppMode.ENGINEER && engineerTab == AppTab.OVERVIEW) {
        appMode = AppMode.PASSENGER
    }
    BackHandler(enabled = appMode == AppMode.PASSENGER && passengerTab != PassengerTab.HOME) {
        passengerVm.selectTab(PassengerTab.HOME)
    }

    val unreadCount = state.alertLog.count { it.id > lastSeenAlertId }
    val hasCritical = state.alertLog.any { it.id > lastSeenAlertId && it.severity == AlertSeverity.CRITICAL } ||
        state.packet.load.status == "overloaded" ||
        state.packet.battery.tempC >= 42.0 ||
        state.packet.battery.socPct <= 20

    val passengerTitle = when (passengerTab) {
        PassengerTab.HOME -> "PiezoSolar Bus"
        PassengerTab.ROUTE -> "Live Route Map"
        PassengerTab.BOOK -> "Book Ticket"
        PassengerTab.TICKETS -> "My Tickets"
    }
    val passengerSubtitle = when (passengerTab) {
        PassengerTab.HOME -> "Smart Eco Transit • Bus #04"
        PassengerTab.ROUTE -> "Central Station → Tech Park"
        PassengerTab.BOOK -> "GPay / UPI & Barter System"
        PassengerTab.TICKETS -> "${passengerState.tickets.count { it.isActive }} active • ${passengerState.tickets.size} total"
    }

    val engineerTitle = when (engineerTab) {
        AppTab.OVERVIEW -> "Engineer Monitor"
        AppTab.TWIN_3D -> "3D Digital Twin"
        AppTab.ENERGY -> "Energy Systems"
        AppTab.ROUTE -> "Route & GPS"
        AppTab.LOAD -> "Passenger Load"
    }
    val engineerSubtitle = when (engineerTab) {
        AppTab.OVERVIEW -> "Bus #04 • Hybrid Harvesting Telemetry"
        AppTab.TWIN_3D -> "Synced • ${state.packet.piezo.pulseCount} piezo pulses"
        AppTab.ENERGY -> "Solar + Piezo → BMS (${state.packet.battery.socPct}%)"
        AppTab.ROUTE -> "Corridor CS-01 → TP-06 • ${state.packet.gps.routeProgressPct}%"
        AppTab.LOAD -> "${state.packet.load.passengers}/${state.packet.load.maxCapacity} onboard • ${state.packet.load.weightKg} kg"
    }

    val onOpenTicketAction: (BusTicket) -> Unit = { ticket -> viewingTicket = ticket }
    val onShareTicketAction: (BusTicket) -> Unit = { ticket -> sharingTicket = ticket }
    val onOpenLocalHtmlUriAction: (Uri) -> Unit = { uri ->
        TicketShareHelper.openPickedHtmlInChrome(context, uri)
            .onFailure { err ->
                scope.launch {
                    snackbarHostState.showSnackbar(err.localizedMessage ?: "No browser found to open HTML.")
                }
            }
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
                        if (appMode == AppMode.PASSENGER) {
                            PassengerTab.entries.forEach { tab ->
                                val selected = passengerTab == tab
                                NavigationRailItem(
                                    selected = selected,
                                    onClick = { passengerVm.selectTab(tab) },
                                    icon = { Icon(passengerTabIcon(tab, selected), contentDescription = tab.label) },
                                    label = { Text(tab.label, fontSize = 11.sp, maxLines = 1) },
                                    colors = NavigationRailItemDefaults.colors(
                                        selectedIconColor = PiezoCyan,
                                        selectedTextColor = PiezoCyan,
                                        indicatorColor = SlateSurfaceHighest,
                                        unselectedIconColor = TextMuted,
                                        unselectedTextColor = TextMuted
                                    ),
                                    modifier = Modifier.testTag("pnav_${tab.name.lowercase()}")
                                )
                            }
                        } else {
                            AppTab.entries.forEach { tab ->
                                val selected = engineerTab == tab
                                NavigationRailItem(
                                    selected = selected,
                                    onClick = { vm.selectTab(tab) },
                                    icon = { Icon(engineerTabIcon(tab, selected), contentDescription = tab.label) },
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
                    }
                    VerticalDivider(color = SlateBorder)
                    Column(modifier = Modifier.weight(1f).fillMaxHeight()) {
                        if (appMode == AppMode.PASSENGER) {
                            PassengerHeader(
                                title = passengerTitle,
                                subtitle = passengerSubtitle,
                                onSwitchToEngineer = { appMode = AppMode.ENGINEER },
                                onOpenSettings = vm::openSetupSheet
                            )
                        } else {
                            TelemetryHeader(
                                title = engineerTitle,
                                subtitle = engineerSubtitle,
                                connectionState = state.connectionState,
                                unreadAlertCount = unreadCount,
                                hasCriticalAlert = hasCritical,
                                onSwitchToPassenger = { appMode = AppMode.PASSENGER },
                                onOpenAi = { isAiSheetOpen = true },
                                onOpenAlerts = vm::openAlertsDrawer,
                                onOpenSetup = vm::openSetupSheet
                            )
                        }
                        HorizontalDivider(color = SlateBorder.copy(alpha = 0.7f))
                        Box(modifier = Modifier.weight(1f)) {
                            ActiveModeContent(
                                appMode = appMode,
                                passengerTab = passengerTab,
                                engineerTab = engineerTab,
                                telemetryState = state,
                                passengerState = passengerState,
                                overlay = overlay,
                                cameraPreset = cameraPreset,
                                vm = vm,
                                passengerVm = passengerVm,
                                firestoreRepository = firestoreRepository,
                                onShowTicketQr = onOpenTicketAction,
                                onShareTicket = onShareTicketAction,
                                onOpenLocalHtmlUri = onOpenLocalHtmlUriAction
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
                                if (appMode == AppMode.PASSENGER) {
                                    PassengerTab.entries.forEach { tab ->
                                        val selected = passengerTab == tab
                                        NavigationBarItem(
                                            selected = selected,
                                            onClick = { passengerVm.selectTab(tab) },
                                            icon = { Icon(passengerTabIcon(tab, selected), contentDescription = tab.label) },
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
                                            modifier = Modifier.testTag("pnav_${tab.name.lowercase()}")
                                        )
                                    }
                                } else {
                                    AppTab.entries.forEach { tab ->
                                        val selected = engineerTab == tab
                                        NavigationBarItem(
                                            selected = selected,
                                            onClick = { vm.selectTab(tab) },
                                            icon = { Icon(engineerTabIcon(tab, selected), contentDescription = tab.label) },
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
                    }
                ) { innerPadding ->
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(innerPadding)
                    ) {
                        if (appMode == AppMode.PASSENGER) {
                            PassengerHeader(
                                title = passengerTitle,
                                subtitle = passengerSubtitle,
                                onSwitchToEngineer = { appMode = AppMode.ENGINEER },
                                onOpenSettings = vm::openSetupSheet
                            )
                        } else {
                            TelemetryHeader(
                                title = engineerTitle,
                                subtitle = engineerSubtitle,
                                connectionState = state.connectionState,
                                unreadAlertCount = unreadCount,
                                hasCriticalAlert = hasCritical,
                                onSwitchToPassenger = { appMode = AppMode.PASSENGER },
                                onOpenAi = { isAiSheetOpen = true },
                                onOpenAlerts = vm::openAlertsDrawer,
                                onOpenSetup = vm::openSetupSheet
                            )
                        }
                        HorizontalDivider(color = SlateBorder.copy(alpha = 0.7f))
                        Box(modifier = Modifier.weight(1f)) {
                            ActiveModeContent(
                                appMode = appMode,
                                passengerTab = passengerTab,
                                engineerTab = engineerTab,
                                telemetryState = state,
                                passengerState = passengerState,
                                overlay = overlay,
                                cameraPreset = cameraPreset,
                                vm = vm,
                                passengerVm = passengerVm,
                                firestoreRepository = firestoreRepository,
                                onShowTicketQr = onOpenTicketAction,
                                onShareTicket = onShareTicketAction,
                                onOpenLocalHtmlUri = onOpenLocalHtmlUriAction
                            )
                        }
                    }
                }
            }
        }

        // Visual Toast Popup Overlay shown only in Engineer / Operator Mode
        if (appMode == AppMode.ENGINEER) {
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
        }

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

        // Newly Booked QR Ticket Confirmation Dialog
        passengerState.confirmationTicket?.let { confirmed ->
            TicketQrDialog(
                ticket = confirmed,
                onDismiss = passengerVm::dismissConfirmation,
                onShareTicket = { sharingTicket = confirmed },
                primaryActionLabel = "View in My Tickets",
                onPrimaryAction = {
                    passengerVm.dismissConfirmation()
                    passengerVm.selectTab(PassengerTab.TICKETS)
                },
                secondaryActionLabel = "Done",
                onSecondaryAction = passengerVm::dismissConfirmation
            )
        }

        // Existing Ticket Full QR Dialog (from Home or My Tickets)
        viewingTicket?.let { rawTicket ->
            val freshTicket = passengerState.tickets.firstOrNull { it.id == rawTicket.id } ?: rawTicket
            TicketQrDialog(
                ticket = freshTicket,
                onDismiss = { viewingTicket = null },
                onShareTicket = if (freshTicket.isActive) {
                    { sharingTicket = freshTicket }
                } else null,
                primaryActionLabel = if (freshTicket.isActive) "Mark Ticket as Used" else null,
                onPrimaryAction = if (freshTicket.isActive) {
                    {
                        passengerVm.markTicketUsed(freshTicket.id, firestoreRepository)
                        viewingTicket = null
                    }
                } else null
            )
        }

        // Share Ticket Bottom Sheet (Preview HTML + Share HTML File + QR PNG + Hosted Link)
        sharingTicket?.let { rawTicket ->
            val freshTicket = passengerState.tickets.firstOrNull { it.id == rawTicket.id } ?: rawTicket
            ShareTicketSheet(
                ticket = freshTicket,
                webTicketBaseUrl = webTicketBaseUrl,
                onUpdateWebTicketBaseUrl = { newUrl ->
                    val ok = passengerVm.updateWebTicketBaseUrl(newUrl)
                    if (ok) {
                        scope.launch {
                            snackbarHostState.showSnackbar("Hosting URL saved")
                        }
                    }
                    ok
                },
                onPreviewWebTicket = {
                    sharingTicket = null
                    previewingWebTicket = freshTicket
                },
                onOpenHtmlInChrome = {
                    val result = TicketShareHelper.openHtmlTicketInChrome(context, freshTicket)
                    sharingTicket = null
                    result.onSuccess {
                        passengerVm.markTicketShared(freshTicket.id, firestoreRepository)
                    }.onFailure { err ->
                        scope.launch {
                            snackbarHostState.showSnackbar(err.localizedMessage ?: "No browser found to open HTML.")
                        }
                    }
                },
                onShareHtmlFile = {
                    val result = TicketShareHelper.shareHtmlTicketFile(context, freshTicket)
                    sharingTicket = null
                    result.onSuccess {
                        passengerVm.markTicketShared(freshTicket.id, firestoreRepository)
                    }.onFailure {
                        scope.launch {
                            snackbarHostState.showSnackbar("Could not export HTML ticket file.")
                        }
                    }
                },
                onShareQrImage = {
                    val result = TicketShareHelper.shareQrImage(context, freshTicket)
                    sharingTicket = null
                    result.onSuccess {
                        passengerVm.markTicketShared(freshTicket.id, firestoreRepository)
                    }.onFailure {
                        scope.launch {
                            snackbarHostState.showSnackbar("Could not share QR image.")
                        }
                    }
                },
                onShareLink = {
                    sharingTicket = null
                    TicketShareHelper.shareTicketLink(context, freshTicket, webTicketBaseUrl)
                    passengerVm.markTicketShared(freshTicket.id, firestoreRepository)
                },
                onCopyLink = {
                    sharingTicket = null
                    TicketShareHelper.copyTicketLink(context, freshTicket, webTicketBaseUrl)
                    passengerVm.markTicketShared(freshTicket.id, firestoreRepository)
                    scope.launch {
                        snackbarHostState.showSnackbar("Web ticket link copied to clipboard")
                    }
                },
                onDismiss = { sharingTicket = null }
            )
        }

        // Crash-safe native web pass preview (mirrors ticket.html with live Firestore check)
        previewingWebTicket?.let { ticket ->
            WebTicketPreviewDialog(
                ticket = ticket,
                onOpenInAppLink = {
                    previewingWebTicket = null
                    viewingTicket = ticket
                },
                onOpenHtmlInChrome = {
                    val result = TicketShareHelper.openHtmlTicketInChrome(context, ticket)
                    result.onSuccess {
                        passengerVm.markTicketShared(ticket.id, firestoreRepository)
                    }.onFailure { err ->
                        scope.launch {
                            snackbarHostState.showSnackbar(err.localizedMessage ?: "No browser found to open HTML.")
                        }
                    }
                },
                onShareHtmlFile = {
                    val result = TicketShareHelper.shareHtmlTicketFile(context, ticket)
                    result.onSuccess {
                        passengerVm.markTicketShared(ticket.id, firestoreRepository)
                    }.onFailure {
                        scope.launch {
                            snackbarHostState.showSnackbar("Could not export HTML ticket file.")
                        }
                    }
                },
                onCopyLink = {
                    TicketShareHelper.copyTicketLink(context, ticket, webTicketBaseUrl)
                    passengerVm.markTicketShared(ticket.id, firestoreRepository)
                    scope.launch {
                        snackbarHostState.showSnackbar("Web ticket link copied to clipboard")
                    }
                },
                onDismiss = { previewingWebTicket = null }
            )
        }

        // Snackbar feedback host (clipboard copy & share errors)
        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .windowInsetsPadding(WindowInsets.navigationBars)
                .padding(bottom = 84.dp, start = 16.dp, end = 16.dp)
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
private fun ActiveModeContent(
    appMode: AppMode,
    passengerTab: PassengerTab,
    engineerTab: AppTab,
    telemetryState: com.example.model.TelemetryUiState,
    passengerState: com.example.model.PassengerUiState,
    overlay: com.example.model.TwinOverlayState,
    cameraPreset: com.example.model.CameraPreset,
    vm: TelemetryViewModel,
    passengerVm: PassengerViewModel,
    firestoreRepository: FirestoreRepository?,
    onShowTicketQr: (BusTicket) -> Unit,
    onShareTicket: (BusTicket) -> Unit,
    onOpenLocalHtmlUri: (Uri) -> Unit
) {
    if (appMode == AppMode.PASSENGER) {
        when (passengerTab) {
            PassengerTab.HOME -> PassengerHomeScreen(
                telemetryState = telemetryState,
                passengerState = passengerState,
                onSelectFrom = passengerVm::selectFromStop,
                onSelectTo = passengerVm::selectToStop,
                onSwapStops = passengerVm::swapStops,
                onBookClicked = {
                    passengerVm.openBookingWithRoute(
                        passengerState.fromStopCode,
                        passengerState.toStopCode
                    )
                },
                onTrackMapClicked = { passengerVm.selectTab(PassengerTab.ROUTE) },
                onOpenTicketsClicked = { passengerVm.selectTab(PassengerTab.TICKETS) },
                onShowTicketQr = onShowTicketQr
            )
            PassengerTab.ROUTE -> RouteScreen(
                state = telemetryState,
                passengerMode = true
            )
            PassengerTab.BOOK -> BookTicketScreen(
                stops = telemetryState.routeStops,
                passengerState = passengerState,
                onSelectFrom = passengerVm::selectFromStop,
                onSelectTo = passengerVm::selectToStop,
                onSwapStops = passengerVm::swapStops,
                onSetPassengers = passengerVm::setPassengers,
                onSelectPayment = { method -> passengerVm.selectPaymentMethod(method, telemetryState.routeStops) },
                onSetBarterBottles = { count -> passengerVm.setBarterBottles(count, telemetryState.routeStops) },
                onAddDemoBottles = { passengerVm.addDemoRecycledBottles(2) },
                onPayAndBook = { passengerVm.bookTicket(telemetryState.routeStops, firestoreRepository) }
            )
            PassengerTab.TICKETS -> MyTicketsScreen(
                tickets = passengerState.tickets,
                onOpenTicketQr = onShowTicketQr,
                onShareTicket = onShareTicket,
                onBookRideClicked = { passengerVm.selectTab(PassengerTab.BOOK) },
                onRetrySync = { ticket -> passengerVm.retrySyncTicket(ticket.id, firestoreRepository) },
                onOpenLocalHtmlUri = onOpenLocalHtmlUri
            )
        }
    } else {
        when (engineerTab) {
            AppTab.OVERVIEW -> OverviewScreen(
                state = telemetryState,
                onNavigate = vm::selectTab,
                onSwitchMode = vm::switchMode,
                onOpenAlertsDrawer = vm::openAlertsDrawer,
                onTriggerPiezoBurst = vm::triggerPiezoBurstDemo,
                onOpenSetup = vm::openSetupSheet
            )
            AppTab.TWIN_3D -> Twin3DScreen(
                state = telemetryState,
                overlay = overlay,
                cameraPreset = cameraPreset,
                onSelectPreset = vm::setCameraPreset,
                onUpdateOverlay = vm::toggleOverlay,
                onTriggerPiezoBurst = vm::triggerPiezoBurstDemo
            )
            AppTab.ENERGY -> EnergyScreen(
                state = telemetryState,
                onOpenAlertsDrawer = vm::openAlertsDrawer
            )
            AppTab.ROUTE -> RouteScreen(
                state = telemetryState,
                passengerMode = false
            )
            AppTab.LOAD -> LoadScreen(
                state = telemetryState,
                onToggleMute = vm::toggleMute,
                onOpenAlertsDrawer = vm::openAlertsDrawer
            )
        }
    }
}

private fun passengerTabIcon(tab: PassengerTab, selected: Boolean): ImageVector {
    return when (tab) {
        PassengerTab.HOME -> if (selected) Icons.Rounded.Home else Icons.Outlined.Home
        PassengerTab.ROUTE -> if (selected) Icons.Rounded.Route else Icons.Outlined.Route
        PassengerTab.BOOK -> if (selected) Icons.Rounded.QrCode2 else Icons.Outlined.QrCode2
        PassengerTab.TICKETS -> if (selected) Icons.Rounded.ConfirmationNumber else Icons.Outlined.ConfirmationNumber
    }
}

private fun engineerTabIcon(tab: AppTab, selected: Boolean): ImageVector {
    return when (tab) {
        AppTab.OVERVIEW -> if (selected) Icons.Rounded.Dashboard else Icons.Outlined.Dashboard
        AppTab.TWIN_3D -> if (selected) Icons.Rounded.ViewInAr else Icons.Outlined.ViewInAr
        AppTab.ENERGY -> if (selected) Icons.Rounded.Bolt else Icons.Outlined.Bolt
        AppTab.ROUTE -> if (selected) Icons.Rounded.Route else Icons.Outlined.Route
        AppTab.LOAD -> if (selected) Icons.Rounded.Groups else Icons.Outlined.Groups
    }
}
