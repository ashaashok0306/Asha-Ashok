package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.BugReport
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.FormatSize
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Policy
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Translate
import androidx.compose.material3.AlertDialog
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
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import androidx.compose.material.icons.filled.SupportAgent
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.model.AppLanguage
import com.example.model.UserRole
import com.example.ui.components.DemoModeBanner
import com.example.ui.i18n.LocalAppStrings
import com.example.ui.theme.BrandBlack
import com.example.ui.theme.BrandDanger
import com.example.ui.theme.BrandDarkGreen
import com.example.ui.theme.BrandWhite
import com.example.ui.viewmodel.ApniSawariUiState
import com.example.ui.viewmodel.ApniSawariViewModel

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun SettingsScreen(
    state: ApniSawariUiState,
    viewModel: ApniSawariViewModel,
    onSecretOwnerAccess: () -> Unit = {},
    onSignOut: () -> Unit = {}
) {
    val strings = LocalAppStrings.current
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val prefs = state.preferences
    var footerTapCount by remember { mutableIntStateOf(0) }
    var lastFooterTapMillis by remember { mutableLongStateOf(0L) }
    var showPrivacyDialog by remember { mutableStateOf(false) }
    var showDeleteAccountDialog by remember { mutableStateOf(false) }

    var passengerName by remember(state.currentPassenger?.id, state.isTestMode, state.currentUserDisplayName) {
        mutableStateOf(state.currentPassenger?.fullName ?: state.currentUserDisplayName ?: "")
    }
    var passengerPhone by remember(state.currentPassenger?.id, state.isTestMode) {
        mutableStateOf(state.currentPassenger?.phone ?: "")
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

            // Language Switcher (Urdu RTL / English LTR)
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
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Filled.Translate, contentDescription = null, tint = BrandDarkGreen)
                        Text(strings.languageSettingTitle, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        FilterChip(
                            selected = prefs.language == AppLanguage.URDU,
                            onClick = { viewModel.selectLanguage(AppLanguage.URDU) },
                            label = { Text(strings.urduOption) },
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("settings_urdu_chip"),
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = BrandDarkGreen,
                                selectedLabelColor = BrandWhite
                            )
                        )
                        FilterChip(
                            selected = prefs.language == AppLanguage.ENGLISH,
                            onClick = { viewModel.selectLanguage(AppLanguage.ENGLISH) },
                            label = { Text(strings.englishOption) },
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("settings_english_chip"),
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = BrandDarkGreen,
                                selectedLabelColor = BrandWhite
                            )
                        )
                    }
                }
            }

            // Public Role Switcher ONLY (Passenger & Driver)
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(strings.switchRoleTitle, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    RoleSwitchChip(
                        label = strings.rolePassengerTitle,
                        icon = Icons.Filled.Person,
                        selected = prefs.role == UserRole.PASSENGER,
                        onClick = { viewModel.switchRole(UserRole.PASSENGER) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("switch_role_passenger")
                    )
                    RoleSwitchChip(
                        label = strings.roleDriverTitle,
                        icon = Icons.Filled.DirectionsCar,
                        selected = prefs.role == UserRole.DRIVER,
                        onClick = { viewModel.switchRole(UserRole.DRIVER) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("switch_role_driver")
                    )
                }
            }

            // Passenger Profile Edit Card (when in Passenger role)
            if (prefs.role == UserRole.PASSENGER) {
                Card(
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(strings.passengerProfileTitle, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        OutlinedTextField(
                            value = passengerName,
                            onValueChange = { passengerName = it },
                            label = { Text(strings.fullNameLabel) },
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("settings_passenger_name_input")
                        )
                        OutlinedTextField(
                            value = passengerPhone,
                            onValueChange = { passengerPhone = it },
                            label = { Text(strings.optionalPhoneLabel) },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("settings_passenger_phone_input")
                        )
                        Button(
                            onClick = {
                                viewModel.savePassengerProfile(
                                    fullName = passengerName,
                                    phone = passengerPhone,
                                    emptyErrorMsg = strings.passengerProfileRequiredError,
                                    savedMsg = strings.profileSavedMsg
                                )
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("settings_save_passenger_button"),
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = BrandDarkGreen)
                        ) {
                            Icon(Icons.Filled.Save, contentDescription = null)
                            Spacer(modifier = Modifier.padding(4.dp))
                            Text(strings.saveProfileButton)
                        }
                    }
                }
            }

            // Accessibility Large UI & Dark Theme
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { viewModel.setLargeSimpleMode(!prefs.largeSimpleMode) },
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            modifier = Modifier.weight(1f),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Filled.FormatSize, contentDescription = null, tint = BrandDarkGreen)
                            Column {
                                Text(strings.easyLargeModeTitle, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                Text(strings.easyLargeModeDesc, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                        Switch(
                            checked = prefs.largeSimpleMode,
                            onCheckedChange = { viewModel.setLargeSimpleMode(it) }
                        )
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { viewModel.setDarkTheme(!prefs.darkTheme) },
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            modifier = Modifier.weight(1f),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Filled.DarkMode, contentDescription = null, tint = BrandDarkGreen)
                            Text(strings.darkModeTitle, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        }
                        Switch(
                            checked = prefs.darkTheme,
                            onCheckedChange = { viewModel.setDarkTheme(it) }
                        )
                    }
                }
            }

            // Isolated Developer Test Mode Toggle (Completely separated from Public Mode data)
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                viewModel.setTestMode(
                                    enabled = !state.isTestMode,
                                    enabledMsg = strings.testModeEnabledMsg,
                                    disabledMsg = strings.testModeDisabledMsg
                                )
                            },
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            modifier = Modifier.weight(1f),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Filled.BugReport, contentDescription = null, tint = BrandDarkGreen)
                            Column {
                                Text(strings.testModeTitle, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                Text(strings.testModeDesc, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                        Switch(
                            checked = state.isTestMode,
                            onCheckedChange = {
                                viewModel.setTestMode(
                                    enabled = it,
                                    enabledMsg = strings.testModeEnabledMsg,
                                    disabledMsg = strings.testModeDisabledMsg
                                )
                            },
                            modifier = Modifier.testTag("test_mode_switch")
                        )
                    }

                    if (state.isTestMode) {
                        OutlinedButton(
                            onClick = { viewModel.resetTestSandboxData(strings.resetDoneMsg) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("reset_demo_data_button"),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Icon(Icons.Filled.RestartAlt, contentDescription = null)
                            Spacer(modifier = Modifier.padding(4.dp))
                            Text(strings.resetTestSandboxTitle)
                        }
                    }
                }
            }

            if (state.isVerifiedOwnerAccount) {
                Card(
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.5.dp, BrandDarkGreen)
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(Icons.Filled.AdminPanelSettings, contentDescription = null, tint = BrandDarkGreen)
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = strings.openOwnerPortalTitle,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = strings.openOwnerPortalDesc,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Button(
                            onClick = onSecretOwnerAccess,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("settings_open_owner_portal_button"),
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = BrandDarkGreen)
                        ) {
                            Icon(Icons.Filled.AdminPanelSettings, contentDescription = null)
                            Spacer(modifier = Modifier.padding(4.dp))
                            Text(strings.openOwnerPortalButton, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }

            // Authenticated Google Account & Sign Out
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        if (!state.currentUserPhotoUrl.isNullOrBlank()) {
                            AsyncImage(
                                model = state.currentUserPhotoUrl,
                                contentDescription = state.currentUserDisplayName ?: strings.signedInAsLabel,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(CircleShape)
                            )
                        } else {
                            Icon(Icons.Filled.AccountCircle, contentDescription = null, tint = BrandDarkGreen)
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(strings.signedInAsLabel, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            Text(
                                text = state.currentUserEmail ?: state.currentUserDisplayName ?: "Google Account",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    OutlinedButton(
                        onClick = onSignOut,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("sign_out_button"),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = strings.signOutTitle)
                        Spacer(modifier = Modifier.padding(4.dp))
                        Text(strings.signOutTitle, fontWeight = FontWeight.Bold)
                    }
                }
            }

            // Help & Support Contact
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(Icons.Filled.SupportAgent, contentDescription = null, tint = BrandDarkGreen)
                        Column(modifier = Modifier.weight(1f)) {
                            Text(strings.supportTitle, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            Text(
                                text = strings.supportDesc,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = strings.supportEmailAddress,
                                style = MaterialTheme.typography.labelMedium,
                                color = BrandDarkGreen,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                    OutlinedButton(
                        onClick = {
                            val mailIntent = Intent(Intent.ACTION_SENDTO).apply {
                                data = Uri.parse("mailto:${strings.supportEmailAddress}")
                                putExtra(Intent.EXTRA_SUBJECT, "Apni Sawari Support")
                            }
                            try {
                                context.startActivity(mailIntent)
                            } catch (_: ActivityNotFoundException) {
                                viewModel.showFeedback(strings.noEmailAppMsg)
                            }
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("settings_contact_support_button"),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(Icons.Filled.SupportAgent, contentDescription = strings.contactSupportButton)
                        Spacer(modifier = Modifier.padding(4.dp))
                        Text(strings.contactSupportButton, fontWeight = FontWeight.Bold)
                    }
                }
            }

            // Privacy Policy, Data Safety & Account Deletion (Play Store Compliance)
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(Icons.Filled.Policy, contentDescription = null, tint = BrandDarkGreen)
                        Column(modifier = Modifier.weight(1f)) {
                            Text(strings.privacyPolicyTitle, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            Text(
                                text = strings.privacyPolicyDesc,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    OutlinedButton(
                        onClick = { showPrivacyDialog = true },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("settings_privacy_policy_button"),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(Icons.Filled.Policy, contentDescription = strings.viewPrivacyPolicyButton)
                        Spacer(modifier = Modifier.padding(4.dp))
                        Text(strings.viewPrivacyPolicyButton, fontWeight = FontWeight.Bold)
                    }
                    OutlinedButton(
                        onClick = { showDeleteAccountDialog = true },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("settings_delete_account_button"),
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, BrandDanger.copy(alpha = 0.7f)),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = BrandDanger)
                    ) {
                        Icon(Icons.Filled.DeleteForever, contentDescription = strings.deleteAccountButton)
                        Spacer(modifier = Modifier.padding(4.dp))
                        Text(strings.deleteAccountButton, fontWeight = FontWeight.Bold)
                    }
                }
            }

            // Discreet App Version Footer (5 taps opens Secret Owner Access)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = 56.dp)
                    .testTag("owner_secret_footer_trigger")
                    .combinedClickable(
                        onClick = {
                            val now = System.currentTimeMillis()
                            val nextCount = if (now - lastFooterTapMillis > 8_000L) 1 else footerTapCount + 1
                            lastFooterTapMillis = now
                            if (nextCount >= 5) {
                                footerTapCount = 0
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                onSecretOwnerAccess()
                            } else {
                                footerTapCount = nextCount
                            }
                        },
                        onLongClick = {
                            footerTapCount = 0
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            onSecretOwnerAccess()
                        }
                    )
                    .padding(horizontal = 12.dp, vertical = 14.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = strings.appVersionFooter,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
            }

            Spacer(modifier = Modifier.height(12.dp))
        }
    }

    if (showPrivacyDialog) {
        AlertDialog(
            onDismissRequest = { showPrivacyDialog = false },
            title = { Text(strings.viewPrivacyPolicyButton, fontWeight = FontWeight.Bold) },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = strings.privacyPolicyBody,
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = { showPrivacyDialog = false }) {
                    Text(strings.closeButton, fontWeight = FontWeight.Bold)
                }
            }
        )
    }

    if (showDeleteAccountDialog) {
        AlertDialog(
            onDismissRequest = { showDeleteAccountDialog = false },
            title = { Text(strings.deleteAccountDialogTitle, fontWeight = FontWeight.Bold, color = BrandDanger) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = strings.deleteAccountConfirmBody,
                        style = MaterialTheme.typography.bodyMedium
                    )
                    OutlinedButton(
                        onClick = {
                            val mailIntent = Intent(Intent.ACTION_SENDTO).apply {
                                data = Uri.parse("mailto:${strings.supportEmailAddress}")
                                putExtra(Intent.EXTRA_SUBJECT, "Apni Sawari Account & Data Deletion Request")
                                putExtra(
                                    Intent.EXTRA_TEXT,
                                    "Please permanently delete my Apni Sawari account data associated with: ${state.currentUserEmail ?: ""}"
                                )
                            }
                            try {
                                context.startActivity(mailIntent)
                            } catch (_: ActivityNotFoundException) {
                                viewModel.showFeedback(strings.noEmailAppMsg)
                            }
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Text(strings.deleteAccountEmailButton)
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        showDeleteAccountDialog = false
                        viewModel.deleteMyAccount(
                            testModeMsg = strings.deleteAccountTestModeMsg,
                            recentLoginMsg = strings.deleteAccountReauthError,
                            successMsg = strings.deleteAccountSuccessMsg,
                            onDeletedSignOut = onSignOut
                        )
                    },
                    modifier = Modifier.testTag("delete_account_confirm_button"),
                    colors = ButtonDefaults.buttonColors(containerColor = BrandDanger, contentColor = BrandWhite)
                ) {
                    Text(strings.deleteAccountConfirmButton, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteAccountDialog = false }) {
                    Text(strings.closeButton)
                }
            }
        )
    }
}

@Composable
private fun RoleSwitchChip(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    FilterChip(
        selected = selected,
        onClick = onClick,
        leadingIcon = { Icon(icon, contentDescription = null) },
        label = {
            Text(
                text = label,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold
            )
        },
        modifier = modifier.height(52.dp),
        colors = FilterChipDefaults.filterChipColors(
            selectedContainerColor = BrandBlack,
            selectedLabelColor = BrandWhite,
            selectedLeadingIconColor = BrandWhite
        )
    )
}
