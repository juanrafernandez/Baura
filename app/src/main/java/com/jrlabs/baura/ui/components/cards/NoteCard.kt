package com.jrlabs.baura.ui.components.cards

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.SubcomposeAsyncImage
import coil.request.ImageRequest
import com.jrlabs.baura.data.model.Note
import com.jrlabs.baura.ui.components.feedback.ShimmerBox
import com.jrlabs.baura.ui.theme.*

/**
 * NoteCategory - Visual category for notes
 */
enum class NoteCategory(val displayName: String, val color: Color) {
    TOP("Salida", Color(0xFF81D4FA)),      // Light blue - fresh, first impression
    HEART("Corazón", Color(0xFFF48FB1)),   // Pink - floral, emotional
    BASE("Fondo", Color(0xFFBCAAA4))       // Brown/beige - deep, lasting
}

/**
 * NoteCard - Displays an aromatic note
 * Equivalent to NoteCard.swift / NoteChip.swift
 */
@Composable
fun NoteCard(
    note: Note,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    isSelected: Boolean = false,
    showCategory: Boolean = true,
    language: String = "es"
) {
    val categoryColor = when (note.category?.lowercase()) {
        "top", "salida" -> NoteCategory.TOP.color
        "heart", "corazon", "corazón" -> NoteCategory.HEART.color
        "base", "fondo" -> NoteCategory.BASE.color
        else -> AppColors.backgroundTertiary
    }

    Card(
        modifier = modifier
            .width(100.dp)
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (isSelected) AppColors.brandAccent.copy(alpha = 0.1f) else Color.White
        ),
        elevation = CardDefaults.cardElevation(
            defaultElevation = if (isSelected) 4.dp else 2.dp
        ),
        border = if (isSelected) {
            androidx.compose.foundation.BorderStroke(2.dp, AppColors.brandAccent)
        } else null
    ) {
        Box {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(8.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // Image
                Box(
                    modifier = Modifier
                        .size(60.dp)
                        .clip(CircleShape)
                        .background(categoryColor.copy(alpha = 0.2f)),
                    contentAlignment = Alignment.Center
                ) {
                    if (note.imageURL != null) {
                        SubcomposeAsyncImage(
                            model = ImageRequest.Builder(LocalContext.current)
                                .data(note.imageURL)
                                .crossfade(true)
                                .build(),
                            contentDescription = note.getLocalizedName(language),
                            modifier = Modifier
                                .size(50.dp)
                                .clip(CircleShape),
                            contentScale = ContentScale.Crop,
                            loading = {
                                ShimmerBox(
                                    modifier = Modifier.fillMaxSize(),
                                    shape = CircleShape
                                )
                            },
                            error = {
                                NotePlaceholder(note.getLocalizedName(language), categoryColor)
                            }
                        )
                    } else {
                        NotePlaceholder(note.getLocalizedName(language), categoryColor)
                    }
                }

                Spacer(modifier = Modifier.height(6.dp))

                // Name
                Text(
                    text = note.getLocalizedName(language),
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                    color = AppColors.textPrimary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center,
                    lineHeight = 14.sp,
                    modifier = Modifier.fillMaxWidth()
                )

                // Category badge
                if (showCategory && note.category != null) {
                    Spacer(modifier = Modifier.height(4.dp))
                    Surface(
                        shape = RoundedCornerShape(4.dp),
                        color = categoryColor.copy(alpha = 0.3f)
                    ) {
                        Text(
                            text = getCategoryDisplayName(note.category),
                            fontSize = 9.sp,
                            color = categoryColor.copy(alpha = 1f).darken(0.3f),
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                }
            }

            // Selection indicator
            if (isSelected) {
                Surface(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(4.dp)
                        .size(20.dp),
                    shape = CircleShape,
                    color = AppColors.brandAccent
                ) {
                    Icon(
                        imageVector = Icons.Default.Check,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier
                            .padding(4.dp)
                            .size(12.dp)
                    )
                }
            }
        }
    }
}

/**
 * Compact note chip for inline display
 */
@Composable
fun NoteChip(
    name: String,
    modifier: Modifier = Modifier,
    category: String? = null,
    isSelected: Boolean = false,
    onClick: (() -> Unit)? = null
) {
    val categoryColor = when (category?.lowercase()) {
        "top", "salida" -> NoteCategory.TOP.color
        "heart", "corazon", "corazón" -> NoteCategory.HEART.color
        "base", "fondo" -> NoteCategory.BASE.color
        else -> AppColors.backgroundTertiary
    }

    Surface(
        modifier = modifier.then(
            if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier
        ),
        shape = RoundedCornerShape(16.dp),
        color = if (isSelected) AppColors.brandAccent.copy(alpha = 0.15f) else categoryColor.copy(alpha = 0.15f),
        border = if (isSelected) {
            androidx.compose.foundation.BorderStroke(1.dp, AppColors.brandAccent)
        } else null
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            // Category dot
            if (category != null) {
                Box(
                    modifier = Modifier
                        .size(6.dp)
                        .background(categoryColor, CircleShape)
                )
            }

            Text(
                text = name,
                fontSize = 13.sp,
                fontWeight = if (isSelected) FontWeight.Medium else FontWeight.Normal,
                color = if (isSelected) AppColors.brandAccent else AppColors.textPrimary
            )

            if (isSelected) {
                Icon(
                    imageVector = Icons.Default.Check,
                    contentDescription = null,
                    tint = AppColors.brandAccent,
                    modifier = Modifier.size(14.dp)
                )
            }
        }
    }
}

/**
 * Note row for list display
 */
@Composable
fun NoteRow(
    note: Note,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    isSelected: Boolean = false,
    language: String = "es"
) {
    val categoryColor = when (note.category?.lowercase()) {
        "top", "salida" -> NoteCategory.TOP.color
        "heart", "corazon", "corazón" -> NoteCategory.HEART.color
        "base", "fondo" -> NoteCategory.BASE.color
        else -> AppColors.backgroundTertiary
    }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        color = if (isSelected) AppColors.brandAccent.copy(alpha = 0.05f) else Color.Transparent
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Image
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(categoryColor.copy(alpha = 0.2f)),
                contentAlignment = Alignment.Center
            ) {
                if (note.imageURL != null) {
                    SubcomposeAsyncImage(
                        model = ImageRequest.Builder(LocalContext.current)
                            .data(note.imageURL)
                            .crossfade(true)
                            .build(),
                        contentDescription = note.getLocalizedName(language),
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape),
                        contentScale = ContentScale.Crop,
                        loading = {
                            ShimmerBox(
                                modifier = Modifier.fillMaxSize(),
                                shape = CircleShape
                            )
                        },
                        error = {
                            NotePlaceholder(note.getLocalizedName(language), categoryColor, 20.sp)
                        }
                    )
                } else {
                    NotePlaceholder(note.getLocalizedName(language), categoryColor, 20.sp)
                }
            }

            // Info
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = note.getLocalizedName(language),
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Medium,
                    color = AppColors.textPrimary
                )

                if (note.category != null) {
                    Text(
                        text = getCategoryDisplayName(note.category),
                        fontSize = 12.sp,
                        color = categoryColor.darken(0.2f)
                    )
                }
            }

            // Selection indicator
            if (isSelected) {
                Surface(
                    shape = CircleShape,
                    color = AppColors.brandAccent
                ) {
                    Icon(
                        imageVector = Icons.Default.Check,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier
                            .padding(4.dp)
                            .size(16.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun NotePlaceholder(
    name: String,
    color: Color,
    fontSize: androidx.compose.ui.unit.TextUnit = 24.sp
) {
    Text(
        text = name.take(1).uppercase(),
        fontSize = fontSize,
        fontWeight = FontWeight.Bold,
        color = color.darken(0.3f)
    )
}

private fun getCategoryDisplayName(category: String): String {
    return when (category.lowercase()) {
        "top", "salida" -> "Salida"
        "heart", "corazon", "corazón" -> "Corazón"
        "base", "fondo" -> "Fondo"
        else -> category
    }
}

/**
 * Extension to darken a color
 */
private fun Color.darken(factor: Float): Color {
    return Color(
        red = (red * (1 - factor)).coerceIn(0f, 1f),
        green = (green * (1 - factor)).coerceIn(0f, 1f),
        blue = (blue * (1 - factor)).coerceIn(0f, 1f),
        alpha = alpha
    )
}
