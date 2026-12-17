# Jibwing — AI cameraman for solo creators

**Your camera crew. Even when you're filming alone.**

**English** · [Español](README.es.md) · [日本語](README.ja.md) · [한국어](README.ko.md) · [Deutsch](README.de.md)

[![Claudia films solo on a rooftop: her AI suggests half a step into the light, zooms to 2x and starts recording](docs/images/jibwing-rooftop.webp)](https://youtu.be/0fi3qzldwiQ)

When you film yourself, you're standing in the one place where you can't judge the shot. Jibwing puts an AI behind the camera for you. It looks through your DJI Osmo Pocket 3 while you talk to it through your earbuds, and the conversation carries on as you take your mark. You can ask how the light falls on your face, and a minute later have it tilt up a little and start recording.

The AI is a frontier model you choose: Claude, Gemini, GPT or Grok. You talk to it like you'd talk to someone on your crew, about the shot or about anything else, and there are no commands to learn.

Jibwing is an Android app plus a small server you run yourself. It's free and open source under the MIT license, and it uses your own AI account, so you pay the provider directly for what you use.

## See it in action

| <a href="https://youtu.be/0fi3qzldwiQ"><img src="docs/images/ad-rooftop.jpg" width="230" alt="One-woman crew: Claudia films alone on a rooftop"></a> | <a href="https://youtu.be/0EyBk-kMTGQ"><img src="docs/images/ad-scout.jpg" width="230" alt="Where should I film? Claudia scouts a park with her AI"></a> | <a href="https://youtube.com/shorts/C7TV2X1HXIY"><img src="docs/images/ad-whisper.jpg" height="129" alt="Shhh... Claudia whispers to her AI in a library"></a> |
| --- | --- | --- |
| **On the rooftop** (0:29). Mochi suggests half a step into the light. Claudia asks for 2x and for recording, and Mochi confirms the take was saved. | **Scouting a quiet spot** (0:54). They try a backlit bench, a noisy fountain and some quieter steps. Before following her, Mochi asks her to hold up four fingers. | **A whisper in the library** (0:15). From across the room, Claudia whispers "Mochi... closer" into her earbuds. The frame tightens and only she hears the answer. |

Mochi is the assistant's name in these videos. You give yours any name and call it by that name.

### Are We Rolling?

<a href="https://youtu.be/SBn1annhzdc"><img src="docs/images/are-we-rolling.jpg" width="720" alt="Are We Rolling? Claudia's music video"></a>

Claudia also got a song out of it. [**Are We Rolling?**](https://youtu.be/SBn1annhzdc) (2:54) is her full music video, filmed on her own on a rooftop at dusk, down a Seoul alley and a Tokyo side street at night, in a park and in a library. Stay for the pigeons.

## What it can do

Jibwing connects the model to the camera, the microphones and the phone. The model does its own thinking, so it can discuss your script, reason about a scene, answer a question that has nothing to do with filming or look something up on the web. When it needs to act, it uses Jibwing's tools: it takes a fresh look, measures the picture or the sound, moves the Pocket, starts recording, and reads the result back before telling you it worked.

### A real conversation

Call it by name, interrupt it mid-sentence and follow up as you would with a person. You can spend ten minutes on your intro and then say "okay, a bit closer and roll" without changing modes. Ask it to remember a note about the location and it will still have it next time. It also knows the app: ask what it can do or where a setting is, and it answers from Jibwing's own guide in your language.

### It measures the shot

"How's the light on my face?" It grabs a fresh frame from the Pocket and measures it: RGB and luminance histograms, how much of the image sits in shadows or highlights, brightness across a 3x3 grid and edge detail. It can compare your face with the background to explain why a backlit spot doesn't work, and then suggest where to stand.

### It listens to the location

"How noisy is it here?" It records 30 seconds of ambient sound, or 60 if the noise comes and goes, and optionally a sample of your voice. It reports level, peaks and frequency bands, and tells you which microphone it measured. The analysis runs on your server. Compare the fountain and the staircase with numbers before you pick one.

### It runs the Pocket 3

Pan, tilt, zoom and stop. Over Wi-Fi it starts and stops the Pocket's own recording to the microSD card, checks that the camera really is recording, and later confirms the take was saved. While the Pocket is recording, the assistant steps back so your narration stays out of the conversation, and wakes only when you pause and call its name. It reads and changes settings such as exposure and white balance, then reads them back to confirm the change. If the framing could be better, it either moves the camera itself or asks you to move, because it knows the Pocket can turn, tilt and zoom but can't move the tripod. With the Pocket connected by USB as a webcam you get the preview, pan, tilt and manual framing.

### It follows the person who asked

Before turning on ActiveTrack, it asks you to hold up a random number of fingers so it knows who to follow. It keeps a face reference for that session only, and once the Pocket locks on, it checks a new frame: one face in the tracking box, and the right one. If that check fails, it stops tracking. "Follow me again" picks you back up. To track an object ("keep tracking that red balloon"), it finds it in a fresh view and asks you to confirm with a spoken two-digit code.

### It scouts the scene and finds a shot again

With the tripod still, the Pocket can sweep about 240 degrees in six views, return to where it started and keep a map of the scene for the session. Later, "go back to the steps" turns it there, and it takes a new look to check the framing. If you turn on suggestion pictures on the server, it can also make a picture of a suggested pose or composition from the current view and show it on your phone, where a tap shrinks it into a corner to compare with the live shot.

### You choose how it hears, speaks and sees

The microphone and the AI's voice output are separate choices. Use your earbuds for both and nobody else hears it. Directing friends at a meetup? Put its voice on the phone speaker so it can tell everyone where to stand, while you keep talking to it through your earbuds. You can also ask it to switch during the conversation.

Besides the Pocket, it can look through the phone's front or rear camera when you allow it. Show it the surroundings with your phone while the Pocket holds the shot. With Gemini Live you can choose fast turns, 70+ languages with optional reasoning, or continuous duplex conversation, and turn on visual coaching: the AI receives up to one Pocket frame per second (even while speaking in duplex mode) and speaks up on its own when it sees something worth fixing.

## How it works

```mermaid
flowchart LR
    pocket["DJI Osmo Pocket 3"] <-->|"Wi-Fi + Bluetooth, or USB"| phone["Android phone<br/>Jibwing app"]
    earbuds["Your earbuds"] <-->|"voice"| phone
    phone <-->|"secure WebSocket"| server["Your server<br/>Jibwing + Opticnerve"]
    server <-->|"your API key"| ai["AI provider you choose<br/>Claude, Gemini, GPT, Grok"]
```

The app drives the Pocket and carries the conversation audio. Your server holds the API keys, recognizes the assistant's name before it opens a conversation, runs the picture and sound measurements, and talks to the AI provider. The phone only gets a pairing token. The Pocket records your video to its own microSD card.

## Your data

Jibwing has no account and no cloud service of its own: it runs on your phone and your server. To talk with you and see the shot, Jibwing sends the audio, the frames and the prompts it needs to the AI provider you picked, under your account. Recognizing its name and matching a face for following happen on your server, and the face reference is kept in memory for that session only.

## Get started

**What you need**

- An Android 13+ phone. There's no iOS app.
- A DJI Osmo Pocket 3.
- A computer or server you run, with Python 3.11+, [uv](https://docs.astral.sh/uv/) and ffmpeg. The phone reaches it through a trusted HTTPS/WSS address: your own certificate, a reverse proxy or a tunnel.
- An AI provider account. The guide uses ElevenLabs Agents, which covers listening, the model (Claude by default) and the voice with one key. Gemini Live and OpenAI Realtime work too, and so does xAI, though Grok can't see images. Gemini and Grok search the web on their own; Claude and GPT search through a ChatGPT plan signed in on your server with `jibwing chatgpt login`.

Jibwing itself is free. Your AI provider bills you for your usage. Setting up the server takes some work today, and a plug-and-play hosted option may come later for people who'd rather skip it. Self-hosting gives you everything Jibwing does.

Tested with Galaxy S25 Ultra and Galaxy S22 Ultra phones, a DJI Osmo Pocket 3 and Galaxy Buds3 Pro.

**Install**

Install the server and its engine from the release:

```sh
uv tool install "jibwing @ https://github.com/jordicor/jibwing-ai-cameraman-for-solo-creators/archive/refs/tags/v0.2.1.zip"
```

Then install the APK from the same [GitHub release](https://github.com/jordicor/jibwing-ai-cameraman-for-solo-creators/releases) on your phone. With the HTTPS/WSS route in place, configure and start the server (replace the address and the file path):

```sh
jibwing setup --hearing                 # local recognition of the assistant's name
jibwing secrets set ELEVENLABS_API_KEY  # asks for the key with hidden input
jibwing models fetch                    # face models, only needed for person following
jibwing start --gateway --provider elevenlabs --public-url wss://YOUR_SERVER/session --pairing-file /YOUR_PRIVATE_DIRECTORY/jibwing-pairing.json
```

Import the pairing file in the app, connect the Pocket, start a conversation and say the assistant's name. The [getting-started guide](docs/getting-started.md) covers each step, including the secure route and the other providers.

## Documentation

- [Getting started](docs/getting-started.md): server, secure gateway, ElevenLabs agent and Android build.
- [The Android app](docs/app.md): its screens, setup and audio routing.
- [Companion reference](docs/companion.md): the conversation, its providers and the AI's tools.

Jibwing is a small Python package pinned to Opticnerve v0.3.0, plus the Android app. [Opticnerve](https://github.com/jordicor/opticnerve) is the open engine that connects camera eyes to AI brains, and [MyCamIsAlive](https://github.com/jordicor/mycamisalive) uses it for home cameras. Nothing in the engine is locked away.

## License and contributing

MIT. Models and third-party dependencies keep their own licenses: the ArcFace face model used for person following is licensed for non-commercial use only. Jibwing is an independent project, not affiliated with or endorsed by DJI. DJI, Osmo and ActiveTrack are trademarks of SZ DJI Technology Co., Ltd., and other product names belong to their owners.

Bugs, ideas and reports from real shoots are welcome in [issues](https://github.com/jordicor/jibwing-ai-cameraman-for-solo-creators/issues), and so are pull requests.

## Who's behind it

**An OjoCentauri lab.** OjoCentauri is the AI division of Acerting Art Inc., based in Florida. Jibwing is built by [Jordi Cor](https://jordicor.com).

Jordi records sound outdoors, usually alone, with a Neumann KU100 binaural head and cinema cameras. That's the work behind Acerting Art on YouTube (433K subscribers, 318M+ views). He's also a former YouTube Certified consultant who worked with more than 30 channels, FC Barcelona among them. Jibwing is the film crew he never had.

Follow the build: [YouTube](https://youtube.com/@JordiCor) · [LinkedIn](https://www.linkedin.com/in/jordicor/) · [X](https://x.com/jordicor)

More from the lab: [GranSabio](https://gransabio.jordicor.com), plus Aurvek, Axiotheon, KatariShoji and Atagia at [jordicor.com](https://jordicor.com).
