package com.jrlabs.baura.ui.components.feedback

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jrlabs.baura.ui.theme.AppColors
import com.jrlabs.baura.ui.theme.AppCornerRadius

/**
 * AppError - Categorized application errors with user-friendly messages
 * Equivalent to AppError in iOS
 */
sealed class AppError {
    data object NetworkUnavailable : AppError()
    data object ServerError : AppError()
    data object NotFound : AppError()
    data object Unauthorized : AppError()
    data object DataCorrupted : AppError()
    data class FirebaseError(val message: String) : AppError()
    data class CloudinaryError(val message: String) : AppError()
    data class Unknown(val message: String) : AppError()

    val title: String
        get() = when (this) {
            is NetworkUnavailable -> "Sin Conexión"
            is ServerError -> "Error del Servidor"
            is NotFound -> "No Encontrado"
            is Unauthorized -> "No Autorizado"
            is DataCorrupted -> "Datos Corruptos"
            is FirebaseError -> "Error de Firebase"
            is CloudinaryError -> "Error de Imagen"
            is Unknown -> "Error Inesperado"
        }

    val userFriendlyMessage: String
        get() = when (this) {
            is NetworkUnavailable -> "No pudimos conectar con el servidor. Verifica tu conexión a internet e intenta de nuevo."
            is ServerError -> "Estamos experimentando problemas técnicos. Por favor, intenta de nuevo en unos momentos."
            is NotFound -> "No pudimos encontrar lo que buscabas. Es posible que ya no exista o haya sido eliminado."
            is Unauthorized -> "No tienes permisos para acceder a este contenido. Intenta iniciar sesión de nuevo."
            is DataCorrupted -> "Los datos están corruptos o incompletos. Intenta limpiar la caché en Ajustes o reinstalar la app."
            is FirebaseError -> "Error al comunicarse con el servidor: ${translateFirebaseError(message)}"
            is CloudinaryError -> "Error al procesar la imagen: $message"
            is Unknown -> "Ocurrió un error inesperado. Si el problema persiste, contáctanos.\n\nDetalles técnicos: $message"
        }

    val color: Color
        get() = when (this) {
            is NetworkUnavailable -> Color(0xFFFF9800) // Orange
            is ServerError, is DataCorrupted, is FirebaseError, is CloudinaryError -> Color(0xFFF44336) // Red
            is NotFound -> Color.Gray
            is Unauthorized -> Color(0xFFFFEB3B) // Yellow
            is Unknown -> Color(0xFF9C27B0) // Purple
        }

    val recoveryType: RecoveryType
        get() = when (this) {
            is NetworkUnavailable, is ServerError -> RecoveryType.RETRY
            is NotFound -> RecoveryType.GO_BACK
            is Unauthorized -> RecoveryType.LOGIN
            is DataCorrupted -> RecoveryType.CLEAR_CACHE
            is FirebaseError, is CloudinaryError -> RecoveryType.RETRY
            is Unknown -> RecoveryType.RETRY
        }

    enum class RecoveryType {
        RETRY, LOGIN, GO_BACK, CLEAR_CACHE, NONE
    }

    companion object {
        private fun translateFirebaseError(message: String): String {
            val lowercased = message.lowercase()
            return when {
                lowercased.contains("network") || lowercased.contains("connection") -> "problema de conexión"
                lowercased.contains("permission") || lowercased.contains("denied") -> "permisos insuficientes"
                lowercased.contains("not found") -> "documento no encontrado"
                lowercased.contains("timeout") -> "tiempo de espera agotado"
                else -> message
            }
        }

        fun from(throwable: Throwable): AppError {
            val message = throwable.message ?: "Unknown error"
            return when {
                message.contains("network", ignoreCase = true) ||
                message.contains("connection", ignoreCase = true) ||
                message.contains("internet", ignoreCase = true) -> NetworkUnavailable

                message.contains("firebase", ignoreCase = true) -> FirebaseError(message)
                message.contains("unauthorized", ignoreCase = true) ||
                message.contains("permission", ignoreCase = true) -> Unauthorized

                message.contains("not found", ignoreCase = true) -> NotFound
                else -> Unknown(message)
            }
        }
    }
}

/**
 * ErrorView - Unified component to show errors with recovery actions
 * Equivalent to ErrorView.swift in iOS
 */
@Composable
fun ErrorView(
    error: AppError,
    modifier: Modifier = Modifier,
    onRetry: (() -> Unit)? = null,
    onDismiss: (() -> Unit)? = null
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(40.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        // Error icon placeholder (using text for simplicity)
        Surface(
            modifier = Modifier.size(80.dp),
            shape = RoundedCornerShape(40.dp),
            color = error.color.copy(alpha = 0.1f)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Text(
                    text = when (error) {
                        is AppError.NetworkUnavailable -> "📶"
                        is AppError.ServerError -> "⚠️"
                        is AppError.NotFound -> "🔍"
                        is AppError.Unauthorized -> "🔒"
                        is AppError.DataCorrupted -> "📄"
                        is AppError.FirebaseError -> "🔥"
                        is AppError.CloudinaryError -> "🖼️"
                        is AppError.Unknown -> "❓"
                    },
                    fontSize = 40.sp
                )
            }
        }

        Spacer(modifier = Modifier.height(24.dp))

        // Title and message
        Text(
            text = error.title,
            fontSize = 22.sp,
            fontWeight = FontWeight.Bold,
            color = AppColors.textPrimary,
            textAlign = TextAlign.Center
        )

        Spacer(modifier = Modifier.height(12.dp))

        Text(
            text = error.userFriendlyMessage,
            fontSize = 15.sp,
            color = AppColors.textSecondary,
            textAlign = TextAlign.Center,
            lineHeight = 22.sp,
            modifier = Modifier.padding(horizontal = 16.dp)
        )

        Spacer(modifier = Modifier.height(32.dp))

        // Action buttons
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Primary action
            when (error.recoveryType) {
                AppError.RecoveryType.RETRY -> {
                    onRetry?.let {
                        Button(
                            onClick = it,
                            modifier = Modifier.widthIn(max = 280.dp),
                            shape = RoundedCornerShape(AppCornerRadius.medium),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = AppColors.brandPrimary
                            )
                        ) {
                            Text(
                                text = "Reintentar",
                                modifier = Modifier.padding(vertical = 4.dp)
                            )
                        }
                    }
                }
                AppError.RecoveryType.GO_BACK -> {
                    onDismiss?.let {
                        Button(
                            onClick = it,
                            modifier = Modifier.widthIn(max = 280.dp),
                            shape = RoundedCornerShape(AppCornerRadius.medium),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = AppColors.backgroundSecondary
                            )
                        ) {
                            Text(
                                text = "Volver",
                                color = AppColors.textPrimary,
                                modifier = Modifier.padding(vertical = 4.dp)
                            )
                        }
                    }
                }
                AppError.RecoveryType.LOGIN -> {
                    onRetry?.let {
                        Button(
                            onClick = it,
                            modifier = Modifier.widthIn(max = 280.dp),
                            shape = RoundedCornerShape(AppCornerRadius.medium),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = AppColors.brandPrimary
                            )
                        ) {
                            Text(
                                text = "Iniciar Sesión",
                                modifier = Modifier.padding(vertical = 4.dp)
                            )
                        }
                    }
                }
                AppError.RecoveryType.CLEAR_CACHE -> {
                    onRetry?.let {
                        Button(
                            onClick = it,
                            modifier = Modifier.widthIn(max = 280.dp),
                            shape = RoundedCornerShape(AppCornerRadius.medium),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = AppColors.backgroundSecondary
                            )
                        ) {
                            Text(
                                text = "Limpiar Caché",
                                color = AppColors.textPrimary,
                                modifier = Modifier.padding(vertical = 4.dp)
                            )
                        }
                    }
                }
                AppError.RecoveryType.NONE -> { /* No action */ }
            }

            // Secondary dismiss button
            onDismiss?.let {
                TextButton(onClick = it) {
                    Text(
                        text = "Cerrar",
                        color = AppColors.textSecondary
                    )
                }
            }
        }
    }
}
