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
 * ProfileManagementScreen - Manage personal olfactory profiles
 * Equivalent to ProfileManagementView.swift in iOS
 *
 * Features:
 * - List of personal profiles
 * - Tap to view profile details
 * - Swipe to delete (or tap delete icon)
 * - Reorder profiles (future)
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProfileManagementScreen(
    onDismiss: () -> Unit,
    onNavigateToPerfumeDetail: (String) -> Unit = {},
    viewModel: ProfileManagementViewModel = hiltViewModel()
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
                        text = "Perfiles Olfativos",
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
                        text = "Gestiona tus perfiles olfativos",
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
                                text = "No tienes perfiles guardados",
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
                                SwipeableProfileCard(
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
                Text("¿Estas seguro de que deseas eliminar el perfil '${profile.name}'?")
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
 * Swipeable profile card with delete action
 */
@Composable
private fun SwipeableProfileCard(
    profile: UnifiedProfile,
    onClick: () -> Unit,
    onDelete: () -> Unit
) {
    // Get family colors
    val families = listOf(profile.primaryFamily) + profile.subfamilies.take(2)
    val familyColors = families.map { getFamilyColor(it) }

    // Get description from primary family
    val description = getFamilyDescription(profile.primaryFamily)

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
                title = profile.name,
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
 * Get family description in Spanish
 */
private fun getFamilyDescription(familyKey: String): String {
    return when (familyKey.lowercase()) {
        "aquatic", "acuaticos" -> "Frescura marina y notas acuaticas"
        "citrus", "citricos" -> "Notas citricas brillantes y energizantes"
        "floral", "florales" -> "Elegancia floral y romanticismo"
        "fruity", "frutales" -> "Dulzura frutal y vitalidad"
        "gourmand" -> "Notas golosas y deliciosas"
        "green", "verdes" -> "Frescura verde y naturaleza"
        "oriental", "orientales" -> "Calidez oriental y sensualidad"
        "spicy", "especiados" -> "Especias calidas y caracter"
        "woody", "amaderados" -> "Elegancia clasica y sofisticacion"
        else -> "Perfil olfativo personalizado"
    }
}
