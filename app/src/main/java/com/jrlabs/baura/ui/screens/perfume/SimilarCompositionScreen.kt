package com.jrlabs.baura.ui.screens.perfume

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.jrlabs.baura.R
import com.jrlabs.baura.domain.SimilarityResult
import com.jrlabs.baura.ui.theme.*

/**
 * SimilarCompositionScreen - Shows perfumes with similar composition
 * Equivalent to SimilarCompositionView.swift in iOS
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SimilarCompositionScreen(
    onDismiss: () -> Unit,
    onNavigateToPerfumeDetail: (String) -> Unit,
    viewModel: SimilarCompositionViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsState()
    var isFiltersExpanded by remember { mutableStateOf(false) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                brush = Brush.verticalGradient(
                    colors = listOf(
                        Color(0xFFE8D9C0),
                        Color(0xFFF2E9DC),
                        Color(0xFFFFFFFF)
                    ),
                    startY = 0f,
                    endY = 800f
                )
            )
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
        ) {
            // Top Bar
            TopAppBar(
                title = {
                    Text(
                        text = stringResource(R.string.similar_composition_title),
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Medium,
                        letterSpacing = 1.sp,
                        color = AppColors.textPrimary
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onDismiss) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(R.string.back),
                            tint = AppColors.textPrimary
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = Color.Transparent
                )
            )

            when {
                uiState.isLoading -> {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(16.dp)
                        ) {
                            CircularProgressIndicator(color = AppColors.brandAccent)
                            Text(
                                text = stringResource(R.string.similar_composition_loading),
                                color = AppColors.textSecondary
                            )
                        }
                    }
                }

                uiState.error != null -> {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(16.dp)
                        ) {
                            Text(
                                text = uiState.error!!,
                                color = AppColors.textSecondary,
                                textAlign = TextAlign.Center
                            )
                            Button(
                                onClick = { viewModel.retry() },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = AppColors.brandAccent
                                )
                            ) {
                                Text(stringResource(R.string.retry))
                            }
                        }
                    }
                }

                else -> {
                    // Reference perfume header
                    uiState.referencePerfume?.let { perfume ->
                        ReferenceHeader(
                            name = perfume.name,
                            brand = perfume.brandName.ifEmpty { perfume.brand },
                            imageUrl = perfume.imageURL,
                            resultsCount = uiState.filteredResults.size,
                            modifier = Modifier.padding(horizontal = AppSpacing.screenHorizontal)
                        )
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    // Filters toggle
                    FilterToggle(
                        isExpanded = isFiltersExpanded,
                        activeFilterCount = uiState.filters.activeFilterCount,
                        onClick = { isFiltersExpanded = !isFiltersExpanded },
                        modifier = Modifier.padding(horizontal = AppSpacing.screenHorizontal)
                    )

                    // Collapsible filters
                    AnimatedVisibility(
                        visible = isFiltersExpanded,
                        enter = expandVertically(),
                        exit = shrinkVertically()
                    ) {
                        SimilarCompositionFiltersSection(
                            filters = uiState.filters,
                            onToggleGender = { viewModel.toggleGenderFilter(it) },
                            onToggleExcludeSameBrand = { viewModel.toggleExcludeSameBrand() },
                            onTogglePrice = { viewModel.togglePriceFilter(it) },
                            onToggleOrigin = { viewModel.toggleOriginFilter(it) },
                            onToggleSegment = { viewModel.toggleSegmentFilter(it) },
                            onToggleEra = { viewModel.toggleEraFilter(it) },
                            onClearAll = { viewModel.clearAllFilters() },
                            modifier = Modifier.padding(horizontal = AppSpacing.screenHorizontal)
                        )
                    }

                    HorizontalDivider(
                        color = AppColors.dividerPrimary,
                        modifier = Modifier.padding(vertical = 8.dp)
                    )

                    // Results list
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(
                            horizontal = AppSpacing.screenHorizontal,
                            vertical = 8.dp
                        )
                    ) {
                        // Community suggestions section (if available)
                        if (uiState.hasCommunitySuggestions) {
                            item {
                                CommunitySuggestionsSection(
                                    suggestions = uiState.communitySimilarities,
                                    isExpanded = uiState.showCommunitySuggestions,
                                    onToggle = { viewModel.toggleShowCommunitySuggestions() },
                                    onPerfumeClick = { perfumeId -> onNavigateToPerfumeDetail(perfumeId) }
                                )

                                HorizontalDivider(
                                    color = AppColors.dividerPrimary,
                                    modifier = Modifier.padding(vertical = 16.dp)
                                )
                            }
                        }

                        // Section header for composition-based results
                        item {
                            Text(
                                text = "SIMILITUD POR COMPOSICIÓN",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Medium,
                                letterSpacing = 1.sp,
                                color = AppColors.textTertiary,
                                modifier = Modifier.padding(bottom = 8.dp)
                            )
                        }

                        if (uiState.filteredResults.isEmpty()) {
                            item {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(32.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = if (uiState.filters.hasActiveFilters)
                                            stringResource(R.string.similar_composition_no_results_filters)
                                        else
                                            stringResource(R.string.similar_composition_no_results),
                                        color = AppColors.textSecondary,
                                        textAlign = TextAlign.Center
                                    )
                                }
                            }
                        } else {
                            items(
                                items = uiState.filteredResults,
                                key = { it.perfume.id }
                            ) { result ->
                                SimilarPerfumeItem(
                                    result = result,
                                    onClick = { onNavigateToPerfumeDetail(result.perfume.id) }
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
private fun ReferenceHeader(
    name: String,
    brand: String,
    imageUrl: String?,
    resultsCount: Int,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current

    Column(modifier = modifier.padding(vertical = 8.dp)) {
        Row(
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Perfume image
            Box(
                modifier = Modifier
                    .size(60.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(Color.White),
                contentAlignment = Alignment.Center
            ) {
                if (!imageUrl.isNullOrEmpty()) {
                    AsyncImage(
                        model = ImageRequest.Builder(context)
                            .data(imageUrl)
                            .crossfade(true)
                            .build(),
                        contentDescription = name,
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(4.dp)
                    )
                } else {
                    Text(
                        text = "\uD83E\uDDF4",
                        fontSize = 28.sp
                    )
                }
            }

            Spacer(modifier = Modifier.width(12.dp))

            Column {
                Text(
                    text = name,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = AppColors.textPrimary
                )
                Text(
                    text = brand,
                    fontSize = 14.sp,
                    color = AppColors.textSecondary
                )
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        Text(
            text = "$resultsCount perfumes similares encontrados",
            fontSize = 13.sp,
            color = AppColors.textSecondary
        )
    }
}

@Composable
private fun FilterToggle(
    isExpanded: Boolean,
    activeFilterCount: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .clickable { onClick() }
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = if (isExpanded)
                stringResource(R.string.similar_composition_hide_filters)
            else
                stringResource(R.string.similar_composition_show_filters),
            fontSize = 14.sp,
            fontWeight = FontWeight.Medium,
            color = Color(0xFF007AFF)
        )

        if (activeFilterCount > 0) {
            Spacer(modifier = Modifier.width(8.dp))
            Box(
                modifier = Modifier
                    .size(20.dp)
                    .clip(CircleShape)
                    .background(AppColors.brandAccent),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = activeFilterCount.toString(),
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Medium,
                    color = Color.White
                )
            }
        }

        Spacer(modifier = Modifier.width(4.dp))

        Icon(
            imageVector = if (isExpanded) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown,
            contentDescription = null,
            tint = Color(0xFF007AFF),
            modifier = Modifier.size(16.dp)
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SimilarCompositionFiltersSection(
    filters: SimilarCompositionFilters,
    onToggleGender: (GenderFilter) -> Unit,
    onToggleExcludeSameBrand: () -> Unit,
    onTogglePrice: (PriceFilter) -> Unit,
    onToggleOrigin: (OriginFilter) -> Unit,
    onToggleSegment: (SegmentFilter) -> Unit,
    onToggleEra: (EraFilter) -> Unit,
    onClearAll: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier.padding(vertical = 8.dp)) {
        // Gender filter (with original gender indicator)
        FilterCategory(
            title = buildString {
                append(stringResource(R.string.similar_composition_filter_gender))
                filters.originalGender?.let { original ->
                    append(" (original: ${original.displayName()})")
                }
            },
            content = {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    GenderFilter.entries.forEach { gender ->
                        FilterChipItem(
                            text = gender.displayName(),
                            isSelected = gender in filters.genders,
                            onClick = { onToggleGender(gender) }
                        )
                    }
                }
            }
        )

        // Exclude same brand toggle
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable { onToggleExcludeSameBrand() }
                .padding(vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = stringResource(R.string.similar_composition_exclude_brand),
                fontSize = 14.sp,
                color = AppColors.textPrimary
            )
            Checkbox(
                checked = filters.excludeSameBrand,
                onCheckedChange = { onToggleExcludeSameBrand() },
                colors = CheckboxDefaults.colors(
                    checkedColor = AppColors.brandAccent
                )
            )
        }

        HorizontalDivider(color = AppColors.dividerPrimary)

        // Price filter
        FilterCategory(
            title = stringResource(R.string.similar_composition_filter_price),
            content = {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    PriceFilter.entries.forEach { price ->
                        FilterChipItem(
                            text = price.displayName(),
                            isSelected = price in filters.prices,
                            onClick = { onTogglePrice(price) }
                        )
                    }
                }
            }
        )

        // Origin filter
        FilterCategory(
            title = stringResource(R.string.similar_composition_filter_origin),
            content = {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OriginFilter.entries.forEach { origin ->
                        FilterChipItem(
                            text = origin.displayName(),
                            isSelected = origin in filters.origins,
                            onClick = { onToggleOrigin(origin) }
                        )
                    }
                }
            }
        )

        // Segment filter
        FilterCategory(
            title = stringResource(R.string.similar_composition_filter_segment),
            content = {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    SegmentFilter.entries.forEach { segment ->
                        FilterChipItem(
                            text = segment.displayName(),
                            isSelected = segment in filters.segments,
                            onClick = { onToggleSegment(segment) }
                        )
                    }
                }
            }
        )

        // Era filter
        FilterCategory(
            title = stringResource(R.string.similar_composition_filter_era),
            content = {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    EraFilter.entries.forEach { era ->
                        FilterChipItem(
                            text = "${era.displayName()} (${era.description})",
                            isSelected = era in filters.eras,
                            onClick = { onToggleEra(era) }
                        )
                    }
                }
            }
        )

        // Clear all button
        if (filters.hasActiveFilters) {
            Spacer(modifier = Modifier.height(8.dp))
            TextButton(
                onClick = onClearAll,
                modifier = Modifier.align(Alignment.End)
            ) {
                Text(
                    text = stringResource(R.string.similar_composition_clear_filters),
                    color = Color(0xFF007AFF)
                )
            }
        }
    }
}

@Composable
private fun FilterCategory(
    title: String,
    content: @Composable () -> Unit
) {
    Column(modifier = Modifier.padding(vertical = 8.dp)) {
        Text(
            text = title,
            fontSize = 13.sp,
            fontWeight = FontWeight.Medium,
            color = AppColors.textSecondary,
            modifier = Modifier.padding(bottom = 8.dp)
        )
        content()
    }
}

@Composable
private fun FilterChipItem(
    text: String,
    isSelected: Boolean,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(17.dp))
            .background(
                if (isSelected) AppColors.brandAccent
                else Color.White.copy(alpha = 0.8f)
            )
            .clickable { onClick() }
            .padding(horizontal = 14.dp, vertical = 6.dp)
    ) {
        Text(
            text = text,
            fontSize = 13.sp,
            fontWeight = if (isSelected) FontWeight.Medium else FontWeight.Normal,
            color = if (isSelected) Color.White else AppColors.textPrimary
        )
    }
}

@Composable
private fun SimilarPerfumeItem(
    result: SimilarityResult,
    onClick: () -> Unit
) {
    val context = LocalContext.current
    val perfume = result.perfume

    // White rounded card background
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        onClick = onClick
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Perfume image
            Box(
                modifier = Modifier
                    .size(70.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(Color(0xFFF8F8F8)),
                contentAlignment = Alignment.Center
            ) {
                if (!perfume.imageURL.isNullOrEmpty()) {
                    AsyncImage(
                        model = ImageRequest.Builder(context)
                            .data(perfume.imageURL)
                            .crossfade(true)
                            .build(),
                        contentDescription = perfume.name,
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(4.dp)
                    )
                } else {
                    Text(
                        text = "\uD83E\uDDF4",
                        fontSize = 32.sp
                    )
                }
            }

            Spacer(modifier = Modifier.width(12.dp))

            // Name, brand, family and price
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = perfume.name,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = AppColors.textPrimary,
                    maxLines = 1
                )
                Text(
                    text = perfume.brandName.ifEmpty { perfume.brand },
                    fontSize = 14.sp,
                    color = AppColors.textSecondary,
                    maxLines = 1
                )

                Spacer(modifier = Modifier.height(4.dp))

                // Family tag + Price indicator row
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Family tag
                    if (!perfume.family.isNullOrEmpty()) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(4.dp))
                                .background(AppColors.brandAccent.copy(alpha = 0.12f))
                                .padding(horizontal = 6.dp, vertical = 2.dp)
                        ) {
                            Text(
                                // Nombre traducido ("Verdes"), no el valor del catálogo ("Green")
                                text = com.jrlabs.baura.utils.getLocalizedFamilyName(perfume.family),
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Medium,
                                color = AppColors.brandAccent
                            )
                        }
                    }

                    // Price indicator
                    val priceSymbol = getPriceSymbol(perfume.price)
                    if (priceSymbol.isNotEmpty()) {
                        Text(
                            text = priceSymbol,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium,
                            color = AppColors.textTertiary
                        )
                    }
                }

                // Misma pirámide declarada (clones): lo dice la ficha, no garantiza que huelan igual
                if (result.sameNotes) {
                    Spacer(modifier = Modifier.height(4.dp))
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(Color(0xFF34C759).copy(alpha = 0.12f))
                            .padding(horizontal = 8.dp, vertical = 3.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.similar_same_notes),
                            fontSize = 10.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = Color(0xFF248A3D)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.width(8.dp))

            // Match percentage with "coincidencia" label
            MatchPercentageBadge(percentage = result.matchPercentage)

            Spacer(modifier = Modifier.width(4.dp))

            // Chevron arrow
            Icon(
                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = null,
                tint = AppColors.textTertiary,
                modifier = Modifier.size(24.dp)
            )
        }
    }
}

/**
 * Convert price string to € symbols (like iOS)
 */
private fun getPriceSymbol(price: String?): String {
    return when (price?.lowercase()) {
        "ultrabudget", "budget" -> "€"
        "accessible" -> "€€"
        "premium" -> "€€€"
        "luxury" -> "€€€€"
        else -> ""
    }
}

@Composable
private fun MatchPercentageBadge(percentage: Double) {
    // Escala del score normalizado, como iOS (antes 80 y 60 sobre una suma que se recortaba a 100)
    val color = when {
        percentage >= 67 -> Color(0xFF34C759) // Verde
        percentage >= 50 -> AppColors.brandAccent
        else -> AppColors.textSecondary
    }

    Column(
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = "${percentage.toInt()}%",
            fontSize = 16.sp,
            fontWeight = FontWeight.Bold,
            color = color
        )
        Text(
            text = stringResource(R.string.similar_composition_match_label),
            fontSize = 10.sp,
            color = AppColors.textTertiary
        )
    }
}

/**
 * Community suggestions section - shows perfumes voted as similar by users
 */
@Composable
private fun CommunitySuggestionsSection(
    suggestions: List<CommunitySimilarityResult>,
    isExpanded: Boolean,
    onToggle: () -> Unit,
    onPerfumeClick: (String) -> Unit
) {
    val context = LocalContext.current

    Column {
        // Section header with toggle
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = onToggle)
                .padding(vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "SUGERENCIAS DE LA COMUNIDAD",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Medium,
                    letterSpacing = 1.sp,
                    color = AppColors.textTertiary
                )
                Spacer(modifier = Modifier.width(8.dp))
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(AppColors.brandAccent.copy(alpha = 0.15f))
                        .padding(horizontal = 6.dp, vertical = 2.dp)
                ) {
                    Text(
                        text = "${suggestions.size}",
                        fontSize = 10.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = AppColors.brandAccent
                    )
                }
            }

            Icon(
                imageVector = if (isExpanded) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown,
                contentDescription = if (isExpanded) "Ocultar" else "Mostrar",
                tint = AppColors.textTertiary,
                modifier = Modifier.size(20.dp)
            )
        }

        // Suggestions list (collapsible)
        AnimatedVisibility(
            visible = isExpanded,
            enter = expandVertically(),
            exit = shrinkVertically()
        ) {
            Column {
                suggestions.forEach { result ->
                    CommunitySuggestionItem(
                        result = result,
                        onClick = { onPerfumeClick(result.perfume.id) }
                    )
                }
            }
        }
    }
}

/**
 * Single community suggestion item
 */
@Composable
private fun CommunitySuggestionItem(
    result: CommunitySimilarityResult,
    onClick: () -> Unit
) {
    val context = LocalContext.current
    val perfume = result.perfume
    val similarity = result.similarity

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Perfume image
        Box(
            modifier = Modifier
                .size(56.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(Color.White),
            contentAlignment = Alignment.Center
        ) {
            if (!perfume.imageURL.isNullOrEmpty()) {
                AsyncImage(
                    model = ImageRequest.Builder(context)
                        .data(perfume.imageURL)
                        .crossfade(true)
                        .build(),
                    contentDescription = perfume.name,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(4.dp)
                )
            } else {
                Text(
                    text = "\uD83E\uDDF4",
                    fontSize = 28.sp
                )
            }
        }

        Spacer(modifier = Modifier.width(12.dp))

        // Name and info
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = perfume.name,
                fontSize = 15.sp,
                fontWeight = FontWeight.Medium,
                color = AppColors.textPrimary
            )
            Text(
                text = perfume.brandName.ifEmpty { perfume.brand },
                fontSize = 13.sp,
                color = AppColors.textSecondary
            )
            // Community info
            Text(
                text = "${similarity.totalVotes} ${if (similarity.totalVotes == 1) "voto" else "votos"}",
                fontSize = 11.sp,
                color = AppColors.textTertiary,
                modifier = Modifier.padding(top = 2.dp)
            )
        }

        // Average similarity badge
        CommunitySimilarityBadge(
            percentage = similarity.avgSimilarity.toInt()
        )
    }
}

/**
 * Badge showing community average similarity
 */
@Composable
private fun CommunitySimilarityBadge(percentage: Int) {
    val color = when (percentage) {
        in 0..25 -> Color(0xFFE57373)    // Red
        in 26..50 -> Color(0xFFFFB74D)   // Orange
        in 51..75 -> Color(0xFFD4AF37)   // Gold
        else -> Color(0xFF81C784)         // Green
    }

    Column(
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(10.dp))
                .background(color.copy(alpha = 0.15f))
                .padding(horizontal = 10.dp, vertical = 4.dp)
        ) {
            Text(
                text = "$percentage%",
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
                color = color
            )
        }
        Text(
            text = "promedio",
            fontSize = 9.sp,
            color = AppColors.textTertiary,
            modifier = Modifier.padding(top = 2.dp)
        )
    }
}
