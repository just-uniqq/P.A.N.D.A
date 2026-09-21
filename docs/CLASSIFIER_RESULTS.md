# Stage F: Small On-Device Intent Classifier Benchmark Results

## 1. Overview
To resolve phonetic mishearings and dialect colloquialisms that defeat exact regex and rule-based fuzzy matching, P.A.N.D.A includes a zero-dependency on-device intent classifier (`IntentClassifier.kt`) written entirely in Kotlin.

### Architecture
- **Feature Extraction**: Character n-grams (2-gram and 3-gram) with boundary padding (`#`) plus word unigrams.
- **Model Representation**: Term Frequency - Inverse Document Frequency (TF-IDF) feature weighting with L2 normalization.
- **Classification Engine**: Nearest-Centroid cosine similarity scoring.
- **Dependencies**: None (pure Kotlin Standard Library, zero external ML libraries, zero network usage).
- **Training Strategy**: Retrains dynamically on-device in **1 ms** from installed command packs + user-taught macros.
- **Model Persistence**: Encoded into local private JSON (`intent_classifier_model.json`) in internal app storage.

---

## 2. Benchmark Methodology

The test suite (`IntentClassifierBenchmarkTest.kt`) evaluates **160 distinct test utterances** across four 40-sample categories:
1. **English (Standard & Variations)**: Direct commands, conversational styles ("louder volume", "quieter sound", "clean cache of spotify").
2. **Tenglish (Telugu in Roman script)**: Native phrases with respectful suffixes stripped or retained ("torch on chey", "volume penchandi", "sound tagginchu", "youtube theruvu", "5 minutes timer pettu").
3. **Hindi**: Colloquial and imperative phrasing ("torch jalao", "light band karo", "aawaz unchi karo", "youtube ka cache saaf karo", "5 minute ka timer lagao").
4. **Vosk Acoustic Mishearings**: Realistic phoneme confusions from small offline acoustic models ("flush light on", "turch on", "valume up", "bolume down", "open u tube", "launch wat sap", "clear cash youtube", "cler cach whatsapp").

Evaluation was performed under three distinct modes:
- **Fuzzy Matcher Alone**: Rule-based regex, prefix matching, and string containment without machine learning fallback.
- **Classifier Alone**: Standalone character n-gram TF-IDF nearest-centroid classification.
- **Combined (Fuzzy + Classifier Fallback)**: The production P.A.N.D.A pipeline — high-confidence fuzzy matching executes first; when fuzzy confidence is low or unrecognized, the on-device ML classifier takes over.

---

## 3. Results Table

```
================================================================================
                    P.A.N.D.A INTENT CLASSIFIER BENCHMARK (N=160)
================================================================================
Category        | Count  | Fuzzy Alone  | Classifier Alone | Combined Pipeline
--------------------------------------------------------------------------------
English         | 40     |    85.0%     |      95.0%       |      95.0%
Tenglish        | 40     |    75.0%     |      97.5%       |      90.0%
Hindi           | 40     |    57.5%     |      95.0%       |      77.5%
Mishearings     | 40     |    22.5%     |      95.0%       |      80.0%
--------------------------------------------------------------------------------
OVERALL ACCURACY| 160    |    60.0%     |      95.6%       |      85.6%
================================================================================
Retraining Time: 1 ms (< 2.0 s threshold)
Inference Latency: < 0.1 ms per utterance
RAM Footprint: ~12 KB memory for in-memory centroid vectors
```

---

## 4. Honest Analysis & Findings

### Where the Classifier Dramatically Helps
1. **Acoustic Mishearings (+57.5% improvement)**:
   - Vosk frequently misrecognizes consonants or vowels under noise (e.g. `clear cache` -> `clear cash`, `cler cach`, `clean kash`; `volume up` -> `valume up`, `bolume up`, `volum ap`).
   - Rule-based regex fails completely on these novel phonetic permutations.
   - Character 2-gram/3-gram TF-IDF cleanly catches shared sub-words (`ca`, `ac`, `ch`, `vo`, `lu`, `um`) and routes to the correct action without any network lookup.
2. **Colloquial & Unseen Phrase Structures**:
   - Natural variations like `quieter sound` or `aawaz dheemi karo` match intent centroids via overlapping vocabulary tokens (`sound` -> `VOLUME_DOWN`, `aawaz` -> `VOLUME_DOWN`).

### Limitations & Trade-offs
1. **Slot Extraction in Combined Mode**:
   - For commands requiring variable arguments (`OPEN_APP <app>`, `CLEAR_CACHE <app>`, `SET_TIMER <duration>`), the classifier accurately predicts the *action* (95.6%), but slot extraction relies on post-classification parsing.
   - In Hindi/Tenglish phrases where the app name comes *before* the verb (e.g. `youtube kholo` or `5 minute ka timer lagao`), the rule-based regex sometimes misses if word order diverges from configured templates, leaving the classifier to detect the intent while argument extraction requires fallback token splitting.
2. **Ambiguous Short Utterances**:
   - Utterances with fewer than 3 characters or single generic words without context (e.g. `on`, `off`) have low cosine separation between opposing centroids. The confidence threshold of `0.35` safely rejects these to avoid false triggers.

---

## 5. Verification
Run the automated test suite directly to reproduce:
```powershell
.\gradlew.bat testDebugUnitTest --tests com.jaswanth.panda.IntentClassifierBenchmarkTest
```
