---
id: ai_server
title: The AI server: pairing and Internet route
keywords: server, ai server, pairing, pairing file, import, token, forget, manual, url, cellular, mobile data, internet, route, self-hosted
related: connect_pocket, troubleshooting, privacy_and_data
last_reviewed: 2026-12-09
---

## Short answer

Jibwing's AI runs on a server you own. The phone joins it with a private pairing file: in Settings, under
AI server, choose Import pairing file (or Enter server details manually). Use cellular data turns on the
phone's mobile data for the server, which is what Wi-Fi camera mode usually needs.

## Steps

1. On the server, the owner starts Jibwing with a pairing file and sends that file privately to the phone.
2. On the phone, tap the AI server row (or Settings, AI server) and choose Import pairing file.
   Delete any shared copy of the file afterwards.
3. Leave Use cellular data on with a data SIM. With USB you can turn it off to use the phone's Internet Wi-Fi.
4. Forget, under AI server, removes the saved pairing; it is available while disconnected.

## Notes

- The pairing token gives access to the companion: never share it in a chat, issue or repository.
  Provider API keys stay on the server; the phone never receives them.
- The AI server section is shown only while the Pocket is disconnected.
- The app and server must use the same protocol. For a version error, install matching releases.
  Keep the pairing file unless the server URL or token changes; it does not expire on a protocol update.
- Over Wi-Fi camera mode, many phones cannot keep Internet Wi-Fi at the same time, so the app refuses a
  Wi-Fi-only setup without another Internet route.
