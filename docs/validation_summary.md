# Validation Summary

The dense validation workbench is kept outside this repository because raw datasets and generated caches are large and license-restricted. This repository includes generated reports only.

Included report folders:

- `validation/reports/`
- `validation/reports_docx/`

PC V4 authorized local 60-case DICOM validation snapshot:

| Target | V4 F1 |
|---|---:|
| Mitral regurgitation proxy | 96.4% |
| Tricuspid regurgitation proxy | 100.0% |
| Aortic regurgitation proxy | 70.0% |
| Low-EF proxy | 85.7% |

CAMUS 250 case endpoint summary after PC accuracy improvement:

| Metric | Value |
|---|---:|
| End-to-end coarse accuracy | 0.744 |
| End-to-end coarse macro F1 | 0.636 |
| Low-EF sensitivity | 0.947 |
| Normal specificity | 0.312 |

Interpretation:

The improved rule stack prioritizes sensitivity for suspected reduced left-ventricular systolic function. PC V4 also improves the practical submission path by adding persistent `llama-server` reuse, a portable `config.example.json`, a rule-only smoke test, and clearer model-placement instructions. These results are teaching-reference validation only and must not be used as standalone clinical diagnosis.
