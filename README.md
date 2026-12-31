# Wavefold

**An open-source music player for Telegram and local files.** Build a library from audio you send to a personal Telegram bot or import from your device. Wavefold runs on Android, macOS, Windows, and Linux.

[Download the latest release](https://github.com/AminTabesh/Wavefold/releases/latest) · [User and build guide](docs/guide.md) · [MIT License](LICENSE)

![Wavefold desktop library and Now Playing with the built-in demos](docs/images/wavefold-desktop.png)

## Features

- **Telegram and local libraries.** Pair a dedicated bot, import local audio, or link a local copy of tracks above the Telegram Bot API download limit.
- **Channel sync.** Collect forwarded songs live, hourly, every six hours or daily. Choose a channel to automatically post new local imports and songs sent privately to your bot.
- **Move your library.** Transfer downloads, local audio, artwork, playlists and preferences between desktop and Android with a single `.wavefold` file. Imports merge into your existing library.
- **Playback that follows your library.** The Library card shows the current cover and gives you play and pause controls. On Android, swipe the bottom player left for the next song or right for the previous one.
- **Personalize your collection.** Set track covers, organize playlists and favorites, and save tracks for offline listening. Liquid Glass is enabled by default and can be turned off in Appearance settings.
- **Listen your way.** Use synced lyrics, a waveform seek bar, Android media controls and widgets, or the desktop mini-player and Dynamic Island.

## Download

Get the installers and SHA-256 checksums from [GitHub Releases](https://github.com/AminTabesh/Wavefold/releases/latest).

| Platform | Package |
| --- | --- |
| Android 8+ | Signed APK. Upgrading from an old development APK requires a fresh installation because the signing key changed. |
| macOS, Apple Silicon | DMG. Drag Wavefold into Applications. The app is ad hoc signed and has no Apple notarization. |
| Windows, x64 | Setup EXE or portable ZIP. Extract the entire ZIP before launching Wavefold. |
| Linux, x64 | AppImage or DEB. Make the AppImage executable, or install the DEB with `sudo apt install ./Wavefold-linux-amd64.deb`. |

Open **Sources → Getting started** for the in-app setup and player guide. You can also [follow the Telegram bot setup online](docs/guide.md#connect-a-personal-bot) or try the built-in demos in Library. Linux bot setup requires a supported desktop keyring. Dynamic Island placement depends on the Linux desktop compositor.

## Build from source

The Android app uses Kotlin and Jetpack Compose. The desktop app uses Electron and shares the Wavefold library and player concepts across macOS, Windows, and Linux.

| Platform | Build |
| --- | --- |
| Android | With JDK 17 and Android SDK 36, run `./gradlew :app:assembleDebug`. |
| Desktop | With Node.js 24, run `npm ci` and `npm start` from `desktop/`. |

See the [build guide](docs/guide.md#build-from-source) for packaging and tests. Report reproducible bugs and suggest improvements in [GitHub Issues](https://github.com/AminTabesh/Wavefold/issues).

## License

Wavefold is released under the [MIT License](LICENSE). The bundled Noto Sans Arabic font is distributed under the [SIL Open Font License](app/src/main/assets/licenses/NotoSansArabic.txt).
