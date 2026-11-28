package com.jrlabs.baura.ui.screens.settings

import android.content.Intent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import com.jrlabs.baura.R
import com.jrlabs.baura.ui.theme.*

/**
 * Gestión de cuenta: exportar los datos y borrar la cuenta.
 * Equivale a AccountManagementView.swift (mismos textos y doble confirmación).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AccountManagementScreen(
    onDismiss: () -> Unit,
    onAccountDeleted: () -> Unit,
    viewModel: AccountManagementViewModel = hiltViewModel()
) {
    val context = LocalContext.current
    val uiState by viewModel.uiState.collectAsState()
    var showExportConfirmation by remember { mutableStateOf(false) }
    var showDeleteConfirmation by remember { mutableStateOf(false) }
    var showFinalDeleteConfirmation by remember { mutableStateOf(false) }

    LaunchedEffect(uiState.accountDeleted) {
        if (uiState.accountDeleted) onAccountDeleted()
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text("Gestión de Cuenta", fontFamily = FontFamily.Serif, fontSize = 18.sp, color = AppColors.textPrimary)
                },
                navigationIcon = {
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Volver", tint = AppColors.brandAccent)
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent)
            )
        },
        containerColor = Color.Transparent
    ) { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.White)
                .background(
                    Brush.verticalGradient(
                        listOf(
                            AppColors.gradientBeigeWarm.copy(alpha = 0.3f),
                            AppColors.gradientChampagne.copy(alpha = 0.2f),
                            Color.Transparent
                        )
                    )
                )
                .padding(padding)
        ) {
            Column(
                modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Icon(
                    Icons.Default.Shield,
                    contentDescription = null,
                    tint = AppColors.brandAccent,
                    modifier = Modifier.padding(top = AppSpacing.spacing24).size(50.dp)
                )
                Text(
                    "Exporta tus datos o elimina tu cuenta de forma segura",
                    style = AppTypography.bodySmall,
                    color = AppColors.textSecondary,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(horizontal = AppSpacing.spacing32, vertical = AppSpacing.spacing8)
                )

                Spacer(Modifier.height(AppSpacing.spacing16))
                SettingsSection(
                    title = "Exportar Datos",
                    footer = "Descarga todos tus datos en formato JSON. Incluye tu perfil, perfumes probados, lista de deseos, perfiles olfativos y votos de similitud."
                ) {
                    SettingsRow(
                        icon = Icons.Default.Share,
                        iconColor = Color(0xFF007AFF),
                        title = "Exportar Mis Datos",
                        subtitle = if (uiState.isExporting) "Exportando..." else "Descargar en formato JSON",
                        onClick = { showExportConfirmation = true }
                    )
                }

                Spacer(Modifier.height(AppSpacing.spacing24))
                SettingsSection(
                    title = "Zona de Peligro",
                    footer = "Eliminar tu cuenta es irreversible. Todos tus datos se borrarán permanentemente."
                ) {
                    SettingsRow(
                        icon = Icons.Default.Delete,
                        iconColor = Color(0xFFFF3B30),
                        title = "Eliminar Cuenta",
                        subtitle = if (uiState.isDeleting) "Eliminando..." else "Elimina tu cuenta permanentemente",
                        onClick = { if (!uiState.isDeleting) showDeleteConfirmation = true }
                    )
                }
                Spacer(Modifier.height(AppSpacing.spacing40))
            }

            if (uiState.isDeleting || uiState.isExporting) {
                CircularProgressIndicator(color = AppColors.brandAccent, modifier = Modifier.align(Alignment.Center))
            }
        }
    }

    if (showExportConfirmation) {
        ConfirmDialog(
            title = "Exportar Datos",
            text = "Se generará un archivo JSON con todos tus datos:\n\n• Perfil de usuario\n• Perfumes probados\n" +
                "• Lista de deseos\n• Perfiles olfativos\n• Votos de similitud\n\n¿Deseas continuar?",
            confirm = "Exportar",
            onConfirm = {
                showExportConfirmation = false
                viewModel.exportUserData { uri ->
                    val share = Intent(Intent.ACTION_SEND).apply {
                        type = "application/json"
                        putExtra(Intent.EXTRA_STREAM, uri)
                        putExtra(Intent.EXTRA_SUBJECT, "Mis datos de Baura")
                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    }
                    context.startActivity(Intent.createChooser(share, "Compartir datos"))
                }
            },
            onDismiss = { showExportConfirmation = false }
        )
    }

    if (showDeleteConfirmation) {
        ConfirmDialog(
            title = "Eliminar Cuenta",
            text = "Esta acción eliminará permanentemente tu cuenta y todos tus datos:\n\n• Perfumes probados\n" +
                "• Lista de deseos\n• Perfiles olfativos\n• Votos de similitud\n\nEsta acción NO se puede deshacer.",
            confirm = "Continuar",
            destructive = true,
            onConfirm = {
                showDeleteConfirmation = false
                showFinalDeleteConfirmation = true
            },
            onDismiss = { showDeleteConfirmation = false }
        )
    }

    if (showFinalDeleteConfirmation) {
        ConfirmDialog(
            title = "Confirmación Final",
            text = "¿Estás completamente seguro?\n\nTodos tus datos se eliminarán de forma permanente e irreversible.",
            confirm = "Eliminar mi cuenta",
            destructive = true,
            onConfirm = {
                showFinalDeleteConfirmation = false
                viewModel.deleteAccount()
            },
            onDismiss = { showFinalDeleteConfirmation = false }
        )
    }

    when (uiState.reauthMethod) {
        ReauthMethod.PASSWORD -> PasswordReauthDialog(
            onConfirm = viewModel::reauthenticateWithPasswordAndDelete,
            onDismiss = viewModel::dismissReauth
        )
        ReauthMethod.GOOGLE -> ConfirmDialog(
            title = "Confirma tu identidad",
            text = "Por seguridad, debes confirmar tu identidad con Google antes de eliminar tu cuenta.",
            confirm = "Continuar con Google",
            destructive = true,
            onConfirm = { viewModel.reauthenticateWithGoogleAndDelete(context) },
            onDismiss = viewModel::dismissReauth
        )
        null -> Unit
    }

    uiState.exportError?.let { MessageDialog("Error de Exportación", it, viewModel::clearExportError) }
    uiState.deleteError?.let { MessageDialog("Error", it, viewModel::clearDeleteError) }
    uiState.reauthError?.let { MessageDialog("Error de autenticación", it, viewModel::clearReauthError) }
}

@Composable
private fun ConfirmDialog(
    title: String,
    text: String,
    confirm: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    destructive: Boolean = false
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = { Text(text) },
        confirmButton = {
            TextButton(onClick = onConfirm) {
                Text(confirm, color = if (destructive) AppColors.feedbackError else AppColors.brandAccent)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) }
        }
    )
}

@Composable
private fun PasswordReauthDialog(onConfirm: (String) -> Unit, onDismiss: () -> Unit) {
    var password by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Confirma tu identidad") },
        text = {
            Column {
                Text("Por seguridad, introduce tu contraseña para eliminar tu cuenta.")
                Spacer(Modifier.height(12.dp))
                OutlinedTextField(
                    value = password,
                    onValueChange = { password = it },
                    label = { Text("Contraseña") },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation()
                )
            }
        },
        confirmButton = {
            TextButton(onClick = { onConfirm(password) }, enabled = password.isNotEmpty()) {
                Text("Confirmar", color = AppColors.feedbackError)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) }
        }
    )
}

@Composable
private fun MessageDialog(title: String, message: String, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = { Text(message) },
        confirmButton = { TextButton(onClick = onDismiss) { Text("OK") } }
    )
}
