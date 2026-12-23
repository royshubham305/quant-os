# libtor looks these up by name.
-keep class org.torproject.jni.** { *; }
# Left out on purpose; the features that use them are switched off.
-dontwarn com.google.android.gms.**
-dontwarn androidx.media3.**
-dontwarn com.google.common.collect.**
# Gecko reads its startup config (our proxy settings) through SnakeYAML.
-keep class org.yaml.snakeyaml.** { *; }
-dontwarn java.beans.**
-keep class org.mozilla.gecko.util.DebugConfig { *; }
