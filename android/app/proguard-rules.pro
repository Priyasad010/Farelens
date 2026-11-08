# Retrofit / Gson: keep DTO fields used for (de)serialization.
-keepattributes Signature, *Annotation*, InnerClasses, EnclosingMethod
-keep class com.rideprofitanalyzer.data.remote.dto.** { *; }

# Retrofit
-keep,allowobfuscation,allowshrinking interface retrofit2.Call
-keep,allowobfuscation,allowshrinking class retrofit2.Response
-keep,allowobfuscation,allowshrinking class kotlin.coroutines.Continuation
-dontwarn okhttp3.internal.platform.**
-dontwarn org.conscrypt.**
-dontwarn org.bouncycastle.**
-dontwarn org.openjsse.**
