# Browsa

Zuvor Downloader; die Paket-ID bleibt für Updates unverändert.

Android-Browser zur Medienanalyse für öffentliche oder selbst betriebene Webseiten, Deutsch, Android 8.0+ (API 26).

## Bedienung
1. HTTPS-Webadresse eingeben.
2. Ein Video regulär im Browser starten.
3. Über das Filmsymbol rechts neben der Frontkamera **Medien** öffnen. Dort erscheinen HTML-Videoquellen, direkte Medienlinks, Stream-Manifeste und iframe-Kandidaten.
4. **In neuem Tab öffnen** öffnet die erkannte HTTPS-Adresse regulär im Browser. Der integrierte Player öffnet heruntergeladene Videodateien.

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

## Pop-up-Blocker und Seitenschutz (0.2.0)
Neue Fenster und Tabs werden grundsätzlich abgelehnt, bevor sie geöffnet werden. Der standardmäßig aktivierte Seitenschutz sperrt zusätzlich Wechsel des obersten HTML-Dokuments. Adressleiste und Zurück-/Vorwärts-Buttons gelten als ausdrücklich gewollte Navigation; beim Laden bleiben zunächst HTTPS-Serverweiterleitungen innerhalb desselben Hosts (inkl. www-Variante) erlaubt. Der Schalter **Seitenschutz** erlaubt normale Navigation auf der Webseite, ohne die Pop-up-Sperre aufzuheben. Der Zähler erfasst erkannte blockierte Versuche, nicht automatisch alle vom WebView selbst abgewehrten Versuche. Iframes und Medienressourcen bleiben unabhängig vom Seitenschutz ladbar. Bei Navigationen, die WebView erst nach dem Start meldet, wird die bisherige Seite nach Möglichkeit wiederhergestellt (ggf. durch erneutes Laden); reine In-Page-/SPA-Änderungen können nicht zuverlässig abgefangen werden.

Zusätzlich lässt sich die Logik prüfen:
```sh
javac -d /tmp/downloader-tests app/src/main/java/com/ecora/downloader/{MediaClassifier,NavigationGuard}.java tools/NavigationGuardCheck.java
java -cp /tmp/downloader-tests com.ecora.downloader.NavigationGuardCheck
```

## 0.3.0 – Tabs, Blockierprotokoll und kompakter Browser
- Tabs behalten ihre eigene WebView, Fundliste, Navigation und Schutzeinstellungen. Mit + öffnen und × schließen (maximal 12 Tabs).
- **Seitenschutz** blockiert externe Navigation; **Interne Seitenwechsel** sind standardmäßig erlaubt (gleicher HTTPS-Host einschließlich www-Variante und Port, nicht beliebige Subdomains). Bei ausgeschalteten internen Wechseln bleibt das geöffnete Dokument wie in 0.2.0 fixiert.
- Auf den Blockierzähler tippen: bis zu 500 letzte Ereignisse je Tab, Uhrzeit, Zieladresse sofern bekannt, Grund und gezieltes Öffnen eines HTTPS-Links nach Bestätigung im neuen Tab.
- Pop-up-Zielerfassung verwendet vorübergehend eine unsichtbare WebView ohne Netzwerkzugriff, Skripte oder Dateizugriff. Sie wird nach der Erfassung bzw. spätestens nach 1,8 Sekunden entsorgt. Unbekannte Zieladressen bleiben als solche gekennzeichnet. Es wird kein Pop-up im ursprünglichen Tab angezeigt.
- Werkzeuge lassen sich einklappen. Titel und dauerhafte Erklärungstexte im Browser wurden entfernt. Das Protokoll ist flüchtig und lokal; nicht automatisch vom WebView gemeldete Blockierungen können nicht erfasst werden.

Die bisherigen Tests wurden um den Blockierprotokoll-Test ergänzt:
```sh
javac -d /tmp/downloader-tests app/src/main/java/com/ecora/downloader/{MediaClassifier,NavigationGuard,BlockedLog}.java tools/{MediaClassifierCheck,NavigationGuardCheck,BlockedLogCheck}.java
java -cp /tmp/downloader-tests com.ecora.downloader.MediaClassifierCheck
java -cp /tmp/downloader-tests com.ecora.downloader.NavigationGuardCheck
java -cp /tmp/downloader-tests com.ecora.downloader.BlockedLogCheck
```

## 0.4.0 – Downloads
WebView-Dateidownloads und der Download-Knopf bei direkten Videodateien öffnen zunächst einen Bestätigungsdialog mit Dateiname, URL und (soweit bekannt) Größe. Erst nach ausdrücklicher Bestätigung wird der Android-Downloadmanager beauftragt. Die Dateien landen im öffentlichen Download-Ordner, mit eindeutigem Dateinamen; die Schaltfläche **Downloads** öffnet die Systemübersicht. Auf Android 8/9 wird gegebenenfalls erst die Speicherberechtigung abgefragt. Es werden keine Dateien automatisch geöffnet, keine Anmeldedaten aus dem Browser übertragen und keine Streamsegmente zusammengeführt. HLS-/DASH-Playlists und browserinterne Blob-URLs werden nicht als direkte Dateidownloads angeboten. Hintergrundtabs starten keine Downloadabfragen. Die Prüfungen in `tools/DownloadPolicyCheck.java` decken die URL-/Playlist-Filter und Dateinamenbehandlung ab.

## 0.5.0 – Lesezeichen und Seitenschutz
Lesezeichen werden lokal dauerhaft gespeichert. Stern neben der Adressleiste: hinzufügen, umbenennen oder entfernen. **Lesezeichen** zeigt eine durchsuchbare Liste; antippen öffnet im aktuellen Tab, lang antippen ermöglicht Öffnen im neuen Tab oder Bearbeiten. Keine Synchronisierung oder Übermittlung an externe Dienste.

**Seitenschutz: AUS** deaktiviert jetzt beide Navigationssperren für den aktiven Tab: externe HTTPS-Seitenwechsel und neue Browserfenster. Eine von WebView gemeldete neue Fensteranfrage des aktiven Tabs wird in einem echten neuen Tab mit ebenfalls deaktiviertem Seitenschutz geöffnet; das Tab-Limit bleibt bestehen. Nicht-HTTPS-Netzwerkziele und externe App-Intents werden weiterhin nicht geöffnet. Hintergrundtabs dürfen nicht selbst den aktiven Tab wechseln. Bei eingeschaltetem Schutz werden neue Fenster weiterhin blockiert und nach Möglichkeit protokolliert. Normale manuell erstellte Tabs starten geschützt. Es wird kein Zugriffsschutz externer Medienserver umgangen.

### Website-Ausnahmen (0.5.0)
Im Navigationsprotokoll einen bekannten HTTPS-Link antippen und **Website entblocken** wählen. Freigaben gelten appweit über Tabs und Neustarts hinweg für alle Pfade eines Hosts, einschließlich der www-Variante, mit gleichem Port. Andere Subdomains und Hosts bleiben unabhängig; es wird nicht anhand eines unsicheren Suffixvergleichs freigegeben. Eine Ausnahme erlaubt Weiterleitungen im aktuellen Tab und erkennbare Pop-ups aus dem aktiven Tab in einem neuen geschützten Tab, sofern das Tab-Limit nicht erreicht ist. Für Pop-ups kann nur eine vom WebView erkennbare Zieladresse verwendet werden; solche später geöffneten Pop-ups sind neue GET-Navigationen, keine Wiederherstellung des ursprünglichen Fensterzustands. Im Protokoll werden blockierte, erlaubte und aktuell entblockte Versuche gemeinsam aufgeführt. Freigaben können sowohl am Eintrag als auch über **Freigaben** wieder entzogen werden. Alte Versuche bleiben sichtbar. Die Zahl neben dem Seitenschutz zählt alle protokollierten Versuche. Kein Zugriffsschutz eines Zielservers wird dadurch umgangen.

## 0.6.0 – In-App-Downloads
Die Schaltfläche **Downloads** öffnet eine eigene Übersicht der von dieser App an Androids Downloadmanager übergebenen Downloads (auch aus zuvor installierten Versionen, sofern Android sie noch registriert). Die Liste wird beim Öffnen und während der Anzeige einmal pro Sekunde im Hintergrund abgefragt. Status, geladene und gesamte Größe sowie Prozent/Fortschrittsbalken werden dargestellt; bei unbekannter Gesamtgröße bleibt der Balken unbestimmt. Bei abgeschlossenem Download kann die Datei direkt aus der Liste geöffnet werden: Videos mit dem integrierten Player, andere Dateitypen über Androids Dateiauswahl zum Öffnen. Laufende Downloads können nach Bestätigung abgebrochen werden. Die Dateiablage bleibt unverändert im öffentlichen Download-Ordner; Downloads können außerhalb der App weiterlaufen. Es werden keine neuen Berechtigungen benötigt. Die Liste enthält keine systemfremden oder von anderen Apps gestarteten Downloads.

## 0.7.0 – Vereinfachte Medienliste
Die Medienliste bietet pro HTTPS-Quelle nur die Aktion **In neuem Tab öffnen**. Direkte Videodateien und HLS-/DASH-Manifeste sind als Kandidaten markiert, aktive Wiedergaben zusätzlich hervorgehoben. Einbettungen bleiben als solche erkennbar. Blob-Quellen sind nur im ursprünglichen Browser-Tab verwendbar. Das Öffnen eines Links lädt die URL regulär im neuen Browser-Tab, garantiert jedoch keine Wiedergabe (etwa bei einer HLS-Playlist oder serverseitigen Zugriffsbeschränkungen). Browser-Dateidownloads bleiben mit Bestätigung verfügbar; der integrierte Player kann weiterhin heruntergeladene Videos öffnen.

## 0.8.0 – Webseite neu laden
Die Schaltfläche ↻ neben Zurück/Vorwärts lädt die aktuell angezeigte Webseite des ausgewählten Browser-Tabs über WebView.reload neu. Die Adresseingabe, andere Tabs, Lesezeichen, Navigationsverlauf und Schutzeinstellungen werden dabei nicht zurückgesetzt. Das Medienverzeichnis des neu geladenen Dokuments wird wie bei normalen Seitenwechseln neu erfasst. Der Button steht auch bei eingeklappten Werkzeugen zur Verfügung und ist auf leeren Tabs deaktiviert.

## 0.9.0 – Werbe-Overlays
Der separate Schalter **Werbe-Overlays** ist in neuen Tabs standardmäßig aktiv. Er blendet klar als Werbung gekennzeichnete, positionierte Elemente mit Schließsymbol aus, auch wenn sie nachträglich per JavaScript erscheinen. Die Zahl am Schalter zeigt die aktuell ausgeblendeten Elemente des aktiven Dokuments; das Navigationsprotokoll bleibt unverändert. Der Schalter wirkt unabhängig vom Seitenschutz und gilt für den jeweiligen Tab. Beim Ausschalten werden die ausgeblendeten Elemente nach Möglichkeit wiederhergestellt. Unbekannte Dialoge, Formulare, Medienplayer, Zustimmungs-, Anmelde-, Zahlungs- und Altersprüfungsdialoge werden nicht gezielt ausgeblendet. Es handelt sich um kosmetische Filterung im Hauptdokument, nicht um eine Netzwerk-Werbeblockliste: fremde iframe-Inhalte, unmarkierte Werbung und zusätzliche Abdunklungen/Scrollsperren werden möglicherweise nicht erkannt. Eine Werbeanzeige kann kurz sichtbar sein, bevor sie erkannt wird.

Lokale DOM-Simulation (keine Android-Geräteprüfung): `node tools/OverlayBlockerCheck.js`.

## 1.0.0 – Neue Designarchitektur
- Einzeilige Adressleiste mit Zurück, Vorwärts, Lesezeichen und Tab-Anzahl; keine permanente Tab-Leiste und keine untere App-Navigation.
- Tab-Übersicht mit Titel, Domain, Vorschau, aktivem Tab, Schließen und neuem Tab. Vorschauen werden nach Möglichkeit lokal und ausschließlich im Arbeitsspeicher aus der WebView erzeugt; geschützte oder nicht darstellbare Inhalte können als Platzhalter erscheinen. Die lebenden WebViews behalten beim Wechsel ihren Verlauf und Scrollzustand.
- Horizontal über die Adressleiste wischen wechselt zum benachbarten Tab. Die zwei WebViews werden dabei seitlich verschoben; ein zu kurzer Wisch wird zurückgesetzt. Bei fokussierter Adresse bleibt Textbearbeitung möglich.
- Am oberen Seitenrand nach unten ziehen und loslassen aktualisiert die aktuelle HTTPS-Seite. Die Geste startet nur, wenn die WebView am oberen Ende steht, und ist auf einen kleinen Startbereich am oberen Seitenrand beschränkt.
- Schwebender, unbeschrifteter Werkzeug-Pill in der oberen rechten Ecke des Inhalts mit Ausklapppfeil, Schutz-/Navigationszähler und Medienzähler. Das Menü überlagert nur seinen eigenen Bereich und verschiebt die Webseite nicht.
- Schutzcenter als aufklappbarer Dialog mit Seitenschutz, erlaubten internen Wechseln, Werbe-Overlays, Protokollfiltern, Freigaben und Leeren. Die bisherigen Host-Ausnahmen und Schutzeinstellungen bleiben erhalten.
- Medienkarten mit Format- und Status-Chips, durchsuchbare Lesezeichen-Ansicht, gruppierte Downloads und integrierter Player mit Wiedergabe-/Pause-, Zeitleisten-, Sprung- und Vollbildsteuerung.

Die Gestenentscheidung wird in `tools/GesturePolicyCheck.java` geprüft. Geräte-, WebView- und Layouttests bleiben separat erforderlich. Siehe [Designarchitektur](docs/design-architecture.md).

## 1.1.0 – Kontextmenü
Langes Drücken auf HTTPS-Links und Bilder öffnet ein natives Kontextmenü. Links lassen sich im aktuellen oder in einem neuen Tab öffnen, kopieren oder teilen; erkennbare direkte Dateilinks können heruntergeladen werden. Bilder bieten eigene Aktionen zum Öffnen, Speichern und Kopieren/Teilen der Bildadresse. Bei verlinkten Bildern werden Linkziel und Bild-URL getrennt behandelt. Downloads benötigen weiterhin die bisherige Bestätigung und erscheinen in der Downloadübersicht. Normale Textauswahl bleibt dem WebView überlassen. Nicht direkt per HTTPS adressierbare Bilder (z. B. `data:`, `blob:`) werden dadurch nicht als Downloads unterstützt. Die Logiktests stehen in `tools/WebContextMenuCheck.java`.

## 1.2.0 – Netzwerk-Werbe- und Trackingblocker
Ein standardmäßig aktiver, appweiter Schalter im Schutzcenter filtert HTTP(S)-Ressourcen in allen Browser-Tabs **vor dem regulären WebView-Ladevorgang** und vor der Medienerkennung. Ein Service-Worker-Client prüft auch von WebView gemeldete Service-Worker-Anfragen. Bei einem Treffer erhält WebView lokal eine leere 403-Antwort (bei Hauptdokumenten eine Blockiermeldung) statt die Ressource abzurufen. Die Regeln kombinieren zwei lokal mitgelieferte Hostlisten mit eigenen Domain-Suffix- und präzisen Endpunktregeln. Quellen, Lizenztexte und Snapshot-IDs: [Hinweise](app/src/main/assets/network_hosts_NOTICE.txt). In Version 1.2.0 wurden die Listen noch nicht selbstständig heruntergeladen.

Im **Netzwerkprotokoll** werden Blockierungen appweit nach Host und Grund gruppiert; es speichert keine URL-Pfade, Parameter oder Cookies. Es behält die letzten 400 unterschiedlichen Hosts im Arbeitsspeicher und zählt alle erfassten Blockierungen. Gezielte Freigaben gelten ausschließlich für den ausgewählten Host, auch über Neustarts hinweg. Freigaben und der Netzwerkschalter sind unabhängig vom Navigations- und Overlay-Schutz. Nach Änderungen empfiehlt sich ein Neuladen der Seite. Ein Download wird auch vor seiner Übergabe an den Android-Downloadmanager geprüft.

**Grenzen:** WebView-Filterung ist kein geräteweiter DNS-/VPN-Filter, kein ausführbarer Malware-Scanner und kein vollständiger Ersatz für einen Browser-Contentblocker. WebView meldet bei Redirects nur die erste URL an shouldInterceptRequest; nicht alle Netzwerkpfade (z. B. WebSockets oder bereits zwischengespeicherte Inhalte) sind erfassbar. Unbekannte und nicht durch Regeln abgedeckte Ressourcen bleiben unberührt. Nach Übergabe an den Android-Downloadmanager kann die App dessen Folgeanfragen nicht filtern. Die Hostlisten sind versionierte statische Snapshots, keine Garantie für vollständige oder stets aktuelle Erkennung. Tests: `tools/NetworkBlockerCheck.java` im Projektverzeichnis ausführen.

## 1.3.0 – Automatische Blocklisten-Aktualisierung

Die beiden bisherigen Quellen (Steven Black und AdAway) werden standardmäßig über einen netzwerkgebundenen, über Neustarts erhaltenen Android-Job ungefähr täglich geladen. Beim App-Start wird ein überfälliges Update zusätzlich eingeplant. Android kann Hintergrundaufgaben wegen Akku-, Daten- und Systembeschränkungen verschieben; nach einer erzwungenen Beendigung erfolgt die Neuplanung beim nächsten Start.

Im **Schutzcenter → Netzwerkprotokoll (lange drücken)** stehen der letzte erfolgreiche Aktualisierungszeitpunkt, Anzahl der Regeln, Status, ein dauerhaft gespeicherter Automatikschalter und **Jetzt aktualisieren** zur Verfügung. Manuelle Updates funktionieren auch bei deaktivierter Automatik. Die Aktualisierung ist vom eigentlichen Netzwerkblocker unabhängig; Freigaben, andere Schalter und Navigationsprotokolle bleiben erhalten.

Die Downloadziele sind fest vorgegeben und verwenden HTTPS mit normaler Zertifikatsprüfung, ohne Weiterleitungen, WebView-Cookies oder Webseitenadressen. Es werden nur die beiden Hostlisten geladen. Größen- und Zeitgrenzen, HTTP-Status, vollständige Antwort, UTF-8, Quellenkennung, Host-Syntax und Mindestanzahl der Einträge werden geprüft. Bei einem auffälligen Rückgang der Anzahl (unter die Hälfte der vorhandenen oder mitgelieferten Liste) wird das Update abgelehnt. Beide Quellen müssen erfolgreich sein; das neue Regelset wird gemeinsam und mit Prüfsummen atomar gespeichert und erst danach aktiviert. Bei Fehlern bleiben die bisherigen Regeln aktiv, bei unlesbarer lokaler Sicherung die mitgelieferten Listen. Die Prüfsummen erkennen lokale Beschädigung, authentifizieren nicht die Aussagen der Quellen. Die Listen bleiben kuratierte Filter und kein vollständiger Schadsoftware-Schutz. Neu sind die normalen Android-Berechtigungen für Netzstatus und Aufgabenplanung über Neustarts, ohne Berechtigungsdialog.

Tests: `tools/BlocklistSnapshotCheck.java` prüft Validierung, Fehlerfälle, Integrität, Aktualisierungsintervalle und Erhalt von Freigaben. Automatische Jobausführung und Live-HTTPS-Abruf benötigen separate Gerätetests.

## 1.4.0 – Liquid Flow (Android, ohne VR)
- Schlanke, unten schwebende Adress- und Navigationskapsel mit Zurück/Vorwärts, URL, Tab-Zähler und einem einzigen Werkzeug-Symbol. Horizontaler Tab-Wechsel und Pull-to-refresh bleiben erhalten. Der Browserinhalt hat einen eigenen Bereich, damit auch die untersten Seitenlinks erreichbar bleiben.
- Kleine Schutz-/Medienzähler oben; das scrollbare Glas-Werkzeugmenü öffnet nach oben und bietet Browser, Medien, Downloads, Player, Lesezeichen, schnelle Schalter für Seitenschutz und Netzwerkfilter sowie Zugang zum vollständigen Schutzcenter. VR wird weder angezeigt noch implementiert.
- Helles und dunkles Material gemäß Android-Systemdesign; dynamische, auf 14 % begrenzte Tönung anhand sicher geparster CSS-Farbangaben der aktuellen Seite. Website-Farben beeinflussen keine Schutzsymbole, URL-Angaben oder Sicherheitsentscheidungen.
- AGSL-Glanzshader ab API 33 für ausgewählte Glasflächen, ansonsten statische GradientDrawable-/Canvas-Verläufe. Keine permanente Render- oder Screenshot-Schleife, kein echter Hintergrund-Weichzeichner oder physikalisches Refraction-Rendering. Menüs respektieren deaktivierte Systemanimationen.
- Glaskarten für Tab-Vorschauen, Medien und Downloads, gemeinsame Download-/Medien-Umschaltung. Vorschaubilder ausschließlich abgeschlossener lokaler Video-/Bilddownloads ab API 29 asynchron über Androids ContentResolver, flüchtiger, beschränkter Cache mit Datei-Icon als Rückfall.
- Bestehende Download-Bestätigung, Dateiöffnen/-abbruch, Kontextmenüs, Tab-Logik, Website-Ausnahmen, WebView-Härtung, Netzwerkfilter und automatische Blocklisten-Aktualisierung bleiben erhalten. Laufende Downloads lassen sich weiterhin abbrechen (kein neuer Pause-Mechanismus).
- Neue JVM-Prüfung: `tools/LiquidPaletteCheck.java`. Geräteabnahme von Glas-Shadern, Layout, Animationen, Vorschaubildern und Gesten steht aus.

## 1.4.2 – Ice Glass / Edge-to-edge
- Helle Eisglas-Oberfläche gemäß Designentwurf, unabhängig vom System-Dunkelmodus. Webseiten behalten ihren eigenen Farbstil und die systemabhängige WebView-Darstellung.
- Transparente Status- und Gestenleisten; Seitenhintergrund läuft ohne blaue Balken bis an die Displaykante. Adresskapsel und getrennte Schutz-/Medienabzeichen schweben über dem Inhalt. Ein Abwärtsscrollen oder langes Drücken des Werkzeug-Symbols reduziert die Kapsel; Aufwärtsscrollen oder Antippen des kleinen Pfeils zeigt sie wieder. Tastatur, Aussparungen und Seitenwechsel berücksichtigen native Insets.
- Mehrschichtiger, weicher Eisblau-Hintergrund, hellere Glanzkanten und kleine flüchtige, stark herunterskalierte WebView-Ausschnitte hinter der Kapsel und dem Menü nach Ruhephasen. Keine dauerhaft laufende Capture-Schleife und keine neuen Berechtigungen; bei nicht darstellbarem Hintergrund bleibt der statische Glasverlauf.
- Vollbildvideos verwenden die immersive Systemleistensteuerung; nach Ende wird das normale Layout wiederhergestellt. Tabkarten zeigen den oberen Ausschnitt der echten Seite, runde Glas-Plusaktion und subtil markierten aktiven Tab.
- Schutz-, Navigations- und Downloadentscheidungen unverändert. Die Farb- und Logiktests ersetzen nicht die visuelle Abnahme auf einem realen Android-Gerät.

## 1.4.3 – Transparent Neutral Glass
- Hell/Dunkel folgt wieder dem Android-Systemdesign; ruhige neutrale Hintergründe statt Eisblau.
- Dezente getönte Glasflächen mit schmalen Lichtkanten, reduzierten Reflexen und zurückhaltendem Schatten. Die browserseitige Tönung berücksichtigt den Seitenhintergrund und hält die Bedienung lesbar, auch wenn die Website einen anderen Helligkeitsmodus verwendet. Der vorhandene kleine flüchtige Backdrop-Abtastschritt wird schwächer eingemischt.
- Tab-Kacheln bestehen nur aus der tatsächlichen Webseitenvorschau und dem schwebenden X in einem runden Glasknopf. Keine Titel-, Domain-, Icon- oder zusätzlichen Kartenflächen. Der aktive Tab erhält eine dünne Kontur; die kreisförmige Schaltfläche hat einen separaten 44-dp-Touchbereich.
- Transparente Systemleisten, frei schwebende Browsernavigation, Vollbild sowie alle Sicherheits- und Downloadfunktionen bleiben erhalten.
- Die Tab-Übersicht wird aus der Browserkapsel über ein Tab-Liniensymbol statt einer nummerierten Schaltfläche geöffnet; die Zahl bleibt für Screenreader verfügbar. URL und Icons liegen direkt in der schmalen Kapsel.

## 1.5.0 – Smartphone-VR (erste Geräte-Beta)
- Einstieg unter **Werkzeuge → VR-Modus**. Ein privater, nur für Browsa eigener virtueller Bildschirm enthält dieselben WebViews, Tabs, Medien, Downloads und den lokalen Player. OpenGL ES zeichnet die flache Leinwand räumlich für zwei Augen; kein zweiter Browser, keine Bildschirmaufnahme anderer Apps und keine zusätzlichen Berechtigungen.
- Smartphone quer in die Brille einsetzen. Rotationssensor steuert die Blickrichtung; der Ring markiert den Blickpunkt auf der Leinwand. Kurz auf den Bildschirm tippen (auch Brillen-Tippmechanismus), Controller-A/Enter oder Lautstärke+ = auswählen; mindestens 750 ms halten = Blickrichtung zentrieren. Android-Zurück oder **2D ×** beendet VR. Optionales Blickhalten (ca. 1,45 s) ist standardmäßig aus.
- Der VR-Dock bietet Browser-Zurück, Scrollen, QWERTZ-Tastatur, Setup, Reset und Exit. Setup: Leinwandbreite, Abstand, horizontale/vertikale Korrektur, IPD, Sichtfeld, optionale radiale Linsenkorrektur, Lautstärke und Standardwerte. Kalibrierwerte bleiben lokal gespeichert. Die Bewegungserfassung ist 3DoF (Kopfdrehungen, keine räumliche Positionsmessung).
- Web-Video im vorhandenen HTML5-Fullscreen und heruntergeladene Videos im vorhandenen Player auf einer ebenen Leinwand mit unverändertem Bildseitenverhältnis. Zusätzlich **Player → Videodatei öffnen**: Android-Dateiauswahl für lokale Videos. Keine Zusicherung für DRM/geschützte Oberflächen, Videocodecs oder alle Webseiten-Textfelder. Brillen ohne Rotationssensor bzw. kompatiblen virtuellen Display-/GLES-Stack werden mit einem Fehlerhinweis in 2D abgefangen.
- Native Sicherheits-/Downloadbestätigungen, vollständiges Schutzcenter, Lesezeichen-Dialoge und Dateiauswahl kehren bewusst zur regulären geschützten 2D-Oberfläche zurück. Es werden keine Bestätigungen umgangen oder automatisiert. Die Schnellschalter bleiben in VR nutzbar. Der VR-Modus endet beim Verlassen der App und gibt Sensoren, Display und Renderressourcen frei.
- Tests: VrMathCheck für relative Orientierung, Ebenen-Rayhit, Stereoabstand, Seitenverhältnis, Einstellungsgrenzen und Blickhalte-Toleranz. Die reale Brillen-/Geräteabnahme ist noch erforderlich.

### VR-Einrichtung (ab 1.6.0)

- Werkzeuge → VR-Modus öffnet die Einrichtung vor dem Start. Die Leinwandgröße,
  Position, Entfernung, Optik und Blickhaltezeit bleiben lokal gespeichert.
- Cardboard-Geräteprofil: direkt scannen, QR-Bild auswählen oder Profil-Link
  einfügen. Der QR-Decoder (ZXing 3.5.3, Apache-2.0) arbeitet offline. Nur bei
  bestätigten älteren goo.gl-Links wird die Umleitung vom Google-Kurzlink
  abgefragt; das Ziel wird nicht im Browser geöffnet. Abgelaufene Kurzlinks
  brauchen einen direkten Profilcode oder manuelle Kalibrierung.
- Profilwerte sind eine geometrische Annäherung für Smartphone-Brillen, keine
  Zertifizierung durch das Cardboard-SDK. Die physische Bildschirmgröße wird
  anhand Android-Displaymetriken geschätzt. Manuelle Korrektur bleibt möglich.
- VR: Tippen/Brillentaste, Blickhalten (optional), ↑/↓ im Dock oder
  Richtungstasten scrollen. Lang halten oder Reset zentriert die Blickrichtung.
  Kino blendet das VR-Dock bis auf eine kleine Wiederherstellungsfläche aus.
- Die Kamera wird ausschließlich im QR-Scanner verwendet; Browser-Webseiten
  erhalten weiterhin keine Kamerafreigabe. Lokale Videos werden weiterhin
  auf einer flachen Leinwand wiedergegeben.

### 1.6.2: VR-Dialoge und schwebende Steuerung

- Android-WebView-Auswahlfenster und app-eigene Dialoge werden unter Android 10+
  in beiden Augen im VR-Canvas angezeigt. Die Originalwidgets bleiben aktiv,
  Blick-Tipps, Listen-Scrollen und die VR-Tastatur werden darauf umgeleitet.
  Gesicherte bzw. nicht darstellbare Fenster wechseln aus Sicherheitsgründen in 2D.
- VR-Dock: dezenter Glas-Look, Luftspalt zur Leinwand, kein durchgehender
  Hintergrund, Blick-Hervorhebung. Transparenz gilt nur für den Dockbereich,
  nicht für die Videofläche.
- Geräteprofil: offizielle Cardboard-v1/v2-Vorgaben, direkte Geräteparameter
  auch in Herstellerlinks, lesbare Fehlerdiagnose mit Kopierfunktion.
  Nur nach expliziter Bestätigung werden bis zu fünf HTTPS-Weiterleitungen
  geprüft; es wird keine Website geöffnet und kein Antwortinhalt installiert.
- Neue Tabs öffnen https://www.google.com/. Die Browser-UI enthält außerdem
  die freischwebenden Systemindikatoren und kurzen Übergangsanimationen.

### 1.6.3: VR-Scrollen in Downloads

Die VR-Pfeile/Richtungstasten scrollen die aktive Downloadliste direkt,
ebenso die Medien- und Tabübersicht sowie das Werkzeugmenü. Die Position
der Downloadliste bleibt bei Fortschritts- und Vorschaubild-Aktualisierungen
nach Möglichkeit anhand der Download-ID und des sichtbaren Zeilenversatzes
erhalten. Website-Wischgesten bleiben unverändert.

### 1.6.4: Kompakter Statusbereich

Die 2D-Webseite beginnt unter einem schmalen, tatsächlich reservierten
Statusbereich in ihrer eigenen Hintergrundfarbe. Uhr, Akku, Schutz- und
Medienanzeige überdecken dadurch keine Website-Elemente mehr. Der Bereich
berücksichtigt auch Kameraaussparungen und schmale Fenster. Im Vollbild und
VR bleibt die Leinwand frei; beim Inline-Video bleibt nur der physische
Sicherheitsabstand. Die schwebende untere Browserleiste bleibt unverändert.

### 1.6.5: Manuelle Headset-Optik

- VR-Einrichtung: das bereitgestellte Profil „Meine Brille · 62 mm“ mit
  55 mm Display–Linsenabstand, 35 mm vertikalem Abstand, mittiger Ausrichtung,
  105° Sichtfeld sowie K1 = 0,404, K2 = 0,335, K3 = 0,000 ist als Voreinstellung
  auswählbar. Vorhandene Profile werden beim Update nicht überschrieben.
- VRMedia-JSON-Profile (Version 1) lassen sich offline über die Dateiauswahl
  oder durch Einfügen des JSON importieren. Werte und Dateigröße werden geprüft.
- Optische Kalibrierung mit radialem Polynom (K1–K3; höhere Cardboard-Koeffizienten
  bleiben erhalten), Ausrichtungswahl, numerischer Eingabe, A/B-Schalter und
  Live-Justierung im VR-Einstellungsmenü. Bei Ausrichtung „Zentriert“ ist der
  vertikale Abstand ohne Wirkung. Das JSON-Sichtfeld wird als voller vertikaler
  Winkel interpretiert; der ursprüngliche VRMedia-Renderer wurde nicht übernommen.
- Die Korrektur wirkt auf die Stereo-Projektion, nicht auf das Seitenverhältnis
  des Videos. Physische Bildschirmmaße bleiben eine Android-Metrik-Schätzung;
  das tatsächliche optische Ergebnis muss mit der Brille geprüft werden.

### 1.7.3: Medien- und Downloadblase

Das Filmsymbol an der Notch öffnet eine gemeinsame, oben verankerte Glasblase
mit X und einem einzigen animierten Downloads/Medien-Umschalter. Die Webseite
bleibt dahinter erhalten. Die untere Bereichsnavigation und ihre Wischgeste
entfallen vollständig; Wischen in der URL-Kapsel wechselt nur noch Web-Tabs.
Das Werkzeugmenü enthält eine einzige Blase mit Seitenschutz, Netzwerkfilter,
Schutzcenter, VR und Lesezeichen. Beim Öffnen der Blasen werden die übrigen
Glasflächen weich transparenter. Videos und lokale Dateien werden weiterhin
im integrierten Player geöffnet, der eigene Schließen- und VR-Tasten hat.

### 1.7.7: Schutzcenter und visuelle Hierarchie

Langes Drücken des linken Notch-Symbols schaltet den Seitenschutz des
aktuellen Tabs um; kurzes Drücken öffnet weiterhin das Schutzcenter.
Die wirklichen blockierten Navigationsversuche (seit dem letzten Leeren)
und die blockierten Netzwerkanfragen sind getrennt. Das Schutzcenter beginnt
mit beiden Protokollen, gefolgt von den Schutzschaltern. Der Schalter für
interne Seitenwechsel verwendet jetzt die blockierende Einstellung:
An blockiert interne Wechsel, solange Seitenschutz aktiv ist.
Die Blocklisten-Kachel entfällt; ihre Wartung bleibt per langem Drücken
auf das Netzwerkprotokoll zugänglich. Die automatische Aktualisierung
bleibt unverändert. Beim Öffnen beider Notch-Blasen treten Browserinhalt
und externe Bedienelemente animiert zurück; die untere Browserleiste
bleibt etwas besser lesbar als zuvor.

### 1.7.9: Blockierte Seitenwechsel direkt im Schutzcenter

Eine größenadaptive Kachel zeigt die letzten blockierten Navigationsereignisse
(neueste zuerst) mit direkten Freigeben/Blocken-Aktionen. Die Liste ist separat
scrollbar, Netzwerkprotokoll und Schutzschalter bleiben darunter. Die gespeicherten
Website-Freigaben sind in einer Glasblase über dem weich ausgeblendeten Schutzcenter
abrufbar und können dort direkt wieder blockiert werden. Die bestehenden
Freigabegrenzen (genauer HTTPS-Host inkl. Port und www-Variante) bleiben erhalten.

Beide großen Notch-Blasen erhalten eine minimal transparentere Tönung
(Deckkraft ca. 85,5 % statt 87,8 %), bei unveränderten Symbolen, Texten und
Hintergrundanimationen.

### 1.8.0: Große Werkzeugblasen

Das Drei-Punkte-Menü enthält nur VR und Lesezeichen. Beide öffnen die große
Glasfläche mit passendem Pfeil, X und identischer visueller Hierarchie wie die
Notch-Blasen. Die Werkzeugblase bleibt geöffnet; Schließen stellt ihre normale
Deckkraft wieder her. Die vollständige VR-Einrichtung und die durchsuchbare
Lesezeichenliste bleiben verfügbar. Im Schutzcenter wird die Überschrift anhand
der tatsächlichen Glyphenmitte auf die Winkelhalbierende der linken oberen
Kachelecke ausgerichtet.

### 1.8.1: Tastatur und Browserleiste

Die unteren Browserkapseln folgen der Tastatur ausschließlich beim Bearbeiten
der URL. Eingabefelder von Webseiten oder Lesezeichen verschieben die Leiste
nicht; sie liegt hinter der Tastatur und erscheint beim Schließen wieder.

### 1.8.2: Interne Seitenwechsel und Pop-ups

Bei deaktivierter Blockierung interner Seitenwechsel werden bewusst angetippte
Links desselben HTTPS-Hosts (inkl. www-Variante und Port) auch dann im bestehenden
Tab geöffnet, wenn die Website ein neues Fenster anfordert. Automatische
Pop-ups, externe Ziele und beliebige Subdomains bleiben geschützt; die
URL-Erfassung selbst bleibt netzwerk- und skriptfrei. Explizite Website-Freigaben
und der separate Netzwerkblocker bleiben wirksam. Bei erlaubten History-/SPA-
Wechseln wird auch die Navigations- und Wiederherstellungsadresse aktualisiert.

### 1.8.3: VR-Browser-Skalierung

Die virtuelle Anzeige orientiert sich an der Smartphone-Pixeldichte und strebt
800 dp logische Breite an. Je nach GPU sind 1440×900 bis 2560×1600 Pixel möglich.
Dadurch nehmen Browserkacheln weniger Leinwandfläche ein und die WebView erhält
einen breiteren und höheren Viewport. Leinwandformat (16:10), Brillenprofil,
Linsenkorrektur, Blicksteuerung und reguläre 2D-Oberfläche bleiben unverändert.
Bei einer abgelehnten größeren Display-Allokation bleibt die alte Auflösung
als sicherer Rückfall erhalten.

### 1.8.4: Feinere VR-Scrollschritte

VR-Scrolltasten bewegen Browser, Listen und Einstellungen um ungefähr 20 %
der jeweils sichtbaren Höhe. Der Browser animiert den begrenzten Schritt
ohne PageUp/PageDown-Sprünge; verschachtelte DOM-Container nutzen dieselbe
Schrittweite.

### 1.8.5: Einklappbare blockierte Seitenwechsel

Die Log-Kachel besitzt rechts eine eigene Chevron-Glasblase; „Leeren“ ist
links daneben eine schlichte Textaktion. Eingeklappt bleibt allein die Kopfzeile
mit Zähler und Aktionen sichtbar. Beim Öffnen/Schließen ändern sich Kachelhöhe
und Position der folgenden Schutzoptionen gemeinsam animiert (180 ms).
Die letzte Klappstellung bleibt innerhalb der laufenden App erhalten.

### 1.8.6: Websitespezifischer Seitenschutz

Unter den blockierten Seitenwechseln befindet sich eine zweite, gleichartig
aufklappbare Karte mit Schalter, gespeicherten HTTPS-Websites und „Entfernen“.
„Seitenschutz für diese Website aktivieren“ in der ersten Karte speichert
den aktuellen Host (inklusive www-Variante und ggf. abweichendem Port).
Die Regeln und ihr gemeinsamer Schalter bleiben lokal über App-Neustarts
erhalten. Bei aktivierter Regel erzwingt der Browser auf dieser Website
den Seitenschutz unabhängig von der normalen Tab-Einstellung. Entfernen
oder Ausschalten stellt die normale Tab-Einstellung wieder her.
Freigaben, interne Navigation und Adblocker bleiben separate Einstellungen.
Beide Karten teilen sich den verfügbaren Platz, mit scrollbaren Listen und
gemeinsam animierten Höhenwechseln.

### 1.8.7: Website-Regeln einzeln schalten

Der Aktivieren-Button befindet sich am unteren Rand der ausgeklappten
Website-Schutzkarte (B). Er fügt den aktuellen Host hinzu oder reaktiviert
einen bereits gespeicherten Host. Der gemeinsame Schalter entfällt.
Jede Website besitzt rechts ihren eigenen Schalter und „Entfernen“.
Beim Update wird der frühere gemeinsame Schalter auf die vorhandenen
Einträge übertragen; alle Einträge und individuellen Zustände bleiben
lokal gespeichert. Die Karte der blockierten Navigationen (A) behält nur
das Blockprotokoll mit Freigeben/Blocken und Freigegeben.

### 1.8.8: Mitwandernde Aufklapp-Pfeile

Beide Schutzkarten verankern den Chevron rechts an der Unterkante.
Beim Auf- und Zuklappen wandern die Pfeile mit der Kante und drehen sich
synchron um 180 Grad. Die Aktion „Leeren“ bewegt sich in Karte A mit.
Die scrollbaren Inhalte und unteren Inhaltsaktionen enden stets oberhalb
der Pfeilzeile, ohne diese zu überdecken.

### 1.8.9: Fokussierte Schutzkarten

Die Schutzkarten bilden ein Akkordeon: Wird die andere Karte geöffnet,
schließt die bisherige synchron. Die inaktive Karte ist leicht transparenter
und auf geeigneten Geräten ab Android 12 leicht unscharf. Bei zwei geschlossenen Karten entfällt dieser Effekt.
„Leeren“ und „Für diese Website aktivieren“ erscheinen erst nach dem
Öffnen weich links neben dem Pfeil und sind beim Schließen wieder unsichtbar.
Die Netzwerkprotokoll-Kachel entfällt; per langem Druck auf
„Werbe- & Trackingschutz“ bleiben Netzwerkfreigaben und Blocklisten erreichbar.

### 1.9.0: Fokus der gesamten Schutzcenter-Blase

Beim Öffnen einer Schutzkarte treten die große Glasfläche, die andere
Schutzkarte, die Schalter und der Schließen-Knopf dezent zurück.
Die Glasfläche ist separat gerendert; die offene Karte bleibt scharf
und ihre ungefähre Materialdeckkraft wird erhalten. Die Unschärfe
beträgt maximal 0,6 dp und ist somit wesentlich dezenter als zuvor.
Das Medien-/Downloadfenster behält seine bisherige Darstellung.

### 1.9.1: Transparentere Schutzcenter-Umgebung

Bei geöffneter Schutzkarte sinkt die Deckkraft der großen Glasfläche
auf 65 % ihres Ausgangswerts, die übrigen Elemente auf 80 %.
Die aktive Karte, Unschärfe und Übergänge bleiben unverändert.

### 1.9.2: Einheitliche Fokus-Transparenz

Schrift, Schalter, inaktive Karte und Schließen-Symbol verwenden dieselbe
relative Deckkraft (65 %) und dieselbe Übergangskurve wie die äußere
Glasfläche. Die fokussierte Karte und Unschärfe bleiben unverändert.

### 1.9.3: Fokus-Transparenz auf 60 %

Die große Schutzcenter-Fläche und alle inaktiven Inhalte werden einheitlich
auf 60 % ihrer ursprünglichen Deckkraft reduziert. Aktive Karte, Unschärfe
und Animationen bleiben unverändert.

### 1.9.4: Früheres Einblenden der unteren Aktionen

„Leeren“ und „Für diese Website aktivieren“ blenden bereits während
der Höhenanimation ein, sobald die mitwandernde Fußzeile genügend
Abstand zur Kopfzeile hat. Beide Aktionen erreichen ihre volle
Deckkraft noch vor dem Ende des Ausfahrens. Die Fokus-Transparenz
von 60 % bleibt unverändert.

### 1.9.5: Korrekte Startstellung und 55 % Fokus-Deckkraft

Nach einem App-Neustart sind beide Schutzkarten eingeklappt; beide Pfeile
zeigen nach unten und die unteren Aktionen sind verborgen. Beim Öffnen
erscheinen die Aktionen weiterhin während der Höhenanimation.
Die große Schutzcenter-Fläche und die inaktiven Inhalte verwenden nun
55 % ihrer Ausgangsdeckkraft; aktive Karte und Unschärfe bleiben unverändert.

### 1.9.6: Verschachtelte Tab-Karten und lokale Sitzungswiederherstellung

Die Tab-Übersicht verwendet einen etwas helleren, weich verlaufenden neutralen
Hintergrund. Jede Karte enthält oben rechts das Schließen-Symbol, darunter
den horizontalen Seitentitel und eine eigene abgerundete Vorschaukachel.

Offene HTTPS-Tabs, Reihenfolge, aktiver Tab und individuelle Schutzeinstellungen
werden lokal gespeichert und nach einem Neustart wiederhergestellt. Der aktive
Tab lädt sofort, Hintergrundtabs erst bei Auswahl. Geschlossene Tabs werden
aus der gespeicherten Sitzung entfernt. WebView-Verlauf, Seitenzustand und
Vorschaubilder bleiben flüchtig; Seiten werden beim Wiederherstellen neu geladen.

### 1.9.7: Korrigierte Tab-Übersicht

Das X zum Schließen der Übersicht behält seine Position oben rechts.
Überschrift, Tab-Zähler und Kartenraster liegen weiter unten. Der Seitentitel
und das kleine X jeder Tab-Karte liegen auf derselben Zeile. Die Tab-Karte
einschließlich Titel und Vorschau wird auf 80 % ihrer bisherigen Deckkraft
gesetzt; die Schließen-Kapsel bleibt davon unabhängig.

### 1.9.8: Kompakter Versatz der Tab-Überschrift

Die Überschrift liegt nur leicht unter dem unveränderten X oben rechts;
der Abstand zum Kartenraster ist dafür größer. Titel und kleines X der
Tab-Karte bleiben auf gleicher Höhe, die 80 % Deckkraft bleibt erhalten.

### 1.9.9: Etwas mehr Abstand oberhalb der Tab-Vorschauen

Das Kartenraster beginnt etwas tiefer, mit einem leicht größeren Abstand
zwischen Seitentitel und innerer Vorschau. Überschrift, X und
Vorschau-Seitenverhältnis bleiben unverändert.

### 1.10.0: Räumliche 2D-Leinwand und unauffälliger Blickpunkt

Vor dem Start sowie im VR-Setup stehen drei gespeicherte Leinwandformen zur
Wahl: flach, zylindrisch (horizontal gebogen), sphärisch (horizontal und
vertikal gebogen). Die Krümmung ist zwischen 20° und 110° einstellbar.
Webseiten, Browser-Oberfläche und normale Videos bleiben 2D-Inhalte.
Beide Augen und die Blicksteuerung verwenden dieselbe Geometrie; die
Brillenkorrektur bleibt unabhängig davon aktiv. Nach vier Sekunden ohne
Eingabe blendet der Blickpunkt über 220 ms aus. Erstes Tippen weckt ihn,
weiteres Tippen wählt aus; langes Halten zentriert weiterhin.
