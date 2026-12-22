# SONORA release R8 rules.
# Compose, Media3 and AndroidX ship their own consumer rules; the app
# uses no reflection or serialization, so nothing extra is kept here.
# The playback service and activity are kept through the manifest.

# Keep line numbers readable in crash traces.
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile
