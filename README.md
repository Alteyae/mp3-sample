# Aurora — MP3 Player

A small cross-platform desktop music player written in Java (Swing). It plays
local `.mp3` files, shows a playlist of every song in the `songs/` folder, and
animates a bar visualizer while music plays. Runs the same on **macOS** and
**Windows**.

## Features

- Dark "Aurora" themed UI with a gradient background and pill buttons
- **Playlist** — auto-loads every `.mp3` in `songs/`; click to select,
  double-click to play
- **Prev / Next** buttons (wrap around the list)
- **Auto-advance** — when a song finishes, the next one starts automatically
- **Animated visualizer** with glowing bars and a reflection
- **Open** button to add any other `.mp3` from your computer to the playlist

## Folder layout

```
mp3-sample/
├── README.md              this file
├── run.sh                 launcher for macOS / Linux
├── run.bat                launcher for Windows
├── src/
│   └── Mp3Player.java      the source code
├── lib/
│   └── jlayer-1.0.1.jar    MP3 decoder library (JLayer)
├── songs/                  put your .mp3 files here
│   ├── GEHLEE - Closer.mp3
│   ├── Mariah Deborah - Na Para Bang.mp3
│   └── Phoebe Bridgers - Waiting Room.mp3
└── build/                  compiled .class files (created automatically)
```

## Requirements

- A **Java Development Kit (JDK) 8 or newer** (it needs `javac` to compile and
  `java` to run). Any distribution works — Temurin, Oracle, or OpenJDK.
- Check it's installed by opening a terminal / command prompt and running:

  ```
  java -version
  javac -version
  ```

  If those print a version, you're set. If not, install a JDK first
  (e.g. `brew install openjdk` on macOS, or download Temurin from adoptium.net
  on Windows, and make sure it's on your PATH).

## Setting up on Windows (fresh machine / fork)

If you cloned or copied this project onto a Windows PC, here's the full setup:

1. **Install a JDK.** You need both `java` and `javac` (the compiler), not just
   the Java runtime.
   - Download **Eclipse Temurin (OpenJDK)** from <https://adoptium.net> — choose
     the **Windows x64 `.msi`** installer (JDK 17 or any version 8+).
   - During installation, tick **"Set JAVA_HOME variable"** and
     **"Add to PATH"**. (This is the step people most often miss.)
2. **Verify it** in a new Command Prompt:
   ```
   java -version
   javac -version
   ```
   Both must print a version. If `javac` is "not recognized", the PATH wasn't
   set — reopen the terminal, or re-run the installer with that option ticked.
3. **Nothing else to download.** The MP3 library (`lib\jlayer-1.0.1.jar`) ships
   with the project.
4. **Don't rely on a copied `build\` folder.** Those are compiled files from
   another machine; `run.bat` recompiles fresh, so it's fine if `build\` is
   missing or you delete it.
5. If you downloaded the project as a **.zip**, Windows may block the files. If
   `run.bat` won't start, right-click it → **Properties** → check **Unblock** →
   **OK**.

> Tip: if double-clicking `run.bat` flashes a window that closes instantly,
> run it from an already-open Command Prompt instead so you can read the error.

## How to run

### macOS / Linux

1. Open **Terminal** and go to the project folder:

   ```bash
   cd path/to/mp3-sample
   ```

2. Run the launcher:

   ```bash
   ./run.sh
   ```

   (If you get "permission denied", run `chmod +x run.sh` once, then try again.)

The script compiles the source into `build/` and opens the player window.

### Windows

1. Open **Command Prompt** (or PowerShell) and go to the project folder:

   ```
   cd path\to\mp3-sample
   ```

2. Run the launcher:

   ```
   run.bat
   ```

   Or just **double-click `run.bat`** in File Explorer.

The script compiles the source into `build\` and opens the player window.

## How to play music

1. When the window opens, the playlist on the right shows every song in
   `songs/`. "Waiting Room" is selected by default.
2. **Double-click** a track to play it — or select it and press **▶ Play**.
3. Use **⏮ / ⏭** to jump between tracks, and **■ Stop** to stop.
4. When a song ends on its own, the next one starts automatically.
5. Press **📁 Open** to add any other `.mp3` from your computer.

To add your own music, just drop `.mp3` files into the `songs/` folder and
restart the app — they'll appear in the playlist.

## Running the code manually (without the scripts)

If you'd rather compile and run by hand, from the project root:

**macOS / Linux** (classpath separator is `:`)

```bash
javac -cp "lib/jlayer-1.0.1.jar" -d build src/Mp3Player.java
java  -cp "build:lib/jlayer-1.0.1.jar" Mp3Player
```

**Windows** (classpath separator is `;`)

```bat
javac -cp "lib\jlayer-1.0.1.jar" -d build src\Mp3Player.java
java  -cp "build;lib\jlayer-1.0.1.jar" Mp3Player
```

> The **only** difference between the two platforms is that `:` becomes `;` in
> the classpath. The Java code itself is identical.

## Notes & limitations

- The visualizer bars are **animated, not driven by the real audio signal** —
  JLayer doesn't expose live audio samples, so the bars react to play/stop
  state rather than actual frequencies.
- Only `.mp3` files are supported (that's what the JLayer library decodes).
- The sample songs included here are for personal/testing use.

## Credits

- Playback uses [JLayer](http://www.javazoom.net/javalayer/javalayer.html)
  (`javazoom.jl`), a pure-Java MP3 decoder.
