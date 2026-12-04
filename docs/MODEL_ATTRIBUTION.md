# PANDA-ASR Model & Dataset Attribution Manifest

> **Attribution Principle**: P.A.N.D.A. does not rebrand third-party base weights without explicit upstream attribution. Any adapted acoustic model released as **PANDA-ASR** must credit its upstream base model and training corpora below. Raw training recordings are never bundled into the Android APK or Windows installer.

## 1. Current Bundled Offline Models (Vosk)
| Asset Directory | Upstream Model | Source URL | License | Checksum Status |
| :--- | :--- | :--- | :--- | :--- |
| `app/src/main/assets/model-en-us` | `vosk-model-small-en-us-0.15` | `https://alphacephei.com/vosk/models` | Apache-2.0 (Alpha Cephei Inc.) | Unpacked asset directory in repo |
| `app/src/main/assets/model-en-in` | `vosk-model-small-en-in-0.4` | `https://alphacephei.com/vosk/models` | Apache-2.0 (Alpha Cephei Inc.) | Unpacked asset directory in repo |
| `app/src/main/assets/model-hi` | `vosk-model-small-hi-0.22` | `https://alphacephei.com/vosk/models` | Apache-2.0 (Alpha Cephei Inc.) | Unpacked asset directory in repo |

## 1b. Windows Desktop Offline ASR (`whisper.cpp`)
| Tool / Weight | Upstream Source | License | Reason & Network Behavior |
| :--- | :--- | :--- | :--- |
| `whisper-cli.exe` (`whisper.cpp`) | `https://github.com/ggml-org/whisper.cpp` | MIT | Offline Windows desktop speech-to-text via local `ProcessBuilder`; **no network behavior** |
| `ggml-base.en.bin` | `https://huggingface.co/ggerganov/whisper.cpp` | MIT | Local English acoustic weights for Windows `WhisperSpeechBackend`; **no network behavior** |

## 2. Planned PANDA-ASR Candidate Base Models & Runtimes
- **Runtime**: `sherpa-onnx` / ONNX Runtime (`https://github.com/k2-fsa/sherpa-onnx`, Apache-2.0) + Silero VAD (`https://github.com/snakers4/silero-vad`, MIT) for shared offline Android and Windows execution.
- **Indic Base Weights**: **AI4Bharat IndicConformer** (`https://huggingface.co/ai4bharat`, MIT License; Hindi & Telugu INT8 ONNX exports ~180–198 MB/language). SHA-256 checksums to be recorded upon verified artifact export.
- **English-IN Base Weights**: **Zipformer EN-IN INT8** (Apache-2.0, ~25–80 MB). SHA-256 checksum to be recorded upon verified artifact export.

## 3. Candidate Training & Evaluation Datasets
| Dataset | Source URL | License | Access / Terms | Intended Scope |
| :--- | :--- | :--- | :--- | :--- |
| **Mozilla Common Voice** (`en`, `hi`, `te`) | `https://commonvoice.mozilla.org/datasets` | CC0-1.0 | Public domain; no speaker re-identification | English-IN, Hindi, small Telugu baseline |
| **Project VAANI** (`ARTPARK-IISc/Vaani`) | `https://huggingface.co/datasets/ARTPARK-IISc/Vaani` | CC-BY-4.0 | Gated HF dataset; requires login, terms acceptance, and attribution to Project Vaani / IISc Bangalore / ARTPARK | Multi-district Indian English, Hindi, Telugu |
| **MUCS 2021** (OpenSLR SLR104) | `https://www.openslr.org/104/` | CC BY-SA 4.0 | ShareAlike; Hindi-English code-switching only | Hindi-English code-switching (**not** Tenglish) |
| **PANDA Consented Tenglish Corpus** | Internal (consented contributors) | Project-owned | Informed written consent, no PII, offline storage, speaker-disjoint 80/10/10 split | Telugu-English (`te-tenglish`) voice commands |
