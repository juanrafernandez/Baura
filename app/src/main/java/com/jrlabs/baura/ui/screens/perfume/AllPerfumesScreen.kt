package com.jrlabs.baura.ui.screens.perfume

import com.jrlabs.baura.data.model.currentRating
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.jrlabs.baura.R
import com.jrlabs.baura.ui.components.dialogs.EdgeToEdgeDialog
import com.jrlabs.baura.data.model.Perfume
import com.jrlabs.baura.data.model.enums.EraRange
import com.jrlabs.baura.data.model.enums.Origin
import com.jrlabs.baura.data.model.enums.PopularityRange
import com.jrlabs.baura.ui.theme.*
import com.jrlabs.baura.utils.FamilyTranslations
import androidx.compose.ui.platform.LocalConfiguration

/**
 * Data class for perfume with score
 */
data class PerfumeWithScore(
    val perfume: Perfume,
    val score: Double
)

/**
 * AllPerfumesScreen - Shows all recommended perfumes with search and filters
 * Equivalent to AllPerfumesView.swift in iOS
 *
 * Now accepts initial filter values from saved profile and callbacks for saving changes.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AllPerfumesScreen(
    perfumesWithScores: List<PerfumeWithScore>,
    dismissedIds: Set<String>,
    initialOrigins: Set<Origin> = emptySet(),
    initialPopularityRanges: Set<PopularityRange> = emptySet(),
    initialEraRanges: Set<EraRange> = emptySet(),
    initialGroupByCollection: Boolean = false,
    onDismiss: () -> Unit,
    onPerfumeClick: (Perfume, Double) -> Unit,
    onDismissPerfume: (String) -> Unit,
    onSaveChanges: (Set<String>) -> Unit,
    onFiltersChange: ((Set<Origin>, Set<PopularityRange>, Set<EraRange>, Boolean) -> Unit)? = null
) {
    var searchText by remember { mutableStateOf("") }
    var localDismissedIds by remember(dismissedIds) { mutableStateOf(dismissedIds) }
    var hasUnsavedChanges by remember { mutableStateOf(false) }
    var selectedPerfume by remember { mutableStateOf<PerfumeWithScore?>(null) }

    // Filter states - initialized from saved profile filters
    var showFilters by remember { mutableStateOf(false) }
    var selectedOrigins by remember { mutableStateOf(initialOrigins) }
    var selectedPopularityRanges by remember { mutableStateOf(initialPopularityRanges) }
    var selectedEraRanges by remember { mutableStateOf(initialEraRanges) }
    var groupByCollection by remember { mutableStateOf(initialGroupByCollection) }

    // Track if filters have changed from initial state
    val filtersChanged = selectedOrigins != initialOrigins ||
        selectedPopularityRanges != initialPopularityRanges ||
        selectedEraRanges != initialEraRanges ||
        groupByCollection != initialGroupByCollection

    // Save filters when they change
    LaunchedEffect(selectedOrigins, selectedPopularityRanges, selectedEraRanges, groupByCollection) {
        if (filtersChanged) {
            onFiltersChange?.invoke(selectedOrigins, selectedPopularityRanges, selectedEraRanges, groupByCollection)
        }
    }

    // Check if there are active filters
    val hasActiveFilters = selectedOrigins.isNotEmpty() ||
        selectedPopularityRanges.isNotEmpty() ||
        selectedEraRanges.isNotEmpty() ||
        groupByCollection

    // Filter perfumes
    val filteredPerfumes = remember(perfumesWithScores, searchText, localDismissedIds,
        selectedOrigins, selectedPopularityRanges, selectedEraRanges, groupByCollection) {

        val baseFiltered = perfumesWithScores
            .filter { !localDismissedIds.contains(it.perfume.id) }
            .filter { item ->
                // Search filter
                val matchesSearch = searchText.isEmpty() ||
                    item.perfume.name.contains(searchText, ignoreCase = true) ||
                    item.perfume.brand.contains(searchText, ignoreCase = true) ||
                    item.perfume.brandName.contains(searchText, ignoreCase = true)

                // Origin filter
                val matchesOrigin = Origin.matchesAny(
                    item.perfume.region,
                    selectedOrigins.toList()
                )

                // Popularity filter
                val matchesPopularity = PopularityRange.matchesAny(
                    item.perfume.currentRating ?: 0.0,
                    selectedPopularityRanges.toList()
                )

                // Era filter
                val matchesEra = EraRange.matchesAny(
                    item.perfume.year,
                    selectedEraRanges.toList()
                )

                matchesSearch && matchesOrigin && matchesPopularity && matchesEra
            }

        // Group by collection if enabled
        if (groupByCollection) {
            groupPerfumesByCollection(baseFiltered)
        } else {
            baseFiltered
        }
    }

    // Champagne gradient background like iOS
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                brush = Brush.verticalGradient(
                    colors = listOf(
                        Color(0xFFE8D9C0),  // Warm beige at top
                        Color(0xFFF5EDE3),  // Lighter beige
                        Color(0xFFFAF7F3)   // Almost white
                    )
                )
            )
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Header with back button and title
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp)
            ) {
                // Back/Close button (circular beige) - shows X when there are unsaved changes
                Surface(
                    onClick = onDismiss,
                    shape = CircleShape,
                    color = Color(0xFFF5EBD7),
                    modifier = Modifier
                        .size(44.dp)
                        .align(Alignment.CenterStart)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = if (hasUnsavedChanges)
                                Icons.Default.Close
                            else
                                Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                            contentDescription = if (hasUnsavedChanges)
                                stringResource(R.string.close)
                            else
                                stringResource(R.string.back),
                            tint = AppColors.textPrimary,
                            modifier = Modifier.size(if (hasUnsavedChanges) 22.dp else 28.dp)
                        )
                    }
                }

                // Title with filter icon and count centered
                Column(
                    modifier = Modifier.align(Alignment.Center),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.all_perfumes_title),
                            fontSize = 17.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = AppColors.textPrimary
                        )
                        // Filter icon next to title (like iOS)
                        Icon(
                            painter = painterResource(
                                id = if (hasActiveFilters) R.drawable.ic_filter_filled else R.drawable.ic_filter
                            ),
                            contentDescription = stringResource(R.string.filters),
                            modifier = Modifier
                                .size(18.dp)
                                .clickable { showFilters = true },
                            tint = if (hasActiveFilters) AppColors.brandAccent else AppColors.textSecondary
                        )
                    }
                    Text(
                        text = stringResource(
                            R.string.all_perfumes_count,
                            filteredPerfumes.size,
                            perfumesWithScores.size
                        ),
                        fontSize = 13.sp,
                        color = AppColors.textSecondary
                    )
                }

                // Save button (only if unsaved changes)
                if (hasUnsavedChanges) {
                    TextButton(
                        onClick = {
                            onSaveChanges(localDismissedIds)
                            hasUnsavedChanges = false
                        },
                        modifier = Modifier.align(Alignment.CenterEnd)
                    ) {
                        Text(
                            text = stringResource(R.string.save),
                            fontSize = 15.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = AppColors.brandAccent
                        )
                    }
                }
            }

            // Search bar with filter button
            SearchBarWithFilter(
                searchText = searchText,
                onSearchTextChange = { searchText = it },
                hasActiveFilters = hasActiveFilters,
                onFilterClick = { showFilters = true },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .padding(bottom = 12.dp)
            )

            // Active filter chips
            if (hasActiveFilters) {
                ActiveFilterChips(
                    selectedOrigins = selectedOrigins,
                    selectedPopularityRanges = selectedPopularityRanges,
                    selectedEraRanges = selectedEraRanges,
                    groupByCollection = groupByCollection,
                    onRemoveOrigin = { selectedOrigins = selectedOrigins - it },
                    onRemovePopularity = { selectedPopularityRanges = selectedPopularityRanges - it },
                    onRemoveEra = { selectedEraRanges = selectedEraRanges - it },
                    onRemoveGroupByCollection = { groupByCollection = false },
                    onClearAll = {
                        selectedOrigins = emptySet()
                        selectedPopularityRanges = emptySet()
                        selectedEraRanges = emptySet()
                        groupByCollection = false
                    }
                )
            }

            // Dismissed indicator
            if (localDismissedIds.isNotEmpty()) {
                DismissedIndicator(
                    count = localDismissedIds.size,
                    hasUnsavedChanges = hasUnsavedChanges,
                    onUndo = {
                        localDismissedIds = dismissedIds
                        hasUnsavedChanges = false
                    },
                    onRestore = {
                        localDismissedIds = emptySet()
                        hasUnsavedChanges = true
                    }
                )
            }

            // Perfume list
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(
                    horizontal = 16.dp,
                    vertical = 8.dp
                ),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                itemsIndexed(
                    items = filteredPerfumes,
                    key = { _, item -> item.perfume.id }
                ) { index, item ->
                    PerfumeRow(
                        perfume = item.perfume,
                        score = item.score,
                        isHighlighted = index == 0, // First item highlighted
                        onClick = { selectedPerfume = item },
                        onDismiss = {
                            localDismissedIds = localDismissedIds + item.perfume.id
                            hasUnsavedChanges = true
                        }
                    )
                }
            }
        }
    }

    // Filter bottom sheet
    if (showFilters) {
        FilterBottomSheet(
            selectedOrigins = selectedOrigins,
            selectedPopularityRanges = selectedPopularityRanges,
            selectedEraRanges = selectedEraRanges,
            groupByCollection = groupByCollection,
            onOriginsChange = { selectedOrigins = it },
            onPopularityChange = { selectedPopularityRanges = it },
            onEraChange = { selectedEraRanges = it },
            onGroupByCollectionChange = { groupByCollection = it },
            onClearAll = {
                selectedOrigins = emptySet()
                selectedPopularityRanges = emptySet()
                selectedEraRanges = emptySet()
                groupByCollection = false
            },
            onDismiss = { showFilters = false }
        )
    }

    // Perfume detail dialog
    selectedPerfume?.let { item ->
        EdgeToEdgeDialog(
            onDismissRequest = { selectedPerfume = null },
            dismissOnBackPress = true,
            dismissOnClickOutside = false
        ) {
            PerfumeDetailScreen(
                perfume = item.perfume,
                matchPercentage = item.score,
                onDismiss = { selectedPerfume = null }
            )
        }
    }
}

/**
 * Group perfumes by collection, keeping only the highest-scoring one from each collection
 */
private fun groupPerfumesByCollection(
    perfumes: List<PerfumeWithScore>
): List<PerfumeWithScore> {
    val seenCollections = mutableSetOf<String>()
    val result = mutableListOf<PerfumeWithScore>()

    for (item in perfumes) {
        val collection = item.perfume.collection
        if (!collection.isNullOrEmpty()) {
            val collectionKey = "${item.perfume.brand}_$collection"
            if (collectionKey !in seenCollections) {
                seenCollections.add(collectionKey)
                result.add(item)
            }
        } else {
            result.add(item)
        }
    }

    return result
}

@Composable
private fun SearchBarWithFilter(
    searchText: String,
    onSearchTextChange: (String) -> Unit,
    hasActiveFilters: Boolean,
    onFilterClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(12.dp),
        color = Color.White.copy(alpha = 0.9f)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Default.Search,
                contentDescription = null,
                tint = AppColors.textSecondary,
                modifier = Modifier.size(20.dp)
            )

            Spacer(modifier = Modifier.width(8.dp))

            BasicTextField(
                value = searchText,
                onValueChange = onSearchTextChange,
                modifier = Modifier.weight(1f),
                singleLine = true,
                decorationBox = { innerTextField ->
                    Box {
                        if (searchText.isEmpty()) {
                            Text(
                                text = stringResource(R.string.search_perfume_or_brand),
                                fontSize = 16.sp,
                                color = AppColors.textSecondary.copy(alpha = 0.6f)
                            )
                        }
                        innerTextField()
                    }
                }
            )

            if (searchText.isNotEmpty()) {
                IconButton(
                    onClick = { onSearchTextChange("") },
                    modifier = Modifier.size(24.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = stringResource(R.string.clear),
                        tint = AppColors.textSecondary,
                        modifier = Modifier.size(18.dp)
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
            }

            // Filter button
            IconButton(
                onClick = onFilterClick,
                modifier = Modifier.size(24.dp)
            ) {
                Icon(
                    painter = painterResource(
                        id = if (hasActiveFilters) R.drawable.ic_filter_filled else R.drawable.ic_filter
                    ),
                    contentDescription = stringResource(R.string.filters),
                    modifier = Modifier.size(22.dp),
                    tint = if (hasActiveFilters) AppColors.brandAccent else AppColors.textSecondary
                )
            }
        }
    }
}

@Composable
private fun ActiveFilterChips(
    selectedOrigins: Set<Origin>,
    selectedPopularityRanges: Set<PopularityRange>,
    selectedEraRanges: Set<EraRange>,
    groupByCollection: Boolean,
    onRemoveOrigin: (Origin) -> Unit,
    onRemovePopularity: (PopularityRange) -> Unit,
    onRemoveEra: (EraRange) -> Unit,
    onRemoveGroupByCollection: () -> Unit,
    onClearAll: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 16.dp)
            .padding(bottom = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        selectedOrigins.forEach { origin ->
            FilterChip(
                label = origin.displayNameEs,
                onRemove = { onRemoveOrigin(origin) }
            )
        }

        selectedPopularityRanges.forEach { popularity ->
            FilterChip(
                label = popularity.displayNameEs,
                onRemove = { onRemovePopularity(popularity) }
            )
        }

        selectedEraRanges.forEach { era ->
            FilterChip(
                label = era.displayNameEs,
                onRemove = { onRemoveEra(era) }
            )
        }

        if (groupByCollection) {
            FilterChip(
                label = stringResource(R.string.filter_by_collection),
                onRemove = onRemoveGroupByCollection
            )
        }

        TextButton(onClick = onClearAll) {
            Text(
                text = stringResource(R.string.clear),
                fontSize = 13.sp,
                fontWeight = FontWeight.Medium,
                color = AppColors.brandAccent
            )
        }
    }
}

@Composable
private fun FilterChip(
    label: String,
    onRemove: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = AppColors.brandAccent.copy(alpha = 0.15f)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = label,
                fontSize = 13.sp,
                color = AppColors.textPrimary
            )
            IconButton(
                onClick = onRemove,
                modifier = Modifier.size(16.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Close,
                    contentDescription = stringResource(R.string.remove),
                    modifier = Modifier.size(10.dp),
                    tint = AppColors.textPrimary
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun FilterBottomSheet(
    selectedOrigins: Set<Origin>,
    selectedPopularityRanges: Set<PopularityRange>,
    selectedEraRanges: Set<EraRange>,
    groupByCollection: Boolean,
    onOriginsChange: (Set<Origin>) -> Unit,
    onPopularityChange: (Set<PopularityRange>) -> Unit,
    onEraChange: (Set<EraRange>) -> Unit,
    onGroupByCollectionChange: (Boolean) -> Unit,
    onClearAll: () -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = false)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = Color.White
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 32.dp)
        ) {
            // Header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .padding(bottom = 16.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                TextButton(onClick = onClearAll) {
                    Text(
                        text = stringResource(R.string.clear),
                        color = AppColors.brandAccent
                    )
                }

                Text(
                    text = stringResource(R.string.filters),
                    fontSize = 16.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = AppColors.textPrimary
                )

                TextButton(onClick = onDismiss) {
                    Text(
                        text = stringResource(R.string.apply),
                        fontWeight = FontWeight.SemiBold,
                        color = AppColors.brandAccent
                    )
                }
            }

            HorizontalDivider(color = AppColors.textSecondary.copy(alpha = 0.1f))

            // Filter sections
            LazyColumn(
                modifier = Modifier.fillMaxWidth(),
                contentPadding = PaddingValues(vertical = 8.dp)
            ) {
                item {
                    FilterSection(
                        title = stringResource(R.string.filter_region),
                        items = Origin.entries,
                        selectedItems = selectedOrigins,
                        itemLabel = { it.displayNameEs },
                        itemDescription = { it.descriptionEs },
                        onToggle = { origin ->
                            if (origin in selectedOrigins) {
                                onOriginsChange(selectedOrigins - origin)
                            } else {
                                onOriginsChange(selectedOrigins + origin)
                            }
                        }
                    )
                }

                item {
                    FilterSection(
                        title = stringResource(R.string.filter_popularity),
                        items = PopularityRange.entries,
                        selectedItems = selectedPopularityRanges,
                        itemLabel = { it.displayNameEs },
                        itemDescription = { it.descriptionEs },
                        onToggle = { popularity ->
                            if (popularity in selectedPopularityRanges) {
                                onPopularityChange(selectedPopularityRanges - popularity)
                            } else {
                                onPopularityChange(selectedPopularityRanges + popularity)
                            }
                        }
                    )
                }

                item {
                    FilterSection(
                        title = stringResource(R.string.filter_era),
                        items = EraRange.entries,
                        selectedItems = selectedEraRanges,
                        itemLabel = { it.displayNameEs },
                        itemDescription = { it.descriptionEs },
                        onToggle = { era ->
                            if (era in selectedEraRanges) {
                                onEraChange(selectedEraRanges - era)
                            } else {
                                onEraChange(selectedEraRanges + era)
                            }
                        }
                    )
                }

                item {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 8.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.filter_grouping),
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = AppColors.textSecondary,
                            modifier = Modifier.padding(bottom = 8.dp)
                        )

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onGroupByCollectionChange(!groupByCollection) }
                                .padding(vertical = 12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = stringResource(R.string.filter_group_by_collection),
                                    fontSize = 15.sp,
                                    color = AppColors.textPrimary
                                )
                                Text(
                                    text = stringResource(R.string.filter_group_by_collection_desc),
                                    fontSize = 12.sp,
                                    color = AppColors.textSecondary
                                )
                            }

                            Switch(
                                checked = groupByCollection,
                                onCheckedChange = onGroupByCollectionChange,
                                colors = SwitchDefaults.colors(
                                    checkedThumbColor = Color.White,
                                    checkedTrackColor = AppColors.brandAccent
                                )
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun <T> FilterSection(
    title: String,
    items: List<T>,
    selectedItems: Set<T>,
    itemLabel: (T) -> String,
    itemDescription: (T) -> String,
    onToggle: (T) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp)
    ) {
        Text(
            text = title,
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold,
            color = AppColors.textSecondary,
            modifier = Modifier.padding(bottom = 8.dp)
        )

        items.forEach { item ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onToggle(item) }
                    .padding(vertical = 12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = itemLabel(item),
                        fontSize = 15.sp,
                        color = AppColors.textPrimary
                    )
                    Text(
                        text = itemDescription(item),
                        fontSize = 12.sp,
                        color = AppColors.textSecondary
                    )
                }

                Icon(
                    painter = painterResource(
                        id = if (item in selectedItems)
                            R.drawable.ic_check_circle_filled
                        else
                            R.drawable.ic_circle_outline
                    ),
                    contentDescription = null,
                    modifier = Modifier.size(24.dp),
                    tint = if (item in selectedItems)
                        AppColors.brandAccent
                    else
                        AppColors.textSecondary.copy(alpha = 0.3f)
                )
            }
        }

        HorizontalDivider(
            color = AppColors.textSecondary.copy(alpha = 0.1f),
            modifier = Modifier.padding(top = 8.dp)
        )
    }
}

@Composable
private fun DismissedIndicator(
    count: Int,
    hasUnsavedChanges: Boolean,
    onUndo: () -> Unit,
    onRestore: () -> Unit
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .padding(bottom = 8.dp),
        color = if (hasUnsavedChanges) Color(0xFFFFF3E0) else AppColors.textSecondary.copy(alpha = 0.08f),
        shape = RoundedCornerShape(8.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (hasUnsavedChanges) "⚠️" else "👁️‍🗨️",
                    fontSize = 14.sp
                )
                Text(
                    text = if (hasUnsavedChanges) {
                        stringResource(R.string.dismissed_unsaved, count)
                    } else {
                        stringResource(R.string.dismissed_hidden, count)
                    },
                    fontSize = 13.sp,
                    color = if (hasUnsavedChanges) Color(0xFFE65100) else AppColors.textSecondary
                )
            }

            TextButton(onClick = if (hasUnsavedChanges) onUndo else onRestore) {
                Text(
                    text = stringResource(if (hasUnsavedChanges) R.string.undo else R.string.restore),
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium,
                    color = AppColors.brandAccent
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PerfumeRow(
    perfume: Perfume,
    score: Double,
    isHighlighted: Boolean = false,
    onClick: () -> Unit,
    onDismiss: () -> Unit
) {
    // Get locale for family name translation
    val configuration = LocalConfiguration.current
    val isSpanish = FamilyTranslations.isSpanishLocale(configuration.locales[0])

    val dismissState = rememberSwipeToDismissBoxState(
        confirmValueChange = { value ->
            if (value == SwipeToDismissBoxValue.EndToStart) {
                onDismiss()
                true
            } else {
                false
            }
        }
    )

    SwipeToDismissBox(
        state = dismissState,
        backgroundContent = {
            // iOS-style: circular black button with X icon and "Dismiss" text below
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(end = 16.dp),
                contentAlignment = Alignment.CenterEnd
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    // Black circular button with X
                    Surface(
                        shape = CircleShape,
                        color = Color.Black,
                        modifier = Modifier.size(44.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                    // "Dismiss" text below
                    Text(
                        text = stringResource(R.string.dismiss),
                        fontSize = 12.sp,
                        color = AppColors.textSecondary
                    )
                }
            }
        },
        content = {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onClick),
                shape = RoundedCornerShape(16.dp),
                color = if (isHighlighted) Color(0xFFF5EBD7) else Color.White
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Perfume image
                    Box(
                        modifier = Modifier
                            .size(70.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(Color.White),
                        contentAlignment = Alignment.Center
                    ) {
                        if (!perfume.imageURL.isNullOrEmpty()) {
                            AsyncImage(
                                model = perfume.imageURL,
                                contentDescription = perfume.name,
                                contentScale = ContentScale.Fit,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(4.dp)
                            )
                        } else {
                            Text(text = "✨", fontSize = 28.sp)
                        }
                    }

                    // Perfume info
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(
                            text = perfume.name,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Medium,
                            color = AppColors.textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = perfume.brandName.ifEmpty {
                                perfume.brand.replaceFirstChar { it.uppercase() }
                            },
                            fontSize = 14.sp,
                            color = AppColors.textSecondary,
                            maxLines = 1
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                text = getFamilyName(perfume.family, isSpanish),
                                fontSize = 13.sp,
                                color = AppColors.textSecondary
                            )
                            perfume.year?.let { year ->
                                Text(
                                    text = "•",
                                    fontSize = 13.sp,
                                    color = AppColors.textSecondary.copy(alpha = 0.5f)
                                )
                                Text(
                                    text = year.toString(),
                                    fontSize = 13.sp,
                                    color = AppColors.textSecondary
                                )
                            }
                        }
                    }

                    // Score badge
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.width(55.dp)
                    ) {
                        Text(
                            text = "${score.toInt()}%",
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold,
                            color = getScoreColor(score)
                        )
                        Text(
                            text = stringResource(R.string.match),
                            fontSize = 11.sp,
                            color = AppColors.textSecondary
                        )
                    }

                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                        tint = AppColors.textSecondary.copy(alpha = 0.4f)
                    )
                }
            }
        },
        enableDismissFromStartToEnd = false,
        enableDismissFromEndToStart = true
    )
}

private fun getFamilyName(family: String, isSpanish: Boolean): String {
    return FamilyTranslations.getTranslatedFamilyName(family, isSpanish)
}

private fun getScoreColor(score: Double): Color {
    return AppColors.brandAccent // Golden color for all scores - matches iOS design
}
