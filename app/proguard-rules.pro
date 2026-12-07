# Keep kotlinx.serialization DTOs
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.AnnotationsKt
-keepclassmembers class kotlinx.serialization.json.** {
    *** Companion;
}
-keepclasseswithmembers class kotlinx.serialization.json.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-keep,includedescriptorclasses class com.pulse.music.data.remote.**$$serializer { *; }
-keepclassmembers class com.pulse.music.data.remote.** {
    *** Companion;
}
-keepclasseswithmembers class com.pulse.music.data.remote.** {
    kotlinx.serialization.KSerializer serializer(...);
}
