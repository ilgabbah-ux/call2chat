# libphonenumber carica i metadati dalle risorse
-keep class com.google.i18n.phonenumbers.** { *; }

# Le classi dell'app dichiarate nel manifest (activity, servizi, receiver, widget) sono tenute
# in automatico da Android: niente regola generale, così R8 toglie il codice che non serve.

# Mantiene le righe nei rapporti degli arresti anomali (Android vitals)
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile
