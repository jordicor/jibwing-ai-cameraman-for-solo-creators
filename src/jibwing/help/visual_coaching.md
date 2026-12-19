---
id: visual_coaching
title: Pocket visual coaching with Gemini Live and GPT-Live 1.2
keywords: coaching, visual coaching, proactive, tips, advice without asking, gemini, gemini live, openai, gpt-live, gpt-live 1.2, webrtc, watch, continuous, video, director
related: share_camera_views, voice_brains, framing_and_moves
last_reviewed: 2026-12-18
---

## Short answer

With a compatible Gemini Live voice or OpenAI GPT-Live 1.2 (when the server has WebRTC enabled), Pocket visual
coaching lets the AI watch the Pocket's view (up to one frame per second) after you call its name and offer
short framing tips when the scene changes, without being asked. Turn on Share camera views, then Pocket
visual coaching, before Start conversation.

## How to

1. Under Voice brain, choose Gemini Live (Gemini 4 Live, Gemini Live 1 or Gemini Live Duplex 1) or OpenAI Live
   (GPT-Live 1.2, when WebRTC is installed on the server).
2. Turn on Share camera views, then Pocket visual coaching.
3. Start conversation and say the name.

## Notes

- Models under ElevenLabs Agent and GPT-Live 1.1 cannot use this switch.
- Coaching pauses during recording or tool work, while a spoken confirmation, tracking view or (on Gemini Live)
  requested glance is pending, when image sharing is off and while a phone camera is the default view. Phone
  cameras are used only on request.
- Gemini Live Duplex 1 and GPT-Live 1.2 can keep observing while they speak. Gemini 4 Live and Gemini Live 1
  pause during playback.
- During recording, GPT-Live 1.2 stops live video and handles named recording requests over audio-only
  connections, then restores live video coaching when recording stops.
- Silence does not close a coached conversation: it stays open until End conversation or a time limit, and it
  uses more provider usage than occasional stills. End conversation stops it without disconnecting the
  Pocket or stopping a recording.
- The AI offers advice; what it sees is never treated as a request to act. Ongoing following is done by the
  Pocket's own ActiveTrack, not by coaching.
- Live coaching has not had a full real-world acceptance test yet.
