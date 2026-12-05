# PallTour Android preview
Native Android Java preview, not the full release. Package com.pallx.palltour. 
Includes local GPS ride recording with foreground notification, OpenStreetMap display, recorded trail, distance, speed, elapsed time, saved history and text sharing. No account, routing engine, traffic feed, multiuser, intercom, or PallConnect. No background location sharing. GPS must be enabled; precise location permission is needed. Map tiles need network; the public OSM tile service is for low-volume interactive preview only, not production or offline bulk downloads. 
Build with Java 17, Gradle 8.9 and Android SDK 35: gradle assembleDebug.
Debug APK output: app/build/outputs/apk/debug/app-debug.apk. Not road-tested. Do not interact with the app while riding.
