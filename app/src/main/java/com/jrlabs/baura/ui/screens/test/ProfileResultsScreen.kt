package com.jrlabs.baura.ui.screens.test

import com.jrlabs.baura.data.model.currentRating
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import coil.compose.AsyncImage
import com.jrlabs.baura.ui.components.dialogs.EdgeToEdgeDialog
import com.jrlabs.baura.data.model.Perfume
import com.jrlabs.baura.data.model.QuestionAnswer
import com.jrlabs.baura.data.model.RecommendedPerfume
import com.jrlabs.baura.data.model.UnifiedProfile
import com.jrlabs.baura.data.model.ViewFilters
import com.jrlabs.baura.data.model.enums.EraRange
import com.jrlabs.baura.data.model.enums.Origin
import com.jrlabs.baura.data.model.enums.PopularityRange
import com.jrlabs.baura.ui.screens.perfume.AllPerfumesScreen
import com.jrlabs.baura.ui.screens.perfume.PerfumeDetailScreen
import com.jrlabs.baura.ui.screens.perfume.PerfumeWithScore
import com.jrlabs.baura.ui.theme.*

/**
 * ProfileResultsScreen - Shows profile details and recommendations
 * Equivalent to UnifiedResultsView.swift in iOS
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProfileResultsScreen(
    profile: UnifiedProfile,
    onDismiss: () -> Unit,
    onPerfumeClick: (String) -> Unit = {},
    isFromTest: Boolean = false,
    onSaveProfile: (UnifiedProfile) -> Unit = {},
    onRetakeTest: () -> Unit = {},
    viewModel: ProfileResultsViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsState()
    val recommendations = profile.recommendedPerfumes ?: emptyList()

    // Load perfume data when profile changes
    LaunchedEffect(profile) {
        viewModel.loadPerfumesForProfile(profile)
    }

    // State for dialogs
    var showAllPerfumes by remember { mutableStateOf(false) }
    var selectedRecommendation by remember { mutableStateOf<RecommendedPerfume?>(null) }
    var dismissedIds by remember { mutableStateOf(profile.dismissedPerfumeIds?.toSet() ?: emptySet()) }
    var showEditNameDialog by remember { mutableStateOf(false) }
    var editedProfileName by remember { mutableStateOf(profile.name) }

    // Filter states - initialized from saved profile filters
    val savedFilters = profile.viewFilters
    var currentOrigins by remember {
        mutableStateOf(savedFilters?.selectedRegions?.mapNotNull { Origin.fromValue(it) }?.toSet() ?: emptySet())
    }
    var currentPopularityRanges by remember {
        mutableStateOf(savedFilters?.selectedPopularityRanges?.mapNotNull { PopularityRange.fromValue(it) }?.toSet() ?: emptySet())
    }
    var currentEraRanges by remember {
        mutableStateOf(savedFilters?.selectedEraRanges?.mapNotNull { EraRange.fromValue(it) }?.toSet() ?: emptySet())
    }
    var currentGroupByCollection by remember {
        mutableStateOf(savedFilters?.groupByCollection ?: false)
    }

    // Convert recommendations to PerfumeWithScore for AllPerfumesScreen
    val perfumesWithScores = remember(recommendations, uiState.perfumesCache) {
        recommendations.map { rec ->
            val perfume = uiState.perfumesCache[rec.perfumeId] ?: createPerfumeFromRecommendation(rec)
            PerfumeWithScore(
                perfume = perfume,
                score = rec.matchPercentage
            )
        }
    }

    // Edge-to-edge: background extends behind system bars (same gradient as HomeScreen)
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.White)
            .background(
                brush = Brush.verticalGradient(
                    colors = listOf(
                        Color(0xFFE8D9C0),  // Warm golden/beige at top
                        Color(0xFFF2E9DC),  // Lighter beige
                        Color(0xFFFFFFFF)   // White
                    ),
                    startY = 0f,
                    endY = 800f
                )
            )
    ) {
        Scaffold(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding(),
            topBar = {
                TopAppBar(
                    title = {
                        Text(
                            text = if (isFromTest) "" else "Tu Perfil",
                            fontFamily = FontFamily.Serif,
                            fontSize = 18.sp,
                            color = AppColors.textPrimary
                        )
                    },
                    navigationIcon = {
                        IconButton(onClick = onDismiss) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = "Cerrar",
                                tint = AppColors.textPrimary
                            )
                        }
                    },
                    actions = {
                        if (isFromTest) {
                            TextButton(onClick = {
                                onSaveProfile(profile)
                                onDismiss()
                            }) {
                                Text(
                                    text = "Guardar",
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = AppColors.brandAccent
                                )
                            }
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = Color.Transparent
                    )
                )
            },
            containerColor = Color.Transparent
        ) { paddingValues ->
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(paddingValues)
                    .padding(horizontal = AppSpacing.screenHorizontal),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // Profile Header
                item {
                    ProfileHeader(
                        profile = profile.copy(name = editedProfileName),
                        onEditName = { showEditNameDialog = true }
                    )
                }

                // Recommendations header
                item {
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "RECOMENDADOS",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium,
                        letterSpacing = 2.sp,
                        color = AppColors.textSecondary
                    )
                }

                // Recommendation cards (excluding dismissed)
                val visibleRecommendations = recommendations
                    .filter { !dismissedIds.contains(it.perfumeId) }
                    .take(10)

                itemsIndexed(visibleRecommendations) { index, recommendation ->
                    val perfume = uiState.perfumesCache[recommendation.perfumeId]
                    RecommendationCard(
                        recommendation = recommendation,
                        perfume = perfume,
                        rank = index + 1,
                        onClick = { selectedRecommendation = recommendation }
                    )
                }

                // View all button
                val totalVisible = recommendations.count { !dismissedIds.contains(it.perfumeId) }
                if (totalVisible > 0) {
                    item {
                        ViewAllButton(
                            totalCount = totalVisible,
                            onClick = { showAllPerfumes = true }
                        )
                    }
                }

                // Questions and Answers Accordion
                profile.questionsAndAnswers?.takeIf { it.isNotEmpty() }?.let { qas ->
                    item {
                        Spacer(modifier = Modifier.height(16.dp))
                        QuestionsAccordion(
                            questionsAndAnswers = qas,
                            createdAt = profile.createdDate
                        )
                    }
                }

                // Retake Test Button (only when viewing from test completion)
                if (isFromTest) {
                    item {
                        Spacer(modifier = Modifier.height(24.dp))
                        RetakeTestButton(onClick = onRetakeTest)
                    }
                }

                // Bottom spacing
                item {
                    Spacer(modifier = Modifier.height(32.dp))
                }
            }
        }
    }

    // All Perfumes Dialog
    if (showAllPerfumes) {
        EdgeToEdgeDialog(
            onDismissRequest = { showAllPerfumes = false },
            dismissOnBackPress = true,
            dismissOnClickOutside = false
        ) {
            AllPerfumesScreen(
                perfumesWithScores = perfumesWithScores,
                dismissedIds = dismissedIds,
                initialOrigins = currentOrigins,
                initialPopularityRanges = currentPopularityRanges,
                initialEraRanges = currentEraRanges,
                initialGroupByCollection = currentGroupByCollection,
                onDismiss = { showAllPerfumes = false },
                onPerfumeClick = { perfume, score ->
                    // Find the recommendation for this perfume
                    selectedRecommendation = recommendations.find { it.perfumeId == perfume.id || it.perfumeId == perfume.key }
                },
                onDismissPerfume = { id ->
                    dismissedIds = dismissedIds + id
                },
                onSaveChanges = { newDismissedIds ->
                    dismissedIds = newDismissedIds
                    // Save updated profile with new dismissed IDs
                    val updatedProfile = profile.copy(dismissedPerfumeIds = newDismissedIds.toList())
                    onSaveProfile(updatedProfile)
                },
                onFiltersChange = { origins, popularityRanges, eraRanges, groupByCollection ->
                    // Update local state
                    currentOrigins = origins
                    currentPopularityRanges = popularityRanges
                    currentEraRanges = eraRanges
                    currentGroupByCollection = groupByCollection

                    // Build ViewFilters and save to profile
                    val newFilters = if (origins.isEmpty() && popularityRanges.isEmpty() &&
                        eraRanges.isEmpty() && !groupByCollection) {
                        null
                    } else {
                        ViewFilters(
                            selectedRegions = origins.map { it.value }.takeIf { it.isNotEmpty() },
                            selectedPopularityRanges = popularityRanges.map { it.value }.takeIf { it.isNotEmpty() },
                            selectedEraRanges = eraRanges.map { it.value }.takeIf { it.isNotEmpty() },
                            groupByCollection = groupByCollection.takeIf { it }
                        )
                    }
                    val updatedProfile = profile.copy(viewFilters = newFilters)
                    onSaveProfile(updatedProfile)
                }
            )
        }
    }

    // Perfume Detail Dialog
    selectedRecommendation?.let { recommendation ->
        // Use cached perfume data if available, otherwise create basic perfume from recommendation
        val perfumeForDetail = uiState.perfumesCache[recommendation.perfumeId]
            ?: createPerfumeFromRecommendation(recommendation)

        EdgeToEdgeDialog(
            onDismissRequest = { selectedRecommendation = null },
            dismissOnBackPress = true,
            dismissOnClickOutside = false
        ) {
            PerfumeDetailScreen(
                perfume = perfumeForDetail,
                matchPercentage = recommendation.matchPercentage,
                onDismiss = { selectedRecommendation = null }
            )
        }
    }

    // Edit Profile Name Dialog
    if (showEditNameDialog) {
        var tempName by remember { mutableStateOf(editedProfileName) }

        AlertDialog(
            onDismissRequest = { showEditNameDialog = false },
            title = {
                Text(
                    text = "Editar nombre del perfil",
                    fontFamily = FontFamily.Serif,
                    fontSize = 18.sp
                )
            },
            text = {
                OutlinedTextField(
                    value = tempName,
                    onValueChange = { tempName = it },
                    label = { Text("Nombre del perfil") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        editedProfileName = tempName
                        // Save the updated profile
                        val updatedProfile = profile.copy(name = tempName)
                        onSaveProfile(updatedProfile)
                        showEditNameDialog = false
                    }
                ) {
                    Text("Guardar", color = AppColors.brandAccent)
                }
            },
            dismissButton = {
                TextButton(onClick = { showEditNameDialog = false }) {
                    Text("Cancelar", color = AppColors.textSecondary)
                }
            }
        )
    }
}

/**
 * Create a basic Perfume from a RecommendedPerfume
 * In production, this would fetch the full perfume from the database
 */
private fun createPerfumeFromRecommendation(recommendation: RecommendedPerfume): Perfume {
    val parts = recommendation.perfumeId.split("_")
    val brand = parts.firstOrNull() ?: ""
    val name = if (parts.size > 1) {
        parts.drop(1).joinToString(" ") { it.replaceFirstChar { c -> c.uppercase() } }
    } else {
        recommendation.perfumeId
    }

    return Perfume(
        id = recommendation.perfumeId,
        key = recommendation.perfumeId,
        name = name,
        brand = brand,
        brandName = brand.replaceFirstChar { it.uppercase() }
    )
}

/**
 * Profile Header - Editorial style header with profile info (no border, matches iOS)
 */
@Composable
private fun ProfileHeader(
    profile: UnifiedProfile,
    onEditName: (() -> Unit)? = null
) {
    val primaryFamilyName = getFamilyDisplayName(profile.primaryFamily)
    val subfamilyNames = profile.subfamilies.take(2).map { getFamilyDisplayName(it) }

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = Color.White.copy(alpha = 0.6f),
        shadowElevation = 0.dp
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 24.dp, horizontal = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(20.dp)
        ) {
            // Top separator
            Box(
                modifier = Modifier
                    .width(40.dp)
                    .height(1.dp)
                    .background(AppColors.textSecondary.copy(alpha = 0.2f))
            )

            // Profile name label with edit icon
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center
            ) {
                Text(
                    text = if (profile.id != null) profile.name.uppercase() else "TU PERFIL OLFATIVO",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Medium,
                    letterSpacing = 2.sp,
                    color = AppColors.textSecondary
                )

                // Edit icon (pencil) - matches iOS design
                if (profile.id != null && onEditName != null) {
                    Spacer(modifier = Modifier.width(6.dp))
                    Icon(
                        imageVector = Icons.Default.Edit,
                        contentDescription = "Editar nombre",
                        modifier = Modifier
                            .size(10.dp)
                            .clickable { onEditName() },
                        tint = AppColors.brandAccent.copy(alpha = 0.7f)
                    )
                }
            }

            // Primary family name
            Text(
                text = primaryFamilyName.uppercase(),
                fontFamily = FontFamily.Serif,
                fontSize = 28.sp,
                letterSpacing = 3.sp,
                color = AppColors.textPrimary,
                textAlign = TextAlign.Center
            )

            // Complementary families
            if (subfamilyNames.isNotEmpty()) {
                Text(
                    text = subfamilyNames.joinToString("  •  "),
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Light,
                    color = AppColors.textSecondary
                )
            }

            // Separator
            Box(
                modifier = Modifier
                    .width(40.dp)
                    .height(1.dp)
                    .background(AppColors.textSecondary.copy(alpha = 0.2f))
            )

            // Characteristics grid
            CharacteristicsGrid(profile = profile)
        }
    }
}

/**
 * Characteristics Grid - 2 rows x 3 columns
 */
@Composable
private fun CharacteristicsGrid(profile: UnifiedProfile) {
    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        // Row 1: Gender, Presence, Duration
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceEvenly
        ) {
            CharacteristicItem(
                title = "Género",
                value = getGenderDisplayName(profile.genderPreference),
                modifier = Modifier.weight(1f)
            )
            CharacteristicItem(
                title = "Presencia",
                value = getPresenceDisplayName(profile.metadata.presencePreference),
                modifier = Modifier.weight(1f)
            )
            CharacteristicItem(
                title = "Duración",
                value = getDurationDisplayName(profile.metadata.durationPreference?.firstOrNull()),
                modifier = Modifier.weight(1f)
            )
        }

        // Row 2: Level, Segment, Price
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceEvenly
        ) {
            CharacteristicItem(
                title = "Nivel",
                value = getExperienceDisplayName(profile.experienceLevel),
                modifier = Modifier.weight(1f)
            )
            CharacteristicItem(
                title = "Segmento",
                value = getMarketSegmentDisplayName(profile.metadata.preferredMarketSegments),
                modifier = Modifier.weight(1f)
            )
            CharacteristicItem(
                title = "Precio",
                value = getPriceRangeDisplayName(profile.metadata.priceRange),
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun CharacteristicItem(
    title: String,
    value: String,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Text(
            text = title,
            fontSize = 11.sp,
            fontWeight = FontWeight.Medium,
            color = AppColors.textSecondary
        )
        Text(
            text = value,
            fontFamily = FontFamily.Serif,
            fontSize = 14.sp,
            color = AppColors.textPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

/**
 * Recommendation Card - Perfume recommendation with ranking
 * Matches iOS UnifiedResultsView card design
 */
@Composable
private fun RecommendationCard(
    recommendation: RecommendedPerfume,
    perfume: Perfume?,
    rank: Int,
    onClick: () -> Unit
) {
    // Rank colors matching iOS
    val rankColor = when (rank) {
        1 -> AppColors.brandAccent
        2 -> Color(0xFF4A90D9)
        3 -> Color(0xFF4CAF50)
        else -> AppColors.textSecondary
    }

    // Match label for high matches
    val showMatchBadge = recommendation.matchPercentage >= 70

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(16.dp),
        color = Color.White,
        border = androidx.compose.foundation.BorderStroke(
            width = 1.5.dp,
            color = rankColor.copy(alpha = 0.4f)
        )
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Rank badge and match label row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Rank badge
                Surface(
                    shape = RoundedCornerShape(50),
                    color = rankColor
                ) {
                    Text(
                        text = "#$rank",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                    )
                }

                // Match badge (only for high matches)
                if (showMatchBadge) {
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = Color(0xFF4CAF50)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "✨",
                                fontSize = 10.sp
                            )
                            Text(
                                text = "Match perfecto",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = Color.White
                            )
                        }
                    }
                }
            }

            // Perfume info row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Perfume image
                Box(
                    modifier = Modifier
                        .size(width = 60.dp, height = 80.dp)
                        .clip(RoundedCornerShape(8.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    val imageUrl = perfume?.imageURL
                    if (!imageUrl.isNullOrEmpty()) {
                        AsyncImage(
                            model = imageUrl,
                            contentDescription = perfume.name,
                            modifier = Modifier.fillMaxSize(),
                            contentScale = ContentScale.Fit
                        )
                    } else {
                        // Fallback placeholder
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(Color(0xFFF5F5F5)),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "🧴",
                                fontSize = 24.sp
                            )
                        }
                    }
                }

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    // Perfume name
                    Text(
                        text = perfume?.name ?: formatPerfumeName(recommendation.perfumeId),
                        fontFamily = FontFamily.Serif,
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Medium,
                        color = AppColors.textPrimary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )

                    // Brand
                    Text(
                        text = perfume?.brandName?.ifEmpty { perfume.brand }
                            ?: formatBrandName(recommendation.perfumeId),
                        fontSize = 14.sp,
                        color = AppColors.textSecondary
                    )

                    // Stats row: % match, rating, year
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        // Match percentage
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(2.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "%",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Medium,
                                color = AppColors.brandAccent
                            )
                            Text(
                                text = "${recommendation.matchPercentage.toInt()}",
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Medium,
                                color = AppColors.brandAccent
                            )
                        }

                        // Rating (if available)
                        perfume?.currentRating?.let { rating ->
                            if (rating > 0) {
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Star,
                                        contentDescription = null,
                                        modifier = Modifier.size(14.dp),
                                        tint = Color(0xFFFFB74D)
                                    )
                                    Text(
                                        text = String.format("%.1f", rating),
                                        fontSize = 13.sp,
                                        color = AppColors.textSecondary
                                    )
                                }
                            }
                        }

                        // Year (if available)
                        perfume?.year?.let { year ->
                            if (year > 0) {
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "📅",
                                        fontSize = 11.sp
                                    )
                                    Text(
                                        text = year.toString(),
                                        fontSize = 13.sp,
                                        color = AppColors.textSecondary
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * View All Button - matches iOS design with subtle background
 */
@Composable
private fun ViewAllButton(
    totalCount: Int,
    onClick: () -> Unit
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(12.dp),
        color = Color.White.copy(alpha = 0.8f),
        shadowElevation = 0.dp
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 16.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Ver todos los perfumes",
                fontSize = 16.sp,
                fontWeight = FontWeight.Medium,
                color = AppColors.textPrimary
            )

            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = RoundedCornerShape(50),
                    color = AppColors.brandAccent
                ) {
                    Text(
                        text = "$totalCount",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = Color.White,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }

                Icon(
                    imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                    contentDescription = null,
                    modifier = Modifier.size(14.dp),
                    tint = AppColors.textPrimary
                )
            }
        }
    }
}

// MARK: - Helper Functions

private fun getFamilyDisplayName(familyKey: String): String {
    return when (familyKey.lowercase()) {
        "aquatic", "acuaticos" -> "Acuáticos"
        "citrus", "citricos" -> "Cítricos"
        "floral", "florales" -> "Florales"
        "fruity", "frutales" -> "Frutales"
        "gourmand" -> "Gourmand"
        "green", "verdes" -> "Verdes"
        "oriental", "orientales" -> "Orientales"
        "spicy", "especiados" -> "Especiados"
        "woody", "amaderados" -> "Amaderados"
        else -> familyKey.replaceFirstChar { it.uppercase() }
    }
}

private fun getGenderDisplayName(gender: String): String {
    return when (gender.lowercase()) {
        "male", "masculine", "hombre" -> "Masculino"
        "female", "feminine", "mujer" -> "Femenino"
        "unisex" -> "Unisex"
        else -> gender.ifEmpty { "Todos" }
    }
}

private fun getPresenceDisplayName(presence: String?): String {
    return when (presence?.lowercase()) {
        "intimate" -> "Íntima"
        "moderate" -> "Moderada"
        "notable" -> "Notable"
        "powerful" -> "Potente"
        "overwhelming" -> "Abrumadora"
        else -> "Moderada"
    }
}

private fun getDurationDisplayName(duration: String?): String {
    return when (duration?.lowercase()) {
        "short" -> "Corta"
        "moderate" -> "Moderada"
        "long" -> "Larga"
        "very_long" -> "Muy Larga"
        else -> "Moderada"
    }
}

private fun getExperienceDisplayName(level: String): String {
    return when (level.lowercase()) {
        "beginner" -> "Principiante"
        "intermediate" -> "Intermedio"
        "expert" -> "Experto"
        else -> "Principiante"
    }
}

private fun getMarketSegmentDisplayName(segments: List<String>?): String {
    if (segments.isNullOrEmpty()) return "Todos"
    return when (segments.first().lowercase()) {
        "mainstream" -> "Comercial"
        "designer" -> "Diseñador"
        "niche" -> "Nicho"
        "indie" -> "Indie"
        else -> "Todos"
    }
}

private fun getPriceRangeDisplayName(prices: List<String>?): String {
    if (prices.isNullOrEmpty()) return "Todos"
    return if (prices.size == 1) {
        prices.first()
    } else {
        val sorted = prices.sortedBy {
            when (it) {
                "€" -> 0
                "€€" -> 1
                "€€€" -> 2
                "€€€€" -> 3
                else -> 4
            }
        }
        "${sorted.first()}-${sorted.last()}"
    }
}

private fun formatPerfumeName(perfumeId: String): String {
    // Extract name from perfumeId like "dior_sauvage_elixir" -> "Sauvage Elixir"
    val parts = perfumeId.split("_")
    return if (parts.size > 1) {
        parts.drop(1).joinToString(" ") { it.replaceFirstChar { c -> c.uppercase() } }
    } else {
        perfumeId.replaceFirstChar { it.uppercase() }
    }
}

private fun formatBrandName(perfumeId: String): String {
    // Extract brand from perfumeId like "dior_sauvage_elixir" -> "Dior"
    val parts = perfumeId.split("_")
    return parts.firstOrNull()?.replaceFirstChar { it.uppercase() } ?: ""
}

/**
 * Questions Accordion - matches iOS design with subtle background
 */
@Composable
private fun QuestionsAccordion(
    questionsAndAnswers: List<QuestionAnswer>,
    createdAt: com.google.firebase.Timestamp? = null
) {
    var isExpanded by remember { mutableStateOf(false) }

    // Format date if available
    val dateText = createdAt?.let { timestamp ->
        val date = timestamp.toDate()
        val formatter = java.text.SimpleDateFormat("d 'de' MMMM, yyyy", java.util.Locale("es", "ES"))
        "Creado el ${formatter.format(date)}"
    }

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = Color.White.copy(alpha = 0.6f),
        shadowElevation = 0.dp
    ) {
        Column {
            // Header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { isExpanded = !isExpanded }
                    .padding(horizontal = 20.dp, vertical = 16.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "TUS RESPUESTAS",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium,
                        letterSpacing = 2.sp,
                        color = AppColors.textSecondary
                    )
                    Text(
                        text = dateText ?: "${questionsAndAnswers.size} preguntas respondidas",
                        fontSize = 10.sp,
                        color = AppColors.textSecondary.copy(alpha = 0.6f)
                    )
                }

                Icon(
                    imageVector = if (isExpanded) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown,
                    contentDescription = if (isExpanded) "Contraer" else "Expandir",
                    modifier = Modifier.size(12.dp),
                    tint = AppColors.textSecondary
                )
            }

            // Content
            AnimatedVisibility(
                visible = isExpanded,
                enter = expandVertically(),
                exit = shrinkVertically()
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(20.dp)
                ) {
                    // Separator
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(1.dp)
                            .background(AppColors.textSecondary.copy(alpha = 0.15f))
                    )

                    questionsAndAnswers.forEachIndexed { index, qa ->
                        QuestionAnswerRow(
                            index = index + 1,
                            questionId = qa.questionId,
                            answerId = qa.answerId
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun QuestionAnswerRow(
    index: Int,
    questionId: String,
    answerId: String
) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        // Question
        Row(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.Top
        ) {
            Text(
                text = "P$index",
                fontSize = 10.sp,
                fontWeight = FontWeight.SemiBold,
                color = AppColors.brandAccent,
                modifier = Modifier.width(24.dp)
            )
            Text(
                text = formatQuestionText(questionId),
                fontSize = 14.sp,
                color = AppColors.textSecondary
            )
        }

        // Answer
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.End
        ) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = AppColors.brandAccent.copy(alpha = 0.1f)
            ) {
                Text(
                    text = formatAnswerText(answerId),
                    fontFamily = FontFamily.Serif,
                    fontSize = 15.sp,
                    color = AppColors.textPrimary,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)
                )
            }
        }
    }
}

private fun formatQuestionText(questionId: String): String {
    // Format question ID to readable text
    // In production, this would fetch the actual question text
    return questionId
        .replace("_", " ")
        .replaceFirstChar { it.uppercase() }
        .replace("question", "")
        .trim()
        .ifEmpty { "Pregunta" }
}

private fun formatAnswerText(answerId: String): String {
    // Format answer ID to readable text
    // In production, this would fetch the actual answer text
    return answerId
        .replace("_", " ")
        .replaceFirstChar { it.uppercase() }
}

/**
 * Retake Test Button - matches iOS design with refresh icon
 */
@Composable
private fun RetakeTestButton(onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 16.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Refresh/retry icon
        Text(
            text = "↺",
            fontSize = 18.sp,
            color = AppColors.textPrimary
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = "Volver a hacer el test",
            fontSize = 16.sp,
            fontWeight = FontWeight.Medium,
            color = AppColors.textPrimary
        )
    }
}
