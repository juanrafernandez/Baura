package com.jrlabs.baura.ui.screens.library.similarity

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddCircleOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.hilt.navigation.compose.hiltViewModel
import coil.compose.AsyncImage
import com.jrlabs.baura.R
import com.jrlabs.baura.ui.theme.AppColors
import com.jrlabs.baura.ui.theme.AppSpacing

/**
 * Botón "Se parece a…" de la ficha de un perfume probado. Sin votos abre el selector; con votos muestra
 * cuántos y abre la lista para verlos, cambiarlos, quitarlos o añadir otro (como iOS).
 */
@Composable
fun SimilarToSection(perfumeKey: String, viewModel: SimilarToViewModel = hiltViewModel()) {
    val uiState by viewModel.uiState.collectAsState()
    LaunchedEffect(perfumeKey) { viewModel.load(perfumeKey) }

    var showVotes by remember { mutableStateOf(false) }
    var showPicker by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf<SimilarToVote?>(null) }
    val count = uiState.votes.size

    OutlinedButton(
        onClick = { if (count > 0) showVotes = true else showPicker = true },
        modifier = Modifier.fillMaxWidth().padding(horizontal = AppSpacing.screenHorizontal),
        shape = RoundedCornerShape(10.dp),
        border = androidx.compose.foundation.BorderStroke(1.dp, AppColors.brandAccent.copy(alpha = 0.5f)),
        enabled = uiState.perfume != null
    ) {
        Text(
            text = if (count > 0) stringResource(R.string.similar_to_button_count, count) else stringResource(R.string.similar_to_button),
            color = AppColors.brandAccent,
            fontWeight = FontWeight.Medium,
            fontSize = 14.sp
        )
    }

    val perfume = uiState.perfume ?: return
    if (showVotes) {
        SimilarToVotesDialog(
            votes = uiState.votes,
            onEdit = { editing = it },
            onAdd = { showPicker = true },
            onDone = { showVotes = false }
        )
    }
    if (showPicker || editing != null) {
        val vote = editing
        // Se cierra sola al guardar (la hoja espera un momento con el aviso de éxito)
        SimilarityOpinionSheetDialog {
            SimilarityOpinionSheet(
                addedPerfume = perfume,
                userCollection = uiState.collection,
                onSave = { similarTo, percent -> viewModel.save(similarTo, percent) },
                onDismiss = {
                    showPicker = false
                    editing = null
                    viewModel.clearSaveSuccess()
                },
                isSaving = uiState.isSaving,
                saveSuccess = uiState.saveSuccess,
                catalogSearch = viewModel::search,
                excludedKeys = if (vote == null) uiState.votes.map { it.other.perfumeId }.toSet() else emptySet(),
                editing = vote?.let { it.other to it.percent },
                onRemove = vote?.let {
                    {
                        viewModel.remove(it)
                        editing = null
                    }
                }
            )
        }
    }
    // Sin votos ya no hay lista que mostrar
    LaunchedEffect(count) { if (count == 0) showVotes = false }
}

@Composable
private fun SimilarityOpinionSheetDialog(content: @Composable () -> Unit) {
    Dialog(
        onDismissRequest = {},
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)
    ) { content() }
}

/** Lista de votos (SimilarToVotesSheet en iOS) */
@Composable
private fun SimilarToVotesDialog(
    votes: List<SimilarToVote>,
    onEdit: (SimilarToVote) -> Unit,
    onAdd: () -> Unit,
    onDone: () -> Unit
) {
    Dialog(
        onDismissRequest = onDone,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)
    ) {
        Column(
            Modifier.fillMaxSize()
                .background(Brush.verticalGradient(listOf(Color(0xFFE8D9C0), Color(0xFFF2E9DC), Color.White), endY = 1200f))
                .statusBarsPadding().navigationBarsPadding()
        ) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                Spacer(Modifier.width(64.dp))
                Text(stringResource(R.string.similar_to_title), fontSize = 17.sp, fontWeight = FontWeight.SemiBold,
                    color = AppColors.textPrimary, modifier = Modifier.weight(1f), textAlign = androidx.compose.ui.text.style.TextAlign.Center)
                TextButton(onClick = onDone) {
                    Text(stringResource(R.string.similar_done), color = AppColors.brandAccent, fontWeight = FontWeight.SemiBold)
                }
            }
            LazyColumn(Modifier.weight(1f)) {
                item {
                    Text(stringResource(R.string.similar_your_votes), fontSize = 11.sp, letterSpacing = 1.sp,
                        color = AppColors.textSecondary,
                        modifier = Modifier.padding(horizontal = AppSpacing.screenHorizontal).padding(top = 20.dp, bottom = 8.dp))
                }
                items(votes, key = { it.other.perfumeId }) { vote ->
                    Row(
                        Modifier.fillMaxWidth().clickable { onEdit(vote) }
                            .padding(horizontal = AppSpacing.screenHorizontal, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        AsyncImage(
                            model = vote.other.perfumeImageURL, contentDescription = null, contentScale = ContentScale.Fit,
                            modifier = Modifier.size(50.dp).clip(RoundedCornerShape(8.dp)).background(Color.White)
                        )
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(vote.other.perfumeName, fontSize = 14.sp, fontWeight = FontWeight.Medium,
                                color = AppColors.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(vote.other.perfumeBrand, fontSize = 12.sp, color = AppColors.textSecondary, maxLines = 1)
                        }
                        Text("${vote.percent}%", fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = AppColors.textPrimary)
                        Spacer(Modifier.width(8.dp))
                        Icon(Icons.Filled.Edit, contentDescription = null, tint = AppColors.textSecondary.copy(alpha = 0.7f),
                            modifier = Modifier.size(16.dp))
                    }
                }
                item {
                    Row(
                        Modifier.fillMaxWidth().padding(horizontal = AppSpacing.screenHorizontal).padding(top = 20.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .border(1.dp, AppColors.brandAccent.copy(alpha = 0.5f), RoundedCornerShape(10.dp))
                            .clickable(onClick = onAdd).padding(vertical = 12.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Filled.AddCircleOutline, contentDescription = null, tint = AppColors.brandAccent, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(stringResource(R.string.similar_add_another), color = AppColors.brandAccent, fontSize = 14.sp, fontWeight = FontWeight.Medium)
                    }
                }
            }
        }
    }
}
