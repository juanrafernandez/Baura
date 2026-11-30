# Add project specific ProGuard rules here.
# You can control the set of applied configuration files using the
# proguardFiles setting in build.gradle.
#
# For more details, see
#   http://developer.android.com/guide/developing/tools/proguard.html

# Keep Kotlin serialization
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.AnnotationsKt

-keepclassmembers class kotlinx.serialization.json.** {
    *** Companion;
}
-keepclasseswithmembers class kotlinx.serialization.json.** {
    kotlinx.serialization.KSerializer serializer(...);
}

-keep,includedescriptorclasses class com.jrlabs.baura.**$$serializer { *; }
-keepclassmembers class com.jrlabs.baura.** {
    *** Companion;
}
-keepclasseswithmembers class com.jrlabs.baura.** {
    kotlinx.serialization.KSerializer serializer(...);
}

# Firebase
-keep class com.google.firebase.** { *; }
-keep class com.google.android.gms.** { *; }

# Coil
-keep class coil.** { *; }

# Modelos de Firestore: CustomClassMapper los crea con el constructor sin argumentos y lee/escribe sus
# getters y setters por reflexión (con los nombres de @PropertyName). Sin esto, R8 quitaba el constructor y
# renombraba los miembros: la versión de publicación se cerraba al leer los probados ("does not define a
# no-argument constructor"). Incluye las clases internas (RecommendedPerfume, ViewFilters...) y los enums.
-keep class com.jrlabs.baura.data.model.** { *; }
