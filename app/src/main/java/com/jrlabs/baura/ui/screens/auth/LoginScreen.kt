package com.jrlabs.baura.ui.screens.auth

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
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
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import com.jrlabs.baura.R
import com.jrlabs.baura.ui.components.buttons.AppButton
import com.jrlabs.baura.ui.components.buttons.AppButtonStyle
import com.jrlabs.baura.ui.theme.*

/**
 * Login Screen - equivalent to LoginView.swift
 * Design: Header with gradient + white card at bottom
 */
@Composable
fun LoginScreen(
    onNavigateToRegister: () -> Unit,
    onNavigateToForgotPassword: () -> Unit,
    onLoginSuccess: () -> Unit,
    viewModel: AuthViewModel = hiltViewModel()
) {
    val authState by viewModel.authState.collectAsState()
    val context = LocalContext.current

    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var passwordVisible by remember { mutableStateOf(false) }

    // Navigate on successful auth
    LaunchedEffect(authState.isAuthenticated) {
        if (authState.isAuthenticated) {
            onLoginSuccess()
        }
    }

    // iOS champan gradient uses colors at 50% opacity + white at end
    val champanGradient = Brush.verticalGradient(
        colors = listOf(
            Color(0xFFA68B4E).copy(alpha = 0.5f),  // accentGoldDark @ 50%
            Color(0xFFC4A962).copy(alpha = 0.5f),  // brandAccent @ 50%
            Color(0xFFD4B97A).copy(alpha = 0.5f),  // brandAccentLight @ 50%
            Color.White
        )
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(brush = champanGradient)
    ) {
        // Header Section - in the gradient area
        LoginHeader(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.TopCenter)
        )

        // White Card Section - at the bottom
        LoginCard(
            email = email,
            onEmailChange = { email = it },
            password = password,
            onPasswordChange = { password = it },
            passwordVisible = passwordVisible,
            onPasswordVisibilityToggle = { passwordVisible = !passwordVisible },
            authState = authState,
            onLogin = { viewModel.signInWithEmail(email, password) },
            onGoogleSignIn = { viewModel.initiateGoogleSignIn(context) },
            onAppleSignIn = { /* Apple Sign-In not available on Android */ },
            onForgotPassword = onNavigateToForgotPassword,
            onNavigateToRegister = onNavigateToRegister,
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.BottomCenter)
        )
    }
}

@Composable
private fun LoginHeader(
    modifier: Modifier = Modifier
) {
    // iOS: VStack { Spacer(); content; Spacer() } - centers content vertically
    Column(
        modifier = modifier.padding(top = 80.dp), // More space from status bar
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Logo
        Image(
            painter = painterResource(id = R.drawable.logo),
            contentDescription = "Baura Logo",
            modifier = Modifier.size(100.dp)
        )

        Spacer(modifier = Modifier.height(12.dp))

        // "Hola!" text - Georgia 40pt, tracking 1
        Text(
            text = stringResource(R.string.hello),
            fontSize = 40.sp,
            fontFamily = FontFamily.Serif,
            fontWeight = FontWeight.Normal,
            color = Color.White,
            letterSpacing = 1.sp
        )

        Spacer(modifier = Modifier.height(12.dp))

        // "Bienvenido a Baura" text - Georgia 25pt, tracking 0.5
        Text(
            text = stringResource(R.string.welcome_to_baura),
            fontSize = 25.sp,
            fontFamily = FontFamily.Serif,
            fontWeight = FontWeight.Normal,
            color = Color.White.copy(alpha = 0.9f),
            letterSpacing = 0.5.sp
        )
    }
}

@Composable
private fun LoginCard(
    email: String,
    onEmailChange: (String) -> Unit,
    password: String,
    onPasswordChange: (String) -> Unit,
    passwordVisible: Boolean,
    onPasswordVisibilityToggle: () -> Unit,
    authState: AuthState,
    onLogin: () -> Unit,
    onGoogleSignIn: () -> Unit,
    onAppleSignIn: () -> Unit,
    onForgotPassword: () -> Unit,
    onNavigateToRegister: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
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
            // Email field
            IconTextField(
                value = email,
                onValueChange = onEmailChange,
                placeholder = stringResource(R.string.email),
                icon = Icons.Default.Email,
                keyboardType = KeyboardType.Email,
                imeAction = ImeAction.Next,
                modifier = Modifier.padding(top = 30.dp)
            )

            Spacer(modifier = Modifier.height(20.dp))

            // Password field
            IconTextField(
                value = password,
                onValueChange = onPasswordChange,
                placeholder = stringResource(R.string.password),
                icon = Icons.Default.Lock,
                isPassword = true,
                passwordVisible = passwordVisible,
                onPasswordVisibilityToggle = onPasswordVisibilityToggle,
                keyboardType = KeyboardType.Password,
                imeAction = ImeAction.Done
            )

            // Forgot password link
            Box(
                modifier = Modifier.fillMaxWidth(),
                contentAlignment = Alignment.CenterEnd
            ) {
                TextButton(
                    onClick = onForgotPassword,
                    contentPadding = PaddingValues(horizontal = 0.dp, vertical = 4.dp)
                ) {
                    Text(
                        text = stringResource(R.string.forgot_password),
                        fontSize = 12.sp,
                        color = AppColors.brandAccent
                    )
                }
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

            // Login button
            AppButton(
                text = stringResource(R.string.login),
                onClick = onLogin,
                isLoading = authState.isLoading,
                enabled = email.isNotBlank() && password.isNotBlank(),
                style = AppButtonStyle.Primary,
                modifier = Modifier.fillMaxWidth()
            )

            // Separator
            OrSeparator(
                text = stringResource(R.string.or_login_with),
                modifier = Modifier.padding(vertical = 10.dp)
            )

            // Social login buttons
            Row(
                horizontalArrangement = Arrangement.spacedBy(25.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                SocialLoginButton(
                    iconResId = R.drawable.icon_google,
                    contentDescription = "Google",
                    onClick = onGoogleSignIn
                )
                SocialLoginButton(
                    iconResId = R.drawable.icon_apple,
                    contentDescription = "Apple",
                    onClick = onAppleSignIn
                )
            }

            Spacer(modifier = Modifier.height(24.dp))

            // Register link
            Row(
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(bottom = AppSpacing.sectionSpacing)
            ) {
                Text(
                    text = stringResource(R.string.not_registered),
                    fontSize = 12.sp,
                    color = AppColors.textSecondary
                )
                Text(
                    text = stringResource(R.string.register_here),
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    color = AppColors.brandAccent,
                    modifier = Modifier.clickable { onNavigateToRegister() }
                )
            }
        }
    }
}

@Composable
private fun IconTextField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector? = null,
    isPassword: Boolean = false,
    passwordVisible: Boolean = false,
    onPasswordVisibilityToggle: (() -> Unit)? = null,
    keyboardType: KeyboardType = KeyboardType.Text,
    imeAction: ImeAction = ImeAction.Next,
    modifier: Modifier = Modifier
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
            icon?.let {
                Icon(
                    imageVector = it,
                    contentDescription = null,
                    tint = Color.Gray.copy(alpha = 0.6f),
                    modifier = Modifier.size(20.dp)
                )
            }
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
        modifier = modifier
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

@Composable
private fun OrSeparator(
    text: String,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        HorizontalDivider(
            modifier = Modifier.weight(1f),
            color = Color.Gray.copy(alpha = 0.5f)
        )
        Text(
            text = text,
            fontSize = 12.sp,
            color = Color.Gray,
            modifier = Modifier.padding(horizontal = 12.dp)
        )
        HorizontalDivider(
            modifier = Modifier.weight(1f),
            color = Color.Gray.copy(alpha = 0.5f)
        )
    }
}

@Composable
private fun SocialLoginButton(
    iconResId: Int,
    contentDescription: String,
    onClick: () -> Unit,
    isLoading: Boolean = false
) {
    Surface(
        modifier = Modifier
            .size(50.dp)
            .shadow(elevation = 2.dp, shape = CircleShape)
            .clickable(enabled = !isLoading) { onClick() },
        shape = CircleShape,
        color = Color.White
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.fillMaxSize()
        ) {
            if (isLoading) {
                CircularProgressIndicator(
                    modifier = Modifier.size(24.dp),
                    color = AppColors.brandAccent,
                    strokeWidth = 2.dp
                )
            } else {
                Image(
                    painter = painterResource(id = iconResId),
                    contentDescription = contentDescription,
                    modifier = Modifier.size(25.dp)
                )
            }
        }
    }
}
