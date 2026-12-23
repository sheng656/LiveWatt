# Room entities
-keep class com.livewatt.app.data.db.** { *; }

# Keep BillingClient library rules cleanly
-keep class com.android.billingclient.api.** { *; }

# Preserve source line numbers for crash diagnostics
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile
