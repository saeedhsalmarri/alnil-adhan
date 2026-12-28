# Keep Batoul Apps Adhan library classes & enums
-keep class com.batoulapps.adhan.** { *; }

# Keep BroadcastReceivers, Services, Application, and Activities declared in AndroidManifest.xml
-keep class com.alnil.adhan.AdhanApplication { *; }
-keep class com.alnil.adhan.MainActivity { *; }
-keep class com.alnil.adhan.alarm.** { *; }
-keep class com.alnil.adhan.service.** { *; }

# Keep Jetpack DataStore Preferences and Kotlin Coroutines metadata
-keep class androidx.datastore.** { *; }
-keepattributes Signature, InnerClasses, EnclosingMethod
