# Navigation 3 keys are restored from saved state through kotlinx.serialization.
-keepclassmembers @kotlinx.serialization.Serializable class com.pulsedeck.app.** {
    *** Companion;
    kotlinx.serialization.KSerializer serializer(...);
}
