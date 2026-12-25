# NovelBook release rules
-keepattributes *Annotation*,AnnotationDefault,InnerClasses,Signature,EnclosingMethod,SourceFile
-dontwarn kotlinx.coroutines.**
-dontwarn okhttp3.**
-dontwarn okio.**
-dontwarn org.conscrypt.**
-dontwarn org.jsoup.**
-dontwarn org.chromium.net.**
-keep class org.chromium.net.** { *; }
-keepnames class okhttp3.internal.publicsuffix.PublicSuffixDatabase
# Keep kotlinx.serialization companions/serializers for @Serializable models under R8 fullMode + -repackageclasses.
-keepattributes RuntimeVisibleAnnotations,AnnotationDefault
-keep,includedescriptorclasses class com.novel.book.app.engine.extensions.NovelBook*$$serializer { *; }
-keepclassmembers class com.novel.book.app.engine.extensions.NovelBook* {
    *** Companion;
}
-keepclassmembers class com.novel.book.app.engine.extensions.NovelBook*$Companion {
    kotlinx.serialization.KSerializer serializer(...);
}

# ---- TOI UU TOC DO CHAY (v31) ----
# Cho R8 doi package/quyen truy cap de inline manh tay hon -> it lenh goi hon.
-allowaccessmodification
-repackageclasses r
-adaptclassstrings
# Không để lộ tên file Kotlin gốc trong stack trace release. LineNumberTable
# không được keep nên R8 cũng loại thông tin dòng; debug build vẫn giữ đầy đủ.
-renamesourcefileattribute R

# Xoa han log muc debug/verbose/info khoi ban release. Khong chi bo dong log ma
# bo luon phep noi chuoi "...${bien}..." dung de tao thong bao -> bot rac bo nho
# tren cac duong chay nong (scraper, feeder PCM, tick vi tri).
-assumenosideeffects class android.util.Log {
    public static *** d(...);
    public static *** v(...);
    public static *** i(...);
    public static boolean isLoggable(...);
}


# sherpa-onnx JNI resolves these exact class/method/field names.
-keepclasseswithmembernames class * { native <methods>; }

-keepclasseswithmembernames,includedescriptorclasses class * { native <methods>; }

# Offline NovelBook TTS runtime (reflection + DexMaker bridge + dynamic DexClassLoader).
-keep class kotlin.coroutines.Continuation { *; }
-keep class com.android.dx.** { *; }
-keep class com.novel.book.tts.** { *; }
-keep class com.novel.book.app.engine.speech.NovelBookTtsRuntime { *; }
-keep class com.novel.book.app.engine.speech.NovelBookTtsRuntime$* { *; }
-keep class com.novel.book.app.engine.speech.DexProfile { *; }
-keep class com.novel.book.app.engine.speech.NovelBookDexProfileResolver { *; }
-keep class com.novel.book.app.engine.speech.NovelBookDexProfileResolver$* { *; }

# Keep WebView @JavascriptInterface methods (e.g. VariableJsBridge)
-keepclassmembers class * {
    @android.webkit.JavascriptInterface <methods>;
}

# Piper ONNX engine (sherpa-onnx JNI + Kotlin API).
-keep class com.k2fsa.sherpa.onnx.** { *; }
