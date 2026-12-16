# ---------------------------------------------------------------------------
# Strict R8 / ProGuard rules for Shizuku manager release build
# ---------------------------------------------------------------------------

# Keep Parcelable CREATOR
-keepclassmembers class * implements android.os.Parcelable {
    public static final ** CREATOR;
}

# Keep native methods
-keepclasseswithmembernames,includedescriptorclasses class * {
    native <methods>;
}

# ---------- Kotlin / JVM intrinsics (assume no side effects, inline aggressively) ----------
-assumenosideeffects class kotlin.jvm.internal.Intrinsics {
    public static void check*(...);
    public static void throw*(...);
}

-assumenosideeffects class java.util.Objects {
    ** requireNonNull(...);
}

# ---------- Shizuku entry points ----------
-keepnames class moe.shizuku.api.BinderContainer

# Hidden compat adapters are loaded via Stub.get() reflection
-keepclassmembers class rikka.hidden.compat.adapter.ProcessObserverAdapter {
    <methods>;
}
-keepclassmembers class rikka.hidden.compat.adapter.UidObserverAdapter {
    <methods>;
}

# Service entry points (shell / root / binder all reach main())
-keep class rikka.shizuku.server.ShizukuService {
    public static void main(java.lang.String[]);
}
-keep class moe.shizuku.starter.ServiceStarter {
    public static void main(java.lang.String[]);
}
-keep class moe.shizuku.manager.shell.Shell {
    public static void main(java.lang.String[], java.lang.String, android.os.IBinder, android.os.Handler);
}

# ---------- Strip logging (DISABLED FOR DEBUG) ----------
#noinspection ShrinkerUnresolvedReference
#-assumenosideeffects class android.util.Log {
#    public static *** d(...);
#    public static *** v(...);
#    public static *** i(...);
#}
#noinspection ShrinkerUnresolvedReference
#-assumenosideeffects class moe.shizuku.manager.utils.Logger {
#    public *** d(...);
#    public *** v(...);
#    public *** i(...);
#}
#noinspection ShrinkerUnresolvedReference
#-assumenosideeffects class rikka.shizuku.server.util.Logger {
#    public *** d(...);
#    public *** v(...);
#    public *** i(...);
#}

# ---------- Reflection targets (Android17Compat / InstalledPackagesCompat decode method names) ----------
# Class names referenced via String literals must survive obfuscation
-keepnames class rikka.shizuku.common.util.InstalledPackagesCompat
-keepnames class rikka.shizuku.server.util.Android17Compat
# hidden compat service field names are referenced by name
-keepclassmembers class rikka.hidden.compat.Services {
    public static <fields>;
}

# ---------- Compose / MIUIX ----------
# Compose runtime needs its own keep rule via Compose compiler plugin
# Keep androidx.window optional OEM extensions (loaded via reflection only on some ROMs)
#noinspection ShrinkerUnresolvedReference
-dontwarn androidx.window.**
# Miuix KMP OptionalExpectations
-dontwarn top.yukonga.miuix.kmp.**

# ---------- Global optimisation ----------
-allowaccessmodification
# Merge all classes into one root package to reduce dex size
-repackageclasses rikka.shizuku
# Maximum optimisation passes (R8 full-mode default is 5, explicit for strictness)
-optimizationpasses 5

# ---------- Attributes ----------
# Only keep what R8 / Compose / serialisation actually needs.
# SourceFile & LineNumberTable are stripped – use mapping.txt for crash stack deobfuscation.
-keepattributes *Annotation*,Signature,EnclosingMethod,InnerClasses,ConstantValue

# Strip source file names to reduce metadata size further
# -renamesourcefileattribute SourceFile   # disabled: modern crash tools work fine without it
