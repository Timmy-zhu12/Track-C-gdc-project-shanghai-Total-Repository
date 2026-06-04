# Deployment Matrix

| Platform | Directory | Main entry | Notes |
|---|---|---|---|
| Windows PC | External repo: `Timmy-zhu12/gdc-shanghai-project` | `run_cardio_pc_v5.bat` or warm `llama-server` + V5 UI | Current V5 reference app; bundled Windows llama.cpp runtime, local Python venv, EchoNet-Dynamic calibration, hierarchical teaching labels, rule-only smoke test |
| Windows PC snapshot | `apps/pc` | Historical V2 launcher | Kept as repository snapshot only; judges should use the external PC V5 repository for the latest runnable code |
| Linux | `apps/linux` | `run_cardio_linux.sh` | Requires `python3-venv`, `python3-tk`, `ffmpeg`; can use `llama-cli` from PATH |
| Android | `apps/android` | Android Studio / Gradle | Mobile edge prototype; uses MediaPipe Tasks / LiteRT model files when available |
| macOS / iPhone | `apps/apple` | Swift Package / Xcode | macOS can use local `llama-cli`; iPhone needs native backend integration |
| HarmonyOS | `apps/harmonyos` | DevEco Studio / hvigor | HarmonyOS prototype; see app README |

Recommended demo order:

1. Show PC or Linux reference version first.
2. Import PNG/DICOM/cine samples.
3. Show rule fallback output without model.
4. Configure local Gemma4 4B GGUF in the PC V5 `models/` folder, then use `llama-cli` or persistent `llama-server` for offline generation.
5. Show Android MediaPipe/LiteRT model placement and mobile platform prototypes as deployment extensions.
