-keepattributes Signature,InnerClasses,EnclosingMethod
-keepattributes *Annotation*
-keepclassmembers class * {
    @kotlinx.serialization.SerialName <fields>;
}
-keepclassmembers class kotlinx.serialization.json.** { *; }
-keep class com.transmission.remote.core.model.** { *; }
-keep class com.transmission.remote.core.network.** { *; }
-keep class com.transmission.remote.core.data.AppBackup { *; }
-keep class com.transmission.remote.worker.** { *; }
