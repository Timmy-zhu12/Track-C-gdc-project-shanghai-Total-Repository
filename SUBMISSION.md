# Gemma 4 Hackathon Track C Submission Checklist

This file is the judge-facing entry point for CardioConsult.

Official competition page: [Gemma 4 Hackathon 2026](https://hackathon.googdg.cn/?lang=en)

Track alignment: Track C - Edge AI. The official description requires fully offline deployment of E2B/E4B-class models on phones, Raspberry Pi, or embedded hardware with a real-device demo. CardioConsult targets this requirement through offline Gemma4 4B deployment on PC/Linux/mobile prototypes, plus deterministic edge-feature fallback for demo robustness.

## Required Submission Items

| Requirement | CardioConsult Deliverable | Status |
|---|---|---|
| Code repository | Main repository plus platform repositories listed below; Windows PC V5 is published in `gdc-shanghai-project` | Ready |
| Demo video within 5 minutes | Script and shot list in [DEMO_VIDEO_SCRIPT.md](DEMO_VIDEO_SCRIPT.md); final public video URL should be pasted into the submission form after upload | Ready to record/upload |
| Technical report | [DOCX](submission/technical_report/CardioConsult_TrackC_APA_Technical_Report.docx), [PDF](submission/technical_report/CardioConsult_TrackC_APA_Technical_Report.pdf), [Markdown](submission/technical_report/CardioConsult_TrackC_APA_Technical_Report.md) | Ready |
| Online demo URL | [CardioConsult Track C Online Demo](https://timmy-zhu12.github.io/Track-C-gdc-project-shanghai-Total-Repository/) | Ready |
| Training data disclosure | [DATASETS.md](DATASETS.md) and [docs/data_and_model_policy.md](docs/data_and_model_policy.md) | Ready |
| Competitive differentiators | [docs/competitive_edge.md](docs/competitive_edge.md) | Ready |
| License | [Apache License 2.0](LICENSE) with [NOTICE](NOTICE) | Ready |

## Repository Links

| Component | Repository |
|---|---|
| Main submission repository | https://github.com/Timmy-zhu12/Track-C-gdc-project-shanghai-Total-Repository |
| Windows PC reference app | https://github.com/Timmy-zhu12/gdc-shanghai-project |
| Linux desktop app | https://github.com/Timmy-zhu12/gdc-shanghai-project-Linux |
| Android app | https://github.com/Timmy-zhu12/gdc-shanghai-project-Android |
| macOS / iPhone app | https://github.com/Timmy-zhu12/gdc-shanghai-project-mac |
| HarmonyOS app | https://github.com/Timmy-zhu12/gdc-shanghai-project-harmonyOS |

## Judging Criteria Mapping

| Official Criterion | Weight | What To Inspect |
|---|---:|---|
| Real-world impact | 30% | Medical education and primary-care ultrasound reference workflow; safety boundary in README and UI; de-identified local workflow |
| Technical excellence | 25% | B-mode GLDM/texture proxies, SRAD/CLAHE preprocessing, Color Doppler HSV/vector proxies, cine/DICOM support, offline Gemma4 4B via `llama-cli` or persistent `llama-server`, MediaPipe/LiteRT Android route |
| Completeness | 20% | Runnable PC V5 repository, Linux/Android paths, online demo, sample files, validation reports, deployment scripts, GitHub Actions rule-smoke test |
| Innovation | 15% | Hybrid edge-computing + Gemma4 report generation, hierarchical disease label output, offline-first medical teaching workflow |
| Presentation quality | 10% | APA technical report, validation bundle, README deployment guides, 5-minute demo script |

## Offline Demo Path

Recommended judge demo path:

1. Open the online demo and import sample PNG/DICOM/DCOM/cine files.
2. Show the PC V5 app from `https://github.com/Timmy-zhu12/gdc-shanghai-project` with `run_cardio_pc_v5.bat`; for repeated local Gemma4 runs use `run_cardio_pc_v4_fast_server.bat`.
3. Show Android build readiness and MediaPipe/LiteRT model-placement instructions.
4. Explain that model weights and raw datasets are excluded for license/privacy reasons.
5. Show validation summary and the safety boundary.

## What Makes This Track C Submission Strong

- Real offline edge path: PC/Linux use local Gemma4 4B GGUF through `llama-cli`; PC V5 also supports persistent `llama-server` reuse for faster repeated diagnoses. Android uses Google AI Edge MediaPipe Tasks / LiteRT-compatible files.
- V5 dynamic echo calibration: EchoNet-Dynamic features add EF / left-ventricular systolic dysfunction calibration while preserving the auditable valve-regurgitation rules.
- Ultrasound-specific preprocessing: B-mode and Color Doppler are processed by different edge-feature branches before the LLM sees the structured evidence.
- Hierarchical medical teaching output: broad disease direction, middle category, smallest disease label, severity, evidence sufficiency, and logic chain.
- Demo robustness: deterministic fallback keeps the same input/output contract even if the large model file is not present during live judging.
- Data transparency: every public dataset or literature source used for validation or label design is listed in `DATASETS.md`; raw datasets and patient images are not redistributed.

## Local Smoke Test Commands

Windows PC:

```powershell
git clone https://github.com/Timmy-zhu12/gdc-shanghai-project.git
Set-Location gdc-shanghai-project
.\install_deps.bat
.\.venv\Scripts\python.exe app.py --self-test-rule-only
.\run_cardio_pc_v5.bat
```

Android debug APK:

```powershell
Set-Location D:\cardioconsult_Android_accuracy_improved_runbook
.\gradlew.bat :app:assembleDebug --console=plain
```

Linux:

```bash
cd D:/cardioconsult_Linux_accuracy_improved_runbook
./run_linux_self_test.sh
```

## Safety Boundary

CardioConsult is a medical-education and algorithm-demonstration prototype. It is not a medical device and must not be used as a final clinical diagnosis, treatment recommendation, emergency triage instruction, or medical order. Formal diagnosis still requires complete standard echocardiographic views, DICOM scale metadata, cine clips, patient history, physical findings, and qualified clinician review.

## Final Manual Items Before Upload

- Record or upload the demo video and paste the public URL into the competition form.
- Confirm GitHub Pages is enabled from `/docs` on the main repository.
- Confirm all repositories are public or accessible to judges.
- Confirm no raw patient data, model weights, `config.json`, local paths with secrets, or dataset downloads are committed.
