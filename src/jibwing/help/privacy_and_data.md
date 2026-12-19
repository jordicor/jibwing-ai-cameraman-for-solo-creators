---
id: privacy_and_data
title: Privacy and data use
keywords: privacy, data, private, what is sent, cloud, upload, saved, stored, face, recording, listen, eavesdrop, mobile data, data usage, megabytes, battery, consent, who can hear
related: share_camera_views, person_following, memory, ai_server
last_reviewed: 2026-12-18
---

## Short answer

Jibwing runs on the phone and the owner's own server; there is no Jibwing cloud or account. To talk and
see, it sends the conversation audio, the stills it is allowed to take and its instructions to the AI
provider the owner chose, under the owner's account.

## What goes where

- Waiting for the name: the phone streams microphone audio to the owner's server, which recognizes the
  name locally; that audio is not sent to the AI provider.
- During a conversation: microphone audio goes to the chosen provider. Pictures go only with Share camera
  views on: one opening still when the conversation starts, single stills on request, or up to one frame per
  second with Pocket visual coaching (periodic stills on Gemini Live, or live WebRTC video on GPT-Live 1.2).
- The Pocket's live preview stays on the phone; phone camera photos are not saved.
- A followed person's face reference stays in the server's memory for that conversation only.
- Sound checks keep measurements, not audio. The scene map lasts at most 15 minutes in server memory.
- Facts the AI was asked to remember stay on the owner's server.

## Data and battery

- Continuous voice in both directions is roughly 290 MB per hour before stills and network overhead;
  actual use depends on how much the AI speaks.
- The Pocket keeps producing its local preview; no low-power mode is available yet, and battery savings
  have not been measured.

## Consent

Tell people nearby when the AI is listening or looking. The AI does not identify strangers or keep
identifying information about them.
