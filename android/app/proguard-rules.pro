# Keep kotlinx.serialization serializers
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.AnnotationsKt
-keepclassmembers class com.lowindex.** {
    *** Companion;
}
-keepclasseswithmembers class com.lowindex.** {
    kotlinx.serialization.KSerializer serializer(...);
}
