# 译 · yichajian

> 一款**离线**的中日双语看图翻译 Android App：只做**中文 ↔ 日本語**互译。
> 旅行时网络不好、没有流量时能用来读菜单/海报/告示；学中文或学日文时，可以点词看释义，也可以看整句翻译。
> 不需要账号、没有广告、不调用在线翻译接口。

![译 图标](design/icon_preview_round.png)

[日本語版 README →](README.ja.md)

## 它做什么

- 选一张图片（菜单、海报、告示、商品包装、聊天截图）→ 本机离线 OCR → 词义 / 整句翻译 → 在原图上覆盖译文。
- 两个翻译方向：**日本語 → 中文**、**中文 → 日本語**。
- 界面语言可切：**中文 / 日本語**。
- 全程在本机完成：识别模型、词库和翻译模型都随 App 打包（无需联网）。

## 功能与已知限制

### 日本語 → 中文

- 日文 OCR：ML Kit bundled 日文模型（离线）。
- 离线词典：217,506 条带中文释义的词条（Tomoshi 开放数据，JMdict 系）+ 36 条自写日语网络俚语（ぽえん、しか勝たん、地雷系、ビジュイイじゃん 等）。
- 规则句译：kuromoji 分词 + 选义 + 助词/活用重排。
  - 有把握的句子才当作“本地化句”输出；
  - 没把握的句子显示**括号包起来的逐词拆译**，例如 `（周末·朋友·电影·看·去）` —— 不叫“机翻”，也不假装通顺。
- 已知限制：日常短句、告示、菜单较好；长难句、论文句子不在目标范围，会退化为括号拆词。

### 中文 → 日本語

- 中文 OCR：ML Kit bundled 中文模型（离线）。
- 整句翻译：社区版 OPUS-MT `zh-ja` 模型，int8 ONNX（encoder 50.3MB + decoder 88.5MB），在 `onnxruntime-android` 上本地推理；分词用 SentencePiece 词表 + 自写 Viterbi。
- 中文网络用语表（约 80 条）：yyds → 永遠の神、破防 → メンタルやられる、躺平 → 努力をやめて現状に甘んじる、内卷 → 過当競争、社恐 → コミュ障、绝绝子 → やばい、栓Q → ありがとう（嫌味気味）……「词义」页会按最长匹配展示。
- 已知限制：标准中文句子效果较好；**带网络黑话的整句**模型仍可能照字面翻错（例如「破防了，真的绷不住了」会被翻成「止めろ、本当に我慢できない」）。黑话的可靠对应以“词义”里的词典卡为准。整行只有一个俗语时直接使用词典里的日语。

### 原位覆盖

- OCR 给每行文字包围框 → 取框内主色铺底 → 按底色亮度自动选深色/白色字 → 日文/中文自动换行、缩字号 → 细高框按竖排处理。
- 可以切回原图查看。

## 平台与状态

- **Android 8.0+**（minSdk 26；arm64-v8a / armeabi-v7a）。
- 当前测试版：**v0.5.0**（debug 签名，versionCode 7）。
- **iOS 尚未支持。** iOS 需要单独用 Swift/SwiftUI 重写并配 iOS 端 OCR/ONNX 库，还要 macOS + Xcode 编译签名；本仓库目前只有 Android 实现。
- 这是开发/测试版：翻译结果仅供参考，别拿去翻合同、病历等要紧内容。

## 安装

1. 打开 [Releases](../../releases)，下载最新的 `yichajian-v0.5.0-debug.apk`（约 225MB）。
2. 传到 Android 手机，允许「安装未知应用」后安装（同签名可直接覆盖旧版）。
3. 第一次选「中文 → 日本語」的整句翻译时，会把约 139MB 模型从安装包拷到应用目录并加载，需要多等几秒。

## 仓库里有什么

```
android/                 Android 工程（Kotlin + Jetpack Compose）
  app/src/main/java/com/yichajian/app/
    AppScreen.kt          主界面（选图 / 结果 / 覆盖）
    DictDb.kt             离线词典 SQLite
    Segmenter.kt          kuromoji 分词
    SentenceTranslator.kt 日→中 规则句译 + 置信回退（括号拆词）
    OverlayRenderer.kt    原位覆盖（底色取样、对比色、自适应字号、竖排）
    OcrEngine.kt          ML Kit 离线日文/中文 OCR
    ZhJaTranslator.kt     中→日 ONNX 整句翻译 + SentencePiece Viterbi
    ZhJaGlossary.kt       中文网络用语 → 日语 匹配
    UiStrings.kt          中文/日本語界面文案、翻译方向
    MainActivity.kt
  app/src/main/assets/
    zhja_glossary.json    自写中文网络用语表（随仓库）
    dict.db               （不入 git，见下）
    zhja/…onnx, spm_zh.json（不入 git，见下）
data/slang_zh.json       自写日语俚语中文释义表
design/                  图标与预览
tools/                   数据管线、原型与评测脚本（rule_mt.py、build_dict.py 等）
research/                俚语检索原始记录
```

## 自行构建

需要：JDK 17+、Android SDK Platform 35 与 Build-Tools 35.0.0（或 Android Studio）。

几个大文件不入 git（都超过 GitHub 单文件推荐大小），请从 [Releases](../../releases) 的对应版本下载后放到：

```
android/app/src/main/assets/dict.db
android/app/src/main/assets/zhja/encoder_model_int8.onnx
android/app/src/main/assets/zhja/decoder_model_int8.onnx
android/app/src/main/assets/zhja/spm_zh.json
```

然后：

```bash
cd android
./gradlew assembleDebug        # Windows: gradlew.bat assembleDebug
```

`local.properties` 不入库，请自己设置 `ANDROID_HOME` 或放一份 SDK 路径。我们的工程目录含中文名，`gradle.properties` 里加了 `android.overridePathCheck=true`；放到纯英文路径也可以。

## 数据来源与许可

详见 [THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md)。重点：

- 词库 `dict.db` 来自 **Tomoshi Japanese Dictionary — Open Data Layer · v2026-11-16**，大部分表是 **CC-BY-SA 4.0**（含 JMdict / KANJIDIC2 © EDRDG 的衍生数据 © Y1Z）。分发或再修改要署名并以相同方式共享。
- 日文分词 **kuromoji 0.9.0**（Apache-2.0）；**ONNX Runtime**（MIT）；**ML Kit** 为 Google 的专有组件（受 Google APIs Terms 约束）。
- 中→日模型 `shun89/opus-mt-zh-ja`：上游 OPUS-MT 为 Apache-2.0，但该社区模型卡**没有明确写许可证**；再分发/商用前请向原作者确认。
- 本仓库**代码的开源许可证暂未选定**（TBD）；在自己加上 LICENSE 前，默认保留所有权利。

## 计划中

- iOS 版本（需要 macOS 环境）
- 继续补日→中规则句译的日常句式与评测集，让“能自信输出的句子”越来越多
- 修词义排序、覆盖效果等

有问题可以开 Issue；这是学习/自用项目，不承诺响应速度。
