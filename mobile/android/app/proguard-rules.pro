# Add project specific ProGuard rules here.
# By default, the flags in this file are appended to flags specified
# in C:\Users\Sabri\AppData\Local\Android\Sdk/tools/proguard/proguard-android.txt
# You can edit the include path and order by changing the proguardFiles
# directive in build.gradle.
#
# For more details, see
#   http://developer.android.com/guide/developing/tools/proguard.html

# Add any project specific keep options here:

# If your project uses WebView with JS, uncomment the following
# and specify the fully qualified class name to the JavaScript interface
# class:
#-keepclassmembers class fqcn.of.javascript.interface.for.webview {
#   public *;
#}

# Glide 4.16, Gson 2.13 and Firebase ship their own R8 rules, so none are needed for them here.

# ---- TouchDown R8 rules (added with minifyEnabled, version 48) ----

# Readable Crashlytics stack traces: keep file names and line numbers.
-keepattributes SourceFile,LineNumberTable,Signature,InnerClasses,EnclosingMethod,*Annotation*
-renamesourcefileattribute SourceFile

# Gson maps the server's JSON to these classes by field name (no @SerializedName),
# so their fields, constructors and enum constants must keep their names.
-keep class lk.rc07.ten_years.touchdown.models.** { *; }
-keep class lk.rc07.ten_years.touchdown.utils.ReadSyncJson$MetaData { *; }
-keep class lk.rc07.ten_years.touchdown.utils.SynchronizeData$JsonStatus { *; }
-keepclassmembers enum lk.rc07.ten_years.touchdown.** { *; }

# Gson TypeToken anonymous subclasses need their generic signature.
-keep,allowobfuscation,allowshrinking class com.google.gson.reflect.TypeToken
-keep,allowobfuscation,allowshrinking class * extends com.google.gson.reflect.TypeToken
