# Keep kotlinx.serialization generated serializers for models in release builds.
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.**
-keepclassmembers class com.refract.study.** {
    *** Companion;
}
-keepclasseswithmembers class com.refract.study.** {
    kotlinx.serialization.KSerializer serializer(...);
}
