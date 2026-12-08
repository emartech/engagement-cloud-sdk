# Consumer R8 rules for the Engagement Cloud SDK.
# Bundled into the AAR and applied automatically in consumer app builds.
# Keep only what consumers reach reflectively or by name; everything else
# survives R8 through normal usage references.

# Public entry point and documented API surface.
-keep class com.sap.ec.android.EngagementCloud { *; }
-keep interface com.sap.ec.**Api { *; }
-keep class com.sap.ec.api.** { *; }

# Enums deserialized from push payloads via Enum.valueOf.
-keepclassmembers enum com.sap.ec.** {
    public static **[] values();
    public static ** valueOf(java.lang.String);
}
