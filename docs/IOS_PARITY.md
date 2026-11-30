# Paridad con iOS (hoja de ruta)

La app de Android se quedó en febrero de 2026. Desde entonces la app de iOS (repo `MyFragance`, proyecto `PerfBeta`) y el backend de Firebase han cambiado mucho. Aquí está todo lo que falta, ordenado por prioridad. Cada punto indica dónde está la referencia en iOS. El repo de iOS está en `~/Documents/GitHub/MyFragance`.

Estado de partida, comprobado el 28 de noviembre de 2026 en la rama `wip/rescue-local-work`:
- `./gradlew assembleDebug` compila y los 212 tests de `testDebugUnitTest` pasan.
- En el emulador `Pixel_7`, inicia sesión, carga Inicio y Explorar, y las imágenes llegan desde el bucket `perfbeta-images` de Google Cloud Storage.
- El catálogo local tenía **14.870 perfumes**, frente a los **16.868** de iOS. La sincronización de Android no está al día (ver P0.1).

Para cada punto: una rama y una PR pequeña, con tests, y comprobado en el emulador antes de pedir el merge.

---

## P0 — Lo que puede romper o hacer que Google Play rechace la app

### P0.1 Sincronización del catálogo como en iOS — hecho (rama `feature/p0.1-catalog-sync`)
- **Versión del índice:** iOS va por la **v16** (`MetadataIndexManager.currentCacheVersion`). Si la caché guardada es de una versión anterior, iOS descarga el índice entero antes de mostrar la app (pantalla de carga, ver `StartupStrategy.swift`).
- **Sincronización incremental con cursores del servidor**, no con el reloj del móvil:
  - Hay dos cursores: `metadata_index_updates_cursor` (el `updatedAt` más reciente recibido) y `metadata_index_deletions_cursor`.
  - Los cursores se guardan **después** de guardar la caché en disco.
- **Borrados:** colección `deleted_perfumes` (la escribe el harness). Un perfume borrado no aparece en la consulta por `updatedAt`, así que hay que pedir esta colección y quitar esos ids de la caché.
- **Una sola sincronización por sesión y solo después del login.** Antes del login Firestore rechaza las consultas.
- **Cerrar sesión no borra el catálogo,** solo los datos del usuario.
- **La caché va en almacenamiento permanente** (`filesDir`, no `cacheDir`), para que el sistema no la borre.
- Referencias en iOS: `Services/MetadataIndexManager.swift`, `Services/Startup/AppStartupService.swift`, `Services/CacheManager.swift` (`clearUserData`).

### P0.2 Quitar Cloudinary — hecho (rama `feature/p0.2-remove-cloudinary`)
- iOS lo eliminó: las imágenes se sirven desde `https://storage.googleapis.com/perfbeta-images/...` y se suben desde el harness con el Admin SDK.
- **La clave de Cloudinary está desactivada.**
- Android aún inicializa `CloudinaryService` con `api_secret` dentro del APK. Hay que quitar el SDK, el servicio y `Secrets.kt`.
- Ninguna app debe llevar secretos de servidor.

### P0.3 App Check — código hecho (rama `feature/p0.3-app-check`); falta configurar Firebase Console
- iOS usa App Check (App Attest, con el proveedor de depuración en DEBUG).
- Android no tiene proveedor: en el log sale "No AppCheckProvider installed".
- Hay que integrar **Play Integrity**, con el proveedor de depuración en debug, antes de que se active la obligación de App Check en Firebase. Si se activa antes, Android dejará de poder leer.

### P0.4 Reglas de Firestore — hecho (rama `feature/p0.4-firestore-rules`)
- Las reglas actuales están en `MyFragance/firestore.rules`.
- Limitan los campos y tamaños de lo que escribe el usuario: documento `users/{uid}`, `tried_perfumes`, `wishlist`, `profiles` y `community_similarities` (con agregados validados).
- **Comprobar cada escritura de Android contra esas reglas.** En la prueba inicial solo se verificó la lectura.
- Lo mejor es probar con el emulador de Firestore (`firebase emulators:start --only firestore,auth`, que necesita Java 21) o con la cuenta de prueba en el emulador de Android, mirando el logcat por `PERMISSION_DENIED`.

### P0.5 Cuenta y RGPD (Google Play lo exige) — hecho (rama `feature/p0.5-account-gdpr`)
- Hecho en Android: pantalla Ajustes → Gestión de Cuenta (`AccountManagementScreen`), `AuthService.deleteAccount/reauthenticate/reauthenticateWithGoogle/exportUserData` y el aviso legal en `RegisterScreen`. El borrado retira antes los votos de `similarity_opinions` del agregado de la comunidad y exige un login de menos de 5 minutos, como iOS.
- Pendiente de probar a mano: volver a autenticarse con Google (el emulador no tiene cuenta de Google).
- **Borrar la cuenta:** primero los datos del usuario (subcolecciones y documento) y después la cuenta de Auth, volviendo a autenticar si hace falta (también con Google).
- **Exportar los datos del usuario.**
- **Enlaces a términos y privacidad en el registro.** La política está en la web: https://baura.app (componente `PrivacyPolicy`).
- Referencias en iOS: `Services/AuthService.swift`, `Views/SettingsTab/Components/AccountManagementView.swift`, PR #14.

### P0.6 Verificación de email — hecho (rama `feature/p0.6-email-verification`)
- Hecho en Android: `AuthService.sendEmailVerification/refreshEmailVerificationPending`. Al ver el email confirmado escribe `emailVerified: true` en `users/{uid}` una vez por instalación; la función `markVotesAfterEmailVerified` empieza entonces a contar sus votos. La comprobación la hace `EmailVerificationMonitor` al arrancar con sesión, tras cada login y al volver a la app (`BauraNavHost`), no solo en Ajustes, como en iOS PR #22: así se anota aunque el usuario no vuelva a Ajustes. Ajustes comprueba al abrirse y su aviso sigue al monitor.
- Al registrarse se envía el correo de verificación, sin bloquear el registro.
- En Ajustes aparece la fila "Confirma tu email" con un botón para reenviarlo.
- Cuando el email queda verificado, se escribe una sola vez `emailVerified: true` en `users/{uid}`.
- **Solo los votos de cuentas confirmadas cuentan en las valoraciones públicas** (Cloud Functions, `functions/verified.js`).
- Referencias en iOS: `AuthService.sendEmailVerification()`, `refreshEmailVerificationPending()`, PR #13.

### P0.7 No reescribir las recomendaciones en cada arranque — hecho (rama `feature/p0.7-recommendations-refresh`)
- Hecho en Android: `RecommendationUpdateService.needsUpdate` compara con `MetadataIndexManager.latestCatalogChange()` (cursor del servidor; sin cursor, el `updatedAt` más reciente en memoria) en vez de con la hora del último sync, que avanzaba en cada arranque. Sin perfumes cambiados, `HomeViewModel` llama a `markRecommendationsChecked`, que solo escribe `recommendationsUpdatedAt`.
- La fecha guardada es `max(ahora, último updatedAt del catálogo, fecha anterior)`: no retrocede aunque el reloj del móvil vaya atrasado.
- `PerfumeMetadata.updatedAt` y `UnifiedProfile.recommendationsUpdatedAt` eran `@Transient` y la caché local los perdía: con el índice leído de disco ningún perfume tenía fecha (el incremental nunca encontraba cambios) y los perfiles leídos de la caché parecían no calculados y se reescribían en cada arranque. Ahora se guardan con `TimestampSerializer`. Las cachés anteriores cargan igual, sin la fecha, hasta la siguiente descarga completa.
- Quitar un perfume que ya no pasa el filtro también cuenta como cambio (`perfumesRemoved`) y la lista sin él se guarda. Igual que iOS desde su PR #23.
- iOS solo recalcula si el catálogo ha cambiado después de `recommendationsUpdatedAt`.
- Si no ha cambiado, solo actualiza esa fecha.
- Referencias en iOS: `Services/Recommendation/RecommendationUpdateService.swift`, `ProfileService.markRecommendationsChecked`, PR #15.

---

## Mejoras pendientes (no urgentes)

Encontradas en las revisiones de P0:
- ~~**Android:** `MetadataIndexManager.hasCachedIndex()` lee el catálogo entero de disco solo para saber si existe.~~ Hecho (rama `perf/has-cached-index`): mira el archivo sin leerlo; la precarga al arrancar baja de ~2,3 s a ~1,2 s en el emulador.
- **Las dos apps:** si falla la retirada de un voto de similitud, no se puede borrar la cuenta. Quizá convenga borrarla igualmente y retirar el voto más tarde.
- **Las dos apps:** si el reloj del móvil va adelantado, las recomendaciones pueden tardar en recalcularse (la fecha guardada queda en el futuro). Usar la hora del servidor lo evitaría. Hecho en Android (rama `fix/recommendations-server-time`): `checkedAt` = último cambio del catálogo (índice o cursor), sin el reloj del móvil. Falta en iOS (`RecommendationUpdateService.swift`, `checkedAt = max(Date(), ...)`).
- **Android:** volver a iniciar sesión con Google antes de borrar la cuenta está sin probar a mano, porque el emulador no tiene cuenta de Google.

---

## P1 — Funciones nuevas

1. **Inicio rediseñado** — hecho (ramas `feature/p1.1a-daily-perfume-logic` y `feature/p1.1b-home-screen`). Android: `domain/home/` (`DailyPerfumePicker`, `DailyPerfumeStore`, `HomeHighlights`, `HomeContentBuilder`) y `HomeScreen`/`HomeDailyComponents`. Falta el botón flotante de búsqueda, que llega con P1.2. Diferencia: la foto se funde con un marfil liso (sin el foco blanco de iOS), porque Compose no tiene `.blendMode(.multiply)` sobre lo que hay detrás.
   - Perfume del día elegido entre los perfiles del usuario, con reacciones rápidas.
   - Segunda fila con un perfume de la lista de deseos y una novedad (sin repetir el del día).
   - Portada para usuarios sin perfil.
   - iOS: `Views/HomeTab/`, `Services/Recommendation/DailyPerfumePicker.swift`, `DailyPerfumeStore.swift`, `HomeHighlights.swift`.
2. **Búsqueda rápida y reconocimiento por cámara** — hecho. `domain/search/` (lógica y tests portados, también las cajas reales contra el catálogo), la búsqueda rápida de Inicio y la cámara (`ui/screens/search/`: CameraX + ML Kit Text Recognition con el modelo incluido, sin red). `PerfumeTextRecognizerTest` (instrumentado) pasa una caja dibujada por ML Kit en el dispositivo. La cámara del emulador es una habitación virtual: la caja real hay que probarla en un móvil. El buscador se monta una vez (`PerfumeSearchIndex`) porque sobre 17.000 perfumes lleva 1-2 s en el emulador.
   - En Android, con ML Kit Text Recognition.
   - **Portar la lógica, no reinventarla.** `PerfumeSearchMatcher.swift` es el emparejamiento: marca, nombre completo, palabras de variante, frase y palabras pegadas. `PerfumeCameraReading.swift` acumula el texto 5 s y espera 1 s, 2 s con variantes y 4 s si el nombre es solo la marca.
   - Portar también sus tests: `PerfBetaTests/PerfumeQuickSearchTests.swift` y los casos reales de `CatalogCameraProbeTests.swift`.
3. **Valoración de la comunidad** — hecho (rama `feature/p1.3-community-rating`). Android ya escribía la opinión como iOS (`tried_perfumes/{key}` con `rating`, `userDuration`, `userPresence`). Ahora lee lo que publican las funciones (`ratingAverage`, `ratingCount`, `durationVotes`, `presenceVotes`), muestra la nota y "según N usuarios" en la ficha y ordena y filtra por `currentRating`.
   - Nota viva `ratingAverage`, que empieza en `popularity` y se mueve con las opiniones.
   - Votos de duración y estela combinados con la estimación de la web.
   - Un voto por usuario y perfume.
   - Los agregados los calculan las Cloud Functions (codebase `community-ratings`). La app solo escribe la opinión del usuario.
4. **Perfumes similares** — hecho (ramas `feature/p1.4a-similarity-score` y `feature/p1.4b-similar-to-votes`). Puntuación normalizada, "Mismas notas" y "Se parece a…" en la ficha de los probados (votar, ver, cambiar y quitar). El selector busca en todo el catálogo por palabras. Los textos de `SimilarityOpinionSheet` ya están en recursos (es/en; rama `fix/similarity-sheet-strings`).
   - Puntuación normalizada de 0 a 100, etiqueta "Mismas notas" y botón "Similar a…" en los probados para votar, ver, cambiar o quitar el voto.
   - El buscador del selector busca por palabras.
   - iOS: `Views/PerfumeDetail/SimilarPerfumesView.swift`, `Services/SimilarityOpinionService.swift`.
5. **Ficha del perfume** — hecho (rama `feature/p1.5-detail-tried`). `PerfumeLibraryViewModel` escucha en vivo probados y deseos y lo usan las tres pantallas que muestran la ficha.
   - Marcar como probado desde la ficha (y quitarlo de la lista de deseos).
   - Probado y deseado son excluyentes.
   - Tras marcarlo como probado, se ofrece añadir una opinión.
   - Se confirma antes de quitarlo de probados.
6. **Explorar** — hecho (rama `feature/p1.6-explore`). Android ya filtraba sobre el índice. Añadido: deslizar para refrescar con el sync incremental, búsqueda con espera de 250 ms, estela y estación con los valores del catálogo, segmento en español. Quitado el corte a 100 resultados.
   - Filtrar sobre el índice de metadata, no sobre el catálogo completo.
   - Pull to refresh trae los cambios del catálogo.
   - Opciones de filtro en español, y el filtro de estela debe funcionar.
   - Búsqueda con debounce.
7. **Pestañas** — hecho (rama `feature/p1.7-tabs`).
   - La tercera pestaña se llama **"Perfiles"** (antes "Test"), con icono de persona y cabecera "MIS PERFILES".
   - Mi Colección lleva un icono de frasco.
   - La pestaña seleccionada va en dorado (`brandAccent`).
8. **Registro** — hecho (rama `feature/p1.8-password-requirements`): requisitos de la contraseña como lista que se marca en vivo (`PasswordRules`, los de iOS: 8 caracteres, mayúscula, minúscula y número).
9. **Datos honestos** — hecho (rama `feature/p1.9-honest-data`; la ficha y Explorar ya en P1.3). sin duración o estela, mostrar "No especificado" (nunca inventar un valor). Las keys de perfume se toman del catálogo, no se reconstruyen con marca y nombre.

## P2 — Publicación
- `versionCode` y `versionName` — hecho (rama `chore/p2-version`): `versionName` = el de iOS (1.2.3) y `versionCode` = 1 para la primera subida; sube en 1 en cada subida a Play.
- Ficha de Google Play — capturas nuevas (rama `chore/p2-play-screenshots`): 8 en `play_store_screenshots/phone/`, en español, 1080×2160 (Play no admite un lado de más del doble del otro: las de 1080×2400 se rechazaban). El gráfico destacado (`play_store_feature_graphic*.png`, solo logo y lema) sigue valiendo. Para repetirlas: app en español con la cuenta `baura.uitest2`, recortar 130 px arriba y 110 abajo.
- Formulario de seguridad de datos de Play, coherente con la política de privacidad de la web.
  - Hecho: respuestas en `docs/PLAY_DATA_SAFETY.md` (rama `chore/p2-privacy-data-safety`). Para que la app cumpla la política: sin Firebase Analytics ni ID de publicidad (como iOS) y los informes de fallos sin email ni uid.

---

## Cómo probar

### Escrituras contra las reglas (P0.4)
`app/src/androidTest/.../rules/FirestoreRulesTest.kt` ejecuta cada escritura de los servicios contra `MyFragance/firestore.rules` en los emuladores de Firebase (proyecto `demo-baura`, nunca toca producción):
1. `cd ~/Documents/GitHub/MyFragance && JAVA_HOME=/opt/homebrew/opt/openjdk@21/libexec/openjdk.jdk/Contents/Home firebase emulators:start --only firestore,auth --project demo-baura`
2. Con el `Pixel_7` arrancado: `./gradlew connectedDebugAndroidTest -Pandroid.testInstrumentationRunnerArguments.class=com.jrlabs.baura.rules.FirestoreRulesTest`
3. Si se añade una escritura nueva, añadirla a ese test.

El mismo test cubre la verificación de email (P0.6), confirmando el enlace con la API del emulador de Auth, y el borrado de cuenta (votos retirados, login no reciente, reautenticación) y la exportación (P0.5). No borres las cuentas `baura.uitest*` de producción para probarlo.

Si la build falla por un fichero "`... 2.kt`" o "`... 3.kt`" en `app/src`, son copias de iCloud sin seguimiento en git: muévelas fuera del repo.

- `export JAVA_HOME=/opt/homebrew/opt/openjdk@21/libexec/openjdk.jdk/Contents/Home` (el JDK de Android Studio es Java 25 y Gradle 8.13 no lo soporta)
- La carpeta del repo la sincroniza iCloud y a veces crea copias "`fichero 2`". Si la build falla con un error de Hilt sobre `... 2.java`, borra `app/build`. Si `git fetch` falla, borra `.git/refs/remotes/origin/HEAD 2`.
- `./gradlew assembleDebug testDebugUnitTest`
- Emulador: `~/Library/Android/sdk/emulator/emulator -avd Pixel_7 -no-window` y `adb install -r app/build/outputs/apk/debug/app-debug.apk`.
- **Cuentas de prueba** en el Firebase de producción: `baura.uitest1@example.com` y `baura.uitest2@example.com`.
  - Las contraseñas están en `MyFragance/.uitest-credentials.json`, que es local y nunca se commitea.
  - **Este repo es público:** nunca copiar contraseñas, `Secrets.kt`, `google-services.json` ni el keystore.
- Leer el logcat de la app (`adb logcat --pid=$(adb shell pidof com.jrlabs.baura)`) y buscar `PERMISSION_DENIED` y excepciones.
