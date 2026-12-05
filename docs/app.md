# The Android app

Jibwing's phone app connects the Pocket 3 to the Opticnerve companion server
([companion reference](companion.md)). Build it from this repository with JDK 17 and Android SDK 34:

```powershell
cd android
.\gradlew.bat assembleDebug testDebugUnitTest lintDebug
```

`protocol.json` beside `android/` names the wire protocol; Gradle uses it to require a matching server.
The APK is written to `app/build/outputs/apk/debug/app-debug.apk`. Android 13 or
newer is required. Install it on your own phone and grant the permissions requested
for your selected connection.

The main screen keeps what each session needs: before connecting, a summary of the Pocket,
the AI server and the voice brain that **Connect Pocket** will use (a missing Pocket or server in amber);
during a session, the Pocket's view fixed at the top with the stick and **Record** right under
it, then the conversation. Everything else is under **Settings** (the gear; back returns):
the Pocket and AI server sections (only while disconnected), conversation audio, AI, voice
camera commands, phone cameras, and the app's own options. **Interface: Advanced** also
lists those sections, except the app's own options, below the main controls, as one long page. **Keep screen on** (off by
default) keeps the phone from dimming and locking while Jibwing is on screen; the power
button still locks it. The app's screens follow the phone's language: English, Spanish, Japanese,
Korean or German (`res/values-*`), and English for any other language, unless Android's per-app language
setting picks one of them for Jibwing (`res/xml/locales_config.xml`); the AI language is a separate setting.
Error details that come from the server or from Android stay in English. Then:

1. In **Settings**, under **AI server**, choose **Import pairing file**. It is retained privately
   for the next session; **Enter server details manually** is the alternative.
2. Under **Pocket**, pick **Wi-Fi** or **USB cable**. For Wi-Fi, choose **Find**,
   keep the Pocket in Video mode, leave USB Webcam mode, and close DJI Mimo. Accept
   the Pocket's OSMO pairing prompt and Android's Wi-Fi prompt if they appear. For
   USB, use a short data cable, select **Webcam** on the Pocket, and approve camera
   permission and USB access for this app. No Bluetooth discovery is needed for USB.
3. Under **AI server**, leave **Use cellular data** on to use a data SIM/eSIM. With USB, turn it off to
   use the phone's existing Internet Wi-Fi instead.
4. Choose **Microphone** and **Default voice speaker** independently under
   **Conversation audio** (during a session, **Microphone and speaker** on the voice card opens it).
   Bluetooth devices must be connected before selecting
   their microphone or speaker. For USB, choose the
   phone or a headset explicitly: the Pocket's USB playback endpoint has not
   produced usable speaker audio in the device tests.
5. Back on the main screen, **Connect Pocket**. The monitor shows the picture with thirds guides and, over
   Wi-Fi, the recording state, card time left and battery. Then **Start
   conversation**. **Share camera views** starts off; turn it on before starting
   to allow requested stills.

The camera card has an on-screen stick: hold or drag away from the middle and the
gimbal turns continuously, faster the farther the finger goes (from this phone, without
a round trip to the server); a quick tap toward a side takes a step of about five
degrees, and a tap in the middle stops it. Turning it ends a move the model was making.

When visible, the monitor refreshes about once a second over USB and Wi-Fi;
**Refresh view** also requests a new still. Debug builds include a
`ScreenPreviewActivity` that draws fixed screen states without a camera or server:
`adb shell am start -n com.acerting.jibwing/.ScreenPreviewActivity --es state talking`
(`setup`, `settings`, `connecting`, `ready`, `hidden`, `listening`, `talking`, `usb`); add
`--es orientation landscape` for the layout of a window wider than tall.

The app remembers the selected USB/Wi-Fi mode, the Pocket found or typed, the Internet-route
choice, independent audio selections, the interface and **Keep screen on**, but never
reconnects automatically. Disconnecting clears the preview
instead of presenting an old image as live. A saved audio device that is no longer
available is shown as disconnected; select another device explicitly.

### Independent conversation audio

The microphone and default speaker selectors are available before connection and
during a session. Changes during a conversation take effect only after Android
reports the requested active devices. Unsupported combinations or a disconnected
selected device stop voice with an explanation; they do not silently move speech
to another speaker. Device names can appear more than once when Bluetooth exposes
separate call, LE, and media endpoints.

The AI can check and change these choices with its voice tools; the
[companion reference](companion.md#conversation-audio-tools) describes them.

On the Galaxy S25 Ultra, bounded real-device tests confirmed independent phone
microphone/speaker/earpiece combinations, phone microphone to Buds, Buds microphone
to phone speaker/earpiece, and Buds microphone to an Echo Show A2DP output. The last
combinations are Android route confirmations, not voice-quality assessments.
The production audio class also passed temporary-output restoration, cancellation,
and microphone switching.

In wireless mode, the Android app binds camera sockets to the camera's Wi-Fi and server sockets to
the Internet network. It does not change the process-wide default network. An
ordinary phone hotspot does not replace the need for these two independent routes.
Some phones support two concurrent Wi-Fi station connections, but not all do.
The tested S22 Ultra SM-S908B reports that it cannot keep Internet Wi-Fi while
using a local-only Pocket Wi-Fi connection; without a data SIM it needs another
independent Internet interface. The app rejects that impossible Wi-Fi-only setup.
A USB camera connection avoids this conflict: a SIM-less phone can use Internet
Wi-Fi, including another phone's hotspot. This USB/hotspot combination has not yet
been tested on the S22.

A foreground service and visible notification maintain an active session.
The notification's Stop action closes it.
