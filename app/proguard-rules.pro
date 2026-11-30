# Keep CallBoost application classes, ViewModels, Services, and data models
-keep class com.callboost.android.** { *; }

# Keep AndroidViewModel(Application) constructors for ViewModelProvider reflection
-keepclassmembers class * extends androidx.lifecycle.AndroidViewModel {
    public <init>(android.app.Application);
}
-keepclassmembers class * extends androidx.lifecycle.ViewModel {
    public <init>();
}

# Keep Kotlinx Coroutines & DataStore internals
-keepnames class kotlinx.coroutines.internal.MainDispatcherFactory {}
-keepnames class kotlinx.coroutines.CoroutineExceptionHandler {}
-keepclassmembers class * extends androidx.datastore.preferences.protobuf.GeneratedMessageLite { *; }

# Preserve source file and line numbers for diagnostics
-keepattributes SourceFile,LineNumberTable
