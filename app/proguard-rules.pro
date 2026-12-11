# Keep kotlinx.serialization metadata
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.**
-keepclassmembers class kotlinx.serialization.json.** { *** Companion; }
-keep,includedescriptorclasses class io.github.danielguillaumont.scout.**$$serializer { *; }
-keepclassmembers class io.github.danielguillaumont.scout.** { *** Companion; kotlinx.serialization.KSerializer serializer(...); }
