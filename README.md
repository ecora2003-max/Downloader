# Downloader

Android-Browser zur Medienanalyse für öffentliche oder selbst betriebene Webseiten, Deutsch, Android 8.0+ (API 26).

## Bedienung
1. HTTPS-Webadresse eingeben.
2. Ein Video regulär im Browser starten.
3. Unter **Medien** erscheinen HTML-Videoquellen, direkte Medienlinks, Stream-Manifeste und iframe-Kandidaten.
4. **Abspielen** öffnet eine geeignete öffentliche Quelle im Android-Player; **Kopieren** kopiert die Adresse.

Der Browser nutzt Android WebView. Die Erkennung berücksichtigt URL-Endungen von Ressourcenanfragen sowie das DOM, einschließlich zugänglicher Same-Origin-Frames. Ein iframe ist lediglich ein Kandidat, nicht zwingend ein Player. Blob-Quellen sind nur im Browser nutzbar. Keine Anfragen mit Zugangsdaten oder Cookies werden an den separaten Player weitergegeben. DRM, Login-Walls und andere Zugriffskontrollen werden nicht umgangen. DASH-Manifeste werden erkannt, aber vom separaten Android-Player nicht unterstützt. Native Wiedergabe hängt von Format, Gerät und Server ab. Die Anwendung speichert keine Fundliste dauerhaft und sendet sie nicht an einen eigenen Server.

## Bauen
In Android Studio öffnen oder mit JDK 17, Gradle 8.9 und Android SDK 35:
```sh
gradle :app:assembleDebug
```
Ergebnis: `app/build/outputs/apk/debug/app-debug.apk`.

Eine Internetverbindung wird ausschließlich für die aufgerufenen Seiten und Quellen benötigt.

## Lokale Logiktests
```sh
mkdir -p /tmp/downloader-tests
javac -d /tmp/downloader-tests app/src/main/java/com/ecora/downloader/MediaClassifier.java tools/MediaClassifierCheck.java
java -cp /tmp/downloader-tests com.ecora.downloader.MediaClassifierCheck
```
