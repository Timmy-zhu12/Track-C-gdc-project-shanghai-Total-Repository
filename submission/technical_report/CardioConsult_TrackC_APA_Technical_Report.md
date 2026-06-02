# CardioConsult Track C：基于 Gemma 4 4B 的离线心脏超声辅助教学系统技术报告与测试整合

GDG Track C 项目组  
报告日期：2026-06-01  
报告目录：`D:/CardioConsult_APA_Technical_Report_2026-06-01`

## 摘要

本报告整合了 CardioConsult PC 版及其跨平台移植版本的技术框架、数学方法、测试结果和后续改进建议。项目定位为医学教学和基层医疗点参考工具：输入脱敏后的心脏超声 PNG、DICOM/DCOM、视频或动图文件，系统自动完成 B-mode 图像预处理、收缩/舒张状态代理区分、GLDM 纹理特征提取、彩色多普勒血流代理特征提取，并调用本地离线 Gemma 4 4B 推理接口生成疑似诊断文本。PC/Linux 使用本地 GGUF 与 llama-cli，Android 版本改为 Google AI Edge MediaPipe Tasks / LiteRT 模型文件路线。输出可以精确到教学所需的疾病名称或等级，例如轻度二尖瓣反流、轻度三尖瓣反流、左心室收缩功能减低等，但不作为真实临床诊断依据。当前最完整的外部验证来自 CAMUS 数据集；local smoke 数据只用于本地流程回归。CAMUS 端到端粗粒度准确率为 0.744，macro-F1 为 0.636，平均处理时间约 1.04 秒。结果显示系统已能稳定跑通并具有中等筛查信号，但 EF 回归相关性仍偏弱，彩色多普勒向量场验证尚受限于授权数据集缺失。

关键词：心脏超声；Gemma 4 4B；DICOM；GLDM；彩色多普勒；离线推理；医学教学；APA

## 1. 项目定位与边界

CardioConsult 面向 GDG Gemma Track C 场景，目标是在 PC、Android、Apple、HarmonyOS、Linux 与在线演示端保持一致输入输出逻辑。PC 版是当前功能最完整的版本，支持 PNG、DICOM/DCOM、GIF、MP4 等文件导入，并保留离线 Gemma 4 4B 计算接口。在线演示端增加了针对大文件 DICOM/DCOM 的切片读取机制，避免一次性把超大文件载入浏览器内存。DICOM 相关处理遵循 DICOM PS3.10 文件封装和媒体交换定义（DICOM Standards Committee, 2026）。

该项目仅用于医学教学、算法展示和基层参考，不用于真实病人诊疗。系统报告中所有“诊断”均应理解为疑似判断或教学参考。临床心脏腔室测量、左室收缩功能和瓣膜反流分级需要遵循专业指南和专家复核（Lang et al., 2015; Zoghbi et al., 2017）。

## 2. 系统架构

系统分为五层：数据输入层、图像处理层、特征融合层、离线 LLM 推理层和报告 UI 层。数据输入层接受批量文件，记录文件名、格式、尺寸、帧数与可解析元数据。图像处理层对 B-mode 使用去噪、增强、边缘/纹理提取；对 color Doppler 图像使用颜色阈值、连通域、血流方向代理和速度代理特征。特征融合层将图像质量、GLDM 纹理、心腔面积代理、彩色多普勒面积、喷流宽度、方向一致性等变量组合成结构化摘要。LLM 层调用本地 Gemma 4 4B 接口，按照固定模板输出疑似诊断、证据点、置信度和教育性提醒；PC/Linux 使用 GGUF，Android 使用 MediaPipe Tasks / LiteRT 兼容模型。Gemma 4 4B 采用 Google 官方模型卡所描述的开放模型生态和本地部署思路（Google DeepMind, 2026）。

## 3. 数学与算法框架

### 3.1 B-mode 预处理与 GLDM 特征

B-mode 分支以灰度图像 I(x, y, t) 为输入。预处理阶段使用 speckle-aware 去噪、局部对比度增强与阈值/边缘辅助分割。SRAD 用于减少超声散斑噪声（Yu & Acton, 2002），CLAHE 用于局部对比度增强（Zuiderveld, 1994），Otsu 阈值和 Marr-Hildreth 边缘思想用于获得稳健的结构代理（Marr & Hildreth, 1980; Otsu, 1979）。

GLDM 将相邻像素或指定偏移上的灰度差 d = |I(x, y) - I(x + dx, y + dy)| 汇总为差分分布 P(d)。项目提取能量、对比度、熵、均匀性、低/高灰度强调等特征，以描述室壁、血池边界和组织回声纹理（Weszka et al., 1976）。这些特征并不直接等价于临床 EF、瓣膜面积或反流量，而是作为图像证据代理输入下游融合模块。

### 3.2 收缩态与舒张态代理区分

当输入为动图或多帧序列时，系统按帧提取心腔面积代理、边缘长度、亮度分布和纹理变化。通常舒张末期左室面积较大，收缩末期面积较小；因此系统在没有完整 ECG 同步时采用“面积极值 + 纹理稳定性 + 帧间变化”的启发式规则区分收缩态与舒张态。单张图像输入时，系统不强行推断完整心动周期，而是在报告中标记证据不足。

### 3.3 彩色多普勒血流代理特征

color Doppler 分支首先在 HSV/RGB 空间检测红蓝血流区域，再根据颜色方向建立符号速度代理 v_hat(x, y) = s(hue) * g(saturation, value)。在没有原始速度标尺和角度校正信息时，v_hat 不能解释为真实速度，只能作为方向和相对强度代理。当前实现计算彩色面积比例、喷流宽度、连通域数量、红蓝方向一致性、散度/涡度代理，并为后续 EchoXFlow 或 MR 图像集上的真实速度场误差、涡度和 Q 判据评估预留接口。

### 3.4 离线 LLM 诊断生成

LLM 输入由结构化特征、文件元数据、质量评分、检测到的体位/状态代理和规则层候选标签组成。模板要求模型输出疾病级别表述，并在证据不足时显式降低置信度。为降低幻觉，系统先由规则层产生候选疾病和禁用项，再让 Gemma 4 4B 生成自然语言解释。报告中固定保留“教学参考、不可替代医生诊断”的提示。

## 4. 验证设计

验证分三阶段。第一阶段验证 B-mode 预处理与 GLDM 特征，指标包括 PSNR/SNR、分类准确率、macro-F1、ROC-AUC、EF 回归 RMSE/MAE、Pearson 与 Spearman 相关。第二阶段验证彩色多普勒处理，计划指标包括速度估计误差、向量场差异度、涡度与 Q 判据；当前由于 EchoXFlow 与 MR 图像集未获得可公开批量下载，尚未形成正式数值结论。第三阶段验证端到端输入到诊断文本的流程，指标包括粗粒度一致性、报告质量评分、平均/中位运行时间和错误数。

统计设计上，分类模型采用准确率、敏感性、特异性、F1、ROC-AUC 和混淆矩阵；模型差异可用 McNemar 检验和 DeLong 检验（DeLong et al., 1988; McNemar, 1947）。连续指标采用 RMSE、MAE、相关系数和 Bland-Altman 一致性分析（Bland & Altman, 1986）。结构化诊断字段与专家评分可采用 Cohen's kappa、加权 kappa 和 ICC（Cohen, 1960; Shrout & Fleiss, 1979）。阈值选择可结合 Youden index 与临床决策曲线分析（Vickers & Elkin, 2006; Youden, 1950）。

## 5. 数据集与测试结果整合

| 数据集/模块 | 范围 | 状态 | 样本量或文件量 | 关键结果 | 解读 |
|---|---|---|---|---|---|
| CAMUS | 下载完整性 | 已完成 | 500 patients / 6000 NIfTI media / 7501 remote files matched | 3,833,308,612 bytes; missing=0; abnormal .part=0; errors=0 | 可作为当前主要外部验证证据；遵守 CC BY-NC-SA 4.0 非商业研究约束。 |
| CAMUS | 第一阶段：B-mode / GLDM 分类 | 可用 | 250 case-level rows | Accuracy=0.672; macro-F1=0.642; AUC=0.681; confusion matrix=[[120,50],[32,48]] | 纹理与质量特征具备中等判别力，但尚未达到临床诊断模型水平。 |
| CAMUS | 第一阶段：EF 回归相关 | 可用 | 250 | RMSE=13.532; MAE=10.746; Pearson r=0.231, p=.000227; Spearman r=0.270, p=1.53e-05 | 相关性达到统计显著，但效应量偏弱，提示需要更强的分割、时序与校准模块。 |
| CAMUS | 第一阶段：特征显著性 | 可用 | 250 | PSNR、SNR、bmode_10、bmode_13、bmode_11 等 Bonferroni 校正后仍显著 | 图像质量与灰度/纹理分布变量对低收缩功能代理标签有贡献。 |
| CAMUS | 第三阶段：端到端 | 可用 | 250 | Coarse accuracy=0.744; macro-F1=0.636; mean runtime=1041.6 ms; median runtime=953.0 ms; mean quality=0.682 | 端到端报告生成可运行且速度适合教学演示；疾病标签仍需更细粒度金标准评估。 |
| local_smoke | 本地冒烟：输入兼容与流程 | 可用 | 12 synthetic media / 34 feature rows / 12 E2E rows | errors=0 | 验证管线可本地跑通；不构成外部泛化证据。 |
| local_smoke | 第一阶段：B-mode / GLDM 分类 | 可用 | 9 | Accuracy=0.333; macro-F1=0.333; confusion matrix=[[0,3,0],[3,0,0],[0,0,3]] | 小样本合成集上类别映射不稳定，主要用于发现流程错误。 |
| local_smoke | 第一阶段：EF 回归相关 | 可用 | 9 | RMSE=14.753; MAE=12.965; Pearson r=-0.426, p=.253; Spearman r=-0.274, p=.476 | 无统计显著性；样本数不足且合成数据分布过窄。 |
| local_smoke | 第三阶段：端到端 | 可用 | 12 | Coarse accuracy=0.500; macro-F1=0.375; mean runtime=461.7 ms; median runtime=382.9 ms; mean quality=0.484 | 可用于回归测试，不可用于性能宣称。 |
| EchoNet-Dynamic | 计划验证：B-mode 与端到端视频 | 未下载 | 0 | No feature CSV; No end-to-end CSV | 需接受 Stanford/AIMI research-use terms 后放入授权视频与元数据。 |
| HMC-QU | 计划验证：B-mode 与端到端 | 未下载 | 0 | No feature CSV; No end-to-end CSV | 需配置 Kaggle 凭据或手动导入授权数据。 |
| EchoXFlow | 计划验证：Color Doppler / vector flow | 未下载 | 0 | No public direct bulk download confirmed | 适合未来验证速度场误差、涡度与 Q 判据，但当前没有可运行数据。 |
| MR Ultrasound Images | 计划验证：Color Doppler / MR grading | 未下载 | 0 | No standardized open bulk package confirmed | 需机构授权或手动导入二尖瓣反流彩色多普勒图像与标签。 |
| MIMIC-IV-ECHO / ECHOVIEW | 计划验证：报告关联、体位分类与广义疾病标签 | 未下载 | 0 | Credentialed PhysioNet access required | 适合未来扩展结构化报告一致性、体位识别和多疾病层级标签；本仓库不重新分发。 |
| CACTUS | 计划验证：初学者图像质量与体位指导 | 未下载 | 0 | Public torrent/paper source identified | 适合强化基层/初学者补扫建议、图像质量分级和体位引导；当前仅作为路线来源。 |
| PC accuracy improvement | 改进版前后对比 | 可用 | CAMUS E2E 250 | Accuracy 0.320 -> 0.744; macro-F1 0.242 -> 0.636; low-EF sensitivity 0.000 -> 0.947; normal specificity 1.000 -> 0.312 | 改进显著提高低收缩功能检出率，但牺牲正常特异性，符合教学/基层筛查需高敏感度的定位。 |
| Platform packaging | 跨平台与在线演示 | 可用 | PC, Android, Apple, HarmonyOS, Linux, GitHub Pages demo | 在线演示支持 PNG、DICOM/DCOM 大文件切片读取；PC/Linux 保留 GGUF/Gemma 4 4B 接口；Android 改为 MediaPipe Tasks / LiteRT 路线 | 当前最成熟版本为 PC；Android 更贴近 Track C 移动端部署要求；在线演示用于展示同一输入输出逻辑。 |

## 6. 结果解读

CAMUS 是当前最有意义的外部验证。B-mode/GLDM 分类 AUC 为 0.681，说明特征对低收缩功能代理标签有中等区分能力。EF 回归的 Pearson r = 0.231、Spearman r = 0.270 且 p 值显著，说明信号存在，但效应量较弱；这更像是教学辅助和粗筛线索，而不是可替代临床测量的 EF 估计器。端到端粗粒度准确率达到 0.744，较早期版本的 0.320 有明显提升；同时低 EF 敏感度提升到 0.947，正常特异性下降到 0.312。该取舍适合“不漏掉异常线索”的教学/基层筛查定位，但会带来较多假阳性，因此报告必须保留置信度和复核提醒。

local smoke 的主要价值是确认文件输入、特征提取、LLM 调用和报告生成流程不断裂。它的分类准确率 0.333、端到端准确率 0.500，不能说明真实性能。EchoNet-Dynamic、HMC-QU、EchoXFlow、MR Ultrasound Images、MIMIC-IV-ECHO、ECHOVIEW 和 CACTUS 当前均处于授权、凭据或下载入口待完成状态，因此报告不把这些数据集当作已完成验证。后续一旦导入授权数据，应按同一 CSV schema 重新运行测试并追加到本报告。

## 7. 改进建议

第一，PC 版应继续作为主基线，优先强化心腔分割和时序帧选择。当前 EF 相关性偏弱，说明“面积极值 + 纹理”的代理不足，需要引入更明确的左室分割、四腔心/二腔心视图识别和 Simpson 双平面估计。

第二，彩色多普勒分支需要授权数据集支撑。没有速度标尺、角度校正和专家标注时，颜色向量只能作为代理特征。建议优先获取 EchoXFlow 或机构内脱敏 MR 图像标注，建立速度场误差、喷流面积、vena contracta 代理和反流等级之间的统计关系。

第三，LLM 输出应同时保留自然语言和结构化 JSON 字段。自然语言用于教学解释，结构化字段用于逐项计算准确率、F1、kappa 和专家一致性。对于“轻度二尖瓣反流”“轻度三尖瓣反流”等标签，应建立标签词表、证据阈值和否定规则。

第四，报告 UI 应突出证据和不确定性，而不仅显示结论。建议展示输入体位、帧状态、质量评分、关键图像证据、候选诊断、禁用诊断和复核建议。基层场景中，降低漏诊风险通常比追求单次输出的漂亮文本更重要。

第五，部署层面应统一模型文件目录、模型文件校验、CPU/GPU fallback 和批处理日志。在线演示端可展示隐私友好的浏览器内预处理；PC/Linux 以本地 GGUF 为主，Android 以 MediaPipe Tasks / LiteRT 模型文件为主，所有路线都应保留规则后备以保证现场演示稳定。

## 8. 结论

CardioConsult 已从半成品推进到可运行的多平台教学辅助系统，其中 PC 版具备最完整的离线功能，在线演示具备大文件 DICOM/DCOM 兼容展示能力。现有测试表明，B-mode 纹理与端到端规则/LLM 融合可以产生有用的粗筛信号，但仍需要更强的临床金标准验证，尤其是彩色多普勒反流分级和多视图时序分析。本阶段报告建议将系统定位为“医学教学和基层参考原型”，而不是临床诊断软件。

## 附录 A：输出文件

- `CardioConsult_TrackC_APA_Technical_Report.docx`：APA 风格 Word 正稿。
- `CardioConsult_TrackC_APA_Technical_Report.md`：Markdown 源稿。
- `integrated_test_results.csv` / `integrated_test_results.json`：整合测试结果。
- `APA_REFERENCES.md`：APA 引用清单。
- `evidence/`：从本地验证目录复制的原始报告证据。
- `rendered/`：Word 渲染检查输出。

## 参考文献

- Bland, J. M., & Altman, D. G. (1986). Statistical methods for assessing agreement between two methods of clinical measurement. The Lancet, 327(8476), 307-310. https://doi.org/10.1016/S0140-6736(86)90837-8
- Cohen, J. (1960). A coefficient of agreement for nominal scales. Educational and Psychological Measurement, 20(1), 37-46. https://doi.org/10.1177/001316446002000104
- DICOM Standards Committee. (2026). DICOM PS3.10: Media storage and file format for media interchange. National Electrical Manufacturers Association. https://dicom.nema.org/medical/dicom/current/output/html/part10.html
- Elmekki, H., Alagha, A., Sami, H., Spilkin, A., Zanuttini, A. M., Zakeri, E., Bentahar, J., Kadem, J., Xie, W. F., Pibarot, P., Mizouni, R., Otrok, H., Singh, S., & Mourad, A. (2025). CACTUS: An open dataset and framework for automated cardiac assessment and classification of ultrasound images using deep transfer learning. Computers in Biology and Medicine, 190, 110003. https://doi.org/10.1016/j.compbiomed.2025.110003
- Google DeepMind. (2026). Gemma 4 model card. Google AI for Developers. https://ai.google.dev/gemma/docs/core/model_card_4
- Gow, B., Pollard, T., Greenbaum, N., Moody, B., Han, A., Waks, J. W., Johnson, A., Herbst, E., Eslami, P., Chaudhari, A., Carbonati, T., Berkowitz, S., Mark, R., & Horng, S. (2026). MIMIC-IV-ECHO: Echocardiogram matched subset (Version 1.0). PhysioNet. https://doi.org/10.13026/nrjh-5r77
- Lang, R. M., Badano, L. P., Mor-Avi, V., Afilalo, J., Armstrong, A., Ernande, L., Flachskampf, F. A., Foster, E., Goldstein, S. A., Kuznetsova, T., Lancellotti, P., Muraru, D., Picard, M. H., Rietzschel, E. R., Rudski, L., Spencer, K. T., Tsang, W., & Voigt, J.-U. (2015). Recommendations for cardiac chamber quantification by echocardiography in adults. Journal of the American Society of Echocardiography, 28(1), 1-39.e14. https://doi.org/10.1016/j.echo.2014.10.003
- Leclerc, S., Smistad, E., Pedrosa, J., Ostvik, A., Cervenansky, F., Espinosa, F., Espeland, T., Berg, E. A. R., Jodoin, P.-M., Grenier, T., Lartizien, C., D'hooge, J., Lovstakken, L., & Bernard, O. (2019). Deep learning for segmentation using an open large-scale dataset in 2D echocardiography. IEEE Transactions on Medical Imaging, 38(9), 2198-2210. https://doi.org/10.1109/TMI.2019.2900516
- Marr, D., & Hildreth, E. (1980). Theory of edge detection. Proceedings of the Royal Society of London. Series B, Biological Sciences, 207(1167), 187-217. https://doi.org/10.1098/rspb.1980.0020
- McNemar, Q. (1947). Note on the sampling error of the difference between correlated proportions or percentages. Psychometrika, 12, 153-157. https://doi.org/10.1007/BF02295996
- Otsu, N. (1979). A threshold selection method from gray-level histograms. IEEE Transactions on Systems, Man, and Cybernetics, 9(1), 62-66. https://doi.org/10.1109/TSMC.1979.4310076
- Ouyang, D., He, B., Ghorbani, A., Yuan, N., Ebinger, J., Langlotz, C. P., Heidenreich, P. A., Harrington, R. A., Liang, D. H., Ashley, E. A., & Zou, J. Y. (2020). Video-based AI for beat-to-beat assessment of cardiac function. Nature, 580(7802), 252-256. https://doi.org/10.1038/s41586-020-2145-8
- Rapuri, S., Dias, S. S., Carvalho, M. S., Lizzappi, M., Harris, C., & Stevens, R. (2026). Structured viewing classification annotations from the MIMIC-IV-ECHO dataset (ECHOVIEW) (Version 0.1). PhysioNet. https://doi.org/10.13026/ywz0-5b62
- Shrout, P. E., & Fleiss, J. L. (1979). Intraclass correlations: Uses in assessing rater reliability. Psychological Bulletin, 86(2), 420-428. https://doi.org/10.1037/0033-2909.86.2.420
- Vickers, A. J., & Elkin, E. B. (2006). Decision curve analysis: A novel method for evaluating prediction models. Medical Decision Making, 26(6), 565-574. https://doi.org/10.1177/0272989X06295361
- Weszka, J. S., Dyer, C. R., & Rosenfeld, A. (1976). A comparative study of texture measures for terrain classification. IEEE Transactions on Systems, Man, and Cybernetics, SMC-6(4), 269-285. https://doi.org/10.1109/TSMC.1976.5408777
- Youden, W. J. (1950). Index for rating diagnostic tests. Cancer, 3(1), 32-35. https://doi.org/10.1002/1097-0142(1950)3:1<32::AID-CNCR2820030106>3.0.CO;2-3
- Yu, Y., & Acton, S. T. (2002). Speckle reducing anisotropic diffusion. IEEE Transactions on Image Processing, 11(11), 1260-1270. https://doi.org/10.1109/TIP.2002.804276
- Zoghbi, W. A., Adams, D., Bonow, R. O., Enriquez-Sarano, M., Foster, E., Grayburn, P. A., Hahn, R. T., Han, Y., Hung, J., Lang, R. M., Little, S. H., Shah, D. J., Shernan, S., Thavendiranathan, P., Thomas, J. D., & Weissman, N. J. (2017). Recommendations for noninvasive evaluation of native valvular regurgitation. Journal of the American Society of Echocardiography, 30(4), 303-371. https://doi.org/10.1016/j.echo.2017.01.007
- Zuiderveld, K. (1994). Contrast limited adaptive histogram equalization. In P. S. Heckbert (Ed.), Graphics gems IV (pp. 474-485). Academic Press.
