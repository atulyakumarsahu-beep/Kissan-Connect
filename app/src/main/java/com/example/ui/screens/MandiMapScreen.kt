package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.localization.LocalStrings
import com.example.model.IndiaAgriCatalog
import com.example.model.MandiRate
import com.example.model.PublicFarmer
import com.example.model.RegionalMandiHub
import com.example.viewmodel.UiState
import kotlin.math.roundToInt

@Composable
fun MandiMapScreen(
    myProfile: PublicFarmer,
    mandiRatesState: UiState<List<MandiRate>>,
    isActionLoading: Boolean,
    onReportMandiRate: (
        cropName: String,
        mandiName: String,
        state: String,
        district: String,
        minPrice: Long,
        modalPrice: Long,
        maxPrice: Long,
        latitude: Double,
        longitude: Double,
        onComplete: () -> Unit
    ) -> Unit
) {
    val strings = LocalStrings.current
    val context = LocalContext.current
    var selectedStateFilter by remember { mutableStateOf<String?>(null) }
    var showReportSheet by remember { mutableStateOf(false) }

    val liveRates = (mandiRatesState as? UiState.Success)?.data.orEmpty()
    val combinedHubs = remember(liveRates) {
        val fromFirestore = liveRates.map { rate ->
            RegionalMandiHub(
                id = rate.id,
                mandiName = rate.mandiName,
                state = rate.state,
                district = rate.district,
                cropName = rate.cropName,
                minPrice = rate.minPricePerQuintal.toInt(),
                modalPrice = rate.modalPricePerQuintal.toInt(),
                maxPrice = rate.maxPricePerQuintal.toInt(),
                latitude = rate.latitude,
                longitude = rate.longitude
            )
        }
        fromFirestore + IndiaAgriCatalog.referenceMandiHubs
    }

    val filteredHubs = remember(combinedHubs, selectedStateFilter) {
        if (selectedStateFilter == null) combinedHubs
        else combinedHubs.filter { it.state.equals(selectedStateFilter, ignoreCase = true) }
    }

    var selectedHub by remember(filteredHubs) {
        mutableStateOf(filteredHubs.firstOrNull() ?: IndiaAgriCatalog.referenceMandiHubs.first())
    }

    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .widthIn(max = 640.dp)
                .fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Card(
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(132.dp)
                    ) {
                        Image(
                            painter = painterResource(id = R.drawable.img_mandi_harvest),
                            contentDescription = strings.mandiMapTitle,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(
                                    Brush.horizontalGradient(
                                        listOf(
                                            Color.Black.copy(alpha = 0.72f),
                                            Color.Black.copy(alpha = 0.25f)
                                        )
                                    )
                                )
                        )
                        Row(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(16.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.Bottom
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = strings.mandiMapTitle,
                                    style = MaterialTheme.typography.titleLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White
                                )
                                Text(
                                    text = strings.mandiSubtitle,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Color.White.copy(alpha = 0.9f)
                                )
                            }
                            Button(
                                onClick = { showReportSheet = true },
                                modifier = Modifier.testTag("report_mandi_rate_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Add,
                                    contentDescription = strings.reportMandiRate,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(strings.reportMandiRate)
                            }
                        }
                    }
                }
            }

            // Interactive India Regional Mandi Map
            item {
                Card(
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        IndiaMandiMapCanvas(
                            hubs = filteredHubs,
                            selectedHubId = selectedHub.id,
                            onSelectHub = { selectedHub = it }
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surface,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = selectedHub.mandiName,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = "${selectedHub.district}, ${selectedHub.state} • ${selectedHub.cropName}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Text(
                                        text = "₹${selectedHub.modalPrice} ${strings.perQuintalSuffix}",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                                OutlinedButton(
                                    onClick = {
                                        val encodedLabel = Uri.encode(selectedHub.mandiName)
                                        val geoUri = Uri.parse(
                                            "geo:${selectedHub.latitude},${selectedHub.longitude}?q=${selectedHub.latitude},${selectedHub.longitude}($encodedLabel)"
                                        )
                                        runCatching {
                                            context.startActivity(Intent(Intent.ACTION_VIEW, geoUri))
                                        }
                                    },
                                    modifier = Modifier.testTag("open_google_maps_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Map,
                                        contentDescription = strings.openInMaps,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(strings.openInMaps)
                                }
                            }
                        }
                    }
                }
            }

            item {
                val availableStates = combinedHubs.map { it.state }.distinct().sorted()
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    item {
                        FilterChip(
                            selected = selectedStateFilter == null,
                            onClick = { selectedStateFilter = null },
                            label = { Text(strings.allCategories) }
                        )
                    }
                    items(availableStates) { st ->
                        FilterChip(
                            selected = selectedStateFilter == st,
                            onClick = {
                                selectedStateFilter = if (selectedStateFilter == st) null else st
                            },
                            label = { Text(st) }
                        )
                    }
                }
            }

            if (mandiRatesState is UiState.Loading) {
                item {
                    Box(modifier = Modifier.fillMaxWidth().padding(12.dp), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(modifier = Modifier.size(24.dp))
                    }
                }
            }

            items(filteredHubs, key = { it.id }) { hub ->
                val isSelected = hub.id == selectedHub.id
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = if (isSelected) {
                            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
                        } else {
                            MaterialTheme.colorScheme.surface
                        }
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { selectedHub = hub }
                        .testTag("mandi_rate_card_${hub.id}")
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(42.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(MaterialTheme.colorScheme.secondaryContainer),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Storefront,
                                contentDescription = hub.mandiName,
                                tint = MaterialTheme.colorScheme.secondary
                            )
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "${hub.cropName} • ${hub.mandiName}",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "${hub.district}, ${hub.state}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = "${strings.minPriceLabel}: ₹${hub.minPrice}  •  ${strings.maxPriceLabel}: ₹${hub.maxPrice}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                text = "₹${hub.modalPrice}",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = strings.perQuintalSuffix,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
    }

    if (showReportSheet) {
        ReportMandiRateSheet(
            defaultState = myProfile.state,
            defaultDistrict = myProfile.district,
            defaultCrop = myProfile.crops.firstOrNull() ?: "Paddy / Rice",
            isLoading = isActionLoading,
            onDismiss = { showReportSheet = false },
            onSubmit = { crop, mandi, state, district, minP, modalP, maxP ->
                val refHub = IndiaAgriCatalog.referenceMandiHubs.firstOrNull {
                    it.state.equals(state, ignoreCase = true)
                }
                onReportMandiRate(
                    crop,
                    mandi,
                    state,
                    district,
                    minP,
                    modalP,
                    maxP,
                    refHub?.latitude ?: 21.1458,
                    refHub?.longitude ?: 79.0882
                ) {
                    showReportSheet = false
                }
            }
        )
    }
}

@Composable
private fun IndiaMandiMapCanvas(
    hubs: List<RegionalMandiHub>,
    selectedHubId: String,
    onSelectHub: (RegionalMandiHub) -> Unit
) {
    val mapStrokeColor = MaterialTheme.colorScheme.primary
    val mapFillColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
    val gridColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f)

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxWidth()
            .height(210.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(MaterialTheme.colorScheme.surface)
    ) {
        val widthPx = constraints.maxWidth.toFloat().coerceAtLeast(1f)
        val heightPx = constraints.maxHeight.toFloat().coerceAtLeast(1f)

        Canvas(modifier = Modifier.fillMaxSize()) {
            // Subtle latitude/longitude grid
            for (i in 1..4) {
                val y = size.height * (i / 5f)
                drawLine(gridColor, Offset(0f, y), Offset(size.width, y), strokeWidth = 1f)
                val x = size.width * (i / 5f)
                drawLine(gridColor, Offset(x, 0f), Offset(x, size.height), strokeWidth = 1f)
            }

            // Stylized India agricultural region silhouette
            val indiaPath = Path().apply {
                moveTo(size.width * 0.44f, size.height * 0.08f) // Kashmir
                lineTo(size.width * 0.56f, size.height * 0.14f)
                lineTo(size.width * 0.52f, size.height * 0.26f)
                lineTo(size.width * 0.68f, size.height * 0.34f) // UP / Bihar
                lineTo(size.width * 0.85f, size.height * 0.30f) // North East
                lineTo(size.width * 0.77f, size.height * 0.45f) // West Bengal / Odisha
                lineTo(size.width * 0.66f, size.height * 0.58f) // Coastal Andhra
                lineTo(size.width * 0.53f, size.height * 0.89f) // Kanyakumari
                lineTo(size.width * 0.43f, size.height * 0.78f) // Kerala / Karnataka
                lineTo(size.width * 0.35f, size.height * 0.54f) // Maharashtra
                lineTo(size.width * 0.23f, size.height * 0.44f) // Gujarat
                lineTo(size.width * 0.30f, size.height * 0.30f) // Rajasthan
                lineTo(size.width * 0.38f, size.height * 0.16f) // Punjab
                close()
            }
            drawPath(indiaPath, color = mapFillColor)
            drawPath(indiaPath, color = mapStrokeColor, style = Stroke(width = 3f))
        }

        // Plot pins using India lat/lon bounding box (lat 8..35, lon 68..94)
        hubs.take(14).forEach { hub ->
            val normX = ((hub.longitude - 68.0) / (94.0 - 68.0)).coerceIn(0.08, 0.92)
            val normY = (1.0 - (hub.latitude - 8.0) / (35.0 - 8.0)).coerceIn(0.08, 0.90)
            val xPx = (normX * widthPx).roundToInt() - 36
            val yPx = (normY * heightPx).roundToInt() - 36
            val isSelected = hub.id == selectedHubId

            Surface(
                shape = CircleShape,
                color = if (isSelected) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.primary,
                shadowElevation = if (isSelected) 6.dp else 2.dp,
                modifier = Modifier
                    .offset { IntOffset(xPx, yPx) }
                    .size(if (isSelected) 34.dp else 26.dp)
                    .clickable { onSelectHub(hub) }
                    .testTag("map_pin_${hub.id}")
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Filled.LocationOn,
                        contentDescription = hub.mandiName,
                        tint = Color.White,
                        modifier = Modifier.size(if (isSelected) 20.dp else 15.dp)
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ReportMandiRateSheet(
    defaultState: String,
    defaultDistrict: String,
    defaultCrop: String,
    isLoading: Boolean,
    onDismiss: () -> Unit,
    onSubmit: (
        cropName: String,
        mandiName: String,
        state: String,
        district: String,
        minPrice: Long,
        modalPrice: Long,
        maxPrice: Long
    ) -> Unit
) {
    val strings = LocalStrings.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var cropName by remember { mutableStateOf(defaultCrop) }
    var mandiName by remember { mutableStateOf("") }
    var state by remember { mutableStateOf(defaultState) }
    var district by remember { mutableStateOf(defaultDistrict) }
    var minText by remember { mutableStateOf("2100") }
    var modalText by remember { mutableStateOf("2350") }
    var maxText by remember { mutableStateOf("2500") }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp)
                .imePadding(),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = strings.reportMandiRate,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )
            OutlinedTextField(
                value = cropName,
                onValueChange = { cropName = it.take(50) },
                label = { Text(strings.cropNameLabel) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = mandiName,
                onValueChange = { mandiName = it.take(80) },
                label = { Text(strings.mandiNameLabel) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("mandi_name_input")
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = state,
                    onValueChange = { state = it.take(50) },
                    label = { Text(strings.stateLabel) },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = district,
                    onValueChange = { district = it.take(50) },
                    label = { Text(strings.districtLabel) },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = minText,
                    onValueChange = { minText = it.filter { c -> c.isDigit() }.take(6) },
                    label = { Text(strings.minPriceLabel) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = modalText,
                    onValueChange = { modalText = it.filter { c -> c.isDigit() }.take(6) },
                    label = { Text(strings.modalPriceLabel) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = maxText,
                    onValueChange = { maxText = it.filter { c -> c.isDigit() }.take(6) },
                    label = { Text(strings.maxPriceLabel) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
            }

            val minP = minText.toLongOrNull() ?: 0L
            val modalP = modalText.toLongOrNull() ?: 0L
            val maxP = maxText.toLongOrNull() ?: 0L
            val isValid = cropName.trim().length >= 2 &&
                mandiName.trim().length >= 2 &&
                state.trim().length >= 2 &&
                district.trim().length >= 2 &&
                minP >= 0L && modalP in minP..maxP && maxP <= 500000L

            Button(
                onClick = {
                    if (isValid) {
                        onSubmit(cropName, mandiName, state, district, minP, modalP, maxP)
                    }
                },
                enabled = !isLoading && isValid,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("submit_mandi_rate_button")
            ) {
                if (isLoading) {
                    CircularProgressIndicator(modifier = Modifier.size(18.dp), color = MaterialTheme.colorScheme.onPrimary)
                } else {
                    Text(strings.submitRate)
                }
            }
        }
    }
}
