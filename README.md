# Wavefold

Wavefold is an open-source Telegram and local music player for Android 8+, macOS, Windows and Linux.

## Try it

Download Wavefold from [GitHub Releases](https://github.com/AminTabesh/Wavefold/releases/latest).

| Platform | Download |
| --- | --- |
| Android 8+ | Open the signed APK on your device. If you installed an earlier debug build, back up anything you need before uninstalling it. Android requires a fresh installation when the signing key changes. |
| macOS (Apple Silicon) | Open the DMG and drag Wavefold to Applications. The build is ad hoc signed and is not notarized. |
| Windows (x64) | Run the installer or extract the full ZIP and open Wavefold.exe. |
| Linux (x64) | Install the DEB with `sudo apt install ./Wavefold-linux-x64.deb`, or make the AppImage executable with `chmod +x Wavefold-linux-x64.AppImage` and launch it. |

The Android release uses the hosted Telegram Bot API. The optional TDLib account client is available through the connected build instructions below. Start with the generated ambient demos or use **Sources → Import audio**. Import remembers access to the original files. Removing a song from Wavefold leaves the original intact.

On Linux, unlock a supported desktop keyring (such as GNOME Keyring or KWallet) before connecting a bot. Wi-Fi-only downloads use `ip` from iproute2 to check the active route. Closing the window minimizes Wavefold to keep playback running and lets you reopen it from the taskbar. Tray visibility and Dynamic Island positioning depend on your desktop environment. Wayland can limit window positioning and always-on-top behavior.

Tap a song to play. Open the mini-player for seeking, shuffle, repeat and favorites. Use the three-dot menu to add songs to playlists or change the queue. Imported tracks replace the demos in the main view. The demo collection can be toggled in Sources.

## Connect a personal bot

1. Create a dedicated bot with /newbot in Telegram’s verified @BotFather. In Wavefold, select Sources and paste the full token into Bot token. The app encrypts it with Android Keystore and connects directly to api.telegram.org.
2. Select Connect bot, then Open Telegram and press Start using the account you want to pair. Return to Wavefold. If needed, tap Sync now. Keep the pairing link private.
3. Forward audio directly to the bot from your paired account. The player checks for messages on resume and periodically while open. Telegram retains uncollected updates for up to 24 hours. Use a separate bot for each installation because polling consumes updates.
4. Playback downloads tracks into a temporary cache. Download from the track menu or select Download all within a playlist to keep copies. Sources includes Wi-Fi restrictions, automatic downloads, cache size, offline mode and the language toggle. Offline mode filters to available tracks. Telegram’s hosted bot limits downloads to 20 MB. Disconnecting removes the bot library and its local files.

## Smart Local Matching

If a large track is buried in chat history, open its folder button and choose **Resend to my Telegram chat**. This sends a new copy to the paired bot chat only when you request it. Save the file in Telegram and return to Wavefold. The hosted bot still cannot download it directly.

For bot tracks over 20 MB, save the original audio from Telegram to a local folder on each device. In Wavefold, open **Sources → Smart Local Matching → Choose folder**. Wavefold checks file size, filename and available metadata. It links a unique match to the existing track, preserving playlists and favorites. Choose between duplicates or use **Locate file** to link a song manually.

Linked tracks play offline. Keep the files in place and grant Wavefold continued access. Unlinking or disconnecting leaves the originals on disk. Use **Scan now** after adding files.

Use a separate bot per installation.

## Player controls

- The top card features a random playable song. Press play to start with that song and shuffle the rest. Turn off **Settings → Shuffle from cover** to continue in list order, wrapping once to include earlier songs. Selecting a library row still plays in list order.
- Shuffle and automatic playback skip large bot tracks that need a local copy. Linked tracks remain playable. Select an unlinked track directly to locate its file.
- Enable **Settings → Artwork colors** to match buttons, selection highlights and waveform progress to the current cover. Turn it off to restore Wavefold green. Persian lyrics use right-to-left text even with English menus.
- Turn on **Settings → Appearance → Liquid Glass** on Android or desktop for translucent panels over softly blurred cover art. This setting is independent of **Artwork colors**. Both are off by default.
- On desktop, press **I** during playback or select the pill icon in either player to switch to **Dynamic Island**. Hover over the island or click it to expand. Use the waveform to seek, the mini-player icon to switch players, the diagonal arrows to return to the main window, or **×** to dismiss the island. Playback continues.
- To keep the island visible alongside the main window, turn on **Settings → Appearance → Dynamic Island**. Choose **Position → Free (drag anywhere)** to drag the pill or its expanded cover and title anywhere on the selected display. Wavefold remembers the position. Turn off **Pin on top** to let other windows cover it. You can also adjust size, hover, song previews, cover colors and automatic hiding. The top edge follows the usable display area below the macOS menu bar. On Windows, the optional fullscreen setting uses Windows PowerShell to check the foreground window's bounds. Fullscreen detection can vary by application.
- Closing the desktop window keeps Wavefold playing in the background. Reopen it from the macOS Dock, menu bar or Windows tray. Choose **Quit Wavefold** in the menu bar or tray to exit, or press **⌘Q** when Wavefold is active on macOS.
- On desktop, right-click any song and choose **Shuffle this artist** to start with that song. Drag the mini-player by its artwork or title, and click the waveform to seek. Wider windows add favorite, shuffle and repeat controls. On macOS, the mini-player hides the window buttons. Click the expand icon or press **Escape** to restore the full window.
- In Now Playing, open **⋮ → Shuffle this artist**. Playback continues at the current position. This replaces the queue with the current song and other available tracks with the same artist tag. If there are no other matches, the queue stays unchanged. Use **Edit details** to correct missing artist tags. Edits and artwork changes stay on this installation.
- In Playlists, four or more tracks produce a collage. Open a playlist and choose artwork to override it.
- On Android, long-press an empty space on the home screen and open **Widgets → Wavefold**. Choose **Controls** for a compact strip or **Now playing** for cover art, a favorite button and waveform progress. Widen Now playing to see elapsed and total time. The waveform is a progress indicator. Tap the cover to open Wavefold for seeking. The first play after a cold start uses the last track if available and builds a queue from the library.
- Android receives the current cover through the playback notification and media session. Custom artwork takes precedence over embedded covers. Tracks without artwork use Wavefold's generated landscape. Android and the device launcher control how media artwork appears.
- On desktop, use **M** for the floating player, **V** for full screen, **F** for favorites, **/** for search, and the left and right arrows to change tracks. Adjust these in **Settings → Keyboard shortcuts**. The tray or menu bar controls work while the app is running.
- Adjust lyrics under **Settings → Lyrics style** on desktop or tap **Aa** in Android's lyrics section. Positive timing offsets highlight lines earlier.

## Telegram library tools

When Telegram includes the origin chat, new forwards can appear in a source playlist marked ↗. Already connected channels retain their own playlists. A hidden source cannot be inferred. Under **Sources**, expand **Review unmatched** to resolve large tracks. Once linked, a file can be found again by content in the selected folder after a move or rename. Keep the original file accessible until its first scan completes.

In **Downloads**, pause or resume the queue, retry transfers or prioritize the next song. Interrupted transfers restart from the beginning. The storage report counts saved and cached Telegram audio. It excludes external links and imports. Playlist totals can overlap.

## Build from source

Use JDK 17, Android SDK 36, and the Gradle wrapper. Set ANDROID_HOME to the SDK root. With network access for dependencies, run the following from the project root.

```sh
./gradlew :app:testDebugUnitTest :app:assembleDebug
```

The debug APK is at `app/build/outputs/apk/debug/app-debug.apk`.

For desktop, install Node.js 24 and run:

```sh
cd desktop
npm ci
npm start
```

Build installers with `npm run mac`, `npm run win` or `npm run linux` on the corresponding platform. Output is in `desktop/dist`. Pushing a version tag such as `v0.5.4` starts the GitHub release workflow. It builds all four platforms and publishes the installers with SHA-256 checksums. Android signing uses the repository secrets `WAVEFOLD_KEYSTORE_B64` and `WAVEFOLD_KEYSTORE_PASSWORD`.

Wavefold's code is released under the [MIT License](LICENSE). The bundled Noto Sans Arabic font is distributed under the [SIL Open Font License](app/src/main/assets/licenses/NotoSansArabic.txt).

## Optional Telegram account build

1. Register your own client at [my.telegram.org](https://my.telegram.org). Keep the app ID and hash out of version control. The compiled APK contains these application values, so restrict the test build to trusted devices.
2. Follow the [official Android instructions](https://github.com/tdlib/td/tree/master/example/android) in a separate TDLib checkout. Use the JSONJava interface. The declarations for its JNI bridge are already included in Wavefold. Do not copy a second JsonClient.java.

```sh
# Run in the TDLib checkout
cd example/android
./check-environment.sh
./fetch-sdk.sh
./build-openssl.sh
./build-tdlib.sh '' '' '' '' JSONJava 26
```

3. In the Wavefold root, set TG_ID and TG_HASH in your local shell. Run the helper with the directory containing the ABI folders.

```sh
./scripts/connected-build.sh /absolute/path/to/td/example/android/tdlib/libs
```

4. Install the resulting debug APK. Open **Sources → Connect Telegram**. Use an existing account, follow Telegram's verification prompts, and select chats. Use **Refresh** to rescan. The Telegram integration is unverified on a live account.

## TDLib limits and privacy

- The Telegram session is a full user session. Only selected chats are indexed for music. TDLib can keep its own account and message database. App-private data uses Android sandbox storage without an additional application passcode. Android backups are disabled. The app has no separate backend.
- Scans use Telegram audio messages. Generic document uploads, voice notes and secret chats are excluded. Selected chats are scanned on connection, on manual refresh and after incoming audio updates while the client runs. There is no scheduled background sync. A refresh restarts pagination. Each source message is a separate entry.
- Telegram playback checks save permission and downloads the entire file into TDLib-managed storage before playing. There is no progressive playback, pinned offline mode or configurable cache cap. Protected tracks are refused. Local playlists use preferences, intended for modest libraries. Sign-out removes Telegram entries. Clear application storage to erase all local state.
- Before any public release, review the [Telegram client requirements](https://core.telegram.org/api/terms), including sponsored messages in channels, privacy and content rights. This prototype does not implement a full messaging client or sponsored messages.

## Device checks still required

Check the player on small and large displays, verify audio focus and lock-screen controls, restart to confirm persistence, and test reconnecting after loss of network. With an authorized test account, exercise 2FA, two selected chats, more than 100 audio messages, deletion, protected media, deselection and sign-out.
