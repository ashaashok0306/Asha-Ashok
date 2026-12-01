package com.example.ui.screens

import android.content.Context
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.LocalTaxi
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.data.local.DriverEntity
import com.example.data.local.RideEntity
import com.example.data.local.WalletTransactionEntity
import com.example.data.remote.WithdrawalRequestDoc
import com.example.model.CommissionPaymentItem
import com.example.model.CommissionPaymentStatus
import com.example.model.DailyDriverSettlementSummary
import com.example.model.DailySettlementStatus
import com.example.model.DriverSettlementOverview
import com.example.model.PakistanCities
import com.example.model.PaymentMethod
import com.example.model.RideStatus
import com.example.model.SettlementPaymentMethod
import com.example.model.VehicleType
import com.example.model.VerificationStatus
import com.example.ui.components.DemoModeBanner
import com.example.ui.components.LargeActionButton
import com.example.ui.components.SimulatedRouteMap
import com.example.ui.i18n.LocalAppStrings
import com.example.ui.theme.BrandBlack
import com.example.ui.theme.BrandDanger
import com.example.ui.theme.BrandDangerContainer
import com.example.ui.theme.BrandDarkGreen
import com.example.ui.theme.BrandGoldContainer
import com.example.ui.theme.BrandMintContainer
import com.example.ui.theme.BrandMintWash
import com.example.ui.theme.BrandSuccess
import com.example.ui.theme.BrandWhite
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.viewmodel.ApniSawariUiState
import com.example.ui.viewmodel.ApniSawariViewModel
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

private fun persistPickedImageLocally(context: Context, uri: Uri, prefix: String): String {
    return runCatching {
        val dir = File(context.filesDir, "picked_media").apply { mkdirs() }
        val dest = File(dir, "${prefix}_${System.currentTimeMillis()}.jpg")
        context.contentResolver.openInputStream(uri)?.use { input ->
            FileOutputStream(dest).use { output ->
                input.copyTo(output)
            }
        } ?: return uri.toString()
        Uri.fromFile(dest).toString()
    }.getOrDefault(uri.toString())
}

@Composable
fun DriverRequestsScreen(
    state: ApniSawariUiState,
    viewModel: ApniSawariViewModel,
    onGoToVerify: () -> Unit = {},
    onGoToEarnings: () -> Unit = {}
) {
    val strings = LocalAppStrings.current
    val cs = strings.commissionSettlement
    val driver = state.currentDriver
    val activeRide = state.driverActiveRide
    val isOnline = driver?.isOnline ?: false
    val settlementOverview = state.driverSettlementOverview
    val isSettlementLocked = settlementOverview.isRideAcceptanceLocked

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
            if (state.isTestMode) {
                item { DemoModeBanner(text = strings.testModeBanner) }
            }

            if (driver == null) {
                item {
                    Card(
                        shape = RoundedCornerShape(22.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.5.dp, BrandDarkGreen)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(20.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.VerifiedUser,
                                contentDescription = null,
                                tint = BrandDarkGreen,
                                modifier = Modifier.size(52.dp)
                            )
                            Text(
                                text = strings.becomeDriverTitle,
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = strings.becomeDriverDesc,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            LargeActionButton(
                                text = strings.registerVerifyButton,
                                icon = Icons.Filled.DirectionsCar,
                                testTag = "go_to_driver_verify_button",
                                onClick = onGoToVerify
                            )
                        }
                    }
                }
            } else {
                val vType = VehicleType.fromId(driver.vehicleType)
                val verStatus = VerificationStatus.fromCode(driver.verificationStatus)
                val isApproved = verStatus == VerificationStatus.APPROVED

                item {
                    Card(
                        shape = RoundedCornerShape(22.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = if (isOnline && isApproved) BrandDarkGreen else BrandBlack
                        )
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                AsyncImage(
                                    model = driver.photoUri.takeIf { it.isNotBlank() }?.let(Uri::parse),
                                    contentDescription = driver.vehicleModel,
                                    placeholder = painterResource(id = vType.photoRes),
                                    error = painterResource(id = vType.photoRes),
                                    fallback = painterResource(id = vType.photoRes),
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .size(width = 76.dp, height = 58.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                )
                                val profileUrl = state.currentUserPhotoUrl.orEmpty()
                                    .ifBlank { driver.driverPhotoUrl }
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        if (profileUrl.isNotBlank()) {
                                            AsyncImage(
                                                model = profileUrl,
                                                contentDescription = driver.fullName,
                                                contentScale = ContentScale.Crop,
                                                modifier = Modifier
                                                    .size(30.dp)
                                                    .clip(CircleShape)
                                            )
                                        } else {
                                            Surface(
                                                shape = CircleShape,
                                                color = BrandWhite.copy(alpha = 0.16f),
                                                modifier = Modifier.size(30.dp)
                                            ) {
                                                Box(contentAlignment = Alignment.Center) {
                                                    Icon(
                                                        Icons.Filled.Person,
                                                        contentDescription = driver.fullName,
                                                        tint = BrandWhite,
                                                        modifier = Modifier.size(18.dp)
                                                    )
                                                }
                                            }
                                        }
                                        Text(
                                            text = driver.fullName,
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = BrandWhite
                                        )
                                    }
                                    Text(
                                        text = "${driver.vehicleModel} • ${driver.plateNumber}",
                                        style = MaterialTheme.typography.bodySmall,
                                        fontFamily = JetBrainsMonoFontFamily,
                                        color = BrandMintContainer
                                    )
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Surface(
                                        color = when (verStatus) {
                                            VerificationStatus.APPROVED -> BrandMintWash
                                            VerificationStatus.PENDING -> BrandGoldContainer
                                            VerificationStatus.REJECTED -> BrandDangerContainer
                                        },
                                        shape = RoundedCornerShape(50)
                                    ) {
                                        Text(
                                            text = strings.verificationLabel(verStatus),
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = BrandBlack,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                        )
                                    }
                                }
                                Switch(
                                    checked = isOnline && isApproved && !isSettlementLocked,
                                    enabled = isApproved && !isSettlementLocked,
                                    onCheckedChange = {
                                        viewModel.toggleDriverOnline(
                                            online = it,
                                            approvalRequiredMsg = strings.driverApprovalRequiredMsg,
                                            settlementBlockedMsg = cs.settlementBlockedDesc
                                        )
                                    },
                                    modifier = Modifier.testTag("driver_online_switch"),
                                    colors = SwitchDefaults.colors(
                                        checkedThumbColor = BrandDarkGreen,
                                        checkedTrackColor = BrandWhite,
                                        uncheckedThumbColor = BrandWhite,
                                        uncheckedTrackColor = BrandBlack
                                    )
                                )
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = if (isOnline && isApproved) strings.driverOnline else strings.driverOffline,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = BrandWhite
                                )
                                val netDriverDisplay = if (driver.earningsPkr > 0) {
                                    driver.earningsPkr
                                } else {
                                    state.driverCompletedRides.sumOf { it.farePkr - (it.farePkr * 0.10).roundToInt() }
                                }
                                Text(
                                    text = "${strings.pkrPrefix} $netDriverDisplay",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    color = BrandMintContainer
                                )
                            }
                        }
                    }
                }

                if (!isApproved) {
                    item {
                        Card(
                            shape = RoundedCornerShape(18.dp),
                            colors = CardDefaults.cardColors(
                                containerColor = if (verStatus == VerificationStatus.PENDING) BrandGoldContainer else BrandDangerContainer
                            )
                        ) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Text(
                                    text = if (verStatus == VerificationStatus.PENDING) {
                                        strings.pendingApprovalNote
                                    } else {
                                        strings.rejectedApprovalNote
                                    },
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = BrandBlack,
                                    fontWeight = FontWeight.Medium
                                )
                                OutlinedButton(
                                    onClick = onGoToVerify,
                                    shape = RoundedCornerShape(12.dp)
                                ) {
                                    Text(strings.navVerify, color = BrandBlack)
                                }
                            }
                        }
                    }
                } else if (activeRide != null) {
                    item {
                        ActiveDriverTripCard(
                            ride = activeRide,
                            isTestMode = state.isTestMode,
                            viewModel = viewModel
                        )
                    }
                } else {
                    if (isSettlementLocked) {
                        item {
                            Card(
                                modifier = Modifier.testTag("driver_settlement_lock_card"),
                                shape = RoundedCornerShape(18.dp),
                                colors = CardDefaults.cardColors(containerColor = BrandDangerContainer),
                                border = BorderStroke(1.5.dp, BrandDanger)
                            ) {
                                Column(
                                    modifier = Modifier.padding(16.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Icon(Icons.Filled.Lock, contentDescription = null, tint = BrandDanger)
                                        Text(
                                            text = cs.settlementBlockedTitle,
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = BrandBlack
                                        )
                                    }
                                    Text(
                                        text = cs.settlementBlockedDesc,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = BrandBlack
                                    )
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(
                                            text = "${cs.previousDayDueLabel}: ${strings.pkrPrefix} ${settlementOverview.previousDaysOutstandingPkr}",
                                            style = MaterialTheme.typography.titleSmall,
                                            fontFamily = JetBrainsMonoFontFamily,
                                            fontWeight = FontWeight.Bold,
                                            color = BrandDanger
                                        )
                                        if (settlementOverview.pendingVerificationTotalPkr > 0) {
                                            Text(
                                                text = "${cs.statusPendingVerification}: ${strings.pkrPrefix} ${settlementOverview.pendingVerificationTotalPkr}",
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.Bold,
                                                color = BrandBlack
                                            )
                                        }
                                    }
                                    LargeActionButton(
                                        text = cs.settleNowButton,
                                        icon = Icons.Filled.Payments,
                                        testTag = "driver_go_to_settle_button",
                                        onClick = onGoToEarnings
                                    )
                                }
                            }
                        }
                    } else if (settlementOverview.todayOutstandingPkr > 0) {
                        item {
                            Card(
                                shape = RoundedCornerShape(16.dp),
                                colors = CardDefaults.cardColors(containerColor = BrandMintWash),
                                border = BorderStroke(1.dp, BrandDarkGreen.copy(alpha = 0.45f))
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "${cs.todayAccruedLabel}: ${strings.pkrPrefix} ${settlementOverview.todayOutstandingPkr}",
                                            style = MaterialTheme.typography.titleSmall,
                                            fontFamily = JetBrainsMonoFontFamily,
                                            fontWeight = FontWeight.Bold,
                                            color = BrandBlack
                                        )
                                        Text(
                                            text = cs.todayAccruedInfoNote,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = BrandBlack.copy(alpha = 0.8f)
                                        )
                                    }
                                    TextButton(onClick = onGoToEarnings) {
                                        Text(cs.settleNowButton, color = BrandDarkGreen, fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                        }
                    }

                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = strings.incomingRequests,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            if (state.isTestMode) {
                                OutlinedButton(
                                    onClick = { viewModel.generateNewTestRequest() },
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.testTag("generate_demo_request_button")
                                ) {
                                    Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Test +1")
                                }
                            }
                        }
                    }

                    if (isSettlementLocked) {
                        // Requests remain hidden/blocked until prior-day overdue commission is verified settled
                    } else if (!isOnline) {
                        item {
                            Card(
                                shape = RoundedCornerShape(18.dp),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(20.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Icon(
                                        Icons.Filled.LocalTaxi,
                                        contentDescription = null,
                                        tint = BrandDarkGreen,
                                        modifier = Modifier.size(44.dp)
                                    )
                                    Text(
                                        text = strings.noRequestsOffline,
                                        style = MaterialTheme.typography.bodyMedium
                                    )
                                    LargeActionButton(
                                        text = strings.tapToGoOnline,
                                        icon = Icons.Filled.CheckCircle,
                                        testTag = "go_online_button",
                                        onClick = {
                                            viewModel.toggleDriverOnline(
                                                online = true,
                                                approvalRequiredMsg = strings.driverApprovalRequiredMsg,
                                                settlementBlockedMsg = cs.settlementBlockedDesc
                                            )
                                        }
                                    )
                                }
                            }
                        }
                    } else if (state.openRequests.isEmpty()) {
                        item {
                            Card(
                                shape = RoundedCornerShape(18.dp),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
                            ) {
                                Text(
                                    text = strings.noPendingRequests,
                                    style = MaterialTheme.typography.bodyMedium,
                                    modifier = Modifier.padding(20.dp)
                                )
                            }
                        }
                    } else {
                        items(state.openRequests, key = { it.id }) { req ->
                            IncomingRequestCard(
                                ride = req,
                                isTestMode = state.isTestMode,
                                onAccept = {
                                    viewModel.driverAcceptRequest(
                                        ride = req,
                                        approvalRequiredMsg = strings.driverApprovalRequiredMsg,
                                        settlementBlockedMsg = cs.settlementBlockedDesc
                                    )
                                },
                                onCounterOffer = {
                                    viewModel.driverAcceptRequest(
                                        ride = req,
                                        fareOverride = req.farePkr + 30,
                                        approvalRequiredMsg = strings.driverApprovalRequiredMsg,
                                        counterOfferSentMsg = strings.counterOfferSentMsg,
                                        settlementBlockedMsg = cs.settlementBlockedDesc
                                    )
                                },
                                onSkip = { viewModel.skipRequest(req.id) }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun IncomingRequestCard(
    ride: RideEntity,
    isTestMode: Boolean,
    onAccept: () -> Unit,
    onCounterOffer: () -> Unit,
    onSkip: () -> Unit
) {
    val strings = LocalAppStrings.current
    val vType = VehicleType.fromId(ride.vehicleType)
    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.5.dp, BrandDarkGreen.copy(alpha = 0.6f)),
        elevation = CardDefaults.cardElevation(defaultElevation = 3.dp)
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = ride.passengerName,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "${strings.vehicleTitle(vType)} • ${ride.distanceKm} ${strings.kmUnit}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Surface(
                    color = BrandMintWash,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, BrandDarkGreen)
                ) {
                    Text(
                        text = "${strings.pkrPrefix} ${ride.farePkr}",
                        style = MaterialTheme.typography.titleMedium,
                        fontFamily = JetBrainsMonoFontFamily,
                        fontWeight = FontWeight.Bold,
                        color = BrandDarkGreen,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                    )
                }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(Icons.Filled.LocationOn, contentDescription = null, tint = BrandDarkGreen, modifier = Modifier.size(18.dp))
                Text(
                    text = "${ride.pickup}  →  ${ride.dropoff}",
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold
                )
            }

            Text(
                text = "${strings.paymentMethodLabel}: ${strings.paymentLabel(PaymentMethod.fromCode(ride.paymentMethod), isTestMode)}",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = onAccept,
                    modifier = Modifier
                        .weight(1.2f)
                        .height(50.dp)
                        .testTag("driver_accept_ride_${ride.id}"),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = BrandDarkGreen)
                ) {
                    Text(strings.acceptRide, fontWeight = FontWeight.Bold)
                }
                OutlinedButton(
                    onClick = onCounterOffer,
                    modifier = Modifier
                        .weight(1f)
                        .height(50.dp),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Text(strings.counterOfferPlus, fontWeight = FontWeight.SemiBold)
                }
            }

            TextButton(
                onClick = onSkip,
                modifier = Modifier.align(Alignment.End)
            ) {
                Text(strings.skipRequest, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
private fun ActiveDriverTripCard(
    ride: RideEntity,
    isTestMode: Boolean,
    viewModel: ApniSawariViewModel
) {
    val strings = LocalAppStrings.current
    val status = RideStatus.fromCode(ride.status)
    var pinInput by remember(ride.id) { mutableStateOf("") }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        SimulatedRouteMap(
            cityId = ride.cityId,
            pickup = ride.pickup,
            dropoff = ride.dropoff,
            distanceKm = ride.distanceKm,
            activeStatus = status
        )

        Card(
            shape = RoundedCornerShape(22.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            border = BorderStroke(2.dp, BrandDarkGreen)
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = strings.activeTripPanel,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "${strings.pkrPrefix} ${ride.farePkr}",
                        style = MaterialTheme.typography.titleLarge,
                        fontFamily = JetBrainsMonoFontFamily,
                        fontWeight = FontWeight.Bold,
                        color = BrandDarkGreen
                    )
                }

                Text(
                    text = "${ride.passengerName} • ${ride.pickup} → ${ride.dropoff}",
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold
                )

                when (status) {
                    RideStatus.DRIVER_ASSIGNED -> {
                        LargeActionButton(
                            text = strings.arrivedAtPickup,
                            icon = Icons.Filled.LocationOn,
                            testTag = "driver_arrived_button",
                            onClick = { viewModel.driverMarkArrived(ride.id) }
                        )
                    }
                    RideStatus.DRIVER_ARRIVED -> {
                        OutlinedTextField(
                            value = pinInput,
                            onValueChange = { if (it.length <= 4) pinInput = it },
                            label = { Text(strings.enterPassengerPin) },
                            supportingText = if (isTestMode) {
                                { Text("Test PIN: ${ride.ridePin}", fontFamily = JetBrainsMonoFontFamily) }
                            } else null,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("driver_pin_input")
                        )
                        LargeActionButton(
                            text = strings.startTripWithPin,
                            icon = Icons.Filled.LockOpen,
                            testTag = "driver_start_trip_button",
                            onClick = {
                                viewModel.driverVerifyPinAndStart(
                                    ride = ride,
                                    enteredPin = pinInput,
                                    invalidPinMsg = strings.invalidPinError
                                )
                            }
                        )
                    }
                    RideStatus.IN_PROGRESS -> {
                        LargeActionButton(
                            text = strings.completeTripCollect,
                            icon = Icons.Filled.CheckCircle,
                            testTag = "driver_complete_trip_button",
                            onClick = { viewModel.driverCompleteTrip(ride.id) }
                        )
                    }
                    else -> Unit
                }
            }
        }
    }
}

@Composable
fun DriverEarningsScreen(
    driver: DriverEntity?,
    rides: List<RideEntity>,
    isTestMode: Boolean,
    walletBalancePkr: Int = 0,
    walletTransactions: List<WalletTransactionEntity> = emptyList(),
    withdrawals: List<WithdrawalRequestDoc> = emptyList(),
    settlementOverview: DriverSettlementOverview = DriverSettlementOverview(),
    commissionPayments: List<CommissionPaymentItem> = emptyList(),
    onRequestWithdrawal: (amountPkr: Int, methodLabel: String, accountReference: String) -> Unit = { _, _, _ -> },
    onSubmitCommissionPayment: (
        operatingDate: String,
        amountPkr: Int,
        method: SettlementPaymentMethod,
        referenceNumber: String,
        proofUri: String?,
        driverNote: String?
    ) -> Unit = { _, _, _, _, _, _ -> },
    onRetrySyncPayment: (String) -> Unit = {}
) {
    val strings = LocalAppStrings.current
    val cs = strings.commissionSettlement
    val dateFormat = remember { SimpleDateFormat("dd MMM, hh:mm a", Locale.getDefault()) }
    var selectedMethod by remember { mutableStateOf("JazzCash") }
    var withdrawAmountText by remember { mutableStateOf("") }
    var accountReference by remember(driver?.phone) { mutableStateOf(driver?.phone ?: "") }

    // Daily Cash Commission Settlement state
    val selectableSummaries = remember(settlementOverview) {
        settlementOverview.summaries
    }
    var selectedOperatingDate by remember(settlementOverview.oldestDueDateKey, selectableSummaries) {
        mutableStateOf(
            settlementOverview.oldestDueDateKey
                ?: selectableSummaries.firstOrNull()?.operatingDate
                ?: settlementOverview.todayDateKey
        )
    }
    val activeDaySummary = selectableSummaries.firstOrNull { it.operatingDate == selectedOperatingDate }
        ?: selectableSummaries.firstOrNull()
    var settlementMethod by remember { mutableStateOf(SettlementPaymentMethod.JAZZCASH) }
    var settlementAmountText by remember(selectedOperatingDate, activeDaySummary?.remainingPayablePkr) {
        mutableStateOf((activeDaySummary?.remainingPayablePkr ?: 0).takeIf { it > 0 }?.toString() ?: "")
    }
    var settlementRefText by remember { mutableStateOf("") }
    var settlementNoteText by remember { mutableStateOf("") }
    val context = LocalContext.current
    var settlementProofUri by remember { mutableStateOf("") }
    val receiptPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        if (uri != null) {
            settlementProofUri = persistPickedImageLocally(context, uri, "receipt")
        }
    }

    val driverCompleted = remember(driver, rides) {
        rides.filter { it.status == RideStatus.COMPLETED.code && (driver == null || it.driverId == driver.id) }
    }
    val grossFromRides = remember(driverCompleted) { driverCompleted.sumOf { it.farePkr } }
    val commissionFromRides = remember(driverCompleted) {
        driverCompleted.sumOf { (it.farePkr * 0.10).roundToInt() }
    }
    val netFromRides = (grossFromRides - commissionFromRides).coerceAtLeast(0)
    val totalEarnings = if ((driver?.earningsPkr ?: 0) > 0) driver?.earningsPkr ?: 0 else netFromRides
    val grossEstimated = if (driverCompleted.isNotEmpty()) grossFromRides else (totalEarnings / 0.90).roundToInt()
    val commission = if (driverCompleted.isNotEmpty()) commissionFromRides else (grossEstimated - totalEarnings).coerceAtLeast(0)
    val tripsDoneCount = maxOf(driver?.totalTrips ?: 0, driverCompleted.size)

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
            if (isTestMode) {
                item { DemoModeBanner(text = strings.testWalletDisclaimer) }
            }
            item {
                Card(
                    shape = RoundedCornerShape(22.dp),
                    colors = CardDefaults.cardColors(containerColor = BrandBlack)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(20.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = strings.todayEarnings,
                            style = MaterialTheme.typography.titleSmall,
                            color = BrandMintContainer
                        )
                        Text(
                            text = "${strings.pkrPrefix} $totalEarnings",
                            style = MaterialTheme.typography.displaySmall,
                            fontFamily = JetBrainsMonoFontFamily,
                            fontWeight = FontWeight.Bold,
                            color = BrandWhite
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column {
                                Text(strings.tripsDone, style = MaterialTheme.typography.labelSmall, color = BrandWhite.copy(alpha = 0.7f))
                                Text("$tripsDoneCount", style = MaterialTheme.typography.titleMedium, color = BrandWhite, fontWeight = FontWeight.Bold)
                            }
                            Column {
                                Text(strings.platformCommission, style = MaterialTheme.typography.labelSmall, color = BrandWhite.copy(alpha = 0.7f))
                                Text("${strings.pkrPrefix} $commission", style = MaterialTheme.typography.titleMedium, color = BrandMintContainer, fontWeight = FontWeight.Bold)
                            }
                            Column {
                                Text(strings.netDriverIncome, style = MaterialTheme.typography.labelSmall, color = BrandWhite.copy(alpha = 0.7f))
                                Text("${strings.pkrPrefix} $totalEarnings", style = MaterialTheme.typography.titleMedium, color = BrandWhite, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }

            // Daily Cash Commission Settlement Overview & Proof Submission
            item {
                Card(
                    modifier = Modifier.testTag("driver_daily_commission_card"),
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(
                        1.5.dp,
                        if (settlementOverview.isRideAcceptanceLocked) BrandDanger else BrandDarkGreen
                    )
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                modifier = Modifier.weight(1f),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = if (settlementOverview.isRideAcceptanceLocked) Icons.Filled.Lock else Icons.AutoMirrored.Filled.ReceiptLong,
                                    contentDescription = null,
                                    tint = if (settlementOverview.isRideAcceptanceLocked) BrandDanger else BrandDarkGreen
                                )
                                Text(
                                    text = cs.dailyCommissionTitle,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            Surface(
                                color = if (settlementOverview.isRideAcceptanceLocked) BrandDangerContainer else BrandMintWash,
                                shape = RoundedCornerShape(50)
                            ) {
                                Text(
                                    text = if (settlementOverview.isRideAcceptanceLocked) cs.statusDueOverdue else cs.settlementUnlockedBadge,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = BrandBlack,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                )
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Surface(
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(12.dp),
                                color = if (settlementOverview.previousDaysOutstandingPkr > 0) BrandDangerContainer else MaterialTheme.colorScheme.surfaceVariant
                            ) {
                                Column(modifier = Modifier.padding(10.dp)) {
                                    Text(cs.previousDayDueLabel, style = MaterialTheme.typography.labelSmall, color = BrandBlack)
                                    Text(
                                        text = "${strings.pkrPrefix} ${settlementOverview.previousDaysOutstandingPkr}",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontFamily = JetBrainsMonoFontFamily,
                                        fontWeight = FontWeight.Bold,
                                        color = if (settlementOverview.previousDaysOutstandingPkr > 0) BrandDanger else BrandBlack
                                    )
                                }
                            }
                            Surface(
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(12.dp),
                                color = BrandMintWash
                            ) {
                                Column(modifier = Modifier.padding(10.dp)) {
                                    Text(cs.todayAccruedLabel, style = MaterialTheme.typography.labelSmall, color = BrandBlack)
                                    Text(
                                        text = "${strings.pkrPrefix} ${settlementOverview.todayOutstandingPkr}",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontFamily = JetBrainsMonoFontFamily,
                                        fontWeight = FontWeight.Bold,
                                        color = BrandDarkGreen
                                    )
                                }
                            }
                        }

                        if (selectableSummaries.isEmpty()) {
                            Text(
                                text = cs.noSettlementDueYet,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        } else {
                            Text(
                                text = cs.operatingDateLabel,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                selectableSummaries.forEach { day ->
                                    val selected = day.operatingDate == activeDaySummary?.operatingDate
                                    FilterChip(
                                        selected = selected,
                                        onClick = { selectedOperatingDate = day.operatingDate },
                                        label = {
                                            Text(
                                                text = if (day.isOverdueDay) "${day.operatingDate} (${strings.pkrPrefix} ${day.remainingPayablePkr})" else day.operatingDate,
                                                fontFamily = JetBrainsMonoFontFamily
                                            )
                                        },
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = if (day.isOverdueDay) BrandDanger else BrandDarkGreen,
                                            selectedLabelColor = BrandWhite
                                        )
                                    )
                                }
                            }

                            if (activeDaySummary != null) {
                                Surface(
                                    shape = RoundedCornerShape(14.dp),
                                    color = MaterialTheme.colorScheme.surfaceVariant
                                ) {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(12.dp),
                                        verticalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween) {
                                            Text("${strings.tripsDone}: ${activeDaySummary.completedRidesCount}", style = MaterialTheme.typography.labelMedium)
                                            Text(strings.dailyStatusLabel(activeDaySummary.status), style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                                        }
                                        Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween) {
                                            Text(cs.totalCashCollectedLabel, style = MaterialTheme.typography.bodySmall)
                                            Text("${strings.pkrPrefix} ${activeDaySummary.totalCashCollectedPkr}", fontFamily = JetBrainsMonoFontFamily, fontWeight = FontWeight.SemiBold)
                                        }
                                        Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween) {
                                            Text(cs.digitalPaymentsLabel, style = MaterialTheme.typography.bodySmall)
                                            Text("${strings.pkrPrefix} ${activeDaySummary.totalDigitalPaymentsPkr}", fontFamily = JetBrainsMonoFontFamily, fontWeight = FontWeight.SemiBold)
                                        }
                                        if (activeDaySummary.preDeductedDigitalCommissionPkr > 0) {
                                            Text(
                                                text = "• ${cs.preDeductedFeeNote} (${strings.pkrPrefix} ${activeDaySummary.preDeductedDigitalCommissionPkr})",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = BrandDarkGreen
                                            )
                                        }
                                        Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween) {
                                            Text(cs.cashCommissionOwedLabel, style = MaterialTheme.typography.bodySmall)
                                            Text("${strings.pkrPrefix} ${activeDaySummary.cashCommissionOwedPkr}", fontFamily = JetBrainsMonoFontFamily, fontWeight = FontWeight.SemiBold)
                                        }
                                        Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween) {
                                            Text(cs.verifiedPaidLabel, style = MaterialTheme.typography.bodySmall)
                                            Text("${strings.pkrPrefix} ${activeDaySummary.verifiedPaidPkr}", fontFamily = JetBrainsMonoFontFamily, color = BrandSuccess, fontWeight = FontWeight.SemiBold)
                                        }
                                        Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween) {
                                            Text(cs.remainingPayableLabel, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                            Text(
                                                text = "${strings.pkrPrefix} ${activeDaySummary.remainingPayablePkr}",
                                                style = MaterialTheme.typography.titleSmall,
                                                fontFamily = JetBrainsMonoFontFamily,
                                                fontWeight = FontWeight.Bold,
                                                color = if (activeDaySummary.remainingPayablePkr > 0) BrandDanger else BrandSuccess
                                            )
                                        }
                                    }
                                }

                                if (activeDaySummary.remainingPayablePkr > 0) {
                                    Text(
                                        text = cs.submitSettlementTitle,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = cs.selectMethodLabel,
                                        style = MaterialTheme.typography.labelMedium
                                    )
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .horizontalScroll(rememberScrollState()),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        SettlementPaymentMethod.entries.forEach { method ->
                                            FilterChip(
                                                selected = settlementMethod == method,
                                                onClick = { settlementMethod = method },
                                                label = { Text(strings.settlementMethodLabel(method)) },
                                                modifier = Modifier.testTag("commission_method_${method.code.lowercase()}"),
                                                colors = FilterChipDefaults.filterChipColors(
                                                    selectedContainerColor = BrandBlack,
                                                    selectedLabelColor = BrandWhite
                                                )
                                            )
                                        }
                                    }
                                    OutlinedTextField(
                                        value = settlementAmountText,
                                        onValueChange = { settlementAmountText = it.filter(Char::isDigit) },
                                        label = { Text("${cs.remainingPayableLabel} (${strings.pkrPrefix})") },
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                        singleLine = true,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("commission_amount_input")
                                    )
                                    OutlinedTextField(
                                        value = settlementRefText,
                                        onValueChange = { settlementRefText = it },
                                        label = { Text(cs.referenceNumberLabel) },
                                        singleLine = true,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("commission_ref_input")
                                    )
                                    OutlinedTextField(
                                        value = settlementNoteText,
                                        onValueChange = { settlementNoteText = it },
                                        label = { Text(cs.driverNoteLabel) },
                                        singleLine = true,
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                    OutlinedButton(
                                        onClick = {
                                            receiptPickerLauncher.launch(
                                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                            )
                                        },
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(48.dp)
                                            .testTag("commission_attach_receipt_button"),
                                        shape = RoundedCornerShape(12.dp)
                                    ) {
                                        Icon(Icons.Filled.AddPhotoAlternate, contentDescription = null)
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text(if (settlementProofUri.isNotBlank()) cs.receiptAttachedLabel else cs.attachReceiptButton)
                                    }
                                    if (settlementProofUri.isNotBlank()) {
                                        AsyncImage(
                                            model = Uri.parse(settlementProofUri),
                                            contentDescription = cs.receiptAttachedLabel,
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(120.dp)
                                                .clip(RoundedCornerShape(12.dp))
                                        )
                                    }
                                    Button(
                                        onClick = {
                                            val amt = settlementAmountText.toIntOrNull() ?: 0
                                            onSubmitCommissionPayment(
                                                activeDaySummary.operatingDate,
                                                amt,
                                                settlementMethod,
                                                settlementRefText,
                                                settlementProofUri.takeIf { it.isNotBlank() },
                                                settlementNoteText.takeIf { it.isNotBlank() }
                                            )
                                        },
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(50.dp)
                                            .testTag("submit_commission_payment_button"),
                                        shape = RoundedCornerShape(12.dp),
                                        colors = ButtonDefaults.buttonColors(containerColor = BrandDarkGreen)
                                    ) {
                                        Icon(Icons.Filled.Payments, contentDescription = null)
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text(cs.submitSettlementButton, fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                        }

                        if (commissionPayments.isNotEmpty()) {
                            Text(
                                text = cs.settlementHistoryTitle,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                            commissionPayments.forEach { pay ->
                                val statusColor = when (pay.status) {
                                    CommissionPaymentStatus.VERIFIED -> BrandMintWash
                                    CommissionPaymentStatus.DISPUTED,
                                    CommissionPaymentStatus.REJECTED -> BrandDangerContainer
                                    CommissionPaymentStatus.PENDING_VERIFICATION,
                                    CommissionPaymentStatus.SYNC_PENDING -> BrandGoldContainer
                                }
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = MaterialTheme.colorScheme.surfaceVariant
                                ) {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(12.dp),
                                        verticalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = "${strings.settlementMethodLabel(pay.method)} • ${pay.operatingDate}",
                                                    style = MaterialTheme.typography.bodyMedium,
                                                    fontWeight = FontWeight.Bold
                                                )
                                                Text(
                                                    text = "Ref: ${pay.referenceNumber} • ${dateFormat.format(Date(pay.createdAtMillis))}",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                            Column(horizontalAlignment = Alignment.End) {
                                                Text(
                                                    text = "${strings.pkrPrefix} ${pay.amountPkr}",
                                                    style = MaterialTheme.typography.titleSmall,
                                                    fontFamily = JetBrainsMonoFontFamily,
                                                    fontWeight = FontWeight.Bold
                                                )
                                                Surface(color = statusColor, shape = RoundedCornerShape(50)) {
                                                    Text(
                                                        text = strings.paymentStatusLabel(pay.status),
                                                        style = MaterialTheme.typography.labelSmall,
                                                        fontWeight = FontWeight.Bold,
                                                        color = BrandBlack,
                                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                                    )
                                                }
                                            }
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
                                        if (pay.status == CommissionPaymentStatus.SYNC_PENDING) {
                                            OutlinedButton(
                                                onClick = { onRetrySyncPayment(pay.paymentId) },
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .height(44.dp)
                                                    .testTag("retry_sync_payment_${pay.paymentId}"),
                                                shape = RoundedCornerShape(10.dp)
                                            ) {
                                                Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                                                Spacer(modifier = Modifier.width(6.dp))
                                                Text(cs.retrySyncButton, fontWeight = FontWeight.Bold)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Driver Cloud Wallet & Payout Withdrawal Request
            item {
                Card(
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(Icons.Filled.AccountBalanceWallet, contentDescription = null, tint = BrandDarkGreen)
                                Text(
                                    text = strings.driverWalletBalanceTitle,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            Text(
                                text = "${strings.pkrPrefix} $walletBalancePkr",
                                style = MaterialTheme.typography.titleLarge,
                                fontFamily = JetBrainsMonoFontFamily,
                                fontWeight = FontWeight.Bold,
                                color = BrandDarkGreen,
                                modifier = Modifier.testTag("driver_wallet_balance_text")
                            )
                        }

                        if (!isTestMode) {
                            Text(
                                text = strings.walletPublicNotice,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        Text(
                            text = strings.requestWithdrawalTitle,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold
                        )

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            listOf(
                                "JazzCash" to strings.jazzCashLabel,
                                "Easypaisa" to strings.easypaisaLabel,
                                "Bank Transfer" to strings.bankTransferLabel
                            ).forEach { (methodKey, methodDisplay) ->
                                FilterChip(
                                    selected = selectedMethod == methodKey,
                                    onClick = { selectedMethod = methodKey },
                                    label = { Text(methodDisplay) },
                                    modifier = Modifier.testTag("driver_withdraw_method_${methodKey.lowercase().replace(" ", "_")}"),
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
                                .testTag("driver_withdraw_amount_input")
                        )

                        OutlinedTextField(
                            value = accountReference,
                            onValueChange = { accountReference = it },
                            label = { Text(strings.accountReferenceLabel) },
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("driver_withdraw_account_input")
                        )

                        Text(
                            text = strings.withdrawalGatewayHonestNotice,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        Button(
                            onClick = {
                                val amt = withdrawAmountText.toIntOrNull() ?: 0
                                onRequestWithdrawal(amt, selectedMethod, accountReference)
                                if (amt in 100..walletBalancePkr && accountReference.trim().length >= 4) {
                                    withdrawAmountText = ""
                                }
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("driver_request_withdrawal_button"),
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = BrandDarkGreen)
                        ) {
                            Icon(Icons.Filled.Payments, contentDescription = null)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(strings.submitWithdrawalButton, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }

            // My Withdrawal Requests
            item {
                Text(
                    text = strings.myWithdrawalsTitle,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
            }
            if (withdrawals.isEmpty()) {
                item {
                    Card(
                        shape = RoundedCornerShape(14.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                    ) {
                        Text(
                            text = strings.noWithdrawalsYet,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp)
                        )
                    }
                }
            } else {
                items(withdrawals, key = { "w_${it.id}" }) { w ->
                    val badgeColor = when (w.status.uppercase()) {
                        "PAID" -> BrandMintWash
                        "APPROVED" -> BrandMintContainer
                        "REJECTED" -> BrandDangerContainer
                        else -> BrandGoldContainer
                    }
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
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "${w.methodLabel} • ${w.accountReference}",
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.SemiBold
                                )
                                val tsMillis = w.createdAt?.toDate()?.time
                                if (tsMillis != null) {
                                    Text(
                                        text = dateFormat.format(Date(tsMillis)),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(
                                    text = "${strings.pkrPrefix} ${w.amountPkr}",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontWeight = FontWeight.Bold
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
                    }
                }
            }

            // Wallet & Commission Transactions
            if (walletTransactions.isNotEmpty()) {
                item {
                    Text(
                        text = strings.transactionHistory,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                }
                items(walletTransactions, key = { "tx_${it.id}" }) { tx ->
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
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = if (strings.isUrdu) tx.titleUr else tx.titleEn,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    text = "${tx.methodLabel} • ${dateFormat.format(Date(tx.createdAt))}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Text(
                                text = "${if (tx.isCredit) "+" else "-"}${strings.pkrPrefix} ${tx.amountPkr}",
                                style = MaterialTheme.typography.titleSmall,
                                fontFamily = JetBrainsMonoFontFamily,
                                fontWeight = FontWeight.Bold,
                                color = if (tx.isCredit) BrandSuccess else BrandDanger
                            )
                        }
                    }
                }
            }

            // Completed Rides History
            if (driverCompleted.isNotEmpty()) {
                item {
                    Text(
                        text = strings.completedRidesHistoryTitle,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            items(driverCompleted, key = { "ride_${it.id}" }) { ride ->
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
                            Icon(Icons.Filled.Payments, contentDescription = null, tint = BrandDarkGreen)
                            Column {
                                Text("${ride.pickup} → ${ride.dropoff}", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                                Text(ride.passengerName, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                        Text(
                            text = "+${strings.pkrPrefix} ${(ride.farePkr * 0.90).roundToInt()}",
                            style = MaterialTheme.typography.titleSmall,
                            fontFamily = JetBrainsMonoFontFamily,
                            fontWeight = FontWeight.Bold,
                            color = BrandSuccess
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun DriverVerificationScreen(
    currentDriver: DriverEntity?,
    isTestMode: Boolean,
    viewModel: ApniSawariViewModel
) {
    val strings = LocalAppStrings.current
    val context = LocalContext.current
    var fullName by remember(currentDriver?.id, isTestMode) { mutableStateOf(currentDriver?.fullName ?: "") }
    var city by remember(currentDriver?.id, isTestMode) { mutableStateOf(currentDriver?.city ?: "Lahore") }
    var phone by remember(currentDriver?.id, isTestMode) { mutableStateOf(currentDriver?.phone ?: "") }
    var cnic by remember(currentDriver?.id, isTestMode) { mutableStateOf(currentDriver?.cnic ?: "") }
    var license by remember(currentDriver?.id, isTestMode) { mutableStateOf(currentDriver?.licenseNumber ?: "") }
    var selectedVehicle by remember(currentDriver?.id, isTestMode) {
        mutableStateOf(VehicleType.fromId(currentDriver?.vehicleType ?: VehicleType.RICKSHAW.id))
    }
    var vehicleModel by remember(currentDriver?.id, isTestMode) { mutableStateOf(currentDriver?.vehicleModel ?: "") }
    var plateNumber by remember(currentDriver?.id, isTestMode) { mutableStateOf(currentDriver?.plateNumber ?: "") }
    var pickedPhotoUri by remember(currentDriver?.id, isTestMode) {
        mutableStateOf<String>(currentDriver?.photoUri ?: "")
    }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        if (uri != null) {
            pickedPhotoUri = persistPickedImageLocally(context, uri, "vehicle")
        }
    }

    val status = VerificationStatus.fromCode(currentDriver?.verificationStatus ?: VerificationStatus.PENDING.code)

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
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (isTestMode) {
                DemoModeBanner(text = strings.testVerificationDisclaimer)
            } else {
                Card(
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
                ) {
                    Text(
                        text = strings.verificationPublicNotice,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            }

            if (currentDriver != null) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = when (status) {
                        VerificationStatus.APPROVED -> BrandMintWash
                        VerificationStatus.PENDING -> BrandGoldContainer
                        VerificationStatus.REJECTED -> BrandDangerContainer
                    },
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
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Filled.VerifiedUser, contentDescription = null, tint = BrandBlack)
                            Text(
                                text = currentDriver.fullName,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = BrandBlack
                            )
                        }
                        Text(
                            text = strings.verificationLabel(status),
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = BrandBlack
                        )
                    }
                }
            }

            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = strings.verificationTitle,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    OutlinedTextField(
                        value = fullName,
                        onValueChange = { fullName = it },
                        label = { Text(strings.fullNameLabel) },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("driver_name_input")
                    )
                    OutlinedTextField(
                        value = phone,
                        onValueChange = { phone = it },
                        label = { Text(strings.phoneLabel) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("driver_phone_input")
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        PakistanCities.all.forEach { cityItem ->
                            val isSelected = city.trim().equals(cityItem.nameEn, ignoreCase = true) ||
                                city.trim().equals(cityItem.id, ignoreCase = true)
                            FilterChip(
                                selected = isSelected,
                                onClick = { city = cityItem.nameEn },
                                label = { Text(if (strings.isUrdu) cityItem.nameUr else cityItem.nameEn) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = BrandDarkGreen,
                                    selectedLabelColor = BrandWhite
                                )
                            )
                        }
                    }
                    OutlinedTextField(
                        value = city,
                        onValueChange = { city = it },
                        label = { Text(strings.cityLabel) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = cnic,
                        onValueChange = { cnic = it },
                        label = { Text(strings.cnicLabel) },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("driver_cnic_input")
                    )
                    OutlinedTextField(
                        value = license,
                        onValueChange = { license = it },
                        label = { Text(strings.licenseLabel) },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("driver_license_input")
                    )

                    Text(
                        text = strings.selectRideType,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        VehicleType.entries.forEach { vt ->
                            FilterChip(
                                selected = selectedVehicle == vt,
                                onClick = { selectedVehicle = vt },
                                label = { Text(strings.vehicleTitle(vt)) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = BrandDarkGreen,
                                    selectedLabelColor = BrandWhite
                                )
                            )
                        }
                    }

                    OutlinedTextField(
                        value = vehicleModel,
                        onValueChange = { vehicleModel = it },
                        label = { Text(strings.vehicleModelLabel) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = plateNumber,
                        onValueChange = { plateNumber = it },
                        label = { Text(strings.plateLabel) },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("driver_plate_input")
                    )

                    OutlinedButton(
                        onClick = {
                            photoPickerLauncher.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Icon(Icons.Filled.AddPhotoAlternate, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(if (pickedPhotoUri.isNotBlank()) strings.photoAttached else strings.attachVehiclePhoto)
                    }

                    if (pickedPhotoUri.isNotBlank()) {
                        AsyncImage(
                            model = Uri.parse(pickedPhotoUri),
                            contentDescription = strings.photoAttached,
                            placeholder = painterResource(id = selectedVehicle.photoRes),
                            error = painterResource(id = selectedVehicle.photoRes),
                            fallback = painterResource(id = selectedVehicle.photoRes),
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(130.dp)
                                .clip(RoundedCornerShape(14.dp))
                        )
                    }

                    LargeActionButton(
                        text = strings.submitVerification,
                        icon = Icons.Filled.DirectionsCar,
                        testTag = "submit_driver_verification_button",
                        onClick = {
                            viewModel.submitDriverVerification(
                                fullName = fullName,
                                city = city,
                                phone = phone,
                                cnic = cnic,
                                licenseNumber = license,
                                vehicleType = selectedVehicle,
                                vehicleModel = vehicleModel,
                                plateNumber = plateNumber,
                                photoUri = pickedPhotoUri,
                                successMsg = strings.verificationSubmittedMsg,
                                errorMsg = strings.fillAllFieldsError
                            )
                        }
                    )
                }
            }
            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}
