# R8 rules for the release build.
#
# kotlinx.serialization ships its own rules for @Serializable classes, and
# navigation-compose's type-safe routes go through those serializers. The keeps
# below are belt and braces for what is stored on the device: the JSON field names
# of progress, settings, profiles and drawings must never change between versions,
# or a child's progress would be lost on update. (Field names come from the
# serializers, not reflection, but keeping the classes costs almost nothing.)
-keep,includedescriptorclasses class com.timpson.sounditout.core.**$$serializer { *; }
-keepclassmembers class com.timpson.sounditout.** {
    *** Companion;
}
-keepclasseswithmembers class com.timpson.sounditout.** {
    kotlinx.serialization.KSerializer serializer(...);
}

# Readable stack traces in Play's crash reports (with the uploaded mapping file).
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile
