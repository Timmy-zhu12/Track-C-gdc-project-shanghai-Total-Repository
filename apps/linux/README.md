# CardioConsult Linux Edition

CardioConsult Linux Edition 是基于 PC 正确率强化版制作的 Linux 桌面版本。它保留 PC 端主要功能：多文件导入、PNG/JPG/TIFF/HEIC、DICOM/DCOM、多帧动图、常见视频格式、本地规则后备、离线 Gemma4 4B GGUF 推理接口，以及基于 CAMUS 测试结果加入的 B-mode 低 EF 校准。

> 本项目是医学教学、基层参考和比赛原型工具，不是医疗器械，不作为临床最终诊断、治疗建议或医嘱。

## 本地目录

Windows 本机保存位置：

```text
D:\cardioconsult_Linux_runbook
```

在 Linux 或 WSL 中使用时，可以将仓库 clone 到任意 Linux 路径，例如：

```bash
git clone https://github.com/Timmy-zhu12/gdc-shanghai-project-Linux.git
cd gdc-shanghai-project-Linux
```

## 功能范围

- 输入：一个或多个脱敏心脏超声媒体文件。
- 支持：`.png`, `.jpg`, `.jpeg`, `.bmp`, `.tif`, `.tiff`, `.webp`, `.heic`, `.heif`, `.gif`, `.apng`, `.dcm`, `.dicom`, `.dcom`, `.mp4`, `.mov`, `.avi`, `.mkv`, `.webm`, `.wmv`, `.mpeg`, `.m2ts`, `.3gp`, `.cine`。
- 输出：一段中文医学教学参考诊断文本。
- 最大输入目标：标准心脏超声 12 个体位。
- 最小输入目标：任意一个体位的收缩态与舒张态。
- 离线模型：可调用本机 `llama-cli` 加载 Gemma4 4B GGUF；模型不可用时使用本地规则后备。

## Linux 系统依赖

Ubuntu / Debian 推荐先安装：

```bash
sudo apt update
sudo apt install -y python3 python3-venv python3-pip python3-tk ffmpeg libgl1 libglib2.0-0
```

说明：

- `python3-tk` 用于 Tkinter 桌面 UI。
- `ffmpeg` 用于视频解码。
- `libgl1` 和 `libglib2.0-0` 用于 OpenCV 后备视频解码。

## 安装 Python 依赖

```bash
chmod +x install_linux.sh run_cardio_linux.sh run_linux_self_test.sh
./install_linux.sh
```

脚本会在仓库内创建 `.venv`，然后安装 `requirements.txt` 和 `requirements-video-optional.txt`。

## 运行

启动图形界面：

```bash
./run_cardio_linux.sh
```

无 GUI 自检：

```bash
./run_linux_self_test.sh
```

自检会生成合成心超图像并运行完整边缘特征提取和诊断文本生成流程。没有 Gemma4 4B 模型时会显示规则后备状态，这是正常的。

## 离线 Gemma4 4B 配置

本仓库不提交 GGUF 权重。请把模型文件放在：

```text
models/gemma-4-4b-it-Q4_K_M.gguf
models/gemma-4-4b-mmproj-Q4_0.gguf
```

或在 UI 中手动选择模型路径。`config.example.json` 默认配置为：

```json
{
  "llama_exe": "llama-cli",
  "model_path": "./models/gemma-4-4b-it-Q4_K_M.gguf",
  "mmproj_path": "./models/gemma-4-4b-mmproj-Q4_0.gguf",
  "max_tokens": 720,
  "temperature": 0.12
}
```

如果 `llama-cli` 已在 PATH 中，保持默认即可。也可以填入绝对路径，例如：

```json
{
  "llama_exe": "/home/user/llama.cpp/build/bin/llama-cli"
}
```

## 算法与诊断规则

Linux 版继承 PC 正确率强化版：

- B-mode：鲁棒归一化、对数压缩、SRAD-inspired 散斑抑制、CLAHE-like 局部增强、DoG 边缘响应、腔室暗区面积代理。
- 相位：优先识别文件名中的 `ED`, `ES`, `diastole`, `systole`, `舒张`, `收缩`；缺失时按同体位腔室面积最大为舒张、最小为收缩。
- Color Doppler：HSV 血流向量化、彩色连通域过滤、喷流宽度代理、方向一致性、湍流/散度/涡量代理。
- 正确率强化：加入 `calibration/camus_low_ef_bmode.json`，用 CAMUS B-mode case-level 特征训练出的低 EF 代理校准器强化“左心室收缩功能减低”识别。

CAMUS 250 case 复验结果见 [ACCURACY_IMPROVEMENT_REPORT.md](ACCURACY_IMPROVEMENT_REPORT.md)。

## 输出边界

输出会尽量给出明确教学参考病症判断，例如：

- 轻度二尖瓣反流
- 轻度三尖瓣反流
- 主动脉瓣轻度狭窄倾向
- 左心室收缩功能减低
- 未见明确心脏超声异常

但它不能替代正式超声报告。任何真实临床使用都必须经过数据验证、伦理审查、医疗器械合规评估和医生复核。

## Git 与大文件

不要提交：

- GGUF 模型文件
- 真实患者 DICOM
- 医学数据集原始文件
- 导出诊断报告
- `config.json`

这些内容已由 `.gitignore` 排除。需要共享模型或数据时，应使用单独授权渠道。

## License

本仓库原创代码、脚本、UI、配置与文档采用 Apache License 2.0，详见 [LICENSE](LICENSE) 和 [NOTICE](NOTICE)。
