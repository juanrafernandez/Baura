package com.jrlabs.baura.ui.screens.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import com.jrlabs.baura.ui.theme.*

/**
 * CacheStatsScreen - Display cache statistics
 * Equivalent to CacheStatsView.swift in iOS
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CacheStatsScreen(
    onDismiss: () -> Unit,
    viewModel: CacheStatsViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsState()

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = "Estadísticas de Caché",
                        fontFamily = FontFamily.Serif,
                        fontSize = 18.sp,
                        color = AppColors.textPrimary
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onDismiss) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Cerrar",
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

                // Stats Card
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(AppCornerRadius.large),
                    colors = CardDefaults.cardColors(
                        containerColor = AppColors.surfaceCard
                    )
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(AppSpacing.spacing16)
                    ) {
                        if (uiState.isLoading) {
                            // Loading state
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.Center,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(24.dp),
                                    color = AppColors.brandAccent,
                                    strokeWidth = 2.dp
                                )
                                Spacer(modifier = Modifier.width(AppSpacing.spacing12))
                                Text(
                                    text = "Calculando estadísticas...",
                                    fontSize = 14.sp,
                                    color = AppColors.textSecondary
                                )
                            }
                        } else {
                            // Cache size
                            CacheStatRow(
                                icon = Icons.Default.Storage,
                                iconColor = Color(0xFF2196F3), // Blue
                                title = "Tamaño de caché",
                                value = uiState.formattedCacheSize
                            )

                            HorizontalDivider(
                                modifier = Modifier.padding(vertical = AppSpacing.spacing8),
                                color = AppColors.dividerSecondary
                            )

                            // Perfume count
                            CacheStatRow(
                                icon = Icons.Default.Inventory2,
                                iconColor = Color(0xFF4CAF50), // Green
                                title = "Perfumes en caché",
                                value = "${uiState.perfumeCount}"
                            )

                            HorizontalDivider(
                                modifier = Modifier.padding(vertical = AppSpacing.spacing8),
                                color = AppColors.dividerSecondary
                            )

                            // Last sync
                            CacheStatRow(
                                icon = Icons.Default.Schedule,
                                iconColor = Color(0xFFFF9800), // Orange
                                title = "Última sincronización",
                                value = uiState.formattedLastSync
                            )

                            HorizontalDivider(
                                modifier = Modifier.padding(vertical = AppSpacing.spacing8),
                                color = AppColors.dividerSecondary
                            )

                            // Status
                            CacheStatRow(
                                icon = Icons.Default.CheckCircle,
                                iconColor = if (uiState.cacheSize > 0) Color(0xFF4CAF50) else Color.Gray,
                                title = "Estado",
                                value = if (uiState.cacheSize > 0) "Activo" else "Vacío"
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(AppSpacing.spacing16))

                // Refresh button
                OutlinedButton(
                    onClick = { viewModel.loadStats() },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(AppCornerRadius.medium),
                    colors = ButtonDefaults.outlinedButtonColors(
                        contentColor = AppColors.textPrimary
                    )
                ) {
                    Icon(
                        imageVector = Icons.Default.Refresh,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(AppSpacing.spacing8))
                    Text(
                        text = "Actualizar estadísticas",
                        fontSize = 14.sp
                    )
                }

                Spacer(modifier = Modifier.height(AppSpacing.spacing32))
            }
        }
    }
}

@Composable
private fun CacheStatRow(
    icon: ImageVector,
    iconColor: Color,
    title: String,
    value: String
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = AppSpacing.spacing4),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            modifier = Modifier.size(24.dp),
            tint = iconColor
        )

        Spacer(modifier = Modifier.width(AppSpacing.spacing12))

        Text(
            text = title,
            fontSize = 14.sp,
            color = AppColors.textSecondary,
            modifier = Modifier.weight(1f)
        )

        Text(
            text = value,
            fontSize = 14.sp,
            fontWeight = FontWeight.Medium,
            color = AppColors.textPrimary
        )
    }
}
