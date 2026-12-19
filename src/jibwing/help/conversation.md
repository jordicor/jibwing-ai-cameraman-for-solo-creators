---
id: conversation
title: Talking to the AI: start, interrupt, end and time limits
keywords: conversation, talk, start conversation, end conversation, name, wake word, call, listen, interrupt, goodbye, idle, time limit, minutes, budget, daily, cost, paid, voice ended, silence
related: voice_brains, audio_routes, share_camera_views, troubleshooting
last_reviewed: 2026-12-18
---

## Short answer

After Connect Pocket, tap Start conversation and say the AI's name. Then talk naturally across turns
without repeating the name. Speak up to interrupt. Full-duplex models (Gemini Live Duplex 1 and GPT-Live)
listen while speaking and decide when to yield. Say goodbye to finish:
it goes back to waiting for its name. Tap End conversation to stop listening altogether until you tap
Start conversation again. Waiting for the name costs nothing: the paid voice starts only when the name
is heard.

While the Pocket is recording to its card, start each request with the AI's name, for example
"Mochi, tilt up." Give it a short pause before the name. The server checks the start of the phrase
locally. Only the addressed phrase goes to the voice provider. After the reply, the paid connection
closes and local listening resumes. Stopping the recording restores an ongoing conversation with
its earlier context. Ending voice on the phone still stops listening completely.

On a busy laptop running Whisper on its CPU, the server owner can add
`--listening-cpu-threads 2` or `--listening-cpu-threads 1` to the start command.
This leaves CPU time for other apps and can make name checks slower. The phone still
sends mono audio to the owner's server. The selected AI voice and the recording are unaffected.

## How it behaves

- The name is recognized on the owner's server, not by the voice provider. Audio heard while waiting is
  not sent to the cloud provider.
- Once open, it answers what is meant for it and stays quiet when people talk to each other, take a call
  or ask someone nearby for help. If unsure, it asks briefly whether you mean it.
- It is asked to avoid unsolicited comments unless Pocket visual coaching is on. Duplex may resume
  speaking after a pause while it works on your request.
- Open-ended chat is welcome: discuss a script, plan a scene, think aloud, tell stories.

## Time limits

- Each camera connection has a budget of connected voice minutes shared by all its conversations
  (10 minutes by default; the owner sets it on the server with --max-minutes).
- A conversation closes after a stretch of silence (90 seconds by default, --idle-timeout), except with
  Pocket visual coaching on: then it stays open until you end it or a time limit is reached.
- A daily limit of voice minutes also applies (60 by default, OPTICNERVE_REALTIME_DAILY_MINUTES).
- Provider usage is billed to the owner's own account.

## When the voice ends by itself

A provider error, a phone call, another app taking the audio, a disconnected headset or a time limit ends
only the voice. The phone shows why, the camera stays connected and a recording keeps running; Start
conversation opens a new voice. A provider-requested connection change can continue the same
conversation. A failed connection is never retried automatically.
