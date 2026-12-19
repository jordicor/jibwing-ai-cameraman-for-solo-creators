# Try Jibwing

Jibwing is a self-hosted alpha. The Android app connects your Pocket 3 to a Python
server that you run. This is not yet a hosted, sign-in-and-go service.

## What you need

- Android 13 or newer, a Pocket 3, and either a USB data cable or Bluetooth/Wi-Fi.
- A computer or server with Python 3.11+, [uv](https://docs.astral.sh/uv/), and ffmpeg.
- An ElevenLabs account with Agents API access and your own API key for this tutorial.
  Agents supplies conversational speech recognition, the selected LLM and speech
  synthesis. You pay that account's usage; Jibwing has no subscription.
- Local speech recognition on the server to recognize the companion's name before
  opening a conversation. Setup downloads its model; it is separate from Agents.
- A trusted HTTPS/WSS route from the phone to the server. Use your own TLS certificate
  or HTTPS reverse proxy/tunnel. Only the authenticated companion endpoint belongs
  on that route; do not expose camera RTSP, ONVIF, go2rtc or local speech services.

Wi-Fi camera mode usually needs cellular Internet on the phone. USB leaves its normal
Internet Wi-Fi available. The server does not have to be in the same place as the camera.

## Install the matching release

```sh
uv tool install "jibwing @ https://github.com/jordicor/jibwing-ai-cameraman-for-solo-creators/archive/refs/tags/v0.2.1.zip"
jibwing --version
```

Jibwing v0.2.1 installs Opticnerve v0.3.0 and its pinned ai-json-cleanroom revision from GitHub.
Other Python dependencies come from the normal package index. Install the APK attached to the same Jibwing release.
The APK and server must share one protocol version (`protocol.json`); a mismatch is rejected clearly.
Pairing files contain credentials and remain valid across protocol updates while the URL and token are unchanged.

To run the server from source, clone this repository
and run `uv sync` followed by `uv run jibwing --version`.

A checkout of the Jibwing repository uses `uv sync` and `uv run jibwing ...`;
both use the same GitHub dependency pins.

## Configure the server

Run these interactively on your server:

```sh
jibwing setup --hearing
jibwing secrets set ELEVENLABS_API_KEY
```

Choose local speech recognition in hearing setup. The secret command hides the input.
Keep keys on the server, outside the checkout; never paste them into issues or chat.
The app receives a private pairing token, not your ElevenLabs API key.

To pick the assistant's voice, set `ELEVENLABS_VOICE_ID_EN`, `ELEVENLABS_VOICE_ID_ES`,
or another ElevenLabs language code in the server's configuration to give each language
its own voice ID. A language-specific setting overrides `ELEVENLABS_VOICE_ID`, which
selects one shared voice for languages without their own setting. `--voice VOICE_ID`
(or the selected provider's `OPTICNERVE_REALTIME_VOICE`) chooses one voice for the
entire conversation and takes priority over this map. Without any of these, ElevenLabs
keeps its own default voice. Choose voices your ElevenLabs account can use: an
inaccessible voice fails clearly and is not replaced silently.

The phone's fixed-language and automatic-language modes both use these settings.
A one-off phrase through another output (`voice_say`) uses the same language selection via ElevenLabs TTS;
it requires an accessible configured voice for that language or an explicit shared
voice. Normal conversation does not need a separate TTS voice setting.

Set a pet name if you want a different wake name. The AI of a fresh Jibwing profile is
called **Mochi**; an existing name or persona in the shared home takes precedence.
`OPTICNERVE_HOME` or the global `--home` option selects another data directory. The
default home is shared with the engine; recording conversations already use their
own place, separate from the house's conversations and maps.

With a TLS reverse proxy forwarding to localhost:8765, start the server:

```sh
jibwing start --gateway --provider elevenlabs \
  --public-url wss://YOUR_SERVER/session \
  --pairing-file /YOUR_PRIVATE_DIRECTORY/jibwing-pairing.json
```

Use a real directory and your actual WSS address. In PowerShell, use a single line
or backticks instead of the shell line continuations above. To terminate TLS in
Jibwing itself, add `--host 0.0.0.0 --tls-cert CERTIFICATE_FILE --tls-key PRIVATE_KEY_FILE`.
`start` is the product entry to the engine's existing `companion` command. The first
server check contacts ElevenLabs to validate the configured brain and available models.
The server creates/updates its agent and client tools as needed for conversations.

If local name recognition competes with other work on a CPU-only laptop, add
`--listening-cpu-threads 2` to your usual start command. Use `1` to leave more CPU time
for other apps. The same local Whisper model checks the name and may take longer.
For a smaller model, run `jibwing setup --hearing` and choose **Change device or model**.

Transfer the pairing file privately to the phone, then import it under **AI server**
(tap **AI server** on the main screen, or open **Settings** with the gear).
Delete shared copies after import. Export a new file only if the server URL or token changes.
For a protocol mismatch, install matching APK and server releases; there is no automatic downgrade.

## Gemini Live, OpenAI Live and Pocket visual coaching (optional)

Set `GEMINI_API_KEY` (`jibwing secrets set GEMINI_API_KEY`) or `OPENAI_API_KEY`
(`jibwing secrets set OPENAI_API_KEY`) on your server.
For a Gemini-only server, set `OPTICNERVE_REALTIME_PROVIDER=gemini` and leave
`OPTICNERVE_REALTIME_MODEL` empty for fast `gemini-4-live` turns. Leave
`OPTICNERVE_REALTIME_THINKING` empty to use each model's default.
For OpenAI Live, set `OPTICNERVE_REALTIME_PROVIDER=openai-live` (`gpt-live-1.2` by default).
To enable live WebRTC video coaching with `gpt-live-1.2`, include the `webrtc` extra in the
same server environment (`uv tool install "jibwing[webrtc] @ https://github.com/jordicor/jibwing-ai-cameraman-for-solo-creators/archive/refs/tags/v0.2.1.zip"`,
or `uv sync --inexact --extra webrtc` from a Jibwing source checkout).
Connect the Android app and open **Voice brain**. Choose **Gemini Live** or **OpenAI Live** and
a model. Try **Gemini Live 1** for turns in over 70 languages, **Gemini Live Duplex 1** for
continuous conversation optimized for English, or **GPT-Live 1.2** for full-duplex voice with
optional live WebRTC video coaching.
Gemini Live Duplex 1 may skip a camera action. Check the camera state on the phone before
relying on a spoken answer, especially when starting or stopping a take.

To receive framing advice, enable **Share camera views**, then
enable **Pocket visual coaching** before starting the conversation and calling its
name. This option uses Gemini Live or OpenAI GPT-Live 1.2 (WebRTC) for speech and vision;
it does not need an ElevenLabs account. The ElevenLabs tutorial above remains available.

The AI observes the Pocket's view at up to one frame per second (periodic stills on Gemini Live,
or a live H.264 video stream over WebRTC on GPT-Live 1.2) and can offer framing advice
without another question. Coaching pauses for phone views, pending confirmations,
requested glances (on Gemini Live), recording and disabled image sharing. During recording, pause
and say the name first for each request, including a confirmation; GPT-Live 1.2 handles named
recording requests over audio-only connections and restores live video coaching when recording
stops. Existing headset and spoken-code settings still apply to commands. The existing session
and daily time limits remain active; quiet coaching can use the full limit. End conversation
stops sharing. Usage is charged to your Google or OpenAI account.

## Use the phone's cameras (optional)

Before connecting, enable **Allow AI to use phone cameras** in **Settings** and grant Android's
camera permission. Enable **Share camera views** before starting the conversation.
The phone exposes its front and rear cameras and each camera's actual zoom range;
availability depends on what Android exposes on that device.

Ask for a quick glance ("Look through my rear camera for a moment") or change the
default ("Keep looking through my front camera at 2x"). A glance leaves the default
unchanged. A default change applies to subsequent looks in this voice session;
it does not stream video continuously. Say "Look through the Pocket again" to return.
If capture fails, the previous default stays selected. Phone photos are not mirrored
or saved by the app. Their JPEGs go through your server to your selected vision
provider under the same image-sharing permission and image budget as Pocket views.

The Pocket stays connected. Its preview, stick, recording, tracking, zoom, settings,
histogram and scene map remain Pocket controls regardless of the AI's default view.
To assess the Pocket's placement, point the phone at it; the AI cannot turn the phone
or establish a tripod's stability from a photo alone. Disconnect to change the phone
camera permission option; turning image sharing off stops new AI pictures from all sources.

## Enable person following (optional)

Framing advice and manual controls do not need enrolled face recognition. To use
consented person following, install both pinned face models first:

```sh
jibwing models fetch
```

This downloads YuNet for detection and ArcFace for matching the selected person.
The session reference stays in RAM. The ArcFace model has its own non-commercial
license ([InsightFace license](https://github.com/deepinsight/insightface#license)). This is separate
from the MIT license of the application code.

## Connect and talk

The main screen shows what **Connect Pocket** will use: the Pocket, the AI server and the
voice brain, with a missing Pocket or AI server in amber. Tap a row to set it up in **Settings**
(the gear), where the less frequent options also live. Under **App** there, **Interface: Advanced**
also lists the other Settings sections below the main controls, and **Keep screen on** (off by
default) keeps the phone from locking while Jibwing is on screen.

1. Tap **Pocket** and choose Wi-Fi or USB. For Wi-Fi, close DJI Mimo, keep the Pocket in
   Video mode and use **Find**; the app remembers the Pocket it found. Accept camera pairing
   and Android Wi-Fi prompts. For USB, select **Webcam** on the Pocket and grant USB/camera
   access when Android asks.
2. Under **AI server**, select cellular data or the phone's existing Internet route. Under
   **Conversation audio**, choose microphone and voice speaker independently; connect
   earbuds before selecting them.
3. Connect the camera. The Pocket's view stays at the top (the eye in its corner hides or
   shows it on the phone), with the stick and **Record** right under it. Choose a voice brain and enable sharing the view only when
   you want that provider to receive requested images.
4. Start conversation and call the configured name. Try a small framing request and
   inspect the result before relying on it for a recording. End conversation when
   finished; the camera connection has separate controls. Not sure what to try? Ask
   it what it can do or where a setting is: it looks up Jibwing's own guide.

Wi-Fi supports native microSD recording and ActiveTrack selection. USB currently
supports webcam preview and manual framing, without native recording or ActiveTrack
control. Requested pictures are individual stills; Pocket visual coaching separately
opts into periodic images. Moving the
tripod remains your job. Keep provider usage limits visible in your own account.

## Ask it to track an object

With the Pocket connected over Wi-Fi, select your headset under **Microphone** and
**Default voice speaker** (tap **Microphone and speaker** on the voice card), enable view
sharing with a vision-capable brain, and start a conversation. Ask, for example, "Keep tracking that horse" or "Follow the
red balloon on the left."

Under **Voice camera commands** in **Settings**, two independent options are on by default. They
apply to object tracking and changes to color, white balance, and exposure:

- **Require headset mic and output** checks both actual audio routes. Merely
  connecting earbuds is insufficient. Bluetooth cars and speakers do not qualify.
- **Confirm with a spoken code** asks, for example, "Follow the horse? Say yes,
  seven seven." Repeat it within 45 seconds. Jibwing checks a new microphone
  transcript, then takes a fresh image before selecting the object.

**After confirming, allow commands for** defaults to **Ask every time**. Choose 5, 10, 15, or 30
minutes, or 1 hour, to reuse a confirmed code for later tracking and setting commands.
The period does not restart with each command and ends with the conversation or an
audio-route change. Each individual request permits one activation attempt. This
checks access to the audio, not identity: nearby voices can give commands during an
authorized period. Use **Ask every time** in a crowd.

Change these before starting voice. Keep both on in public; disable either or both
for group play. With confirmation off, selection needs only one image and the native
tracking command. If the
object is unclear or more than one fits, the brain is instructed to ask a short
clarifying question and take a new view after your reply. It confirms success only
after the camera reports an active, visible target. No face model or gesture challenge
is needed for an object.

Selecting a new object replaces earlier tracking. A view expires after ten seconds;
latency and subject movement can prevent acquisition. Audio changes cancel a pending
confirmation. These controls reduce accidental or nearby commands; they do not
identify the speaker. Once acquired, native tracking continues until stopped,
manually overridden, or the camera session closes. Ending a voice conversation does
not stop an already authorized selection. USB does not expose this native selection.

## Build Android

Install JDK 17 and Android SDK 34. From a Jibwing checkout:

```sh
cd android
bash gradlew assembleDebug testDebugUnitTest lintDebug
```

On Windows use `gradlew.bat`. The build reads `protocol.json` at the repository root,
generated from Opticnerve's canonical contract.

Output: `android/app/build/outputs/apk/debug/app-debug.apk`. This is a debug build;
the signed APK comes with each GitHub release. The application ID is `com.acerting.jibwing`.
Import your server's pairing file and choose your audio devices in Jibwing.

The [app guide](app.md) walks through its screens, setup and audio routing. See
[the companion reference](companion.md) for camera limits, the AI's tools, consent,
usage limits and which workflows have actually been tested with hardware.

## Other engine capabilities

All engine commands remain available. Web search for Claude and GPT uses a ChatGPT
plan signed in on the server: run `jibwing chatgpt login` once there, and it opens
the sign-in page in a browser on that computer. Gemini and Grok search the web on their own.

Other optional Python libraries stay optional: for an advanced path, add the
corresponding engine extra to the same tool environment, for example:

```sh
uv tool install "jibwing @ https://github.com/jordicor/jibwing-ai-cameraman-for-solo-creators/archive/refs/tags/v0.2.1.zip" \
  --with "opticnerve[mcp] @ https://github.com/jordicor/opticnerve/archive/refs/tags/v0.3.0.zip"
```

The dependency must match the product profile's engine version. See the engine's
[extras](https://github.com/jordicor/opticnerve/blob/main/pyproject.toml) and the
specific feature guide. The Android gateway tutorial does not need Tapo RTSP credentials;
the shared `doctor` command also diagnoses direct LAN cameras and may report those missing.
