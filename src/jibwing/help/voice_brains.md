---
id: voice_brains
title: Choosing the voice brain (Claude, GPT, Gemini and others)
keywords: brain, model, voice brain, llm, ai model, claude, opus, sonnet, gpt, gpt-live, openai, gemini, duplex, elevenlabs, agent, xai, qwen, change model, voice only, which ai
related: conversation, share_camera_views, visual_coaching
last_reviewed: 2026-12-18
---

## Short answer

The Voice brain picker on the main screen chooses which AI talks with you in the next conversation. The
phone remembers the choice. The options come from the owner's server: Gemini Live and OpenAI Live when their
keys are set up, and ElevenLabs Agent, which can run models from Claude, GPT, Gemini, Qwen and others.

## How to

1. Before Start conversation, tap Voice brain.
2. Choose the family, such as OpenAI Live, Gemini Live or ElevenLabs Agent. For OpenAI Live or Gemini Live,
   choose a model next. For ElevenLabs Agent, choose the model's provider and then the model.
3. Start the conversation. The picker is locked from Start conversation until End conversation (also while
   it waits for its name after a goodbye): tap End conversation, choose another brain, then start again.

## Notes

- A model marked voice only cannot see pictures: Share camera views is not offered with it, and abilities
  that need images (looking, tracking selection, measurements of the picture) are unavailable.
- Under OpenAI Live, GPT-Live 1.2 offers full-duplex voice and, when the server has WebRTC enabled,
  Pocket visual coaching with live video. GPT-Live 1.1 offers full-duplex voice with on-demand stills.
- Under Gemini Live, Gemini 4 Live offers fast turns, Gemini Live 1 supports turns in more than 70 languages,
  and Gemini Live Duplex 1 listens while speaking and is optimized for English (it may skip a camera action;
  check the actual camera state on the phone before relying on a spoken answer).
- Pocket visual coaching is supported by the three Gemini Live models and by GPT-Live 1.2 (when the server
  has WebRTC enabled). A Gemini or GPT model under ElevenLabs Agent does not offer that option.
- The list is learned on the first connection to the server; before that, the picker asks to connect once.
  The server reads the available ElevenLabs models once when it starts.
- Each brain bills the owner's own account with that provider.
