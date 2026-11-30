package com.jrlabs.baura.ui.screens.auth

import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.material.icons.outlined.Circle
import androidx.compose.material.icons.filled.CheckCircle
import com.jrlabs.baura.utils.PasswordRules
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withLink
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import com.jrlabs.baura.R
import com.jrlabs.baura.ui.components.buttons.AppButton
import com.jrlabs.baura.ui.components.buttons.AppButtonStyle
import com.jrlabs.baura.ui.theme.*

/**
 * Register Screen - equivalent to RegisterView.swift
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RegisterScreen(
    onNavigateBack: () -> Unit,
    onRegisterSuccess: () -> Unit,
    viewModel: AuthViewModel = hiltViewModel()
) {
    val authState by viewModel.authState.collectAsState()

    var displayName by remember { mutableStateOf("") }
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var confirmPassword by remember { mutableStateOf("") }
    var passwordVisible by remember { mutableStateOf(false) }
    var confirmPasswordVisible by remember { mutableStateOf(false) }

    // Navigate on successful registration
    LaunchedEffect(authState.isAuthenticated) {
        if (authState.isAuthenticated) {
            onRegisterSuccess()
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                brush = Brush.verticalGradient(
                    colors = listOf(
                        AppColors.gradientChampagneDark,
                        AppColors.gradientChampagne,
                        AppColors.gradientBeigeWarm
                    )
                )
            )
    ) {
        // Back button
        IconButton(
            onClick = onNavigateBack,
            modifier = Modifier
                .padding(16.dp)
                .align(Alignment.TopStart)
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                contentDescription = "Volver",
                tint = Color.White
            )
        }

        // Header
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .height(220.dp)
                .align(Alignment.TopCenter),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Image(
                painter = painterResource(id = R.drawable.logo),
                contentDescription = "Baura Logo",
                modifier = Modifier.size(60.dp)
            )

            Spacer(modifier = Modifier.height(12.dp))

            Text(
                text = "Crear Cuenta",
                fontSize = 32.sp,
                fontFamily = FontFamily.Serif,
                fontWeight = FontWeight.Normal,
                color = Color.White,
                letterSpacing = 1.sp
            )
        }

        // White Card
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.BottomCenter)
                .shadow(
                    elevation = 5.dp,
                    shape = RoundedCornerShape(topStart = 35.dp, topEnd = 35.dp)
                ),
            shape = RoundedCornerShape(topStart = 35.dp, topEnd = 35.dp),
            color = Color.White
        ) {
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = AppSpacing.screenHorizontal),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Spacer(modifier = Modifier.height(30.dp))

                // Name field
                RegisterTextField(
                    value = displayName,
                    onValueChange = { displayName = it },
                    placeholder = stringResource(R.string.name),
                    icon = Icons.Default.Person,
                    keyboardType = KeyboardType.Text,
                    imeAction = ImeAction.Next
                )

                Spacer(modifier = Modifier.height(16.dp))

                // Email field
                RegisterTextField(
                    value = email,
                    onValueChange = { email = it },
                    placeholder = stringResource(R.string.email),
                    icon = Icons.Default.Email,
                    keyboardType = KeyboardType.Email,
                    imeAction = ImeAction.Next
                )

                Spacer(modifier = Modifier.height(16.dp))

                // Password field
                RegisterTextField(
                    value = password,
                    onValueChange = { password = it },
                    placeholder = stringResource(R.string.password),
                    icon = Icons.Default.Lock,
                    isPassword = true,
                    passwordVisible = passwordVisible,
                    onPasswordVisibilityToggle = { passwordVisible = !passwordVisible },
                    keyboardType = KeyboardType.Password,
                    imeAction = ImeAction.Next
                )

                Spacer(modifier = Modifier.height(16.dp))

                // Requisitos que se marcan mientras se escribe (PasswordRequirementsView en iOS)
                PasswordRequirementsList(password = password, modifier = Modifier.padding(top = 8.dp, start = 4.dp, end = 4.dp))

                Spacer(modifier = Modifier.height(12.dp))

                // Confirm Password field
                RegisterTextField(
                    value = confirmPassword,
                    onValueChange = { confirmPassword = it },
                    placeholder = stringResource(R.string.confirm_password),
                    icon = Icons.Default.Lock,
                    isPassword = true,
                    passwordVisible = confirmPasswordVisible,
                    onPasswordVisibilityToggle = { confirmPasswordVisible = !confirmPasswordVisible },
                    keyboardType = KeyboardType.Password,
                    imeAction = ImeAction.Done
                )

                // Password match error
                if (confirmPassword.isNotEmpty() && password != confirmPassword) {
                    Text(
                        text = stringResource(R.string.passwords_do_not_match),
                        style = AppTypography.bodySmall,
                        color = AppColors.feedbackError,
                        modifier = Modifier.padding(top = 8.dp)
                    )
                }

                // Error message
                authState.error?.let { error ->
                    Text(
                        text = error,
                        style = AppTypography.bodySmall,
                        color = AppColors.feedbackError,
                        modifier = Modifier.padding(vertical = 8.dp)
                    )
                }

                Spacer(modifier = Modifier.height(16.dp))

                // Aviso legal, como SignUpView.swift
                LegalConsentText(modifier = Modifier.fillMaxWidth())

                Spacer(modifier = Modifier.height(16.dp))

                // Register button
                AppButton(
                    text = "Registrarse",
                    onClick = {
                        viewModel.createAccount(email, password, displayName)
                    },
                    isLoading = authState.isLoading,
                    enabled = displayName.isNotBlank() &&
                            email.isNotBlank() &&
                            password.isNotBlank() &&
                            password == confirmPassword &&
                            PasswordRules.isValid(password),
                    style = AppButtonStyle.Primary,
                    modifier = Modifier.fillMaxWidth()
                )

                Spacer(modifier = Modifier.height(24.dp))

                // Login link
                Row(
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(bottom = AppSpacing.sectionSpacing)
                ) {
                    Text(
                        text = "Ya tienes cuenta?",
                        fontSize = 12.sp,
                        color = AppColors.textSecondary
                    )
                    Text(
                        text = "Inicia Sesion",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = AppColors.brandAccent,
                        modifier = Modifier.clickable { onNavigateBack() }
                    )
                }
            }
        }
    }
}

/** "Al crear una cuenta aceptas los Términos de Uso y la Política de Privacidad", con enlaces a baura.app. */
@Composable
internal fun LegalConsentText(modifier: Modifier = Modifier) {
    val linkStyle = TextLinkStyles(SpanStyle(color = AppColors.brandAccent, fontWeight = FontWeight.SemiBold))
    val text = buildAnnotatedString {
        append("Al crear una cuenta aceptas los ")
        withLink(LinkAnnotation.Url(LegalLinks.TERMS_URL, linkStyle)) { append("Términos de Uso") }
        append(" y la ")
        withLink(LinkAnnotation.Url(LegalLinks.PRIVACY_URL, linkStyle)) { append("Política de Privacidad") }
        append(".")
    }
    Text(
        text = text,
        fontSize = 12.sp,
        color = AppColors.textSecondary,
        textAlign = TextAlign.Center,
        modifier = modifier
    )
}

/** Mismas URLs que iOS (SignUpView y SettingsView). */
object LegalLinks {
    const val TERMS_URL = "https://baura.app/terminos"
    const val PRIVACY_URL = "https://baura.app/privacidad"
}

@Composable
private fun RegisterTextField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    isPassword: Boolean = false,
    passwordVisible: Boolean = false,
    onPasswordVisibilityToggle: (() -> Unit)? = null,
    keyboardType: KeyboardType = KeyboardType.Text,
    imeAction: ImeAction = ImeAction.Next
) {
    TextField(
        value = value,
        onValueChange = onValueChange,
        placeholder = {
            Text(
                text = placeholder,
                color = Color.Gray.copy(alpha = 0.6f)
            )
        },
        leadingIcon = {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = Color.Gray.copy(alpha = 0.6f),
                modifier = Modifier.size(20.dp)
            )
        },
        trailingIcon = if (isPassword) {
            {
                IconButton(onClick = { onPasswordVisibilityToggle?.invoke() }) {
                    Icon(
                        imageVector = if (passwordVisible) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                        contentDescription = null,
                        tint = Color.Gray.copy(alpha = 0.6f)
                    )
                }
            }
        } else null,
        visualTransformation = if (isPassword && !passwordVisible) PasswordVisualTransformation() else VisualTransformation.None,
        keyboardOptions = KeyboardOptions(
            keyboardType = keyboardType,
            imeAction = imeAction
        ),
        singleLine = true,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp)),
        colors = TextFieldDefaults.colors(
            focusedContainerColor = Color.Gray.copy(alpha = 0.1f),
            unfocusedContainerColor = Color.Gray.copy(alpha = 0.1f),
            focusedIndicatorColor = Color.Transparent,
            unfocusedIndicatorColor = Color.Transparent,
            cursorColor = AppColors.brandAccent
        )
    )
}

/** Lista de requisitos de la contraseña que se van marcando mientras el usuario escribe, en dos columnas */
@Composable
internal fun PasswordRequirementsList(password: String, modifier: Modifier = Modifier) {
    val checks = PasswordRules.checks(password)
    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(stringResource(R.string.password_needs), style = AppTypography.caption, color = AppColors.textSecondary)
        checks.chunked(2).forEach { row ->
            Row(Modifier.fillMaxWidth()) {
                row.forEach { check ->
                    val label = when (check.requirement) {
                        PasswordRules.Requirement.LENGTH -> stringResource(R.string.password_req_length, PasswordRules.MIN_LENGTH)
                        PasswordRules.Requirement.UPPERCASE -> stringResource(R.string.password_req_uppercase)
                        PasswordRules.Requirement.LOWERCASE -> stringResource(R.string.password_req_lowercase)
                        PasswordRules.Requirement.NUMBER -> stringResource(R.string.password_req_number)
                    }
                    val state = stringResource(if (check.isMet) R.string.password_req_met else R.string.password_req_not_met)
                    Row(
                        modifier = Modifier.weight(1f).semantics(mergeDescendants = true) { stateDescription = state },
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = if (check.isMet) Icons.Filled.CheckCircle else Icons.Outlined.Circle,
                            contentDescription = null,
                            tint = if (check.isMet) AppColors.feedbackSuccess else AppColors.textTertiary,
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            label,
                            style = AppTypography.caption,
                            color = if (check.isMet) AppColors.textPrimary else AppColors.textSecondary
                        )
                    }
                }
                if (row.size == 1) Spacer(Modifier.weight(1f))
            }
        }
    }
}
