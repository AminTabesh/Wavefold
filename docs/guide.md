# Wavefold guide

[Back to Wavefold](../README.md)

## Connect a personal bot

Open **Sources → Getting started** in Wavefold for the walkthrough.

![Wavefold’s in-app guide with four Telegram bot setup steps](images/wavefold-guide.png)

1. Create a dedicated bot with /newbot in Telegram’s verified @BotFather. In Wavefold, select Sources and paste the full token into Bot token. Wavefold stores it using your operating system’s secure storage and connects directly to the Telegram Bot API.
2. Select Connect bot, then Open Telegram and press Start using the account you want to pair. Return to Wavefold. If needed, tap Sync now. Keep the pairing link private.
3. Forward audio directly to the bot from your paired account. Choose **Automatic sync** to control how often Wavefold checks your bot and channels. Telegram retains uncollected updates for up to 24 hours. Use a separate bot for each installation because polling consumes updates.
4. Playback downloads tracks into a temporary cache. Download from the track menu or select Download all within a playlist to keep copies. Sources includes Wi-Fi restrictions, automatic downloads, cache size, offline mode and the language toggle. Offline mode filters to available tracks. Telegram’s hosted bot limits downloads to 20 MB. Disconnecting removes the bot library and its local files.

## Sync a Telegram channel

1. In Telegram, add your dedicated bot as an administrator of a channel you manage. Content protection must be off. Keep the bot’s **Post Messages** permission off if you only want to read posts.
2. Open **Sources → Channels**. Enter the channel’s @username or paste a post link and choose **Add channel**. Forward an audio message to the channel. Choose **Sync now** to check immediately. Look for the song in Library and the channel in Playlists. Use **Import older posts** for earlier messages.
3. Under **Automatic sync**, choose **Live**, **1 hour**, **6 hours** or **Daily**. Live checks about every 30 seconds while open. Keep Wavefold running on desktop. Android also schedules network-connected background checks, hourly in Live mode. Battery restrictions may delay them. Offline mode pauses checks. [Telegram keeps updates for up to 24 hours](https://core.telegram.org/bots/api#getting-updates), so six hours is safer than daily if the device sleeps.
4. To publish from this device, grant **Post Messages**, then turn on **Post new songs here** and confirm the channel name. This posts copies of new local imports and new audio received privately from the paired user. Channel posts, history imports, backups and existing library tracks are excluded. [Local uploads are limited to 50 MB](https://core.telegram.org/bots/api#sendaudio). Songs in other formats may appear as documents. Use only material you have permission to publish.
5. Review pending uploads under the channel. Check Telegram before retrying an interrupted post. **Skip** removes it from the queue. Turning posting off, pausing the destination or choosing another channel clears pending posts. Each device has its own posting choice.

## Transfer a library

Open **Settings → Transfer library → Export**. Save the private, unencrypted `.wavefold` file and move it to the other device. Compare the exported audio count to the library size. Download or link any missing songs before exporting again if you want to play them offline.

On the receiving device, open **Settings → Transfer library**. Leave **Import settings** on to restore language, appearance, lyrics, offline mode, sync interval, download preferences and cache limit. Turn it off to keep this device’s preferences. Choose **Import** and select the file. Keep Wavefold open until the count appears. Allow space for a temporary copy of the media.

Existing songs and edits take precedence. Wavefold matches Telegram IDs and identical audio, combines same-name playlists and favorites, and imports channel playlists as ordinary playlists. Locally accessible audio, including downloads, linked files and cached songs, travels with track artwork. Cloud-only Telegram songs keep their metadata. Forward the same audio to the new bot to make them playable again. Inaccessible device files without a Telegram ID need to be imported separately. Bot credentials, active channel connections, posting queues, device paths and device-specific controls stay on the original device. Connect a separate bot on each installation.

## Smart Local Matching

If a large track is buried in chat history, open its folder button and choose **Resend to my Telegram chat**. This sends a new copy to the paired bot chat only when you request it. Save the file in Telegram and return to Wavefold. The hosted bot still cannot download it directly.

For bot tracks over 20 MB, save the original audio from Telegram to a local folder on each device. In Wavefold, open **Sources → Smart Local Matching → Choose folder**. Wavefold checks file size, filename and available metadata. It links a unique match to the existing track, preserving playlists and favorites. Choose between duplicates or use **Locate file** to link a song manually.

Linked tracks play offline. Keep the files in place and grant Wavefold continued access. Unlinking or disconnecting leaves the originals on disk. Use **Scan now** after adding files.

Use a separate bot per installation.

## Player controls

- The Library card suggests a random playable song before playback. Once a track is selected for playback, the card shows its cover and controls play and pause. Turn off **Settings → Shuffle from cover** to start the suggestion and continue in list order. Selecting a library row plays in list order.
- On Android, swipe left on the bottom player for the next song and right for the previous song. Tap the player to open Now Playing.
- Open a track’s **⋮ → Choose artwork** to select an image. On Android you can also reset the picture from this dialog.
- Shuffle and automatic playback skip large bot tracks that need a local copy. Linked tracks remain playable. Select an unlinked track directly to locate its file.
- Enable **Settings → Artwork colors** to match buttons, selection highlights and waveform progress to the current cover. Turn it off to restore Wavefold green. Persian lyrics use right-to-left text even with English menus.
- **Liquid Glass** is enabled by default on Android and desktop. Change it under **Settings → Appearance**. **Artwork colors** is a separate setting.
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

Wavefold's code is released under the [MIT License](../LICENSE). The bundled Noto Sans Arabic font is distributed under the [SIL Open Font License](../app/src/main/assets/licenses/NotoSansArabic.txt).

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
