package com.jrlabs.baura.ui.screens.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import com.jrlabs.baura.ui.theme.*

/**
 * EditProfileScreen - Edit user profile (name)
 * Equivalent to EditProfileView.swift in iOS
 *
 * Features:
 * - Edit display name
 * - Show email (read-only)
 * - Save changes to Firebase
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EditProfileScreen(
    onDismiss: () -> Unit,
    viewModel: EditProfileViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsState()

    // Show success alert
    if (uiState.showSuccess) {
        AlertDialog(
            onDismissRequest = {
                viewModel.dismissSuccess()
                onDismiss()
            },
            title = {
                Text(
                    text = "Perfil Actualizado",
                    fontFamily = FontFamily.Serif
                )
            },
            text = {
                Text("Tu perfil se ha actualizado correctamente")
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.dismissSuccess()
                        onDismiss()
                    }
                ) {
                    Text("OK", color = AppColors.brandAccent)
                }
            }
        )
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = "Editar Perfil",
                        fontFamily = FontFamily.Serif,
                        fontSize = 18.sp,
                        color = AppColors.textPrimary
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onDismiss) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Cancelar",
                            tint = AppColors.brandAccent
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = Color.Transparent
                )
            )
        },
        containerColor = Color.Transparent
    ) { paddingValues ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.White) // Solid base background
                .background(
                    brush = Brush.verticalGradient(
                        colors = listOf(
                            AppColors.gradientBeigeWarm.copy(alpha = 0.3f),
                            AppColors.gradientChampagne.copy(alpha = 0.2f),
                            Color.Transparent
                        )
                    )
                )
                .padding(paddingValues)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = AppSpacing.screenHorizontal)
            ) {
                Spacer(modifier = Modifier.height(AppSpacing.spacing20))

                // Avatar Section
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    // Avatar circle with initial
                    Box(
                        modifier = Modifier
                            .size(100.dp)
                            .clip(CircleShape)
                            .background(
                                brush = Brush.linearGradient(
                                    colors = listOf(
                                        AppColors.brandAccent.copy(alpha = 0.3f),
                                        AppColors.brandAccent.copy(alpha = 0.1f)
                                    )
                                )
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = uiState.name.take(1).uppercase().ifEmpty { "?" },
                            fontSize = 42.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = AppColors.brandAccent
                        )
                    }

                    Spacer(modifier = Modifier.height(AppSpacing.spacing12))

                    Text(
                        text = "Edita tu informacion",
                        fontSize = 14.sp,
                        color = AppColors.textSecondary
                    )
                }

                Spacer(modifier = Modifier.height(AppSpacing.spacing24))

                // Form Section
                Column(
                    verticalArrangement = Arrangement.spacedBy(AppSpacing.spacing16)
                ) {
                    // Name Field
                    Column(
                        verticalArrangement = Arrangement.spacedBy(AppSpacing.spacing8)
                    ) {
                        Text(
                            text = "Nombre",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium,
                            color = AppColors.textSecondary
                        )

                        OutlinedTextField(
                            value = uiState.name,
                            onValueChange = { if (it.length <= 50) viewModel.updateName(it) },
                            modifier = Modifier.fillMaxWidth(),
                            placeholder = {
                                Text(
                                    text = "Tu nombre (max. 50)",
                                    color = AppColors.textTertiary
                                )
                            },
                            singleLine = true,
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = AppColors.brandAccent,
                                unfocusedBorderColor = AppColors.borderPrimary,
                                focusedContainerColor = AppColors.surfaceCard,
                                unfocusedContainerColor = AppColors.surfaceCard
                            ),
                            shape = RoundedCornerShape(AppCornerRadius.medium)
                        )
                    }

                    // Email Field (Read-only)
                    Column(
                        verticalArrangement = Arrangement.spacedBy(AppSpacing.spacing8)
                    ) {
                        Text(
                            text = "Email",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium,
                            color = AppColors.textSecondary
                        )

                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(
                                    width = 1.dp,
                                    color = AppColors.borderPrimary.copy(alpha = 0.5f),
                                    shape = RoundedCornerShape(AppCornerRadius.medium)
                                ),
                            shape = RoundedCornerShape(AppCornerRadius.medium),
                            color = AppColors.backgroundSecondary.copy(alpha = 0.5f)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(AppSpacing.spacing12),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = uiState.email,
                                    fontSize = 16.sp,
                                    color = AppColors.textTertiary
                                )

                                Icon(
                                    imageVector = Icons.Default.Lock,
                                    contentDescription = "Bloqueado",
                                    modifier = Modifier.size(12.dp),
                                    tint = AppColors.textTertiary
                                )
                            }
                        }

                        Text(
                            text = "El email no se puede cambiar por seguridad",
                            fontSize = 12.sp,
                            color = AppColors.textTertiary
                        )
                    }
                }

                Spacer(modifier = Modifier.height(AppSpacing.spacing16))

                // Error Message
                uiState.error?.let { error ->
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(AppCornerRadius.small),
                        color = AppColors.feedbackError.copy(alpha = 0.1f)
                    ) {
                        Row(
                            modifier = Modifier.padding(AppSpacing.spacing12),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = error,
                                fontSize = 14.sp,
                                color = AppColors.feedbackError
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(AppSpacing.spacing20))

                // Save Button
                Button(
                    onClick = { viewModel.saveProfile() },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp),
                    enabled = !uiState.isLoading && uiState.name.isNotBlank(),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = AppColors.brandAccent,
                        disabledContainerColor = AppColors.brandAccent.copy(alpha = 0.5f)
                    ),
                    shape = RoundedCornerShape(AppCornerRadius.medium)
                ) {
                    if (uiState.isLoading) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(20.dp),
                            color = Color.White,
                            strokeWidth = 2.dp
                        )
                    } else {
                        Text(
                            text = "Guardar Cambios",
                            fontSize = 16.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }

                Spacer(modifier = Modifier.height(32.dp))
            }
        }
    }
}
