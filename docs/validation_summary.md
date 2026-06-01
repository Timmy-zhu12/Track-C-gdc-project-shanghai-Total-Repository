# Validation Summary

The dense validation workbench is kept outside this repository because raw datasets and generated caches are large and license-restricted. This repository includes generated reports only.

Included report folders:

- `validation/reports/`
- `validation/reports_docx/`

CAMUS 250 case endpoint summary after PC accuracy improvement:

| Metric | Value |
|---|---:|
| End-to-end coarse accuracy | 0.744 |
| End-to-end coarse macro F1 | 0.636 |
| Low-EF sensitivity | 0.947 |
| Normal specificity | 0.312 |

Interpretation:

The improved rule stack prioritizes sensitivity for suspected reduced left-ventricular systolic function. This is useful for teaching and primary-care screening support, but it increases false positives and must not be used as a standalone clinical diagnosis.
