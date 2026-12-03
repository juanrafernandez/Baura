package com.jrlabs.baura.ui.screens.splash

import androidx.compose.animation.core.EaseInOut
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jrlabs.baura.R
import com.jrlabs.baura.ui.theme.AppColors
import com.jrlabs.baura.ui.theme.AppTypography

/**
 * Pantalla de la primera carga tras iniciar sesión, mientras se descarga el catálogo entero (AppDataLoadingView
 * de iOS): logo con un latido suave, "Baura", el mensaje y los puntos. Mismo fondo que el splash, para que el
 * paso del splash a esta pantalla no se note
 */
@Composable
fun AppDataLoadingScreen(modifier: Modifier = Modifier) {
    val transition = rememberInfiniteTransition(label = "loadingLogo")
    val logoScale by transition.animateFloat(
        initialValue = 1f,
        targetValue = 1.02f,
        animationSpec = infiniteRepeatable(tween(1500, easing = EaseInOut), RepeatMode.Reverse),
        label = "logoScale"
    )

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(AppColors.launchScreenBackground)
            .padding(horizontal = 32.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Image(
            painter = painterResource(R.drawable.logo),
            contentDescription = null,
            modifier = Modifier.size(120.dp).scale(logoScale)
        )
        Text(
            text = stringResource(R.string.app_name),
            style = AppTypography.displayMedium.copy(fontSize = 32.sp, fontWeight = FontWeight.Light),
            color = AppColors.brandAccent
        )
        Text(
            text = stringResource(R.string.startup_downloading_catalog),
            fontSize = 15.sp,
            color = AppColors.textSecondary,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(top = 16.dp)
        )
        LoadingDotsView()
        Text(
            text = stringResource(R.string.startup_first_time_only),
            fontSize = 13.sp,
            color = AppColors.textSecondary.copy(alpha = 0.8f),
            textAlign = TextAlign.Center
        )
    }
}
