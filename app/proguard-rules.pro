-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.AnnotationsKt

-keepclassmembers class kotlinx.serialization.json.** {
    *** Companion;
}
-keepclasseswithmembers class kotlinx.serialization.json.** {
    kotlinx.serialization.KSerializer serializer(...);
}

-keep,includedescriptorclasses class com.github.vlw.bcrgui.data.model.**$$serializer { *; }
-keepclassmembers class com.github.vlw.bcrgui.data.model.** {
    *** Companion;
}
-keepclasseswithmembers class com.github.vlw.bcrgui.data.model.** {
    kotlinx.serialization.KSerializer serializer(...);
}

-keep,includedescriptorclasses class com.github.vlw.bcrgui.data.settings.**$$serializer { *; }
-keepclassmembers class com.github.vlw.bcrgui.data.settings.** {
    *** Companion;
}
-keepclasseswithmembers class com.github.vlw.bcrgui.data.settings.** {
    kotlinx.serialization.KSerializer serializer(...);
}

-keep,includedescriptorclasses class com.github.vlw.bcrgui.data.update.**$$serializer { *; }
-keepclassmembers class com.github.vlw.bcrgui.data.update.** {
    *** Companion;
}
-keepclasseswithmembers class com.github.vlw.bcrgui.data.update.** {
    kotlinx.serialization.KSerializer serializer(...);
}
