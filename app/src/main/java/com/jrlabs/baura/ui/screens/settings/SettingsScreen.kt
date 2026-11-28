package com.jrlabs.baura.ui.screens.settings

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import com.jrlabs.baura.R
import com.jrlabs.baura.ui.theme.*

/**
 * SettingsScreen - Settings and user profile tab
 * Equivalent to SettingsView.swift
 *
 * Sections:
 * - Header with user info and stats
 * - Mi Cuenta (Account)
 * - Datos y Almacenamiento (Data & Storage)
 * - Soporte (Support)
 * - Información (Information)
 */
@Composable
fun SettingsScreen(
    onLogout: () -> Unit,
    onShowOnboarding: () -> Unit = {},
    onEditProfile: () -> Unit = {},
    onCacheStats: () -> Unit = {},
    onAccountManagement: () -> Unit = {},
    viewModel: SettingsViewModel = hiltViewModel()
) {
    val context = LocalContext.current
    val uiState by viewModel.uiState.collectAsState()
    var showSignOutDialog by remember { mutableStateOf(false) }
    var showClearCacheDialog by remember { mutableStateOf(false) }
    var showClearCacheResultDialog by remember { mutableStateOf(false) }
    var showExportConfirmation by remember { mutableStateOf(false) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                brush = Brush.verticalGradient(
                    colors = listOf(
                        Color(0xFFE8D9C0),  // Warm golden/beige at top (same as Home)
                        Color(0xFFF2E9DC),  // Lighter beige
                        Color(0xFFFFFFFF)   // White
                    ),
                    startY = 0f,
                    endY = 1200f
                )
            )
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding(), // Add status bar padding
            contentPadding = PaddingValues(vertical = AppSpacing.spacing16)
        ) {
            // Header with user info and stats
            item {
                SettingsHeader(
                    userName = uiState.userName,
                    userEmail = uiState.userEmail,
                    triedCount = uiState.triedCount,
                    wishlistCount = uiState.wishlistCount,
                    profilesCount = uiState.profilesCount,
                    onEditProfile = onEditProfile
                )
            }

            // Section: Mi Cuenta
            item {
                Spacer(modifier = Modifier.height(AppSpacing.spacing24))
                SettingsSection(
                    title = "Mi Cuenta",
                    footer = "Gestiona tu información personal"
                ) {
                    SettingsRow(
                        icon = Icons.Default.Person,
                        iconColor = Color(0xFF007AFF),
                        title = "Editar Perfil",
                        onClick = onEditProfile
                    )
                    HorizontalDivider(color = AppColors.dividerSecondary.copy(alpha = 0.5f))
                    SettingsRow(
                        icon = Icons.AutoMirrored.Filled.Logout,
                        iconColor = Color(0xFFFF9500),
                        title = "Cerrar Sesión",
                        onClick = { showSignOutDialog = true }
                    )
                    HorizontalDivider(color = AppColors.dividerSecondary.copy(alpha = 0.5f))
                    SettingsRow(
                        icon = Icons.Default.Shield,
                        iconColor = Color(0xFF8E8E93),
                        title = "Gestión de Cuenta",
                        onClick = onAccountManagement
                    )
                }
            }

            // Section: Datos y Almacenamiento
            item {
                Spacer(modifier = Modifier.height(AppSpacing.spacing24))
                SettingsSection(
                    title = "Datos y Almacenamiento",
                    footer = "Gestiona la caché local para liberar espacio"
                ) {
                    SettingsRow(
                        icon = Icons.Default.Storage,
                        iconColor = Color(0xFF007AFF),
                        title = "Estado de Caché",
                        subtitle = "Tamaño: ${uiState.cacheSize} • Sync: ${uiState.lastSyncTime}",
                        showChevron = false,
                        onClick = null
                    )
                    HorizontalDivider(color = AppColors.dividerSecondary.copy(alpha = 0.5f))
                    SettingsRow(
                        icon = Icons.Default.Delete,
                        iconColor = Color(0xFFFF9500),
                        title = "Limpiar Caché",
                        subtitle = if (uiState.isClearingCache) "Limpiando..." else "Libera espacio en tu dispositivo",
                        onClick = { showClearCacheDialog = true }
                    )
                }
            }

            // Section: Soporte
            item {
                Spacer(modifier = Modifier.height(AppSpacing.spacing24))
                SettingsSection(
                    title = "Soporte",
                    footer = "¿Necesitas ayuda? Estamos aquí para ti"
                ) {
                    SettingsRow(
                        icon = Icons.Default.Email,
                        iconColor = AppColors.brandAccent,
                        title = "Escribir al Desarrollador",
                        subtitle = "Envía tus comentarios",
                        onClick = {
                            val intent = Intent(Intent.ACTION_SENDTO).apply {
                                data = Uri.parse("mailto:feedback@baura.app")
                                putExtra(Intent.EXTRA_SUBJECT, "Feedback Baura Android v${uiState.appVersion}")
                            }
                            context.startActivity(intent)
                        }
                    )
                    HorizontalDivider(color = AppColors.dividerSecondary.copy(alpha = 0.5f))
                    SettingsRow(
                        icon = Icons.Default.Star,
                        iconColor = Color(0xFFFFCC00),
                        title = "Valorar en Play Store",
                        subtitle = "Ayúdanos a mejorar",
                        onClick = {
                            context.startActivity(viewModel.rateApp())
                        }
                    )
                    HorizontalDivider(color = AppColors.dividerSecondary.copy(alpha = 0.5f))
                    SettingsRow(
                        icon = Icons.Default.Share,
                        iconColor = Color(0xFF34C759),
                        title = "Compartir Baura",
                        subtitle = "Comparte con tus amigos",
                        onClick = {
                            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                type = "text/plain"
                                putExtra(Intent.EXTRA_SUBJECT, "Baura - Descubre tu fragancia ideal")
                                putExtra(Intent.EXTRA_TEXT, "Descubre tu fragancia ideal con Baura. Una app que te ayuda a encontrar perfumes perfectos para ti. https://play.google.com/store/apps/details?id=com.jrlabs.baura")
                            }
                            context.startActivity(Intent.createChooser(shareIntent, "Compartir Baura"))
                        }
                    )
                }
            }

            // Section: Información
            item {
                Spacer(modifier = Modifier.height(AppSpacing.spacing24))
                SettingsSection(title = "Información") {
                    SettingsRow(
                        icon = Icons.Default.AutoAwesome,
                        iconColor = AppColors.brandAccent,
                        title = "Ver Novedades",
                        subtitle = "Descubre las últimas funciones",
                        onClick = onShowOnboarding
                    )
                    HorizontalDivider(color = AppColors.dividerSecondary.copy(alpha = 0.5f))
                    SettingsRow(
                        icon = Icons.Default.Favorite,
                        iconColor = Color(0xFFFF2D55),
                        title = "Acerca de Baura",
                        onClick = {
                            val intent = Intent(Intent.ACTION_VIEW, Uri.parse("https://www.baura.app"))
                            context.startActivity(intent)
                        }
                    )
                    HorizontalDivider(color = AppColors.dividerSecondary.copy(alpha = 0.5f))
                    SettingsRow(
                        icon = Icons.Default.Description,
                        iconColor = Color(0xFF8E8E93),
                        title = "Política de Privacidad",
                        onClick = {
                            val intent = Intent(Intent.ACTION_VIEW, Uri.parse("https://baura.app/privacidad"))
                            context.startActivity(intent)
                        }
                    )
                    HorizontalDivider(color = AppColors.dividerSecondary.copy(alpha = 0.5f))
                    SettingsRow(
                        icon = Icons.Default.Article,
                        iconColor = Color(0xFF8E8E93),
                        title = "Términos de Uso",
                        onClick = {
                            val intent = Intent(Intent.ACTION_VIEW, Uri.parse("https://baura.app/terminos"))
                            context.startActivity(intent)
                        }
                    )
                    HorizontalDivider(color = AppColors.dividerSecondary.copy(alpha = 0.5f))
                    SettingsRow(
                        icon = Icons.Default.Info,
                        iconColor = Color(0xFF8E8E93),
                        title = "Versión",
                        value = uiState.appVersion,
                        showChevron = false,
                        onClick = null
                    )
                }
            }

            item {
                Spacer(modifier = Modifier.height(AppSpacing.spacing32))
            }
        }
    }

    // Sign out confirmation dialog
    if (showSignOutDialog) {
        AlertDialog(
            onDismissRequest = { showSignOutDialog = false },
            title = { Text("Cerrar Sesión") },
            text = { Text("¿Estás seguro de que quieres cerrar sesión?") },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.signOut()
                        showSignOutDialog = false
                        onLogout()
                    }
                ) {
                    Text("Cerrar Sesión", color = Color(0xFFFF9500))
                }
            },
            dismissButton = {
                TextButton(onClick = { showSignOutDialog = false }) {
                    Text(stringResource(R.string.cancel))
                }
            }
        )
    }

    // Clear cache confirmation dialog
    if (showClearCacheDialog) {
        AlertDialog(
            onDismissRequest = { showClearCacheDialog = false },
            title = { Text("Limpiar Caché") },
            text = { Text("Se eliminarán los datos almacenados localmente. Los datos de tu cuenta no se verán afectados.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.clearCache()
                        showClearCacheDialog = false
                        showClearCacheResultDialog = true
                    }
                ) {
                    Text("Limpiar")
                }
            },
            dismissButton = {
                TextButton(onClick = { showClearCacheDialog = false }) {
                    Text(stringResource(R.string.cancel))
                }
            }
        )
    }

    // Clear cache result dialog
    if (showClearCacheResultDialog) {
        AlertDialog(
            onDismissRequest = { showClearCacheResultDialog = false },
            title = { Text("Caché Limpiada") },
            text = { Text("Se han eliminado los archivos temporales y la caché de imágenes. La aplicación volverá a descargar los datos necesarios.") },
            confirmButton = {
                TextButton(onClick = { showClearCacheResultDialog = false }) {
                    Text("OK")
                }
            }
        )
    }

    // Export data confirmation dialog
    if (showExportConfirmation) {
        AlertDialog(
            onDismissRequest = { showExportConfirmation = false },
            title = { Text("Exportar Datos") },
            text = {
                Text(
                    "Se generará un archivo JSON con todos tus datos:\n\n" +
                    "• Perfil de usuario\n" +
                    "• Perfumes probados\n" +
                    "• Lista de deseos\n" +
                    "• Perfiles olfativos\n\n" +
                    "¿Deseas continuar?"
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showExportConfirmation = false
                        viewModel.exportUserData { uri ->
                            if (uri != null) {
                                val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                    type = "application/json"
                                    putExtra(Intent.EXTRA_STREAM, uri)
                                    putExtra(Intent.EXTRA_SUBJECT, "Mis datos de Baura")
                                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                }
                                context.startActivity(Intent.createChooser(shareIntent, "Compartir datos"))
                            }
                        }
                    }
                ) {
                    Text("Exportar")
                }
            },
            dismissButton = {
                TextButton(onClick = { showExportConfirmation = false }) {
                    Text(stringResource(R.string.cancel))
                }
            }
        )
    }

    // Export error dialog
    uiState.exportError?.let { error ->
        AlertDialog(
            onDismissRequest = { viewModel.clearExportError() },
            title = { Text("Error de Exportación") },
            text = { Text(error) },
            confirmButton = {
                TextButton(onClick = { viewModel.clearExportError() }) {
                    Text("OK")
                }
            }
        )
    }
}

/**
 * Settings Header with user info and stats
 * Equivalent to SettingsHeaderView.swift
 */
@Composable
private fun SettingsHeader(
    userName: String?,
    userEmail: String?,
    triedCount: Int,
    wishlistCount: Int,
    profilesCount: Int,
    onEditProfile: () -> Unit
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = AppSpacing.screenHorizontal),
        shape = RoundedCornerShape(16.dp),
        color = Color.White,
        shadowElevation = 4.dp
    ) {
        Column(
            modifier = Modifier.padding(20.dp)
        ) {
            // User info row
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Avatar with gradient
                Box(
                    modifier = Modifier
                        .size(64.dp)
                        .clip(CircleShape)
                        .background(
                            brush = Brush.linearGradient(
                                colors = listOf(
                                    AppColors.brandAccent,
                                    AppColors.brandAccent.copy(alpha = 0.7f)
                                )
                            )
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = userName?.firstOrNull()?.uppercase() ?: "U",
                        fontFamily = FontFamily.Serif,
                        fontSize = 28.sp,
                        fontWeight = FontWeight.Normal,
                        color = Color.White
                    )
                }

                Spacer(modifier = Modifier.width(16.dp))

                // Name and email
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = userName ?: "Usuario",
                        fontFamily = FontFamily.Serif,
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Normal,
                        color = AppColors.textPrimary
                    )
                    userEmail?.let { email ->
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = email,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Light,
                            color = AppColors.textSecondary
                        )
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    // Edit profile link
                    Row(
                        modifier = Modifier.clickable(onClick = onEditProfile),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Editar Perfil",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium,
                            color = AppColors.brandAccent
                        )
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                            tint = AppColors.brandAccent
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(20.dp))

            // Stats cards row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                StatCard(
                    icon = Icons.Default.CheckCircle,
                    value = triedCount.toString(),
                    label = "Probados",
                    color = Color(0xFF34C759),
                    modifier = Modifier.weight(1f)
                )
                StatCard(
                    icon = Icons.Default.Favorite,
                    value = wishlistCount.toString(),
                    label = "Wishlist",
                    color = Color(0xFFFF2D55),
                    modifier = Modifier.weight(1f)
                )
                StatCard(
                    icon = Icons.Default.Person,
                    value = profilesCount.toString(),
                    label = "Perfiles",
                    color = AppColors.brandAccent,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

/**
 * Stat card for header
 */
@Composable
private fun StatCard(
    icon: ImageVector,
    value: String,
    label: String,
    color: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(12.dp),
        color = color.copy(alpha = 0.08f)
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                modifier = Modifier.size(20.dp),
                tint = color
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = value,
                fontFamily = FontFamily.Serif,
                fontSize = 20.sp,
                fontWeight = FontWeight.Normal,
                color = AppColors.textPrimary
            )
            Text(
                text = label,
                fontSize = 11.sp,
                fontWeight = FontWeight.Light,
                color = AppColors.textSecondary
            )
        }
    }
}

/**
 * Settings section container
 * Equivalent to SettingsSectionView.swift
 */
@Composable
private fun SettingsSection(
    title: String,
    footer: String? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = AppSpacing.screenHorizontal)
    ) {
        // Section title
        Text(
            text = title.uppercase(),
            fontSize = 11.sp,
            fontWeight = FontWeight.Medium,
            letterSpacing = 2.sp,
            color = AppColors.textSecondary
        )

        Spacer(modifier = Modifier.height(8.dp))

        // Content card
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(12.dp),
            color = Color.White,
            shadowElevation = 2.dp
        ) {
            Column(content = content)
        }

        // Footer text
        footer?.let {
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = it,
                fontSize = 12.sp,
                fontWeight = FontWeight.Light,
                color = AppColors.textSecondary.copy(alpha = 0.7f)
            )
        }
    }
}

/**
 * Settings row item
 * Equivalent to SettingsRowView.swift
 */
@Composable
private fun SettingsRow(
    icon: ImageVector,
    iconColor: Color,
    title: String,
    subtitle: String? = null,
    value: String? = null,
    showChevron: Boolean = true,
    onClick: (() -> Unit)?
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .then(
                if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier
            )
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Icon container with colored background
        Box(
            modifier = Modifier
                .size(32.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(iconColor.copy(alpha = 0.15f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                modifier = Modifier.size(18.dp),
                tint = iconColor
            )
        }

        Spacer(modifier = Modifier.width(12.dp))

        // Text content
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                fontSize = 16.sp,
                fontWeight = FontWeight.Normal,
                color = AppColors.textPrimary
            )
            subtitle?.let {
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = it,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Light,
                    color = AppColors.textSecondary
                )
            }
        }

        // Value text (if any)
        value?.let {
            Text(
                text = it,
                fontSize = 14.sp,
                fontWeight = FontWeight.Light,
                color = AppColors.textSecondary
            )
            Spacer(modifier = Modifier.width(8.dp))
        }

        // Chevron (if enabled and has onClick)
        if (showChevron && onClick != null) {
            Icon(
                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = null,
                modifier = Modifier.size(20.dp),
                tint = AppColors.textTertiary
            )
        }
    }
}
