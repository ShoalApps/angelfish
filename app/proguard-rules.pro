# R8 only removes what nothing uses. Names stay as written, so crash reports can be read and
# anything looked up by name is still found.
-dontobfuscate
-keepattributes *Annotation*,Signature,InnerClasses,EnclosingMethod,Exceptions,SourceFile,LineNumberTable

# Our own code: the TV page and the token page call into it from JavaScript, and it is a small part of the app.
-keep class io.github.shoalapps.** { *; }

# YouTube extraction, with the JavaScript engine and JSON parser it runs on.
-keep class org.schabi.newpipe.extractor.** { *; }
-keep class org.mozilla.javascript.** { *; }
-keep class org.mozilla.classfile.** { *; }
-keep class com.grack.nanojson.** { *; }

# yt-dlp and FFmpeg: unpacked by name, with results read into classes by Jackson.
-keep class com.yausername.** { *; }
-keep class com.fasterxml.jackson.** { *; }
# They unpack Python with these, which create their own classes by reflection.
-keep class org.apache.commons.compress.** { *; }
-keep class org.apache.commons.io.** { *; }
-keepclassmembers enum * { *; }

# Parts of these libraries meant for desktop Java or for extras we don't include.
-dontwarn java.beans.**
-dontwarn java.lang.management.**
-dontwarn javax.script.**
-dontwarn javax.lang.model.**
-dontwarn jdk.dynalink.**
-dontwarn org.w3c.dom.bootstrap.**
-dontwarn com.google.re2j.**
-dontwarn com.github.luben.zstd.**
-dontwarn org.brotli.dec.**
-dontwarn org.tukaani.xz.**
-dontwarn org.objectweb.asm.**
-dontwarn org.slf4j.**
-dontwarn org.bouncycastle.**
-dontwarn org.conscrypt.**
-dontwarn org.openjsse.**
