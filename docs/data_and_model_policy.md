# Data And Model Policy

This repository is intentionally source-code-only.

Do not commit:

- GGUF model weights
- Real patient DICOM files
- Raw medical image datasets
- Dataset download caches
- Local diagnosis exports
- `config.json`
- Android `local.properties`
- Any file containing patient identifiers

Recommended local paths:

| Resource | Local example |
|---|---|
| PC model weights | `apps/pc/models/` or external model storage |
| Linux model weights | `apps/linux/models/` |
| Validation datasets | `D:/cardioconsult_dense_validation/datasets` |
| Validation generated results | `D:/cardioconsult_dense_validation/results` |

All third-party datasets, SDKs, ultrasound software, app-store assets, trademarks, and model weights remain governed by their own terms.
