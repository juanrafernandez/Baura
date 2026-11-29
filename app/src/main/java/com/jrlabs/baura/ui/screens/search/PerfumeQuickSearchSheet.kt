package com.jrlabs.baura.ui.screens.search

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Cancel
import androidx.compose.material.icons.outlined.CameraAlt
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import coil.compose.AsyncImage
import com.jrlabs.baura.R
import com.jrlabs.baura.data.model.PerfumeMetadata
import com.jrlabs.baura.ui.theme.*

/*
 * Búsqueda rápida de Inicio, en una hoja inferior. Equivale a PerfumeQuickSearchView.swift:
 * recogida muestra el campo de texto (y la cámara, cuando está disponible); al tocar el campo se abre
 * a pantalla completa con los recientes, los resultados o un aviso.
 */

private val ChampagneTop = Color(0xFFE8D9C0)
private val ChampagneBottom = Color(0xFFF7F1E8)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PerfumeQuickSearchSheet(
    onDismiss: () -> Unit,
    onOpenPerfume: (PerfumeMetadata) -> Unit,
    viewModel: PerfumeQuickSearchViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsState()
    // Sin estado intermedio: recogida la hoja mide lo que su contenido y al escribir ocupa toda la pantalla
    // (en iOS, con dos alturas fijas; aquí, al bajarla se cierra)
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val focusRequester = remember { FocusRequester() }
    val focusManager = LocalFocusManager.current
    val keyboard = LocalSoftwareKeyboardController.current
    var isExpanded by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { viewModel.onSheetOpened() }
    val canScan = isScannerSupported(LocalContext.current)
    var isPresentingScanner by remember { mutableStateOf(false) }
    // "Escribirlo" desde el escáner: al cerrarlo se enfoca el campo
    var focusFieldAfterScanner by remember { mutableStateOf(false) }
    val startScanner = {
        focusManager.clearFocus()
        isPresentingScanner = true
    }

    val open = { metadata: PerfumeMetadata ->
        viewModel.onOpen(metadata)
        keyboard?.hide()
        onOpenPerfume(metadata)
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = RoundedCornerShape(topStart = 32.dp, topEnd = 32.dp),
        containerColor = ChampagneTop,
        dragHandle = { BottomSheetDefaults.DragHandle(color = AppColors.textSecondary.copy(alpha = 0.4f)) }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .then(if (isExpanded) Modifier.fillMaxHeight() else Modifier)
                // Mismo fondo champán que Inicio, en lugar del gris del sistema
                .background(Brush.verticalGradient(listOf(ChampagneTop, ChampagneBottom)))
                .imePadding()
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, top = 16.dp, bottom = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                SearchField(
                    query = uiState.query,
                    onQueryChange = viewModel::onQueryChange,
                    focusRequester = focusRequester,
                    onFocused = { isExpanded = true },
                    // Abierta a pantalla completa, la cámara sigue a mano dentro del campo
                    onScan = if (isExpanded && canScan && uiState.isReady) startScanner else null,
                    modifier = Modifier.weight(1f)
                )
                if (isExpanded) {
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.size(44.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.7f))
                    ) {
                        Icon(Icons.Filled.Close, contentDescription = stringResource(R.string.search_close),
                            tint = AppColors.textPrimary, modifier = Modifier.size(18.dp))
                    }
                }
            }

            AnimatedContent(
                targetState = isExpanded,
                transitionSpec = { fadeIn() togetherWith fadeOut() },
                label = "quickSearch"
            ) { expanded ->
                if (expanded) {
                    ExpandedContent(
                        uiState = uiState,
                        onOpen = open,
                        onClearRecents = viewModel::clearRecents,
                        onBackgroundTap = { focusManager.clearFocus() }
                    )
                } else if (canScan) {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(top = 8.dp, bottom = 40.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Box(
                            Modifier.size(68.dp).clip(CircleShape)
                                .background(AppColors.brandAccent.copy(alpha = if (uiState.isReady) 1f else 0.5f))
                                .clickable(enabled = uiState.isReady, onClick = startScanner),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Outlined.CameraAlt, contentDescription = stringResource(R.string.search_scan_bottle),
                                tint = Color.White, modifier = Modifier.size(28.dp))
                        }
                        Spacer(Modifier.height(8.dp))
                        Text(stringResource(R.string.search_scan_bottle), style = AppTypography.labelSmall, color = AppColors.textSecondary)
                    }
                } else {
                    // Sin cámara: el mismo aviso que iOS cuando el dispositivo no puede escanear
                    Text(
                        stringResource(R.string.search_similar_hint),
                        fontFamily = FontFamily.Serif,
                        fontSize = 14.sp,
                        color = AppColors.textSecondary,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 32.dp).padding(top = 8.dp, bottom = 48.dp)
                    )
                }
            }
        }
    }

    ScannerHost(
        show = isPresentingScanner,
        viewModel = viewModel,
        onFound = { metadata ->
            isPresentingScanner = false
            open(metadata)
        },
        onClose = { isPresentingScanner = false },
        onTypeInstead = {
            isPresentingScanner = false
            focusFieldAfterScanner = true
        }
    )

    LaunchedEffect(focusFieldAfterScanner) {
        if (focusFieldAfterScanner) {
            focusFieldAfterScanner = false
            focusRequester.requestFocus()
        }
    }
}

@Composable
private fun ScannerHost(
    show: Boolean,
    viewModel: PerfumeQuickSearchViewModel,
    onFound: (PerfumeMetadata) -> Unit,
    onClose: () -> Unit,
    onTypeInstead: () -> Unit
) {
    val matcher = viewModel.matcher
    if (show && matcher != null) {
        PerfumeTextScanner(matcher = matcher, onFound = onFound, onClose = onClose, onTypeInstead = onTypeInstead)
    }
}

@Composable
private fun SearchField(
    query: String,
    onQueryChange: (String) -> Unit,
    focusRequester: FocusRequester,
    onFocused: () -> Unit,
    onScan: (() -> Unit)?,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .height(50.dp)
            .shadow(4.dp, CircleShape, ambientColor = Color.Black.copy(alpha = 0.06f), spotColor = Color.Black.copy(alpha = 0.06f))
            .clip(CircleShape)
            .background(Color.White.copy(alpha = 0.85f))
            .clickable { focusRequester.requestFocus() }
            .padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(Icons.Filled.Search, contentDescription = null, tint = AppColors.textSecondary, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(8.dp))
        Box(Modifier.weight(1f)) {
            if (query.isEmpty()) {
                Text(stringResource(R.string.search_field_hint), style = AppTypography.bodyLarge, color = AppColors.textSecondary)
            }
            BasicTextField(
                value = query,
                onValueChange = onQueryChange,
                singleLine = true,
                textStyle = AppTypography.bodyLarge.copy(color = AppColors.textPrimary),
                cursorBrush = SolidColor(AppColors.brandAccent),
                keyboardOptions = KeyboardOptions(
                    capitalization = KeyboardCapitalization.None,
                    autoCorrectEnabled = false,
                    imeAction = ImeAction.Search
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .focusRequester(focusRequester)
                    .onFocusChanged { if (it.isFocused) onFocused() }
            )
        }
        if (query.isNotEmpty()) {
            Icon(
                Icons.Filled.Cancel,
                contentDescription = stringResource(R.string.search_clear),
                tint = AppColors.textSecondary.copy(alpha = 0.6f),
                modifier = Modifier.size(20.dp).clickable { onQueryChange("") }
            )
        } else if (onScan != null) {
            Icon(
                Icons.Outlined.CameraAlt,
                contentDescription = stringResource(R.string.search_scan_bottle),
                tint = AppColors.brandAccent,
                modifier = Modifier.size(22.dp).clickable(onClick = onScan)
            )
        }
    }
}

@Composable
private fun ExpandedContent(
    uiState: QuickSearchUiState,
    onOpen: (PerfumeMetadata) -> Unit,
    onClearRecents: () -> Unit,
    onBackgroundTap: () -> Unit
) {
    when {
        uiState.trimmedQuery.isEmpty() && uiState.recents.isEmpty() -> EmptyState(
            title = stringResource(R.string.search_empty_title),
            message = stringResource(R.string.search_similar_hint),
            onTap = onBackgroundTap
        )
        uiState.trimmedQuery.isEmpty() -> PerfumeList(uiState.recents, onOpen) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(stringResource(R.string.search_recent), fontFamily = FontFamily.Serif, fontSize = 13.sp,
                    letterSpacing = 2.sp, color = AppColors.textSecondary)
                Spacer(Modifier.weight(1f))
                Text(stringResource(R.string.search_clear), style = AppTypography.labelSmall, color = AppColors.brandAccent,
                    modifier = Modifier.clickable(onClick = onClearRecents).padding(8.dp))
            }
        }
        !uiState.isReady -> Box(Modifier.fillMaxWidth().padding(top = 48.dp), contentAlignment = Alignment.TopCenter) {
            CircularProgressIndicator(color = AppColors.brandAccent)
        }
        uiState.results.isEmpty() -> EmptyState(
            title = stringResource(R.string.search_no_results_title),
            message = stringResource(R.string.search_no_results_message),
            onTap = onBackgroundTap
        )
        else -> PerfumeList(uiState.results, onOpen) {}
    }
}

@Composable
private fun EmptyState(title: String, message: String, onTap: () -> Unit) {
    Column(
        modifier = Modifier.fillMaxSize().clickable(onClick = onTap, indication = null,
            interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() })
            .padding(horizontal = 40.dp).padding(top = 48.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            Modifier.size(88.dp).clip(CircleShape).background(AppColors.brandAccent.copy(alpha = 0.12f)),
            contentAlignment = Alignment.Center
        ) {
            PerfumeSearchGlyph(color = AppColors.brandAccent, modifier = Modifier.size(40.dp))
        }
        Spacer(Modifier.height(16.dp))
        Text(title, style = AppTypography.titleLarge, color = AppColors.textPrimary, textAlign = TextAlign.Center)
        Spacer(Modifier.height(16.dp))
        Text(message, fontFamily = FontFamily.Serif, fontSize = 14.sp, color = AppColors.textSecondary, textAlign = TextAlign.Center)
    }
}

@Composable
private fun PerfumeList(perfumes: List<PerfumeMetadata>, onOpen: (PerfumeMetadata) -> Unit, header: @Composable () -> Unit) {
    LazyColumn(modifier = Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 24.dp)) {
        item { header() }
        items(perfumes, key = { it.key }) { metadata ->
            Row(
                modifier = Modifier.fillMaxWidth().clickable { onOpen(metadata) }.padding(horizontal = 20.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                AsyncImage(
                    model = metadata.imageURL,
                    contentDescription = null,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.size(56.dp).clip(RoundedCornerShape(12.dp)).background(Color.White)
                )
                Spacer(Modifier.width(16.dp))
                Column(Modifier.weight(1f)) {
                    Text(metadata.toPerfume().brandName.uppercase(), style = AppTypography.overline, letterSpacing = 1.5.sp,
                        color = AppColors.textSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Spacer(Modifier.height(4.dp))
                    Text(metadata.name, style = AppTypography.titleSmall, color = AppColors.textPrimary,
                        maxLines = 2, overflow = TextOverflow.Ellipsis)
                }
            }
        }
    }
}

// MARK: - Botón flotante de Inicio

/** Frasco con una lupa sobre dorado. Equivale a PerfumeSearchButton.swift */
@Composable
fun PerfumeSearchButton(onClick: () -> Unit, modifier: Modifier = Modifier) {
    val label = stringResource(R.string.search_button)
    Box(
        modifier = modifier
            .size(64.dp)
            .shadow(14.dp, CircleShape, ambientColor = AppColors.brandAccent.copy(alpha = 0.35f), spotColor = AppColors.brandAccent.copy(alpha = 0.35f))
            .clip(CircleShape)
            .background(AppColors.brandAccent)
            .clickable(onClick = onClick)
            .semantics { contentDescription = label },
        contentAlignment = Alignment.Center
    ) {
        PerfumeSearchGlyph(color = Color.White, modifier = Modifier.size(32.dp))
    }
}

/** Consejo de la primera vez, encima del botón (PerfumeSearchTip en iOS) */
@Composable
fun PerfumeSearchTip(onDismiss: () -> Unit, modifier: Modifier = Modifier) {
    Row(
        modifier = modifier
            .widthIn(max = 300.dp)
            .shadow(8.dp, RoundedCornerShape(16.dp))
            .clip(RoundedCornerShape(16.dp))
            .background(Color.White)
            .clickable(onClick = onDismiss)
            .padding(16.dp)
    ) {
        PerfumeSearchGlyph(color = AppColors.brandAccent, modifier = Modifier.size(28.dp))
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(stringResource(R.string.search_tip_title), style = AppTypography.titleSmall, color = AppColors.textPrimary)
            Spacer(Modifier.height(4.dp))
            Text(stringResource(R.string.search_tip_message), style = AppTypography.bodySmall, color = AppColors.textSecondary)
        }
        Icon(Icons.Filled.Close, contentDescription = stringResource(R.string.search_close),
            tint = AppColors.textSecondary, modifier = Modifier.size(16.dp))
    }
}

/**
 * Frasco de perfume relleno con una lupa delante, en una cuadrícula de 28 puntos (PerfumeSearchGlyph.swift).
 * El hueco alrededor de la lupa y el reflejo se recortan con [BlendMode.DstOut] en una capa propia.
 */
@Composable
fun PerfumeSearchGlyph(color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier.graphicsLayer(compositingStrategy = CompositingStrategy.Offscreen)) {
        val unit = minOf(size.width, size.height) / 28f
        fun roundRect(x: Float, y: Float, w: Float, h: Float, r: Float, c: Color = color, blend: BlendMode = BlendMode.SrcOver) =
            drawRoundRect(c, Offset(x * unit, y * unit), Size(w * unit, h * unit), CornerRadius(r * unit), blendMode = blend)

        // Frasco: tapón, cuello y cuerpo
        roundRect(9f, 1f, 10f, 5f, 1.4f)
        roundRect(11.5f, 5.5f, 5f, 3f, 0f)
        roundRect(5f, 8f, 17f, 19f, 3.5f)

        val center = Offset(19 * unit, 19 * unit)
        val radius = 4.3f * unit
        val lineWidth = 2 * unit
        val handleStart = Offset(center.x + radius * 0.75f, center.y + radius * 0.75f)
        val handleEnd = Offset(26 * unit, 26 * unit)

        // Hueco alrededor de la lupa y reflejo del cristal del frasco
        val gap = 1.5f * unit
        drawCircle(Color.Black, radius + lineWidth / 2 + gap, center, blendMode = BlendMode.DstOut)
        drawLine(Color.Black, handleStart, handleEnd, 2.4f * unit + gap * 2, StrokeCap.Round, blendMode = BlendMode.DstOut)
        roundRect(8f, 11f, 1.8f, 6.5f, 0.9f, Color.Black, BlendMode.DstOut)

        // Lupa
        drawCircle(color, radius, center, style = Stroke(lineWidth))
        drawLine(color, handleStart, handleEnd, 2.4f * unit, StrokeCap.Round)
    }
}
