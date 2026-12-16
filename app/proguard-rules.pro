# Room resolves the generated implementation from the database class's name.
-keepnames class com.mokhalad.ps1engineer.EngineerDatabase
-keep class com.mokhalad.ps1engineer.EngineerDatabase_Impl { public <init>(); }

# WorkManager instantiates existing workers via their Context / WorkerParameters constructor.
-keep class * extends androidx.work.ListenableWorker { <init>(...); }

# ML Kit discovers component registrars by names stored in manifest metadata.
-keep class com.google.mlkit.** implements com.google.firebase.components.ComponentRegistrar {
    public <init>();
}

# PDFBox's AAR already supplies consumer rules for reflective security handlers.
-keepattributes *Annotation*,Signature,InnerClasses,EnclosingMethod

# Optional JPEG 2000 decoder is not included in the Debug build either.
# PDFBox checks its presence before use and reports missing image support if needed.
-dontwarn com.gemalto.jp2.JP2Decoder
