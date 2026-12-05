---
id: camera_settings
title: Reading and changing the Pocket's settings
keywords: settings, exposure, iso, shutter, shutter speed, white balance, kelvin, color profile, d-log m, dlog, hlg, normal, ev, exposure compensation, brighter, darker, manual, auto, focus, format, resolution, fps, frame rate
related: image_analysis, voice_command_security, recording, zoom
last_reviewed: 2026-12-03
---

## Short answer

Over Wi-Fi the AI can read the Pocket's current settings (color profile, auto or manual exposure, ISO,
shutter, exposure compensation, white balance, focus mode, video format and orientation) and change some of
them when you ask: "set white balance to 5600", "switch to D-Log M", "make it a third of a stop darker".

## What it can change

- Color profile: Normal, HLG or D-Log M.
- White balance: auto, or 2000 K to 10000 K in 100 K steps.
- Exposure mode: auto or manual.
- ISO (manual exposure): auto, 50, 100, 200, 400, 800, 1600, 3200, 6400.
- Shutter (manual exposure): supported speeds such as 1/60, 1/120, 1/500, never longer than one frame.
- Exposure compensation (auto exposure): -3 to +3 EV in thirds.

## Notes

- Changes need normal Video mode with recording stopped and saving complete. The AI reads each value back
  before saying it changed, and the values stay on the Pocket.
- It never changes another setting, switches exposure mode or stops a recording to make a request work.
- Changes follow the Voice camera commands options: with the spoken code on, it asks you to repeat a code.
- Format, frame rate and focus are read-only for now. USB does not expose these settings.
- D-Log M looks flat on purpose; the AI checks the real settings before judging such a picture.

## Ideas

- "Is my exposure right? Measure it and suggest a change."
- "Lock the white balance at 5600 so it doesn't shift."
