# SlotOne v2.3.0 R8 / ProGuard Rules

# Preserve kotlinx.serialization models & nested DTOs
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.AnnotationsKt

-keepclassmembers class kotlinx.serialization.json.** {
    *** Companion;
}
-keepclasseswithmembers class kotlinx.serialization.json.** {
    kotlinx.serialization.KSerializer serializer(...);
}

-keep,includedescriptorclasses class com.nitc.slotone.model.**$$serializer { *; }
-keepclassmembers class com.nitc.slotone.model.** {
    *** Companion;
}
-keepclasseswithmembers class com.nitc.slotone.model.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-keep class com.nitc.slotone.model.** { *; }

-keep,includedescriptorclasses class com.nitc.slotone.data.AppUpdater$** { *; }
-keep,includedescriptorclasses class com.nitc.slotone.data.FriendQrCodec$** { *; }

# Keep WebView JS bridge used for Vendekin token capture
-keep class com.nitc.slotone.ui.sheets.VendekinTokenBridge { *; }
-keepclassmembers class com.nitc.slotone.ui.sheets.VendekinTokenBridge {
    @android.webkit.JavascriptInterface <methods>;
}

# Keep AndroidX Credentials / Google ID / Firebase reflection hooks
-keep class androidx.credentials.** { *; }
-keep class com.google.android.libraries.identity.googleid.** { *; }
-dontwarn com.google.errorprone.annotations.**
-dontwarn javax.annotation.**
