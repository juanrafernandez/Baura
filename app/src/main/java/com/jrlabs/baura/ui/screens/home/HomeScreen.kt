package com.jrlabs.baura.ui.screens.home

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import com.jrlabs.baura.R
import com.jrlabs.baura.data.model.UnifiedProfile
import com.jrlabs.baura.domain.home.DailyPerfumeStore
import com.jrlabs.baura.ui.screens.search.PerfumeQuickSearchSheet
import com.jrlabs.baura.ui.screens.search.PerfumeSearchButton
import com.jrlabs.baura.ui.screens.search.PerfumeSearchTip
import com.jrlabs.baura.ui.components.feedback.ShimmerBox
import com.jrlabs.baura.ui.components.feedback.ShimmerCircle
import com.jrlabs.baura.ui.components.feedback.ShimmerTextLine
import com.jrlabs.baura.ui.components.feedback.ShimmerRowItem
import androidx.compose.ui.draw.clip
import com.jrlabs.baura.ui.theme.*
import java.util.Calendar

/**
 * HomeScreen - Inicio. Equivalente a HomeTabView.swift:
 * - saludo;
 * - "Tu perfume de hoy": elegido entre las recomendaciones de los perfiles, con reacciones rápidas
 *   (Me interesa, Ya lo conozco, No es para mí) y deshacer; hasta 3 al día;
 * - segunda fila: un perfume de la lista de deseos y una novedad;
 * - portada para quien aún no tiene perfil.
 */
@Composable
fun HomeScreen(
    onNavigateToPerfumeDetail: (String) -> Unit,
    onNavigateToGiftRecommendation: () -> Unit,
    onNavigateToTest: () -> Unit = {},
    onNavigateToEvaluation: (String, Boolean) -> Unit = { _, _ -> },
    viewModel: HomeViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsState()
    val showSearchTip by viewModel.showSearchTip.collectAsState()
    var isPresentingSearch by remember { mutableStateOf(false) }

    // Solo perfiles personales (sin los de regalo), por orden
    val personalProfiles = uiState.profiles
        .filter { it.profileType.equals("personal", ignoreCase = true) }
        .sortedBy { it.order }

    // "Añadir mi opinión": abre la valoración del perfume ya marcado como probado
    LaunchedEffect(uiState.evaluationToOpen) {
        uiState.evaluationToOpen?.let {
            viewModel.onEvaluationOpened()
            onNavigateToEvaluation(it, true)
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.White)
            .background(
                brush = Brush.verticalGradient(
                    colors = listOf(Color(0xFFE8D9C0), Color(0xFFF2E9DC), Color(0xFFFFFFFF)),
                    startY = 0f,
                    endY = 800f
                )
            )
    ) {
        Box(modifier = Modifier.fillMaxSize().statusBarsPadding()) {
            when {
                // Nunca la portada antes de saber si hay perfiles
                !uiState.hasLoadedProfiles && personalProfiles.isEmpty() -> HomeLoadingSkeleton()
                uiState.error != null && personalProfiles.isEmpty() -> HomeErrorView(
                    message = uiState.error ?: "",
                    onRetry = { viewModel.refresh() }
                )
                else -> HomeDailyContent(
                    uiState = uiState,
                    personalProfiles = personalProfiles,
                    viewModel = viewModel,
                    onNavigateToPerfumeDetail = onNavigateToPerfumeDetail,
                    onNavigateToTest = onNavigateToTest
                )
            }

            // Búsqueda flotante abajo a la derecha, al alcance del pulgar
            if (uiState.hasLoadedProfiles || personalProfiles.isNotEmpty()) {
                Column(
                    modifier = Modifier.align(Alignment.BottomEnd).padding(end = 20.dp, bottom = 16.dp),
                    horizontalAlignment = Alignment.End,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    if (showSearchTip) {
                        PerfumeSearchTip(onDismiss = viewModel::onSearchTipSeen)
                    }
                    PerfumeSearchButton(onClick = {
                        viewModel.onSearchTipSeen()
                        isPresentingSearch = true
                    })
                }
            }

            uiState.pendingUndo?.let { undo ->
                UndoToast(
                    message = stringResource(undo.messageRes),
                    onUndo = { viewModel.onUndo(undo.id) },
                    modifier = Modifier.align(Alignment.BottomStart).padding(start = 20.dp, bottom = 24.dp)
                )
            }
        }
    }

    HomeDialogs(uiState, viewModel)

    if (isPresentingSearch) {
        PerfumeQuickSearchSheet(
            onDismiss = { isPresentingSearch = false },
            onOpenPerfume = { metadata ->
                isPresentingSearch = false
                onNavigateToPerfumeDetail(metadata.key.ifEmpty { metadata.id })
            }
        )
    }
}

@Composable
private fun HomeDailyContent(
    uiState: HomeUiState,
    personalProfiles: List<UnifiedProfile>,
    viewModel: HomeViewModel,
    onNavigateToPerfumeDetail: (String) -> Unit,
    onNavigateToTest: () -> Unit
) {
    val content = uiState.content
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = AppSpacing.screenHorizontal)
            // Espacio para que el botón flotante de búsqueda no tape el final
            .padding(bottom = 32.dp + 80.dp),
        verticalArrangement = Arrangement.spacedBy(24.dp)
    ) {
        GreetingSection(
            userName = uiState.userName?.takeIf { it.isNotBlank() },
            modifier = Modifier.padding(top = 16.dp)
        )

        // "Tu perfume de hoy": portada sin perfil, hecho por hoy, tarjeta, hueco mientras carga el catálogo o aviso
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            SectionHeader(stringResource(R.string.home_daily_title))
            val pick = content.dailyPick
            val perfume = content.dailyPerfume
            when {
                personalProfiles.isEmpty() -> DailyPerfumeEmptyCard(
                    showcase = uiState.showcase,
                    onCreateProfile = onNavigateToTest
                )
                uiState.reactionsToday >= DailyPerfumeStore.PER_DAY -> DailyPerfumeDoneCard()
                pick != null && perfume != null -> AnimatedContent(
                    targetState = perfume,
                    contentKey = { it.key },
                    transitionSpec = { (fadeIn() + scaleIn(initialScale = 0.96f)) togetherWith fadeOut() },
                    label = "dailyPerfume"
                ) { shown ->
                    DailyPerfumeCard(
                        perfume = shown,
                        profileName = pick.profile.name,
                        matchPercentage = pick.recommendation.matchPercentage,
                        isInWishlist = content.isDailyInWishlist,
                        onTap = { onNavigateToPerfumeDetail(shown.key.ifEmpty { shown.id }) },
                        onInterested = viewModel::onInterested,
                        onKnown = viewModel::onKnown,
                        onNotForMe = viewModel::onNotForMe
                    )
                }
                uiState.catalogFailed -> Column(
                    modifier = Modifier.fillMaxWidth()
                        .background(Color.White.copy(alpha = 0.6f), RoundedCornerShape(24.dp))
                        .padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        stringResource(R.string.home_catalog_error),
                        fontFamily = FontFamily.Serif,
                        fontSize = 15.sp,
                        color = AppColors.textSecondary,
                        textAlign = TextAlign.Center
                    )
                    TextButton(onClick = viewModel::retryCatalog) {
                        Text(stringResource(R.string.retry), color = AppColors.accentGoldDark)
                    }
                }
                // Mientras se prepara el catálogo o el contenido: hueco visible con indicador, nunca un aviso falso
                !uiState.isCatalogReady || !uiState.isContentReady -> Box(
                    Modifier.fillMaxWidth().height(320.dp)
                        .background(Color.White.copy(alpha = 0.6f), RoundedCornerShape(24.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator(
                        color = AppColors.brandAccent,
                        strokeWidth = 2.dp,
                        modifier = Modifier.size(28.dp)
                    )
                }
                else -> Text(
                    stringResource(R.string.home_no_recommendations),
                    fontFamily = FontFamily.Serif,
                    fontSize = 15.sp,
                    color = AppColors.textSecondary,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth()
                        .background(Color.White.copy(alpha = 0.6f), RoundedCornerShape(24.dp))
                        .padding(24.dp)
                )
            }
        }

        // Segunda fila: dos columnas; si solo hay una de las dos, ocupa todo el ancho
        val wishlist = content.wishlistHighlight
        val novelty = content.noveltyHighlight
        if (wishlist != null || novelty != null) {
            val isWide = wishlist == null || novelty == null
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.Top) {
                if (wishlist != null) {
                    HomeHighlightTile(
                        label = stringResource(R.string.home_from_wishlist),
                        perfume = wishlist,
                        match = content.wishlistMatch,
                        notes = if (isWide) viewModel.mainNotes(wishlist) else null,
                        isWide = isWide,
                        onTap = { onNavigateToPerfumeDetail(wishlist.key.ifEmpty { wishlist.id }) },
                        modifier = Modifier.weight(1f)
                    )
                }
                if (novelty != null) {
                    HomeHighlightTile(
                        label = stringResource(R.string.home_new_release),
                        perfume = novelty,
                        match = content.noveltyMatch,
                        notes = if (isWide) viewModel.mainNotes(novelty) else null,
                        isWide = isWide,
                        onTap = { onNavigateToPerfumeDetail(novelty.key.ifEmpty { novelty.id }) },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }
}

/** Primer "No es para mí" y propuesta de opinar tras "Ya lo conozco" */
@Composable
private fun HomeDialogs(uiState: HomeUiState, viewModel: HomeViewModel) {
    uiState.dismissToConfirm?.let { pick ->
        AlertDialog(
            onDismissRequest = viewModel::onDismissCancelled,
            title = { Text(stringResource(R.string.home_dismiss_title)) },
            text = { Text(stringResource(R.string.home_dismiss_message, pick.profile.name)) },
            confirmButton = {
                TextButton(onClick = viewModel::onDismissConfirmed) {
                    Text(stringResource(R.string.home_dismiss_confirm), color = AppColors.feedbackError)
                }
            },
            dismissButton = {
                TextButton(onClick = viewModel::onDismissCancelled) { Text(stringResource(R.string.cancel)) }
            }
        )
    }
    if (uiState.dismissToConfirm == null) {
        uiState.perfumeForOpinion?.let {
            AlertDialog(
                onDismissRequest = viewModel::onOpinionDeclined,
                title = { Text(stringResource(R.string.home_opinion_title)) },
                text = { Text(stringResource(R.string.home_opinion_message)) },
                confirmButton = {
                    TextButton(onClick = viewModel::onOpinionAccepted) {
                        Text(stringResource(R.string.home_opinion_confirm), color = AppColors.brandAccent)
                    }
                },
                dismissButton = {
                    TextButton(onClick = viewModel::onOpinionDeclined) { Text(stringResource(R.string.home_opinion_later)) }
                }
            )
        }
    }
}

/**
 * GreetingSection - Time-based greeting
 * Equivalent to GreetingSection.swift
 */
@Composable
private fun GreetingSection(
    userName: String?,
    modifier: Modifier = Modifier
) {
    val greeting = getGreetingMessage(userName)

    Text(
        text = greeting,
        fontSize = 18.sp,
        fontFamily = FontFamily.Serif,
        color = AppColors.textSecondary,
        modifier = modifier.fillMaxWidth()
    )
}

/** Sin nombre todavía (el documento del usuario aún no ha llegado): saludo sin nombre, nunca "Usuario" */
@Composable
private fun getGreetingMessage(userName: String?): String {
    val hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
    if (userName == null) {
        return when (hour) {
            in 6..11 -> stringResource(R.string.greeting_morning_no_name)
            in 12..17 -> stringResource(R.string.greeting_afternoon_no_name)
            else -> stringResource(R.string.greeting_evening_no_name)
        }
    }
    val capitalizedName = userName.replaceFirstChar { it.uppercase() }

    return when (hour) {
        in 6..11 -> stringResource(R.string.greeting_morning, capitalizedName)
        in 12..17 -> stringResource(R.string.greeting_afternoon, capitalizedName)
        else -> stringResource(R.string.greeting_evening, capitalizedName)
    }
}

/**
 * Loading skeleton with shimmer animation
 * Equivalent to iOS shimmer loading effect
 */
@Composable
private fun HomeLoadingSkeleton() {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = AppSpacing.screenHorizontal)
            .padding(top = AppSpacing.spacing16)
    ) {
        // Greeting skeleton with shimmer
        ShimmerTextLine(
            modifier = Modifier.width(180.dp),
            height = 24.dp
        )

        Spacer(modifier = Modifier.height(8.dp))

        ShimmerTextLine(
            modifier = Modifier.width(140.dp),
            height = 20.dp
        )

        Spacer(modifier = Modifier.height(24.dp))

        // Profile card skeleton with shimmer
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(500.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(Color.White.copy(alpha = 0.8f))
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(24.dp)
            ) {
                // Profile title shimmer
                ShimmerTextLine(
                    modifier = Modifier.width(120.dp),
                    height = 32.dp
                )

                Spacer(modifier = Modifier.height(8.dp))

                ShimmerTextLine(
                    modifier = Modifier.width(180.dp),
                    height = 14.dp
                )

                Spacer(modifier = Modifier.height(24.dp))

                // Section title
                ShimmerTextLine(
                    modifier = Modifier.width(100.dp),
                    height = 12.dp
                )

                Spacer(modifier = Modifier.height(16.dp))

                // Perfume list items with shimmer
                repeat(4) {
                    ShimmerRowItem(imageSize = 60.dp)
                    if (it < 3) {
                        Spacer(modifier = Modifier.height(8.dp))
                    }
                }

                Spacer(modifier = Modifier.weight(1f))

                // Button placeholder
                ShimmerBox(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp),
                    shape = RoundedCornerShape(12.dp)
                )
            }
        }
    }
}

/**
 * Error view
 */
@Composable
private fun HomeErrorView(
    message: String,
    onRetry: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = AppSpacing.screenHorizontal)
            .padding(top = 60.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = "⚠️",
            fontSize = 60.sp
        )

        Spacer(modifier = Modifier.height(24.dp))

        Text(
            text = stringResource(R.string.error_loading_profiles),
            fontSize = 20.sp,
            fontFamily = FontFamily.Serif,
            color = AppColors.textPrimary
        )

        Spacer(modifier = Modifier.height(12.dp))

        Text(
            text = message,
            fontSize = 16.sp,
            color = AppColors.textSecondary,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(horizontal = 40.dp)
        )

        Spacer(modifier = Modifier.height(24.dp))

        Button(
            onClick = onRetry,
            colors = ButtonDefaults.buttonColors(
                containerColor = AppColors.brandAccent
            )
        ) {
            Text(stringResource(R.string.retry))
        }

        Spacer(modifier = Modifier.weight(1f))
    }
}

