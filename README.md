# M3 Radio

A Material 3 Expressive Android app for listening to internet radio stations from [Radio Browser](https://www.radio-browser.info/).

## Features

- **Browse & search** stations via the Radio Browser API (search by name, genre/tag or country, plus a trending list on the home screen)
- **Favourites at a glance** — quick-play tiles on the home screen, stored locally with DataStore
- **Edit favourites** — long-press a favourite tile to reorder entries by their drag handles and tap a station icon to pick a custom image from files or pictures
- **Radio player** built on Media3/ExoPlayer with HLS, AAC, MP3 and Ogg streams
- **Now playing metadata** from the stream's ICY metadata (`StreamTitle`), shown in the app and in the media notification
- **Album cover art** for the current track fetched from the iTunes Search API, with the station logo as fallback; the cover is also used as the media notification artwork
- **Media notification** with previous/next favourite, play/pause and lock-screen/headset controls via `MediaSessionService`
- **Chromecast support** through Media3's unified `CastPlayer` (Default Media Receiver); on Android 17+ the cast button uses the system output switcher and requests the local network permission for the in-app device picker
- **Material 3 Expressive** design: expressive theme and motion scheme, morphing shape artwork, expressive loading indicator and toggle buttons, dynamic colour

## Tech stack

- Kotlin, Jetpack Compose, Material 3 Expressive (`androidx.compose.material3` 1.5)
- Media3 1.11 (ExoPlayer, Session, Cast, OkHttp data source)
- OkHttp + kotlinx.serialization
- DataStore Preferences
- Coil 3 for image loading

## Building

```bash
./gradlew assembleDebug
```

`local.properties` (or `ANDROID_HOME`) must point to an Android SDK with platform `android-37.1` and build-tools `37.0.0`.

Release builds are signed when the following environment variables are present:

| Variable | Description |
| --- | --- |
| `RELEASE_STORE_FILE` | Path to the keystore file |
| `RELEASE_STORE_PASSWORD` | Keystore password |
| `RELEASE_KEY_ALIAS` | Signing key alias |
| `RELEASE_KEY_PASSWORD` | Signing key password |

```bash
./gradlew assembleRelease
```

## CI

[`.github/workflows/android.yml`](.github/workflows/android.yml) runs unit tests, lint and builds the APK on GitHub Actions. Configure these repository secrets to produce a signed release APK (otherwise a debug APK is built):

- `RELEASE_KEYSTORE_BASE64` — base64-encoded keystore (`base64 -w0 release.jks`)
- `RELEASE_KEYSTORE_PASSWORD`
- `RELEASE_KEY_ALIAS`
- `RELEASE_KEY_PASSWORD`

Pushing a tag like `v1.0.0` additionally publishes the APK to a GitHub Release.

## API notes

- Radio Browser: `https://all.api.radio-browser.info` with fallback to the regional mirrors (`de1`, `de2`, `at1`, `nl1`).
- Album art: `https://itunes.apple.com/search?term=...&media=music&entity=song&limit=1` and the 600×600 artwork URL.