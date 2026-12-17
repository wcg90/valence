# ==============================================================================
# Valence ProGuard / R8 Rules
# ==============================================================================

# ------------------------------------------------------------------------------
# Kotlinx Serialization
# ------------------------------------------------------------------------------
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.SerializationKt

-keep,includedescriptorclasses class com.valence.app.data.backup.**$$serializer { *; }
-keepclassmembers class com.valence.app.data.backup.** {
    *** Companion;
}
-keepclasseswithmembers class com.valence.app.data.backup.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-keep @kotlinx.serialization.Serializable class com.valence.app.** { *; }

-if @kotlinx.serialization.Serializable class **
-keepclassmembers class <1> {
    static <1>$Companion Companion;
}
-if @kotlinx.serialization.Serializable class ** {
    static **$Companion Companion;
}
-keepclasseswithmembers class <1>$Companion {
    kotlinx.serialization.KSerializer serializer(...);
}

# ------------------------------------------------------------------------------
# Room Persistence Library
# ------------------------------------------------------------------------------
-keep class * extends androidx.room.RoomDatabase { *; }
-keep @androidx.room.Entity class com.valence.app.data.local.** { *; }
-keep @androidx.room.Dao class com.valence.app.data.local.** { *; }
-keep class com.valence.app.data.local.**_Impl { *; }
-dontwarn androidx.room.paging.**

# ------------------------------------------------------------------------------
# Android Health Connect SDK
# ------------------------------------------------------------------------------
-keep class androidx.health.connect.client.** { *; }
-keep class androidx.health.platform.client.** { *; }
-keepclassmembers class * implements android.os.Parcelable {
    public static final ** CREATOR;
}
-dontwarn androidx.health.connect.**
-dontwarn androidx.health.platform.**

# ------------------------------------------------------------------------------
# Coroutines
# ------------------------------------------------------------------------------
-dontwarn kotlinx.coroutines.debug.**
