package com.jrlabs.baura.ui.screens.search

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DocumentScanner
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.ContextCompat
import coil.compose.AsyncImage
import com.jrlabs.baura.R
import com.jrlabs.baura.data.model.PerfumeMetadata
import com.jrlabs.baura.domain.search.PerfumeCameraReading
import com.jrlabs.baura.domain.search.PerfumeCameraReading.Outcome
import com.jrlabs.baura.domain.search.PerfumeSearchMatcher
import com.jrlabs.baura.ui.theme.AppColors
import com.jrlabs.baura.ui.theme.AppTypography
import com.jrlabs.baura.utils.AppLogger
import kotlinx.coroutines.delay
import java.util.concurrent.Executors

/** Cada cuánto se decide con lo leído (la cámara no avisa si el texto visible no cambia) */
private const val EVALUATION_INTERVAL_MS = 200L
/** Pasado este tiempo sin identificar nada, se ofrece escribir el nombre */
private const val TYPE_INSTEAD_DELAY_MS = 6_000L
/** La coincidencia confirmada se muestra un instante antes de abrir la ficha */
private const val FOUND_DELAY_MS = 450L

/** El dispositivo tiene cámara (sin ella, la búsqueda solo permite escribir) */
fun isScannerSupported(context: Context): Boolean =
    context.packageManager.hasSystemFeature(PackageManager.FEATURE_CAMERA_ANY)

/**
 * Cámara con reconocimiento de texto (ML Kit, en el dispositivo y sin red). Junta lo leído del frasco o la
 * caja mientras se mueve y, cuando lo identifica con seguridad, abre su ficha. Equivale a
 * PerfumeTextScannerView.swift.
 */
@Composable
fun PerfumeTextScanner(
    matcher: PerfumeSearchMatcher,
    onFound: (PerfumeMetadata) -> Unit,
    onClose: () -> Unit,
    onTypeInstead: () -> Unit
) {
    val context = LocalContext.current
    val haptics = LocalHapticFeedback.current
    var cameraAllowed by remember {
        mutableStateOf<Boolean?>(
            if (ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED) true else null
        )
    }
    val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { cameraAllowed = it }

    // Todo lo leído en los últimos segundos (el texto se compone al mover la cámara)
    val reading = remember { PerfumeCameraReading() }
    var candidate by remember { mutableStateOf<PerfumeMetadata?>(null) }
    var options by remember { mutableStateOf<List<PerfumeMetadata>>(emptyList()) }
    var found by remember { mutableStateOf<PerfumeMetadata?>(null) }
    var isTakingLong by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        AppLogger.debug(TAG, "Scanner opened")
        if (cameraAllowed == null) permissionLauncher.launch(Manifest.permission.CAMERA)
    }
    // Los 6 s cuentan desde que la cámara está abierta, no mientras se responde al permiso
    LaunchedEffect(cameraAllowed) {
        if (cameraAllowed != true) return@LaunchedEffect
        delay(TYPE_INSTEAD_DELAY_MS)
        isTakingLong = true
    }

    val confirm: (PerfumeMetadata) -> Unit = { metadata ->
        if (found == null) {
            found = metadata
            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
            AppLogger.debug(TAG, "Camera text: ${reading.text(System.currentTimeMillis()).replace("\n", " | ")}")
            AppLogger.info(TAG, "Camera recognized '${metadata.key}'")
        }
    }

    // Solo se abre la ficha si, con todo lo leído durante al menos un segundo, la marca y el nombre
    // encajan sin ambigüedad y se mantienen un momento
    LaunchedEffect(cameraAllowed) {
        if (cameraAllowed != true) return@LaunchedEffect
        while (found == null) {
            when (val outcome = synchronized(reading) { reading.evaluate(matcher, System.currentTimeMillis()) }) {
                Outcome.Reading -> candidate = null
                is Outcome.Candidate -> { options = emptyList(); candidate = outcome.metadata }
                is Outcome.Options -> {
                    candidate = null
                    if (outcome.matches.map { it.key } != options.map { it.key }) options = outcome.matches
                }
                is Outcome.Confirmed -> { options = emptyList(); candidate = outcome.metadata; confirm(outcome.metadata) }
            }
            delay(EVALUATION_INTERVAL_MS)
        }
    }

    LaunchedEffect(found) {
        found?.let {
            delay(FOUND_DELAY_MS)
            onFound(it)
        }
    }

    Dialog(
        onDismissRequest = onClose,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)
    ) {
        Box(Modifier.fillMaxSize().background(Color.Black)) {
            when (cameraAllowed) {
                true -> {
                    CameraPreview(onLines = { lines ->
                        synchronized(reading) { reading.add(lines, System.currentTimeMillis()) }
                    })
                    Box(
                        Modifier.fillMaxSize().background(
                            Brush.verticalGradient(
                                0f to Color.Black.copy(alpha = 0.45f), 0.35f to Color.Transparent,
                                0.65f to Color.Transparent, 1f to Color.Black.copy(alpha = 0.55f)
                            )
                        )
                    )
                    Viewfinder(isLocked = found != null, modifier = Modifier.align(Alignment.Center).size(280.dp, 180.dp))
                }
                false -> PermissionMessage(Modifier.align(Alignment.Center))
                null -> Unit
            }

            IconButton(
                onClick = onClose,
                modifier = Modifier.align(Alignment.TopEnd).statusBarsPadding().padding(horizontal = 20.dp, vertical = 8.dp)
                    .size(44.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.18f))
            ) {
                Icon(Icons.Filled.Close, contentDescription = stringResource(R.string.search_close), tint = Color.White,
                    modifier = Modifier.size(18.dp))
            }

            if (cameraAllowed == true) {
                StatusPanel(
                    found = found,
                    candidate = candidate,
                    options = options,
                    isTakingLong = isTakingLong,
                    onChoose = confirm,
                    onTypeInstead = onTypeInstead,
                    modifier = Modifier.align(Alignment.BottomCenter).navigationBarsPadding()
                        .padding(horizontal = 20.dp).padding(bottom = 24.dp)
                )
            }
        }
    }
}

@Composable
private fun CameraPreview(onLines: (List<String>) -> Unit) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val analysisExecutor = remember { Executors.newSingleThreadExecutor() }
    val recognizer = remember { PerfumeTextRecognizer(onLines) }

    DisposableEffect(Unit) {
        onDispose {
            ProcessCameraProvider.getInstance(context).get().unbindAll()
            recognizer.close()
            analysisExecutor.shutdown()
        }
    }

    AndroidView(
        modifier = Modifier.fillMaxSize(),
        factory = { ctx ->
            val previewView = PreviewView(ctx).apply { scaleType = PreviewView.ScaleType.FILL_CENTER }
            val providerFuture = ProcessCameraProvider.getInstance(ctx)
            providerFuture.addListener({
                val provider = providerFuture.get()
                val preview = Preview.Builder().build().also { it.surfaceProvider = previewView.surfaceProvider }
                val analysis = ImageAnalysis.Builder()
                    .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                    .build()
                    .also { it.setAnalyzer(analysisExecutor, recognizer) }
                try {
                    provider.unbindAll()
                    provider.bindToLifecycle(lifecycleOwner, CameraSelector.DEFAULT_BACK_CAMERA, preview, analysis)
                } catch (e: Exception) {
                    AppLogger.error(TAG, "Could not start the camera", e)
                }
            }, ContextCompat.getMainExecutor(ctx))
            previewView
        }
    )
}

/** Esquinas del visor; doradas cuando se ha reconocido el perfume */
@Composable
private fun Viewfinder(isLocked: Boolean, modifier: Modifier = Modifier) {
    val scale by animateFloatAsState(if (isLocked) 0.94f else 1f, label = "viewfinder")
    val color = if (isLocked) AppColors.brandAccent else Color.White
    Canvas(modifier.scale(scale)) {
        val length = 28.dp.toPx()
        val r = 8.dp.toPx()
        val w = size.width
        val h = size.height
        val path = Path().apply {
            moveTo(0f, length); lineTo(0f, r); quadraticTo(0f, 0f, r, 0f); lineTo(length, 0f)
            moveTo(w - length, 0f); lineTo(w - r, 0f); quadraticTo(w, 0f, w, r); lineTo(w, length)
            moveTo(w, h - length); lineTo(w, h - r); quadraticTo(w, h, w - r, h); lineTo(w - length, h)
            moveTo(length, h); lineTo(r, h); quadraticTo(0f, h, 0f, h - r); lineTo(0f, h - length)
        }
        drawPath(path, color, style = Stroke(3.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
    }
}

@Composable
private fun StatusPanel(
    found: PerfumeMetadata?,
    candidate: PerfumeMetadata?,
    options: List<PerfumeMetadata>,
    isTakingLong: Boolean,
    onChoose: (PerfumeMetadata) -> Unit,
    onTypeInstead: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier.fillMaxWidth().heightIn(min = 72.dp)
            .clip(RoundedCornerShape(28.dp)).background(Color(0xCC1C1C1E))
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        val shown = found ?: candidate
        when {
            shown == null && options.isNotEmpty() -> Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(stringResource(R.string.scanner_which_one), fontFamily = FontFamily.Serif, fontSize = 13.sp,
                    letterSpacing = 2.sp, color = Color.White.copy(alpha = 0.7f))
                options.forEach { metadata ->
                    Row(
                        Modifier.fillMaxWidth().clickable { onChoose(metadata) },
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Thumbnail(metadata, 36)
                        Spacer(Modifier.width(12.dp))
                        Text(metadata.name, style = AppTypography.titleSmall, color = Color.White, maxLines = 1,
                            overflow = TextOverflow.Ellipsis)
                    }
                }
            }
            shown != null -> {
                Thumbnail(shown, 44)
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(shown.toPerfume().brandName.uppercase(), style = AppTypography.overline, letterSpacing = 1.5.sp,
                        color = Color.White.copy(alpha = 0.7f), maxLines = 1)
                    Text(shown.name, style = AppTypography.titleSmall, color = Color.White, maxLines = 1,
                        overflow = TextOverflow.Ellipsis)
                }
                if (found != null) {
                    Icon(Icons.Filled.CheckCircle, contentDescription = null, tint = AppColors.brandAccent, modifier = Modifier.size(24.dp))
                } else {
                    CircularProgressIndicator(color = Color.White, strokeWidth = 2.dp, modifier = Modifier.size(20.dp))
                }
            }
            else -> {
                Icon(Icons.Filled.DocumentScanner, contentDescription = null, tint = Color.White, modifier = Modifier.size(22.dp))
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        stringResource(if (isTakingLong) R.string.scanner_not_identified else R.string.scanner_point_name),
                        style = AppTypography.labelLarge, color = Color.White
                    )
                    Text(
                        stringResource(if (isTakingLong) R.string.scanner_point_name_brand else R.string.scanner_bottle_or_box),
                        style = AppTypography.bodySmall, color = Color.White.copy(alpha = 0.7f)
                    )
                }
                if (isTakingLong) {
                    Box(
                        Modifier.height(36.dp).clip(CircleShape).background(AppColors.brandAccent)
                            .clickable(onClick = onTypeInstead).padding(horizontal = 12.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(stringResource(R.string.scanner_type_it), style = AppTypography.labelMedium, color = Color.White)
                    }
                }
            }
        }
    }
}

@Composable
private fun Thumbnail(metadata: PerfumeMetadata, size: Int) {
    AsyncImage(
        model = metadata.imageURL,
        contentDescription = null,
        contentScale = ContentScale.Fit,
        modifier = Modifier.size(size.dp).clip(RoundedCornerShape(8.dp)).background(Color.White)
    )
}

/** Sin permiso de cámara: explicar y llevar a los ajustes de la app */
@Composable
private fun PermissionMessage(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    Column(modifier.padding(horizontal = 24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Icon(Icons.Filled.CameraAlt, contentDescription = null, tint = Color.White.copy(alpha = 0.8f), modifier = Modifier.size(40.dp))
        Spacer(Modifier.height(16.dp))
        Text(stringResource(R.string.scanner_permission_message), style = AppTypography.bodyLarge, color = Color.White,
            textAlign = TextAlign.Center)
        Spacer(Modifier.height(16.dp))
        Text(
            stringResource(R.string.scanner_open_settings),
            style = AppTypography.labelLarge,
            color = AppColors.brandAccent,
            modifier = Modifier.clickable {
                context.startActivity(
                    Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", context.packageName, null))
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                )
            }.padding(8.dp)
        )
    }
}

private const val TAG = "PerfumeTextScanner"
