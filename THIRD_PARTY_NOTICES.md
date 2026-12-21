# 第三方组件与数据（第三方声明）

本仓库的源码、Release 中的 APK 和模型资产包含或依赖以下第三方作品。它们各自的版权和许可归原作者所有。

| 名称 | 用途 | 许可 / 说明 |
|---|---|---|
| Tomoshi Japanese Dictionary — Open Data Layer v2026-11-16 | `dict.db` 的词条、中文释义等 | **CC-BY-SA 4.0**（多数表；`kanji_strokes` 等个别表为 CC-BY-SA 3.0）。来源：https://github.com/tomoshi-app/tomoshi-dict-data ，含 JMdict / KANJIDIC2 © Electronic Dictionary Research and Development Group（EDRDG）的衍生数据 © Y1Z。`dict.db` 是衍生数据库，按 CC-BY-SA 4.0 相同方式共享。 |
| JMdict (EDRDG) | Tomoshi 的上游词典数据 | 见 Tomoshi 数据中的 `table_licenses` 与 EDRDG 署名要求 |
| kuromoji (Atilika) 0.9.0 (`kuromoji-core`, `kuromoji-ipadic`) | 日文分词 | Apache License 2.0 |
| OPUS-MT zh-ja 社区版 `shun89/opus-mt-zh-ja` | 中文→日语整句翻译 | 上游 Helsinki-NLP OPUS-MT 模型为 Apache-2.0；该社区转换模型的卡片**未写明许可证**。此处按原样用于非营利的测试发布，商用或再分发前请向模型作者确认。 |
| ONNX Runtime（`onnxruntime-android`） | ONNX 模型本地推理 | MIT License（Microsoft） |
| SentencePiece | `spm_zh.json` 的分词 pieces/scores（由模型的 `source.spm` 导出） | Apache License 2.0（Google） |
| ML Kit Text Recognition（Japanese / Chinese，bundled） | 离线 OCR | Google APIs Terms of Service；专有组件，随 APK 分发，受相应条款约束 |
| AndroidX / Jetpack Compose / Kotlin / kotlinx.coroutines | 应用界面与运行时 | Apache License 2.0 等（见各自仓库） |
| 自写数据：`slang_zh.json`、`zhja_glossary.json`、`rule_mt.py` 规则、图标 | 俚语、句译、界面 | 由本项目作者编写；随本仓库代码的许可（待定） |

## 没有打包的试测模型

开发过程中试过但没有放进 APK / Release 的模型：`facebook/nllb-200-distilled-600M`（CC-BY-NC 4.0）、`Qwen/Qwen3-0.6B`（Apache-2.0）、`shun89/opus-mt-ja-zh`（Apache-2.0）。它们不属于本次发布物。

## 分发注意

- 因为 `dict.db` 含 Tomoshi / JMdict 数据，任何分发或修改都要保留 EDRDG、Y1Z、Tomoshi 的署名，并按 CC-BY-SA 4.0 相同方式共享词典数据库。
- 中→日模型许可证不明确的问题保留给你/作者确认；如果后续要商用，建议改用许可证明确的模型或自行训练。
- 本仓库**没有**为项目代码选定开源许可证（TBD）。没有 LICENSE 时默认保留所有权利；请由作者决定后再添加。
