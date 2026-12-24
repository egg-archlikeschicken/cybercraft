# Cyberware – Fabric 1.21.11 und Paper 1.21.11

Zwei Versionen derselben Spielidee, die sich einen Core teilen:

- `core/` – Regeln ohne Minecraft-Abhängigkeit (Implantate, Kapazität, Menschlichkeit/Cyberpsychose, Fixer-Job, Speicherung). Mit `SelfTest` geprüft (23 Checks).
- `fabric-mod/` – Fabric-Mod, rein serverseitig (Fabric API nötig).
- `paper-plugin/` – Paper-Plugin mit Ripperdoc-GUI, Sneak+F-Aktivierung und NPC-Spawn-Befehl.

## Wichtig: Was das ist und was nicht

Das hochgeladene JAR (Project: Edgerunner 1.2.0) ist eine kompilierte **Forge-1.20.1**-Mod ohne Quellcode, abhängig von Palladium, KubeJS, GeckoLib und Modonomicon. Sie lässt sich nicht automatisch auf Fabric 1.21.11 umbauen. Außerdem steht sie unter „All Rights Reserved“. Deshalb ist dies eine **eigene Neuimplementierung** der Idee (Code, Werte und Namen sind neu; keine Assets, Modelle oder Klassen aus dem JAR).

**Nicht kompiliert.** In der Arbeitsumgebung waren Fabric-, Paper- und Maven-Server gesperrt. Nur der Core wurde kompiliert und getestet. Fabric- und Paper-Teil sind nur auf Syntax geprüft, nicht gegen die echten APIs. Rechne mit kleinen Anpassungen, vor allem bei Yarn-Namen in 1.21.11. Alle MC-spezifischen Zuordnungen stehen gebündelt in je einer Datei (`Fx.java`).

## Bauen (Java 21, Gradle 8.x)

    cd fabric-mod   && gradle wrapper && ./gradlew build   # build/libs/cyberware-fabric-2.0.0.jar
    cd paper-plugin && gradle wrapper && ./gradlew build   # build/libs/Cyberware-Paper-2.0.0.jar

Versionen vorher prüfen: `fabric-mod/gradle.properties` (Yarn, Loader, Fabric API, Loom → https://fabricmc.net/develop) und Paper-API in `paper-plugin/build.gradle.kts`.

## Spielinhalt

Kapazitätslimit 12, Menschlichkeit 100, Startgeld 500 Eddies. Mit allen 9 Implantaten wäre man bei 31 Kapazität – man muss wählen.

| Teil | Implantat | Kap. | Preis | Wirkung |
|---|---|---|---|---|
| Arme | Mantis-Klingen | 4 | 400 | +2 Angriffsschaden |
| Arme | Gorilla-Arme | 5 | 600 | +1 Schaden, +1 Rückstoß |
| Arme | Berserk | 4 | 500 | aktiv: Stärke II + Resistenz I (8 s), danach Hunger |
| Skelett | Titan-Knochen | 3 | 350 | +2 Herzen, +2 Rüstung |
| Skelett | Verstärkte Sehnen | 3 | 300 | +0,4 Angriffstempo |
| Skelett | Gepanzerte Knöchel | 2 | 250 | +4 Blöcke Fallhöhe, höherer Sprung |
| Gehirn | Kiroshi-Optik | 2 | 300 | Nachtsicht |
| Gehirn | Sandevistan | 5 | 800 | aktiv: Speed II + Eile II (6 s), danach Hunger |
| Gehirn | Neuro-Pumpe | 3 | 450 | +1 Herz pro Monster-Kill |

Aktive Fähigkeiten haben Abklingzeit und kosten Menschlichkeit. Fällt sie unter 60/40/20/1 gibt es zunehmend Übelkeit, Schwäche, Blindheit; bei 0 (Cyberpsychose) reagieren aktive Implantate nicht mehr. Erholung: +1 alle 2 min, oder Therapie (150 Eddies, +25).

Fixer: Job annehmen, 8 feindliche Monster töten, 120 Eddies abholen.

## Befehle

`/cyber [status|activate <id>]`, `/ripperdoc [list|buy <id>|remove <id>|therapy]`, `/fixer [accept|complete]`

- **Fabric:** NPCs sind Villager mit Namensschild „Ripperdoc“ bzw. „Fixer“. Rechtsklick zeigt Shop (Chat) bzw. nimmt Job an / schließt ihn ab. Aktivieren nur per Befehl.
- **Paper:** `/cyberware npc ripperdoc|fixer` spawnt einen unverwundbaren NPC (Admin). Ripperdoc öffnet eine GUI (Linksklick kaufen, Rechtsklick ausbauen). Sneak + F aktiviert Sandevistan/Berserk. `/cyberware give <spieler> <eddies>` für Tests.

Spielerdaten: `config/cyberware/players.properties` (Fabric) bzw. `plugins/Cyberware/players.properties` (Paper).
