package com.jrlabs.baura.ui.components.buttons

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.jrlabs.baura.ui.theme.*

/**
 * Button styles matching iOS AppButton
 */
enum class AppButtonStyle {
    Primary,
    Secondary,
    Tertiary,
    Destructive,
    Accent
}

/**
 * AppButton - Reusable button component
 * Equivalent to AppButton.swift
 */
@Composable
fun AppButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    style: AppButtonStyle = AppButtonStyle.Primary,
    enabled: Boolean = true,
    isLoading: Boolean = false,
    leadingIcon: @Composable (() -> Unit)? = null,
    trailingIcon: @Composable (() -> Unit)? = null
) {
    val buttonColors = when (style) {
        AppButtonStyle.Primary -> ButtonDefaults.buttonColors(
            containerColor = AppColors.brandPrimary,
            contentColor = AppColors.textInverse,
            disabledContainerColor = AppColors.interactiveDisabled,
            disabledContentColor = AppColors.textDisabled
        )
        AppButtonStyle.Secondary -> ButtonDefaults.outlinedButtonColors(
            containerColor = Color.Transparent,
            contentColor = AppColors.textPrimary,
            disabledContentColor = AppColors.textDisabled
        )
        AppButtonStyle.Tertiary -> ButtonDefaults.textButtonColors(
            contentColor = AppColors.textPrimary,
            disabledContentColor = AppColors.textDisabled
        )
        AppButtonStyle.Destructive -> ButtonDefaults.buttonColors(
            containerColor = AppColors.feedbackError,
            contentColor = AppColors.textInverse,
            disabledContainerColor = AppColors.interactiveDisabled,
            disabledContentColor = AppColors.textDisabled
        )
        AppButtonStyle.Accent -> ButtonDefaults.buttonColors(
            containerColor = AppColors.brandAccent,
            contentColor = AppColors.textOnAccent,
            disabledContainerColor = AppColors.interactiveDisabled,
            disabledContentColor = AppColors.textDisabled
        )
    }

    val shape = RoundedCornerShape(AppCornerRadius.small)

    when (style) {
        AppButtonStyle.Secondary -> {
            OutlinedButton(
                onClick = onClick,
                modifier = modifier.height(52.dp),
                enabled = enabled && !isLoading,
                shape = shape,
                colors = buttonColors,
                border = BorderStroke(
                    width = 1.dp,
                    color = if (enabled) AppColors.borderPrimary else AppColors.interactiveDisabled
                )
            ) {
                ButtonContent(
                    text = text,
                    isLoading = isLoading,
                    leadingIcon = leadingIcon,
                    trailingIcon = trailingIcon
                )
            }
        }
        AppButtonStyle.Tertiary -> {
            TextButton(
                onClick = onClick,
                modifier = modifier.height(52.dp),
                enabled = enabled && !isLoading,
                shape = shape,
                colors = buttonColors
            ) {
                ButtonContent(
                    text = text,
                    isLoading = isLoading,
                    leadingIcon = leadingIcon,
                    trailingIcon = trailingIcon
                )
            }
        }
        else -> {
            Button(
                onClick = onClick,
                modifier = modifier.height(52.dp),
                enabled = enabled && !isLoading,
                shape = shape,
                colors = buttonColors,
                elevation = ButtonDefaults.buttonElevation(
                    defaultElevation = AppElevation.none,
                    pressedElevation = AppElevation.small
                )
            ) {
                ButtonContent(
                    text = text,
                    isLoading = isLoading,
                    leadingIcon = leadingIcon,
                    trailingIcon = trailingIcon
                )
            }
        }
    }
}

@Composable
private fun ButtonContent(
    text: String,
    isLoading: Boolean,
    leadingIcon: @Composable (() -> Unit)?,
    trailingIcon: @Composable (() -> Unit)?
) {
    if (isLoading) {
        CircularProgressIndicator(
            modifier = Modifier.size(20.dp),
            strokeWidth = 2.dp,
            color = LocalContentColor.current
        )
    } else {
        Row(
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            leadingIcon?.let {
                it()
                Spacer(modifier = Modifier.width(AppSpacing.iconTextSpacing))
            }
            Text(
                text = text,
                style = AppTypography.labelLarge
            )
            trailingIcon?.let {
                Spacer(modifier = Modifier.width(AppSpacing.iconTextSpacing))
                it()
            }
        }
    }
}

/**
 * Small icon button variant
 */
@Composable
fun AppIconButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    content: @Composable () -> Unit
) {
    IconButton(
        onClick = onClick,
        modifier = modifier,
        enabled = enabled
    ) {
        content()
    }
}
