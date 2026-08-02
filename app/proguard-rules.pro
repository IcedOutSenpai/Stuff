# kotlinx.serialization: Die generierten Serializer werden ueber Reflection
# nachgeschlagen und duerfen deshalb nicht wegoptimiert werden.
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.**
-keepclassmembers class kotlinx.serialization.json.** {
    *** Companion;
}
-keepclasseswithmembers class kotlinx.serialization.json.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-keep,includedescriptorclasses class de.aetherbruch.**$$serializer { *; }
-keepclassmembers class de.aetherbruch.** {
    *** Companion;
}
-keepclasseswithmembers class de.aetherbruch.** {
    kotlinx.serialization.KSerializer serializer(...);
}
