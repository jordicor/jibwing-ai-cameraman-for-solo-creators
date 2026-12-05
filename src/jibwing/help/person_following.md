---
id: person_following
title: Following a person who agrees to it
keywords: follow me, follow person, track me, keep me in frame, walk, face, finger, gesture, challenge, consent, resume following, follow him, follow her, follow them, people
related: object_tracking, selfie_tracking, voice_command_security, privacy_and_data
last_reviewed: 2026-12-03
---

## Short answer

Over Wi-Fi, ask "follow me". The AI says a random number from 1 to 10; the person who wants to be followed
shows it with their fingers. The AI finds that person, asks them to hold still briefly, and hands them to the
Pocket's ActiveTrack. Later, "follow me again" finds the same person in a fresh picture without another
gesture.

## How it works

- The finger gesture picks the willing person: nobody is followed without showing it.
- After the gesture, the server keeps one face reference of that person only in memory, for this
  conversation, without a name. It is deleted when the conversation ends and never written to disk.
- To resume, the server finds that face locally in a new picture and selects it. A missing or doubtful match
  fails rather than following someone else.
- A new "follow me" with a new gesture replaces the previous person.

## Requirements

- Wi-Fi connection, image sharing on, and a brain that can see.
- The face models installed on the server (the owner runs jibwing models fetch once).
- A clear face, large enough and looking toward the camera, when starting or resuming.
- If the number would play on a speaker, the AI may offer to switch to the earbuds first so only the right
  person hears it.

## Notes

This is a practical way to find the requester, not identity verification, and it checks the start of
following, not every moment of it.
