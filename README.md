# Deep Signal

**You can't drive the probe. You can only program it.**

You run planetary probes from Earth. Signals take minutes to arrive, so you can't steer live. Instead you write each probe's flight software in Java, upload it, and watch the telemetry come back. Every mission runs your program at several landing sites with different terrain, so your code has to cope with whatever it finds.

Somewhere out there, something is broadcasting. Follow the signal from Mars to the ice of Europa.

## Requirements

A JDK, version 17 or newer (the game compiles your code while it runs):

```bash
sudo pacman -S jdk-openjdk        # Arch
sudo apt install openjdk-21-jdk   # Debian/Ubuntu
```

## Playing

```bash
./play.sh
```

| Area | What's there |
|---|---|
| **Left** | Missions with stars and anomaly pips. **Briefing**, the **Manual** (every API call; double-click one to insert it into your code), and your **Loadout**. |
| **Middle** | The code editor: syntax colouring, autocomplete (`probe.`, `Direction.`, `Tile.`, or Ctrl+Space), Ctrl+/ to comment lines, error markers. Tabs switch between the mission file and your library modules. |
| **Right** | The planet. **UPLOAD & RUN** (Ctrl+Enter) runs your code at every site and replays the telemetry; **the line that's running is highlighted** in the editor. Switch sites, step one tick at a time, drag the timeline, change the speed. |
| **Top** | Science, the **R&D Lab**, and a sound toggle. |

The files in `player/` are plain `.java` files, so you can also edit them in VS Code or IntelliJ. The game reloads them when you switch back to its window.

## Progression

### Science and the R&D Lab
Your probe starts with nothing but wheels. Everything else is researched in the R&D Lab and paid for with science:

| Source | Science |
|---|---|
| First clear | 20 to 300, by mission |
| Stars: SPEED (average ticks at or under the target) and ELEGANCE (lines of code at or under the target) | a quarter of the clear reward, each, once |
| New personal bests (ticks, energy, lines) | in proportion to how much you improved |
| Anomalies `%`: one hides at every landing site, invisible until your probe senses it. `drill()` it before the mission ends. | 15–65 each |

**Hardware** (marked API) unlocks new `probe.` calls. **Upgrades** change the physics: battery cells, drill motors, all-terrain tyres, solar efficiency, insulation, scanner range, antenna amplifier, coprocessor.

### Stars
Each mission has three: **clear**, **speed** and **elegance**. Europa won't open until you've earned 12 stars on Mars, so the optional ones matter.

### Payload
Each mission has a mass budget. Required hardware always flies; whatever else you own competes for the remaining kilograms. Pick it in the **Loadout** tab. Gear you leave behind can't be called: `probe.scan()` without a scanner throws an error.

### Code library
Research the SOFTWARE LIBRARY and every `.java` file in `player/lib/` is compiled with every mission, so you can write a `Navigator` once and use it everywhere (`player/lib/Moves.java` is an example). Use the **+ module** tab to create one. Library code counts toward a mission's line score only if that mission uses it.

## Missions

| # | Mission | Where | What it teaches | Hardware to research |
|---|---|---|---|---|
| 1 | First Light | Mars | Loops | — |
| 2 | Sample Run | Mars | Reading data instead of hard-coding, helper methods | NAV COMPUTER, CORE DRILL |
| 3 | Ridge Line | Mars | Return values: what to do when `move()` fails | — |
| 4 | Labyrinth | Mars | 2D arrays, breadth-first search on a known map | ORBITAL MAP |
| 5 | Boulder Field | Mars | Search on an *unknown* map: remember, re-plan | LIDAR |
| 6 | Crater Country | Mars | Fatal hazards, weighted costs, an energy budget | POWER MONITOR |
| 7 | Long Night | Mars | Resource management, day/night, random storms | SOLAR SENSOR |
| 8 | Signal Delay | Mars | Delayed messages, events, time windows, a changing world | WIDE SCANNER, COMMS ANTENNA, UPLINK RECEIVER |
| 9 | Thin Ice | Europa | Simulation: predict slides, search over outcomes | — |
| 10 | Geyser Field | Europa | Timing and cycles: wait for a safe window | THERMAL CAMERA |
| 11 | The Deep Signal | Europa | Geometry: trilaterate a hidden source | SIGNAL TRACKER |

## Rules

| Action | Time | Energy |
|---|---|---|
| `move` | 1 tick | 1 |
| `move` onto sand | 2 ticks | 3 |
| `move` onto ice: slide until the next tile isn't ice | 1 tick per tile | 1 |
| `move` into a rock / map edge (returns `false`) | 1 tick | 0.5 |
| `move` into a crater or crack | mission over | |
| `drill` | 3 ticks | 4 |
| `scan` | 1 tick | 2 |
| `transmit` (fails outside a comm window: 1 tick, 0.5) | 2 ticks | 3 |
| `idle` | 1 tick | 0 |
| Sensor reads: `look`, `position`, `energy`, `orbitalMap`, `signal`... | free | free |

Sensor reads are free, but the CPU can only do 100 of them per tick (400 with the coprocessor). Go over that and a tick passes. Upgrades change several of these numbers.

A mission fails when the battery hits 0, the clock runs out, the probe falls into a hole, it's on a geyser when it erupts, your code throws an exception, or `run()` returns early.

The full API, with documentation, is in [src/deepsignal/api/Probe.java](src/deepsignal/api/Probe.java).

## Terminal mode

The game also runs in a terminal, with an ASCII replay:

```bash
./play.sh list            # missions, stars, anomalies, science
./play.sh 3               # run mission 3 (player/RidgeLine.java)
./play.sh 3 --seed 2      # only landing site #2
./play.sh lab             # the R&D tree;  ./play.sh buy nav
./play.sh loadout 7       # payload;  ./play.sh fit 7 tyres / unfit 7 tyres
./play.sh story           # replay the transmissions you've received
./play.sh help            # everything else
```

## Project layout

```
play.sh                  launcher (builds the game, then opens the window)
player/<Mission>.java    YOUR code, one file per mission
player/lib/              YOUR shared modules (needs the SOFTWARE LIBRARY)
src/deepsignal/api/      what your code can use: Probe, Pos, Direction, Tile, Scan, Message
src/deepsignal/engine/   simulation, missions, economy, research, terminal replay, runtime compiler
src/deepsignal/gui/      the game window (Swing): editor, world view, R&D Lab, sound
saves/                   your progress
starter/                 clean copies of the mission files (used by make-dist.sh)
```

Run any `.java` file against a mission without touching your progress: `./play.sh 4 --program path/to/MyLabyrinth.java`.

## Sending a test build

```bash
./make-dist.sh
```

This creates `distribute/DeepSignal/` and a zip of it to send to a tester: `DeepSignal.jar`, double-click launchers for Windows (`play.bat`), macOS (`play.command`) and Linux (`play.sh`), fresh starter mission files from `starter/`, the API source, and a tester README with setup steps and what feedback to send. It never includes your saves or your own code (`player/` is replaced by the clean `starter/` files). Testers need a JDK 17+.

## Adding missions

Missions are data in [src/deepsignal/engine/Levels.java](src/deepsignal/engine/Levels.java): map size and generator (random, walls, maze, ice, geysers), terrain mix, energy, required hardware, payload, star targets, story text, environment toggles (solar, storms, comm windows, uplinks, rockslides) and objective.

## License

Deep Signal is **source-available** under the [PolyForm Noncommercial License 1.0.0](LICENSE.md): you're welcome to play it, read it, learn from it, modify it and share it for any noncommercial purpose. Commercial use (selling it, or using it in a paid product or service) is not permitted without separate permission from the author.

