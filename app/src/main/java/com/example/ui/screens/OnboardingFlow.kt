package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Translate
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.model.AppLanguage
import com.example.model.UserRole
import com.example.model.VehicleType
import com.example.ui.components.ApniSawariEmblem
import com.example.ui.components.ApniSawariLogo
import com.example.ui.i18n.LocalAppStrings
import com.example.ui.theme.BrandBlack
import com.example.ui.theme.BrandDarkGreen
import com.example.ui.theme.BrandDeepGreen
import com.example.ui.theme.BrandMintContainer
import com.example.ui.theme.BrandMintWash
import com.example.ui.theme.BrandWhite

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun SplashScreen(
    onSkip: () -> Unit,
    onSecretOwnerAccess: () -> Unit = {}
) {
    val strings = LocalAppStrings.current
    val haptic = LocalHapticFeedback.current
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(BrandBlack, BrandDeepGreen, BrandDarkGreen)
                )
            )
            .statusBarsPadding()
            .navigationBarsPadding()
            .clickable(onClick = onSkip),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp),
            modifier = Modifier
                .testTag("splash_secret_logo_trigger")
                .combinedClickable(
                    onClick = onSkip,
                    onLongClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        onSecretOwnerAccess()
                    }
                )
                .padding(24.dp)
        ) {
            ApniSawariEmblem(size = 112.dp, inverted = true)
            Text(
                text = "Apni Sawari",
                style = MaterialTheme.typography.displaySmall,
                fontWeight = FontWeight.Bold,
                color = BrandWhite
            )
            Text(
                text = "اپنی سواری",
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
                color = BrandMintContainer
            )
            Text(
                text = strings.splashSubtitle,
                style = MaterialTheme.typography.bodyLarge,
                color = BrandWhite.copy(alpha = 0.85f),
                textAlign = TextAlign.Center
            )
        }

        TextButton(
            onClick = onSkip,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 24.dp)
                .testTag("splash_skip_button")
        ) {
            Text(
                text = strings.continueButton,
                color = BrandWhite,
                style = MaterialTheme.typography.labelLarge
            )
        }
    }
}

@Composable
fun RoleSelectionScreen(
    selectedLanguage: AppLanguage,
    onSelectLanguage: (AppLanguage) -> Unit,
    onSelectRole: (UserRole) -> Unit,
    onSecretOwnerAccess: () -> Unit = {}
) {
    WelcomeSetupScreen(
        selectedLanguage = selectedLanguage,
        onSelectLanguage = onSelectLanguage,
        onSelectRole = onSelectRole,
        onSecretOwnerAccess = onSecretOwnerAccess
    )
}

@Composable
fun SelectionScreen(
    selectedLanguage: AppLanguage,
    onSelectLanguage: (AppLanguage) -> Unit,
    onSelectRole: (UserRole) -> Unit,
    onSecretOwnerAccess: () -> Unit = {}
) {
    RoleSelectionScreen(
        selectedLanguage = selectedLanguage,
        onSelectLanguage = onSelectLanguage,
        onSelectRole = onSelectRole,
        onSecretOwnerAccess = onSecretOwnerAccess
    )
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun WelcomeSetupScreen(
    selectedLanguage: AppLanguage,
    onSelectLanguage: (AppLanguage) -> Unit,
    onSelectRole: (UserRole) -> Unit,
    onSecretOwnerAccess: () -> Unit = {}
) {
    val strings = LocalAppStrings.current
    val haptic = LocalHapticFeedback.current
    val vehicles = VehicleType.entries
    val pagerState = rememberPagerState(pageCount = { vehicles.size })
    var secretTapCount by remember { mutableIntStateOf(0) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
            .navigationBarsPadding(),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 600.dp)
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Header with Logo (secret long-press / 5-tap entry point kept discreet for owner)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                ApniSawariLogo(
                    emblemSize = 44.dp,
                    onDarkSurface = false,
                    showSubtitle = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 56.dp)
                        .testTag("onboarding_secret_logo_trigger")
                        .combinedClickable(
                            onClick = {
                                secretTapCount += 1
                                if (secretTapCount >= 5) {
                                    secretTapCount = 0
                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                    onSecretOwnerAccess()
                                }
                            },
                            onLongClick = {
                                secretTapCount = 0
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                onSecretOwnerAccess()
                            }
                        )
                        .padding(vertical = 4.dp)
                )
            }

            // Realistic Vehicle Photography Showcase
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = strings.ourFleetTitle,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Text(
                    text = strings.ourFleetSubtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                HorizontalPager(
                    state = pagerState,
                    contentPadding = PaddingValues(end = 24.dp),
                    pageSpacing = 12.dp,
                    modifier = Modifier.fillMaxWidth()
                ) { page ->
                    val vehicle = vehicles[page]
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(190.dp),
                        shape = RoundedCornerShape(22.dp),
                        border = BorderStroke(1.5.dp, BrandDarkGreen.copy(alpha = 0.5f)),
                        elevation = CardDefaults.cardElevation(defaultElevation = 3.dp)
                    ) {
                        Box(modifier = Modifier.fillMaxSize()) {
                            Image(
                                painter = painterResource(id = vehicle.photoRes),
                                contentDescription = strings.vehicleTitle(vehicle),
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(
                                        Brush.verticalGradient(
                                            colors = listOf(
                                                Color.Transparent,
                                                BrandBlack.copy(alpha = 0.85f)
                                            )
                                        )
                                    )
                            )
                            Column(
                                modifier = Modifier
                                    .align(Alignment.BottomStart)
                                    .padding(14.dp)
                            ) {
                                Surface(
                                    color = BrandDarkGreen,
                                    shape = RoundedCornerShape(50)
                                ) {
                                    Text(
                                        text = "${vehicle.seats} ${strings.seatUnit}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = BrandWhite,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp)
                                    )
                                }
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = strings.vehicleTitle(vehicle),
                                    style = MaterialTheme.typography.titleLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = BrandWhite
                                )
                                Text(
                                    text = strings.vehicleDesc(vehicle),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = BrandWhite.copy(alpha = 0.88f)
                                )
                            }
                        }
                    }
                }

                // Pager Dots
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    repeat(vehicles.size) { index ->
                        val active = pagerState.currentPage == index
                        Box(
                            modifier = Modifier
                                .padding(horizontal = 4.dp)
                                .height(8.dp)
                                .width(if (active) 22.dp else 8.dp)
                                .clip(CircleShape)
                                .background(if (active) BrandDarkGreen else BrandDarkGreen.copy(alpha = 0.28f))
                        )
                    }
                }
            }

            // Language Selection (Large tactile buttons)
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Translate,
                            contentDescription = null,
                            tint = BrandDarkGreen
                        )
                        Text(
                            text = strings.chooseLanguage,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Text(
                        text = strings.chooseLanguageHint,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        LanguageChoiceCard(
                            title = "اردو",
                            subtitle = "دائیں سے بائیں (RTL)",
                            selected = selectedLanguage == AppLanguage.URDU,
                            onClick = { onSelectLanguage(AppLanguage.URDU) },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("language_urdu_button")
                        )
                        LanguageChoiceCard(
                            title = "English",
                            subtitle = "Left-to-Right (LTR)",
                            selected = selectedLanguage == AppLanguage.ENGLISH,
                            onClick = { onSelectLanguage(AppLanguage.ENGLISH) },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("language_english_button")
                        )
                    }
                }
            }

            // Public Role Selection ONLY (Passenger & Driver — Owner is strictly secret login)
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = strings.selectRoleTitle,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = strings.selectRoleSubtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                RoleChoiceCard(
                    title = strings.rolePassengerTitle,
                    description = strings.rolePassengerDesc,
                    icon = Icons.Filled.Person,
                    accentColor = BrandDarkGreen,
                    onClick = { onSelectRole(UserRole.PASSENGER) },
                    testTag = "role_passenger_button"
                )
                RoleChoiceCard(
                    title = strings.roleDriverTitle,
                    description = strings.roleDriverDesc,
                    icon = Icons.Filled.DirectionsCar,
                    accentColor = BrandBlack,
                    onClick = { onSelectRole(UserRole.DRIVER) },
                    testTag = "role_driver_button"
                )
            }

            Spacer(modifier = Modifier.height(12.dp))
        }
    }
}

@Composable
private fun LanguageChoiceCard(
    title: String,
    subtitle: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .height(74.dp)
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(16.dp),
        color = if (selected) BrandDarkGreen else MaterialTheme.colorScheme.surfaceVariant,
        border = BorderStroke(2.dp, if (selected) BrandDarkGreen else MaterialTheme.colorScheme.outline)
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = if (selected) BrandWhite else MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (selected) BrandMintContainer else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (selected) {
                Icon(
                    imageVector = Icons.Filled.CheckCircle,
                    contentDescription = null,
                    tint = BrandWhite,
                    modifier = Modifier.size(22.dp)
                )
            }
        }
    }
}

@Composable
private fun RoleChoiceCard(
    title: String,
    description: String,
    icon: ImageVector,
    accentColor: Color,
    onClick: () -> Unit,
    testTag: String
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag(testTag)
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.5.dp, accentColor.copy(alpha = 0.55f)),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Surface(
                color = accentColor,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.size(52.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = icon,
                        contentDescription = title,
                        tint = BrandWhite,
                        modifier = Modifier.size(28.dp)
                    )
                }
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = description,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Surface(
                color = BrandMintWash,
                shape = RoundedCornerShape(50)
            ) {
                Text(
                    text = "→",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = BrandDarkGreen,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                )
            }
        }
    }
}
