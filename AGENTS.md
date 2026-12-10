# Jibwing development

Read [README.md](README.md) and [the setup guide](docs/getting-started.md).
This repository owns the product package, its profile, the AI's guide to the app and the Android app.
Shared camera, voice, perception and memory code lives in
[Opticnerve](https://github.com/jordicor/opticnerve); change it there instead of copying it here.

- Use US English in code, strings and comments. Fail fast with actionable errors.
- Preserve existing functionality; do not add compatibility shims or silent fallbacks.
- Never put credentials, pairing tokens, user configuration or recordings in Git.
- Physical camera movement, listening and sound require the owner's informed consent.
- The package imports only `opticnerve.products` from the engine. Jibwing's name, persona, AI instructions
  and app languages (`app_languages`) live in `src/jibwing/profile.json`; what the AI knows of the app's
  screens and menus lives in `src/jibwing/help/`. None of it goes into the engine.
- Keep the pinned engine dependency and profile engine_version in agreement, and the profile, package
  and Android `versionName` versions equal.
- Tests: `uv run python -m unittest discover -s tests`.
- Run `jibwing --version` and `jibwing start --help` for safe launcher checks.
- `src/jibwing/help/` is the guide the AI looks up with `app_help`: English Markdown articles with a small
  header (Opticnerve validates functional fields at startup; product tests check editorial dates). Update it when asked, or after a
  very notable change to the app or to what the AI can do, not after every small tweak; set `last_reviewed`
  on the articles you touch.
- Android: `cd android` then `bash gradlew assembleDebug testDebugUnitTest lintDebug`. This builds without touching hardware.

MIT covers this code; preserve third-party notices. Real-device tests and simulated
checks must be reported separately. Never claim an untested recording or conversation works.
