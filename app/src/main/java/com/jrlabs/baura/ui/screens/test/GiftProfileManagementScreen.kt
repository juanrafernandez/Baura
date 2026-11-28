package com.jrlabs.baura.ui.screens.test

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.jrlabs.baura.ui.components.dialogs.EdgeToEdgeDialog
import androidx.hilt.navigation.compose.hiltViewModel
import com.jrlabs.baura.data.model.UnifiedProfile
import com.jrlabs.baura.ui.components.cards.ProfileListCard
import com.jrlabs.baura.ui.components.cards.getFamilyColor
import com.jrlabs.baura.ui.theme.AppColors
import com.jrlabs.baura.ui.theme.AppSpacing

/**
 * GiftProfileManagementScreen - Manage gift profiles
 * Equivalent to GiftProfileManagementView.swift in iOS
 *
 * Features:
 * - List of gift profiles
 * - Tap to view profile details and recommendations
 * - Swipe to delete (or tap delete icon)
 * - Reorder profiles (future)
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GiftProfileManagementScreen(
    onDismiss: () -> Unit,
    onNavigateToPerfumeDetail: (String) -> Unit = {},
    viewModel: GiftProfileManagementViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsState()

    // State for dialogs
    var selectedProfile by remember { mutableStateOf<UnifiedProfile?>(null) }
    var profileToDelete by remember { mutableStateOf<UnifiedProfile?>(null) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = "Perfiles de Regalo",
                        fontFamily = FontFamily.Serif,
                        fontSize = 18.sp,
                        color = AppColors.textPrimary
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onDismiss) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Volver",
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
            Column(modifier = Modifier.fillMaxSize()) {
                // Header text
                Column(
                    modifier = Modifier
                        .padding(horizontal = AppSpacing.screenHorizontal)
                        .padding(top = AppSpacing.spacing16, bottom = 12.dp)
                ) {
                    Text(
                        text = "Gestiona tus perfiles de regalo",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Medium,
                        color = AppColors.textPrimary
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "Toca un perfil para verlo. Desliza hacia la izquierda para eliminar.",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Light,
                        color = AppColors.textSecondary
                    )
                }

                // Profile list
                when {
                    uiState.isLoading -> {
                        Box(
                            modifier = Modifier.fillMaxSize(),
                            contentAlignment = Alignment.Center
                        ) {
                            CircularProgressIndicator(color = AppColors.brandAccent)
                        }
                    }
                    uiState.profiles.isEmpty() -> {
                        Box(
                            modifier = Modifier.fillMaxSize(),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "No tienes perfiles de regalo guardados",
                                fontSize = 14.sp,
                                color = AppColors.textSecondary
                            )
                        }
                    }
                    else -> {
                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(
                                horizontal = AppSpacing.screenHorizontal,
                                vertical = 8.dp
                            ),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            items(
                                items = uiState.profiles,
                                key = { it.id ?: it.name }
                            ) { profile ->
                                SwipeableGiftProfileCard(
                                    profile = profile,
                                    onClick = { selectedProfile = profile },
                                    onDelete = { profileToDelete = profile }
                                )
                            }

                            item {
                                Spacer(modifier = Modifier.height(32.dp))
                            }
                        }
                    }
                }
            }
        }
    }

    // Profile Results Dialog (edge-to-edge)
    selectedProfile?.let { profile ->
        EdgeToEdgeDialog(
            onDismissRequest = { selectedProfile = null },
            dismissOnBackPress = true,
            dismissOnClickOutside = false
        ) {
            ProfileResultsScreen(
                profile = profile,
                onDismiss = { selectedProfile = null },
                onPerfumeClick = onNavigateToPerfumeDetail,
                isFromTest = false
            )
        }
    }

    // Delete Confirmation Dialog
    profileToDelete?.let { profile ->
        AlertDialog(
            onDismissRequest = { profileToDelete = null },
            title = {
                Text(
                    text = "Confirmar Eliminacion",
                    fontFamily = FontFamily.Serif
                )
            },
            text = {
                Text("¿Estas seguro de que deseas eliminar el perfil '${profile.displayName}'?")
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        profile.id?.let { viewModel.deleteProfile(it) }
                        profileToDelete = null
                    }
                ) {
                    Text(
                        text = "Eliminar",
                        color = AppColors.feedbackError
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { profileToDelete = null }) {
                    Text("Cancelar")
                }
            }
        )
    }
}

/**
 * Swipeable gift profile card with delete action
 */
@Composable
private fun SwipeableGiftProfileCard(
    profile: UnifiedProfile,
    onClick: () -> Unit,
    onDelete: () -> Unit
) {
    // Get family colors
    val families = listOf(profile.primaryFamily) + profile.subfamilies.take(2)
    val familyColors = families.map { getFamilyColor(it) }

    // Use summary or generate description
    val description = profile.summary.ifEmpty {
        getGiftProfileDescription(profile.primaryFamily)
    }

    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .weight(1f)
                .clickable(onClick = onClick)
        ) {
            ProfileListCard(
                title = profile.displayName,
                description = description,
                familyColors = familyColors,
                filterCount = profile.dismissedPerfumeIds?.size ?: 0
            )
        }

        // Delete button
        IconButton(
            onClick = onDelete,
            modifier = Modifier.padding(start = 8.dp)
        ) {
            Icon(
                imageVector = Icons.Default.Delete,
                contentDescription = "Eliminar",
                tint = AppColors.feedbackError.copy(alpha = 0.7f)
            )
        }
    }
}

/**
 * Get description for gift profile based on primary family
 */
private fun getGiftProfileDescription(familyKey: String): String {
    return when (familyKey.lowercase()) {
        "aquatic", "acuaticos" -> "Fragancias frescas y marinas"
        "citrus", "citricos" -> "Fragancias citricas y energizantes"
        "floral", "florales" -> "Fragancias florales y romanticas"
        "fruity", "frutales" -> "Fragancias frutales y dulces"
        "gourmand" -> "Fragancias golosas y deliciosas"
        "green", "verdes" -> "Fragancias verdes y naturales"
        "oriental", "orientales" -> "Fragancias orientales y calidas"
        "spicy", "especiados" -> "Fragancias especiadas y con caracter"
        "woody", "amaderados" -> "Fragancias amaderadas y elegantes"
        else -> "Perfil de regalo personalizado"
    }
}
