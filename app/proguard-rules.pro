# PreviewVault release shrinker rules.
# Room, DataStore and Compose ship their own consumer rules. Nothing extra is required.
# Keep the listener service entry point (also referenced from the manifest).
-keep class com.example.previewvault.capture.MessengerNotificationListener { *; }
