# CardioConsult 总仓库中文说明

CardioConsult 是面向医学教学、心脏超声入门训练、基层医疗点参考和 Gemma 4 开发者大赛 / GDG Track C 展示的边缘 AI 原型。总仓库提供统一提交入口，并汇总 PC、Linux、Android、Apple 和 HarmonyOS 版本的仓库链接、共享诊断契约、数学框架、验证结果、技术报告、数据来源和许可证边界。

> 本项目不是医疗器械，不能替代正式超声报告、临床诊断、治疗决策、急救流程或医嘱。所有输入都应是脱敏教学数据或已获授权的比赛/研究数据。

## 竞赛提交入口

| 提交项 | 链接 |
|---|---|
| 提交检查表 | [SUBMISSION.md](SUBMISSION.md) |
| 在线演示 | [CardioConsult Track C 在线演示](https://timmy-zhu12.github.io/Track-C-gdc-project-shanghai-Total-Repository/) |
| 技术报告 | [DOCX](submission/technical_report/CardioConsult_TrackC_APA_Technical_Report.docx)、[PDF](submission/technical_report/CardioConsult_TrackC_APA_Technical_Report.pdf)、[Markdown](submission/technical_report/CardioConsult_TrackC_APA_Technical_Report.md) |
| 数据来源 | [DATASETS.md](DATASETS.md) |
| 5 分钟演示视频脚本 | [DEMO_VIDEO_SCRIPT.md](DEMO_VIDEO_SCRIPT.md) |
| 验证报告 | [validation/reports](validation/reports) 和 [validation/reports_docx](validation/reports_docx) |
| 竞争亮点 | [docs/competitive_edge.md](docs/competitive_edge.md) |

Track C 重点关注端侧/边缘 AI、离线部署、真实设备演示和完整可审查材料。CardioConsult 围绕这些要求提供：离线 Gemma4 4B 推理入口、本地边缘特征计算、可运行 UI、在线演示、技术报告、数据披露和安全边界。

## 仓库结构

```text
apps/
  pc/          Windows PC 历史快照；最新 V4 代码见独立 PC 仓库
  linux/       Linux 桌面版，支持本地 llama-cli 与 GGUF
  android/     Android 原型，保留移动端边缘计算与 MediaPipe/LiteRT 路线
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

## 在线演示

公开演示地址：

[CardioConsult Track C 在线演示](https://timmy-zhu12.github.io/Track-C-gdc-project-shanghai-Total-Repository/)

在线演示是浏览器端展示版本，重点展示 PC 特征管线和确定性规则后备。它支持图片、视频/动图、DICOM/DCOM 输入。对于较大的未压缩 cine DICOM/DCOM，演示版采用浏览器文件切片扫描和代表帧采样，避免一次性完整加载大文件。

完整离线 Gemma4 4B 推理路径由各平台仓库实现：PC/Linux 使用本地 GGUF 与 llama.cpp；Android 使用 Google AI Edge MediaPipe Tasks / LiteRT LLM Inference 兼容模型；Apple 与 HarmonyOS 保留同一套本地模型集成契约。

## 独立 GitHub 仓库

| 组件 | 仓库 |
|---|---|
| 总仓库 | [Track-C-gdc-project-shanghai-Total-Repository](https://github.com/Timmy-zhu12/Track-C-gdc-project-shanghai-Total-Repository) |
| Windows PC 参考应用 | [gdc-shanghai-project](https://github.com/Timmy-zhu12/gdc-shanghai-project) |
| Linux 桌面应用 | [gdc-shanghai-project-Linux](https://github.com/Timmy-zhu12/gdc-shanghai-project-Linux) |
| Android 应用 | [gdc-shanghai-project-Android](https://github.com/Timmy-zhu12/gdc-shanghai-project-Android) |
| macOS / iPhone 应用 | [gdc-shanghai-project-mac](https://github.com/Timmy-zhu12/gdc-shanghai-project-mac) |
| HarmonyOS 应用 | [gdc-shanghai-project-harmonyOS](https://github.com/Timmy-zhu12/gdc-shanghai-project-harmonyOS) |

## 当前参考版本

当前算法主线以独立 Windows PC V5 仓库为参考实现：

[Timmy-zhu12/gdc-shanghai-project](https://github.com/Timmy-zhu12/gdc-shanghai-project)

PC V5 保留并强化了以下能力：

- 多文件输入：PNG/JPG/TIFF/HEIC、DICOM/DCOM、动图、多帧图像和常见视频格式。
- B-mode 分支：鲁棒归一化、对数压缩、SRAD-inspired 散斑抑制、CLAHE-like 局部增强、DoG 边缘响应和腔室暗区面积代理。
- Color Doppler 分支：HSV 血流向量化、彩色连通域过滤、喷流宽度代理、方向一致性、湍流/散度/涡量代理。
- 相位识别：优先识别文件名中的 ED/ES/舒张/收缩，缺失时按同体位腔室面积估计收缩态和舒张态。
- 离线 Gemma4 4B：通过本地 `llama-cli` 或常驻 `llama-server` 加载 GGUF；模型不可用时使用本地规则后备。
- 快速演示路径：`run_cardio_pc_v5.bat` 启动 V5 桌面 UI；`run_cardio_pc_v4_fast_server.bat` 仍可启动本地常驻 `llama-server`。
- Android 端侧路线：通过 Google AI Edge MediaPipe Tasks / LiteRT LLM Inference 加载 `.task`、`.litertlm` 或 `.tflite` 模型；模型不可用时使用本地规则后备。
- 正确率强化：加入 EchoNet-Dynamic 动态 B-mode 校准层，用于强化 EF / 左室收缩功能减低的教学参考识别。
- Benchmark 材料：最新 APA 技术报告、DOCX 报告和 R 生成图表已同步到 `submission/technical_report/`。

## 快速启动

Windows PC：

```powershell
git clone https://github.com/Timmy-zhu12/gdc-shanghai-project.git
Set-Location gdc-shanghai-project
.\run_cardio_pc_v5.bat

# 兼容旧入口仍保留
.\run_cardio_pc_v4.bat

# 放入 GGUF 后，可用快速常驻服务模式
.\run_cardio_pc_v4_fast_server.bat

# 不需要 GGUF 的规则路径自检
.\install_deps.bat
.\.venv\Scripts\python.exe app.py --self-test-rule-only
```

Linux：

```bash
cd apps/linux
chmod +x install_linux.sh run_cardio_linux.sh run_linux_self_test.sh
./install_linux.sh
./run_cardio_linux.sh
```

Android、Apple 和 HarmonyOS 的部署说明见各自仓库的 `README.md`。

## 验证摘要

PC V5 授权本地 60 例 DICOM 教学数据完整证据验证摘要：

| 目标 | V5 F1 |
|---|---:|
| 二尖瓣反流代理 | 96.4% |
| 三尖瓣反流代理 | 100.0% |
| 主动脉瓣反流代理 | 70.0% |
| 低 EF 代理 | 85.7% |

PC V5 12 帧代表抽样验证摘要：

| 目标 | V5 F1 |
|---|---:|
| 二尖瓣反流代理 | 93.6% |
| 三尖瓣反流代理 | 100.0% |
| 主动脉瓣反流代理 | 32.6% |
| 低 EF 代理 | 61.5% |

EchoNet-Dynamic 校准层 held-out 摘要：

| 指标 | 数值 |
|---|---:|
| EF MAE | 7.271 |
| EF RMSE | 9.603 |
| EF 相关系数 | 0.647 |
| 低 EF AUC | 0.764 |
| 低 EF F1 | 0.496 |

解释：V5 在完整证据场景下保持 MR 和低 EF 的稳定表现；12 帧代表抽样更接近演示输入上限，但 AR、左房扩大和 RWMA 等细粒度标签会明显依赖切面覆盖。完整报告见 `submission/technical_report/`、`validation/reports/` 和独立 PC 仓库的 `docs/v5_benchmark/`。

## 数据与模型政策

本仓库不提交：

- GGUF 模型权重
- 真实患者 DICOM 或原始医学影像
- CAMUS、EchoNet-Dynamic、HMC-QU、EchoXFlow 等数据集原始文件
- 本地导出报告、缓存、构建产物
- `config.json` 和平台本地路径文件

第三方模型、SDK、数据集和商标仍受各自许可证、平台条款或机构授权约束。

## 许可证

本仓库原创代码、脚本、UI、配置、文档、共享 schema 和 prompt 采用 Apache License 2.0，详见 [LICENSE](LICENSE) 与 [NOTICE](NOTICE)。
