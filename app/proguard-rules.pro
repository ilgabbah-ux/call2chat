# libphonenumber carica i metadati dalle risorse
-keep class com.google.i18n.phonenumbers.** { *; }

# Classi dell'app: tenute intere (servizi, receiver e activity dichiarati nel manifest, JSON)
-keep class com.gabbah.call2chat.** { *; }
# Mantiene le righe nei rapporti degli arresti anomali (Android vitals)
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile
