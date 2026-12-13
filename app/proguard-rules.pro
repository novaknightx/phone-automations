# Keep Room entities/DAOs and WorkManager Worker constructors
-keep class com.example.phoneautomations.data.** { *; }
-keep class com.example.phoneautomations.worker.RuleActionWorker { public <init>(...); }
