package com.jrlabs.baura.ui.components.feedback

import androidx.compose.foundation.layout.*
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jrlabs.baura.ui.components.buttons.AppButton
import com.jrlabs.baura.ui.components.buttons.AppButtonStyle
import com.jrlabs.baura.ui.theme.AppColors
import com.jrlabs.baura.ui.theme.AppSpacing

/**
 * EmptyStateType - Predefined types of empty states with user-friendly messages
 * Equivalent to EmptyStateType in iOS
 */
enum class EmptyStateType {
    NO_PERFUMES_IN_LIBRARY,
    NO_TRIED_PERFUMES,
    NO_WISHLIST,
    NO_RECOMMENDATIONS,
    NO_SEARCH_RESULTS,
    NO_PROFILES_CREATED,
    NO_FILTER_RESULTS,
    EXPLORE_START;

    val title: String
        get() = when (this) {
            NO_PERFUMES_IN_LIBRARY -> "Tu Biblioteca Está Vacía"
            NO_TRIED_PERFUMES -> "Aún No Has Probado Perfumes"
            NO_WISHLIST -> "Tu Lista de Deseos Está Vacía"
            NO_RECOMMENDATIONS -> "Sin Recomendaciones"
            NO_SEARCH_RESULTS -> "No Encontramos Resultados"
            NO_PROFILES_CREATED -> "No Tienes Perfiles Olfativos"
            NO_FILTER_RESULTS -> "No Hay Resultados con Estos Filtros"
            EXPLORE_START -> "Explora Nuestra Colección"
        }

    val message: String
        get() = when (this) {
            NO_PERFUMES_IN_LIBRARY -> "Comienza a explorar nuestra colección de fragancias y añade tus favoritos para verlos aquí."
            NO_TRIED_PERFUMES -> "Registra los perfumes que has probado para llevar un seguimiento de tus experiencias olfativas."
            NO_WISHLIST -> "Explora perfumes y añade los que te gustaría probar a tu lista de deseos."
            NO_RECOMMENDATIONS -> "Completa tu perfil olfativo respondiendo el test para recibir recomendaciones personalizadas."
            NO_SEARCH_RESULTS -> "Intenta con otros términos de búsqueda o ajusta los filtros aplicados."
            NO_PROFILES_CREATED -> "Crea tu perfil olfativo para obtener recomendaciones personalizadas basadas en tus preferencias."
            NO_FILTER_RESULTS -> "Prueba ajustando los filtros para encontrar más perfumes que se adapten a tus gustos."
            EXPLORE_START -> "Usa la barra de búsqueda o aplica filtros para descubrir fragancias que se adapten a tus gustos."
        }

    val ctaTitle: String?
        get() = when (this) {
            NO_PERFUMES_IN_LIBRARY -> "Explorar Perfumes"
            NO_TRIED_PERFUMES -> "Añadir Perfume"
            NO_WISHLIST -> "Explorar Colección"
            NO_RECOMMENDATIONS -> "Hacer Test Olfativo"
            NO_SEARCH_RESULTS -> null
            NO_PROFILES_CREATED -> "Crear Mi Perfil"
            NO_FILTER_RESULTS -> "Limpiar Filtros"
            EXPLORE_START -> null
        }
}

/**
 * EmptyStateView - Reusable component to show empty states with context and guidance
 * Equivalent to EmptyStateView.swift in iOS
 */
@Composable
fun EmptyStateView(
    type: EmptyStateType,
    modifier: Modifier = Modifier,
    compact: Boolean = false,
    onAction: (() -> Unit)? = null
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(if (compact) 16.dp else 0.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = if (compact) Arrangement.Top else Arrangement.Center
    ) {
        if (!compact) {
            Spacer(modifier = Modifier.weight(1f))
        }

        // Text content
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(if (compact) 8.dp else 12.dp),
            modifier = Modifier.padding(horizontal = if (compact) 16.dp else 32.dp)
        ) {
            Text(
                text = type.title,
                fontFamily = FontFamily.Serif,
                fontSize = if (compact) 18.sp else 24.sp,
                color = AppColors.textPrimary,
                textAlign = TextAlign.Center
            )

            Text(
                text = type.message,
                fontSize = if (compact) 12.sp else 15.sp,
                color = AppColors.textSecondary,
                textAlign = TextAlign.Center,
                lineHeight = if (compact) 18.sp else 22.sp
            )
        }

        // CTA Button (only if exists)
        type.ctaTitle?.let { ctaTitle ->
            onAction?.let { action ->
                Spacer(modifier = Modifier.height(if (compact) 12.dp else 24.dp))

                AppButton(
                    text = ctaTitle,
                    onClick = action,
                    style = AppButtonStyle.Accent,
                    modifier = Modifier.widthIn(max = if (compact) 200.dp else 280.dp)
                )
            }
        }

        if (!compact) {
            Spacer(modifier = Modifier.weight(1f))
        }
    }
}

/**
 * Custom EmptyStateView with custom title and message
 */
@Composable
fun EmptyStateView(
    title: String,
    message: String,
    modifier: Modifier = Modifier,
    compact: Boolean = false,
    ctaTitle: String? = null,
    onAction: (() -> Unit)? = null
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(if (compact) 16.dp else 0.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = if (compact) Arrangement.Top else Arrangement.Center
    ) {
        if (!compact) {
            Spacer(modifier = Modifier.weight(1f))
        }

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(if (compact) 8.dp else 12.dp),
            modifier = Modifier.padding(horizontal = if (compact) 16.dp else 32.dp)
        ) {
            Text(
                text = title,
                fontFamily = FontFamily.Serif,
                fontSize = if (compact) 18.sp else 24.sp,
                color = AppColors.textPrimary,
                textAlign = TextAlign.Center
            )

            Text(
                text = message,
                fontSize = if (compact) 12.sp else 15.sp,
                color = AppColors.textSecondary,
                textAlign = TextAlign.Center,
                lineHeight = if (compact) 18.sp else 22.sp
            )
        }

        ctaTitle?.let { title ->
            onAction?.let { action ->
                Spacer(modifier = Modifier.height(if (compact) 12.dp else 24.dp))

                AppButton(
                    text = title,
                    onClick = action,
                    style = AppButtonStyle.Accent,
                    modifier = Modifier.widthIn(max = if (compact) 200.dp else 280.dp)
                )
            }
        }

        if (!compact) {
            Spacer(modifier = Modifier.weight(1f))
        }
    }
}
