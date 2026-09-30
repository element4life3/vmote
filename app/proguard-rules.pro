# Add project specific ProGuard rules here.
# You can control the set of applied configuration files using the
# proguardFiles setting in build.gradle.kts.
#
# For more details, see
#   http://developer.android.com/guide/developing/tools/proguard.html

# ML Kit (text recognition, used by the MAC camera scan) creates its component registrars by name
# from the manifest and calls getComponents(). The keep rule shipped in firebase-components 16.1.0
# keeps only the class names; R8 full mode then strips their constructors, the registrars are
# skipped, and TextRecognition.getClient() crashes on a null factory. Keep the constructor too.
-keep class * implements com.google.firebase.components.ComponentRegistrar {
    <init>();
    public java.util.List getComponents();
}
