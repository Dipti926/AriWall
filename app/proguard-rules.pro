# Room database, entities, and DAOs
-keep class com.dipti.ariwall.data.local.** { *; }
-keep class * extends androidx.room.RoomDatabase { *; }
-keep @androidx.room.Entity class * { *; }
-keep @androidx.room.Dao interface * { *; }

# Keep domain models for stability under R8
-keep class com.dipti.ariwall.domain.model.** { *; }

# Coroutines
-dontwarn kotlinx.coroutines.**

# OkHttp & Okio
-dontwarn okhttp3.**
-dontwarn okio.**
-dontwarn javax.annotation.**
-dontwarn org.conscrypt.**
-dontwarn org.openjsse.**
-dontwarn org.bouncycastle.**

# Coil 3
-keepattributes *Annotation*, Signature, InnerClasses, EnclosingMethod
-dontwarn coil3.**

# WorkManager Workers
-keep class com.dipti.ariwall.data.sync.** { *; }
-keep class * extends androidx.work.ListenableWorker { *; }
