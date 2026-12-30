# Keep annotation metadata and kotlinx.serialization entry points under R8.
-keepattributes *Annotation*, InnerClasses, EnclosingMethod
-keepclassmembers class kotlinx.serialization.json.** {
    *** Companion;
}
-keepclasseswithmembers class * {
    kotlinx.serialization.KSerializer serializer(...);
}
-keep,includedescriptorclasses class com.wodgen.ultimate.data.**$$serializer { *; }
-keepclassmembers @kotlinx.serialization.Serializable class com.wodgen.ultimate.data.** {
    <fields>;
    static ** Companion;
}
-keep,includedescriptorclasses class com.wodgen.ultimate.engine.animation.**$$serializer { *; }
-keepclassmembers @kotlinx.serialization.Serializable class com.wodgen.ultimate.engine.animation.** {
    <fields>;
    static ** Companion;
}
-keep enum com.wodgen.ultimate.engine.animation.** { *; }
-keep class com.wodgen.ultimate.data.RepValueSerializer { *; }
