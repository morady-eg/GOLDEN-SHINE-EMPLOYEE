# kotlinx.serialization keeps its serializers in generated code; keep them when shrinking is turned on later.
-keepattributes *Annotation*, InnerClasses
-keepclassmembers class **$$serializer { *; }
-keepclasseswithmembers class * { kotlinx.serialization.KSerializer serializer(...); }

# kotlinx.serialization: the serializers are generated, but the plugin's consumer rules do not always
# survive shrinking when a class is only reached through a generic type.
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.**
-keepclassmembers class kotlinx.serialization.json.** { *** Companion; }
-keepclasseswithmembers class kotlinx.serialization.json.** { kotlinx.serialization.KSerializer serializer(...); }
-keep,includedescriptorclasses class com.goldenshine.employee.**$$serializer { *; }
-keepclassmembers class com.goldenshine.employee.** { *** Companion; }
-keepclasseswithmembers class com.goldenshine.employee.** { kotlinx.serialization.KSerializer serializer(...); }

# Ktor/OkHttp reflection paths R8 cannot see
-dontwarn org.slf4j.**
-dontwarn kotlinx.coroutines.**
-keep class io.ktor.client.engine.okhttp.** { *; }
