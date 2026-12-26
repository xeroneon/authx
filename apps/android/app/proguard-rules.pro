# AuthX R8 keep rules.

# kotlinx.serialization: keep generated serializers + companion serializer() lookups on our models.
-keepattributes Signature, InnerClasses, EnclosingMethod, RuntimeVisibleAnnotations, AnnotationDefault
-keepclassmembers class dev.xeroneon.authx.** {
    *** Companion;
}
-keepclasseswithmembers class dev.xeroneon.authx.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-keep,includedescriptorclasses class dev.xeroneon.authx.**$$serializer { *; }

# BouncyCastle ships optional integrations that are not on Android; silence missing-class checks.
-dontwarn javax.naming.**
-dontwarn java.awt.**
-dontwarn org.bouncycastle.**
