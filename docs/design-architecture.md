# Browsa – Designarchitektur

## Designsystem
- Hintergrund #10161D, Karten #1C2630, Akzent #6BE2D0, Warn-/Kandidatenfarbe #F2B66D, Text #ECF6FA, Sekundärtext #9AACB8.
- Native Android-Schrift (Roboto/Sans), eigene dünne Linien-Icons auf einem 24er-Raster, abgerundete Oberflächen ohne Glüheffekte.
- Kleinere sichtbare Bedienelemente mit klaren Inhaltsbeschreibungen; Floating-Pill mit 28 dp sichtbarer Höhe und 40 dp hoher Bedienzone. Der Pill reserviert **keinen** Platz im Browserlayout.

## Navigation
- Browser: drei schwebende Kapseln (Zurück/Vorwärts, URL, Tabs/Werkzeuge). URL-Bestätigung über IME. Die Browserleiste folgt nur bei fokussierter URL den animierten Tastatur-Insets; sonst bleibt sie unten und ist von der Tastatur verdeckt. Lesezeichen im Werkzeugmenü öffnen die gemeinsame Glasblase mit Suche, Liste sowie Speichern/Bearbeiten der aktuellen Seite.
- Tab-Zähler öffnet die Vollbildübersicht mit Karten (2 Spalten auf Smartphones, 3 auf breiteren Anzeigen). Kein browserübergreifendes Persistieren von Bildschirmvorschauen; höchstens eine kleine Bitmap pro Tab im RAM. Tab-Limit: 12.
- Horizontale Wischgeste an der Adressleiste: Wechsel zum benachbarten Tab ohne Neuladen, mit seitlicher WebView-Animation. Zu kurze Wischbewegung oder Abbruch stellt die Ansicht zurück; kein Rundlauf am ersten/letzten Tab. URL-Textbearbeitung und normale Taps bleiben möglich.
- Pull-to-refresh beginnt am oberen Rand einer bereits ganz nach oben gescrollten Seite. Nur ausreichend lange, vertikal gerichtete Ziehbewegung nach unten löst Refresh aus; die Anzeige ist temporär.
- Oben neben der Kamera: Schutzsymbol und Mediensymbol mit Zählern. Das Mediensymbol öffnet eine Glasblase mit nach oben zeigendem Pfeil, X und einem gemeinsamen Downloads/Medien-Umschalter. Die Browserseite bleibt dahinter. Das Drei-Punkte-Menü unten enthält nur VR und Lesezeichen. Beide öffnen eine große Glasblase mit nach unten gerichtetem Pfeil zum jeweiligen Symbol; die Werkzeugblase bleibt geöffnet und tritt ebenso wie die Browserleiste dezent zurück. Die VR-Einrichtung nutzt denselben Profil-/Kalibrierungscontroller wie der Player. Langes Drücken des linken Notch-Symbols schaltet den Seitenschutz um. Beide Notch-Blasen verwenden dieselbe Glasform mit dezent transparenter Tönung (Alpha 218/255); Browserinhalt und inaktive Bedienelemente werden weich transparenter. Keine separate Medien-/Download-Bereichsnavigation oder Bereichswischgeste.

## Ansichten
- Schutzcenter: zuerst eine größenadaptive, per Chevron ein-/ausklappbare, separat scrollbare Liste tatsächlich blockierter Seitenwechsel mit Freigeben/Blocken und einer darüber öffnenden Freigabeliste, dann Netzwerkprotokoll, anschließend Seitenschutz, interne Seitenwechsel blockieren (nur bei aktivem Seitenschutz), Adblocker zum Ausblenden und Werbe-/Trackingschutz. Neueste blockierte Links zuerst, Website-Freigaben und Leeren als Textaktion links vom Chevron. Die eingeklappte Kachel enthält nur die Kopfzeile; die folgenden Optionen bewegen sich mit ihrer animierten Höhe; historische Blockierungen bleiben auch nach einer Freigabe sichtbar. Die Freigabeliste liegt als eigene Glasblase über dem weich ausgeblendeten und (ab Android 12) unscharfen Schutzcenter. Blocklisten-Wartung per langem Drücken auf Netzwerkprotokoll.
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

## 1.4.0 – Liquid Flow (reine 2D-Android-Oberfläche)

Die 1.0-Layoutfarben werden durch ein eigenes leichtes Glassystem ersetzt; die Sicherheitslogik bleibt unverändert.

### Material und Layout
- Systemabhängig hell (#E8F1FB, Text #132B43, Akzent #155BB5) oder dunkel (#101B2A, Text #EDF6FF, Akzent #8BC5FF).
- GlassDrawable: abgerundete Form, fein schimmernde Kante, transparente Tönung und lokale GPU-Highlights. AGSL nur für wenige zentrale UI-Flächen auf API 33+, Canvas-Verläufe als Rückfall bis API 26; keine echte WebView-Hintergrundbrechung.
- Die URL-Leiste ist eine einzelne unten schwebende Kapsel mit Abstand zum Rand. Sie beansprucht einen schmalen eigenen Bereich, damit keine Webseitelemente dauerhaft verdeckt werden. Seitenschutz- und Medienzähler schweben kompakt oben rechts; das kleine Werkzeug-Symbol öffnet ein eigenständiges scrollbares Glasmenü nach oben.
- Webseiten-Farbhints sind unvertrauenswürdig. Nur Hex-RGB oder rgb(r,g,b) werden akzeptiert; höchstens 14 % der neutralen Glastönung werden durch den Hint ersetzt. Sicherheitssymbole und Textfarben bleiben unverändert. Asynchrone Hints eines anderen Tabs/Dokuments werden verworfen.
- Tabübersicht mit ausgewählter Glaskarte und unterer Neuer-Tab-Aktion. Downloads und Medien haben dieselbe Segmentnavigation; lokale Vorschaubilder werden begrenzt und asynchron geladen. Keine externen Vorschaubild-Anfragen.
- Schnellschalter für Seitenschutz und Netzwerkfilter ändern exakt die bestehenden App-Zustände. Das ausführliche Schutzcenter bleibt vollständig erreichbar. Native Sicherheitsbestätigungen bleiben lesbar und funktionsgleich.
- Keine VR-Funktion oder VR-Schaltfläche in dieser Version.

### Geräteabnahme
1. Helles/dunkles Systemdesign; Android 8–12 mit Fallback sowie Android 13+ mit AGSL. Contrast, Vergrößerung, kleine Displays, Querformat.
2. URL-Eingabe mit Tastatur, Zurück/Vorwärts, Wischwechsel, Pull-to-refresh, Tab-Vorschau und Tab-Anlegen/Schließen. Webseite am unteren Rand muss bedienbar bleiben.
3. Werkzeuge öffnen/schließen und schnelle Schutzschalter mit Schutzcenter vergleichen. Prüfen, dass Seitenwechsel und Aktualisierungen die Schutzlogik nicht verändern.
4. Medien und Downloads, Vorschau für lokale Dateien, Anzeige unbekannter/fehlender Vorschaubilder, bestätigter Abbruch, Player und Vollbild.
5. Bildrate, thermische Last und Systemanimationen. Bei deaktivierten Animationen kein Menü-Fade/Scale.

## 1.4.2 – Präzisierung nach Geräte-Screenshots
- Das helle Referenzdesign ist der feste UI-Stil (#C4DBF3, #E6F1FF, #10263C, #1966C9); Dark Mode der Webseiten wird davon getrennt.
- Das Fenster zeichnet Edge-to-edge. Statusleisten-Hintergrund stammt aus der aktuellen Seite bzw. der Eisglas-Fläche; Status-/Navigationsfarben sind transparent und Symbolkontrast wird aus dem geparsten Seitenhintergrund bestimmt. Displayaussparungen und IME bleiben bei den bedienbaren Elementen berücksichtigt.
- Der Browserinhalt füllt den Bildschirm hinter der frei positionierten Adresskapsel. Ein reversibler Kompaktmodus macht überdeckte Links zugänglich; Werkzeugmenü und Browserleiste reservieren keinen starren Balken. Interne Listen behalten sichere Inhaltsabstände.
- Alle eigenen UI-Flächen nutzen einen abgestuften Eisglas-Hintergrund und helle, feine Lichtkanten. Für Browserkapsel/Menü werden nach einer Ruhezeit maximal 60×46 Pixel große Ausschnitte der jeweils aktuellen WebView im RAM gehalten. Bei Tab-/Seitenwechsel, Scrollen/Pause und Videovollbild werden die Ausschnitte verworfen. Keine Übertragung, Speicherung oder kontinuierliche Aufzeichnung; keine physikalische Brechung. Statischer Shader ist jederzeit der Rückfall.
- Tab-Übersicht: kleine Zählerkapsel, Karten mit oberem Seitenausschnitt ohne erfundene Vorschauen, markierter aktiver Tab, freistehende runde Plusaktion.
- HTML- und lokale Video-Vollbilder nutzen die gemeinsame immersive Systemleistensteuerung; Android kann die Systemleisten weiterhin kurz per Randgeste zeigen. Originalseitenverhältnis wird nicht geändert.
- Abnahme: Pixel mit Gestennavigation im Hell-/Dunkelmodus, Drei-Tasten-Navigation, Tastatur öffnen/schließen, Querformat/Displayaussparung, Scrollen bis zum Fußbereich mit reduzierter Kapsel, Tabansicht, Rückkehr aus beiden Vollbildarten; Shader-Fallback auf Android 8–12 prüfen.

## 1.4.3 – Neutral Glass
Das Referenzmaterial sind getönte, transparente Android-Glasflächen mit zurückhaltenden Reflexen, keine Kopie einer fremden App. Der native Hell-/Dunkelmodus bestimmt die neutralen Hintergründe (#F4F4F6 / #141416), Schriftfarben und Dialoge. Der Materialshader reduziert Reflexe und Randhelligkeit; tönende Webseitenfarbhints bleiben auf 14 % beschränkt. Bei gegenüberliegender Seitenhelligkeit wird die Tönung zur Lesbarkeit verstärkt; winzige flüchtige Backdrop-Ausschnitte werden nur schwach eingemischt. Oberfläche und Sicherheitslogik bleiben getrennt.
Die Tabübersicht verwendet abgerundete, formatbewahrende Vorschauen ohne separate Rahmenfläche, Titelzeile, URL/Host oder Favicon. Das X liegt als weißes Symbol im runden, dunkel getönten Glasknopf oben rechts und hat 44 dp Touchfläche bei 32 dp sichtbarem Durchmesser. Screenreader behalten den Seitentitel als Inhaltsbeschreibung. Der aktive Tab ist an der dünnen Akzentkontur erkennbar.
Abnahme: Systemhelligkeit beim Appstart, Tab schließen (nicht auswählen), neue/geladene Vorschauen, Querformat und verschiedene Hintergründe hinter den Kapseln. Gerätescreenshots sind für die abschließende optische Prüfung erforderlich.
Die Adresskapsel erhält eine einheitliche schwebende Fläche; der URL-Editor hebt sich nur bei Fokus ab. Ein eigenes Tab-Liniensymbol ersetzt den nummerierten Button, die Anzahl bleibt im zugänglichen Buttonnamen erhalten.

## 1.5.0 – VR-Leinwand
- **VR-Session**: MainActivity bleibt die einzige Browserinstanz. Die existierende native appRoot-Ansicht wird in eine private, nicht spiegelnde Presentation mit geräteabhängiger Auflösung (1440×900 bis 2560×1600 px, 16:10) verschoben. Die Auflösung orientiert sich an ca. 800 dp logischer Breite und am GPU-Texturlimit; Browser und Dock erhalten mehr Layoutfläche ohne Änderungen an Leinwandgröße und Optik. Bei fehlgeschlagener größerer Display-Allokation gilt die bisherige Auflösung als Rückfall. SurfaceTexture/OES rendert diese Fensterkomposition ohne kontinuierliche CPU-Screenshots in zwei OpenGL-ES-2.0-Ansichten. Der physische Bildschirm ist ausschließlich die Stereodarstellung mit dezenter räumlicher Orientierung. Native Sicherheits- und Systemdialoge bleiben 2D. Beim Verlassen der Session wird die originale Oberfläche wieder eingehängt.
- **Tracking**: Game-Rotation-Vector, ersatzweise Rotation-Vector. Displayrotation remappen, Referenzmatrix beim Start/Reset, relative Pose (3DoF) und inverses Kamerasystem für jedes Auge. Ein zentraler Blickstrahl schneidet die flache Leinwand; normierte Koordinaten auf die virtuelle native Ansicht abbilden. Der gleiche mathematische Punkt wird in beide Augen gezeichnet. Keine Aktionen außerhalb der Leinwand, keine nicht autorisierten Down-/Upload-Aktionen.
- **Input**: Touchscreen-Tipp, Bluetooth-Controller-A/DPAD/Enter/Space und Lautstärke+ als Trigger; langes Halten zentriert ohne Klick. Scrollen per Dock mit begrenzten normalen Touch-Gesten, optionales einmaliges Blickhalten mit Jitter-Toleranz. QWERTZ-Adress-Keyboard ruft die bestehende HTTPS-Navigation auf; Webseitenformulare benutzen normale InputConnection/KeyEvents (geräte-/seitenabhängig).
- **Einrichtung**: Breite 1,4–4,8 m, Distanz 1,5–5,0 m, Höhe/Seite ±1,2 m, IPD 50–78 mm, Sichtfeld 62–92°, radiale Korrektur ±0,22; Default-Korrektur null für unverformte Leinwand. Die Einstellungen beziehen sich auf Modellkoordinaten, nicht gemessene physische Entfernungen. Es gibt kein kalibriertes optisches Brillenprofil. Reset der Pose und Standardparameter sind getrennt.
- **Video**: dieselbe native VideoView bzw. WebView-CustomView; aspect-fit/Website-eigene Fullscreen-Darstellung statt 180/360°-Mapping. Die Leinwand bleibt planar; mit optionaler Linsenkorrektur wird nur die optische Ausgabe korrigiert. Lokale Dateien werden per Android-Document-Picker mit selektiver URI-Berechtigung geöffnet. Protected/DRM-Video kann auf privatem nicht-sicherem Display schwarz bleiben.
- **Lebenszyklus & Abnahme**: kein neuer Netzwerkzugriff, keine Spiegelung anderer Windows/Apps, keine Geräteüberwachung, kein MediaProjection. Sensor/virtuelle Anzeige/SurfaceTexture beim Exit oder App-Pause freigeben; Startup-Timeout und Fehler zurück in 2D. Geräteabnahme: Querformat mit Rotation 90/270, Brillen-Trigger/Volume+, Blick und Kopfreset, 2D-Rückkehr bei Dialog/Back/Home, mehrere Tabs, Tastatur/Scroll/Setup, Downloads und lokale MP4, HTTPS-HTML5-Video, Bildseitenverhältnis, Performance und thermische Last. Bei fehlendem Frame darf die Session nicht hängen bleiben.

**Interne Formular-/Linknavigation:** Bei erlaubten internen Wechseln wird eine per Nutzeraktion angeforderte neue Fenster-URL desselben HTTPS-Hosts in den bestehenden Tab übernommen; die unsichtbare Probe lädt keine Inhalte. Andere Pop-ups und externe Navigation bleiben blockiert, sofern keine ausdrückliche Freigabe besteht. Verspätete Zielmeldungen dürfen keinen inzwischen gewechselten Tab/Seitenzustand überschreiben.

VR-Scrollen: einheitlich 20 % der Ziel-Viewport-Höhe pro Befehl, im Browser mit 180 ms Animation ohne seitenweise Sprünge; DOM-Fallback und native Listen/Dialoge verwenden dieselbe Schrittweite.

## 1.8.6 – Websitespezifischer Seitenschutz
Die zweite Disclosure-Karte nutzt denselben neutralen Glasstil wie das
Blockprotokoll. Ein dauerhaft lokal gespeicherter, abschaltbarer Host-Regelsatz
ergänzt die normale Tab-Einstellung im NavigationGuard per ODER-Verknüpfung.
Regeln gelten auch bei ausdrücklich gewollter Adress-/History-Navigation und
werden bei akzeptierten Dokumentwechseln neu ausgewertet. Aktive Regeln
lassen sich im Schutzcenter entfernen oder mit dem gemeinsamen Schalter
pausieren; vorhandene Freigaben und weitere Schutzebenen werden nicht verändert.
Beide Listen bleiben auch in VR/Querformat scrollbar; ein gemeinsamer
180-ms-Animator interpoliert beide Kartenhöhen und die Höhe des Scroll-Inhalts.

## 1.8.7 – Einzelne Website-Regeln
Gespeicherte Hosts und aktive Hosts werden getrennt persistiert. Der
bisherige gemeinsame Schalter dient nur zur Migration bestehender Einträge.
Die Aktivierungsaktion ist innerhalb der geöffneten Website-Karte und
reaktiviert bestehende Einträge ohne Duplikate. Jede Zeile besitzt rechts
einen eigenen Schalter; Deaktivierung lässt den Host gespeichert und
stellt für ihn das normale Tab-Verhalten wieder her. Die Höhenberechnung
berücksichtigt die Aktivierungsaktion jetzt ausschließlich in Karte B.

## 1.8.8 – Disclosure mit mitwandernden Aktionen
ProtectionFoldCard misst die Kopfzeile und untere Aktionszeile getrennt.
Im eingeklappten Zustand liegen sie nebeneinander; die erweiterte Inhaltszone
wird ausschließlich zwischen Kopfzeile und unterer Aktionszeile gemessen.
Die Pfeilrotation verwendet den gleichen 180-ms-Animator wie die Kartenhöhe,
einschließlich unterbrochener und umgekehrter Animationen. Nur das Pfeilsymbol
rotiert, nicht seine Glasfläche. Die Website-Regeln bleiben unverändert.

## 1.8.9 – Schutzcenter-Akkordeon
Ein Disclosure-Ziel (A, B oder keines) verhindert zwei gleichzeitig offene
Karten. Kartenhöhen, Chevron-Winkel, Inhaltsblende und dezenter Fokus
werden mit demselben Animator interpoliert. Erst nach dem Höhenübergang
werden die unteren Zusatzaktionen eingeblendet. Der Titel reserviert in
beiden Zuständen nur die Chevron-Breite; Inhalte enden oberhalb der Fußzeile.
RenderEffect wird auf die inaktive Karte beschränkt, mit Transparenz als
Fallback. Netzwerkprotokoll und Blocklisten-Einstellungen bleiben über die
Langdruck-Aktion des Werbe-/Trackingschalters erreichbar, ohne eigene Kachel.

## 1.9.0 – Gesamte Schutzcenter-Fläche im Hintergrund
Die Notch-Blase besteht aus einer separaten GlassDrawable-Fläche und
einer darüberliegenden Inhaltsgruppe im gemeinsamen bewegten Frame.
Die Focus-Animation verändert nur die äußere Glasfläche, inaktive
Schutzkarte, Schutzschalter und Schließen-Aktion. Die aktive Karte bleibt
ungefiltert; ihre Materialdeckkraft kompensiert näherungsweise die
reduzierte Deckkraft der äußeren Fläche. Beim A/B-Wechsel bleibt
die Summe der Fokusfortschritte konstant, sodass die große Fläche
nicht pulsiert. Alle Effekte werden beim Schließen oder beim Wechsel
zum Medienfenster zurückgesetzt.
