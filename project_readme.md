# Broadcast — Android TV Input Service (Comedia DTV Integration)

An Android TV Input Framework (TIF) implementation (`com.example.broadcast`) that integrates **iWedia Comedia DTV** middleware to scan broadcast/IP transport streams, synchronize discovered services into Android's `TvContract` database, and handle live channel playback inside Android TV apps (such as Live Channels).

---

## Features

* **Android TV Input Service (`BroadcastTvInputService`):** Exposes scanned DTV services to the Android TV system, handles session creation, surface binding, and channel tuning (`onTune`).
* **Channel Discovery & Sync (`ScanService` & `SetupActivity`):**
  * Foreground service that manages the iWedia Comedia service lifecycle (`com.iwedia.comedia.service`) and triggers `autoScan` on a user-supplied stream/file URL.
  * Broadcasts real-time scan progress, discovered service names, and completion counts to the setup UI.
  * Automatically writes discovered channels into `TvContract.Channels` and marks them as `browsable` in the TV provider database.
* **Comedia Middleware Wrapper (`ComediaManager`):** Singleton lifecycle manager wrapping `DtvContext`, `ScanControl`, `ServiceControl`, `BroadcastRouteControl`, `EpgControl`, and `ComediaRouteManagerControl`.

---

## Architecture & Key Components

| Class | Role |
| :--- | :--- |
| `ComediaManager` | Initializes and manages the `DtvContext` connection and exposes DTV control modules (`ScanControl`, `ServiceControl`, `BroadcastRouteControl`, etc.). |
| `SetupActivity` | TV Input setup UI where the user enters a stream/transport stream URL (e.g., `file:///data/...`), starts channel scanning, and completes setup (`RESULT_OK`). |
| `ScanService` | Foreground `Service` that restarts the Comedia backend service, runs `autoScan(installRouteId, scanUrl)`, listens for `ScanListener` callbacks, and triggers channel sync upon completion. |
| `BroadcastTvInputService` | Extends `TvInputService`. Syncs Comedia service descriptors to `TvContract.Channels` and manages `BroadcastSession` instances for tuning and playback (`startService`). |

---

## Prerequisites & System Requirements

Because this project interacts directly with iWedia DTV middleware and system-level TV provider databases, running it requires a target device/environment with:

1. **iWedia Comedia DTV SDK & Service:**
   * `liba4tv.jar` / `com.iwedia.dtv.*` libraries included in the app dependencies.
   * The `com.iwedia.comedia.service/.ComediaService` system/middleware package installed on the target Android TV device.
2. **System / Elevated Privileges:**
   * `ScanService` executes shell commands (`am force-stop` / `am start-foreground-service`) to reset `com.iwedia.comedia.service`.
   * `BroadcastTvInputService.syncChannels()` runs `sqlite3` against `/data/data/com.android.providers.tv/databases/tv.db` to set `browsable=1`.
   * The app should be signed with platform keys or deployed on a rooted / eng / userdebug Android TV build with appropriate permissions.
3. **Sample Transport Streams (for local file testing):**
   * Local `.ts` test streams placed in `/data/` (e.g., `/data/clear_0002.ts`, `/data/ch0.ts`, etc.) if scanning from local storage.

---

## Project Setup & Installation

1. **Clone the repository:**
   ```bash
   git clone <your-repository-url>
   cd Broadcast
   ```

2. **Open in Android Studio:**
   * Open the project folder in Android Studio and let Gradle sync dependencies.
   * Ensure the iWedia DTV AAR/JAR (`liba4tv.jar`) is properly resolved in `app/libs/` or your Gradle configuration.

3. **Build and install via ADB:**
   ```bash
   ./gradlew assembleDebug
   adb install -r app/build/outputs/apk/debug/app-debug.apk
   ```

---

## Usage

1. Open the **Live Channels** app (or system TV settings) on your Android TV device.
2. Navigate to **Settings → Channel Sources** and select **Broadcast** to launch `SetupActivity`.
3. Enter the scan source URL in the input field (for example: `file:///data/clear_0002.ts` or your IP/broadcast stream URL).
4. Press **Scan** and wait for progress updates (`Sken: X%`) and service discovery (`Pronadjen: <Service Name>`).
5. Once `Scan finished!` appears, press **Finish** to return to the TV player and browse/tune the synced channels.

---

## Repository Structure

```text
Broadcast/
├── app/
│   ├── libs/
│   ├── src/
│   │   ── androidTest/
│   │   └── main/
│   │       ├── java/com/example/broadcast/
│   │       │   ├── BroadcastTvInputService.java
│   │       │   ├── ComediaManager.java
│   │       │   ├── ScanService.java
│   │       │   └── SetupActivity.java
│   │       ├── res/
│   │       └── AndroidManifest.xml
│   └── build.gradle.kts
├── build.gradle.kts
├── settings.gradle.kts
└── README.md
```

