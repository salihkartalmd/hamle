# Keep kotlinx.serialization generated serializers and data models
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.AnnotationsKt

-keepclassmembers class kotlinx.serialization.json.** {
    *** Companion;
}
-keepclasseswithmembers class kotlinx.serialization.json.** {
    kotlinx.serialization.KSerializer serializer(...);
}

-keep,includedescriptorclasses class com.salihkartal.hamle.data.**$$serializer { *; }
-keepclassmembers class com.salihkartal.hamle.data.** {
    *** Companion;
}
-keepclasseswithmembers class com.salihkartal.hamle.data.** {
    kotlinx.serialization.KSerializer serializer(...);
}
