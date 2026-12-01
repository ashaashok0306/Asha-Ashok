package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.data.local.DriverEntity
import com.example.data.local.OwnerAuthManager
import com.example.data.local.FareConfigEntity
import com.example.data.local.OwnerWalletTransactionEntity
import com.example.data.local.PassengerEntity
import com.example.data.local.RideEntity
import com.example.data.remote.AdminUserDoc
import com.example.model.CommissionPaymentItem
import com.example.model.CommissionPaymentStatus
import com.example.model.OwnerBookingFilter
import com.example.model.OwnerDriverFilter
import com.example.model.OwnerSettlementProofFilter
import com.example.model.OwnerUsersTab
import com.example.model.OwnerWalletTab
import com.example.model.PaymentMethod
import com.example.model.RideStatus
import com.example.model.VehicleType
import com.example.model.VerificationStatus
import com.example.ui.components.ApniSawariEmblem
import com.example.ui.components.DemoModeBanner
import com.example.ui.components.LargeActionButton
import com.example.ui.i18n.LocalAppStrings
import com.example.ui.theme.BrandBlack
import com.example.ui.theme.BrandDanger
import com.example.ui.theme.BrandDangerContainer
import com.example.ui.theme.BrandDarkGreen
import com.example.ui.theme.BrandDeepGreen
import com.example.ui.theme.BrandGoldContainer
import com.example.ui.theme.BrandMintContainer
import com.example.ui.theme.BrandMintWash
import com.example.ui.theme.BrandSuccess
import com.example.ui.theme.BrandWhite
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.viewmodel.ApniSawariUiState
import com.example.ui.viewmodel.ApniSawariViewModel
import com.example.ui.viewmodel.OwnerDashboardData
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.max
import kotlin.math.roundToInt

@Composable
fun OwnerAccessScreen(
    currentUserEmail: String?,
    isVerifying: Boolean,
    feedbackMessage: String?,
    onClearFeedback: () -> Unit,
    onVerifyOwnerAccess: () -> Unit,
    onSwitchGoogleAccount: () -> Unit,
    onBack: () -> Unit
) {
    val strings = LocalAppStrings.current
    val snackbarHostState = remember { SnackbarHostState() }

    BackHandler(onBack = onBack)

    LaunchedEffect(feedbackMessage) {
        if (feedbackMessage != null) {
            snackbarHostState.showSnackbar(feedbackMessage)
            onClearFeedback()
        }
    }

    Scaffold(
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        containerColor = BrandBlack
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Brush.verticalGradient(listOf(BrandBlack, BrandDeepGreen, BrandBlack)))
                .padding(innerPadding)
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(20.dp)
        ) {
            IconButton(
                onClick = onBack,
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .size(48.dp)
                    .testTag("owner_access_back_button")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = strings.backButton,
                    tint = BrandWhite
                )
            }

            Card(
                modifier = Modifier
                    .align(Alignment.Center)
                    .widthIn(max = 460.dp)
                    .verticalScroll(rememberScrollState()),
                shape = RoundedCornerShape(24.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(2.dp, BrandDarkGreen)
            ) {
                Column(
                    modifier = Modifier.padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    ApniSawariEmblem(size = 64.dp, inverted = false)

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.AdminPanelSettings,
                            contentDescription = null,
                            tint = BrandDarkGreen
                        )
                        Text(
                            text = strings.ownerAccessTitle,
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    Text(
                        text = strings.ownerCloudSubtitle,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    Surface(
                        color = BrandMintWash,
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, BrandDarkGreen.copy(alpha = 0.4f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = strings.signedInAsLabel,
                                style = MaterialTheme.typography.labelSmall,
                                color = BrandDarkGreen,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = currentUserEmail ?: "Not signed in",
                                style = MaterialTheme.typography.bodyMedium,
                                fontFamily = JetBrainsMonoFontFamily,
                                fontWeight = FontWeight.SemiBold,
                                color = BrandBlack
                            )
                        }
                    }

                    LargeActionButton(
                        text = if (isVerifying) strings.signingInLabel else strings.ownerVerifyGoogleButton,
                        icon = Icons.Filled.LockOpen,
                        testTag = "owner_login_button",
                        onClick = { if (!isVerifying) onVerifyOwnerAccess() }
                    )

                    OutlinedButton(
                        onClick = onSwitchGoogleAccount,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("owner_switch_account_button"),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(strings.ownerSwitchGoogleButton, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }
    }
}

@Composable
fun OwnerOverviewScreen(
    state: ApniSawariUiState,
    ownerData: OwnerDashboardData,
    onLogout: () -> Unit
) {
    val strings = LocalAppStrings.current
    val allRides = ownerData.rides
    val completedRides = allRides.filter { it.status == RideStatus.COMPLETED.code }
    val activeRides = allRides.filter {
        it.status == RideStatus.DRIVER_ASSIGNED.code ||
            it.status == RideStatus.DRIVER_ARRIVED.code ||
            it.status == RideStatus.IN_PROGRESS.code
    }
    val pendingRides = allRides.filter { it.status == RideStatus.SEARCHING.code }
    val cancelledRides = allRides.filter { it.status == RideStatus.CANCELLED.code }

    val grossRevenue = completedRides.sumOf { it.farePkr }
    val totalCommission = completedRides.sumOf { (it.farePkr * 0.10).roundToInt() }
    val netDriverPayouts = grossRevenue - totalCommission
    val pendingDrivers = ownerData.drivers.count { it.verificationStatus == VerificationStatus.PENDING.code }
    val cashCommissionDue = ownerData.driverSettlementRows.sumOf { it.totalOutstandingPkr }
    val overdueDrivers = ownerData.driverSettlementRows.count { it.isSettlementBlocked || it.overdueOutstandingPkr > 0 }
    val pendingProofs = ownerData.commissionPayments.count {
        it.status == CommissionPaymentStatus.PENDING_VERIFICATION || it.status == CommissionPaymentStatus.DISPUTED
    }
    val cs = strings.commissionSettlement
    val maxVehicleRides = max(
        1,
        VehicleType.entries.maxOf { vt -> allRides.count { it.vehicleType == vt.id } }
    )

    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 600.dp)
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            DemoModeBanner(
                text = if (state.isTestMode) strings.ownerDemoBanner else strings.ownerLiveBanner
            )

            // Revenue & Commission Accounting Card
            Card(
                shape = RoundedCornerShape(22.dp),
                colors = CardDefaults.cardColors(containerColor = BrandBlack)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = strings.ownerSessionActive,
                            style = MaterialTheme.typography.labelLarge,
                            color = BrandMintContainer
                        )
                        Surface(
                            color = BrandDarkGreen,
                            shape = RoundedCornerShape(50)
                        ) {
                            Text(
                                text = if (state.isTestMode) strings.ownerDemoBadge else strings.ownerLiveBadge,
                                style = MaterialTheme.typography.labelSmall,
                                color = BrandWhite,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(strings.kpiGrossRevenue, style = MaterialTheme.typography.labelSmall, color = BrandWhite.copy(alpha = 0.72f))
                            Text(
                                "${strings.pkrPrefix} $grossRevenue",
                                style = MaterialTheme.typography.headlineSmall,
                                fontFamily = JetBrainsMonoFontFamily,
                                fontWeight = FontWeight.Bold,
                                color = BrandWhite
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(strings.kpiCommission, style = MaterialTheme.typography.labelSmall, color = BrandMintContainer)
                            Text(
                                "${strings.pkrPrefix} $totalCommission",
                                style = MaterialTheme.typography.headlineSmall,
                                fontFamily = JetBrainsMonoFontFamily,
                                fontWeight = FontWeight.Bold,
                                color = BrandMintContainer
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(strings.kpiNetDrivers, style = MaterialTheme.typography.labelSmall, color = BrandWhite.copy(alpha = 0.72f))
                            Text(
                                "${strings.pkrPrefix} $netDriverPayouts",
                                style = MaterialTheme.typography.titleMedium,
                                fontFamily = JetBrainsMonoFontFamily,
                                fontWeight = FontWeight.Bold,
                                color = BrandWhite
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(strings.ownerWalletTitle, style = MaterialTheme.typography.labelSmall, color = BrandWhite.copy(alpha = 0.72f))
                            Text(
                                "${strings.pkrPrefix} ${ownerData.ownerWalletBalancePkr}",
                                style = MaterialTheme.typography.titleMedium,
                                fontFamily = JetBrainsMonoFontFamily,
                                fontWeight = FontWeight.Bold,
                                color = BrandWhite
                            )
                        }
                    }
                }
            }

            // Booking Status Breakdown Grid
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OwnerKpiCard(
                    title = strings.kpiTotalRides,
                    value = "${allRides.size}",
                    containerColor = MaterialTheme.colorScheme.surface,
                    textColor = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f)
                )
                OwnerKpiCard(
                    title = strings.kpiCompletedRides,
                    value = "${completedRides.size}",
                    containerColor = BrandMintWash,
                    textColor = BrandBlack,
                    modifier = Modifier.weight(1f)
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OwnerKpiCard(
                    title = strings.kpiActiveRides,
                    value = "${activeRides.size}",
                    containerColor = BrandDarkGreen,
                    textColor = BrandWhite,
                    modifier = Modifier.weight(1f)
                )
                OwnerKpiCard(
                    title = strings.kpiPendingRides,
                    value = "${pendingRides.size}",
                    containerColor = BrandGoldContainer,
                    textColor = BrandBlack,
                    modifier = Modifier.weight(1f)
                )
                OwnerKpiCard(
                    title = strings.kpiCancelledRides,
                    value = "${cancelledRides.size}",
                    containerColor = BrandDangerContainer,
                    textColor = BrandBlack,
                    modifier = Modifier.weight(1f)
                )
            }

            // Registered Users Summary
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OwnerKpiCard(
                    title = strings.kpiRegisteredPassengers,
                    value = "${ownerData.passengers.size}",
                    containerColor = MaterialTheme.colorScheme.surface,
                    textColor = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f)
                )
                OwnerKpiCard(
                    title = strings.kpiRegisteredDrivers,
                    value = "${ownerData.drivers.size}",
                    containerColor = MaterialTheme.colorScheme.surface,
                    textColor = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f)
                )
                OwnerKpiCard(
                    title = strings.kpiPendingDrivers,
                    value = "$pendingDrivers",
                    containerColor = BrandGoldContainer,
                    textColor = BrandBlack,
                    modifier = Modifier.weight(1f)
                )
            }

            // Daily Cash Commission & Settlement KPIs
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OwnerKpiCard(
                    title = cs.ownerKpiCashCommissionDue,
                    value = "${strings.pkrPrefix} $cashCommissionDue",
                    containerColor = if (cashCommissionDue > 0) BrandGoldContainer else BrandMintWash,
                    textColor = BrandBlack,
                    modifier = Modifier.weight(1.2f)
                )
                OwnerKpiCard(
                    title = cs.ownerKpiOverdueDrivers,
                    value = "$overdueDrivers",
                    containerColor = if (overdueDrivers > 0) BrandDangerContainer else MaterialTheme.colorScheme.surface,
                    textColor = BrandBlack,
                    modifier = Modifier.weight(0.9f)
                )
                OwnerKpiCard(
                    title = cs.ownerKpiPendingProofs,
                    value = "$pendingProofs",
                    containerColor = if (pendingProofs > 0) BrandGoldContainer else MaterialTheme.colorScheme.surface,
                    textColor = BrandBlack,
                    modifier = Modifier.weight(0.9f)
                )
            }

            // Vehicle Category Breakdown
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = strings.ridesByVehicle,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    VehicleType.entries.forEach { vt ->
                        val count = allRides.count { it.vehicleType == vt.id }
                        val fraction = if (allRides.isEmpty()) 0f else count.toFloat() / maxVehicleRides.toFloat()
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Image(
                                painter = painterResource(id = vt.photoRes),
                                contentDescription = strings.vehicleTitle(vt),
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .size(44.dp)
                                    .clip(RoundedCornerShape(10.dp))
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(strings.vehicleTitle(vt), style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                                    Text("$count", fontFamily = JetBrainsMonoFontFamily, fontWeight = FontWeight.Bold)
                                }
                                Spacer(modifier = Modifier.height(4.dp))
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(10.dp)
                                        .clip(RoundedCornerShape(50))
                                        .background(BrandMintWash)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth(fraction.coerceIn(if (count == 0) 0f else 0.08f, 1f))
                                            .fillMaxHeight()
                                            .clip(RoundedCornerShape(50))
                                            .background(BrandDarkGreen)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            OutlinedButton(
                onClick = onLogout,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("owner_overview_logout_button"),
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.5.dp, BrandDanger)
            ) {
                Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = null, tint = BrandDanger)
                Spacer(modifier = Modifier.width(8.dp))
                Text(strings.ownerLogoutButton, color = BrandDanger, fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
private fun OwnerKpiCard(
    title: String,
    value: String,
    containerColor: Color,
    textColor: Color,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier,
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = containerColor),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.4f))
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelSmall,
                color = textColor.copy(alpha = 0.8f),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = value,
                style = MaterialTheme.typography.titleLarge,
                fontFamily = JetBrainsMonoFontFamily,
                fontWeight = FontWeight.Bold,
                color = textColor
            )
        }
    }
}

@Composable
fun OwnerUsersScreen(
    passengers: List<PassengerEntity>,
    drivers: List<DriverEntity>,
    onApproveDriver: (Long) -> Unit,
    onRejectDriver: (Long) -> Unit,
    admins: List<AdminUserDoc> = emptyList(),
    currentAdminEmail: String? = null,
    isTestMode: Boolean = false,
    onProvisionAdmin: (uid: String, email: String, displayName: String, active: Boolean) -> Unit = { _, _, _, _ -> }
) {
    val strings = LocalAppStrings.current
    var activeTab by remember { mutableStateOf(OwnerUsersTab.DRIVERS) }
    var driverFilter by remember { mutableStateOf(OwnerDriverFilter.ALL) }
    var adminUidInput by remember { mutableStateOf("") }
    var adminEmailInput by remember { mutableStateOf("") }
    var adminNameInput by remember { mutableStateOf("") }
    val dateFormat = remember { SimpleDateFormat("dd MMM yyyy", Locale.getDefault()) }

    val filteredDrivers = remember(drivers, driverFilter) {
        when (driverFilter) {
            OwnerDriverFilter.ALL -> drivers
            OwnerDriverFilter.PENDING -> drivers.filter { it.verificationStatus == VerificationStatus.PENDING.code }
            OwnerDriverFilter.APPROVED -> drivers.filter { it.verificationStatus == VerificationStatus.APPROVED.code }
            OwnerDriverFilter.REJECTED -> drivers.filter { it.verificationStatus == VerificationStatus.REJECTED.code }
        }
    }

    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .widthIn(max = 600.dp)
                .fillMaxSize()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(
                        selected = activeTab == OwnerUsersTab.DRIVERS,
                        onClick = { activeTab = OwnerUsersTab.DRIVERS },
                        leadingIcon = { Icon(Icons.Filled.DirectionsCar, contentDescription = null) },
                        label = { Text("${strings.driversSubtab} (${drivers.size})") },
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("owner_users_drivers_tab"),
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = BrandDarkGreen,
                            selectedLabelColor = BrandWhite,
                            selectedLeadingIconColor = BrandWhite
                        )
                    )
                    FilterChip(
                        selected = activeTab == OwnerUsersTab.PASSENGERS,
                        onClick = { activeTab = OwnerUsersTab.PASSENGERS },
                        leadingIcon = { Icon(Icons.Filled.Person, contentDescription = null) },
                        label = { Text("${strings.passengersSubtab} (${passengers.size})") },
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("owner_users_passengers_tab"),
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = BrandDarkGreen,
                            selectedLabelColor = BrandWhite,
                            selectedLeadingIconColor = BrandWhite
                        )
                    )
                    FilterChip(
                        selected = activeTab == OwnerUsersTab.ADMINS,
                        onClick = { activeTab = OwnerUsersTab.ADMINS },
                        leadingIcon = { Icon(Icons.Filled.AdminPanelSettings, contentDescription = null) },
                        label = { Text("${strings.adminsSubtab} (${admins.size})") },
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("owner_users_admins_tab"),
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = BrandDarkGreen,
                            selectedLabelColor = BrandWhite,
                            selectedLeadingIconColor = BrandWhite
                        )
                    )
                }
            }

            if (activeTab == OwnerUsersTab.DRIVERS) {
                item {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OwnerDriverFilter.entries.forEach { f ->
                            val label = when (f) {
                                OwnerDriverFilter.ALL -> strings.filterAll
                                OwnerDriverFilter.PENDING -> strings.filterPending
                                OwnerDriverFilter.APPROVED -> strings.filterApproved
                                OwnerDriverFilter.REJECTED -> strings.filterRejected
                            }
                            FilterChip(
                                selected = driverFilter == f,
                                onClick = { driverFilter = f },
                                label = { Text(label) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = BrandBlack,
                                    selectedLabelColor = BrandWhite
                                )
                            )
                        }
                    }
                }

                if (filteredDrivers.isEmpty()) {
                    item {
                        Card(
                            shape = RoundedCornerShape(16.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                        ) {
                            Text(
                                text = strings.noDriversRegistered,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(20.dp)
                            )
                        }
                    }
                } else {
                    items(filteredDrivers, key = { it.id }) { drv ->
                        val vt = VehicleType.fromId(drv.vehicleType)
                        val status = VerificationStatus.fromCode(drv.verificationStatus)
                        Card(
                            shape = RoundedCornerShape(18.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    if (drv.photoUri.isNotBlank()) {
                                        AsyncImage(
                                            model = Uri.parse(drv.photoUri),
                                            contentDescription = drv.vehicleModel,
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier
                                                .size(width = 72.dp, height = 56.dp)
                                                .clip(RoundedCornerShape(12.dp))
                                        )
                                    } else {
                                        Image(
                                            painter = painterResource(id = vt.photoRes),
                                            contentDescription = drv.vehicleModel,
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier
                                                .size(width = 72.dp, height = 56.dp)
                                                .clip(RoundedCornerShape(12.dp))
                                        )
                                    }
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(drv.fullName, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                        Text("${drv.phone} • ${drv.city}", style = MaterialTheme.typography.bodySmall)
                                        Text(
                                            "${strings.vehicleTitle(vt)}: ${drv.vehicleModel} (${drv.plateNumber})",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = BrandDarkGreen,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                        Text(
                                            "CNIC: ${drv.cnic} | Lic: ${drv.licenseNumber}",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontFamily = JetBrainsMonoFontFamily
                                        )
                                        Text(
                                            "${strings.tripsDone}: ${drv.totalTrips} • ${strings.pkrPrefix} ${drv.earningsPkr}",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontFamily = JetBrainsMonoFontFamily,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Surface(
                                        color = when (status) {
                                            VerificationStatus.APPROVED -> BrandMintWash
                                            VerificationStatus.PENDING -> BrandGoldContainer
                                            VerificationStatus.REJECTED -> BrandDangerContainer
                                        },
                                        shape = RoundedCornerShape(50)
                                    ) {
                                        Text(
                                            text = strings.verificationLabel(status),
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = BrandBlack,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                        )
                                    }
                                }

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Button(
                                        onClick = { onApproveDriver(drv.id) },
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(48.dp)
                                            .testTag("approve_driver_${drv.id}"),
                                        shape = RoundedCornerShape(12.dp),
                                        colors = ButtonDefaults.buttonColors(containerColor = BrandDarkGreen)
                                    ) {
                                        Icon(Icons.Filled.Check, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(strings.approveButton)
                                    }
                                    OutlinedButton(
                                        onClick = { onRejectDriver(drv.id) },
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(48.dp)
                                            .testTag("reject_driver_${drv.id}"),
                                        shape = RoundedCornerShape(12.dp)
                                    ) {
                                        Icon(Icons.Filled.Close, contentDescription = null, tint = BrandDanger, modifier = Modifier.size(18.dp))
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(strings.rejectButton, color = BrandDanger)
                                    }
                                }
                            }
                        }
                    }
                }
            } else if (activeTab == OwnerUsersTab.PASSENGERS) {
                if (passengers.isEmpty()) {
                    item {
                        Card(
                            shape = RoundedCornerShape(16.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                        ) {
                            Text(
                                text = strings.noPassengersRegistered,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(20.dp)
                            )
                        }
                    }
                } else {
                    items(passengers, key = { it.id }) { pax ->
                        Card(
                            shape = RoundedCornerShape(16.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Surface(
                                    color = BrandMintWash,
                                    shape = CircleShape,
                                    modifier = Modifier.size(44.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(Icons.Filled.Person, contentDescription = null, tint = BrandDarkGreen)
                                    }
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(pax.fullName, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                    val phonePart = if (pax.phone.isNotBlank()) "${pax.phone} • " else ""
                                    Text("$phonePart${pax.city}", style = MaterialTheme.typography.bodySmall)
                                    Text(
                                        "${strings.kpiTotalRides}: ${pax.totalRides} • ${dateFormat.format(Date(pax.createdAt))}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Text(
                                    text = "${strings.pkrPrefix} ${pax.totalSpentPkr}",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    color = BrandDarkGreen
                                )
                            }
                        }
                    }
                }
            } else {
                item {
                    Card(
                        shape = RoundedCornerShape(18.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.5.dp, BrandDarkGreen.copy(alpha = 0.6f))
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(Icons.Filled.AdminPanelSettings, contentDescription = null, tint = BrandDarkGreen)
                                Text(
                                    text = strings.addOwnerAdminTitle,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            if (isTestMode) {
                                DemoModeBanner(text = strings.ownerCloudNotice)
                            }
                            OutlinedTextField(
                                value = adminUidInput,
                                onValueChange = { adminUidInput = it },
                                label = { Text(strings.adminUidLabel) },
                                singleLine = true,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("admin_uid_input")
                            )
                            OutlinedTextField(
                                value = adminEmailInput,
                                onValueChange = { adminEmailInput = it },
                                label = { Text(strings.adminEmailLabel) },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                                singleLine = true,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("admin_email_input")
                            )
                            OutlinedTextField(
                                value = adminNameInput,
                                onValueChange = { adminNameInput = it },
                                label = { Text(strings.adminNameLabel) },
                                singleLine = true,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("admin_name_input")
                            )
                            Button(
                                onClick = {
                                    onProvisionAdmin(adminUidInput, adminEmailInput, adminNameInput, true)
                                    if (adminUidInput.isNotBlank() && adminEmailInput.contains("@") && adminNameInput.isNotBlank()) {
                                        adminUidInput = ""
                                        adminEmailInput = ""
                                        adminNameInput = ""
                                    }
                                },
                                enabled = !isTestMode,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("provision_admin_button"),
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = BrandDarkGreen)
                            ) {
                                Icon(Icons.Filled.Save, contentDescription = null)
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(strings.provisionAdminButton, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }

                items(admins, key = { it.id.ifBlank { it.uid } }) { admin ->
                    val targetUid = admin.uid.ifBlank { admin.id }
                    val isSelfOrPrimary = admin.email.equals("ashaashok030622@gmail.com", ignoreCase = true) ||
                        (!currentAdminEmail.isNullOrBlank() && admin.email.equals(currentAdminEmail, ignoreCase = true))
                    Card(
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = admin.displayName.ifBlank { admin.email },
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = admin.email,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Text(
                                        text = "UID: $targetUid",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontFamily = JetBrainsMonoFontFamily,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Surface(
                                    color = if (admin.active) BrandMintWash else BrandDangerContainer,
                                    shape = RoundedCornerShape(50)
                                ) {
                                    Text(
                                        text = if (admin.active) strings.adminActiveLabel else strings.adminInactiveLabel,
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = BrandBlack,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                    )
                                }
                            }
                            if (!isSelfOrPrimary && !isTestMode) {
                                OutlinedButton(
                                    onClick = {
                                        onProvisionAdmin(targetUid, admin.email, admin.displayName.ifBlank { "Owner Admin" }, !admin.active)
                                    },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(48.dp)
                                        .testTag("toggle_admin_$targetUid"),
                                    shape = RoundedCornerShape(12.dp)
                                ) {
                                    Text(
                                        text = if (admin.active) strings.adminDeactivateButton else strings.adminActivateButton,
                                        color = if (admin.active) BrandDanger else BrandDarkGreen,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun OwnerBookingsAndRatesScreen(
    fareConfigs: Map<VehicleType, FareConfigEntity>,
    rides: List<RideEntity>,
    isTestMode: Boolean,
    viewModel: ApniSawariViewModel
) {
    val strings = LocalAppStrings.current
    var selectedFilter by remember { mutableStateOf(OwnerBookingFilter.ALL) }
    val dateFormat = remember { SimpleDateFormat("dd MMM, hh:mm a", Locale.getDefault()) }

    val filteredRides = remember(rides, selectedFilter) {
        when (selectedFilter) {
            OwnerBookingFilter.ALL -> rides
            OwnerBookingFilter.PENDING -> rides.filter { it.status == RideStatus.SEARCHING.code }
            OwnerBookingFilter.ACTIVE -> rides.filter {
                it.status == RideStatus.DRIVER_ASSIGNED.code ||
                    it.status == RideStatus.DRIVER_ARRIVED.code ||
                    it.status == RideStatus.IN_PROGRESS.code
            }
            OwnerBookingFilter.COMPLETED -> rides.filter { it.status == RideStatus.COMPLETED.code }
            OwnerBookingFilter.CANCELLED -> rides.filter { it.status == RideStatus.CANCELLED.code }
        }
    }

    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .widthIn(max = 600.dp)
                .fillMaxSize()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Text(
                    text = strings.allPlatformTrips,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
            }

            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OwnerBookingFilter.entries.forEach { filter ->
                        FilterChip(
                            selected = selectedFilter == filter,
                            onClick = { selectedFilter = filter },
                            label = { Text(strings.bookingFilterLabel(filter)) },
                            modifier = Modifier.testTag("owner_filter_${filter.name}"),
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = BrandDarkGreen,
                                selectedLabelColor = BrandWhite
                            )
                        )
                    }
                }
            }

            if (filteredRides.isEmpty()) {
                item {
                    Card(
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                    ) {
                        Text(
                            text = strings.noBookingsFound,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(20.dp)
                        )
                    }
                }
            } else {
                items(filteredRides, key = { it.id }) { ride ->
                    val status = RideStatus.fromCode(ride.status)
                    val vt = VehicleType.fromId(ride.vehicleType)
                    val commission = (ride.farePkr * 0.10).roundToInt()
                    Card(
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "#${ride.id} • ${strings.vehicleTitle(vt)} • ${ride.distanceKm} ${strings.kmUnit}",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontWeight = FontWeight.Bold
                                )
                                Surface(
                                    color = when (status) {
                                        RideStatus.COMPLETED -> BrandMintWash
                                        RideStatus.CANCELLED -> BrandDangerContainer
                                        RideStatus.SEARCHING -> BrandGoldContainer
                                        else -> BrandMintContainer
                                    },
                                    shape = RoundedCornerShape(50)
                                ) {
                                    Text(
                                        text = strings.statusLabel(status),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = BrandBlack,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                    )
                                }
                            }
                            Text(
                                text = "${ride.pickup} → ${ride.dropoff}",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "${strings.bookingAsLabel}: ${ride.passengerName}" +
                                    if (ride.driverName.isNotBlank()) " • Driver: ${ride.driverName} (${ride.driverPlate})" else "",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "${strings.paymentLabel(PaymentMethod.fromCode(ride.paymentMethod), isTestMode)} • ${dateFormat.format(Date(ride.createdAt))}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = "${strings.pkrPrefix} ${ride.farePkr} (${strings.commissionPerRideLabel}: $commission)",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    color = BrandDarkGreen
                                )
                            }
                        }
                    }
                }
            }

            item {
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = strings.fareConfigTitle,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
            }
            items(VehicleType.entries, key = { it.id }) { vt ->
                val cfg = fareConfigs[vt] ?: FareConfigEntity(vt.id, 100, 30, 140)
                var baseText by remember(cfg.baseFarePkr) { mutableStateOf(cfg.baseFarePkr.toString()) }
                var perKmText by remember(cfg.perKmPkr) { mutableStateOf(cfg.perKmPkr.toString()) }

                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(strings.vehicleTitle(vt), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            OutlinedTextField(
                                value = baseText,
                                onValueChange = { baseText = it.filter(Char::isDigit) },
                                label = { Text(strings.baseFareLabel) },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                            OutlinedTextField(
                                value = perKmText,
                                onValueChange = { perKmText = it.filter(Char::isDigit) },
                                label = { Text(strings.perKmLabel) },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                            Button(
                                onClick = {
                                    val base = baseText.toIntOrNull() ?: cfg.baseFarePkr
                                    val km = perKmText.toIntOrNull() ?: cfg.perKmPkr
                                    viewModel.ownerUpdateFareRate(vt, base, km, strings.ratesSavedMsg)
                                },
                                modifier = Modifier.height(52.dp),
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = BrandDarkGreen)
                            ) {
                                Icon(Icons.Filled.Save, contentDescription = strings.saveRatesButton)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun OwnerWalletScreen(
    ownerData: OwnerDashboardData,
    viewModel: ApniSawariViewModel
) {
    val strings = LocalAppStrings.current
    val cs = strings.commissionSettlement
    val dateFormat = remember { SimpleDateFormat("dd MMM, hh:mm a", Locale.getDefault()) }
    var activeTab by remember {
        mutableStateOf(
            if (ownerData.commissionPayments.any {
                    it.status == CommissionPaymentStatus.PENDING_VERIFICATION ||
                        it.status == CommissionPaymentStatus.DISPUTED
                } || ownerData.driverSettlementRows.any { it.isSettlementBlocked }
            ) {
                OwnerWalletTab.SETTLEMENTS
            } else {
                OwnerWalletTab.WALLET
            }
        )
    }
    var proofFilter by remember { mutableStateOf(OwnerSettlementProofFilter.PENDING) }
    var disputeTargetPayment by remember { mutableStateOf<CommissionPaymentItem?>(null) }
    var disputeNoteInput by remember { mutableStateOf("") }

    var withdrawAmountText by remember { mutableStateOf("") }
    var ownerAccountReference by remember { mutableStateOf("") }
    var selectedMethod by remember { mutableStateOf("Bank Transfer") }
    val totalEarned = ownerData.ownerWalletTransactions.filter { it.isCredit }.sumOf { it.amountPkr }
    val totalWithdrawn = ownerData.ownerWalletTransactions.filter { !it.isCredit }.sumOf { it.amountPkr }

    val filteredProofs = remember(ownerData.commissionPayments, proofFilter) {
        when (proofFilter) {
            OwnerSettlementProofFilter.PENDING -> ownerData.commissionPayments.filter {
                it.status == CommissionPaymentStatus.PENDING_VERIFICATION
            }
            OwnerSettlementProofFilter.DISPUTED -> ownerData.commissionPayments.filter {
                it.status == CommissionPaymentStatus.DISPUTED
            }
            OwnerSettlementProofFilter.VERIFIED -> ownerData.commissionPayments.filter {
                it.status == CommissionPaymentStatus.VERIFIED
            }
            OwnerSettlementProofFilter.ALL -> ownerData.commissionPayments
        }
    }

    if (disputeTargetPayment != null) {
        AlertDialog(
            onDismissRequest = { disputeTargetPayment = null },
            title = { Text(cs.disputeDialogTitle, fontWeight = FontWeight.Bold) },
            text = {
                OutlinedTextField(
                    value = disputeNoteInput,
                    onValueChange = { disputeNoteInput = it },
                    label = { Text(cs.disputeNoteLabel) },
                    singleLine = false,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("owner_dispute_note_input")
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        val target = disputeTargetPayment
                        if (target != null) {
                            viewModel.ownerReviewCommissionPayment(
                                payment = target,
                                nextStatus = CommissionPaymentStatus.DISPUTED,
                                adminNote = disputeNoteInput.ifBlank { cs.statusDisputed },
                                updatedMsg = cs.settlementUpdatedMsg
                            )
                        }
                        disputeNoteInput = ""
                        disputeTargetPayment = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = BrandDanger),
                    modifier = Modifier.testTag("confirm_dispute_button")
                ) {
                    Text(cs.confirmDisputeButton, color = BrandWhite)
                }
            },
            dismissButton = {
                TextButton(onClick = { disputeTargetPayment = null }) {
                    Text(strings.closeButton)
                }
            }
        )
    }

    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .widthIn(max = 600.dp)
                .fillMaxSize()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                Card(
                    shape = RoundedCornerShape(24.dp),
                    colors = CardDefaults.cardColors(containerColor = BrandBlack)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(Brush.linearGradient(listOf(BrandBlack, BrandDeepGreen, BrandDarkGreen)))
                            .padding(22.dp)
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = strings.ownerWalletTitle,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = BrandMintContainer
                                )
                                Icon(
                                    imageVector = Icons.Filled.AccountBalanceWallet,
                                    contentDescription = null,
                                    tint = BrandWhite
                                )
                            }
                            Text(
                                text = "${strings.pkrPrefix} ${ownerData.ownerWalletBalancePkr}",
                                style = MaterialTheme.typography.displaySmall,
                                fontFamily = JetBrainsMonoFontFamily,
                                fontWeight = FontWeight.Bold,
                                color = BrandWhite,
                                modifier = Modifier.testTag("owner_wallet_balance_text")
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column {
                                    Text(strings.ownerCommissionEarned, style = MaterialTheme.typography.labelSmall, color = BrandWhite.copy(alpha = 0.72f))
                                    Text("${strings.pkrPrefix} $totalEarned", style = MaterialTheme.typography.titleMedium, fontFamily = JetBrainsMonoFontFamily, color = BrandMintContainer, fontWeight = FontWeight.Bold)
                                }
                                Column {
                                    Text(strings.ownerWithdrawnTotal, style = MaterialTheme.typography.labelSmall, color = BrandWhite.copy(alpha = 0.72f))
                                    Text("${strings.pkrPrefix} $totalWithdrawn", style = MaterialTheme.typography.titleMedium, fontFamily = JetBrainsMonoFontFamily, color = BrandWhite, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }
            }

            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(
                        selected = activeTab == OwnerWalletTab.SETTLEMENTS,
                        onClick = { activeTab = OwnerWalletTab.SETTLEMENTS },
                        label = { Text(cs.ownerTabSettlements) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("owner_wallet_tab_settlements"),
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = BrandDarkGreen,
                            selectedLabelColor = BrandWhite
                        )
                    )
                    FilterChip(
                        selected = activeTab == OwnerWalletTab.WALLET,
                        onClick = { activeTab = OwnerWalletTab.WALLET },
                        label = { Text(cs.ownerTabWallet) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("owner_wallet_tab_wallet"),
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = BrandDarkGreen,
                            selectedLabelColor = BrandWhite
                        )
                    )
                }
            }

            if (activeTab == OwnerWalletTab.SETTLEMENTS) {
                item {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        val filters = listOf(
                            OwnerSettlementProofFilter.PENDING to strings.filterPending,
                            OwnerSettlementProofFilter.DISPUTED to cs.filterDisputed,
                            OwnerSettlementProofFilter.VERIFIED to cs.statusVerifiedSettled,
                            OwnerSettlementProofFilter.ALL to strings.filterAll
                        )
                        filters.forEach { (filter, label) ->
                            FilterChip(
                                selected = proofFilter == filter,
                                onClick = { proofFilter = filter },
                                label = { Text(label) },
                                modifier = Modifier.testTag("owner_proof_filter_${filter.name.lowercase()}"),
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = BrandBlack,
                                    selectedLabelColor = BrandWhite
                                )
                            )
                        }
                    }
                }

                if (filteredProofs.isEmpty()) {
                    item {
                        Card(
                            shape = RoundedCornerShape(16.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                        ) {
                            Text(
                                text = cs.noProofsInFilter,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(18.dp)
                            )
                        }
                    }
                } else {
                    items(filteredProofs, key = { "proof_${it.paymentId}" }) { pay ->
                        val badgeColor = when (pay.status) {
                            CommissionPaymentStatus.VERIFIED -> BrandMintWash
                            CommissionPaymentStatus.DISPUTED,
                            CommissionPaymentStatus.REJECTED -> BrandDangerContainer
                            else -> BrandGoldContainer
                        }
                        Card(
                            shape = RoundedCornerShape(16.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            border = BorderStroke(1.5.dp, if (pay.status == CommissionPaymentStatus.PENDING_VERIFICATION) BrandDarkGreen else MaterialTheme.colorScheme.outline)
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "${pay.driverName} (${pay.driverPlate})",
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold
                                        )
                                        Text(
                                            text = "${strings.settlementMethodLabel(pay.method)} • ${pay.operatingDate}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        Text(
                                            text = "Ref: ${pay.referenceNumber} • ${dateFormat.format(Date(pay.createdAtMillis))}",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontFamily = JetBrainsMonoFontFamily,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                        Text(
                                            text = "${strings.pkrPrefix} ${pay.amountPkr}",
                                            style = MaterialTheme.typography.titleMedium,
                                            fontFamily = JetBrainsMonoFontFamily,
                                            fontWeight = FontWeight.Bold,
                                            color = BrandDarkGreen
                                        )
                                        Surface(color = badgeColor, shape = RoundedCornerShape(50)) {
                                            Text(
                                                text = strings.paymentStatusLabel(pay.status),
                                                style = MaterialTheme.typography.labelSmall,
                                                color = BrandBlack,
                                                fontWeight = FontWeight.Bold,
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                            )
                                        }
                                    }
                                }

                                if (!pay.proofUri.isNullOrBlank()) {
                                    AsyncImage(
                                        model = Uri.parse(pay.proofUri),
                                        contentDescription = cs.receiptAttachedLabel,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(140.dp)
                                            .clip(RoundedCornerShape(12.dp))
                                    )
                                }

                                if (!pay.driverNote.isNullOrBlank()) {
                                    Text(
                                        text = pay.driverNote,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }

                                if (!pay.adminNote.isNullOrBlank()) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Icon(Icons.Filled.Warning, contentDescription = null, tint = BrandDanger, modifier = Modifier.size(16.dp))
                                        Text(
                                            text = pay.adminNote,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = BrandDanger
                                        )
                                    }
                                }

                                if (pay.status != CommissionPaymentStatus.VERIFIED) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Button(
                                            onClick = {
                                                viewModel.ownerReviewCommissionPayment(
                                                    payment = pay,
                                                    nextStatus = CommissionPaymentStatus.VERIFIED,
                                                    adminNote = null,
                                                    updatedMsg = cs.settlementUpdatedMsg
                                                )
                                            },
                                            modifier = Modifier
                                                .weight(1.3f)
                                                .height(48.dp)
                                                .testTag("verify_commission_payment_${pay.paymentId}"),
                                            shape = RoundedCornerShape(10.dp),
                                            colors = ButtonDefaults.buttonColors(containerColor = BrandDarkGreen)
                                        ) {
                                            Icon(Icons.Filled.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Text(cs.verifyAndUnlockButton, fontWeight = FontWeight.Bold)
                                        }
                                        OutlinedButton(
                                            onClick = {
                                                disputeNoteInput = ""
                                                disputeTargetPayment = pay
                                            },
                                            modifier = Modifier
                                                .weight(1f)
                                                .height(48.dp)
                                                .testTag("dispute_commission_payment_${pay.paymentId}"),
                                            shape = RoundedCornerShape(10.dp)
                                        ) {
                                            Text(cs.disputeButton, fontWeight = FontWeight.SemiBold)
                                        }
                                        OutlinedButton(
                                            onClick = {
                                                viewModel.ownerReviewCommissionPayment(
                                                    payment = pay,
                                                    nextStatus = CommissionPaymentStatus.REJECTED,
                                                    adminNote = strings.filterRejected,
                                                    updatedMsg = cs.settlementUpdatedMsg
                                                )
                                            },
                                            modifier = Modifier
                                                .height(48.dp)
                                                .testTag("reject_commission_payment_${pay.paymentId}"),
                                            shape = RoundedCornerShape(10.dp)
                                        ) {
                                            Icon(Icons.Filled.Close, contentDescription = strings.rejectButton, tint = BrandDanger)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                item {
                    Text(
                        text = cs.perDriverDailySummaryTitle,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                }

                if (ownerData.driverSettlementRows.isEmpty()) {
                    item {
                        Card(
                            shape = RoundedCornerShape(16.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                        ) {
                            Text(
                                text = strings.noDriversRegistered,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(18.dp)
                            )
                        }
                    }
                } else {
                    items(ownerData.driverSettlementRows, key = { "drv_row_${it.driverUid}" }) { row ->
                        Card(
                            shape = RoundedCornerShape(16.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            border = BorderStroke(
                                1.5.dp,
                                if (row.isSettlementBlocked) BrandDanger else MaterialTheme.colorScheme.outline
                            )
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "${row.driverName} • ${row.driverPlate}",
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold
                                        )
                                        Text(
                                            text = "${strings.tripsDone}: ${row.totalRides} • ${cs.totalCashCollectedLabel}: ${strings.pkrPrefix} ${row.totalCashCollectedPkr}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Surface(
                                        color = if (row.isSettlementBlocked) BrandDangerContainer else BrandMintWash,
                                        shape = RoundedCornerShape(50)
                                    ) {
                                        Text(
                                            text = if (row.isSettlementBlocked) cs.overdueBadge else cs.clearBadge,
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = BrandBlack,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                        )
                                    }
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text("${cs.cashCommissionOwedLabel}: ${strings.pkrPrefix} ${row.cashCommissionOwedPkr}", style = MaterialTheme.typography.labelMedium)
                                    Text("${cs.verifiedPaidLabel}: ${strings.pkrPrefix} ${row.verifiedPaidPkr}", style = MaterialTheme.typography.labelMedium, color = BrandSuccess)
                                    Text(
                                        text = "${cs.remainingPayableLabel}: ${strings.pkrPrefix} ${row.totalOutstandingPkr}",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontFamily = JetBrainsMonoFontFamily,
                                        fontWeight = FontWeight.Bold,
                                        color = if (row.totalOutstandingPkr > 0) BrandDanger else BrandSuccess
                                    )
                                }
                                if (row.preDeductedDigitalCommissionPkr > 0) {
                                    Text(
                                        text = "${cs.digitalPaymentsLabel}: ${strings.pkrPrefix} ${row.totalDigitalPaymentsPkr} (${cs.preDeductedFeeNote}: ${strings.pkrPrefix} ${row.preDeductedDigitalCommissionPkr})",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                row.dailySummaries.take(3).forEach { day ->
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(
                                            text = "${day.operatingDate} (${day.completedRidesCount} rides)",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontFamily = JetBrainsMonoFontFamily
                                        )
                                        Text(
                                            text = "${strings.dailyStatusLabel(day.status)} • Due: ${strings.pkrPrefix} ${day.remainingPayablePkr}",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.SemiBold,
                                            color = if (day.isOverdueDay) BrandDanger else BrandDarkGreen
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            } else {

            item {
                Card(
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(strings.recordWithdrawalButton, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            listOf(
                                "Bank Transfer" to strings.bankTransferLabel,
                                "JazzCash" to strings.jazzCashLabel,
                                "Easypaisa" to strings.easypaisaLabel
                            ).forEach { (methodKey, methodDisplay) ->
                                FilterChip(
                                    selected = selectedMethod == methodKey,
                                    onClick = { selectedMethod = methodKey },
                                    label = { Text(methodDisplay) },
                                    modifier = Modifier.testTag("owner_withdraw_method_${methodKey.lowercase().replace(" ", "_")}"),
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = BrandBlack,
                                        selectedLabelColor = BrandWhite
                                    )
                                )
                            }
                        }
                        OutlinedTextField(
                            value = withdrawAmountText,
                            onValueChange = { withdrawAmountText = it.filter(Char::isDigit) },
                            label = { Text(strings.withdrawAmountLabel) },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("owner_withdraw_amount_input")
                        )
                        OutlinedTextField(
                            value = ownerAccountReference,
                            onValueChange = { ownerAccountReference = it },
                            label = { Text(strings.ownerWithdrawalAccountLabel) },
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("owner_withdraw_account_input")
                        )
                        Text(
                            text = strings.withdrawalGatewayHonestNotice,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Button(
                            onClick = {
                                val amt = withdrawAmountText.toIntOrNull() ?: 0
                                val acct = ownerAccountReference.trim()
                                viewModel.ownerRecordWithdrawal(
                                    amountPkr = amt,
                                    methodLabel = selectedMethod,
                                    accountReference = acct,
                                    invalidAmountMsg = strings.invalidOwnerWithdrawalError,
                                    insufficientMsg = strings.insufficientOwnerWalletError,
                                    successMsg = strings.withdrawalSuccessMsg,
                                    cloudNoticeMsg = strings.ownerCloudNotice
                                )
                                if (amt > 0 &&
                                    amt <= ownerData.ownerWalletBalancePkr &&
                                    acct.length >= 4 &&
                                    (viewModel.uiState.value.isTestMode || amt in 100..5_000_000)
                                ) {
                                    withdrawAmountText = ""
                                    ownerAccountReference = ""
                                }
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("owner_record_withdrawal_button"),
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = BrandDarkGreen)
                        ) {
                            Icon(Icons.Filled.Payments, contentDescription = null)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(strings.recordWithdrawalButton, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }

            item {
                Text(
                    text = strings.driverWithdrawalsTitle,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
            }

            if (ownerData.withdrawalRequests.isEmpty()) {
                item {
                    Card(
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                    ) {
                        Text(
                            text = strings.noWithdrawalsYet,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(18.dp)
                        )
                    }
                }
            } else {
                items(ownerData.withdrawalRequests, key = { "owner_w_${it.id}" }) { w ->
                    val statusUpper = w.status.uppercase()
                    val badgeColor = when (statusUpper) {
                        "PAID" -> BrandMintWash
                        "APPROVED" -> BrandMintContainer
                        "REJECTED" -> BrandDangerContainer
                        else -> BrandGoldContainer
                    }
                    Card(
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    val localizedMethod = when (w.methodLabel) {
                                        "Bank Transfer" -> strings.bankTransferLabel
                                        "JazzCash" -> strings.jazzCashLabel
                                        "Easypaisa" -> strings.easypaisaLabel
                                        else -> w.methodLabel
                                    }
                                    Text(
                                        text = "${w.role} • $localizedMethod • ${w.accountReference}",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold
                                    )
                                    val timeMs = w.createdAt?.toDate()?.time
                                    val meta = if (timeMs != null) {
                                        "UID: ${w.userId.take(12)} • ${dateFormat.format(Date(timeMs))}"
                                    } else {
                                        "UID: ${w.userId.take(12)}"
                                    }
                                    Text(
                                        text = meta,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Text(
                                        text = "${strings.pkrPrefix} ${w.amountPkr}",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontFamily = JetBrainsMonoFontFamily,
                                        fontWeight = FontWeight.Bold,
                                        color = BrandDarkGreen
                                    )
                                    Surface(color = badgeColor, shape = RoundedCornerShape(50)) {
                                        Text(
                                            text = strings.withdrawalStatusLabel(w.status),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = BrandBlack,
                                            fontWeight = FontWeight.Bold,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                        )
                                    }
                                }
                            }
                            if (statusUpper == "REQUESTED" || statusUpper == "APPROVED") {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    if (statusUpper == "REQUESTED") {
                                        Button(
                                            onClick = {
                                                viewModel.ownerUpdateWithdrawalStatus(
                                                    withdrawalId = w.id,
                                                    nextStatus = "APPROVED",
                                                    updatedMsg = strings.withdrawalStatusUpdatedMsg
                                                )
                                            },
                                            modifier = Modifier
                                                .weight(1f)
                                                .height(48.dp)
                                                .testTag("withdrawal_approve_${w.id}"),
                                            shape = RoundedCornerShape(10.dp),
                                            colors = ButtonDefaults.buttonColors(containerColor = BrandDarkGreen)
                                        ) {
                                            Text(strings.markApprovedButton, fontWeight = FontWeight.Bold)
                                        }
                                    }
                                    Button(
                                        onClick = {
                                            viewModel.ownerUpdateWithdrawalStatus(
                                                withdrawalId = w.id,
                                                nextStatus = "PAID",
                                                updatedMsg = strings.withdrawalStatusUpdatedMsg
                                            )
                                        },
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(48.dp)
                                            .testTag("withdrawal_pay_${w.id}"),
                                        shape = RoundedCornerShape(10.dp),
                                        colors = ButtonDefaults.buttonColors(containerColor = BrandBlack)
                                    ) {
                                        Text(strings.markPaidButton, fontWeight = FontWeight.Bold)
                                    }
                                    OutlinedButton(
                                        onClick = {
                                            viewModel.ownerUpdateWithdrawalStatus(
                                                withdrawalId = w.id,
                                                nextStatus = "REJECTED",
                                                updatedMsg = strings.withdrawalStatusUpdatedMsg
                                            )
                                        },
                                        modifier = Modifier
                                            .height(48.dp)
                                            .testTag("withdrawal_reject_${w.id}"),
                                        shape = RoundedCornerShape(10.dp)
                                    ) {
                                        Text(strings.rejectButton)
                                    }
                                }
                            }
                        }
                    }
                }
            }

            item {
                Text(
                    text = strings.ownerLedgerTitle,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
            }

            if (ownerData.ownerWalletTransactions.isEmpty()) {
                item {
                    Card(
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                    ) {
                        Text(
                            text = strings.noWalletTxYet,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(18.dp)
                        )
                    }
                }
            } else {
                items(ownerData.ownerWalletTransactions, key = { it.id }) { tx ->
                    OwnerWalletTransactionCard(tx = tx, dateFormat = dateFormat, isUrdu = strings.isUrdu, pkrPrefix = strings.pkrPrefix)
                }
            }
            }
        }
    }
}

@Composable
private fun OwnerWalletTransactionCard(
    tx: OwnerWalletTransactionEntity,
    dateFormat: SimpleDateFormat,
    isUrdu: Boolean,
    pkrPrefix: String
) {
    Card(
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                modifier = Modifier.weight(1f),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    color = if (tx.isCredit) BrandMintWash else BrandDangerContainer,
                    shape = CircleShape,
                    modifier = Modifier.size(40.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = if (tx.isCredit) Icons.Filled.VerifiedUser else Icons.Filled.Payments,
                            contentDescription = null,
                            tint = if (tx.isCredit) BrandDarkGreen else BrandDanger,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
                Column {
                    Text(
                        text = if (isUrdu) tx.titleUr else tx.titleEn,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = "${tx.methodLabel} • ${dateFormat.format(Date(tx.createdAt))}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            Text(
                text = "${if (tx.isCredit) "+" else "-"}$pkrPrefix ${tx.amountPkr}",
                style = MaterialTheme.typography.titleSmall,
                fontFamily = JetBrainsMonoFontFamily,
                fontWeight = FontWeight.Bold,
                color = if (tx.isCredit) BrandSuccess else BrandDanger
            )
        }
    }
}
