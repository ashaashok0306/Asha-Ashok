package com.example.ui.navigation

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.LocalTaxi
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.model.UserRole
import com.example.ui.components.ApniSawariLogo
import com.example.ui.components.DemoModePill
import com.example.ui.components.ModeBadgePill
import com.example.ui.i18n.LocalAppStrings
import com.example.ui.screens.DriverEarningsScreen
import com.example.ui.screens.DriverRequestsScreen
import com.example.ui.screens.DriverVerificationScreen
import com.example.ui.screens.OwnerAccessScreen
import com.example.ui.screens.OwnerBookingsAndRatesScreen
import com.example.ui.screens.OwnerOverviewScreen
import com.example.ui.screens.OwnerUsersScreen
import com.example.ui.screens.OwnerWalletScreen
import com.example.ui.screens.PassengerHomeScreen
import com.example.ui.screens.PassengerRidesScreen
import com.example.ui.screens.RoleSelectionScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.SplashScreen
import com.example.ui.screens.WalletScreen
import com.example.ui.theme.BrandBlack
import com.example.ui.theme.BrandDanger
import com.example.ui.theme.BrandDangerContainer
import com.example.ui.theme.BrandDarkGreen
import com.example.ui.theme.BrandMintWash
import com.example.ui.theme.BrandWhite
import com.example.ui.viewmodel.ApniSawariUiState
import com.example.ui.viewmodel.ApniSawariViewModel

object AppRoutes {
    const val ROUTE_SPLASH = "splash"
    const val ROUTE_ROLE_SELECTION = "role_selection"
    const val ROUTE_MAIN_DASHBOARD = "main_dashboard"
    const val ROUTE_OWNER_ACCESS = "owner_access"
    const val ROUTE_OWNER_DASHBOARD = "owner_dashboard"

    const val ROUTE_PASSENGER_BOOK = "passenger_book"
    const val ROUTE_PASSENGER_RIDES = "passenger_rides"
    const val ROUTE_PASSENGER_WALLET = "passenger_wallet"

    const val ROUTE_DRIVER_REQUESTS = "driver_requests"
    const val ROUTE_DRIVER_EARNINGS = "driver_earnings"
    const val ROUTE_DRIVER_VERIFY = "driver_verify"

    const val ROUTE_OWNER_OVERVIEW = "owner_overview"
    const val ROUTE_OWNER_USERS = "owner_users"
    const val ROUTE_OWNER_BOOKINGS = "owner_bookings"
    const val ROUTE_OWNER_WALLET = "owner_wallet"

    const val ROUTE_SETTINGS = "settings"
}

private data class NavTabItem(
    val route: String,
    val label: String,
    val icon: ImageVector,
    val testTag: String
)

@Composable
fun ApniSawariNavigation(
    state: ApniSawariUiState,
    viewModel: ApniSawariViewModel,
    onSignOut: () -> Unit = {},
    navController: NavHostController = rememberNavController()
) {
    val strings = LocalAppStrings.current

    if (!state.isReady) {
        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.Center
        ) {
            CircularProgressIndicator(color = BrandDarkGreen)
        }
        return
    }

    val initialDestination = remember(state.preferences.hasCompletedOnboarding) {
        if (state.preferences.hasCompletedOnboarding) {
            AppRoutes.ROUTE_MAIN_DASHBOARD
        } else {
            AppRoutes.ROUTE_ROLE_SELECTION
        }
    }

    fun openOwnerSecretAccess() {
        navController.navigate(AppRoutes.ROUTE_OWNER_ACCESS) {
            launchSingleTop = true
        }
    }

    fun exitOwnerSession() {
        viewModel.logoutOwnerSession()
        val fallback = if (state.preferences.hasCompletedOnboarding) {
            AppRoutes.ROUTE_MAIN_DASHBOARD
        } else {
            AppRoutes.ROUTE_ROLE_SELECTION
        }
        navController.navigate(fallback) {
            popUpTo(AppRoutes.ROUTE_OWNER_DASHBOARD) { inclusive = true }
            launchSingleTop = true
        }
    }

    LaunchedEffect(state.ownerSession.isAuthenticated) {
        if (state.ownerSession.isAuthenticated &&
            navController.currentDestination?.route != AppRoutes.ROUTE_OWNER_DASHBOARD
        ) {
            navController.navigate(AppRoutes.ROUTE_OWNER_DASHBOARD) {
                popUpTo(AppRoutes.ROUTE_OWNER_ACCESS) { inclusive = true }
                launchSingleTop = true
            }
        }
    }

    NavHost(
        navController = navController,
        startDestination = initialDestination,
        enterTransition = { EnterTransition.None },
        exitTransition = { ExitTransition.None },
        popEnterTransition = { EnterTransition.None },
        popExitTransition = { ExitTransition.None }
    ) {
        composable(AppRoutes.ROUTE_ROLE_SELECTION) {
            RoleSelectionScreen(
                selectedLanguage = state.preferences.language,
                onSelectLanguage = { language ->
                    viewModel.selectLanguage(language)
                },
                onSelectRole = { role ->
                    viewModel.completeOnboardingWithRole(role)
                    navController.navigate(AppRoutes.ROUTE_MAIN_DASHBOARD) {
                        popUpTo(AppRoutes.ROUTE_ROLE_SELECTION) { inclusive = true }
                        launchSingleTop = true
                    }
                },
                onSecretOwnerAccess = { openOwnerSecretAccess() }
            )
        }

        composable(AppRoutes.ROUTE_MAIN_DASHBOARD) {
            MainDashboard(
                state = state,
                viewModel = viewModel,
                onSecretOwnerAccess = { openOwnerSecretAccess() },
                onSignOut = onSignOut
            )
        }

        composable(AppRoutes.ROUTE_OWNER_ACCESS) {
            LaunchedEffect(state.ownerSession.isAuthenticated) {
                if (state.ownerSession.isAuthenticated) {
                    navController.navigate(AppRoutes.ROUTE_OWNER_DASHBOARD) {
                        popUpTo(AppRoutes.ROUTE_OWNER_ACCESS) { inclusive = true }
                        launchSingleTop = true
                    }
                }
            }

            OwnerAccessScreen(
                currentUserEmail = state.currentUserEmail,
                isVerifying = state.ownerVerifying,
                feedbackMessage = state.feedbackMessage,
                onClearFeedback = { viewModel.clearFeedback() },
                onVerifyOwnerAccess = {
                    viewModel.verifyOwnerAccessWithServer(strings.ownerNotAuthorizedError)
                },
                onSwitchGoogleAccount = onSignOut,
                onBack = {
                    if (!navController.popBackStack()) {
                        exitOwnerSession()
                    }
                }
            )
        }

        composable(AppRoutes.ROUTE_OWNER_DASHBOARD) {
            // Strictly block unauthenticated rendering of Owner Dashboard
            if (!state.ownerSession.isAuthenticated) {
                LaunchedEffect(Unit) {
                    exitOwnerSession()
                }
            } else {
                OwnerDashboardShell(
                    state = state,
                    viewModel = viewModel,
                    onLogout = { exitOwnerSession() }
                )
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun MainDashboard(
    state: ApniSawariUiState,
    viewModel: ApniSawariViewModel,
    onSecretOwnerAccess: () -> Unit = {},
    onSignOut: () -> Unit = {}
) {
    val strings = LocalAppStrings.current
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    // Public dashboard strictly supports PASSENGER or DRIVER only
    val role = if (state.preferences.role == UserRole.DRIVER) UserRole.DRIVER else UserRole.PASSENGER
    val snackbarHostState = remember { SnackbarHostState() }
    var logoTapCount by remember { mutableIntStateOf(0) }
    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { _ -> }

    LaunchedEffect(state.isTestMode) {
        if (!state.isTestMode && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) {
                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    }

    LaunchedEffect(state.feedbackMessage) {
        val msg = state.feedbackMessage
        if (msg != null) {
            snackbarHostState.showSnackbar(msg)
            viewModel.clearFeedback()
        }
    }

    val navTabs = remember(role, strings) {
        when (role) {
            UserRole.DRIVER -> listOf(
                NavTabItem(AppRoutes.ROUTE_DRIVER_REQUESTS, strings.navRequests, Icons.Filled.LocalTaxi, "tab_driver_requests"),
                NavTabItem(AppRoutes.ROUTE_DRIVER_EARNINGS, strings.navEarnings, Icons.Filled.Payments, "tab_driver_earnings"),
                NavTabItem(AppRoutes.ROUTE_DRIVER_VERIFY, strings.navVerify, Icons.Filled.VerifiedUser, "tab_driver_verify"),
                NavTabItem(AppRoutes.ROUTE_SETTINGS, strings.navSettings, Icons.Filled.Settings, "tab_settings")
            )
            else -> listOf(
                NavTabItem(AppRoutes.ROUTE_PASSENGER_BOOK, strings.navBook, Icons.Filled.DirectionsCar, "tab_passenger_book"),
                NavTabItem(AppRoutes.ROUTE_PASSENGER_RIDES, strings.navRides, Icons.Filled.History, "tab_passenger_rides"),
                NavTabItem(AppRoutes.ROUTE_PASSENGER_WALLET, strings.navWallet, Icons.Filled.AccountBalanceWallet, "tab_passenger_wallet"),
                NavTabItem(AppRoutes.ROUTE_SETTINGS, strings.navSettings, Icons.Filled.Settings, "tab_settings")
            )
        }
    }

    val defaultRoute = navTabs.first().route
    val dashboardNavController = key(role) { rememberNavController() }
    val navBackStackEntry by dashboardNavController.currentBackStackEntryAsState()
    val currentDestination = navBackStackEntry?.destination
    val currentRoute = currentDestination?.route

    LaunchedEffect(role, currentRoute) {
        snackbarHostState.currentSnackbarData?.dismiss()
    }

    fun navigateToTab(route: String) {
        dashboardNavController.navigate(route) {
            popUpTo(dashboardNavController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    val roleLabel = when (role) {
        UserRole.DRIVER -> strings.roleDriverTitle
        else -> strings.rolePassengerTitle
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 700.dp

        Scaffold(
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            topBar = {
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    tonalElevation = 2.dp,
                    shadowElevation = 2.dp
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .statusBarsPadding()
                            .padding(horizontal = 16.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        ApniSawariLogo(
                            emblemSize = 38.dp,
                            onDarkSurface = false,
                            showSubtitle = false,
                            modifier = Modifier
                                .weight(1f)
                                .defaultMinSize(minHeight = 52.dp)
                                .testTag("owner_secret_logo_trigger")
                                .combinedClickable(
                                    onClick = {
                                        logoTapCount += 1
                                        if (logoTapCount >= 5) {
                                            logoTapCount = 0
                                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                            onSecretOwnerAccess()
                                        }
                                    },
                                    onLongClick = {
                                        logoTapCount = 0
                                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                        onSecretOwnerAccess()
                                    }
                                )
                                .padding(vertical = 4.dp)
                        )
                        Surface(
                            color = BrandBlack,
                            shape = RoundedCornerShape(50),
                            onClick = { navigateToTab(AppRoutes.ROUTE_SETTINGS) }
                        ) {
                            Text(
                                text = roleLabel,
                                style = MaterialTheme.typography.labelMedium,
                                color = BrandWhite,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                            )
                        }
                        if (state.isTestMode) {
                            Spacer(modifier = Modifier.width(6.dp))
                            DemoModePill()
                        }
                    }
                }
            },
            bottomBar = {
                if (!useRail) {
                    NavigationBar(
                        containerColor = MaterialTheme.colorScheme.surface,
                        modifier = Modifier.navigationBarsPadding()
                    ) {
                        navTabs.forEach { tab ->
                            val selected = currentDestination?.hierarchy?.any { it.route == tab.route } == true
                            NavigationBarItem(
                                selected = selected,
                                onClick = { navigateToTab(tab.route) },
                                icon = { Icon(tab.icon, contentDescription = tab.label) },
                                label = { Text(tab.label, maxLines = 1) },
                                modifier = Modifier.testTag(tab.testTag),
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = BrandDarkGreen,
                                    selectedTextColor = BrandDarkGreen,
                                    indicatorColor = BrandMintWash
                                )
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (useRail) {
                    NavigationRail(
                        containerColor = MaterialTheme.colorScheme.surface,
                        modifier = Modifier
                            .fillMaxHeight()
                            .navigationBarsPadding()
                    ) {
                        navTabs.forEach { tab ->
                            val selected = currentDestination?.hierarchy?.any { it.route == tab.route } == true
                            NavigationRailItem(
                                selected = selected,
                                onClick = { navigateToTab(tab.route) },
                                icon = { Icon(tab.icon, contentDescription = tab.label) },
                                label = { Text(tab.label, maxLines = 1) },
                                modifier = Modifier.testTag(tab.testTag),
                                colors = NavigationRailItemDefaults.colors(
                                    selectedIconColor = BrandDarkGreen,
                                    selectedTextColor = BrandDarkGreen,
                                    indicatorColor = BrandMintWash
                                )
                            )
                        }
                    }
                }

                Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                    key(role) {
                        NavHost(
                            navController = dashboardNavController,
                            startDestination = defaultRoute,
                            enterTransition = { EnterTransition.None },
                            exitTransition = { ExitTransition.None },
                            popEnterTransition = { EnterTransition.None },
                            popExitTransition = { ExitTransition.None }
                        ) {
                            composable(AppRoutes.ROUTE_PASSENGER_BOOK) {
                                PassengerHomeScreen(state = state, viewModel = viewModel)
                            }
                            composable(AppRoutes.ROUTE_PASSENGER_RIDES) {
                                PassengerRidesScreen(
                                    rides = state.passengerRides,
                                    isTestMode = state.isTestMode,
                                    onBookAgain = { ride ->
                                        viewModel.bookAgain(ride)
                                        navigateToTab(AppRoutes.ROUTE_PASSENGER_BOOK)
                                    }
                                )
                            }
                            composable(AppRoutes.ROUTE_PASSENGER_WALLET) {
                                WalletScreen(
                                    balancePkr = state.walletBalancePkr,
                                    transactions = state.walletTransactions,
                                    isTestMode = state.isTestMode,
                                    onTopUp = { amt, method ->
                                        viewModel.topUpTestWallet(amt, method, strings.fundsAddedToast)
                                    }
                                )
                            }

                            composable(AppRoutes.ROUTE_DRIVER_REQUESTS) {
                                DriverRequestsScreen(
                                    state = state,
                                    viewModel = viewModel,
                                    onGoToVerify = { navigateToTab(AppRoutes.ROUTE_DRIVER_VERIFY) },
                                    onGoToEarnings = { navigateToTab(AppRoutes.ROUTE_DRIVER_EARNINGS) }
                                )
                            }
                            composable(AppRoutes.ROUTE_DRIVER_EARNINGS) {
                                DriverEarningsScreen(
                                    driver = state.currentDriver,
                                    rides = state.driverCompletedRides,
                                    isTestMode = state.isTestMode,
                                    walletBalancePkr = state.walletBalancePkr,
                                    walletTransactions = state.walletTransactions,
                                    withdrawals = state.driverWithdrawals,
                                    settlementOverview = state.driverSettlementOverview,
                                    commissionPayments = state.driverCommissionPayments,
                                    onRequestWithdrawal = { amountPkr, methodLabel, accountRef ->
                                        viewModel.submitDriverWithdrawal(
                                            amountPkr = amountPkr,
                                            methodLabel = methodLabel,
                                            accountReference = accountRef,
                                            invalidInputMsg = strings.invalidDriverWithdrawalError,
                                            insufficientMsg = strings.insufficientDriverWalletError,
                                            submittedMsg = strings.withdrawalRequestedMsg
                                        )
                                    },
                                    onSubmitCommissionPayment = { opDate, amt, method, ref, proofUri, note ->
                                        val cs = strings.commissionSettlement
                                        viewModel.submitCommissionPayment(
                                            operatingDate = opDate,
                                            amountPkr = amt,
                                            method = method,
                                            referenceNumber = ref,
                                            proofUri = proofUri,
                                            driverNote = note,
                                            emptyRefErrorMsg = cs.emptyRefError,
                                            invalidAmountErrorMsg = cs.invalidAmountError,
                                            overpaymentErrorMsg = cs.overpaymentError,
                                            duplicateRefErrorMsg = cs.duplicateRefError,
                                            submittedMsg = cs.settlementSubmittedMsg,
                                            syncPendingMsg = cs.settlementSyncPendingMsg
                                        )
                                    },
                                    onRetrySyncPayment = { paymentId ->
                                        val cs = strings.commissionSettlement
                                        viewModel.retryPendingSyncPayment(
                                            paymentId = paymentId,
                                            submittedMsg = cs.settlementSubmittedMsg,
                                            syncPendingMsg = cs.settlementSyncPendingMsg
                                        )
                                    }
                                )
                            }
                            composable(AppRoutes.ROUTE_DRIVER_VERIFY) {
                                DriverVerificationScreen(
                                    currentDriver = state.currentDriver,
                                    isTestMode = state.isTestMode,
                                    viewModel = viewModel
                                )
                            }

                            composable(AppRoutes.ROUTE_SETTINGS) {
                                SettingsScreen(
                                    state = state,
                                    viewModel = viewModel,
                                    onSecretOwnerAccess = onSecretOwnerAccess,
                                    onSignOut = onSignOut
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun OwnerDashboardShell(
    state: ApniSawariUiState,
    viewModel: ApniSawariViewModel,
    onLogout: () -> Unit
) {
    val strings = LocalAppStrings.current
    val ownerData = state.ownerData
    if (ownerData == null) {
        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.Center
        ) {
            CircularProgressIndicator(color = BrandDarkGreen)
        }
        return
    }
    val snackbarHostState = remember { SnackbarHostState() }
    val ownerNavController = rememberNavController()
    val navBackStackEntry by ownerNavController.currentBackStackEntryAsState()
    val currentDestination = navBackStackEntry?.destination
    val currentRoute = currentDestination?.route

    BackHandler {
        if (currentRoute != null && currentRoute != AppRoutes.ROUTE_OWNER_OVERVIEW) {
            ownerNavController.navigate(AppRoutes.ROUTE_OWNER_OVERVIEW) {
                popUpTo(ownerNavController.graph.findStartDestination().id) { inclusive = false }
                launchSingleTop = true
            }
        } else {
            onLogout()
        }
    }

    LaunchedEffect(state.feedbackMessage) {
        val msg = state.feedbackMessage
        if (msg != null) {
            snackbarHostState.showSnackbar(msg)
            viewModel.clearFeedback()
        }
    }

    LaunchedEffect(currentRoute) {
        snackbarHostState.currentSnackbarData?.dismiss()
    }

    val ownerTabs = remember(strings) {
        listOf(
            NavTabItem(AppRoutes.ROUTE_OWNER_OVERVIEW, strings.navOverview, Icons.Filled.Dashboard, "tab_owner_overview"),
            NavTabItem(AppRoutes.ROUTE_OWNER_USERS, strings.navUsers, Icons.Filled.Group, "tab_owner_users"),
            NavTabItem(AppRoutes.ROUTE_OWNER_BOOKINGS, strings.navBookings, Icons.AutoMirrored.Filled.ReceiptLong, "tab_owner_bookings"),
            NavTabItem(AppRoutes.ROUTE_OWNER_WALLET, strings.navOwnerWallet, Icons.Filled.AccountBalanceWallet, "tab_owner_wallet")
        )
    }

    fun navigateToOwnerTab(route: String) {
        ownerNavController.navigate(route) {
            popUpTo(ownerNavController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 700.dp

        Scaffold(
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            topBar = {
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    tonalElevation = 2.dp,
                    shadowElevation = 2.dp
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .statusBarsPadding()
                            .padding(horizontal = 16.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        ApniSawariLogo(
                            emblemSize = 38.dp,
                            onDarkSurface = false,
                            showSubtitle = false,
                            modifier = Modifier.weight(1f)
                        )
                        ModeBadgePill(
                            label = if (state.isTestMode) strings.ownerDemoBadge else strings.ownerLiveBadge
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Surface(
                            color = BrandDangerContainer,
                            shape = RoundedCornerShape(50),
                            onClick = onLogout,
                            modifier = Modifier
                                .padding(vertical = 2.dp)
                                .testTag("owner_logout_button")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.Logout,
                                    contentDescription = strings.ownerLogoutButton,
                                    tint = BrandDanger,
                                    modifier = Modifier.width(16.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = strings.ownerLogoutButton,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = BrandDanger,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }
            },
            bottomBar = {
                if (!useRail) {
                    NavigationBar(
                        containerColor = MaterialTheme.colorScheme.surface,
                        modifier = Modifier.navigationBarsPadding()
                    ) {
                        ownerTabs.forEach { tab ->
                            val selected = currentDestination?.hierarchy?.any { it.route == tab.route } == true
                            NavigationBarItem(
                                selected = selected,
                                onClick = { navigateToOwnerTab(tab.route) },
                                icon = { Icon(tab.icon, contentDescription = tab.label) },
                                label = { Text(tab.label, maxLines = 1) },
                                modifier = Modifier.testTag(tab.testTag),
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = BrandDarkGreen,
                                    selectedTextColor = BrandDarkGreen,
                                    indicatorColor = BrandMintWash
                                )
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (useRail) {
                    NavigationRail(
                        containerColor = MaterialTheme.colorScheme.surface,
                        modifier = Modifier
                            .fillMaxHeight()
                            .navigationBarsPadding()
                    ) {
                        ownerTabs.forEach { tab ->
                            val selected = currentDestination?.hierarchy?.any { it.route == tab.route } == true
                            NavigationRailItem(
                                selected = selected,
                                onClick = { navigateToOwnerTab(tab.route) },
                                icon = { Icon(tab.icon, contentDescription = tab.label) },
                                label = { Text(tab.label, maxLines = 1) },
                                modifier = Modifier.testTag(tab.testTag),
                                colors = NavigationRailItemDefaults.colors(
                                    selectedIconColor = BrandDarkGreen,
                                    selectedTextColor = BrandDarkGreen,
                                    indicatorColor = BrandMintWash
                                )
                            )
                        }
                    }
                }

                Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                    NavHost(
                        navController = ownerNavController,
                        startDestination = AppRoutes.ROUTE_OWNER_OVERVIEW,
                        enterTransition = { EnterTransition.None },
                        exitTransition = { ExitTransition.None },
                        popEnterTransition = { EnterTransition.None },
                        popExitTransition = { ExitTransition.None }
                    ) {
                        composable(AppRoutes.ROUTE_OWNER_OVERVIEW) {
                            OwnerOverviewScreen(
                                state = state,
                                ownerData = ownerData,
                                onLogout = onLogout
                            )
                        }
                        composable(AppRoutes.ROUTE_OWNER_USERS) {
                            OwnerUsersScreen(
                                passengers = ownerData.passengers,
                                drivers = ownerData.drivers,
                                onApproveDriver = { viewModel.ownerApproveDriver(it) },
                                onRejectDriver = { viewModel.ownerRejectDriver(it) },
                                admins = ownerData.admins,
                                currentAdminEmail = state.currentUserEmail,
                                isTestMode = state.isTestMode,
                                onProvisionAdmin = { uid, email, displayName, active ->
                                    viewModel.ownerProvisionAdmin(
                                        uid = uid,
                                        email = email,
                                        displayName = displayName,
                                        active = active,
                                        invalidMsg = strings.adminInvalidInputError,
                                        successMsg = strings.adminProvisionedMsg
                                    )
                                }
                            )
                        }
                        composable(AppRoutes.ROUTE_OWNER_BOOKINGS) {
                            OwnerBookingsAndRatesScreen(
                                fareConfigs = state.fareConfigs,
                                rides = ownerData.rides,
                                isTestMode = state.isTestMode,
                                viewModel = viewModel
                            )
                        }
                        composable(AppRoutes.ROUTE_OWNER_WALLET) {
                            OwnerWalletScreen(
                                ownerData = ownerData,
                                viewModel = viewModel
                            )
                        }
                    }
                }
            }
        }
    }
}
