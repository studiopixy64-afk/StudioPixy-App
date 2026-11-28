package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AddShoppingCart
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.FullscreenExit
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.ShoppingBag
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.ZoomIn
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.example.data.model.StudioService
import com.example.ui.components.StudioServiceImage
import com.example.ui.theme.AtelierCharcoal
import com.example.ui.theme.CardBorderGold
import com.example.ui.theme.ChampagneGold
import com.example.ui.theme.IvoryCream
import com.example.ui.theme.MutedSilver
import com.example.ui.theme.ObsidianBlack
import com.example.ui.theme.SlateVelvet
import com.example.ui.theme.SubtleDivider
import com.example.ui.theme.WarmGold
import com.example.util.IntentHelpers
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ProductPreviewScreen(
    service: StudioService,
    hindiMode: Boolean,
    initialSelectedSize: String = "",
    onBack: () -> Unit,
    onAddToCart: (StudioService) -> Unit,
    onOrderNow: (service: StudioService, selectedSize: String) -> Unit
) {
    val availableSizes = remember(service.id, service.availableSizes) {
        service.parsedAvailableSizes()
    }
    var selectedSize by remember(service.id, initialSelectedSize) {
        mutableStateOf(
            when {
                initialSelectedSize.isNotBlank() -> initialSelectedSize
                availableSizes.isNotEmpty() -> availableSizes.first()
                else -> ""
            }
        )
    }

    var scale by remember(service.id) { mutableFloatStateOf(1f) }
    var offset by remember(service.id) { mutableStateOf(Offset.Zero) }
    var isEnlarged by remember(service.id) { mutableStateOf(false) }

    fun resetZoom() {
        scale = 1f
        offset = Offset.Zero
    }

    fun adjustZoom(delta: Float, containerSize: IntSize) {
        val nextScale = (scale + delta).coerceIn(1f, 4f)
        scale = nextScale
        if (nextScale <= 1.01f) {
            offset = Offset.Zero
        } else if (containerSize.width > 0 && containerSize.height > 0) {
            val maxX = ((containerSize.width * (nextScale - 1f)) / 2f).coerceAtLeast(0f)
            val maxY = ((containerSize.height * (nextScale - 1f)) / 2f).coerceAtLeast(0f)
            offset = Offset(
                x = offset.x.coerceIn(-maxX, maxX),
                y = offset.y.coerceIn(-maxY, maxY)
            )
        }
    }

    BackHandler {
        if (isEnlarged) {
            isEnlarged = false
            resetZoom()
        } else {
            onBack()
        }
    }

    Scaffold(
        containerColor = ObsidianBlack,
        topBar = {
            if (!isEnlarged) {
                TopAppBar(
                    title = {
                        Column {
                            Text(
                                text = if (hindiMode) {
                                    "${service.categoryEnum.displayName} • ${service.categoryEnum.hindiLabel}"
                                } else {
                                    service.categoryEnum.displayName
                                },
                                style = MaterialTheme.typography.titleMedium,
                                color = WarmGold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = if (hindiMode) "फुल साइज प्रीव्यू • ज़ूम करें" else "Product Image Preview",
                                style = MaterialTheme.typography.labelSmall,
                                color = MutedSilver
                            )
                        }
                    },
                    navigationIcon = {
                        IconButton(
                            onClick = onBack,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("preview_back_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = "Back",
                                tint = IvoryCream
                            )
                        }
                    },
                    actions = {
                        IconButton(
                            onClick = { isEnlarged = true },
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("preview_topbar_enlarge_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Fullscreen,
                                contentDescription = "Enlarge product image",
                                tint = ChampagneGold
                            )
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(containerColor = AtelierCharcoal)
                )
            }
        },
        bottomBar = {
            if (!isEnlarged) {
                Surface(
                    color = AtelierCharcoal,
                    border = BorderStroke(1.dp, SubtleDivider),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedButton(
                            onClick = { onAddToCart(service) },
                            border = BorderStroke(1.dp, ChampagneGold),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = WarmGold),
                            shape = RoundedCornerShape(14.dp),
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(52.dp)
                                .testTag("product_preview_add_to_cart_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.AddShoppingCart,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = if (hindiMode) "कार्ट में जोड़ें" else "Add to Cart",
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        Button(
                            onClick = { onOrderNow(service, selectedSize) },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = ChampagneGold,
                                contentColor = ObsidianBlack
                            ),
                            shape = RoundedCornerShape(14.dp),
                            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                            modifier = Modifier
                                .weight(1.3f)
                                .height(52.dp)
                                .testTag("product_preview_order_now_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.ShoppingBag,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = if (hindiMode) "ऑर्डर करें • Order Now" else "Order Now",
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }
    ) { innerPadding ->
        if (isEnlarged) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .background(ObsidianBlack)
                    .testTag("product_preview_enlarged_overlay")
            ) {
                ZoomableProductImageStage(
                    service = service,
                    scale = scale,
                    offset = offset,
                    isEnlarged = true,
                    hindiMode = hindiMode,
                    onTransform = { newScale, newOffset ->
                        scale = newScale
                        offset = newOffset
                    },
                    onDoubleTapToggle = {
                        if (scale > 1.2f) {
                            resetZoom()
                        } else {
                            scale = 2.5f
                            offset = Offset.Zero
                        }
                    },
                    onAdjustZoom = { delta, size -> adjustZoom(delta, size) },
                    onResetZoom = { resetZoom() },
                    onToggleEnlarge = {
                        isEnlarged = false
                        resetZoom()
                    },
                    modifier = Modifier.fillMaxSize()
                )

                Surface(
                    color = AtelierCharcoal.copy(alpha = 0.92f),
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.dp, CardBorderGold),
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(horizontal = 16.dp, vertical = 18.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = service.name,
                                style = MaterialTheme.typography.titleSmall,
                                color = IvoryCream,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${IntentHelpers.formatInr(service.priceInr)} / ${service.unitLabel}",
                                style = MaterialTheme.typography.labelLarge,
                                color = WarmGold,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Spacer(modifier = Modifier.width(10.dp))
                        Button(
                            onClick = {
                                isEnlarged = false
                                onOrderNow(service, selectedSize)
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = ChampagneGold,
                                contentColor = ObsidianBlack
                            ),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.testTag("enlarged_order_now_button")
                        ) {
                            Text("Order Now", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        } else {
            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                val isWide = maxWidth >= 680.dp
                if (isWide) {
                    Row(modifier = Modifier.fillMaxSize()) {
                        ZoomableProductImageStage(
                            service = service,
                            scale = scale,
                            offset = offset,
                            isEnlarged = false,
                            hindiMode = hindiMode,
                            onTransform = { newScale, newOffset ->
                                scale = newScale
                                offset = newOffset
                            },
                            onDoubleTapToggle = {
                                if (scale > 1.2f) resetZoom() else {
                                    scale = 2.5f
                                    offset = Offset.Zero
                                }
                            },
                            onAdjustZoom = { delta, size -> adjustZoom(delta, size) },
                            onResetZoom = { resetZoom() },
                            onToggleEnlarge = { isEnlarged = true },
                            modifier = Modifier
                                .weight(1.25f)
                                .fillMaxHeight()
                        )
                        ProductPreviewDetailsPane(
                            service = service,
                            hindiMode = hindiMode,
                            availableSizes = availableSizes,
                            selectedSize = selectedSize,
                            onSelectSize = { selectedSize = it },
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                        )
                    }
                } else {
                    Column(modifier = Modifier.fillMaxSize()) {
                        ZoomableProductImageStage(
                            service = service,
                            scale = scale,
                            offset = offset,
                            isEnlarged = false,
                            hindiMode = hindiMode,
                            onTransform = { newScale, newOffset ->
                                scale = newScale
                                offset = newOffset
                            },
                            onDoubleTapToggle = {
                                if (scale > 1.2f) resetZoom() else {
                                    scale = 2.5f
                                    offset = Offset.Zero
                                }
                            },
                            onAdjustZoom = { delta, size -> adjustZoom(delta, size) },
                            onResetZoom = { resetZoom() },
                            onToggleEnlarge = { isEnlarged = true },
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(0.50f)
                        )
                        ProductPreviewDetailsPane(
                            service = service,
                            hindiMode = hindiMode,
                            availableSizes = availableSizes,
                            selectedSize = selectedSize,
                            onSelectSize = { selectedSize = it },
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(0.50f)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ZoomableProductImageStage(
    service: StudioService,
    scale: Float,
    offset: Offset,
    isEnlarged: Boolean,
    hindiMode: Boolean,
    onTransform: (Float, Offset) -> Unit,
    onDoubleTapToggle: () -> Unit,
    onAdjustZoom: (Float, IntSize) -> Unit,
    onResetZoom: () -> Unit,
    onToggleEnlarge: () -> Unit,
    modifier: Modifier = Modifier
) {
    var containerSize by remember { mutableStateOf(IntSize.Zero) }

    Box(
        modifier = modifier
            .background(SlateVelvet)
            .clipToBounds()
            .onSizeChanged { containerSize = it }
            .pointerInput(service.id, containerSize) {
                detectTransformGestures { _, pan, zoom, _ ->
                    val nextScale = (scale * zoom).coerceIn(1f, 4f)
                    val nextOffset = if (nextScale <= 1.01f) {
                        Offset.Zero
                    } else {
                        val maxX = ((containerSize.width * (nextScale - 1f)) / 2f).coerceAtLeast(0f)
                        val maxY = ((containerSize.height * (nextScale - 1f)) / 2f).coerceAtLeast(0f)
                        Offset(
                            x = (offset.x + pan.x).coerceIn(-maxX, maxX),
                            y = (offset.y + pan.y).coerceIn(-maxY, maxY)
                        )
                    }
                    onTransform(nextScale, nextOffset)
                }
            }
            .pointerInput(service.id) {
                detectTapGestures(onDoubleTap = { onDoubleTapToggle() })
            }
            .testTag("product_preview_image_container")
    ) {
        StudioServiceImage(
            imageKey = service.imageKey,
            contentDescription = service.name,
            contentScale = ContentScale.Fit,
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    scaleX = scale
                    scaleY = scale
                    translationX = offset.x
                    translationY = offset.y
                }
                .testTag("product_preview_image")
        )

        // Top-left zoom hint / Popular pill
        Surface(
            color = ObsidianBlack.copy(alpha = 0.72f),
            shape = RoundedCornerShape(50),
            border = BorderStroke(1.dp, CardBorderGold),
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(12.dp)
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Filled.ZoomIn,
                    contentDescription = null,
                    tint = ChampagneGold,
                    modifier = Modifier.size(14.dp)
                )
                Spacer(modifier = Modifier.width(5.dp))
                Text(
                    text = if (scale > 1.05f) {
                        "Drag to pan • Double-tap to reset"
                    } else if (hindiMode) {
                        "ज़ूम के लिए पिंच या डबल-टैप करें"
                    } else {
                        "Pinch or double-tap to zoom"
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = IvoryCream
                )
            }
        }

        // Top-right Enlarge / Collapse button
        Surface(
            color = ObsidianBlack.copy(alpha = 0.78f),
            shape = CircleShape,
            border = BorderStroke(1.dp, CardBorderGold),
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(12.dp)
        ) {
            IconButton(
                onClick = onToggleEnlarge,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("product_preview_enlarge_button")
            ) {
                Icon(
                    imageVector = if (isEnlarged) Icons.Filled.FullscreenExit else Icons.Filled.Fullscreen,
                    contentDescription = if (isEnlarged) "Exit enlarged view" else "Enlarge image",
                    tint = WarmGold
                )
            }
        }

        // Bottom-right Zoom controls bar
        Surface(
            color = ObsidianBlack.copy(alpha = 0.82f),
            shape = RoundedCornerShape(50),
            border = BorderStroke(1.dp, CardBorderGold),
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(12.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp)
            ) {
                IconButton(
                    onClick = { onAdjustZoom(-0.5f, containerSize) },
                    enabled = scale > 1.01f,
                    modifier = Modifier
                        .size(40.dp)
                        .testTag("product_preview_zoom_out_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Remove,
                        contentDescription = "Zoom out",
                        tint = if (scale > 1.01f) WarmGold else MutedSilver,
                        modifier = Modifier.size(18.dp)
                    )
                }

                Text(
                    text = "${(scale * 100f).roundToInt()}%",
                    style = MaterialTheme.typography.labelMedium,
                    color = IvoryCream,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier
                        .padding(horizontal = 6.dp)
                        .testTag("product_preview_zoom_badge")
                )

                IconButton(
                    onClick = { onAdjustZoom(0.5f, containerSize) },
                    enabled = scale < 3.99f,
                    modifier = Modifier
                        .size(40.dp)
                        .testTag("product_preview_zoom_in_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Add,
                        contentDescription = "Zoom in",
                        tint = if (scale < 3.99f) WarmGold else MutedSilver,
                        modifier = Modifier.size(18.dp)
                    )
                }

                if (scale > 1.05f) {
                    IconButton(
                        onClick = onResetZoom,
                        modifier = Modifier
                            .size(40.dp)
                            .testTag("product_preview_zoom_reset_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Refresh,
                            contentDescription = "Reset zoom",
                            tint = ChampagneGold,
                            modifier = Modifier.size(17.dp)
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ProductPreviewDetailsPane(
    service: StudioService,
    hindiMode: Boolean,
    availableSizes: List<String>,
    selectedSize: String,
    onSelectSize: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .background(ObsidianBlack)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 18.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                color = SlateVelvet,
                shape = RoundedCornerShape(50),
                border = BorderStroke(1.dp, CardBorderGold)
            ) {
                Text(
                    text = service.categoryEnum.displayName.uppercase(),
                    style = MaterialTheme.typography.labelSmall,
                    color = ChampagneGold,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                )
            }
            if (service.popular) {
                Surface(
                    color = ChampagneGold,
                    shape = RoundedCornerShape(50)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Star,
                            contentDescription = "Popular",
                            tint = ObsidianBlack,
                            modifier = Modifier.size(12.dp)
                        )
                        Spacer(modifier = Modifier.width(3.dp))
                        Text(
                            text = "POPULAR",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = ObsidianBlack
                        )
                    }
                }
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(
                text = service.name,
                style = MaterialTheme.typography.headlineMedium,
                color = IvoryCream,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.testTag("product_preview_name")
            )
            if (hindiMode && service.nameHindi.isNotBlank()) {
                Text(
                    text = service.nameHindi,
                    style = MaterialTheme.typography.bodyMedium,
                    color = WarmGold
                )
            }
        }

        Row(
            verticalAlignment = Alignment.Bottom,
            modifier = Modifier.testTag("product_preview_price")
        ) {
            Text(
                text = IntentHelpers.formatInr(service.priceInr),
                style = MaterialTheme.typography.headlineLarge,
                color = WarmGold,
                fontWeight = FontWeight.Bold
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = "/ ${service.unitLabel}",
                style = MaterialTheme.typography.bodyMedium,
                color = MutedSilver,
                modifier = Modifier.padding(bottom = 4.dp)
            )
        }

        HorizontalDivider(color = SubtleDivider)

        // Available Sizes Section
        Column(
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.testTag("product_preview_sizes_section")
        ) {
            Text(
                text = if (hindiMode) "उपलब्ध साइज़ • Available Sizes" else "Available Sizes",
                style = MaterialTheme.typography.labelLarge,
                color = ChampagneGold,
                fontWeight = FontWeight.SemiBold
            )

            if (availableSizes.isNotEmpty()) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    availableSizes.forEachIndexed { index, sizeOption ->
                        val isSelected = selectedSize == sizeOption
                        FilterChip(
                            selected = isSelected,
                            onClick = { onSelectSize(sizeOption) },
                            label = {
                                Text(
                                    text = sizeOption,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                                )
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = ChampagneGold,
                                selectedLabelColor = ObsidianBlack,
                                containerColor = SlateVelvet,
                                labelColor = IvoryCream
                            ),
                            modifier = Modifier.testTag("preview_size_chip_$index")
                        )
                    }
                }
            } else {
                Surface(
                    color = SlateVelvet,
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, CardBorderGold),
                    modifier = Modifier.testTag("preview_size_standard_chip")
                ) {
                    Text(
                        text = "Standard (${service.unitLabel})",
                        style = MaterialTheme.typography.bodySmall,
                        color = IvoryCream,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                    )
                }
            }
        }

        if (service.description.isNotBlank()) {
            HorizontalDivider(color = SubtleDivider)
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = if (hindiMode) "विवरण • Description" else "Description",
                    style = MaterialTheme.typography.labelLarge,
                    color = ChampagneGold,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = service.description,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MutedSilver
                )
            }
        }
    }
}
