# Seguridad de los datos en Google Play

Respuestas para el formulario **Contenido de la aplicación → Seguridad de los datos** de Play Console.
Salen del código de la app y de la política de privacidad de la web (`baura.app/privacidad`, repositorio
`BauraWeb`, `locales/es.json`). Si cambia una de las dos cosas, hay que revisar este documento y el formulario.

Recordatorio de Google: los datos que solo se procesan en el dispositivo no cuentan como "recogidos", y
pasar datos a un proveedor que los trata por cuenta nuestra (Firebase) no cuenta como "compartir".

## Recogida y seguridad

| Pregunta | Respuesta |
|---|---|
| ¿La app recoge o comparte alguno de los tipos de datos de usuario obligatorios? | **Sí** |
| ¿Todos los datos de usuario se cifran en tránsito? | **Sí** (Firebase usa HTTPS/TLS) |
| ¿Ofreces una forma de que los usuarios soliciten la eliminación de sus datos? | **Sí**: en la app, *Ajustes → Gestión de Cuenta → Eliminar Cuenta*, y por email (política, apartado 7) |
| ¿La app cumple la Política de familias? | No está dirigida a menores |

## Tipos de datos

Ninguno se **comparte**. Ninguno se trata de forma efímera, salvo lo indicado.

| Categoría → tipo | ¿Recogido? | ¿Obligatorio? | Finalidades | De dónde sale |
|---|---|---|---|---|
| Información personal → **Nombre** | Sí | Sí (al registrarse; con Google, el que da Google) | Funcionalidad de la app, Gestión de la cuenta | Firebase Auth, `users/{uid}` |
| Información personal → **Dirección de correo electrónico** | Sí | Sí | Funcionalidad de la app, Gestión de la cuenta (confirmación de email y recuperación de contraseña) | Firebase Auth |
| Información personal → **ID de usuario** | Sí | Sí | Funcionalidad de la app, Gestión de la cuenta | uid de Firebase Auth |
| Actividad en la app → **Otro contenido generado por el usuario** | Sí | No (el usuario decide qué guarda) | Funcionalidad de la app, Personalización | Probados (nota, impresiones, duración y estela), lista de deseos, perfiles olfativos con las respuestas del test, votos de similitud |
| Información y rendimiento de la app → **Registros de fallos** | Sí | Sí | Analíticas (detectar y corregir fallos) | Firebase Crashlytics |
| Información y rendimiento de la app → **Diagnósticos** | Sí | Sí | Analíticas (detectar y corregir fallos) | Crashlytics: modelo, versiones del sistema y de la app |
| Dispositivo u otros identificadores → **Dispositivo u otros identificadores** | Sí | Sí | Analíticas (fallos), Prevención de fraudes, seguridad y cumplimiento | Id. de instalación de Crashlytics y de Firebase Installations; Firebase App Check con Play Integrity |

### Lo que no se recoge

- **Fotos y vídeos**: la cámara lee el nombre del perfume en el dispositivo con ML Kit (modelo incluido) y no guarda ni envía imágenes.
- **Historial de búsqueda en la app**: los perfumes buscados hace poco se guardan solo en el móvil.
- **Interacciones en la app, analítica, publicidad**: no hay Firebase Analytics ni ID de publicidad (el manifiesto quita `AD_ID` y `ACCESS_ADSERVICES_*`).
- **Ubicación, contactos, mensajes, información financiera, salud, audio, archivos, calendario**: no.

### Qué asegura el código

- Los informes de fallos **no se asocian a la cuenta**: no se llama a `setUserId` de Crashlytics y `AppLogger` tapa emails e ids de usuario antes de enviar cada línea a Crashlytics (`AppLogger.redact`, con tests).
- La cuenta y todos sus datos se borran desde la app (P0.5) y se pueden exportar en JSON (*Exportar Mis Datos*).

## Pendiente en la web (no en este repositorio)

- La política dice que App Check verifica la app "con Apple App Attest". En Android es **Google Play Integrity**: conviene añadirlo en el apartado 6 de `BauraWeb/locales/*.json`.
- Play Console pide además una **URL para solicitar la eliminación de la cuenta** sin instalar la app. Sirve la política (apartado 7: email y pasos en la app) o una página propia en la web.
