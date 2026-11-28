package com.example.ui.screens

import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SearchOff
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.data.model.ServiceCategory
import com.example.data.model.StudioService
import com.example.ui.components.ServiceCatalogCard
import com.example.ui.theme.ChampagneGold
import com.example.ui.theme.CrimsonAlert
import com.example.ui.theme.IvoryCream
import com.example.ui.theme.MutedSilver
import com.example.ui.theme.ObsidianBlack
import com.example.ui.theme.SlateVelvet
import com.example.ui.theme.SubtleDivider
import com.example.ui.theme.WarmGold
import com.example.ui.viewmodel.UiState

@Composable
fun ServicesScreen(
    servicesState: UiState<List<StudioService>>,
    filteredServices: List<StudioService>,
    searchQuery: String,
    selectedCategory: ServiceCategory?,
    hindiMode: Boolean,
    onSearchQueryChange: (String) -> Unit,
    onSelectCategory: (ServiceCategory?) -> Unit,
    onAddToCart: (StudioService) -> Unit,
    onOrderService: (StudioService) -> Unit,
    onPreviewService: (StudioService) -> Unit = onOrderService,
    onRetryServices: () -> Unit = {}
) {
    val displayList = filteredServices.filter { it.active }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianBlack)
    ) {
        Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (hindiMode) "सेवाएं व रेट लिस्ट • Services & Rates" else "Services & Rate List",
                        style = MaterialTheme.typography.headlineMedium,
                        color = WarmGold
                    )
                    Text(
                        text = "Live studio pricing in Indian Rupees (₹)",
                        style = MaterialTheme.typography.bodySmall,
                        color = MutedSilver
                    )
                }
                IconButton(
                    onClick = onRetryServices,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("services_refresh_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Refresh,
                        contentDescription = "Refresh services",
                        tint = ChampagneGold
                    )
                }
            }
            Spacer(modifier = Modifier.height(12.dp))

            OutlinedTextField(
                value = searchQuery,
                onValueChange = onSearchQueryChange,
                placeholder = {
                    Text(
                        if (hindiMode) "फ्रेम, मग, पासपोर्ट, वेडिंग खोजें..." else "Search frames, mugs, passport, wedding, prints...",
                        color = MutedSilver
                    )
                },
                leadingIcon = {
                    Icon(Icons.Filled.Search, contentDescription = null, tint = ChampagneGold)
                },
                trailingIcon = {
                    if (searchQuery.isNotEmpty()) {
                        IconButton(onClick = { onSearchQueryChange("") }) {
                            Icon(Icons.Filled.Close, contentDescription = "Clear search", tint = MutedSilver)
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = ChampagneGold,
                    unfocusedBorderColor = SubtleDivider,
                    focusedContainerColor = SlateVelvet,
                    unfocusedContainerColor = SlateVelvet,
                    focusedTextColor = IvoryCream,
                    unfocusedTextColor = IvoryCream
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("search_services_input")
            )
        }

        // Category Filter Chips
        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            item {
                FilterChip(
                    selected = selectedCategory == null,
                    onClick = { onSelectCategory(null) },
                    label = { Text(if (hindiMode) "सभी / All" else "All Services") },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = ChampagneGold,
                        selectedLabelColor = ObsidianBlack,
                        containerColor = SlateVelvet,
                        labelColor = IvoryCream
                    ),
                    modifier = Modifier.testTag("filter_chip_all")
                )
            }
            items(ServiceCategory.entries) { category ->
                FilterChip(
                    selected = selectedCategory == category,
                    onClick = {
                        onSelectCategory(if (selectedCategory == category) null else category)
                    },
                    label = {
                        Text(if (hindiMode) category.hindiLabel else category.displayName)
                    },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = ChampagneGold,
                        selectedLabelColor = ObsidianBlack,
                        containerColor = SlateVelvet,
                        labelColor = IvoryCream
                    ),
                    modifier = Modifier.testTag("filter_chip_${category.name}")
                )
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        when {
            servicesState is UiState.Loading -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .testTag("services_loading_state"),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        CircularProgressIndicator(color = ChampagneGold)
                        Spacer(modifier = Modifier.height(12.dp))
                        Text(
                            text = "Loading live Studio Pixy services...",
                            style = MaterialTheme.typography.bodySmall,
                            color = MutedSilver
                        )
                    }
                }
            }
            servicesState is UiState.Error -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(32.dp)
                        .testTag("services_error_state"),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(
                            imageVector = Icons.Filled.WarningAmber,
                            contentDescription = null,
                            tint = CrimsonAlert,
                            modifier = Modifier.size(56.dp)
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        Text(
                            text = "Unable to load services",
                            style = MaterialTheme.typography.titleMedium,
                            color = IvoryCream
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = servicesState.message,
                            style = MaterialTheme.typography.bodySmall,
                            color = MutedSilver,
                            textAlign = TextAlign.Center
                        )
                        Spacer(modifier = Modifier.height(16.dp))
                        Button(
                            onClick = onRetryServices,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = ChampagneGold,
                                contentColor = ObsidianBlack
                            ),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.testTag("services_retry_button")
                        ) {
                            Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Retry", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
            displayList.isEmpty() -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(32.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(
                            imageVector = Icons.Filled.SearchOff,
                            contentDescription = null,
                            tint = ChampagneGold.copy(alpha = 0.6f),
                            modifier = Modifier.size(56.dp)
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        Text(
                            text = if (searchQuery.isBlank() && selectedCategory == null) {
                                "No active services available"
                            } else {
                                "No matching services found"
                            },
                            style = MaterialTheme.typography.titleMedium,
                            color = IvoryCream
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = if (searchQuery.isBlank() && selectedCategory == null) {
                                "Tap Refresh to check for updated studio pricing."
                            } else {
                                "Try clearing your search filter or choosing another category."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MutedSilver,
                            textAlign = TextAlign.Center
                        )
                        Spacer(modifier = Modifier.height(14.dp))
                        OutlinedButton(
                            onClick = {
                                if (searchQuery.isNotBlank() || selectedCategory != null) {
                                    onSearchQueryChange("")
                                    onSelectCategory(null)
                                } else {
                                    onRetryServices()
                                }
                            }
                        ) {
                            Text(
                                text = if (searchQuery.isNotBlank() || selectedCategory != null) "Clear Filters" else "Refresh",
                                color = WarmGold
                            )
                        }
                    }
                }
            }
            else -> {
                BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                    val columns = if (maxWidth >= 680.dp) 2 else 1
                    LazyVerticalGrid(
                        columns = GridCells.Fixed(columns),
                        contentPadding = PaddingValues(16.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        items(
                            items = displayList,
                            key = { it.id.ifBlank { it.name } }
                        ) { service ->
                            ServiceCatalogCard(
                                service = service,
                                hindiMode = hindiMode,
                                onCardClick = { onPreviewService(service) },
                                onAddToCart = { onAddToCart(service) },
                                onWhatsAppOrder = { onOrderService(service) }
                            )
                        }
                    }
                }
            }
        }
    }
}
