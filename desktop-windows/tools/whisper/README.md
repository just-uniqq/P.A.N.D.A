# Local Offline Whisper Binaries (`whisper.cpp`)

Place the offline `whisper.cpp` Windows CLI binaries and English model in this folder (ignored by git):
- `whisper-cli.exe` and its required `.dll` files: download a Windows release from https://github.com/ggml-org/whisper.cpp/releases
- `ggml-base.en.bin`: download from https://huggingface.co/ggerganov/whisper.cpp

All inference runs 100% offline via local `ProcessBuilder` invocation (no network behavior).
