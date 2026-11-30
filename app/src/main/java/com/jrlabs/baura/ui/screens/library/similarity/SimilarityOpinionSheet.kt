package com.jrlabs.baura.ui.screens.library.similarity

import androidx.compose.animation.*
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.filled.Check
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
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.jrlabs.baura.data.model.PerfumeMetadata
import com.jrlabs.baura.data.model.SimilarityHelper
import com.jrlabs.baura.ui.screens.library.EnrichedTriedPerfume
import com.jrlabs.baura.ui.theme.*
import kotlinx.coroutines.delay

/**
 * Step in the similarity opinion flow
 */
enum class SimilarityStep {
    SELECT_PERFUME,
    SET_SIMILARITY
}

/**
 * Suggested perfume with relevance score
 */
data class SuggestedPerfume(
    val perfume: EnrichedTriedPerfume,
    val score: Int,
    val reason: String
)

/**
 * SimilarityOpinionSheet - Sheet for adding similarity opinions
 * Equivalent to SimilarityOpinionSheet.swift in iOS
 *
 * Flow:
 * 1. User sees the perfume they just added
 * 2. User selects a perfume from their collection that it reminds them of
 * 3. User sets a similarity percentage (0-100%)
 * 4. Opinion is saved
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SimilarityOpinionSheet(
    addedPerfume: PerfumeMetadata,
    userCollection: List<EnrichedTriedPerfume>,
    onSave: (similarTo: String, similarityPercent: Int) -> Unit,
    onDismiss: () -> Unit,
    isSaving: Boolean = false,
    saveSuccess: Boolean = false,
    /** Búsqueda en todo el catálogo por palabras (como iOS); sin ella, solo en la colección */
    catalogSearch: ((String) -> List<EnrichedTriedPerfume>)? = null,
    /** Perfumes ya votados para este: no se proponen otra vez */
    excludedKeys: Set<String> = emptySet(),
    /** Voto existente que se cambia: se abre en el porcentaje, con "Quitar voto" */
    editing: Pair<EnrichedTriedPerfume, Int>? = null,
    onRemove: (() -> Unit)? = null
) {
    var currentStep by remember { mutableStateOf(if (editing != null) SimilarityStep.SET_SIMILARITY else SimilarityStep.SELECT_PERFUME) }
    var selectedPerfume by remember { mutableStateOf(editing?.first) }
    var similarityPercent by remember { mutableIntStateOf(editing?.second ?: 75) } // Default 75%
    var searchQuery by remember { mutableStateOf("") }

    // Ni el propio perfume ni los ya votados
    val availablePerfumes = remember(userCollection, addedPerfume, excludedKeys) {
        userCollection.filter {
            it.perfumeId != addedPerfume.key && it.perfumeId != addedPerfume.id && it.perfumeId !in excludedKeys
        }
    }

    // Generate smart suggestions
    val sameFamilyLabel = androidx.compose.ui.res.stringResource(com.jrlabs.baura.R.string.sim_same_family)
    val sameBrandLabel = androidx.compose.ui.res.stringResource(com.jrlabs.baura.R.string.sim_same_brand)
    val suggestions = remember(availablePerfumes, addedPerfume, sameFamilyLabel) {
        generateSuggestions(addedPerfume, availablePerfumes, sameFamilyLabel, sameBrandLabel)
    }

    // Filter perfumes by search query
    val filteredPerfumes = remember(availablePerfumes, searchQuery) {
        if (searchQuery.isBlank()) {
            suggestions // Show suggestions when not searching
        } else if (catalogSearch != null) {
            // Cualquier perfume del catálogo, por palabras ("chanel bleu" encuentra "Bleu de Chanel")
            catalogSearch(searchQuery)
                .filter { it.perfumeId != addedPerfume.key && it.perfumeId !in excludedKeys }
                .map { SuggestedPerfume(it, 0, "") }
        } else {
            availablePerfumes.filter { matchesWords(searchQuery, "${it.perfumeName} ${it.perfumeBrand}") }
                .map { SuggestedPerfume(it, 0, "") }
        }
    }

    // Auto-dismiss on save success
    LaunchedEffect(saveSuccess) {
        if (saveSuccess) {
            delay(1500)
            onDismiss()
        }
    }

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
                    endY = 1200f
                )
            )
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
        ) {
            // Header
            SimilarityHeader(
                title = if (currentStep == SimilarityStep.SELECT_PERFUME) androidx.compose.ui.res.stringResource(com.jrlabs.baura.R.string.sim_title_select) else androidx.compose.ui.res.stringResource(com.jrlabs.baura.R.string.sim_title_percent),
                canGoBack = currentStep == SimilarityStep.SET_SIMILARITY,
                onBack = { currentStep = SimilarityStep.SELECT_PERFUME },
                onClose = onDismiss
            )

            // Added perfume info
            AddedPerfumeHeader(perfume = addedPerfume)

            Spacer(modifier = Modifier.height(16.dp))

            // Content based on step
            when {
                saveSuccess -> {
                    // Success state
                    SuccessOverlay()
                }
                currentStep == SimilarityStep.SELECT_PERFUME -> {
                    SelectPerfumeContent(
                        searchQuery = searchQuery,
                        onSearchQueryChange = { searchQuery = it },
                        filteredPerfumes = filteredPerfumes,
                        onPerfumeSelected = { perfume ->
                            selectedPerfume = perfume
                            currentStep = SimilarityStep.SET_SIMILARITY
                        },
                        onSkip = onDismiss,
                        searchesCatalog = catalogSearch != null,
                        modifier = Modifier.weight(1f)
                    )
                }
                currentStep == SimilarityStep.SET_SIMILARITY && selectedPerfume != null -> {
                    SetSimilarityContent(
                        selectedPerfume = selectedPerfume!!,
                        similarityPercent = similarityPercent,
                        onSimilarityChange = { similarityPercent = it },
                        onSave = {
                            onSave(selectedPerfume!!.perfumeId, similarityPercent)
                        },
                        onChooseAnother = {
                            selectedPerfume = null
                            currentStep = SimilarityStep.SELECT_PERFUME
                        },
                        onRemove = onRemove,
                        isSaving = isSaving,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }
}

@Composable
private fun SimilarityHeader(
    title: String,
    canGoBack: Boolean,
    onBack: () -> Unit,
    onClose: () -> Unit
) {
    val buttonSize = 44.dp
    val iconSize = 22.dp
    val circleBackground = AppColors.gradientBeigeWarm.copy(alpha = 0.5f)

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .padding(top = 12.dp)
    ) {
        // Back button (left)
        if (canGoBack) {
            Box(
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .size(buttonSize)
                    .clip(CircleShape)
                    .background(circleBackground)
                    .clickable(onClick = onBack),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                    contentDescription = androidx.compose.ui.res.stringResource(com.jrlabs.baura.R.string.sim_back),
                    tint = AppColors.textPrimary,
                    modifier = Modifier.size(iconSize)
                )
            }
        }

        // Centered title
        Text(
            text = title,
            fontFamily = FontFamily.Serif,
            fontSize = 18.sp,
            fontWeight = FontWeight.Normal,
            letterSpacing = 0.3.sp,
            color = AppColors.textPrimary,
            modifier = Modifier.align(Alignment.Center)
        )

        // Close button (right)
        Box(
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .size(buttonSize)
                .clip(CircleShape)
                .background(circleBackground)
                .clickable(onClick = onClose),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Default.Close,
                contentDescription = androidx.compose.ui.res.stringResource(com.jrlabs.baura.R.string.search_close),
                tint = AppColors.textPrimary,
                modifier = Modifier.size(iconSize)
            )
        }
    }
}

@Composable
private fun AddedPerfumeHeader(perfume: PerfumeMetadata) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp)
            .padding(top = 20.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Perfume image
        Box(
            modifier = Modifier
                .size(60.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(Color.White)
        ) {
            if (perfume.imageURL != null) {
                AsyncImage(
                    model = perfume.imageURL,
                    contentDescription = perfume.name,
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Crop
                )
            } else {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(AppColors.backgroundTertiary),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = perfume.name.take(1).uppercase(),
                        style = AppTypography.titleLarge,
                        color = AppColors.textTertiary
                    )
                }
            }
        }

        Spacer(modifier = Modifier.width(16.dp))

        Column {
            Text(
                text = perfume.name,
                fontFamily = FontFamily.Serif,
                fontSize = 18.sp,
                fontWeight = FontWeight.Medium,
                color = AppColors.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = perfume.brandName.ifBlank { formatBrandKey(perfume.brand) },
                fontSize = 14.sp,
                fontWeight = FontWeight.Light,
                color = AppColors.textSecondary
            )
        }
    }
}

@Composable
private fun SelectPerfumeContent(
    searchQuery: String,
    onSearchQueryChange: (String) -> Unit,
    filteredPerfumes: List<SuggestedPerfume>,
    onPerfumeSelected: (EnrichedTriedPerfume) -> Unit,
    onSkip: () -> Unit,
    modifier: Modifier = Modifier,
    searchesCatalog: Boolean = false
) {
    Column(modifier = modifier) {
        // Search bar
        OutlinedTextField(
            value = searchQuery,
            onValueChange = onSearchQueryChange,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp),
            placeholder = {
                Text(
                    if (searchesCatalog) androidx.compose.ui.res.stringResource(com.jrlabs.baura.R.string.similar_search_catalog)
                    else androidx.compose.ui.res.stringResource(com.jrlabs.baura.R.string.sim_search_collection)
                )
            },
            leadingIcon = {
                Icon(
                    imageVector = Icons.Default.Search,
                    contentDescription = null,
                    tint = AppColors.textSecondary
                )
            },
            singleLine = true,
            shape = RoundedCornerShape(12.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = AppColors.brandAccent,
                unfocusedBorderColor = AppColors.borderSecondary,
                focusedContainerColor = Color.White,
                unfocusedContainerColor = Color.White
            )
        )

        Spacer(modifier = Modifier.height(16.dp))

        // Section header
        if (searchQuery.isBlank() && filteredPerfumes.isNotEmpty()) {
            Text(
                text = androidx.compose.ui.res.stringResource(com.jrlabs.baura.R.string.sim_suggestions),
                style = AppTypography.labelSmall.copy(
                    fontSize = 11.sp,
                    letterSpacing = 1.sp
                ),
                color = AppColors.textTertiary,
                modifier = Modifier.padding(horizontal = 20.dp)
            )
            Spacer(modifier = Modifier.height(8.dp))
        }

        // Perfume list
        LazyColumn(
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(horizontal = 20.dp)
        ) {
            items(filteredPerfumes) { suggested ->
                SuggestedPerfumeRow(
                    suggested = suggested,
                    onClick = { onPerfumeSelected(suggested.perfume) }
                )
                Spacer(modifier = Modifier.height(8.dp))
            }

            if (filteredPerfumes.isEmpty()) {
                item {
                    Text(
                        text = if (searchQuery.isBlank() && searchesCatalog)
                            androidx.compose.ui.res.stringResource(com.jrlabs.baura.R.string.similar_search_catalog)
                        else if (searchQuery.isBlank())
                            androidx.compose.ui.res.stringResource(com.jrlabs.baura.R.string.sim_no_collection)
                        else
                            androidx.compose.ui.res.stringResource(com.jrlabs.baura.R.string.sim_no_results),
                        style = AppTypography.bodyMedium,
                        color = AppColors.textSecondary,
                        textAlign = TextAlign.Center,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 32.dp)
                    )
                }
            }
        }

        // Skip button
        TextButton(
            onClick = onSkip,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 16.dp)
        ) {
            Text(
                text = androidx.compose.ui.res.stringResource(com.jrlabs.baura.R.string.sim_skip),
                color = AppColors.textSecondary,
                fontWeight = FontWeight.Medium
            )
        }
    }
}

@Composable
private fun SuggestedPerfumeRow(
    suggested: SuggestedPerfume,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(16.dp),
        color = Color.White,
        shadowElevation = 2.dp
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
                    .size(50.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(AppColors.backgroundTertiary)
            ) {
                if (suggested.perfume.perfumeImageURL != null) {
                    AsyncImage(
                        model = suggested.perfume.perfumeImageURL,
                        contentDescription = suggested.perfume.perfumeName,
                        modifier = Modifier.fillMaxSize(),
                        contentScale = ContentScale.Crop
                    )
                } else {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = suggested.perfume.perfumeName.take(1).uppercase(),
                            style = AppTypography.titleMedium,
                            color = AppColors.textTertiary
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = suggested.perfume.perfumeName,
                    style = AppTypography.titleSmall,
                    color = AppColors.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = suggested.perfume.perfumeBrand,
                    style = AppTypography.bodySmall,
                    color = AppColors.textSecondary
                )
                if (suggested.reason.isNotBlank()) {
                    Text(
                        text = suggested.reason,
                        style = AppTypography.labelSmall,
                        color = AppColors.brandAccent,
                        modifier = Modifier.padding(top = 2.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun SetSimilarityContent(
    selectedPerfume: EnrichedTriedPerfume,
    similarityPercent: Int,
    onSimilarityChange: (Int) -> Unit,
    onSave: () -> Unit,
    onChooseAnother: () -> Unit,
    isSaving: Boolean,
    modifier: Modifier = Modifier,
    onRemove: (() -> Unit)? = null
) {
    Column(
        modifier = modifier.padding(horizontal = 20.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Selected perfume card
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = Color.White,
            shadowElevation = 2.dp
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(60.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(AppColors.backgroundTertiary)
                ) {
                    if (selectedPerfume.perfumeImageURL != null) {
                        AsyncImage(
                            model = selectedPerfume.perfumeImageURL,
                            contentDescription = selectedPerfume.perfumeName,
                            modifier = Modifier.fillMaxSize(),
                            contentScale = ContentScale.Crop
                        )
                    }
                }

                Spacer(modifier = Modifier.width(16.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = androidx.compose.ui.res.stringResource(com.jrlabs.baura.R.string.sim_comparing_with),
                        style = AppTypography.labelSmall,
                        color = AppColors.textTertiary
                    )
                    Text(
                        text = selectedPerfume.perfumeName,
                        fontFamily = FontFamily.Serif,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Medium,
                        color = AppColors.textPrimary
                    )
                    Text(
                        text = selectedPerfume.perfumeBrand,
                        style = AppTypography.bodySmall,
                        color = AppColors.textSecondary
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(32.dp))

        // Similarity percentage display
        val color = getSimilarityColor(similarityPercent)
        Text(
            text = "$similarityPercent%",
            fontSize = 48.sp,
            fontWeight = FontWeight.Bold,
            color = color
        )

        Text(
            text = androidx.compose.ui.res.stringResource(SimilarityHelper.getDescriptionRes(similarityPercent)),
            style = AppTypography.bodyMedium,
            color = AppColors.textSecondary,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(horizontal = 32.dp)
        )

        Spacer(modifier = Modifier.height(24.dp))

        // Slider
        Slider(
            value = similarityPercent.toFloat(),
            onValueChange = { onSimilarityChange((it / 5).toInt() * 5) }, // Round to nearest 5
            valueRange = 0f..100f,
            steps = 19, // 20 steps of 5%
            modifier = Modifier.fillMaxWidth(),
            colors = SliderDefaults.colors(
                thumbColor = color,
                activeTrackColor = color,
                inactiveTrackColor = AppColors.borderSecondary
            )
        )

        // Range labels
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "0%",
                style = AppTypography.labelSmall,
                color = AppColors.textTertiary
            )
            Text(
                text = "100%",
                style = AppTypography.labelSmall,
                color = AppColors.textTertiary
            )
        }

        Spacer(modifier = Modifier.weight(1f))

        // Save button
        Button(
            onClick = onSave,
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp),
            enabled = !isSaving,
            shape = RoundedCornerShape(12.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = AppColors.brandAccent,
                contentColor = AppColors.textOnAccent
            )
        ) {
            if (isSaving) {
                CircularProgressIndicator(
                    modifier = Modifier.size(20.dp),
                    color = AppColors.textOnAccent,
                    strokeWidth = 2.dp
                )
            } else {
                Text(
                    text = androidx.compose.ui.res.stringResource(com.jrlabs.baura.R.string.sim_save),
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 16.sp
                )
            }
        }

        if (onRemove != null) {
            // Voto existente: se puede quitar
            TextButton(
                onClick = onRemove,
                enabled = !isSaving,
                modifier = Modifier.padding(vertical = 8.dp)
            ) {
                Text(
                    text = androidx.compose.ui.res.stringResource(com.jrlabs.baura.R.string.similar_remove_vote),
                    color = AppColors.feedbackError
                )
            }
        } else {
            // Choose another button
            TextButton(
                onClick = onChooseAnother,
                modifier = Modifier.padding(vertical = 8.dp)
            ) {
                Text(
                    text = androidx.compose.ui.res.stringResource(com.jrlabs.baura.R.string.sim_choose_another),
                    color = AppColors.textSecondary
                )
            }
        }

        Spacer(modifier = Modifier.height(16.dp))
    }
}

@Composable
private fun SuccessOverlay() {
    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier
                    .size(80.dp)
                    .clip(CircleShape)
                    .background(Color(0xFF4CAF50).copy(alpha = 0.1f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.Check,
                    contentDescription = null,
                    tint = Color(0xFF4CAF50),
                    modifier = Modifier.size(40.dp)
                )
            }

            Spacer(modifier = Modifier.height(16.dp))

            Text(
                text = androidx.compose.ui.res.stringResource(com.jrlabs.baura.R.string.sim_thanks),
                fontFamily = FontFamily.Serif,
                fontSize = 20.sp,
                fontWeight = FontWeight.Medium,
                color = AppColors.textPrimary
            )

            Spacer(modifier = Modifier.height(8.dp))

            Text(
                text = androidx.compose.ui.res.stringResource(com.jrlabs.baura.R.string.sim_helps_community),
                style = AppTypography.bodyMedium,
                color = AppColors.textSecondary
            )
        }
    }
}

/**
 * Generate smart suggestions based on perfume attributes
 */
internal fun generateSuggestions(
    addedPerfume: PerfumeMetadata,
    collection: List<EnrichedTriedPerfume>,
    sameFamilyLabel: String,
    sameBrandLabel: String
): List<SuggestedPerfume> {
    // La marca del añadido es su clave ("maison_alhambra") y la de la colección su nombre ("Maison Alhambra")
    fun brandOf(text: String) = text.lowercase().replace("_", " ").trim()
    val addedBrand = brandOf(addedPerfume.brand)
    return collection.map { perfume ->
        var score = 0
        val reasons = mutableListOf<String>()

        // Same family (+3 points)
        if (perfume.family?.equals(addedPerfume.family, ignoreCase = true) == true) {
            score += 3
            reasons.add(sameFamilyLabel)
        }

        // Same brand (+1 point)
        val brand = brandOf(perfume.perfumeBrand)
        if (brand.isNotEmpty() && addedBrand.isNotEmpty() && (brand.contains(addedBrand) || addedBrand.contains(brand))) {
            score += 1
            reasons.add(sameBrandLabel)
        }

        // Same gender (+1 point)
        if (perfume.perfumeGender?.equals(addedPerfume.gender, ignoreCase = true) == true) {
            score += 1
        }

        SuggestedPerfume(
            perfume = perfume,
            score = score,
            reason = reasons.firstOrNull() ?: ""
        )
    }
    .filter { it.score > 0 }
    .sortedByDescending { it.score }
    .take(10)
}

/**
 * Get color based on similarity percentage
 */
private fun getSimilarityColor(percent: Int): Color {
    return when (percent) {
        in 0..25 -> Color(0xFFE57373)    // Red
        in 26..50 -> Color(0xFFFFB74D)   // Orange
        in 51..75 -> Color(0xFFD4AF37)   // Gold
        else -> Color(0xFF81C784)         // Green
    }
}

/**
 * Format brand key to display name
 */
private fun formatBrandKey(key: String): String {
    return key.replace("_", " ")
        .split(" ")
        .joinToString(" ") { word ->
            word.replaceFirstChar { it.uppercase() }
        }
}

/** Todas las palabras de la búsqueda están en el texto, sin tildes ni mayúsculas (como iOS) */
internal fun matchesWords(query: String, text: String): Boolean {
    val normalize = com.jrlabs.baura.domain.search.PerfumeSearchMatcher.Companion::normalize
    val haystack = normalize(text)
    return normalize(query).split(Regex("\\s+")).filter { it.isNotEmpty() }.all { haystack.contains(it) }
}
