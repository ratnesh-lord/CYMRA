# Keep Room entities & serialized preset models
-keepattributes *Annotation*, InnerClasses
-keep class com.fable.audio.domain.models.** { *; }
-keep class com.fable.audio.data.serialization.** { *; }
-keepclassmembers class com.fable.audio.audio.dsp.NativeDspBridge {
    native <methods>;
}
-keepclassmembers class * {
    @kotlinx.serialization.Serializable <fields>;
}
-dontwarn kotlin.reflect.**
