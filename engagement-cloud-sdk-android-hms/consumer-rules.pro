# Consumer R8 rules for the Huawei (HMS) integration.
# Bundled into the AAR and applied automatically in consumer app builds.

# Loaded reflectively by the core SDK via Class.forName("com.sap.ec.HuaweiServiceChecker").
-keep class com.sap.ec.HuaweiServiceChecker {
    <init>();
    public boolean check(android.content.Context);
}

# Optional classes referenced by the Huawei HMS libraries but not always present.
-dontwarn android.telephony.HwTelephonyManager
-dontwarn com.huawei.android.os.BuildEx$VERSION
-dontwarn com.huawei.hianalytics.**
-dontwarn com.huawei.libcore.io.**
-dontwarn org.bouncycastle.**
