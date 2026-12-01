DEEP SIGNAL - test build
========================

You can't drive the probe. You can only program it.

You run planetary probes from Earth, but signals take too long to steer them live.
So you write the probe's flight software in Java, press UPLOAD & RUN, and watch the
telemetry come back. Each mission runs your code at several landing sites with
different terrain, so it has to handle whatever it finds.

Thanks for testing! See "WHAT TO TELL US" at the bottom.


1. INSTALL JAVA (once)
----------------------
You need a Java JDK, version 17 or newer. A plain Java "runtime" (JRE) is NOT enough,
because the game compiles your code while you play.

  Windows / macOS:  install "Temurin JDK 21" from  https://adoptium.net
                    (on Windows, tick "Add to PATH" and "Set JAVA_HOME" during setup)
  Linux:            Arch:          sudo pacman -S jdk-openjdk
                    Debian/Ubuntu: sudo apt install openjdk-21-jdk
                    Fedora:        sudo dnf install java-21-openjdk-devel


2. START THE GAME
-----------------
Keep this whole folder together, anywhere you like.

  Windows:  double-click  play.bat
  macOS:    double-click  play.command
            (if macOS blocks it: right-click > Open; or in Terminal run  chmod +x play.command)
  Linux:    run  ./play.sh  in a terminal from this folder

The launcher tells you if Java is missing.


3. HOW TO PLAY
--------------
- Mission Control (top tab) is where you play: code editor on the left, the planet on
  the right. Mission 1's file explains what to do. Edit it, then press UPLOAD & RUN
  (or Ctrl+Enter).
- The replay highlights the line of your code that's running. Use the playback bar to
  pause, step tick by tick, drag the timeline, or switch landing sites.
- Under the planet: Telemetry (log), Briefing (the mission), Manual (every command
  you've unlocked, double-click to insert), Loadout (what the probe carries).
- Clearing missions earns science. Spend it in the R&D Lab tab to unlock new commands
  and upgrades. Missions need certain hardware before they'll launch.
- Each mission has 3 stars: clear it, beat the tick target, beat the line-count target.
- Typing "probe." in the editor suggests commands. Ctrl+Space does too.
- Settings tab: text size, fonts, colours, window scale, sound.

Your code lives in the "player" folder as normal .java files, so you can also edit
them in VS Code / IntelliJ; the game reloads them when you switch back to its window.
"api-reference" has the documented source of everything your code can use.


4. FILES
--------
  player/       your code (one file per mission; player/lib for shared modules)
  saves/        created when you play: progress and settings.
                Delete it to start over from scratch.
  build/        created when you play: compiled files, safe to delete.


5. WHAT TO TELL US
------------------
Anything is useful. In particular:
  - Which mission you reached, and where you got stuck (and for how long).
  - Anything confusing: the instructions, the manual, error messages, the UI.
  - Missions that felt too easy or too hard; star targets that felt unfair.
  - Bugs: what you did, what happened, what you expected. A screenshot helps.
    If something crashed, the window behind play.bat / the terminal shows the error.
  - Your OS (Windows / macOS / Linux) and screen size.
  - Did you enjoy it? Would you keep playing?

Your code and the "saves" folder are useful too if a mission misbehaved.
