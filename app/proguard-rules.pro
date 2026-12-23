-keepattributes *Annotation*, InnerClasses, Signature, Exceptions

# kotlinx.serialization
-keep,includedescriptorclasses class com.kolstr.m3radio.**$$serializer { *; }
-keepclassmembers class com.kolstr.m3radio.** {
    *** Companion;
}
-keepclasseswithmembers class com.kolstr.m3radio.** {
    kotlinx.serialization.KSerializer serializer(...);
}

-dontwarn org.checkerframework.**
-dontwarn com.google.errorprone.annotations.**
