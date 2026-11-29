# Reglas de R8 para Hilo

# Análisis guardado en el celular (serialización de Java): campos y nombres intactos
-keepclassmembers class * implements java.io.Serializable {
    static final long serialVersionUID;
    private static final java.io.ObjectStreamField[] serialPersistentFields;
    !static !transient <fields>;
    private void writeObject(java.io.ObjectOutputStream);
    private void readObject(java.io.ObjectInputStream);
    java.lang.Object writeReplace();
    java.lang.Object readResolve();
}
-keepnames class com.hilo.lector.text.** implements java.io.Serializable

# Puente con la página de fórmulas (WebView)
-keepclassmembers class * {
    @android.webkit.JavascriptInterface <methods>;
}
-keepattributes JavascriptInterface

# PDFBox (lee recursos y clases por nombre)
-keep class com.tom_roush.pdfbox.** { *; }
-keep class com.tom_roush.fontbox.** { *; }
-keep class com.tom_roush.harmony.** { *; }
-dontwarn com.gemalto.jp2.**
-dontwarn org.bouncycastle.**
-dontwarn javax.xml.**

# RAR de los cómics
-keep class com.github.junrar.** { *; }
-dontwarn org.slf4j.**
-dontwarn org.apache.commons.vfs2.**

# jsoup (EPUB): partes opcionales
-dontwarn org.jspecify.**
-dontwarn com.google.re2j.**

# Para que los informes de errores sigan diciendo en qué archivo y línea fue
-keepattributes SourceFile,LineNumberTable
