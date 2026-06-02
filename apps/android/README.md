# CardioConsult Android 部署说明

CardioConsult Android 是 CardioConsult 项目的安卓端原型，用于医学教学、算法演示和 GDG 类开发比赛展示。它可以在安卓手机或平板上导入脱敏心脏超声图像，执行本地边缘计算，自动聚合体位与收缩/舒张相位，并输出一个明确的中文教学参考病症判断，例如 `轻度二尖瓣反流`、`轻度三尖瓣反流`、`左心室收缩功能减低` 等。

本 README 的重点是：如何从 GitHub 源码部署到一台 Android 设备上，并让应用可以直接运行。

> 医学安全声明：本应用仅用于医学教学、比赛演示和算法原型验证，不是医疗器械，不作为临床最终诊断、治疗建议或医嘱。正式医学判断仍需结合完整 DICOM 标尺、连续动态帧、病史、体征和超声医师报告。

## 当前应用状态

- 应用包名：`com.cardioconsult`
- 启动 Activity：`com.cardioconsult.MainActivity`
- 最低 Android 版本：Android 8.0，API 26
- 目标 Android 版本：Android 14，API 34
- UI 框架：Jetpack Compose + Material 3
- 本地模型表述：Gemma4 4B
- 当前可运行模式：本地边缘计算 + MediaPipe Tasks / LiteRT on-device LLM + 规则后备诊断
- 模型后端状态：优先检测 Gemma4 4B 兼容的 `.task` / `.litertlm` / `.tflite` 文件，并通过 Google AI Edge MediaPipe Tasks LLM Inference API 在手机端生成报告；模型缺失或设备不支持时自动使用本地规则后备

也就是说：如果手机里已经放入 MediaPipe / LiteRT 兼容模型，应用会尝试真正进行端侧 LLM 推理；如果没有模型，应用仍能运行，并会使用本地规则后备输出明确的教学参考病症判断。

## 仓库地址

```text
https://github.com/Timmy-zhu12/gdc-shanghai-project-Android
```

建议在 D 盘部署，避免占用 C 盘空间：

```bat
cd /d D:\
git clone https://github.com/Timmy-zhu12/gdc-shanghai-project-Android.git CardioConsult-Android
cd /d D:\CardioConsult-Android
```

如果你使用的是本机已经准备好的开发目录，路径通常是：

```text
D:\Codex\GDC-Project-new\CardioConsult
```

下面的命令会同时给出“通用写法”和“当前本机写法”。

## 一分钟部署流程

如果你已经安装好 Android SDK，并且手机已经打开 USB 调试，最快流程是：

```bat
cd /d D:\CardioConsult-Android
echo sdk.dir=D:\\Android\\Sdk> local.properties
build_android_debug.bat
install_and_run_android.bat
```

当前本机路径则是：

```bat
cd /d D:\Codex\GDC-Project-new\CardioConsult
build_android_debug.bat
install_and_run_android.bat
```

成功后，脚本会安装 APK 并自动启动 CardioConsult。

## 部署前准备

### 1. Windows 环境

推荐环境：

- Windows 10 或 Windows 11
- 8 GB RAM 起步，推荐 16 GB 或以上
- D 盘至少预留 3 GB 空间
- 若后续要放 Gemma4 4B MediaPipe/LiteRT 模型，建议额外预留 4 GB 到 8 GB

### 2. Java / JDK

Android Gradle Plugin 需要 JDK 17 或兼容版本。可以使用 Android Studio 自带 JDK，也可以安装本机 JDK。

检查命令：

```bat
java -version
```

如果提示找不到 Java，建议安装 Android Studio，或者安装 JDK 17 并配置 `JAVA_HOME`。

### 3. Android SDK

本项目默认按以下路径寻找 SDK：

```text
D:\Android\Sdk
```

如果你的 SDK 不在这个位置，需要在项目根目录创建或修改 `local.properties`：

```properties
sdk.dir=D\:\\Android\\Sdk
```

如果 SDK 在其他位置，例如：

```text
E:\Android\Sdk
```

则写成：

```properties
sdk.dir=E\:\\Android\\Sdk
```

注意：`local.properties` 是本机配置文件，不会提交到 GitHub。

### 4. Android SDK 组件

至少需要：

- Android SDK Platform 34
- Android SDK Build-Tools
- Android SDK Platform-Tools
- Android SDK Command-line Tools

如果使用 Android Studio，可以在：

```text
Settings > Languages & Frameworks > Android SDK
```

中安装。

### 5. Android 手机或平板

设备要求：

- Android 8.0 或更高
- 开启开发者选项
- 开启 USB 调试
- 使用 USB 数据线连接电脑
- 第一次连接时，在手机上允许 RSA 调试授权

开启开发者选项的方法通常是：

1. 打开手机设置。
2. 进入关于手机。
3. 连续点击版本号或 Build number 7 次。
4. 返回设置，进入开发者选项。
5. 打开 USB 调试。

## 构建 APK

项目提供了构建脚本：

```bat
build_android_debug.bat
```

在项目根目录执行：

```bat
cd /d D:\CardioConsult-Android
build_android_debug.bat
```

当前本机路径：

```bat
cd /d D:\Codex\GDC-Project-new\CardioConsult
build_android_debug.bat
```

脚本内部会执行：

```bat
gradlew.bat :app:assembleDebug --console=plain
```

构建成功后 APK 位于：

```text
app\build\outputs\apk\debug\app-debug.apk
```

当前本机完整路径：

```text
D:\Codex\GDC-Project-new\CardioConsult\app\build\outputs\apk\debug\app-debug.apk
```

构建成功时你会看到类似输出：

```text
BUILD SUCCESSFUL
APK ready:
...\app\build\outputs\apk\debug\app-debug.apk
```

如果出现 SDK XML 版本 warning，通常不影响构建：

```text
Warning: SDK processing. This version only understands SDK XML versions up to 3...
```

这是 Android command-line tools 与 Gradle 插件版本提示，当前项目可以继续运行。

## 一键安装并启动

项目提供部署脚本：

```bat
install_and_run_android.bat
```

执行：

```bat
cd /d D:\CardioConsult-Android
install_and_run_android.bat
```

脚本会做三件事：

1. 检查 `app-debug.apk` 是否存在。
2. 使用 `adb install -r -d` 安装 APK。
3. 使用 `adb shell am start` 启动应用。

脚本默认优先寻找：

```text
D:\Android\Sdk\platform-tools\adb.exe
```

如果这个路径不存在，会尝试使用系统 PATH 中的 `adb`。

成功时会看到类似输出：

```text
Checking connected Android devices...
Installing on <device-id>...
Success
Launching CardioConsult...
CardioConsult is running on <device-id>.
```

## 手动安装命令

如果不想使用脚本，也可以手动执行。

检查设备：

```bat
D:\Android\Sdk\platform-tools\adb.exe devices -l
```

正常情况会看到：

```text
List of devices attached
xxxxxx device product:...
```

如果看到 `unauthorized`，请看手机屏幕，允许 USB 调试授权。

安装 APK：

```bat
D:\Android\Sdk\platform-tools\adb.exe install -r -d app\build\outputs\apk\debug\app-debug.apk
```

启动应用：

```bat
D:\Android\Sdk\platform-tools\adb.exe shell am start -n com.cardioconsult/com.cardioconsult.MainActivity
```

清除应用数据：

```bat
D:\Android\Sdk\platform-tools\adb.exe shell pm clear com.cardioconsult
```

卸载应用：

```bat
D:\Android\Sdk\platform-tools\adb.exe uninstall com.cardioconsult
```

查看实时日志：

```bat
D:\Android\Sdk\platform-tools\adb.exe logcat | findstr CardioConsult
```

## 使用 Android Studio 部署

如果你更习惯图形界面，可以使用 Android Studio：

1. 打开 Android Studio。
2. 选择 `Open`。
3. 打开项目根目录，例如：

```text
D:\CardioConsult-Android
```

4. 等待 Gradle Sync 完成。
5. 确认运行配置为 `app`。
6. 连接手机并选择目标设备。
7. 点击 Run。

如果 Android Studio 提示找不到 SDK，检查项目根目录的 `local.properties`。

## 应用内使用流程

安装启动后，主界面提供几种输入方式。

推荐演示流程：

1. 点击 `Import PNG / DICOM Batch`。
2. 从系统文件选择器中选择一张或多张脱敏超声图像。
3. 应用会显示自动识别到的输入摘要。
4. 点击 `Start Multi-Expert Diagnosis`。
5. 等待本地边缘计算完成。
6. 在结果页顶部查看 `教学参考病症判断`。
7. 可点击 `View Flow Overlay` 查看血流矢量叠加图。
8. 可点击 `Export Report` 导出 JSON 报告。

结果页会显示：

- 教学参考病症判断
- 置信度
- 输入文件/帧数量
- 体位数量
- 自动识别到的收缩态和舒张态数量
- Echo / Interventional / Surgical 三个角度的教学摘要
- Edge computing summary
- Limitations
- Recommended next data

## 支持的输入格式

支持图片：

```text
.png
.jpg
.jpeg
.bmp
.webp
```

支持 DICOM/DCOM：

```text
.dcm
.dicom
.dcom
```

当前 Android 版内置的是轻量 DICOM 解析器，适合比赛演示和教学样例。推荐使用：

- 未压缩 Little Endian DICOM
- PNG/JPG 导出的标准切面
- 文件名中带有体位和相位信息的图像

不推荐直接使用：

- 压缩封装 DICOM
- 未脱敏临床原始数据
- 没有任何体位信息、相位信息和标尺信息的孤立截图

## 推荐文件命名

为了提升自动识别准确率，建议文件名包含体位和相位。

示例：

```text
A4C_ED.png
A4C_ES.png
PLAX_ED.png
PLAX_ES.png
A5C_color_doppler.png
PSAX_AV_color.png
```

相位关键词：

- 舒张态：`ED`、`diastole`、`diastolic`、`end_diastole`、`舒张`
- 收缩态：`ES`、`systole`、`systolic`、`end_systole`、`收缩`

体位关键词：

- `PLAX`：胸骨旁左室长轴
- `PSAX-AV`：主动脉瓣短轴
- `PSAX-MV`：二尖瓣短轴
- `PSAX-PM`：乳头肌短轴
- `PSAX-APEX`：心尖短轴
- `A4C`：心尖四腔心
- `A5C`：心尖五腔心
- `A2C`：心尖二腔心
- `A3C`：心尖三腔心
- `SUBCOSTAL-4C`：剑突下四腔心
- `IVC`：下腔静脉
- `SUPRASTERNAL`：胸骨上窝或主动脉弓

如果文件名不包含这些信息，应用会退回到图像代理特征估计，相位和体位置信度会降低。

## 把演示数据放到手机

最简单的方法是直接把文件复制到手机的 `Download` 目录，然后通过系统文件选择器选择。

使用 adb 推送：

```bat
D:\Android\Sdk\platform-tools\adb.exe shell mkdir -p /sdcard/Download/CardioConsultDemo
D:\Android\Sdk\platform-tools\adb.exe push D:\demo_cases\A4C_ED.png /sdcard/Download/CardioConsultDemo/
D:\Android\Sdk\platform-tools\adb.exe push D:\demo_cases\A4C_ES.png /sdcard/Download/CardioConsultDemo/
```

然后在应用中点击：

```text
Import PNG / DICOM Batch
```

进入 `Download/CardioConsultDemo` 选择文件。

## 导出报告

点击结果页的 `Export Report` 后，报告会保存到应用外部文件目录下的 `ultrasound_export/diagnosis` 子目录。

常见路径类似：

```text
/sdcard/Android/data/com.cardioconsult/files/ultrasound_export/diagnosis/
```

使用 adb 查看：

```bat
D:\Android\Sdk\platform-tools\adb.exe shell ls /sdcard/Android/data/com.cardioconsult/files/ultrasound_export/diagnosis
```

拉取报告：

```bat
D:\Android\Sdk\platform-tools\adb.exe pull /sdcard/Android/data/com.cardioconsult/files/ultrasound_export/diagnosis D:\CardioConsultReports
```

在 Android 11 及以上版本，手机文件管理器可能无法直接浏览 `Android/data` 目录，使用 adb 更稳定。

## Gemma4 4B MediaPipe / LiteRT 模型部署

Android 版不再建议使用 PC 端的 GGUF + llama.cpp 路线。移动端优先使用 Google AI Edge 的 MediaPipe Tasks LLM Inference API；该 API 使用 `com.google.mediapipe:tasks-genai`，可以在 Android 设备上端侧运行文本生成模型。官方文档也说明，大模型文件不应打包进 APK，开发阶段可以用 `adb push` 放到设备路径，正式部署应由应用运行时下载或由用户导入。

本项目当前会按以下顺序查找模型：

```text
应用内部目录：files/models/
应用外部私有目录：Android/data/com.cardioconsult/files/models/
开发调试目录：/data/local/tmp/llm/
```

推荐文件名：

```text
gemma-4-4b-it.task
gemma-4-4b-it-litert.task
gemma-4-4b-it.litertlm
model.task
```

也可以放入其他 `.task`、`.litertlm` 或 `.tflite` 文件；应用会优先选择文件名包含 `gemma` 的模型。

开发阶段最简单的推送方式：

```bat
D:\Android\Sdk\platform-tools\adb.exe shell rm -rf /data/local/tmp/llm
D:\Android\Sdk\platform-tools\adb.exe shell mkdir -p /data/local/tmp/llm
D:\Android\Sdk\platform-tools\adb.exe push D:\models\gemma-4-4b-it.task /data/local/tmp/llm/gemma-4-4b-it.task
```

如果希望放在应用外部私有目录：

```bat
D:\Android\Sdk\platform-tools\adb.exe shell mkdir -p /sdcard/Android/data/com.cardioconsult/files/models
D:\Android\Sdk\platform-tools\adb.exe push D:\models\gemma-4-4b-it.task /sdcard/Android/data/com.cardioconsult/files/models/gemma-4-4b-it.task
```

辅助下载脚本：

```bat
python -m pip install huggingface_hub
python tools\prepare_mediapipe_gemma_model.py --repo-id <authorized-gemma4-mediapipe-or-litert-repo> --out D:\models\cardioconsult_android
```

脚本会寻找 `.task`、`.litertlm` 或 `.tflite` 候选文件，并打印对应的 `adb push` 命令。具体模型仓库、模型许可和访问权限需要按 Google / Hugging Face 的实际条款处理。

如果手机中没有可用模型，应用仍会显示 `Local rule fallback` 或 `MediaPipe Tasks / LiteRT ready, model missing`，并继续使用本地边缘计算规则输出教学参考诊断。

## 当前边缘计算流程

应用在手机本地完成以下步骤：

1. 读取 PNG/JPG/BMP/WEBP 或 DICOM/DCOM。
2. 多帧 DICOM 会被拆成多个 frame。
3. 根据文件名估计标准心超体位。
4. 根据文件名或腔室面积代理估计收缩态/舒张态。
5. 对 B-mode 图执行灰度归一化、差分矩阵和 DoG 增强。
6. 提取边缘密度、纹理熵、腔室面积代理等结构特征。
7. 对 Color Doppler 图执行 HSV 到血流向量场的转换。
8. 提取血流活跃区、方向代理、湍流代理和涡量代理。
9. 聚合 StudyAnalysis。
10. 输出明确病症标签和教学参考解释。

## 当前可输出的教学参考病症标签

示例标签包括：

- 轻度二尖瓣反流
- 轻度三尖瓣反流
- 中度二尖瓣反流
- 中度三尖瓣反流
- 轻度主动脉瓣反流
- 主动脉瓣轻度狭窄倾向
- 肺动脉瓣轻度反流
- 左心室收缩功能减低
- 节段性室壁运动异常
- 图像证据不足，倾向未见明确异常
- 未见明确心脏超声异常

这些标签是教学参考输出，不是经过临床验证的诊断结论。

## 常见问题

### 1. `No authorized Android device found`

原因通常是：

- 手机没有打开 USB 调试。
- 电脑没有安装 adb。
- 手机弹出的 RSA 授权没有点击允许。
- USB 线只能充电，不能传数据。

处理：

```bat
D:\Android\Sdk\platform-tools\adb.exe kill-server
D:\Android\Sdk\platform-tools\adb.exe start-server
D:\Android\Sdk\platform-tools\adb.exe devices -l
```

然后重新插拔手机，并在手机上允许调试。

### 2. `adb` 不是内部或外部命令

说明 platform-tools 没有加入 PATH。可以直接使用完整路径：

```bat
D:\Android\Sdk\platform-tools\adb.exe devices
```

或者把下面目录加入系统 PATH：

```text
D:\Android\Sdk\platform-tools
```

### 3. 找不到 Android SDK

检查项目根目录是否有 `local.properties`：

```properties
sdk.dir=D\:\\Android\\Sdk
```

如果 SDK 在其他盘，修改为你的真实路径。

### 4. `INSTALL_FAILED_VERSION_DOWNGRADE`

说明手机里已有更高版本号的同包名应用。可以先卸载：

```bat
D:\Android\Sdk\platform-tools\adb.exe uninstall com.cardioconsult
```

然后重新安装。

### 5. 应用能打开，但导入 DICOM 失败

当前 Android 版适合未压缩 DICOM/DCOM。压缩封装 DICOM 可能会失败。建议比赛演示使用：

- PNG/JPG 导出图像
- 未压缩 Little Endian DICOM
- 体位和相位命名清晰的文件

### 6. 点击分析后结论置信度低

常见原因：

- 输入只有单张图。
- 缺少收缩态/舒张态配对。
- 文件名没有体位信息。
- Color Doppler 图没有明显色流区域。
- DICOM 标尺和速度信息不完整。

建议至少提供：

```text
A4C_ED.png
A4C_ES.png
```

更理想的是提供多个标准体位的收缩态、舒张态和 Color Doppler 图。

### 7. Gradle 构建很慢

首次构建会下载或解析依赖，可能较慢。之后通常会快很多。如果卡住，可以重试：

```bat
gradlew.bat --stop
build_android_debug.bat
```

### 8. 应用闪退如何排查

查看日志：

```bat
D:\Android\Sdk\platform-tools\adb.exe logcat | findstr cardioconsult
```

也可以清空应用数据：

```bat
D:\Android\Sdk\platform-tools\adb.exe shell pm clear com.cardioconsult
```

然后重新打开。

## Debug APK 与 Release APK

当前仓库主要面向比赛演示和教学原型，因此推荐使用 debug APK：

```text
app\build\outputs\apk\debug\app-debug.apk
```

debug APK 的优点：

- 构建简单
- 可直接通过 adb 安装
- 支持 `run-as` 调试内部文件目录
- 适合演示、测试、迭代

如果要对外发布正式安装包，需要额外配置 release signing key，并执行 release 构建。这部分当前仓库没有默认配置，因为不建议把签名密钥提交到 GitHub。

## 项目目录说明

```text
CardioConsult-Android/
├── README.md
├── build_android_debug.bat
├── install_and_run_android.bat
├── build.gradle.kts
├── settings.gradle.kts
├── gradle.properties
├── gradlew
├── gradlew.bat
├── app/
│   ├── build.gradle.kts
│   └── src/main/
│       ├── AndroidManifest.xml
│       ├── java/com/cardioconsult/
│       │   ├── MainActivity.kt
│       │   ├── CardioApp.kt
│       │   ├── data/
│       │   ├── processing/
│       │   ├── service/
│       │   ├── ui/
│       │   └── viewmodel/
│       └── res/
└── tools/
```

不会提交到 GitHub 的内容：

- `.gradle/`
- `app/build/`
- `local.properties`
- APK 构建产物
- 本地模型文件
- 旧的半成品原型包 `app/src/main/java/com/cardio/`

## 推荐演示话术

可以这样介绍部署后的应用：

```text
这是 CardioConsult Android 原型，运行在本地安卓设备上。我们导入脱敏心脏超声 PNG 或 DICOM/DCOM 文件，应用在手机端完成 B-mode 差分矩阵处理、Color Doppler HSV 血流向量转换、体位与收缩舒张相位估计，并输出明确的医学教学参考病症判断。当前版本优先使用 MediaPipe Tasks / LiteRT 兼容的 Gemma4 4B 端侧模型；没有模型或设备不支持时自动使用本地规则后备，保证比赛现场可以离线演示。
```

## 部署检查清单

比赛或演示前建议逐项确认：

- 已 clone 到 D 盘。
- `local.properties` 指向正确 Android SDK。
- `build_android_debug.bat` 可以成功构建。
- `app-debug.apk` 已生成。
- 手机打开 USB 调试。
- `adb devices -l` 显示 `device`。
- `install_and_run_android.bat` 可以安装并启动应用。
- 手机 Download 目录里有脱敏演示图像。
- 至少准备一组 `A4C_ED` 和 `A4C_ES` 示例。
- 如果要演示端侧 LLM，请提前把 `.task` 或 `.litertlm` 模型推送到 `/data/local/tmp/llm/` 或应用私有 `models` 目录。
- 确认结果页能显示 `教学参考病症判断`。
- 确认安全声明会显示“仅供医学教学参考，不作为临床诊断”。

## 责任边界

CardioConsult Android 是医学教学辅助原型。它可以帮助展示边缘计算、DICOM/PNG 输入、心超体位聚合和 Gemma4 4B 接口设计，但不能直接用于真实患者诊断、治疗决策或病情管理。任何涉及真实临床场景的使用，都必须重新进行数据验证、伦理审查、医疗器械合规评估和医生复核。

## License / 许可证

本仓库原创代码、脚本、UI、配置与文档采用 Apache License 2.0 发布，详见 [LICENSE](LICENSE)。

注意：该许可证不覆盖第三方模型权重、`.task` / `.litertlm` / `.tflite` / GGUF 文件、移动/桌面系统 SDK、超声软件、医学影像数据集、第三方商标或用户提供的教学/临床数据；这些内容仍受其各自许可、平台条款或伦理/机构授权约束。详细边界见 [NOTICE](NOTICE)。
