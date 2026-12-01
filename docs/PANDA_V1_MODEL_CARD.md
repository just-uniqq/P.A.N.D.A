# PANDA-v1 Intent & Offline Voice Model Card

- **Artifact Name**: `PANDA-v1` (Local Intent Classifier + Deterministic Guard + Vosk Offline ASR Fallback)
- **Intent Model Architecture**: Pure-Kotlin TF-IDF (word + DoubleMetaphone phonetic + 2..3-char n-gram) nearest-centroid cosine similarity (`IntentClassifier.kt`), fronted by `OperationGuard` and `registry_v2.json`.
- **Acoustic Fallback (Current)**:
  - `vosk-model-small-en-us-0.15` (Alpha Cephei Inc., Apache-2.0, ~40 MB)
  - `vosk-model-small-en-in-0.4` (Alpha Cephei Inc., Apache-2.0, ~40 MB)
  - `vosk-model-small-hi-0.22` (Alpha Cephei Inc., Apache-2.0, ~42 MB)
- **Intent Model Size**: ~12 KB in-memory centroids / ~18 KB serialized JSON (`intent_classifier_model.json`).
- **Training Data**:
  - Text paraphrases: `data/paraphrases/paraphrases_v1.json` + bundled pack JSONs (`en`, `hi`, `hi_hinglish`, `te`, `te_tenglish`).
  - Real audio corpus: `data/audio_manifest_v1.json` (currently empty; awaiting consented speaker recordings and gated VAANI/Common Voice downloads).
- **Measured Metrics (Current)**:
  - Text-to-intent benchmark (`IntentClassifierBenchmarkTest`, 160 synthetic/mishearing phrases): previously measured at 95.6% standalone accuracy in `docs/LIMITATIONS.md`; `< 0.05 ms` inference latency (`docs/BENCHMARKS.md`).
  - Real-audio WER/CER by accent/speech variety (`en-gb`, `en-us`, `en-in`, `te-telangana`, `te-coastal`, `te-tenglish`): **Not yet measured** (pending consented audio dataset in Milestone C).
- **Privacy & Offline Guarantee**: Zero `INTERNET` permission, zero cloud APIs, zero telemetry.
