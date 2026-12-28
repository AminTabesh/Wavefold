# Wavefold

Native Android 8+ music player written in Kotlin with Jetpack Compose, Android MediaPlayer, MediaSession and a foreground playback service. This is a private development build.

## Try it

Install `Wavefold.apk` on an Android device. This debug build uses the hosted Telegram Bot API. The optional TDLib account client remains available through the connected build instructions below. Start with the generated 30-second ambient soundscapes or use **Sources → Import audio** to select audio files. Import uses Android's document picker and remembers access to the original files. Removing a song from Wavefold leaves the original intact.

Tap a song to play. Open the mini-player for seeking, shuffle, repeat and favorites. Use the three-dot menu to add songs to playlists or change the queue. Imported tracks replace the demos in the main view. The demo collection can be toggled in Sources.

## Connect a personal bot

1. Create a dedicated bot with /newbot in Telegram’s verified @BotFather. In Wavefold, select Sources and paste the full token into Bot token. The app encrypts it with Android Keystore and connects directly to api.telegram.org.
2. Select Connect bot, then Open Telegram and press Start using the account you want to pair. Return to Wavefold. If needed, tap Sync now. Keep the pairing link private.
3. Forward audio directly to the bot from your paired account. The player checks for messages on resume and periodically while open. Telegram retains uncollected updates for up to 24 hours. Use a separate bot for each installation because polling consumes updates.
4. Playback downloads tracks into a temporary cache. Download from the track menu or select Download all within a playlist to keep copies. Sources includes Wi-Fi restrictions, automatic downloads, cache size, offline mode and the language toggle. Offline mode filters to available tracks. Telegram’s hosted bot limits downloads to 20 MB. Disconnecting removes the bot library and its local files.

## Build from source

Use JDK 17, Android SDK 36, and the Gradle wrapper. Set ANDROID_HOME to the SDK root. With network access for dependencies, run the following from the project root.

```sh
./gradlew :app:testDebugUnitTest :app:assembleDebug
```

The normal output is `app/build/outputs/apk/debug/app-debug.apk`. This workspace's local preview was compiled directly using Android SDK tools and cached dependencies because Gradle could not bind its local coordination socket.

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
