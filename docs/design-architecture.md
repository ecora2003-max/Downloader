# Downloader – Designarchitektur 1.0

## Designsystem
- Hintergrund #10161D, Karten #1C2630, Akzent #6BE2D0, Warn-/Kandidatenfarbe #F2B66D, Text #ECF6FA, Sekundärtext #9AACB8.
- Native Android-Schrift (Roboto/Sans), eigene dünne Linien-Icons auf einem 24er-Raster, abgerundete Oberflächen ohne Glüheffekte.
- Kleinere sichtbare Bedienelemente mit klaren Inhaltsbeschreibungen; Floating-Pill mit 28 dp sichtbarer Höhe und 40 dp hoher Bedienzone. Der Pill reserviert **keinen** Platz im Browserlayout.

## Navigation
- Browser: Zurück, Vorwärts, URL-Eingabe, Lesezeichen, Anzahl offener Tabs. URL-Bestätigung über IME. Lesezeichen kurz antippen = hinzufügen/bearbeiten, lang = Übersicht; zusätzlich über das Werkzeugmenü erreichbar.
- Tab-Zähler öffnet die Vollbildübersicht mit Karten (2 Spalten auf Smartphones, 3 auf breiteren Anzeigen). Kein browserübergreifendes Persistieren von Bildschirmvorschauen; höchstens eine kleine Bitmap pro Tab im RAM. Tab-Limit: 12.
- Horizontale Wischgeste an der Adressleiste: Wechsel zum benachbarten Tab ohne Neuladen, mit seitlicher WebView-Animation. Zu kurze Wischbewegung oder Abbruch stellt die Ansicht zurück; kein Rundlauf am ersten/letzten Tab. URL-Textbearbeitung und normale Taps bleiben möglich.
- Pull-to-refresh beginnt am oberen Rand einer bereits ganz nach oben gescrollten Seite. Nur ausreichend lange, vertikal gerichtete Ziehbewegung nach unten löst Refresh aus; die Anzeige ist temporär.
- Oben rechts schwebende Werkzeugsteuerung: Ausklapp-Pfeil, Schutzsymbol und Anzahl protokollierter Navigationsversuche, Mediensymbol und Trefferanzahl. Keine durchgehende Leiste, kein Titel, keine untere Navigation. Menü 2x2: Browser, Medien, Player, Downloads; zusätzliche Lesezeichen-Schaltfläche. Einzelne Zähler sind direkte Zugänge.

## Ansichten
- Schutzcenter: unabhängige Schutzschalter (interne Navigation nur bei aktivem Seitenschutz), Anzahl ausgeblendeter Werbe-Overlays, Navigationsprotokoll mit Alle/Blockiert/Erlaubt-Filtern, Website-Freigaben und Leeren. Ein entblockter Host bleibt im Protokoll sichtbar.
- Medien: Quellentyp, Status Aktiv/Kandidat/Einbettung, Quelle und reguläres Öffnen im neuen Tab. Kein zusätzlicher Zugriff auf geschützte Medien.
- Downloads: laufende/abgeschlossene/weitere Einträge, Dateiname, Größen und Fortschritt; laufende Downloads mit bestätigtem Abbruch, abgeschlossene öffnen.
- Player: lokale Videos, Play/Pause, Zeitleiste, ±10 Sekunden, Stopp, Vollbild, externe App als Alternative.
- Lesezeichen: durchsuchbare Liste, Detailoptionen, Bearbeiten/Entfernen und neuer Tab.

## Geräte-Abnahme (noch auszuführen)
1. Start und Upgrade von 0.9.0; gespeicherte Lesezeichen, Website-Freigaben und Downloads prüfen.
2. Zwei bis drei Webseiten öffnen. Tab-Zähler prüfen, Karten auswählen, schließen, neu öffnen; Vorschau und Scrollzustand bei Wechsel prüfen.
3. Links/rechts an der Adressleiste wischen; kurze Geste, Richtungswechsel, Grenz-Tab, Abbruch und fokussiertes URL-Feld prüfen.
4. Am Seitenanfang nach unten ziehen (lang/kurz); normales Hochscrollen und Pinch-Gesten dürfen keinen Refresh auslösen.
5. Pill ein-/ausklappen, Zähler öffnen, auf alle Schalter und Filter tippen; Navigation und Ausnahmen pro Tab prüfen.
6. Medien, Downloads, Lesezeichen, lokalen Player (Seek, Fullscreen, Back) und Android-Systemnavigation prüfen. Layout in Hoch- und Querformat sowie bei großer Schrift prüfen.

## 1.1.0 – Kontextmenü
Langes Drücken auf HTTPS-Links, Bilder und verlinkte Bilder öffnet ein natives, dunkles Auswahlmenü mit zielbezogenen Aktionen. Bei verlinkten Bildern Linkziel und Bildquelle aus WebView getrennt abrufen; veraltete Antworten nach Tab-/Dokumentwechsel oder Berührung verwerfen. Öffnen, neuer Tab, Kopieren, Teilen und bestätigte Downloads verwenden die vorhandenen App-Funktionen. Geräte-Abnahme: normalen Link, Direktdatei, Bild, verlinktes Bild, Textauswahl und Abbruch testen.

## Netzwerkfilter (1.2.0)
Das Schutzcenter enthält zusätzlich einen appweiten Netzwerkschalter sowie einen eigenen Netzwerkprotokoll-Button. Jede WebView- und gemeldete Service-Worker-HTTP(S)-Anfrage trifft zunächst auf die gemeinsame thread-sichere Netzwerkregelprüfung. Treffer werden vor der Medienerkennung mit lokal erzeugter 403-Antwort beendet; das Netzwerkprotokoll erfasst nur Host, Regeltyp und Häufigkeit. Exakte Hostausnahmen und der Schalter werden lokal gespeichert, Protokolle bleiben flüchtig. Die Navigationstabelle und der kompakte Werkzeug-Pill bleiben unverändert. Die Filterung arbeitet mit statischen Hostlisten, disjunkten Werbe-/Tracking-Domainregeln und selektiven Endpunkten auf gemischt genutzten Hosts; sie ist nicht mit systemweitem Netzwerkschutz gleichzusetzen.

## Blocklisten-Updates (1.3.0)
Im Schutzcenter öffnet der kompakte Blocklisten-Eintrag eine eigene Einstellungsansicht (Zeitpunkt, Status, Anzahl, Automatik, manuell aktualisieren). Der appweite Regelzustand wird zentral im BlocklistUpdater gehalten. Ein persistierter JobScheduler-Job aktualisiert bei verfügbarer Verbindung ungefähr alle 24 Stunden; ein einmaliger Nachholjob wird bei Bedarf am App-Start geplant. Manuelle Aktualisierungen und Hintergrundjobs verwenden denselben mutexartigen AtomicBoolean-Schutz. Beide fest vorgegebenen HTTPS-Quellen werden außerhalb des UI-Threads vollständig und größenbegrenzt geladen, streng validiert und gemeinsam als AtomicFile-Snapshot persistiert. Erst nach erfolgreicher Sicherung und Kontrolle wird das gemeinsame Regelset atomar ersetzt. Fehler beeinflussen weder bestehende Regeln noch Ausnahmen. Es werden keine WebView-Cookies oder Browseradressen an die Listenanbieter übertragen.
