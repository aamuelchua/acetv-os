# aceTV AirPlay receiver companion

The sideloaded receiver prototype is a minimally modified build of
[AirPlayer](https://github.com/seancheung/airplayer), licensed under GPL-3.0.
It runs as a background Android foreground service while the `com.acetv.os`
application remains the visible TV interface.

## Corresponding source

- AirPlayer commit: `374f2545fbb0927c566921e76a03c68827dc93a1`
- UxPlay: `5f5f9357e4bf5d1c972fc2546ee247a231c6bc31`
- ALAC: `c38887c5c5e64a4b31108733bd79ca9b2496d987`
- libplist: `f41b1ea67045e0c09339974d83e389972d84f166`
- openssl-cmake: `4edd36a8dab5f85a8f92650b5bdf6e0cab13aab8`

Apply these changes to that source:

```diff
--- a/app/src/main/kotlin/io/github/seancheung/airplayer/Prefs.kt
+++ b/app/src/main/kotlin/io/github/seancheung/airplayer/Prefs.kt
@@
-    const val SERVER_NAME = "server_name"; const val DEF_SERVER_NAME = "AirPlayer"
-    const val SERVER_PORT = "server_port"; const val DEF_SERVER_PORT = 7000
+    const val SERVER_NAME = "server_name"; const val DEF_SERVER_NAME = "aceTV OS"
+    const val SERVER_PORT = "server_port"; const val DEF_SERVER_PORT = 7100
@@
-    const val LAUNCH_ON_CONNECT = "launch_on_connect"; const val DEF_LAUNCH_ON_CONNECT = true
+    const val LAUNCH_ON_CONNECT = "launch_on_connect"; const val DEF_LAUNCH_ON_CONNECT = false
--- a/app/build.gradle.kts
+++ b/app/build.gradle.kts
@@
-    ndkVersion = "27.0.12077973"
+    ndkVersion = "27.1.12297006"
@@
-            abiFilters += listOf("arm64-v8a", "armeabi-v7a", "x86_64")
+            abiFilters += listOf("armeabi-v7a")
--- a/app/src/main/kotlin/io/github/seancheung/airplayer/service/AirPlayService.kt
+++ b/app/src/main/kotlin/io/github/seancheung/airplayer/service/AirPlayService.kt
@@
-        if (!requirePin && android.os.Build.VERSION.SDK_INT >= 28) {
-            // Register the partial transient `MusicReceiver` service.
-            // ...
-        }
+        // Publish only UxPlay's complete TV-class endpoint. It supports the
+        // audio, metadata, artwork and pairing features it advertises.
+        nsdManager?.registerAirplay(resolvedName, port, airplayTxt)
```

Remove the now-unused `MusicReceiver`, `AndroidMusicSink`, and
`musicReceiver` references from `AirPlayService.kt`. This leaves one
`_airplay._tcp` endpoint on port 7100, classified as `AppleTV3,2`, plus its
matching RAOP service. The partial music endpoint is intentionally not
published because it lacks the buffered-audio and precision-timing modes that
current iOS versions require for a speaker-class AirPlay 2 destination.

In `AudioRenderer.setVolume`, convert the AirPlay decibel value to the linear
gain expected by Android `AudioTrack`:

```kotlin
volume = when {
    vol <= -144f -> 0f
    vol >= 0f -> 1f
    else -> 10.0.pow(vol / 20.0).toFloat().coerceIn(0f, 1f)
}
```

The upstream Android wrapper used linear interpolation across 144 dB, which
mapped AirPlay's normal -30 dB minimum to approximately 79% gain and made the
sender volume control appear ineffective.

Extend `DacpController` with a local-network artwork request to
`/ctrl-int/1/nowplayingartwork?mw=600&mh=600&session-id=`, authenticated with the current
`Active-Remote` value. `AirPlayService` sends the returned JPEG/PNG bytes
through its existing `onCoverArt` callback and refreshes the media session.
This supplies artwork when a sender provides text metadata over RAOP but omits
the embedded artwork payload, without disclosing listening data to an external
search provider.

Before every decoded PCM write, check `AudioTrack.playState` and call `play()`
when necessary. Sony may destroy and recreate the HDMI/eARC output underneath
an active stream; without this recovery the AirPlay session and metadata remain
active while Android leaves the replacement track paused and silent.

Build with Java 21 using `./gradlew :app:assembleDebug`. The installed prototype
APK SHA-256 is
`5ac66174e924424bcc88f86f06b72dc79783384e2bc8095476e1ea6afe215ae7`.

The full GPL-3.0 license is available in the upstream repository at the commit
above. Any distribution of the receiver or a combined derivative must comply
with that license and provide corresponding source.
