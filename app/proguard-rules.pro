# Правила ProGuard/R8 для Magnum Opus.

# Сохраняем номера строк: стектрейсы из release-сборок остаются читаемыми.
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile

# ===== Room =====
# Room опирается на аннотации и отражение при инициализации БД,
# а сущности и DAO используются сгенерированным кодом.
-keep class diploma.work.magnum_opus.data.db.entity.** { *; }
-keep interface diploma.work.magnum_opus.data.db.dao.** { *; }
-keep @androidx.room.Database class * { *; }
-keep @androidx.room.Entity class * { *; }
-keep @androidx.room.Dao interface * { *; }
-keep class * extends androidx.room.RoomDatabase { *; }

# ===== Доменные модели, строки адаптеров и адаптеры =====
# Модели сравниваются и используются адаптерами RecyclerView; сохраняем их целиком,
# чтобы DiffUtil и сериализация состояний не зависели от переименования полей.
-keep class diploma.work.magnum_opus.model.** { *; }
-keep class diploma.work.magnum_opus.item.** { *; }
-keep class diploma.work.magnum_opus.adapter.** { *; }

# ===== MPAndroidChart =====
# Библиотека использует отражение и перечисляет классы по именам.
-keep class com.github.mikephil.charting.** { *; }
-dontwarn com.github.mikephil.charting.**

# ===== Coil =====
# Coil поставляет собственные consumer-правила; дополнительных keep-правил не требуется.
