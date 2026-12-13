# AD Player: R8 makes the libraries smaller and faster; the app's own code is kept whole (names and all), so
# nothing reached by name - the manifest, the Cast options provider, Android Auto, JSON - can go missing.
-keep class com.bestyohman.adplayer.** { *; }
-keepattributes SourceFile,LineNumberTable,*Annotation*,Signature,InnerClasses,EnclosingMethod

# the FFmpeg sound decoder (native code calls back into these)
-keep class androidx.media3.decoder.ffmpeg.** { *; }
-keepclasseswithmembernames class * { native <methods>; }

# Cast: classes it finds by name
-keep class * implements com.google.android.gms.cast.framework.OptionsProvider { *; }
-keep class androidx.mediarouter.app.MediaRouteActionProvider { *; }

-dontwarn org.conscrypt.**
-dontwarn org.bouncycastle.**
-dontwarn org.openjsse.**
