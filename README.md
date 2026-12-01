# vinyl

> Control your music from Minecraft.

Vinyl is a client-side Fabric mod for Minecraft 26.3 on Linux and Windows.
It shows the current track and artist in a small HUD and adds previous,
play/pause, and next buttons to the survival and creative inventories.

<img width="282" height="145" alt="image" src="https://github.com/user-attachments/assets/ef78bbc6-114f-44af-b615-5c5416820b88" />

## Requirements

| Dependency | Version |
|---|---|
| Minecraft Java Edition | 26.3 |
| Fabric Loader | 0.19.5 or later |
| Fabric API | A release for Minecraft 26.3 |
| Java | 25 or later |
| Linux | `playerctl` on the game process's PATH and an MPRIS-compatible player on the same desktop D-Bus session |
| Windows | Windows 10 1903+ or Windows 11 with built-in Windows PowerShell |

## Installation

1. Set up a Minecraft 26.3 profile with [Fabric Loader](https://fabricmc.net/).
2. Put the 26.3 version of [Fabric API](https://modrinth.com/mod/fabric-api)
   and the Vinyl jar in that profile's `mods` folder. Use a matching
   [release](https://github.com/mschiller890/vinyl/releases) or build the jar
   from source.
3. On Linux, install `playerctl` using your distribution's package manager.
   On Debian or Ubuntu, run `sudo apt install playerctl`.
4. Launch the Fabric profile, start playback in a supported media app, and
   open your survival or creative inventory to find the playback buttons.

## Linux

Vinyl prefers a playing MPRIS session. The inventory controls target the same
player shown in the HUD.

If Vinyl can't find `playerctl` on the game's PATH, Minecraft shows a one-time
**Vinyl: playerctl missing** popup. Install `playerctl` and restart Minecraft.
If the popup persists, check that your launcher can access the executable.

If `playerctl` is installed and the HUD shows **No song playing**, start
playback and run `playerctl --list-all` to see which players are visible. A
sandboxed launcher needs access to both `playerctl` and your desktop D-Bus
session.

## Windows

Vinyl uses Global System Media Transport Controls (GSMTC) for track details
and playback commands. It falls back to Windows media keys when the host is
unavailable or the session declines a command. Track details require a media
app that publishes a Windows media session.

## Building from source

With JDK 25 installed, run the Gradle wrapper from the repository root.

- Linux — `./gradlew build`
- Windows — `.\gradlew.bat build`

Install the jar in `build/libs/` without the `-sources` suffix. The GitHub
Actions build workflow also packages artifacts on Linux and Windows.

## Screenshots

<p align="center">
  <img src="https://github.com/user-attachments/assets/ae7dafe4-54f3-41f8-8f7a-5f1b124d01d6" width="49%" alt="Screenshot 1">
  <img src="https://github.com/user-attachments/assets/d9b14bf4-166f-4fd5-9fa6-4c34f6ccd287" width="49%" alt="Screenshot 2">
</p>

## License

[CC0 1.0](./LICENSE) — public domain. Do whatever you like.
