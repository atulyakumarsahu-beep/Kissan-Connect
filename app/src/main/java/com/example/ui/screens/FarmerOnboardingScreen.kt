package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.localization.AppLanguage
import com.example.localization.LocalStrings
import com.example.model.FarmingType
import com.example.model.IndiaAgriCatalog
import com.example.ui.components.LanguageSwitcherPills
import com.example.ui.components.localizedLabel
import kotlin.random.Random

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
fun FarmerOnboardingScreen(
    initialName: String,
    currentLanguage: AppLanguage,
    isLoading: Boolean,
    onSelectLanguage: (AppLanguage) -> Unit,
    onSubmitProfile: (
        displayName: String,
        digits10: String,
        state: String,
        district: String,
        village: String,
        crops: List<String>,
        farmSizeAcres: Double,
        farmingType: FarmingType,
        bio: String?
    ) -> Unit,
    onSignOut: () -> Unit
) {
    val strings = LocalStrings.current

    var displayName by remember { mutableStateOf(initialName) }
    var mobileDigits by remember { mutableStateOf("") }
    var issuedOtp by remember { mutableStateOf<String?>(null) }
    var enteredOtp by remember { mutableStateOf("") }
    var isOtpVerified by remember { mutableStateOf(false) }

    var selectedState by remember { mutableStateOf(IndiaAgriCatalog.indianStates.first()) }
    var stateExpanded by remember { mutableStateOf(false) }
    var district by remember { mutableStateOf("") }
    var village by remember { mutableStateOf("") }
    var farmSizeText by remember { mutableStateOf("2.5") }
    var selectedFarmingType by remember { mutableStateOf(FarmingType.MIXED) }
    var selectedCrops by remember { mutableStateOf(setOf("Paddy / Rice")) }
    var bio by remember { mutableStateOf("") }
    var localError by remember { mutableStateOf<String?>(null) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding()
            .imePadding()
            .verticalScroll(rememberScrollState()),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 600.dp)
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                LanguageSwitcherPills(
                    currentLanguage = currentLanguage,
                    onSelectLanguage = onSelectLanguage
                )
                IconButton(
                    onClick = onSignOut,
                    modifier = Modifier.testTag("onboarding_sign_out_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.Logout,
                        contentDescription = strings.signOut
                    )
                }
            }

            Text(
                text = strings.farmerRegistrationTitle,
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = strings.farmerRegistrationSubtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            OutlinedTextField(
                value = displayName,
                onValueChange = { displayName = it },
                label = { Text(strings.fullNameLabel) },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("farmer_name_input")
            )

            // Mobile Number + OTP Verification Card
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Filled.PhoneAndroid,
                            contentDescription = strings.mobileNumberLabel,
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = strings.mobileNumberLabel,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedTextField(
                            value = mobileDigits,
                            onValueChange = { input ->
                                val cleaned = input.filter { it.isDigit() }.take(10)
                                if (cleaned != mobileDigits) {
                                    mobileDigits = cleaned
                                    isOtpVerified = false
                                    issuedOtp = null
                                    enteredOtp = ""
                                }
                            },
                            prefix = { Text("+91 ") },
                            supportingText = { Text(strings.mobileHelper) },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            enabled = !isOtpVerified,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("mobile_number_input")
                        )
                        if (!isOtpVerified) {
                            OutlinedButton(
                                onClick = {
                                    if (!mobileDigits.matches(Regex("^[6-9][0-9]{9}$"))) {
                                        localError = strings.errorInvalidMobile
                                    } else {
                                        localError = null
                                        issuedOtp = Random.nextInt(100000, 999999).toString()
                                    }
                                },
                                modifier = Modifier.testTag("send_otp_button")
                            ) {
                                Text(strings.sendOtp)
                            }
                        }
                    }

                    if (issuedOtp != null && !isOtpVerified) {
                        Surface(
                            color = MaterialTheme.colorScheme.secondaryContainer,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = strings.otpHintDemo.format(issuedOtp),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.padding(10.dp)
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            OutlinedTextField(
                                value = enteredOtp,
                                onValueChange = { enteredOtp = it.filter { c -> c.isDigit() }.take(6) },
                                label = { Text(strings.otpLabel) },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                singleLine = true,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("otp_code_input")
                            )
                            Button(
                                onClick = {
                                    if (enteredOtp == issuedOtp) {
                                        isOtpVerified = true
                                        localError = null
                                    } else {
                                        localError = strings.errorVerifyOtpFirst
                                    }
                                },
                                modifier = Modifier.testTag("verify_otp_button")
                            ) {
                                Text(strings.verifyOtp)
                            }
                        }
                    }

                    if (isOtpVerified) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Filled.CheckCircle,
                                contentDescription = strings.otpVerifiedLabel,
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "${strings.otpVerifiedLabel} (+91 $mobileDigits)",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
            }

            // State dropdown
            ExposedDropdownMenuBox(
                expanded = stateExpanded,
                onExpandedChange = { stateExpanded = !stateExpanded }
            ) {
                OutlinedTextField(
                    value = selectedState,
                    onValueChange = {},
                    readOnly = true,
                    label = { Text(strings.stateLabel) },
                    trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = stateExpanded) },
                    modifier = Modifier
                        .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                        .fillMaxWidth()
                        .testTag("state_dropdown")
                )
                ExposedDropdownMenu(
                    expanded = stateExpanded,
                    onDismissRequest = { stateExpanded = false }
                ) {
                    IndiaAgriCatalog.indianStates.forEach { stateName ->
                        DropdownMenuItem(
                            text = { Text(stateName) },
                            onClick = {
                                selectedState = stateName
                                stateExpanded = false
                            }
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = district,
                    onValueChange = { district = it },
                    label = { Text(strings.districtLabel) },
                    singleLine = true,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("district_input")
                )
                OutlinedTextField(
                    value = village,
                    onValueChange = { village = it },
                    label = { Text(strings.villageLabel) },
                    singleLine = true,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("village_input")
                )
            }

            OutlinedTextField(
                value = farmSizeText,
                onValueChange = { farmSizeText = it },
                label = { Text(strings.farmSizeLabel) },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("farm_size_input")
            )

            Text(
                text = strings.farmingTypeLabel,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                FarmingType.entries.forEach { type ->
                    FilterChip(
                        selected = selectedFarmingType == type,
                        onClick = { selectedFarmingType = type },
                        label = { Text(type.localizedLabel()) },
                        modifier = Modifier.testTag("farming_type_${type.name.lowercase()}")
                    )
                }
            }

            Text(
                text = strings.cropsLabel,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                IndiaAgriCatalog.commonCrops.forEach { crop ->
                    val checked = crop in selectedCrops
                    FilterChip(
                        selected = checked,
                        onClick = {
                            selectedCrops = if (checked) {
                                selectedCrops - crop
                            } else if (selectedCrops.size < 10) {
                                selectedCrops + crop
                            } else {
                                selectedCrops
                            }
                        },
                        label = { Text(crop) }
                    )
                }
            }

            OutlinedTextField(
                value = bio,
                onValueChange = { bio = it.take(240) },
                label = { Text(strings.bioLabel) },
                minLines = 2,
                maxLines = 3,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("farmer_bio_input")
            )

            if (localError != null) {
                Surface(
                    color = MaterialTheme.colorScheme.errorContainer,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = localError ?: "",
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            }

            Button(
                onClick = {
                    val acres = farmSizeText.toDoubleOrNull()
                    when {
                        displayName.trim().length < 2 -> localError = strings.errorInvalidName
                        !mobileDigits.matches(Regex("^[6-9][0-9]{9}$")) -> localError = strings.errorInvalidMobile
                        !isOtpVerified -> localError = strings.errorVerifyOtpFirst
                        district.trim().length < 2 || village.trim().length < 2 -> localError = strings.errorInvalidLocation
                        acres == null || acres <= 0.0 -> localError = strings.errorInvalidFarmSize
                        selectedCrops.isEmpty() -> localError = strings.errorSelectCrop
                        else -> {
                            localError = null
                            onSubmitProfile(
                                displayName.trim(),
                                mobileDigits,
                                selectedState,
                                district.trim(),
                                village.trim(),
                                selectedCrops.toList(),
                                acres,
                                selectedFarmingType,
                                bio.trim().takeIf { it.isNotBlank() }
                            )
                        }
                    }
                },
                enabled = !isLoading,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp)
                    .testTag("complete_farmer_profile_button")
            ) {
                if (isLoading) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(22.dp),
                        color = MaterialTheme.colorScheme.onPrimary,
                        strokeWidth = 2.dp
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(strings.savingProfile)
                } else {
                    Text(
                        text = strings.completeProfileButton,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            Spacer(modifier = Modifier.height(24.dp))
        }
    }
}
