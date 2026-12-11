# Reguli R8 pentru Shaorma Finder.
# Bibliotecile (Compose, Room, Firebase, Maps, Coil, Play) își aduc singure regulile necesare;
# aici păstrăm doar ce folosește reflecția în codul nostru.

# Stack trace-uri lizibile în Crashlytics (fișierul de mapare se încarcă automat la build).
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile
-keepattributes Signature,*Annotation*,InnerClasses,EnclosingMethod

# Modelele sunt citite prin reflecție de Firebase (getValue) și Gson (Converters pentru Room).
-keep class com.denis.shaormafinder.domain.** { *; }

# Gson: TypeToken-urile anonime din Converters au nevoie de semnăturile generice.
-keep class * extends com.google.gson.reflect.TypeToken
-keep,allowobfuscation,allowshrinking class com.google.gson.reflect.TypeToken
-dontwarn com.google.gson.**

# Fără log-uri în release.
-assumenosideeffects class android.util.Log {
    public static int v(...);
    public static int d(...);
    public static int i(...);
}

# Credential Manager (conectare cu Google): implementarea prin Play Services e încărcată prin reflecție.
-if class androidx.credentials.CredentialManager
-keep class androidx.credentials.playservices.** { *; }
