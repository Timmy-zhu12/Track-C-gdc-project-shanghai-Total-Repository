# Deployment Matrix

| Platform | Directory | Main entry | Notes |
|---|---|---|---|
| Windows PC | `apps/pc` | `run_cardio_pc_accuracy_v2_hierarchical.bat` | Current reference app; uses local Python venv and hierarchical teaching labels |
| Linux | `apps/linux` | `run_cardio_linux.sh` | Requires `python3-venv`, `python3-tk`, `ffmpeg`; can use `llama-cli` from PATH |
| Android | `apps/android` | Android Studio / Gradle | Mobile edge prototype; uses MediaPipe Tasks / LiteRT model files when available |
| macOS / iPhone | `apps/apple` | Swift Package / Xcode | macOS can use local `llama-cli`; iPhone needs native backend integration |
| HarmonyOS | `apps/harmonyos` | DevEco Studio / hvigor | HarmonyOS prototype; see app README |

Recommended demo order:

1. Show PC or Linux reference version first.
2. Import PNG/DICOM/cine samples.
3. Show rule fallback output without model.
4. Configure local Gemma4 4B GGUF and `llama-cli` for PC/Linux offline generation.
5. Show Android MediaPipe/LiteRT model placement and mobile platform prototypes as deployment extensions.
