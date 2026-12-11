# Keep Kotlinx Serialization generated serializers
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.AnnotationsKt
-keepclassmembers class kotlinx.serialization.json.** {
    *** Companion;
}
-keepclasseswithmembers class kotlinx.serialization.json.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-keep,includedescriptorclasses class com.noesis.privacylens.**$$serializer { *; }
-keepclassmembers class com.noesis.privacylens.** {
    *** Companion;
}
-keepclasseswithmembers class com.noesis.privacylens.** {
    kotlinx.serialization.KSerializer serializer(...);
}
