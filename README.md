# CardioConsult Total Repository

CardioConsult 是面向医学教学、基层超声参考和 GDG/GDC Track C 比赛展示的心脏超声辅助原型。这个总仓库把此前分平台开发的 PC、Linux、Android、Apple 和 HarmonyOS 版本放到一个统一入口中，同时保留共享诊断契约、数学框架、验证结果和许可证边界。

> 本项目不是医疗器械，不能替代正式超声报告、临床诊断、治疗决策或急救流程。所有输入应为脱敏教学或授权比赛数据。

## Track C Submission Entry

| Item | Link |
|---|---|
| Submission checklist | [SUBMISSION.md](SUBMISSION.md) |
| Online demo | [CardioConsult Track C Online Demo](https://timmy-zhu12.github.io/Track-C-gdc-project-shanghai-Total-Repository/) |
| Technical report | [DOCX](submission/technical_report/CardioConsult_TrackC_APA_Technical_Report.docx), [PDF](submission/technical_report/CardioConsult_TrackC_APA_Technical_Report.pdf), [Markdown](submission/technical_report/CardioConsult_TrackC_APA_Technical_Report.md) |
| Dataset sources | [DATASETS.md](DATASETS.md) |
| Five-minute demo script | [DEMO_VIDEO_SCRIPT.md](DEMO_VIDEO_SCRIPT.md) |
| Validation reports | [validation/reports](validation/reports) and [validation/reports_docx](validation/reports_docx) |
| Competitive edge | [docs/competitive_edge.md](docs/competitive_edge.md) |

Competition alignment: the official [Gemma 4 Hackathon 2026](https://hackathon.googdg.cn/?lang=en) page describes Track C as Edge AI with fully offline deployment of E2B/E4B-class models on phones, Raspberry Pi, or embedded hardware, and asks for a code repository, demo video within 5 minutes, technical report, online demo URL, and data disclosure. CardioConsult is packaged around those requirements.

## Repository Map

```text
apps/
  pc/          Windows PC 历史快照；最新 V4 代码见独立 PC 仓库
  linux/       Linux 桌面版，支持 llama-cli PATH 与本地 GGUF
  android/     Android 原型，保留移动端边缘计算逻辑
  apple/       macOS / iPhone 原型
  harmonyos/   HarmonyOS 原型

docs/
  architecture.md
  competitive_edge.md
  deployment_matrix.md
  validation_summary.md
  data_and_model_policy.md

shared/
  diagnostic_contract.md
  disease_labels.json
  feature_schema.json
  prompt_templates/

validation/
  reports/
  reports_docx/
```

## Online Demo

Public demo link: [CardioConsult Track C Online Demo](https://timmy-zhu12.github.io/Track-C-gdc-project-shanghai-Total-Repository/)

The online demo is a browser-side demonstration of the PC feature pipeline and deterministic rule fallback. It accepts image, video/cine, and DICOM/DCOM inputs, including large uncompressed cine DICOM/DCOM files through browser file-slice scanning and representative frame sampling rather than whole-file loading. It generates a teaching-reference diagnosis and keeps the clinical safety boundary visible. The full offline Gemma4 4B inference path is implemented in platform repositories: PC/Linux use local GGUF through `llama-cli`; Android uses MediaPipe Tasks / LiteRT-compatible `.task`, `.litertlm`, or `.tflite` files; Apple and HarmonyOS preserve the same local-model integration contract.

## Independent GitHub Repositories

| Component | Repository |
|---|---|
| Total repository | [Track-C-gdc-project-shanghai-Total-Repository](https://github.com/Timmy-zhu12/Track-C-gdc-project-shanghai-Total-Repository) |
| Windows PC reference app | [gdc-shanghai-project](https://github.com/Timmy-zhu12/gdc-shanghai-project) |
| Linux desktop app | [gdc-shanghai-project-Linux](https://github.com/Timmy-zhu12/gdc-shanghai-project-Linux) |
| Android app | [gdc-shanghai-project-Android](https://github.com/Timmy-zhu12/gdc-shanghai-project-Android) |
| macOS / iPhone app | [gdc-shanghai-project-mac](https://github.com/Timmy-zhu12/gdc-shanghai-project-mac) |
| HarmonyOS app | [gdc-shanghai-project-harmonyOS](https://github.com/Timmy-zhu12/gdc-shanghai-project-harmonyOS) |

## Current Reference Version

当前算法主线以独立 Windows PC V4 仓库为参考实现：

[Timmy-zhu12/gdc-shanghai-project](https://github.com/Timmy-zhu12/gdc-shanghai-project)

最新 PC V4 提交：`15d2846 Prepare PC V4 Track C submission build`。主仓库负责统一发布入口、在线 demo、技术报告、数据披露和跨平台链接；具体 Windows 可运行代码以 PC 仓库为准。PC V4 保留：

- 多文件输入：PNG/JPG/TIFF/HEIC、DICOM/DCOM、动图、多帧图像和常见视频格式。
- B-mode 分支：鲁棒归一化、对数压缩、SRAD-inspired 散斑抑制、CLAHE-like 局部增强、DoG 边缘响应、腔室暗区面积代理。
- Color Doppler 分支：HSV 血流向量化、彩色连通域过滤、喷流宽度代理、方向一致性、湍流/散度/涡量代理。
- 相位识别：优先文件名 ED/ES/舒张/收缩，缺失时按同体位腔室面积自动估计收缩态和舒张态。
- 离线 Gemma4 4B：通过本地 `llama-cli` 或常驻 `llama-server` 加载 GGUF；模型不可用时使用本地规则后备。
- 快速演示路径：`run_cardio_pc_v4_fast_server.bat` 会启动本地 `llama-server` 并打开 UI；`run_cardio_pc_v4.bat` 是普通桌面入口。
- 可部署性：PC 仓库内置 Windows llama.cpp 运行时、`config.example.json`、模型放置说明和 GitHub Actions 规则路径冒烟测试。
- Android 离线端侧路线：通过 Google AI Edge MediaPipe Tasks / LiteRT LLM Inference 加载 `.task`、`.litertlm` 或 `.tflite` 模型；模型不可用时使用本地规则后备。
- 正确率强化：加入 CAMUS B-mode 低 EF 校准器，用于强化“左心室收缩功能减低”的教学参考识别。

## Quick Start

Linux:

```bash
cd apps/linux
chmod +x install_linux.sh run_cardio_linux.sh run_linux_self_test.sh
./install_linux.sh
./run_cardio_linux.sh
```

Windows PC:

```powershell
git clone https://github.com/Timmy-zhu12/gdc-shanghai-project.git
Set-Location gdc-shanghai-project
.\run_cardio_pc_v4.bat

# Fast offline Gemma4 server mode after placing GGUF in models/
.\run_cardio_pc_v4_fast_server.bat

# Rule-only smoke test, no GGUF required
.\install_deps.bat
.\.venv\Scripts\python.exe app.py --self-test-rule-only
```

Android、Apple 和 HarmonyOS 的部署说明分别见各自目录下的 `README.md`。

## Validation Snapshot

PC V4 authorized local 60-case DICOM validation snapshot:

| Target | V4 F1 |
|---|---:|
| Mitral regurgitation proxy | 96.4% |
| Tricuspid regurgitation proxy | 100.0% |
| Aortic regurgitation proxy | 70.0% |
| Low-EF proxy | 85.7% |

CAMUS 250 case 端到端复验摘要：

| 指标 | 旧版 | 强化版 |
|---|---:|---:|
| coarse accuracy | 0.320 | 0.744 |
| coarse macro F1 | 0.242 | 0.636 |
| low-EF sensitivity | 0.000 | 0.947 |
| normal specificity | 1.000 | 0.312 |

解释：强化版明显提高低 EF 教学样本召回能力，适合基层或初学者“不漏掉可疑异常”的教学场景；代价是正常样本假阳性增加。完整报告见 `validation/reports/` 和 `validation/reports_docx/`。

## Data And Model Policy

本仓库不提交：

- GGUF 模型权重
- 真实患者 DICOM 或原始医学影像
- CAMUS、EchoNet-Dynamic、HMC-QU、EchoXFlow 等数据集原始文件
- 本地导出报告、缓存、构建产物
- `config.json` 和平台本地路径文件

第三方模型、SDK、数据集和商标仍受各自许可证、平台条款或机构授权约束。

## License

本仓库原创代码、脚本、UI、配置、文档、共享 schema 和 prompt 采用 Apache License 2.0，详见 [LICENSE](LICENSE) 与 [NOTICE](NOTICE)。
