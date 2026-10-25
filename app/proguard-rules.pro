# ProGuard / R8 Rules for Open UI Phone

# Preserve line numbers and source file attributes for debugging stack traces
-keepattributes SourceFile,LineNumberTable,*Annotation*,InnerClasses,EnclosingMethod

# Jetpack Compose rules (do not keep all classes so unused icons are stripped)
-dontwarn androidx.compose.**

# Kotlin Coroutines
-keepclassmembers class kotlinx.coroutines.** { *; }
-dontwarn kotlinx.coroutines.**

# Keep model classes, viewmodels, services and receivers
-keep class org.openui.phone.model.** { *; }
-keepclassmembers class org.openui.phone.model.** { *; }
-keep class org.openui.phone.service.** { *; }
-keepclassmembers class org.openui.phone.service.** { *; }
-keep class org.openui.phone.viewmodel.** { *; }

# Keep Android resource IDs
-keepclassmembers class **.R$* {
    public static <fields>;
}

