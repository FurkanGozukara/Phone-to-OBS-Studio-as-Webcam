<!-- SECOURSES:START -->
<div align="center">

# Use an Android Phone as an OBS Studio Webcam Over USB, up to 4K

**PocoCam sends your Android phone camera to OBS Studio through a USB cable at 720p, 1080p or 4K, with no Wi-Fi, no account and the phone screen off.**

<a href="https://www.patreon.com/c/SECourses"><img src="https://img.shields.io/badge/Patreon-Get%20the%20files-F96854?style=for-the-badge&amp;logo=patreon&amp;logoColor=white" alt="SECourses on Patreon"></a>
<a href="https://furkangozukara.com/"><img src="https://img.shields.io/badge/Guide-furkangozukara.com-0EA5E9?style=for-the-badge&amp;logo=readthedocs&amp;logoColor=white" alt="Guide on furkangozukara.com"></a>
<a href="https://www.youtube.com/@SECourses"><img src="https://img.shields.io/badge/YouTube-SECourses-C50C0C?style=for-the-badge&amp;logo=youtube&amp;logoColor=white" alt="SECourses video tutorial on YouTube"></a>
<a href="https://discord.com/servers/software-engineering-courses-secourses-772774097734074388"><img src="https://img.shields.io/badge/Discord-Community-5865F2?style=for-the-badge&amp;logo=discord&amp;logoColor=white" alt="SECourses Discord community"></a>

</div>

> [!IMPORTANT]
> **Made for SECourses Patreon members.** Our own 1-click installers, apps and updates are on Patreon: **[SECourses on Patreon](https://www.patreon.com/c/SECourses)**
>
> Not a member, or want to use it in another way? Ask me through [the About page of furkangozukara.com](https://furkangozukara.com/about/).

PocoCam is an Android app with a small Python relay for Windows, made by SECourses. The phone encodes the camera picture in hardware, the relay passes it to OBS Studio as a Media Source, and the PC does not encode it again.

It fits course recordings, screen tutorials and live streams where a phone camera gives a better picture than a webcam. The ready APK, both launchers and the source code are in this repository.

## What you get

- 720p, 1080p or 4K at 30 or 60 FPS, when the chosen lens offers that mode
- About 91 ms from phone to PC at 720p60, measured on a POCO F7
- The phone can be locked while it streams, which lowers heat and battery use
- No root, no cloud service and no system-wide driver
- OBS settings, microphone sync and troubleshooting are explained step by step below

## 📖 Guides on furkangozukara.com

- [Software Engineering Full Course: Requirements, Design, Testing & Delivery (14 Lectures)](https://furkangozukara.com/playlists/software-engineering-full-course-requirements-design-testing-delivery/): Learn software engineering with this free 14-lecture full course: requirements, UML-style modeling, software architecture, Git and code review, testing.
- [Best Local Video Upscaler in 2026: A Topaz Video AI Alternative for Your PC](https://furkangozukara.com/guides/best-local-video-upscaler-topaz-alternative/): Looking for a Topaz Video AI alternative? See the best local video upscaler options for PC, which to pick for video or images, VRAM needs and installers.
- [Remove Background With AI Locally for Free: Photos and Video](https://furkangozukara.com/guides/remove-background-ai-locally-birefnet/): Free offline background removal with BiRefNet on your own GPU or CPU, tested on Windows: steps for photos, folders and video, which model, VRAM and speed.

## 🧩 Related SECourses apps and posts

- **[SECourses Cutout Studio V1: AI Background Remover & Motion Capture](https://www.patreon.com/posts/121679760)**: SECourses Cutout Studio V1.0 removes backgrounds from pictures and video and turns videos of people into FBX, BVH and Unreal Engine 5 motion capture. ([guide](https://furkangozukara.com/apps/secourses-cutout-studio-v1-ai-background-remover-motion-capture/))
- **[SECourses Upscaler Pro: SeedVR2 & FlashVSR+ Video and Image Upscaler](https://www.patreon.com/posts/150202809)**: SECourses Upscaler Pro turns low-resolution videos and images into sharp 1080p, 2K and 4K results with nine AI engines in one standalone app. ([guide](https://furkangozukara.com/apps/secourses-upscaler-pro-seedvr2-flashvsr-video-and-image-upscaler/))
- **[Whisper-WebUI Premium: Fast Speech to Text Transcription App, 1-Click](https://www.patreon.com/posts/145395299)**: Whisper-WebUI Premium turns video or audio into subtitles in 100 languages; its INT8 engine transcribed a 1 hour 29 minute lecture in 32 seconds. ([guide](https://furkangozukara.com/apps/whisper-webui-premium-fast-speech-to-text-transcription-app-1-click/))

## ❓ Questions and answers

**How do I use my Android phone as a webcam in OBS Studio with a USB cable?**

Enable USB debugging on the phone, run `install_and_run.bat` on the PC, tap Start in PocoCam, then add a Media Source in OBS with the input `udp://127.0.0.1:5600` and the format `mpegts`.

**Does it work in Zoom or Teams?**

PocoCam makes an OBS Media Source, not a system webcam. Start the OBS Virtual Camera to send the OBS picture to Zoom, Teams or a browser.

**Can the phone screen stay off while it streams?**

Yes. Start the stream, wait for `LIVE over USB`, then press the power button. The camera and the encoder keep running.

**Does PocoCam send sound?**

No. Add your microphone in OBS and set a sync offset. The steps are in the microphone section below.

## 🔗 SECourses links

[Patreon](https://www.patreon.com/c/SECourses) · [furkangozukara.com](https://furkangozukara.com/) · [YouTube](https://www.youtube.com/@SECourses) · [Discord](https://discord.com/servers/software-engineering-courses-secourses-772774097734074388) · [Stable Diffusion and generative AI hub](https://github.com/FurkanGozukara/Stable-Diffusion) · [About Dr. Furkan Gözükara](https://furkangozukara.com/about/)

---

<!-- SECOURSES:END -->

# Phone to OBS Studio as Webcam

Use an Android phone as a selectable 720p, 1080p, or 4K camera source in OBS Studio over a USB cable, at either 30 or 60 FPS when the selected lens exposes that mode.

The Android app captures with Camera2 and uses the phone's hardware H.264 encoder. A small Python relay receives the encoded frames through Android Debug Bridge (ADB), wraps them in timestamped MPEG-TS, and sends them directly to OBS on localhost. There is no Wi-Fi transport, cloud service, account, PC-side video re-encoding, or subscription.

After streaming starts, the phone can be locked and its display remains off. A foreground camera service detaches the preview and continues the encoder/USB pipeline, reducing display power and heat.

> [!IMPORTANT]
> This project creates an **OBS Media Source**. It does not install a system-wide DirectShow virtual-camera driver for Zoom, Teams, or browser applications. You can use OBS Virtual Camera afterward if another application needs the composed OBS output.

## Screenshots

### Android app and live camera preview

![PocoCam Android app streaming a 720p60 camera preview over USB](https://cdn-uploads.huggingface.co/production/uploads/6345bd89fe134dfd7a0dba40/HaqVjgu6ZCJADerbqsUs2.jpeg)

*The native Android app provides resolution and frame-rate controls, live encoder statistics, camera switching, and screen-off guidance.*

### USB relay console

![PocoCam Python USB relay showing 4K30 and 720p60 stream statistics](https://cdn-uploads.huggingface.co/production/uploads/6345bd89fe134dfd7a0dba40/UFhbV5Z_uIHmUGkKVq2uO.png)

*The Python relay detects each selected mode and reports frame rate, bitrate, HTTP clients, and measured video-to-PC latency.*

## Data path

```text
Android Camera2
      │ camera surface
      ▼
Hardware H.264 encoder (MediaCodec, selectable mode, no B-frames)
      │ framed H.264 over localhost TCP
      ▼
ADB reverse tunnel over USB
      │
      ▼
Python relay (no decode/re-encode)
      ├── MPEG-TS over UDP  ──► OBS Media Source (lowest latency)
      └── MPEG-TS over HTTP ──► OBS Media Source (fallback)
```

## Verified release

This release was built and tested end to end with:

| Component | Verified configuration |
|---|---|
| Phone | POCO F7 (`25053PC47G`), Android 16 |
| PC | Windows, Python 3.10 |
| OBS | OBS Studio 31.1.2 |
| Video choices | 720p, 1080p, or 4K; 30 or 60 FPS; H.264 High profile |
| Modes sustained on the POCO F7 | 720p30, 720p60, 1080p30, 1080p60, and 4K30 |
| POCO F7 Camera2 limitation | 4K60 is not exposed to third-party Camera2 apps; PocoCam reports it as unsupported rather than silently substituting a mode |
| Measured phone-to-PC latency | Approximately 91 ms at 720p60; higher modes measured approximately 104–195 ms before OBS decoding |
| Screen-off cadence test | Display asleep, 600/600 decoded 720p60 frames in 9.999 seconds |
| High-resolution screen-off test | 4K30 remained live and fully decoded with the display asleep |
| Screen-off thermal state | Android thermal status 0 during the test |
| Screen-off phone app usage | Approximately 24% of one CPU core and 53 MB PSS at 720p60 |
| Python relay usage | Approximately 24 MB RAM and 1–3% of one CPU core during the test |

Measurements are from the listed device and are not guarantees for every phone, camera lens, USB controller, or OBS configuration.

## Files you need

- `PocoCam.apk` — prebuilt Android application
- `install_and_run.bat` — first-time installation and server launcher
- `run_server.bat` — normal launcher after the app is installed
- `setup.ps1` — downloads Google's Android Platform-Tools when ADB is not already installed
- `server.py` — USB receiver and OBS relay; Python standard library only

Prebuilt APK SHA-256:

```text
FAB7E37051167FF3ACF1A257D5550CC671FA90CD8562FC5B090250BAD26EAF15
```

## Requirements

- Windows 10 or Windows 11
- Python 3.10 or newer available as `python` in `PATH`
- [OBS Studio](https://obsproject.com/download)
- Android 8.0/API 26 or newer
- A USB data cable, not a charge-only cable
- Developer options and USB debugging enabled on the phone

The first launcher downloads the current [Android SDK Platform-Tools](https://developer.android.com/tools/releases/platform-tools) directly from Google into `.tools/platform-tools`. Nothing is installed system-wide.

## First-time setup using the prebuilt APK

### 1. Download the repository

Use **Code → Download ZIP** on GitHub and extract it, or clone it:

```powershell
git clone https://github.com/FurkanGozukara/Phone-to-OBS-Studio-as-Webcam.git
cd Phone-to-OBS-Studio-as-Webcam
```

Keep `PocoCam.apk`, the batch files, PowerShell script, and `server.py` together in the same directory.

### 2. Enable USB debugging

On the Android phone:

1. Open **Settings → About phone**.
2. Tap the build/OS version repeatedly until Developer options are enabled.
3. Open **Developer options** and enable **USB debugging**.
4. Connect the phone with a USB data cable.
5. Select **File transfer / Android Auto** USB mode if Windows does not detect it.
6. Keep the phone unlocked and accept the **Allow USB debugging** prompt. Enabling “Always allow from this computer” avoids repeating the prompt.

The bootloader does not need to be unlocked, and the phone does not need root access.

### 3. Install and start the relay

Double-click:

```text
install_and_run.bat
```

On its first run it will:

1. Download Android Platform-Tools from Google if ADB is unavailable.
2. Detect exactly one authorized USB phone.
3. install or update `PocoCam.apk`.
4. create the USB reverse tunnel.
5. start the local OBS relay.

If the console says the phone is unauthorized, unlock the phone, accept its USB-debugging prompt, and run the batch file again.

### 4. Start the Android app

Open **PocoCam**, hold or mount the phone in landscape, select a resolution and frame rate, and tap **Start**. The phone and server console will display measured resolution, FPS, bitrate, and capture-to-PC delay.

Wait until the app displays `LIVE over USB`. You may then press the power button and leave the phone locked; streaming continues with the display off.

## Choose resolution and frame rate

PocoCam presents independent **Resolution** and **Frame rate** selectors. Its encoder bitrate automatically follows the selected pair:

| Selection | H.264 CBR target | Practical use |
|---|---:|---|
| 720p30 | 4 Mb/s | Lowest bandwidth and light load |
| 720p60 | 6 Mb/s | Default and lowest measured real-time delay |
| 1080p30 | 8 Mb/s | More detail at moderate load |
| 1080p60 | 12 Mb/s | Detailed smooth motion |
| 4K30 | 24 Mb/s | Maximum detail on the tested POCO F7 |
| 4K60 | 40 Mb/s | Available only when the selected lens exposes 4K60 through Camera2 |

The app requests the selected combination exactly. If the chosen front or back lens does not expose it through Android Camera2, PocoCam stops cleanly and displays an unsupported-mode message so the user can choose another combination. Higher resolutions require more phone encoder work, USB bandwidth, OBS decoder work, and usually more latency; turning the screen off still removes display and preview rendering.

To change modes, tap **Stop**, choose the new resolution/FPS pair, and tap **Start** again. The OBS Media Source URL does not change.

## Stream with the phone screen off

PocoCam 1.2 runs the camera and encoder in an Android foreground service:

1. Start the stream while the PocoCam Activity is visible. Modern Android requires camera foreground services to be launched from a visible app.
2. Confirm `LIVE over USB` and a stable frame rate.
3. Press the phone's power button once to lock it.
4. Leave the USB cable connected. OBS and the Python console should continue receiving video.
5. Unlock/reopen PocoCam whenever you need the live preview or Stop button. The notification also provides a **Stop** action.

The service removes the display preview surface while the Activity is paused and retains only the hardware encoder surface. It also holds a partial wake lock for the duration of the stream so the USB/network thread remains reliable; the wake lock is released immediately when streaming stops.

On HyperOS/MIUI devices, if the service is terminated during a long locked session, set **Settings → Apps → PocoCam → Battery saver → No restrictions**. Do not enable unrestricted battery use unless the phone actually stops the foreground service.

## Add PocoCam to OBS Studio

In the desired OBS scene:

1. Click **Sources → + → Media Source**.
2. Give it a name such as `PocoCam`.
3. Clear **Local File**.
4. Use these properties:

| OBS property | Value |
|---|---|
| Input | `udp://127.0.0.1:5600` |
| Input Format | `mpegts` |
| Network Buffering | **`0 MB`** |
| Use hardware decoding when available | Enabled |
| Restart playback when source becomes active | Disabled |
| Close file when inactive | Disabled |

**Network Buffering must be 0 MB for the lowest latency.** OBS permits 0–16 MB; a large value can add obvious delay to this already reliable local USB connection.

Set **Settings → Video → Common FPS Value** to match the selected phone rate (`30` or `60`). Choose the canvas and recording output resolution appropriate for your production; the Media Source automatically receives the phone's selected resolution.

The source can be resized, cropped, and placed like any other OBS source. For the front camera, use **Transform → Flip Horizontal** if you want a mirrored image. Use **Transform → Rotate 180 degrees** if the physical mount is upside down.

### HTTP fallback

If UDP cannot be opened in a particular OBS installation, use:

```text
http://127.0.0.1:8766/stream.ts
```

Keep the input format as `mpegts`. HTTP is a reliable compatibility fallback, but UDP normally has less buffering and is preferred for real-time use.

## External microphone and screen-recording synchronization

Phone audio is deliberately not captured. This reduces phone/USB work and prevents a duplicate microphone track. The APK does not request Android microphone permission.

### Add the microphone

1. Add **Audio Input Capture** in OBS and select the external microphone.
2. Use 48 kHz in **OBS Settings → Audio** and in Windows microphone properties when the device supports it.
3. Open **Edit → Advanced Audio Properties**.
4. Enter a positive **Sync Offset** for the microphone. Start with the server console's current `video->PC` value—approximately `+90 to +200 ms` across the tested POCO F7 modes.
5. Record a visible hand clap. If the sound occurs before the hands meet, increase the microphone offset. If it occurs afterward, decrease it.

The console measurement ends at the Python relay. OBS decoding and a particular microphone driver can add a small additional fixed difference, so the clap recording is the authoritative final calibration.

### Optional exact screen-to-camera alignment

Display Capture is local and appears earlier than the phone camera. If an on-screen event must align exactly with a physical action visible on the phone, add the calibrated delay to **Display Capture → Filters → Render Delay**.

Skip this filter for an ordinary webcam overlay when exact cross-source visual timing is unnecessary; buffering screen frames consumes additional GPU memory.

## Normal daily use

After the APK is installed:

1. Connect and unlock the phone.
2. Double-click `run_server.bat`.
3. Open PocoCam, select the video mode, and tap **Start**.
4. After `LIVE over USB` appears, lock the phone to turn its display off.
5. Open OBS or show the existing PocoCam Media Source.

Only run one copy of the server. The final server reserves its localhost port exclusively and reports a clear error if another instance is already active.

To stop, tap **Stop** in PocoCam and close the server console with `Ctrl+C`.

## Low-latency checklist

- Use the UDP source, not the HTTP fallback.
- Set OBS **Network Buffering to 0 MB**.
- Enable OBS hardware decoding.
- Use 720p60 for the lowest measured camera-to-PC delay on the tested phone.
- Set OBS output FPS to match the selected 30 or 60 FPS phone mode.
- Keep the phone connected directly to a stable USB port when possible.
- Avoid running a second PocoCam server.
- Lock the phone after the stream is live to eliminate display power and preview rendering.
- Calibrate microphone offset only after the video source is using 0 MB buffering.
- Do not add a Render Delay filter unless exact screen/camera alignment is required.

The phone encoder requests Android's optional one-frame encoder-latency mode, disables B-frames, and keeps only a bounded frame queue. The server never decodes or re-encodes the video.

## Live status

While the server is running, open:

```text
http://127.0.0.1:8766/status.json
```

Example:

```json
{
  "phone_connected": true,
  "width": 1280,
  "height": 720,
  "requested_fps": 60,
  "measured_fps": 60.0,
  "megabits_per_second": 5.4,
  "capture_to_pc_ms": 100,
  "udp_obs_url": "udp://127.0.0.1:5600",
  "http_obs_url": "http://127.0.0.1:8766/stream.ts"
}
```

## Troubleshooting

### `No USB-debugging phone found`

- Use a known USB data cable.
- Unlock the phone.
- Select File transfer/Android Auto mode.
- Confirm USB debugging is enabled.
- Try another direct USB port.
- Run `.tools\platform-tools\adb.exe devices -l` to check detection.

### `Phone is unauthorized`

Accept the authorization prompt on the unlocked phone. If no prompt appears, revoke USB-debugging authorizations in Developer options, reconnect the cable, and authorize the PC again.

### OBS is blank or says it cannot find stream information

1. Confirm the phone displays `LIVE over USB`.
2. Confirm the server displays `Phone connected`.
3. Verify the UDP URL and `mpegts` input format.
4. Wait up to one second for the next H.264 keyframe.
5. Reopen the Media Source properties or toggle the source visibility.

Start the server and phone stream before creating/restarting the OBS Media Source when possible.

### Video has a large visible delay

- Verify **Network Buffering is 0 MB**, not the OBS maximum of 16 MB.
- Verify the source uses UDP.
- Remove unnecessary video/render-delay filters.
- Keep hardware decoding enabled unless a specific GPU driver behaves incorrectly.
- Check `capture_to_pc_ms` in the console/status endpoint. This isolates phone/USB latency from OBS latency.

### FPS is below 60

Confirm that **60 fps** is selected in PocoCam. The app requests the selected resolution/FPS pair exactly, but Camera2 capabilities differ by phone and lens. If the pair is unavailable, PocoCam reports it instead of pretending another mode is the requested one. Try a lower resolution, 30 FPS, or the other lens. Use good lighting because extremely dark scenes can also challenge camera exposure timing.

### The phone becomes warm

Camera capture and hardware encoding still consume power. Start the stream and lock the phone so its display and preview rendering turn off, remove a thick case if necessary, and avoid charging in an unusually hot environment. Android thermal protection remains in control.

### `PocoCam server is already running`

Use the existing server console or close it with `Ctrl+C` before starting another. If a console was forcibly terminated, wait briefly and run `run_server.bat` again.

## Build the APK from source

The prebuilt APK is included, so rebuilding is optional.

From PowerShell:

```powershell
powershell -ExecutionPolicy Bypass -File .\build.ps1
```

`build.ps1` keeps everything project-local. It downloads JDK 17, Gradle 8.9, Android command-line tools, Platform-Tools, API 35, and Android Build Tools 35 into `.tools`, accepts the required SDK licenses, builds the release variant, and copies the result to:

```text
PocoCam.apk
```

The project uses Android Gradle Plugin 8.7.3, Java 17, `minSdk 26`, and `targetSdk 35`.

> [!NOTE]
> The included personal-use APK is signed with the standard Android debug certificate using APK Signature Scheme v2. It is suitable for direct installation, but it is not a Play Store production signing setup. A source build made on another PC will normally use a different debug key; uninstall the prebuilt app before installing that independently built APK, or configure one consistent private signing key.

## Repository layout

```text
.
├── PocoCam.apk                  Prebuilt verified APK
├── server.py                    ADB receiver and MPEG-TS relay
├── setup.ps1                    Runtime ADB/Platform-Tools setup
├── run_server.bat               Normal Windows launcher
├── install_and_run.bat          Install APK and launch relay
├── build.ps1                    Reproducible local Android build bootstrap
├── build.gradle                 Android root build configuration
├── settings.gradle
├── gradle.properties
└── app/
    ├── build.gradle
    └── src/main/
        ├── AndroidManifest.xml
        ├── java/com/local/pococam/MainActivity.java
        ├── java/com/local/pococam/CameraService.java
        └── res/values/styles.xml
```

## Technical details

### Android

- Native Java with no third-party Android libraries.
- Android foreground service type `camera`, allowing capture to continue while locked.
- Preview surface is removed when the screen/Activity pauses; the encoder surface stays active.
- Partial wake lock exists only while streaming and is released on Stop/error.
- Camera2 preview and encoder surfaces avoid CPU pixel conversion.
- MediaCodec hardware H.264 surface encoder.
- User-selectable 1280×720, 1920×1080, or 3840×2160 and 30 or 60 FPS.
- Mode-aware 4–40 Mb/s CBR target, one-second keyframe interval, no B-frames.
- The on-screen preview is capped at 720p even when encoding 1080p or 4K, avoiding unnecessary display/GPU work.
- Encoder priority, operating-rate, and low-latency hints.
- Bounded 16-packet network queue; congestion drops stale frames and requests a new keyframe instead of accumulating delay.

### USB protocol

- The app connects only to `127.0.0.1:8765`.
- `adb reverse` maps that phone-local endpoint to the PC relay over USB.
- Each encoded access unit carries its size, MediaCodec presentation timestamp, and flags.
- The phone monotonic clock handshake lets the server estimate sensor-to-PC delay.

### Python/OBS relay

- Python standard library only; no pip packages.
- Converts AVCC NAL units to Annex B when required.
- Adds access-unit delimiters and cached SPS/PPS to keyframes.
- Generates PAT, PMT, PTS, and PCR in MPEG-TS.
- Sends seven 188-byte TS packets per UDP datagram.
- Provides a bounded, keyframe-aware HTTP fallback queue.
- Opens only localhost ports `8765`, `8766`, and UDP destination `5600`.

## Privacy and security

- No analytics, ads, account, cloud service, or Wi-Fi server.
- No Android microphone, location, contacts, storage, or accessibility permission.
- `CAMERA` captures video; `INTERNET` is used only for the phone-local ADB tunnel.
- `FOREGROUND_SERVICE` and `FOREGROUND_SERVICE_CAMERA` allow Android to keep camera capture active while locked.
- `WAKE_LOCK` keeps the streaming thread alive while the display sleeps and is held only during an active stream.
- PC listeners bind to `127.0.0.1`, not the LAN.
- The setup script downloads Platform-Tools only from Google's HTTPS download URL.
- USB debugging grants a trusted PC powerful access to the phone. Disable it or revoke the PC authorization when you no longer need it.

## Uninstall

Uninstall **PocoCam** from Android Settings, or while the phone is connected run:

```powershell
.\.tools\platform-tools\adb.exe uninstall com.local.pococam
```

Delete the project directory to remove the Python relay and all project-local tools. Nothing is installed as a Windows service or driver.

## Known limitations

- The supplied launch/setup scripts target Windows.
- The stream must initially be started from the visible Activity; it can then continue with the phone locked.
- Some aggressive OEM battery managers may require PocoCam battery mode to be set to No restrictions.
- Available resolution/FPS pairs depend on Camera2 support for the selected lens; vendor camera apps can expose modes that third-party Camera2 apps cannot.
- External microphone alignment requires one fixed OBS sync-offset calibration.
- This is an OBS Media Source, not a native Windows webcam driver.
