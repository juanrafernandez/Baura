package com.jrlabs.baura.ui.screens.home

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.PopupProperties
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.jrlabs.baura.R
import com.jrlabs.baura.data.model.PerfumeMetadata
import com.jrlabs.baura.domain.home.HomeHighlights
import com.jrlabs.baura.ui.theme.*
import com.jrlabs.baura.utils.getLocalizedFamilyName

/*
 * Tarjetas de Inicio, equivalentes a DailyPerfumeCard.swift: marfil opaco y la foto fundida con él
 * (el blanco de la foto toma el color de la tarjeta), sin recuadro blanco.
 */

private val CardShape = RoundedCornerShape(24.dp)
private const val MIN_LABEL_SCALE = 0.8f

private fun Modifier.ivoryCard(elevation: Dp = 10.dp) = this
    .shadow(elevation, CardShape, ambientColor = Color.Black.copy(alpha = 0.08f), spotColor = Color.Black.copy(alpha = 0.08f))
    .clip(CardShape)
    .background(AppColors.surfaceIvory)

/** Nombre de la marca para mostrar ("french_avenue" → "French Avenue" si no viene el nombre) */
internal fun PerfumeMetadata.displayBrand(): String = toPerfume().brandName

/**
 * Foto del perfume multiplicada por el marfil: el fondo blanco de la foto se funde con la tarjeta.
 * Compose no mezcla la imagen con lo que hay detrás como `.blendMode(.multiply)` de iOS, así que el fondo
 * de la tarjeta debe ser marfil liso (sin el foco blanco de iOS) para que no se vea el recuadro de la foto.
 */
@Composable
private fun PerfumePhoto(perfume: PerfumeMetadata, modifier: Modifier = Modifier) {
    AsyncImage(
        model = ImageRequest.Builder(LocalContext.current).data(perfume.imageURL).crossfade(true).build(),
        contentDescription = null,
        contentScale = ContentScale.Fit,
        colorFilter = ColorFilter.tint(AppColors.surfaceIvory, BlendMode.Multiply),
        modifier = modifier
    )
}

@Composable
private fun GoldChip(
    text: String,
    modifier: Modifier = Modifier,
    height: Dp = 22.dp,
    style: androidx.compose.ui.text.TextStyle = AppTypography.labelSmall
) {
    Box(
        modifier = modifier
            .height(height)
            .clip(CircleShape)
            .background(AppColors.brandAccent.copy(alpha = 0.14f))
            .padding(horizontal = 8.dp),
        contentAlignment = Alignment.Center
    ) {
        // Una sola línea: si no cabe, encoge hasta el 80 % (minimumScaleFactor de iOS) y solo entonces "…"
        var scale by remember(text) { mutableFloatStateOf(1f) }
        Text(
            text,
            style = style.copy(fontSize = style.fontSize * scale, letterSpacing = style.letterSpacing * scale),
            color = AppColors.accentGoldDark,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis,
            onTextLayout = { layout ->
                val cut = layout.hasVisualOverflow || (layout.lineCount > 0 && layout.isLineEllipsized(0))
                if (cut && scale > MIN_LABEL_SCALE) scale = maxOf(MIN_LABEL_SCALE, scale - 0.05f)
            }
        )
    }
}

@Composable
internal fun SectionHeader(text: String) {
    Text(
        text = text,
        fontFamily = FontFamily.Serif,
        fontSize = 13.sp,
        letterSpacing = 2.sp,
        color = AppColors.textSecondary
    )
}

// MARK: - Tarjeta del perfume del día

@Composable
fun DailyPerfumeCard(
    perfume: PerfumeMetadata,
    profileName: String,
    matchPercentage: Double,
    isInWishlist: Boolean,
    onTap: () -> Unit,
    onInterested: () -> Unit,
    onKnown: () -> Unit,
    onNotForMe: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier.fillMaxWidth().ivoryCard()) {
        Column(modifier = Modifier.fillMaxWidth().clickable(onClick = onTap)) {
            // Imagen sobre un foco de luz suave, con la afinidad en una etiqueta
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(200.dp)
            ) {
                PerfumePhoto(perfume, Modifier.height(165.dp).align(Alignment.Center))
                GoldChip(
                    stringResource(R.string.home_match_percent, matchPercentage.toInt()),
                    Modifier.align(Alignment.TopEnd).padding(16.dp),
                    height = 28.dp
                )
            }
            Column(
                modifier = Modifier.fillMaxWidth().padding(start = 24.dp, end = 24.dp, top = 4.dp, bottom = 20.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    perfume.name,
                    style = AppTypography.headlineSmall,
                    color = AppColors.textPrimary,
                    textAlign = TextAlign.Center,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    perfume.displayBrand().uppercase(),
                    style = AppTypography.labelSmall,
                    letterSpacing = 2.5.sp,
                    color = AppColors.textSecondary
                )
                Box(
                    Modifier.padding(vertical = 16.dp).width(28.dp).height(1.dp)
                        .background(AppColors.brandAccent.copy(alpha = 0.6f))
                )
                // "Especiados · De tu perfil Diario caro"
                val fromProfile = stringResource(R.string.home_from_profile, profileName)
                val family = perfume.family.takeIf { it.isNotBlank() }?.let { getLocalizedFamilyName(it) }
                Text(
                    if (family.isNullOrBlank()) fromProfile else "$family · $fromProfile",
                    fontFamily = FontFamily.Serif,
                    fontSize = 14.sp,
                    color = AppColors.textSecondary,
                    textAlign = TextAlign.Center
                )
            }
        }

        // Reacciones rápidas
        HorizontalDivider(color = AppColors.textPrimary.copy(alpha = 0.08f))
        Row(modifier = Modifier.fillMaxWidth().height(64.dp), verticalAlignment = Alignment.CenterVertically) {
            ReactionButton(
                icon = if (isInWishlist) Icons.Filled.Favorite else Icons.Outlined.FavoriteBorder,
                label = stringResource(if (isInWishlist) R.string.home_in_wishlist else R.string.home_interested),
                enabled = !isInWishlist,
                onClick = onInterested
            )
            ReactionDivider()
            ReactionButton(Icons.Filled.Check, stringResource(R.string.home_known), onClick = onKnown)
            ReactionDivider()
            ReactionButton(Icons.Filled.Close, stringResource(R.string.home_not_for_me), onClick = onNotForMe)
        }
    }
}

@Composable
private fun RowScope.ReactionButton(icon: ImageVector, label: String, enabled: Boolean = true, onClick: () -> Unit) {
    Column(
        modifier = Modifier.weight(1f).fillMaxHeight().clickable(enabled = enabled, onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(icon, contentDescription = null, tint = AppColors.brandAccent, modifier = Modifier.size(18.dp))
        Spacer(Modifier.height(4.dp))
        Text(label, style = AppTypography.caption, color = AppColors.textSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun ReactionDivider() {
    Box(Modifier.width(1.dp).height(28.dp).background(AppColors.textPrimary.copy(alpha = 0.08f)))
}

// MARK: - Segunda fila (lista de deseos, novedad)

/**
 * Versión compacta de la tarjeta del día. Sola en la fila ([isWide]): foto a la izquierda y más datos
 * (familia, año y notas principales) a la derecha.
 */
@Composable
fun HomeHighlightTile(
    label: String,
    perfume: PerfumeMetadata,
    match: HomeHighlights.KnownMatch?,
    notes: String?,
    isWide: Boolean,
    onTap: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(modifier = modifier.ivoryCard(elevation = 8.dp).clickable(onClick = onTap).padding(16.dp)) {
        if (isWide) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                PerfumePhoto(perfume, Modifier.width(104.dp).height(130.dp))
                Spacer(Modifier.width(16.dp))
                Column(Modifier.weight(1f)) {
                    TileHeader(label, match)
                    Spacer(Modifier.height(8.dp))
                    Text(perfume.displayBrand().uppercase(), style = AppTypography.overline, letterSpacing = 1.5.sp,
                        color = AppColors.textSecondary, maxLines = 1)
                    Text(perfume.name, style = AppTypography.titleMedium, color = AppColors.textPrimary,
                        maxLines = 2, overflow = TextOverflow.Ellipsis)
                    // "Gourmand · 2025"
                    val facts = listOfNotNull(
                        perfume.family.takeIf { it.isNotBlank() }?.let { getLocalizedFamilyName(it) },
                        perfume.year?.toString()
                    )
                    if (facts.isNotEmpty()) {
                        Text(facts.joinToString(" · "), fontFamily = FontFamily.Serif, fontSize = 12.sp,
                            color = AppColors.textSecondary, modifier = Modifier.padding(top = 4.dp))
                    }
                    if (notes != null) {
                        Text(notes, fontFamily = FontFamily.Serif, fontSize = 12.sp,
                            fontStyle = androidx.compose.ui.text.font.FontStyle.Italic,
                            color = AppColors.textSecondary, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        } else {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                TileHeader(label, match)
                PerfumePhoto(perfume, Modifier.height(120.dp).padding(vertical = 8.dp))
                Text(perfume.displayBrand().uppercase(), style = AppTypography.overline, letterSpacing = 1.5.sp,
                    color = AppColors.textSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                // Dos líneas reservadas para que las dos tarjetas queden iguales
                Text(perfume.name, style = AppTypography.titleSmall, color = AppColors.textPrimary,
                    textAlign = TextAlign.Center, maxLines = 2, minLines = 2, overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(top = 4.dp))
            }
        }
    }
}

/** Etiqueta de la tarjeta ("NOVEDAD") y, si la hay, la afinidad; al tocarla, un bocadillo la explica */
@Composable
private fun TileHeader(label: String, match: HomeHighlights.KnownMatch?) {
    var explaining by remember { mutableStateOf(false) }
    Row(modifier = Modifier.fillMaxWidth().height(22.dp), verticalAlignment = Alignment.CenterVertically) {
        GoldChip(label, Modifier.weight(1f, fill = false), style = AppTypography.overline.copy(letterSpacing = 1.sp))
        Spacer(Modifier.weight(0.01f).widthIn(min = 4.dp))
        if (match != null) {
            Box {
                GoldChip(
                    "${match.percentage.toInt()}%",
                    Modifier.clickable { explaining = true },
                    style = AppTypography.overline.copy(fontSize = 11.sp, letterSpacing = 0.sp)
                )
                DropdownMenu(
                    expanded = explaining,
                    onDismissRequest = { explaining = false },
                    properties = PopupProperties(focusable = true)
                ) {
                    Text(
                        stringResource(R.string.home_match_explanation, match.profileName),
                        style = AppTypography.bodyMedium,
                        color = AppColors.textPrimary,
                        modifier = Modifier.width(240.dp).padding(16.dp)
                    )
                }
            }
        }
    }
}

// MARK: - Perfumes de hoy ya vistos

@Composable
fun DailyPerfumeDoneCard(modifier: Modifier = Modifier) {
    Column(
        modifier = modifier.fillMaxWidth().ivoryCard().padding(vertical = 40.dp, horizontal = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(Icons.Filled.AutoAwesome, contentDescription = null, tint = AppColors.brandAccent, modifier = Modifier.size(28.dp))
        Spacer(Modifier.height(12.dp))
        Text(stringResource(R.string.home_done_title), style = AppTypography.titleLarge, color = AppColors.textPrimary,
            textAlign = TextAlign.Center)
        Spacer(Modifier.height(12.dp))
        Text(stringResource(R.string.home_done_message), fontFamily = FontFamily.Serif, fontSize = 15.sp,
            color = AppColors.textSecondary, textAlign = TextAlign.Center)
    }
}

// MARK: - Portada sin perfil olfativo

/** Lo primero que ve quien instala la app: un collage de frascos conocidos y la invitación al test */
@Composable
fun DailyPerfumeEmptyCard(
    showcase: List<PerfumeMetadata>,
    onCreateProfile: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier.fillMaxWidth().ivoryCard()
            .padding(start = 24.dp, end = 24.dp, bottom = 24.dp, top = if (showcase.isEmpty()) 24.dp else 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        if (showcase.isNotEmpty()) {
            // Tres frascos en abanico: el del centro delante y más grande, los de los lados girados detrás
            Box(
                modifier = Modifier.fillMaxWidth().height(190.dp).clearAndSetSemantics { },
                contentAlignment = Alignment.Center
            ) {
                showcase.take(3).withIndex().reversed().forEach { (index, perfume) ->
                    val side = when (index) { 1 -> -1f; 2 -> 1f; else -> 0f }
                    PerfumePhoto(
                        perfume,
                        Modifier
                            .size(if (index == 0) 150.dp else 112.dp)
                            .offset(x = (side * 82).dp, y = if (index == 0) 0.dp else 14.dp)
                            .rotate(side * 9f)
                    )
                }
            }
            Spacer(Modifier.height(16.dp))
        }
        Text(stringResource(R.string.home_empty_title), style = AppTypography.headlineSmall, color = AppColors.textPrimary,
            textAlign = TextAlign.Center)
        Spacer(Modifier.height(8.dp))
        Text(stringResource(R.string.home_empty_message), fontFamily = FontFamily.Serif, fontSize = 15.sp,
            color = AppColors.textSecondary, textAlign = TextAlign.Center)
        Spacer(Modifier.height(16.dp))
        Button(
            onClick = onCreateProfile,
            colors = ButtonDefaults.buttonColors(containerColor = AppColors.brandAccent, contentColor = Color.White),
            shape = CircleShape,
            modifier = Modifier.fillMaxWidth().height(52.dp)
        ) {
            Text(stringResource(R.string.home_empty_button), style = AppTypography.labelLarge)
        }
    }
}

// MARK: - Aviso con deshacer

/** Aviso abajo a la izquierda con "Deshacer" (5 s, lo cierra el ViewModel) */
@Composable
fun UndoToast(message: String, onUndo: () -> Unit, modifier: Modifier = Modifier) {
    Row(
        modifier = modifier
            .height(48.dp)
            .shadow(8.dp, CircleShape)
            .clip(CircleShape)
            .background(Color.White.copy(alpha = 0.96f))
            .padding(horizontal = 20.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(message, style = AppTypography.labelMedium, color = AppColors.textPrimary, maxLines = 1)
        Spacer(Modifier.width(12.dp))
        Text(
            stringResource(R.string.home_undo),
            style = AppTypography.labelMedium,
            color = AppColors.accentGoldDark,
            modifier = Modifier.clickable(onClick = onUndo).padding(vertical = 8.dp)
        )
    }
}
