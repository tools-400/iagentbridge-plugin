# iAgentBridge Logo

<img src="iAgentBridge.png" height="93" alt="iAgentBridge Logo">

## Farben

Blau: R:  39
      G:  52
      B: 131

Rot:  R: 178
      G:   0
      B:   0

Grün: R:  31
      G: 140
      B:   0

Grau: R: 113
      G: 111
      B: 112

## Schriftarten

Obere Zeile:  Libre Franklin ExtraBold
Untere Zeile: Zurich BT (oder Arial Bold)

Ohne Rahmen

## Größen

Die png Dateien werden aus der svg Datei erzeugt, siehe [Ablauf](#ablauf).

### Handbuch und Homepage

png Datei: iAgentBridge.png
Breite: 1200 Pixel, Höhe: entsprechend

Die Datei wird im Handbuch und im HTML verkleinert. Höhe auf der Homepage: 93 Pixel.

### Eclipse Marketplace

png Datei: iAgentBridge_Marketplace.png
Breite: 110 Pixel, Höhe: entsprechend

Der Eclipse Marketplace gibt die Maße mit 110x80 an.

## Ablauf

CorelDRAW schneidet beim Export als png ohne Rand etwa einen Pixel vom Logo ab. Deshalb
exportiert CorelDRAW nur die svg Datei. Die png Dateien erzeugt ein Konverter daraus.

1. Logo in iAgentBridge.cdr ändern und speichern.

2. Logo als iAgentBridge.svg exportieren. Wichtig ist die Einstellung
   "Text exportieren: Als Kurven". Mit "Als Text" fehlen der svg Datei die Feinabstände
   zwischen den Buchstaben. Der Konverter lehnt eine solche Datei ab.

   ![SVG-Export in CorelDRAW](CorelDraw_Export_SVG.png)

3. png Dateien erzeugen, mit Java 16 oder höher. Das Skript build-logos.ps1 liegt im
   Repository "claude-plugins" im Ordner
   plugins/tools400-maintenance/skills/project-logos/scripts und wird im Workspace
   aufgerufen:

   ```
   powershell -NoProfile -ExecutionPolicy Bypass -File <Pfad>\build-logos.ps1 -Project iAgentBridge
   ```

   Die Größen der beiden png Dateien sind im Skript festgelegt.

   Alternativ erledigt das Claude mit dem Skill "project-logos" des Plugins
   "tools400-maintenance".

4. png Dateien prüfen.

Die png Dateien nicht von Hand ändern. Das Skript überschreibt sie.

### Andere Größen

Für andere Größen den Konverter LogoConverter.java direkt aufrufen. Er liegt im selben
Ordner wie das Skript. Mehrere Größen in einem Aufruf sind möglich:

```
java <Pfad>\LogoConverter.java iAgentBridge.svg w1200=iAgentBridge.png 110x80=iAgentBridge_Marketplace.png
```

| Angabe   | Bedeutung                                      |
|----------|------------------------------------------------|
| `w1200`  | 1200 Pixel breit, Höhe entsprechend            |
| `h93`    | 93 Pixel hoch, Breite entsprechend             |
| `110x80` | so groß, wie es in 110 x 80 Pixel passt        |

Die Proportionen bleiben immer erhalten.
