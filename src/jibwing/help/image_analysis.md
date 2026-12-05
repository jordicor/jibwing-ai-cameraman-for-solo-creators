---
id: image_analysis
title: Measuring the picture: histogram, exposure and sharpness
keywords: histogram, measure, exposure, too bright, too dark, overexposed, underexposed, highlights, shadows, clipping, burned, contrast, brightness, sharp, sharpness, focus, blur, face too dark, backlight, analysis, statistics
related: camera_settings, share_camera_views, framing_and_moves
last_reviewed: 2026-12-03
---

## Short answer

With image sharing on and a brain that can see, over Wi-Fi or USB, the AI can measure a fresh Pocket
preview on the server instead of only eyeballing it: luma and RGB histograms, brightness percentiles, the share of near-black and near-white pixels, a 3-by-3
brightness grid and edge (sharpness) scores. It can also measure one region, such as your face, and compare
two pictures taken a few seconds apart.

## Examples

- "Is my face too dark against the window?" (it measures a box around the face and the background).
- "Are the highlights burning in the sky?"
- "Which part of the frame is brightest?"
- "Did that change make it brighter?" (a second measurement within three seconds shows the change).

## Limits

- These measurements come from the compressed preview, not the camera sensor or the recorded 10-bit file.
  Near-white pixels in the preview do not prove lost highlights in the recording, and edge scores do not
  prove correct focus.
- Over Wi-Fi it reads the real camera settings before interpreting a flat-looking D-Log M picture; over
  USB the settings cannot be read, so a flat look is not judged as underexposure without knowing the profile.
- A region is a box the AI chooses, not person identification.
- The measured frame is kept in memory for at most ten seconds and is dropped when the view changes.
- The numbers are computed locally, without another request to the AI provider.
