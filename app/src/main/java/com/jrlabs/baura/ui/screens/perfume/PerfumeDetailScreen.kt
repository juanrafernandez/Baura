package com.jrlabs.baura.ui.screens.perfume

import androidx.hilt.navigation.compose.hiltViewModel
import androidx.compose.ui.draw.alpha
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.outlined.CheckCircle
import com.jrlabs.baura.data.model.PerfumeRating
import com.jrlabs.baura.data.model.currentRating
import com.jrlabs.baura.data.model.durationVoteCount
import com.jrlabs.baura.data.model.presenceVoteCount
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.KeyboardArrowDown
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import coil.compose.AsyncImage
import coil.request.ImageRequest
import coil.size.Size
import com.jrlabs.baura.R
import com.jrlabs.baura.data.model.Perfume
import com.jrlabs.baura.data.model.TriedPerfume
import com.jrlabs.baura.data.remote.WishlistService
import com.jrlabs.baura.ui.theme.*
import dagger.hilt.android.EntryPointAccessors
import kotlinx.coroutines.launch

/**
 * EntryPoint to access WishlistService from Composable
 */
@dagger.hilt.EntryPoint
@dagger.hilt.InstallIn(dagger.hilt.components.SingletonComponent::class)
interface WishlistServiceEntryPoint {
    fun wishlistService(): WishlistService
}

/**
 * PerfumeDetailScreen - Shows complete perfume details
 * Equivalent to PerfumeDetailView.swift in iOS
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PerfumeDetailScreen(
    perfume: Perfume,
    matchPercentage: Double? = null,
    triedPerfume: TriedPerfume? = null,
    onDismiss: () -> Unit,
    onEditOpinion: ((String) -> Unit)? = null,
    onNavigateToSimilarComposition: ((String) -> Unit)? = null
) {
    val context = LocalContext.current
    val scrollState = rememberScrollState()
    val coroutineScope = rememberCoroutineScope()

    // Probados y lista de deseos en vivo (excluyentes, como iOS)
    val libraryViewModel: PerfumeLibraryViewModel = hiltViewModel(key = "library_${perfume.key}")
    val library by libraryViewModel.state.collectAsState()
    LaunchedEffect(perfume.key) { libraryViewModel.bind(perfume) }
    val currentTried = if (library.isLoaded) library.triedPerfume else triedPerfume
    var showRemoveTried by remember { mutableStateOf(false) }
    var showRemoveWishlist by remember { mutableStateOf(false) }
    val openOpinion = { onEditOpinion?.invoke(perfume.key.ifEmpty { perfume.id }) }

    // Background gradient matching other screens: golden/beige at top, transitioning to white
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.White)  // Base white
            .background(
                brush = Brush.verticalGradient(
                    colors = listOf(
                        Color(0xFFE8D9C0),  // Warm golden/beige at top
                        Color(0xFFF2E9DC),  // Lighter beige
                        Color(0xFFFFFFFF)   // White
                    ),
                    startY = 0f,
                    endY = 800f  // End gradient earlier (around 35% of screen)
                )
            )
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .verticalScroll(scrollState)
        ) {
            // Custom header with circular buttons like iOS
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = AppSpacing.screenHorizontal)
                    .padding(top = 8.dp, bottom = 16.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Close button (chevron down)
                Surface(
                    onClick = onDismiss,
                    shape = CircleShape,
                    color = AppColors.brandAccent.copy(alpha = 0.15f),
                    modifier = Modifier.size(44.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Default.KeyboardArrowDown,
                            contentDescription = stringResource(R.string.close),
                            tint = AppColors.textPrimary,
                            modifier = Modifier.size(28.dp)
                        )
                    }
                }

                // Title
                Text(
                    text = stringResource(R.string.perfume_detail_title),
                    fontFamily = FontFamily.Serif,
                    fontSize = 18.sp,
                    color = AppColors.textPrimary
                )

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    // Probado: marcarlo (y proponer la opinión) o quitarlo, con confirmación
                    Surface(
                        onClick = {
                            if (library.isTried) showRemoveTried = true else libraryViewModel.markAsTried()
                        },
                        enabled = library.isLoaded && !library.isSaving,
                        shape = CircleShape,
                        color = if (library.isTried) Color(0xFFE3F5E6) else AppColors.brandAccent.copy(alpha = 0.15f),
                        modifier = Modifier.size(44.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            if (library.isSaving) {
                                CircularProgressIndicator(modifier = Modifier.size(20.dp), color = AppColors.brandAccent, strokeWidth = 2.dp)
                            } else {
                                Icon(
                                    imageVector = if (library.isTried) Icons.Filled.CheckCircle else Icons.Outlined.CheckCircle,
                                    contentDescription = stringResource(
                                        if (library.isTried) R.string.detail_remove_tried_title else R.string.detail_mark_tried
                                    ),
                                    tint = if (library.isTried) Color(0xFF34C759) else AppColors.textPrimary,
                                    modifier = Modifier.size(24.dp)
                                )
                            }
                        }
                    }

                    // Lista de deseos: excluyente con "probado"
                    Surface(
                        onClick = {
                            if (library.isInWishlist) showRemoveWishlist = true else libraryViewModel.addToWishlist()
                        },
                        enabled = library.isLoaded && !library.isTried,
                        shape = CircleShape,
                        color = if (library.isInWishlist) Color(0xFFFFE5E5) else AppColors.brandAccent.copy(alpha = 0.15f),
                        modifier = Modifier.size(44.dp).alpha(if (library.isTried) 0.3f else 1f)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = if (library.isInWishlist) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                                contentDescription = if (library.isInWishlist)
                                    stringResource(R.string.remove_from_wishlist)
                                else
                                    stringResource(R.string.add_to_wishlist),
                                tint = if (library.isInWishlist) Color(0xFFE53935) else AppColors.textPrimary,
                                modifier = Modifier.size(24.dp)
                            )
                        }
                    }
                }
            }

            // Header Section
            HeaderSection(perfume = perfume, matchPercentage = matchPercentage)

            Spacer(modifier = Modifier.height(24.dp))

            // Olfactory Family Section
            OlfactoryFamilySection(perfume = perfume)

            Spacer(modifier = Modifier.height(24.dp))

            // Description Section
            perfume.getLocalizedDescription()?.let { description ->
                if (description.isNotEmpty()) {
                    DescriptionSection(description = description)
                    Spacer(modifier = Modifier.height(24.dp))
                }
            }

            // Olfactory Pyramid Section
            if (hasNotes(perfume)) {
                OlfactoryPyramidSection(perfume = perfume)
                Spacer(modifier = Modifier.height(24.dp))
            }

            // Characteristics Section (Gender, Presence, Duration)
            CharacteristicsSection(perfume = perfume)

            Spacer(modifier = Modifier.height(24.dp))

            // Season and Occasion Section
            SeasonOccasionSection(perfume = perfume)

            Spacer(modifier = Modifier.height(24.dp))

            // Additional Info Section
            AdditionalInfoSection(perfume = perfume)

            // Similar Composition Button (before My Opinion section, like iOS)
            if (onNavigateToSimilarComposition != null) {
                Spacer(modifier = Modifier.height(24.dp))
                SimilarCompositionButton(
                    onClick = { onNavigateToSimilarComposition(perfume.id) }
                )
            }

            // My Opinion Section (only if user has tried this perfume)
            if (currentTried != null) {
                Spacer(modifier = Modifier.height(16.dp))
                HorizontalDivider(
                    modifier = Modifier.padding(horizontal = AppSpacing.screenHorizontal),
                    color = AppColors.textSecondary.copy(alpha = 0.15f)
                )
                Spacer(modifier = Modifier.height(24.dp))
                MyOpinionSection(
                    triedPerfume = currentTried,
                    onEditOpinion = { openOpinion() }
                )
                // A qué perfumes se parece (separado de la opinión, como iOS)
                Spacer(modifier = Modifier.height(12.dp))
                com.jrlabs.baura.ui.screens.library.similarity.SimilarToSection(perfumeKey = perfume.key)
            }

            Spacer(modifier = Modifier.height(32.dp))
        }
    }

    if (library.offerOpinion) {
        AlertDialog(
            onDismissRequest = libraryViewModel::onOpinionPromptHandled,
            title = { Text(stringResource(R.string.home_opinion_title)) },
            text = { Text(stringResource(R.string.detail_opinion_message)) },
            confirmButton = {
                TextButton(onClick = {
                    libraryViewModel.onOpinionPromptHandled()
                    openOpinion()
                }) { Text(stringResource(R.string.home_opinion_confirm), color = AppColors.brandAccent) }
            },
            dismissButton = {
                TextButton(onClick = libraryViewModel::onOpinionPromptHandled) { Text(stringResource(R.string.home_opinion_later)) }
            }
        )
    }
    if (showRemoveTried) {
        // Con opinión se avisa de que se pierde
        val hasOpinion = currentTried?.let { it.rating > 0 || it.notes.isNotBlank() || it.userDuration != null || it.userPresence != null } == true
        AlertDialog(
            onDismissRequest = { showRemoveTried = false },
            title = { Text(stringResource(R.string.detail_remove_tried_title)) },
            text = {
                Text(stringResource(if (hasOpinion) R.string.detail_remove_tried_with_opinion else R.string.detail_remove_tried_message))
            },
            confirmButton = {
                TextButton(onClick = {
                    showRemoveTried = false
                    libraryViewModel.removeFromTried()
                }) { Text(stringResource(R.string.detail_remove_tried_confirm), color = AppColors.feedbackError) }
            },
            dismissButton = { TextButton(onClick = { showRemoveTried = false }) { Text(stringResource(R.string.cancel)) } }
        )
    }
    if (showRemoveWishlist) {
        AlertDialog(
            onDismissRequest = { showRemoveWishlist = false },
            title = { Text(stringResource(R.string.detail_remove_wishlist_title)) },
            text = { Text(stringResource(R.string.detail_remove_wishlist_message)) },
            confirmButton = {
                TextButton(onClick = {
                    showRemoveWishlist = false
                    libraryViewModel.removeFromWishlist()
                }) { Text(stringResource(R.string.detail_remove_wishlist_confirm), color = AppColors.feedbackError) }
            },
            dismissButton = { TextButton(onClick = { showRemoveWishlist = false }) { Text(stringResource(R.string.cancel)) } }
        )
    }
}

@Composable
private fun HeaderSection(perfume: Perfume, matchPercentage: Double?) {
    val context = LocalContext.current

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = AppSpacing.screenHorizontal),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Perfume Image
        Box(
            modifier = Modifier
                .size(240.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(Color.White),
            contentAlignment = Alignment.Center
        ) {
            if (!perfume.imageURL.isNullOrEmpty()) {
                AsyncImage(
                    model = ImageRequest.Builder(context)
                        .data(perfume.imageURL)
                        .size(Size.ORIGINAL)
                        .crossfade(true)
                        .build(),
                    contentDescription = perfume.name,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(16.dp)
                )
            } else {
                Text(
                    text = "\uD83E\uDDF4",
                    fontSize = 64.sp
                )
            }
        }

        Spacer(modifier = Modifier.height(24.dp))

        // Perfume name
        Text(
            text = perfume.name,
            fontFamily = FontFamily.Serif,
            fontSize = 28.sp,
            fontWeight = FontWeight.Normal,
            color = AppColors.textPrimary,
            textAlign = TextAlign.Center
        )

        Spacer(modifier = Modifier.height(4.dp))

        // Brand name (uppercase with letter spacing like iOS)
        Text(
            text = (perfume.brandName.ifEmpty { perfume.brand }).uppercase(),
            fontSize = 14.sp,
            fontWeight = FontWeight.Medium,
            letterSpacing = 2.sp,
            color = AppColors.textSecondary
        )

        // Nota viva (popularity inicial + valoraciones de los usuarios)
        perfume.currentRating?.let { rating ->
            Row(
                modifier = Modifier.padding(top = 4.dp).semantics(mergeDescendants = true) {},
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Filled.Star, contentDescription = null, tint = AppColors.brandAccent, modifier = Modifier.size(12.dp))
                Text(PerfumeRating.format(rating), fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = AppColors.textPrimary)
                val count = perfume.ratingCount ?: 0
                if (count > 0) {
                    Text(pluralStringResource(R.plurals.rating_count, count, count), fontSize = 13.sp, color = AppColors.textSecondary)
                }
            }
        }
    }
}

@Composable
private fun OlfactoryFamilySection(perfume: Perfume) {
    // Pre-compute subfamily names in composable context
    val subfamilyNames = perfume.subfamilies.map { getFamilyDisplayName(it) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = AppSpacing.screenHorizontal),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Separator line
        Box(
            modifier = Modifier
                .width(40.dp)
                .height(1.dp)
                .background(AppColors.textSecondary.copy(alpha = 0.3f))
        )

        Spacer(modifier = Modifier.height(20.dp))

        // Main family
        Text(
            text = getFamilyDisplayName(perfume.family),
            fontFamily = FontFamily.Serif,
            fontSize = 22.sp,
            color = AppColors.textPrimary
        )

        // Subfamilies
        if (subfamilyNames.isNotEmpty()) {
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = subfamilyNames.joinToString(" · "),
                fontSize = 14.sp,
                color = AppColors.textSecondary
            )
        }
    }
}

@Composable
private fun DescriptionSection(description: String) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = AppSpacing.screenHorizontal)
    ) {
        SectionTitle(title = stringResource(R.string.description_section))

        Spacer(modifier = Modifier.height(12.dp))

        Text(
            text = description,
            fontSize = 15.sp,
            fontWeight = FontWeight.Light,
            color = AppColors.textPrimary,
            lineHeight = 24.sp
        )
    }
}

@Composable
private fun OlfactoryPyramidSection(perfume: Perfume) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = AppSpacing.screenHorizontal)
    ) {
        SectionTitle(title = stringResource(R.string.olfactory_pyramid_section))

        Spacer(modifier = Modifier.height(16.dp))

        // Top Notes
        perfume.topNotes?.takeIf { it.isNotEmpty() }?.let { notes ->
            PyramidNoteRow(title = stringResource(R.string.note_top), notes = notes)
            Spacer(modifier = Modifier.height(12.dp))
        }

        // Heart Notes
        perfume.heartNotes?.takeIf { it.isNotEmpty() }?.let { notes ->
            PyramidNoteRow(title = stringResource(R.string.note_heart), notes = notes)
            Spacer(modifier = Modifier.height(12.dp))
        }

        // Base Notes
        perfume.baseNotes?.takeIf { it.isNotEmpty() }?.let { notes ->
            PyramidNoteRow(title = stringResource(R.string.note_base), notes = notes)
        }
    }
}

@Composable
private fun PyramidNoteRow(title: String, notes: List<String>) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.Top
    ) {
        Text(
            text = title,
            fontSize = 15.sp,
            fontWeight = FontWeight.SemiBold,
            color = AppColors.textPrimary,
            modifier = Modifier.width(80.dp)
        )
        Text(
            text = notes.joinToString(", ") { formatNoteName(it) },
            fontSize = 15.sp,
            fontWeight = FontWeight.Light,
            color = AppColors.textSecondary,
            modifier = Modifier.weight(1f)
        )
    }
}

@Composable
private fun CharacteristicsSection(perfume: Perfume) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = AppSpacing.screenHorizontal)
    ) {
        SectionTitle(title = stringResource(R.string.characteristics_section))

        Spacer(modifier = Modifier.height(16.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            CharacteristicItem(
                title = stringResource(R.string.gender_label),
                value = getGenderDisplayName(perfume.gender),
                modifier = Modifier.weight(1f)
            )
            CharacteristicItem(
                title = stringResource(R.string.presence_label),
                value = getPresenceDisplayName(perfume.presence),
                votes = perfume.presenceVoteCount,
                modifier = Modifier.weight(1f)
            )
            CharacteristicItem(
                title = stringResource(R.string.duration_label),
                value = getDurationDisplayName(perfume.duration),
                votes = perfume.durationVoteCount,
                modifier = Modifier.weight(1f)
            )
        }

        Spacer(modifier = Modifier.height(16.dp))

        HorizontalDivider(color = AppColors.textSecondary.copy(alpha = 0.15f))
    }
}

@Composable
private fun CharacteristicItem(title: String, value: String, modifier: Modifier = Modifier, votes: Int = 0) {
    Column(
        horizontalAlignment = Alignment.Start,
        modifier = modifier
    ) {
        Text(
            text = title,
            fontSize = 12.sp,
            fontWeight = FontWeight.Light,
            color = AppColors.textSecondary
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = value,
            fontFamily = FontFamily.Serif,
            fontSize = 16.sp,
            color = AppColors.textPrimary
        )
        // Duración y estela combinan la estimación con los votos de quien lo ha probado
        if (votes > 0) {
            Text(
                text = pluralStringResource(R.plurals.according_to_users, votes, votes),
                fontSize = 11.sp,
                color = AppColors.textSecondary
            )
        }
    }
}

@Composable
private fun SeasonOccasionSection(perfume: Perfume) {
    val hasSeason = perfume.recommendedSeason.isNotEmpty()
    val hasOccasion = perfume.occasion.isNotEmpty()

    if (!hasSeason && !hasOccasion) return

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = AppSpacing.screenHorizontal)
    ) {
        // Season chips
        if (hasSeason) {
            Text(
                text = stringResource(R.string.season_label),
                fontSize = 12.sp,
                fontWeight = FontWeight.Light,
                color = AppColors.textSecondary
            )
            Spacer(modifier = Modifier.height(8.dp))
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(perfume.recommendedSeason) { season ->
                    ChipItem(text = getSeasonDisplayName(season))
                }
            }
            Spacer(modifier = Modifier.height(16.dp))
        }

        // Occasion chips
        if (hasOccasion) {
            Text(
                text = stringResource(R.string.occasion_label),
                fontSize = 12.sp,
                fontWeight = FontWeight.Light,
                color = AppColors.textSecondary
            )
            Spacer(modifier = Modifier.height(8.dp))
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(perfume.occasion) { occasion ->
                    ChipItem(text = getOccasionDisplayName(occasion))
                }
            }
        }
    }
}

@Composable
private fun ChipItem(text: String) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = AppColors.textSecondary.copy(alpha = 0.1f)
    ) {
        Text(
            text = text,
            fontSize = 14.sp,
            color = AppColors.textPrimary,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
        )
    }
}

@Composable
private fun AdditionalInfoSection(perfume: Perfume) {
    val hasInfo = perfume.year != null ||
            !perfume.marketSegment.isNullOrEmpty() ||
            !perfume.region.isNullOrEmpty() ||
            !perfume.price.isNullOrEmpty()

    if (!hasInfo) return

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = AppSpacing.screenHorizontal)
    ) {
        SectionTitle(title = stringResource(R.string.information_section))

        Spacer(modifier = Modifier.height(16.dp))

        perfume.year?.let { year ->
            InfoRow(title = stringResource(R.string.year_label), value = year.toString())
        }

        perfume.marketSegment?.let { segment ->
            if (segment.isNotEmpty()) {
                Spacer(modifier = Modifier.height(12.dp))
                InfoRow(title = stringResource(R.string.segment_label), value = getMarketSegmentDisplayName(segment))
            }
        }

        perfume.region?.let { region ->
            if (region.isNotEmpty()) {
                Spacer(modifier = Modifier.height(12.dp))
                InfoRow(title = stringResource(R.string.origin_label), value = getOriginDisplayName(region))
            }
        }

        perfume.price?.let { price ->
            if (price.isNotEmpty()) {
                Spacer(modifier = Modifier.height(12.dp))
                InfoRow(title = stringResource(R.string.price_range_label), value = getPriceDisplay(price))
            }
        }
    }
}

@Composable
private fun InfoRow(title: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = title,
            fontSize = 14.sp,
            color = AppColors.textSecondary
        )
        Text(
            text = value,
            fontSize = 14.sp,
            fontWeight = FontWeight.Medium,
            color = AppColors.textPrimary
        )
    }
}

@Composable
private fun SectionTitle(title: String) {
    Text(
        text = title,
        fontSize = 11.sp,
        fontWeight = FontWeight.Medium,
        letterSpacing = 2.sp,
        color = AppColors.textSecondary
    )
}

/**
 * My Opinion Section - Shows user's evaluation data
 * Only shown when the user has tried this perfume
 * Matches iOS layout: Rating, Duration, Divider, Occasions (chips), Seasons (chips), Gender, Impressions, Edit button
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun MyOpinionSection(
    triedPerfume: TriedPerfume,
    onEditOpinion: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = AppSpacing.screenHorizontal)
    ) {
        SectionTitle(title = stringResource(R.string.my_opinion_section))

        Spacer(modifier = Modifier.height(16.dp))

        // 1. My Rating with stars (like iOS)
        if (triedPerfume.rating > 0) {
            OpinionRow(
                label = stringResource(R.string.my_rating_label),
                content = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        val starCount = 5
                        val filledStars = (triedPerfume.rating / 2).toInt()
                        val hasHalfStar = (triedPerfume.rating / 2) - filledStars >= 0.5

                        repeat(starCount) { index ->
                            Icon(
                                imageVector = Icons.Default.Star,
                                contentDescription = null,
                                modifier = Modifier.size(20.dp),
                                tint = when {
                                    index < filledStars -> AppColors.brandAccent
                                    index == filledStars && hasHalfStar -> AppColors.brandAccent.copy(alpha = 0.5f)
                                    else -> AppColors.textSecondary.copy(alpha = 0.3f)
                                }
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = String.format("%.1f", triedPerfume.rating),
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Medium,
                            color = AppColors.textPrimary
                        )
                    }
                }
            )
        }

        // 2. Duration
        triedPerfume.userDuration?.takeIf { it.isNotEmpty() }?.let { duration ->
            Spacer(modifier = Modifier.height(12.dp))
            OpinionRow(
                label = stringResource(R.string.my_duration_label),
                value = getUserDurationDisplayName(duration)
            )
        }

        // Divider before chips sections
        Spacer(modifier = Modifier.height(16.dp))
        HorizontalDivider(color = AppColors.textSecondary.copy(alpha = 0.15f))
        Spacer(modifier = Modifier.height(16.dp))

        // 3. Occasions as chips (like iOS)
        triedPerfume.userOccasions?.takeIf { it.isNotEmpty() }?.let { occasions ->
            Text(
                text = stringResource(R.string.my_opinion_occasions),
                fontSize = 14.sp,
                color = AppColors.textSecondary
            )
            Spacer(modifier = Modifier.height(8.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                occasions.forEach { occasion ->
                    OpinionChip(text = getOccasionChipName(occasion))
                }
            }
            Spacer(modifier = Modifier.height(16.dp))
        }

        // 4. Seasons as chips (like iOS)
        if (triedPerfume.userSeasons.isNotEmpty()) {
            Text(
                text = stringResource(R.string.my_opinion_seasons),
                fontSize = 14.sp,
                color = AppColors.textSecondary
            )
            Spacer(modifier = Modifier.height(8.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                triedPerfume.userSeasons.forEach { season ->
                    OpinionChip(text = getSeasonChipName(season))
                }
            }
            Spacer(modifier = Modifier.height(16.dp))
        }

        // 5. Recomendado para (Gender)
        triedPerfume.userGender?.takeIf { it.isNotEmpty() }?.let { gender ->
            OpinionRow(
                label = stringResource(R.string.my_opinion_recommended_for),
                value = getUserGenderDisplayName(gender)
            )
            Spacer(modifier = Modifier.height(16.dp))
        }

        // 6. Impressions/Notes (if user provided) - centered like iOS
        if (triedPerfume.notes.isNotEmpty()) {
            Text(
                text = stringResource(R.string.my_impressions_label),
                fontSize = 12.sp,
                color = AppColors.textSecondary,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = triedPerfume.notes,
                fontSize = 15.sp,
                fontStyle = androidx.compose.ui.text.font.FontStyle.Italic,
                color = AppColors.textPrimary,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(modifier = Modifier.height(16.dp))
        }

        // 7. Edit Opinion Button (like iOS)
        OutlinedButton(
            onClick = onEditOpinion,
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp),
            shape = RoundedCornerShape(12.dp),
            colors = ButtonDefaults.outlinedButtonColors(
                contentColor = AppColors.textSecondary
            ),
            border = androidx.compose.foundation.BorderStroke(
                1.dp,
                AppColors.textSecondary.copy(alpha = 0.3f)
            )
        ) {
            Icon(
                imageVector = Icons.Default.Star,
                contentDescription = null,
                modifier = Modifier.size(18.dp),
                tint = AppColors.textSecondary
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = stringResource(R.string.edit_my_opinion),
                fontSize = 14.sp
            )
        }
    }
}

/**
 * Chip for opinion section (occasions, seasons)
 */
@Composable
private fun OpinionChip(text: String) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = AppColors.textSecondary.copy(alpha = 0.1f)
    ) {
        Text(
            text = text,
            fontSize = 14.sp,
            color = AppColors.textPrimary,
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
        )
    }
}

@Composable
private fun getOccasionChipName(occasion: String): String {
    return when (occasion.lowercase()) {
        "daily_use" -> stringResource(R.string.occasion_daily)
        "office" -> stringResource(R.string.occasion_office)
        "dates" -> stringResource(R.string.occasion_dates)
        "nights" -> stringResource(R.string.occasion_nights)
        "formal_meetings" -> stringResource(R.string.occasion_formal)
        "social_events" -> stringResource(R.string.occasion_social)
        "nature_walks" -> stringResource(R.string.occasion_nature)
        "parties" -> stringResource(R.string.occasion_parties)
        else -> occasion.replace("_", " ").replaceFirstChar { it.uppercase() }
    }
}

@Composable
private fun getSeasonChipName(season: String): String {
    return when (season.lowercase()) {
        "spring" -> stringResource(R.string.season_spring)
        "summer" -> stringResource(R.string.season_summer)
        "autumn", "fall" -> stringResource(R.string.season_autumn)
        "winter" -> stringResource(R.string.season_winter)
        "all" -> stringResource(R.string.my_opinion_all_seasons)
        else -> season.replaceFirstChar { it.uppercase() }
    }
}

@Composable
private fun OpinionRow(
    label: String,
    value: String
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = label,
            fontSize = 14.sp,
            color = AppColors.textSecondary
        )
        Text(
            text = value,
            fontSize = 14.sp,
            fontWeight = FontWeight.Medium,
            color = AppColors.textPrimary
        )
    }
}

@Composable
private fun OpinionRow(
    label: String,
    content: @Composable () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            fontSize = 14.sp,
            color = AppColors.textSecondary
        )
        content()
    }
}

@Composable
private fun OpinionDivider() {
    Spacer(modifier = Modifier.height(12.dp))
    HorizontalDivider(color = AppColors.textSecondary.copy(alpha = 0.1f))
    Spacer(modifier = Modifier.height(12.dp))
}

@Composable
private fun getUserDurationDisplayName(duration: String): String {
    return when (duration.lowercase()) {
        "short" -> stringResource(R.string.duration_short)
        "moderate" -> stringResource(R.string.duration_moderate)
        "long" -> stringResource(R.string.duration_long)
        "very_long" -> stringResource(R.string.duration_very_long)
        else -> duration.replaceFirstChar { it.uppercase() }
    }
}

@Composable
private fun getUserPresenceDisplayName(presence: String): String {
    return when (presence.lowercase()) {
        "intimate" -> stringResource(R.string.presence_intimate)
        "moderate" -> stringResource(R.string.presence_moderate)
        "notable" -> stringResource(R.string.presence_notable)
        "powerful" -> stringResource(R.string.presence_powerful)
        else -> presence.replaceFirstChar { it.uppercase() }
    }
}

@Composable
private fun getUserGenderDisplayName(gender: String): String {
    return when (gender.lowercase()) {
        "male", "masculine" -> stringResource(R.string.gender_masculine)
        "female", "feminine" -> stringResource(R.string.gender_feminine)
        "unisex" -> stringResource(R.string.gender_unisex)
        else -> gender.replaceFirstChar { it.uppercase() }
    }
}

@Composable
private fun getUserPriceDisplayName(price: String): String {
    return when (price.lowercase()) {
        "budget", "$" -> "€"
        "affordable", "$$" -> "€€"
        "moderate", "$$$" -> "€€€"
        "premium", "$$$$" -> "€€€€"
        "luxury", "$$$$$" -> "€€€€€"
        else -> price
    }
}

@Composable
private fun getUserSeasonDisplayName(season: String): String {
    return when (season.lowercase()) {
        "spring" -> stringResource(R.string.season_spring)
        "summer" -> stringResource(R.string.season_summer)
        "autumn", "fall" -> stringResource(R.string.season_autumn)
        "winter" -> stringResource(R.string.season_winter)
        else -> season.replaceFirstChar { it.uppercase() }
    }
}

@Composable
private fun getUserOccasionDisplayName(occasion: String): String {
    return when (occasion.lowercase()) {
        "daily_use" -> stringResource(R.string.occasion_daily)
        "office" -> stringResource(R.string.occasion_office)
        "dates" -> stringResource(R.string.occasion_dates)
        "nights" -> stringResource(R.string.occasion_nights)
        "formal_meetings" -> stringResource(R.string.occasion_formal)
        "social_events" -> stringResource(R.string.occasion_social)
        "nature_walks" -> stringResource(R.string.occasion_nature)
        "parties" -> stringResource(R.string.occasion_parties)
        else -> occasion.replace("_", " ").replaceFirstChar { it.uppercase() }
    }
}

/**
 * Similar Composition Button - navigates to find similar perfumes
 * Styled to match iOS: outlined button with icon, text and chevron
 */
@Composable
private fun SimilarCompositionButton(
    onClick: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = AppSpacing.screenHorizontal)
    ) {
        // iOS-style outlined button
        Surface(
            onClick = onClick,
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp),
            shape = RoundedCornerShape(12.dp),
            color = Color.Transparent,
            border = androidx.compose.foundation.BorderStroke(
                width = 1.dp,
                color = AppColors.brandAccent.copy(alpha = 0.4f)
            )
        ) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Search/target icon
                Icon(
                    painter = androidx.compose.ui.res.painterResource(id = R.drawable.ic_similar_search),
                    contentDescription = null,
                    tint = AppColors.brandAccent,
                    modifier = Modifier.size(20.dp)
                )

                Spacer(modifier = Modifier.width(12.dp))

                // Text
                Text(
                    text = stringResource(R.string.similar_composition_button),
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Normal,
                    color = AppColors.brandAccent,
                    modifier = Modifier.weight(1f)
                )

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
}

// Helper functions
private fun hasNotes(perfume: Perfume): Boolean {
    return !perfume.topNotes.isNullOrEmpty() ||
            !perfume.heartNotes.isNullOrEmpty() ||
            !perfume.baseNotes.isNullOrEmpty()
}

private fun getMatchColor(percentage: Double): Color {
    return when {
        percentage > 80 -> Color(0xFF338855)
        percentage >= 65 -> Color(0xFF4A90D9)
        percentage >= 50 -> Color(0xFFFF9800)
        else -> Color(0xFF9E9E9E)
    }
}

@Composable
private fun getFamilyDisplayName(family: String): String {
    return when (family.lowercase()) {
        "aquatic", "acuaticos" -> stringResource(R.string.family_aquatic)
        "citrus", "citricos" -> stringResource(R.string.family_citrus)
        "floral", "florales" -> stringResource(R.string.family_floral)
        "fruity", "frutales" -> stringResource(R.string.family_fruity)
        "gourmand" -> stringResource(R.string.family_gourmand)
        "green", "verdes" -> stringResource(R.string.family_green)
        "oriental", "orientales" -> stringResource(R.string.family_oriental)
        "spicy", "especiados" -> stringResource(R.string.family_spicy)
        "woody", "amaderados" -> stringResource(R.string.family_woody)
        else -> family.replaceFirstChar { it.uppercase() }
    }
}

private fun formatNoteName(note: String): String {
    return note.replace("_", " ").replaceFirstChar { it.uppercase() }
}

@Composable
private fun getPresenceDisplayName(presence: String?): String {
    // Sin dato no se inventa uno
    if (presence.isNullOrEmpty()) return stringResource(R.string.not_specified)
    return when (presence.lowercase()) {
        "intimate" -> stringResource(R.string.presence_intimate)
        "moderate" -> stringResource(R.string.presence_moderate)
        "notable" -> stringResource(R.string.presence_notable)
        "powerful" -> stringResource(R.string.presence_powerful)
        else -> presence.replaceFirstChar { it.uppercase() }
    }
}

@Composable
private fun getDurationDisplayName(duration: String?): String {
    if (duration.isNullOrEmpty()) return stringResource(R.string.not_specified)
    return when (duration.lowercase()) {
        "short" -> stringResource(R.string.duration_short)
        "moderate" -> stringResource(R.string.duration_moderate)
        "long" -> stringResource(R.string.duration_long)
        "very_long" -> stringResource(R.string.duration_very_long)
        else -> duration.replaceFirstChar { it.uppercase() }
    }
}

@Composable
private fun getGenderDisplayName(gender: String): String {
    return when (gender.lowercase()) {
        "male", "masculine" -> stringResource(R.string.gender_masculine)
        "female", "feminine" -> stringResource(R.string.gender_feminine)
        "unisex" -> stringResource(R.string.gender_unisex)
        else -> gender.ifEmpty { stringResource(R.string.gender_unisex) }.replaceFirstChar { it.uppercase() }
    }
}

@Composable
private fun getSeasonDisplayName(season: String): String {
    return when (season.lowercase()) {
        "spring" -> stringResource(R.string.season_spring)
        "summer" -> stringResource(R.string.season_summer)
        "autumn", "fall" -> stringResource(R.string.season_autumn)
        "winter" -> stringResource(R.string.season_winter)
        else -> season.replaceFirstChar { it.uppercase() }
    }
}

@Composable
private fun getOccasionDisplayName(occasion: String): String {
    return when (occasion.lowercase()) {
        "daily_use" -> stringResource(R.string.occasion_daily)
        "office" -> stringResource(R.string.occasion_office)
        "dates" -> stringResource(R.string.occasion_dates)
        "nights" -> stringResource(R.string.occasion_nights)
        "formal_meetings" -> stringResource(R.string.occasion_formal)
        "social_events" -> stringResource(R.string.occasion_social)
        "nature_walks" -> stringResource(R.string.occasion_nature)
        "parties" -> stringResource(R.string.occasion_parties)
        else -> occasion.replace("_", " ").replaceFirstChar { it.uppercase() }
    }
}

@Composable
private fun getMarketSegmentDisplayName(segment: String): String {
    return when (segment.lowercase()) {
        "mainstream" -> stringResource(R.string.segment_mainstream)
        "designer" -> stringResource(R.string.segment_designer)
        "niche" -> stringResource(R.string.segment_niche)
        "indie" -> stringResource(R.string.segment_indie)
        else -> segment.replaceFirstChar { it.uppercase() }
    }
}

/** Origen traducido (los mismos textos que el filtro de Explorar); antes salía "European" en español */
@Composable
private fun getOriginDisplayName(region: String): String {
    return when (region.lowercase()) {
        "european" -> stringResource(R.string.filter_origin_european)
        "american" -> stringResource(R.string.filter_origin_american)
        "arabian" -> stringResource(R.string.filter_origin_arabian)
        "asian" -> stringResource(R.string.filter_origin_asian)
        else -> region.replaceFirstChar { it.uppercase() }
    }
}

private fun getPriceDisplay(price: String): String {
    return when (price.lowercase()) {
        "budget", "$" -> "€"
        "affordable", "$$" -> "€€"
        "moderate", "$$$" -> "€€€"
        "premium", "$$$$" -> "€€€€"
        "luxury", "$$$$$" -> "€€€€€"
        else -> price
    }
}
