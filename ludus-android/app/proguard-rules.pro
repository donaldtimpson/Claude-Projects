# Ludus release (R8). Nothing needs keeping by hand: no reflection, every kotlinx.serialization
# call passes its serializer explicitly (the library ships its own rules), images and JSON load
# from assets by name, and fonts are referenced as R.font constants.

# Readable crash stacks in the Play Console: keep line numbers; the mapping file
# (app/build/outputs/mapping/release/mapping.txt) is uploaded with the bundle automatically.
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile
