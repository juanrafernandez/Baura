package com.jrlabs.baura.ui.components.inputs

import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jrlabs.baura.ui.theme.AppColors
import com.jrlabs.baura.ui.theme.AppCornerRadius
import com.jrlabs.baura.ui.theme.AppSpacing

/**
 * Icon position for AppTextField
 */
enum class IconPosition {
    LEADING,
    TRAILING
}

/**
 * AppTextField - Unified text field component
 * Equivalent to AppTextField.swift in iOS
 *
 * Features:
 * - Leading/trailing icons
 * - States: normal, focus, error, disabled
 * - Secure fields (password)
 * - Visual validation
 */
@Composable
fun AppTextField(
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    placeholder: String = "",
    icon: String? = null,
    iconPosition: IconPosition = IconPosition.LEADING,
    isSecure: Boolean = false,
    isEnabled: Boolean = true,
    errorMessage: String? = null,
    helpText: String? = null,
    keyboardType: KeyboardType = KeyboardType.Text,
    imeAction: ImeAction = ImeAction.Default,
    onImeAction: (() -> Unit)? = null,
    singleLine: Boolean = true
) {
    var isFocused by remember { mutableStateOf(false) }
    var isPasswordVisible by remember { mutableStateOf(false) }

    val hasError = errorMessage != null

    val borderColor = when {
        hasError -> AppColors.feedbackError
        isFocused -> AppColors.borderFocus
        else -> AppColors.borderPrimary
    }

    val backgroundColor = if (isEnabled) {
        AppColors.surfaceCard
    } else {
        AppColors.backgroundSecondary
    }

    Column(modifier = modifier) {
        // Input field
        Surface(
            shape = RoundedCornerShape(AppCornerRadius.medium),
            color = backgroundColor,
            modifier = Modifier
                .fillMaxWidth()
                .border(
                    width = if (isFocused || hasError) 2.dp else 1.dp,
                    color = borderColor,
                    shape = RoundedCornerShape(AppCornerRadius.medium)
                )
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = AppSpacing.spacing16, vertical = AppSpacing.spacing12),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(AppSpacing.spacing12)
            ) {
                // Leading icon
                if (icon != null && iconPosition == IconPosition.LEADING) {
                    IconText(
                        icon = icon,
                        tint = if (hasError) AppColors.feedbackError else AppColors.iconSecondary
                    )
                }

                // Text field
                Box(modifier = Modifier.weight(1f)) {
                    BasicTextFieldWithPlaceholder(
                        value = value,
                        onValueChange = onValueChange,
                        placeholder = placeholder,
                        isSecure = isSecure && !isPasswordVisible,
                        isEnabled = isEnabled,
                        keyboardType = keyboardType,
                        imeAction = imeAction,
                        onImeAction = onImeAction,
                        singleLine = singleLine,
                        onFocusChanged = { isFocused = it }
                    )
                }

                // Trailing: password toggle or trailing icon
                if (isSecure) {
                    IconButton(
                        onClick = { isPasswordVisible = !isPasswordVisible },
                        modifier = Modifier.size(24.dp)
                    ) {
                        Text(
                            text = if (isPasswordVisible) "👁️" else "👁️‍🗨️",
                            fontSize = 16.sp
                        )
                    }
                } else if (icon != null && iconPosition == IconPosition.TRAILING) {
                    IconText(
                        icon = icon,
                        tint = if (hasError) AppColors.feedbackError else AppColors.iconSecondary
                    )
                }
            }
        }

        // Error or help text
        if (errorMessage != null) {
            Spacer(modifier = Modifier.height(AppSpacing.spacing4))
            Row(
                horizontalArrangement = Arrangement.spacedBy(AppSpacing.spacing4),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "⚠️",
                    fontSize = 12.sp
                )
                Text(
                    text = errorMessage,
                    fontSize = 12.sp,
                    color = AppColors.feedbackError
                )
            }
        } else if (helpText != null) {
            Spacer(modifier = Modifier.height(AppSpacing.spacing4))
            Text(
                text = helpText,
                fontSize = 12.sp,
                color = AppColors.textTertiary
            )
        }
    }
}

@Composable
private fun BasicTextFieldWithPlaceholder(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    isSecure: Boolean,
    isEnabled: Boolean,
    keyboardType: KeyboardType,
    imeAction: ImeAction,
    onImeAction: (() -> Unit)?,
    singleLine: Boolean,
    onFocusChanged: (Boolean) -> Unit
) {
    TextField(
        value = value,
        onValueChange = onValueChange,
        placeholder = {
            Text(
                text = placeholder,
                color = AppColors.textTertiary
            )
        },
        enabled = isEnabled,
        singleLine = singleLine,
        visualTransformation = if (isSecure) PasswordVisualTransformation() else VisualTransformation.None,
        keyboardOptions = KeyboardOptions(
            keyboardType = keyboardType,
            imeAction = imeAction
        ),
        keyboardActions = KeyboardActions(
            onDone = { onImeAction?.invoke() },
            onSearch = { onImeAction?.invoke() },
            onGo = { onImeAction?.invoke() }
        ),
        colors = TextFieldDefaults.colors(
            focusedContainerColor = Color.Transparent,
            unfocusedContainerColor = Color.Transparent,
            disabledContainerColor = Color.Transparent,
            focusedIndicatorColor = Color.Transparent,
            unfocusedIndicatorColor = Color.Transparent,
            disabledIndicatorColor = Color.Transparent,
            focusedTextColor = AppColors.textPrimary,
            unfocusedTextColor = AppColors.textPrimary,
            disabledTextColor = AppColors.textDisabled
        ),
        modifier = Modifier
            .fillMaxWidth()
            .onFocusChanged { onFocusChanged(it.isFocused) }
    )
}

@Composable
private fun IconText(
    icon: String,
    tint: Color
) {
    // Map icon names to emoji/text (simplified approach)
    val iconText = when (icon) {
        "envelope", "email" -> "✉️"
        "lock", "password" -> "🔒"
        "person", "user" -> "👤"
        "magnifyingglass", "search" -> "🔍"
        "phone" -> "📱"
        "calendar" -> "📅"
        "location" -> "📍"
        else -> "•"
    }

    Text(
        text = iconText,
        fontSize = 16.sp
    )
}

// Convenience composables
object AppTextFields {
    @Composable
    fun Email(
        value: String,
        onValueChange: (String) -> Unit,
        modifier: Modifier = Modifier,
        placeholder: String = "Email",
        errorMessage: String? = null
    ) = AppTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = modifier,
        placeholder = placeholder,
        icon = "envelope",
        iconPosition = IconPosition.LEADING,
        errorMessage = errorMessage,
        keyboardType = KeyboardType.Email,
        imeAction = ImeAction.Next
    )

    @Composable
    fun Password(
        value: String,
        onValueChange: (String) -> Unit,
        modifier: Modifier = Modifier,
        placeholder: String = "Contraseña",
        errorMessage: String? = null
    ) = AppTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = modifier,
        placeholder = placeholder,
        icon = "lock",
        iconPosition = IconPosition.LEADING,
        isSecure = true,
        errorMessage = errorMessage,
        keyboardType = KeyboardType.Password,
        imeAction = ImeAction.Done
    )

    @Composable
    fun Search(
        value: String,
        onValueChange: (String) -> Unit,
        modifier: Modifier = Modifier,
        placeholder: String = "Buscar...",
        onSearch: (() -> Unit)? = null
    ) = AppTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = modifier,
        placeholder = placeholder,
        icon = "magnifyingglass",
        iconPosition = IconPosition.LEADING,
        keyboardType = KeyboardType.Text,
        imeAction = ImeAction.Search,
        onImeAction = onSearch
    )
}
