# PANDA-ASR Consented Tenglish Recording Plan

Because no verifiable, permissively licensed open-source **Telugu-English code-mixed (`te-tenglish`) voice-command** corpus exists, Tenglish acoustic data must be collected with explicit informed consent rather than scraped from public media or synthesized without speaker permission.

## 1. Informed Consent & Privacy Rules
- Every participant signs/records an explicit consent form explaining:
  - Purpose: offline voice-command recognition in P.A.N.D.A.
  - Zero cloud upload / zero commercial resale of raw voice identity.
  - Right to withdraw and delete their recordings before model training.
- **No PII**: Audio files and transcripts use opaque speaker IDs (e.g., `spk_te_001`), never real names, phone numbers, or contact lists.
- **No raw training audio in app**: Only quantized model weights are shipped in release artifacts.

## 2. Speaker & Acoustic Coverage Target
- **Speakers**: 20–50 consented speakers across Telangana and Andhra Pradesh accents, balanced across gender and age groups.
- **Utterances per speaker**: ~300 utterances covering:
  - Core P.A.N.D.A. commands (`packs/te_tenglish/commands_tenglish.json` & `packs/te/commands_te.json`)
  - Natural phrasing variations, filler words (`anna`, `konchem`, `cheyyi`), and app/contact slots (using synthetic/placeholder names, never real contacts)
  - Quiet indoor + realistic ambient noise conditions
- **Audio format**: `16 kHz`, `16-bit signed PCM`, `mono` WAV (`AudioConstants`).

## 3. Speaker-Disjoint Split & Anti-Leakage Policy
- Split strictly by `speaker_id`: **80% train / 10% dev / 10% test**.
- Enforced invariant (`AsrEvaluator.hasSpeakerLeakage(trainSpeakers, testSpeakers) == false`): no test speaker may appear in train or dev.
- Report WER, CER, and command-intent accuracy separately for `en-in`, `hi`, `hi-hinglish`, `te`, and `te-tenglish`.
