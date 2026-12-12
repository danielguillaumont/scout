# Keep kotlinx.serialization metadata
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.**
-keepclassmembers class kotlinx.serialization.json.** { *** Companion; }
-keep,includedescriptorclasses class io.github.danielguillaumont.scout.**$$serializer { *; }
-keepclassmembers class io.github.danielguillaumont.scout.** { *** Companion; kotlinx.serialization.KSerializer serializer(...); }

# Tink can use Android's own HPKE (android.crypto.hpke) for X-Wing keys on newer Android versions.
# Scout uses X25519 HPKE only, and Tink checks at runtime before touching that API.
-dontwarn android.crypto.hpke.**
