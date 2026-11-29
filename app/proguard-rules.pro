# The app uses no reflection-based libraries, so the default
# proguard-android-optimize.txt rules shipped with AGP are sufficient.
# Keep line numbers so crash reports in Play Console are readable
# (upload the mapping.txt from app/build/outputs/mapping/release/).
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile
