package com.example.ui.screens

import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Cancel
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Star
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
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.data.local.RideEntity
import com.example.data.local.WalletTransactionEntity
import com.example.data.remote.FareOfferDoc
import com.example.model.PakistanCities
import com.example.model.PaymentMethod
import com.example.model.RideStatus
import com.example.model.VehicleType
import com.example.ui.components.DemoModeBanner
import com.example.ui.components.LargeActionButton
import com.example.ui.components.SimulatedRouteMap
import com.example.ui.components.VehiclePhotoCard
import com.example.ui.i18n.LocalAppStrings
import com.example.ui.theme.BrandBlack
import com.example.ui.theme.BrandDanger
import com.example.ui.theme.BrandDangerContainer
import com.example.ui.theme.BrandDarkGreen
import com.example.ui.theme.BrandDeepGreen
import com.example.ui.theme.BrandGold
import com.example.ui.theme.BrandMintContainer
import com.example.ui.theme.BrandMintWash
import com.example.ui.theme.BrandSuccess
import com.example.ui.theme.BrandWhite
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.viewmodel.ApniSawariUiState
import com.example.ui.viewmodel.ApniSawariViewModel
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun PassengerHomeScreen(
    state: ApniSawariUiState,
    viewModel: ApniSawariViewModel
) {
    val strings = LocalAppStrings.current
    val activeRide = state.passengerActiveRide
    val latestCompletedUnrated = remember(state.passengerRides) {
        state.passengerRides.firstOrNull {
            it.status == RideStatus.COMPLETED.code && it.ratingGiven == 0
        }
    }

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
            if (state.isTestMode) {
                DemoModeBanner(text = strings.testModeBanner)
            }

            if (activeRide != null) {
                ActivePassengerRidePanel(
                    ride = activeRide,
                    isTestMode = state.isTestMode,
                    incomingOffers = state.incomingFareOffers,
                    viewModel = viewModel
                )
            } else if (latestCompletedUnrated != null) {
                CompletedRideRatingCard(
                    ride = latestCompletedUnrated,
                    onSubmitRating = { stars ->
                        viewModel.submitRideRating(latestCompletedUnrated.id, stars)
                    }
                )
            } else {
                PassengerBookingForm(
                    state = state,
                    viewModel = viewModel
                )
            }
            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}

@Composable
private fun PassengerBookingForm(
    state: ApniSawariUiState,
    viewModel: ApniSawariViewModel
) {
    val strings = LocalAppStrings.current
    val draft = state.bookingDraft
    val cityId = state.preferences.activeCityId
    val city = PakistanCities.findById(cityId)
    val distanceKm = viewModel.estimateDistanceKm(cityId, draft.pickup, draft.dropoff)
    val standardFare = viewModel.estimateStandardFarePkr(cityId, draft.pickup, draft.dropoff, draft.selectedVehicle)
    val offeredFare = (standardFare + draft.fareAdjustmentPkr).coerceAtLeast(60)
    var editingPickup by remember { mutableStateOf(false) }

    val existingPassenger = state.currentPassenger
    val googleNameFallback = remember(state.currentUserDisplayName, state.currentUserEmail) {
        state.currentUserDisplayName?.takeIf { it.isNotBlank() }
            ?: state.currentUserEmail?.substringBefore("@")?.takeIf { it.isNotBlank() }
            ?: ""
    }
    var nameInput by remember(existingPassenger?.id, state.isTestMode, googleNameFallback) {
        mutableStateOf(existingPassenger?.fullName ?: googleNameFallback)
    }
    var phoneInput by remember(existingPassenger?.id, state.isTestMode) {
        mutableStateOf(existingPassenger?.phone ?: "")
    }

    // Streamlined Passenger Identity (auto-filled from Google; optional phone)
    if (existingPassenger == null) {
        Card(
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            border = BorderStroke(1.5.dp, BrandDarkGreen.copy(alpha = 0.55f))
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (!state.currentUserPhotoUrl.isNullOrBlank()) {
                        AsyncImage(
                            model = state.currentUserPhotoUrl,
                            contentDescription = nameInput,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Filled.Person,
                            contentDescription = null,
                            tint = BrandDarkGreen,
                            modifier = Modifier.size(28.dp)
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = strings.passengerProfileTitle,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        if (!state.currentUserEmail.isNullOrBlank()) {
                            Text(
                                text = state.currentUserEmail,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
                OutlinedTextField(
                    value = nameInput,
                    onValueChange = { nameInput = it },
                    label = { Text(strings.fullNameLabel) },
                    leadingIcon = { Icon(Icons.Filled.Person, contentDescription = null, tint = BrandDarkGreen) },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("passenger_name_input")
                )
                OutlinedTextField(
                    value = phoneInput,
                    onValueChange = { phoneInput = it },
                    label = { Text(strings.optionalPhoneLabel) },
                    leadingIcon = { Icon(Icons.Filled.Phone, contentDescription = null, tint = BrandDarkGreen) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("passenger_phone_input")
                )
            }
        }
    } else {
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = BrandMintWash,
            border = BorderStroke(1.dp, BrandDarkGreen.copy(alpha = 0.35f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (!state.currentUserPhotoUrl.isNullOrBlank()) {
                    AsyncImage(
                        model = state.currentUserPhotoUrl,
                        contentDescription = existingPassenger.fullName,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(24.dp)
                            .clip(CircleShape)
                    )
                } else {
                    Icon(Icons.Filled.Person, contentDescription = null, tint = BrandDarkGreen, modifier = Modifier.size(18.dp))
                }
                val phoneSuffix = if (existingPassenger.phone.isNotBlank()) " • ${existingPassenger.phone}" else ""
                Text(
                    text = "${strings.bookingAsLabel}: ${existingPassenger.fullName}$phoneSuffix",
                    style = MaterialTheme.typography.labelLarge,
                    color = BrandBlack,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }

    // City Selector
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = "${strings.cityLabel}:",
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Bold
        )
        PakistanCities.all.forEach { c ->
            val selected = c.id == cityId
            FilterChip(
                selected = selected,
                onClick = { viewModel.setActiveCity(c.id) },
                label = {
                    Text(if (strings.isUrdu) c.nameUr else c.nameEn)
                },
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = BrandDarkGreen,
                    selectedLabelColor = BrandWhite
                )
            )
        }
    }

    // Visual Route Map
    SimulatedRouteMap(
        cityId = cityId,
        pickup = draft.pickup,
        dropoff = draft.dropoff,
        distanceKm = distanceKm
    )

    // Pickup & Dropoff Inputs + Quick Landmark Chips
    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            OutlinedTextField(
                value = draft.pickup,
                onValueChange = { viewModel.updatePickup(it) },
                label = { Text(strings.pickupLabel) },
                placeholder = { Text(strings.enterPickupHint) },
                leadingIcon = {
                    Icon(Icons.Filled.MyLocation, contentDescription = null, tint = BrandDarkGreen)
                },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("pickup_input")
            )

            OutlinedTextField(
                value = draft.dropoff,
                onValueChange = { viewModel.updateDropoff(it) },
                label = { Text(strings.dropoffLabel) },
                placeholder = { Text(strings.enterDropoffHint) },
                leadingIcon = {
                    Icon(Icons.Filled.LocationOn, contentDescription = null, tint = BrandBlack)
                },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("dropoff_input")
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = strings.quickPlaces,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                TextButton(
                    onClick = { editingPickup = !editingPickup },
                    contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                ) {
                    Text(
                        text = if (editingPickup) "→ ${strings.pickupLabel}" else "→ ${strings.dropoffLabel}",
                        style = MaterialTheme.typography.labelMedium,
                        color = BrandDarkGreen,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                city.landmarks.forEach { lm ->
                    val label = if (strings.isUrdu) lm.nameUr else lm.nameEn
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = BrandMintWash,
                        border = BorderStroke(1.dp, BrandDarkGreen.copy(alpha = 0.35f)),
                        modifier = Modifier.clickable {
                            if (editingPickup) viewModel.updatePickup(lm.nameEn)
                            else viewModel.updateDropoff(lm.nameEn)
                        }
                    ) {
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelMedium,
                            color = BrandBlack,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                        )
                    }
                }
            }
        }
    }

    // Vehicle Categories with Realistic Photography
    Text(
        text = strings.selectRideType,
        style = MaterialTheme.typography.titleMedium,
        fontWeight = FontWeight.Bold
    )

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        VehicleType.entries.forEach { vehicle ->
            val fare = viewModel.estimateStandardFarePkr(cityId, draft.pickup, draft.dropoff, vehicle)
            VehiclePhotoCard(
                vehicleType = vehicle,
                farePkr = fare,
                selected = draft.selectedVehicle == vehicle,
                onClick = { viewModel.selectVehicle(vehicle) }
            )
        }
    }

    // Fare Offer Adjuster + Payment Method
    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = strings.adjustFareLabel,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        modifier = Modifier.size(44.dp)
                    ) {
                        IconButton(
                            onClick = { viewModel.adjustFare(-20) },
                            modifier = Modifier.testTag("fare_decrease_button")
                        ) {
                            Icon(Icons.Filled.Remove, contentDescription = "-20")
                        }
                    }
                    Text(
                        text = "${strings.pkrPrefix} $offeredFare",
                        style = MaterialTheme.typography.titleLarge,
                        fontFamily = JetBrainsMonoFontFamily,
                        fontWeight = FontWeight.Bold,
                        color = BrandDarkGreen
                    )
                    Surface(
                        shape = CircleShape,
                        color = BrandMintWash,
                        modifier = Modifier.size(44.dp)
                    ) {
                        IconButton(
                            onClick = { viewModel.adjustFare(20) },
                            modifier = Modifier.testTag("fare_increase_button")
                        ) {
                            Icon(Icons.Filled.Add, contentDescription = "+20", tint = BrandDarkGreen)
                        }
                    }
                }
            }

            Text(
                text = strings.paymentMethodLabel,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                PaymentMethod.entries.forEach { method ->
                    val isSelected = draft.paymentMethod == method
                    FilterChip(
                        selected = isSelected,
                        onClick = { viewModel.selectPaymentMethod(method) },
                        label = {
                            val extra = if (method == PaymentMethod.DEMO_WALLET) " (${state.walletBalancePkr})" else ""
                            Text("${strings.paymentLabel(method, state.isTestMode)}$extra")
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = BrandBlack,
                            selectedLabelColor = BrandWhite
                        )
                    )
                }
            }
        }
    }

    LargeActionButton(
        text = "${strings.bookSawariButton} • ${strings.pkrPrefix} $offeredFare",
        icon = Icons.Filled.DirectionsCar,
        testTag = "book_ride_button",
        onClick = {
            viewModel.bookRide(
                passengerNameInput = nameInput,
                passengerPhoneInput = phoneInput,
                emptyErrorMsg = strings.emptyLocationError,
                sameErrorMsg = strings.sameLocationError,
                passengerRequiredMsg = strings.passengerProfileRequiredError,
                insufficientWalletMsg = strings.insufficientWalletError
            )
        }
    )
}

@Composable
private fun ActivePassengerRidePanel(
    ride: RideEntity,
    isTestMode: Boolean,
    incomingOffers: List<FareOfferDoc>,
    viewModel: ApniSawariViewModel
) {
    val strings = LocalAppStrings.current
    val context = LocalContext.current
    val status = RideStatus.fromCode(ride.status)
    val vehicle = VehicleType.fromId(ride.vehicleType)
    var showSosDialog by remember { mutableStateOf(false) }

    if (showSosDialog) {
        val vehicleSummary = ride.driverVehicleModel.ifBlank { strings.vehicleTitle(vehicle) }
        val shareText = buildString {
            append("${strings.appName} SOS\n")
            append("${ride.pickup} → ${ride.dropoff}\n")
            if (ride.driverName.isNotBlank()) append("${ride.driverName} • ")
            append("$vehicleSummary • ${ride.driverPlate}\n")
            append("${strings.ridePinLabel}: ${ride.ridePin}")
        }
        AlertDialog(
            onDismissRequest = { showSosDialog = false },
            icon = { Icon(Icons.Filled.Warning, contentDescription = null, tint = BrandDanger) },
            title = { Text(strings.sosDialogTitle, fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(strings.sosDialogMessage)
                    Surface(
                        color = BrandDangerContainer,
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Text(
                                text = "${ride.pickup} → ${ride.dropoff}",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = BrandBlack
                            )
                            Text(
                                text = listOfNotNull(
                                    ride.driverName.takeIf { it.isNotBlank() },
                                    vehicleSummary,
                                    ride.driverPlate.takeIf { it.isNotBlank() }
                                ).joinToString(" • "),
                                style = MaterialTheme.typography.bodySmall,
                                fontFamily = JetBrainsMonoFontFamily,
                                color = BrandBlack
                            )
                        }
                    }
                    Button(
                        onClick = {
                            showSosDialog = false
                            try {
                                context.startActivity(
                                    Intent(Intent.ACTION_DIAL, Uri.parse("tel:15"))
                                )
                            } catch (_: ActivityNotFoundException) {
                                viewModel.showFeedback(strings.noPhoneDialerMsg)
                            }
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = BrandDanger,
                            contentColor = BrandWhite
                        ),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("sos_call_rescue_button")
                    ) {
                        Icon(Icons.Filled.Call, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(strings.sosCallRescueButton, fontWeight = FontWeight.Bold)
                    }
                    OutlinedButton(
                        onClick = {
                            showSosDialog = false
                            val sendIntent = Intent(Intent.ACTION_SEND).apply {
                                type = "text/plain"
                                putExtra(Intent.EXTRA_TEXT, shareText)
                            }
                            context.startActivity(Intent.createChooser(sendIntent, null))
                        },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("sos_share_trip_button")
                    ) {
                        Icon(Icons.Filled.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(strings.sosShareTripButton, fontWeight = FontWeight.SemiBold)
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showSosDialog = false }) {
                    Text(strings.closeButton)
                }
            }
        )
    }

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
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    color = BrandDarkGreen,
                    shape = RoundedCornerShape(50)
                ) {
                    Text(
                        text = strings.statusLabel(status),
                        style = MaterialTheme.typography.labelLarge,
                        color = BrandWhite,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                    )
                }
                Text(
                    text = "${strings.pkrPrefix} ${ride.farePkr}",
                    style = MaterialTheme.typography.titleLarge,
                    fontFamily = JetBrainsMonoFontFamily,
                    fontWeight = FontWeight.Bold,
                    color = BrandDarkGreen
                )
            }

            if (status == RideStatus.SEARCHING) {
                LinearProgressIndicator(
                    modifier = Modifier.fillMaxWidth(),
                    color = BrandDarkGreen,
                    trackColor = BrandMintWash
                )
                Text(
                    text = if (isTestMode) strings.searchingDriverHint else strings.waitingDriverAcceptHint,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (isTestMode) {
                    LargeActionButton(
                        text = strings.simulateAcceptTest,
                        icon = Icons.Filled.PlayArrow,
                        testTag = "simulate_driver_accept_button",
                        onClick = { viewModel.simulateTestDriverAccept(ride.id, strings.noTestDriverMsg) }
                    )
                } else if (incomingOffers.isNotEmpty()) {
                    Text(
                        text = strings.counterOffersTitle,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        incomingOffers.forEach { offer ->
                            Surface(
                                color = BrandMintWash,
                                shape = RoundedCornerShape(14.dp),
                                border = BorderStroke(1.dp, BrandDarkGreen.copy(alpha = 0.5f))
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        if (!offer.driverPhotoUrl.isNullOrBlank()) {
                                            AsyncImage(
                                                model = offer.driverPhotoUrl,
                                                contentDescription = offer.driverName,
                                                contentScale = ContentScale.Crop,
                                                modifier = Modifier
                                                    .size(42.dp)
                                                    .clip(CircleShape)
                                            )
                                        } else {
                                            Surface(
                                                shape = CircleShape,
                                                color = BrandDarkGreen.copy(alpha = 0.14f),
                                                modifier = Modifier.size(42.dp)
                                            ) {
                                                Box(contentAlignment = Alignment.Center) {
                                                    Icon(
                                                        Icons.Filled.Person,
                                                        contentDescription = offer.driverName,
                                                        tint = BrandDarkGreen,
                                                        modifier = Modifier.size(22.dp)
                                                    )
                                                }
                                            }
                                        }
                                        AsyncImage(
                                            model = offer.driverVehiclePhotoUri?.takeIf { it.isNotBlank() }?.let(Uri::parse),
                                            contentDescription = offer.driverVehicleModel ?: strings.vehicleTitle(vehicle),
                                            placeholder = painterResource(id = vehicle.photoRes),
                                            error = painterResource(id = vehicle.photoRes),
                                            fallback = painterResource(id = vehicle.photoRes),
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier
                                                .size(width = 56.dp, height = 42.dp)
                                                .clip(RoundedCornerShape(10.dp))
                                        )
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = offer.driverName,
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = FontWeight.Bold,
                                                color = BrandBlack
                                            )
                                            val vehicleSubtitle = listOfNotNull(
                                                offer.driverVehicleModel?.takeIf { it.isNotBlank() },
                                                offer.driverPlate.takeIf { it.isNotBlank() }
                                            ).joinToString(" • ")
                                            Text(
                                                text = "$vehicleSubtitle • ★ ${offer.driverRating}",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = BrandBlack.copy(alpha = 0.78f)
                                            )
                                        }
                                        Text(
                                            text = "${strings.pkrPrefix} ${offer.proposedFarePkr}",
                                            style = MaterialTheme.typography.titleMedium,
                                            fontFamily = JetBrainsMonoFontFamily,
                                            fontWeight = FontWeight.Bold,
                                            color = BrandDarkGreen
                                        )
                                    }
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        OutlinedButton(
                                            onClick = { viewModel.rejectCounterOffer(offer, strings.counterOfferRejectedMsg) },
                                            shape = RoundedCornerShape(12.dp),
                                            modifier = Modifier
                                                .weight(1f)
                                                .height(48.dp)
                                                .testTag("reject_offer_${offer.id}")
                                        ) {
                                            Text(
                                                text = strings.rejectOfferButton,
                                                color = BrandDanger,
                                                fontWeight = FontWeight.SemiBold,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                        Button(
                                            onClick = { viewModel.acceptCounterOffer(offer) },
                                            colors = ButtonDefaults.buttonColors(containerColor = BrandDarkGreen),
                                            shape = RoundedCornerShape(12.dp),
                                            modifier = Modifier
                                                .weight(1.4f)
                                                .height(48.dp)
                                                .testTag("accept_offer_${offer.id}")
                                        ) {
                                            Text(
                                                text = strings.acceptOfferButton,
                                                fontWeight = FontWeight.Bold,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            } else {
                // Driver Profile + Realistic Vehicle Photo Card
                val vehicleModelDisplay = ride.driverVehicleModel.ifBlank { strings.vehicleTitle(vehicle) }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    AsyncImage(
                        model = ride.driverVehiclePhotoUri.takeIf { it.isNotBlank() }?.let(Uri::parse),
                        contentDescription = vehicleModelDisplay,
                        placeholder = painterResource(id = vehicle.photoRes),
                        error = painterResource(id = vehicle.photoRes),
                        fallback = painterResource(id = vehicle.photoRes),
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(width = 96.dp, height = 72.dp)
                            .clip(RoundedCornerShape(14.dp))
                    )
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            if (ride.driverPhotoUrl.isNotBlank()) {
                                AsyncImage(
                                    model = ride.driverPhotoUrl,
                                    contentDescription = ride.driverName,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .size(32.dp)
                                        .clip(CircleShape)
                                )
                            } else {
                                Surface(
                                    shape = CircleShape,
                                    color = BrandMintWash,
                                    modifier = Modifier.size(32.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            Icons.Filled.Person,
                                            contentDescription = ride.driverName,
                                            tint = BrandDarkGreen,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                            }
                            Text(
                                text = ride.driverName,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Text(
                            text = listOfNotNull(
                                vehicleModelDisplay,
                                ride.driverPlate.takeIf { it.isNotBlank() }
                            ).joinToString(" • "),
                            style = MaterialTheme.typography.bodySmall,
                            fontFamily = JetBrainsMonoFontFamily,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                Icons.Filled.Star,
                                contentDescription = null,
                                tint = BrandGold,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = "${ride.driverRating}",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }

                // 4-Digit Start Ride PIN Card
                Surface(
                    color = BrandMintWash,
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.dp, BrandDarkGreen.copy(alpha = 0.45f))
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
                                text = strings.ridePinLabel,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = BrandBlack
                            )
                            Text(
                                text = strings.sharePinInstruction,
                                style = MaterialTheme.typography.bodySmall,
                                color = BrandBlack.copy(alpha = 0.78f)
                            )
                        }
                        Surface(
                            color = BrandBlack,
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Text(
                                text = ride.ridePin,
                                style = MaterialTheme.typography.headlineSmall,
                                fontFamily = JetBrainsMonoFontFamily,
                                fontWeight = FontWeight.Bold,
                                color = BrandWhite,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                            )
                        }
                    }
                }

                if (isTestMode) {
                    LargeActionButton(
                        text = strings.advanceTripTest,
                        icon = Icons.Filled.PlayArrow,
                        testTag = "advance_ride_demo_button",
                        onClick = { viewModel.advancePassengerRideTestStep(ride, strings.noTestDriverMsg) }
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (ride.driverPhone.isNotBlank()) {
                        OutlinedButton(
                            onClick = {
                                try {
                                    context.startActivity(
                                        Intent(Intent.ACTION_DIAL, Uri.parse("tel:${ride.driverPhone.trim()}"))
                                    )
                                } catch (_: ActivityNotFoundException) {
                                    viewModel.showFeedback(strings.noPhoneDialerMsg)
                                }
                            },
                            modifier = Modifier
                                .weight(1f)
                                .height(50.dp)
                                .testTag("call_driver_button"),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Icon(Icons.Filled.Call, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(strings.callDriver, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }

                    Button(
                        onClick = { showSosDialog = true },
                        modifier = Modifier
                            .let { if (ride.driverPhone.isBlank()) it.fillMaxWidth() else it }
                            .height(50.dp)
                            .testTag("sos_button"),
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = BrandDanger,
                            contentColor = BrandWhite
                        )
                    ) {
                        Icon(Icons.Filled.Warning, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(strings.sosButton, fontWeight = FontWeight.Bold)
                    }
                }
            }

            if (status != RideStatus.IN_PROGRESS) {
                TextButton(
                    onClick = { viewModel.cancelPassengerRide(ride.id) },
                    modifier = Modifier
                        .align(Alignment.CenterHorizontally)
                        .testTag("cancel_ride_button")
                ) {
                    Icon(Icons.Filled.Cancel, contentDescription = null, tint = BrandDanger)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(strings.cancelRideButton, color = BrandDanger)
                }
            }
        }
    }
}

@Composable
private fun CompletedRideRatingCard(
    ride: RideEntity,
    onSubmitRating: (Int) -> Unit
) {
    val strings = LocalAppStrings.current
    var stars by remember { mutableIntStateOf(5) }

    Card(
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(2.dp, BrandDarkGreen)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Icon(
                imageVector = Icons.Filled.CheckCircle,
                contentDescription = null,
                tint = BrandSuccess,
                modifier = Modifier.size(52.dp)
            )
            Text(
                text = strings.tripCompletedTitle,
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = "${ride.pickup} → ${ride.dropoff}",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = "${strings.pkrPrefix} ${ride.farePkr}",
                style = MaterialTheme.typography.headlineMedium,
                fontFamily = JetBrainsMonoFontFamily,
                fontWeight = FontWeight.Bold,
                color = BrandDarkGreen
            )
            Text(
                text = "${strings.rateDriverTitle}: ${ride.driverName}",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                for (i in 1..5) {
                    IconButton(
                        onClick = { stars = i },
                        modifier = Modifier.size(48.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Star,
                            contentDescription = "$i",
                            tint = if (i <= stars) BrandGold else MaterialTheme.colorScheme.outline,
                            modifier = Modifier.size(34.dp)
                        )
                    }
                }
            }
            LargeActionButton(
                text = strings.submitRatingDone,
                icon = Icons.Filled.CheckCircle,
                testTag = "submit_rating_button",
                onClick = { onSubmitRating(stars) }
            )
        }
    }
}

@Composable
fun PassengerRidesScreen(
    rides: List<RideEntity>,
    isTestMode: Boolean,
    onBookAgain: (RideEntity) -> Unit
) {
    val strings = LocalAppStrings.current
    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        if (rides.isEmpty()) {
            Column(
                modifier = Modifier
                    .widthIn(max = 600.dp)
                    .padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.DirectionsCar,
                    contentDescription = null,
                    tint = BrandDarkGreen,
                    modifier = Modifier.size(56.dp)
                )
                Text(
                    text = strings.noRidesYet,
                    style = MaterialTheme.typography.bodyLarge
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .widthIn(max = 600.dp)
                    .fillMaxSize()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (isTestMode) {
                    item { DemoModeBanner(text = strings.testModeBanner) }
                }
                items(rides, key = { it.id }) { ride ->
                    val vehicle = VehicleType.fromId(ride.vehicleType)
                    val status = RideStatus.fromCode(ride.status)
                    Card(
                        shape = RoundedCornerShape(18.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Image(
                                painter = painterResource(id = vehicle.photoRes),
                                contentDescription = strings.vehicleTitle(vehicle),
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .size(width = 86.dp, height = 68.dp)
                                    .clip(RoundedCornerShape(12.dp))
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "${ride.pickup} → ${ride.dropoff}",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "${strings.vehicleTitle(vehicle)} • ${strings.statusLabel(status)}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (status == RideStatus.COMPLETED) BrandSuccess else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = "${strings.pkrPrefix} ${ride.farePkr} • ${strings.paymentLabel(PaymentMethod.fromCode(ride.paymentMethod), isTestMode)}",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    color = BrandDarkGreen
                                )
                            }
                            OutlinedButton(
                                onClick = { onBookAgain(ride) },
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(strings.bookAgain)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun WalletScreen(
    balancePkr: Int,
    transactions: List<WalletTransactionEntity>,
    isTestMode: Boolean,
    onTopUp: (Int, String) -> Unit
) {
    val strings = LocalAppStrings.current
    val dateFormat = remember { SimpleDateFormat("dd MMM, hh:mm a", Locale.getDefault()) }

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
            if (isTestMode) {
                item { DemoModeBanner(text = strings.testWalletDisclaimer) }
            }
            item {
                Card(
                    shape = RoundedCornerShape(24.dp),
                    colors = CardDefaults.cardColors(containerColor = BrandBlack)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(
                                Brush.linearGradient(
                                    listOf(BrandBlack, BrandDeepGreen, BrandDarkGreen)
                                )
                            )
                            .padding(22.dp)
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = strings.walletBalanceTitle,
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
                                text = "${strings.pkrPrefix} $balancePkr",
                                style = MaterialTheme.typography.displaySmall,
                                fontFamily = JetBrainsMonoFontFamily,
                                fontWeight = FontWeight.Bold,
                                color = BrandWhite,
                                modifier = Modifier.testTag("wallet_balance_text")
                            )
                        }
                    }
                }
            }
            if (isTestMode) {
                item {
                    Card(
                        shape = RoundedCornerShape(20.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(
                                text = "${strings.addTestFundsTitle} (${strings.topUpViaTest})",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Button(
                                    onClick = { onTopUp(500, "JazzCash Test") },
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .testTag("topup_500_button"),
                                    shape = RoundedCornerShape(12.dp),
                                    colors = ButtonDefaults.buttonColors(containerColor = BrandDarkGreen)
                                ) {
                                    Text("+500", fontFamily = JetBrainsMonoFontFamily, fontWeight = FontWeight.Bold)
                                }
                                Button(
                                    onClick = { onTopUp(1000, "Easypaisa Test") },
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .testTag("topup_1000_button"),
                                    shape = RoundedCornerShape(12.dp),
                                    colors = ButtonDefaults.buttonColors(containerColor = BrandBlack)
                                ) {
                                    Text("+1000", fontFamily = JetBrainsMonoFontFamily, fontWeight = FontWeight.Bold)
                                }
                                Button(
                                    onClick = { onTopUp(2000, "Test Card") },
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp),
                                    shape = RoundedCornerShape(12.dp),
                                    colors = ButtonDefaults.buttonColors(containerColor = BrandDarkGreen)
                                ) {
                                    Text("+2000", fontFamily = JetBrainsMonoFontFamily, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }
            } else {
                item {
                    Card(
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
                    ) {
                        Text(
                            text = strings.walletPublicNotice,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(14.dp)
                        )
                    }
                }
            }
            item {
                Text(
                    text = strings.transactionHistory,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
            }
            if (transactions.isEmpty()) {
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
                items(transactions, key = { it.id }) { tx ->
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
                                            imageVector = Icons.Filled.Payments,
                                            contentDescription = null,
                                            tint = if (tx.isCredit) BrandDarkGreen else BrandDanger,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                }
                                Column {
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
        }
    }
}
