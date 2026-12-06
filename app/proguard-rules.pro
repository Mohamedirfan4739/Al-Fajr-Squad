-keepattributes *Annotation*,Signature,InnerClasses,EnclosingMethod

# Kotlinx Serialization
-keepattributes RuntimeVisibleAnnotations,AnnotationDefault
-dontwarn kotlinx.serialization.SerializationStrategy
-keepclassmembers class kotlinx.serialization.json.** { *** Companion; }
-keepclasseswithmembers class kotlinx.serialization.json.** { kotlinx.serialization.KSerializer serializer(...); }
-keep,includedescriptorclasses class com.fajrchampions.data.remote.dto.**$$serializer { *; }
-keepclassmembers class com.fajrchampions.data.remote.dto.** {
    *** Companion;
}
-keepclasseswithmembers class com.fajrchampions.data.remote.dto.** {
    kotlinx.serialization.KSerializer serializer(...);
}

# Supabase & Ktor
-dontwarn io.ktor.**
-dontwarn io.github.jan.supabase.**
-keep class io.github.jan.supabase.** { *; }
