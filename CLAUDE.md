# Baura - Android App

## Para un agente que retoma el proyecto

1. **Hoja de ruta:** `docs/IOS_PARITY.md`. Ahí está todo lo que cambió en iOS y en Firebase desde febrero de 2026, por prioridad. Empieza por P0.
2. **La referencia es la app de iOS:** `~/Documents/GitHub/MyFragance`. Su `CLAUDE.md` tiene el modelo de datos, los valores válidos del catálogo y las reglas del proyecto. Las reglas de Firestore están en `MyFragance/firestore.rules`.
3. **Prueba tú mismo:** compila, pasa los tests, instala en el emulador `Pixel_7` y lee el logcat. No pidas al usuario que pruebe a mano lo que puedes comprobar tú. Las cuentas de prueba y los comandos están al final de `docs/IOS_PARITY.md`.
4. **Una rama y una PR pequeña por cambio.** No hagas merge sin que el usuario lo pida.
5. **Este repo es público.** Nunca commitees `Secrets.kt`, `google-services.json`, el keystore ni contraseñas.
6. **No inventes datos:** si un valor no se conoce, se deja vacío y se muestra "No especificado".
7. **Logs:** usa `AppLogger`, nunca `println` ni `Log` directo.

## Overview

Baura es la versión Android de la aplicación de descubrimiento de perfumes. Es un clon de la app iOS MyFragance (PerfBeta), implementado en Kotlin nativo con Jetpack Compose.

## Tech Stack

- **Language**: Kotlin 2.0
- **UI Framework**: Jetpack Compose + Material 3
- **Architecture**: MVVM + Repository Pattern
- **Dependency Injection**: Hilt
- **Database**: Firebase Firestore
- **Authentication**: Firebase Auth (Email, Google Sign-In)
- **Image Loading**: Coil
- **Local Storage**: DataStore Preferences + File Cache
- **Async**: Kotlin Coroutines + Flow

## Project Structure

```
app/src/main/java/com/jrlabs/baura/
├── app/                    # Application & MainActivity
├── config/                 # Configuration (sin secretos: la app no lleva secretos de servidor)
├── data/
│   ├── local/             # CacheManager, MetadataIndexManager
│   ├── model/             # Data models (Perfume, User, Profile, etc.)
│   │   └── enums/         # Enums (Gender, Season, Occasion, etc.)
│   ├── remote/            # Firebase services
│   └── repository/        # Repositories
├── di/                    # Hilt modules
├── ui/
│   ├── theme/             # Design System (Colors, Typography, Dimensions)
│   ├── components/        # Reusable UI components
│   │   ├── buttons/       # AppButton, etc.
│   │   ├── cards/         # PerfumeCard, ProfileCard
│   │   ├── inputs/        # Form inputs
│   │   └── feedback/      # Loading, Error states
│   ├── navigation/        # Navigation setup
│   └── screens/           # Feature screens
│       ├── auth/          # Login, Register
│       ├── home/          # Home tab
│       ├── test/          # Olfactory test
│       ├── library/       # Wishlist, Tried perfumes
│       ├── explore/       # Search & Filter
│       ├── settings/      # Settings & Profile
│       ├── splash/        # Splash screen
│       └── onboarding/    # Onboarding flow
└── utils/                 # Utilities (AppLogger, etc.)
```

## Key Features

1. **Authentication**: Email/Password and Google Sign-In
2. **Olfactory Test**: Personalized fragrance profiling
3. **Recommendations**: AI-powered perfume suggestions
4. **Library**: Wishlist and tried perfumes management
5. **Explore**: Search and filter perfumes
6. **Caching**: Permanent cache with incremental sync

## Design System

The design system mirrors the iOS DesignTokens.swift:

- **Colors**: AppColors (brand, background, text, feedback)
- **Typography**: AppTypography (Georgia for titles, System for body)
- **Spacing**: AppSpacing (8pt grid system)
- **Corner Radius**: AppCornerRadius
- **Elevation**: AppElevation

## Firebase Structure

Uses the same Firestore structure as iOS:

```
firestore/
├── perfumes/               # Perfume database
├── users/
│   ├── {userId}/
│   │   ├── profiles/       # User's olfactory profiles
│   │   ├── wishlist/       # Wishlist items
│   │   └── tried_perfumes/ # Tried perfumes
├── deleted_perfumes/       # Perfumes borrados (para la sincronización incremental)
├── community_similarities/ # Votos de similitud entre perfumes
├── questions/              # Preguntas del test (iOS usa una sola colección con _metadata)
├── brands/
├── families/
└── notes/
```

## Build & Run

1. Add `google-services.json` to `app/` folder
2. Open in Android Studio
3. Sync Gradle
4. Run on device/emulator (min SDK 26)

## Important Notes

- Versión del índice del catálogo: **16**, la misma que iOS (`MetadataIndexManager.CURRENT_INDEX_VERSION`). Subirla obliga a descargar el índice entero. El sync incremental usa cursores con la hora del servidor (`updatedAt` y `deleted_perfumes.deletedAt`), corre una vez por sesión tras el login (`AppStartupService`) y la caché vive en `filesDir`
- Las imágenes se sirven desde `https://storage.googleapis.com/perfbeta-images/` y las sube el harness. Cloudinary y `Secrets.kt` se eliminaron: la app no debe llevar secretos de servidor
- Supports Spanish (es) and English (en) localization
- Uses same algorithm as iOS for recommendations
- Shares Firestore data with iOS app

## Correspondence with iOS

| iOS (Swift) | Android (Kotlin) |
|-------------|-----------------|
| SwiftUI | Jetpack Compose |
| @MainActor | @HiltViewModel |
| Actor | Mutex + Coroutines |
| Combine | Kotlin Flow |
| Kingfisher | Coil |
| @EnvironmentObject | Hilt Injection |
| UserDefaults | DataStore |

## Commands

```bash
# JDK 21 de Homebrew. El JDK de Android Studio es ahora Java 25, que Gradle 8.13 no soporta
export JAVA_HOME=/opt/homebrew/opt/openjdk@21/libexec/openjdk.jdk/Contents/Home

# Build debug APK
./gradlew assembleDebug

# Run tests
./gradlew test

# Run lint
./gradlew lint

# Antes de cada subida a Play: probar la versión de publicación (R8 activado) en el emulador.
# R8 puede romper lo que va por reflexión (los modelos de Firestore): la de depuración no lo detecta
./gradlew assembleRelease && adb uninstall com.jrlabs.baura; adb install app/build/outputs/apk/release/app-release.apk
./gradlew bundleRelease   # app/build/outputs/bundle/release/app-release.aab, firmado con la clave de subida
```
