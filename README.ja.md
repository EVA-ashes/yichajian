# 訳 · yichajian

> **オフライン**の日中バイリンガル画像翻訳 Android アプリ。**中国語 ↔ 日本語**の相互翻訳だけに対応しています。
> 旅行中にネットが弱い・ギガがないときに、メニューやポスター、掲示を読むために。中国語や日本語を勉強するときは、単語をタップして意味を見たり、文単位の翻訳を見たりできます。
> アカウント不要、広告なし、オンラインの翻訳 API は呼びません。

![訳 アイコン](design/icon_preview_round.png)

[中文版 README](README.md)

## できること

- 画像（メニュー、ポスター、掲示、商品パッケージ、スクリーンショット）を選ぶ → 端末内のオフライン OCR → 単語の意味 / 文翻訳 → 画像の上に訳文を上書き。
- 翻訳方向は 2 つ：**日本語 → 中文**、**中文 → 日本語**。
- 表示言語は **中文 / 日本語** を切り替え可能。
- すべて端末内で完結：認識モデル、辞書、翻訳モデルをアプリに同梱（ネット不要）。

## 機能と既知の制限

### 日本語 → 中文

- 日本語 OCR：ML Kit bundled 日本語モデル（オフライン）。
- オフライン辞書：中国語語釈付きの見出し語 217,506 件（Tomoshi オープンデータ、JMdict 系）＋自作の日本語ネット俗語 36 件（ぽえん、しか勝たん、地雷系、ビジュイイじゃん など）。
- ルールベース文翻訳：kuromoji による分かち書き＋語義選択＋助詞・活用の並べ替え。
  - 自信のある文だけを「ローカライズ訳」として出力；
  - 自信のない文は**括弧付きの単語ごとの直訳**で表示します。例：`（周末·朋友·电影·看·去）` — 「機械翻訳」とは呼ばず、自然な訳文のふりもしません。
- 既知の制限：日常的な短い文、掲示、メニューは比較的得意。長い複雑な文や論文の文は対象外で、括弧付きの逐語訳にフォールバックします。

### 中文 → 日本語

- 中国語 OCR：ML Kit bundled 中国語モデル（オフライン）。
- 文翻訳：コミュニティ版 OPUS-MT `zh-ja` モデルを int8 ONNX 化（encoder 50.3MB ＋ decoder 88.5MB）、`onnxruntime-android` 上で端末内推論。分かち書きは SentencePiece の語彙＋自作 Viterbi。
- 中国語ネット用語表（約 80 件）：yyds → 永遠の神、破防 → メンタルやられる、躺平 → 努力をやめて現状に甘んじる、内卷 → 過当競争、社恐 → コミュ障、绝绝子 → やばい、栓Q → ありがとう（嫌味気味）……。「単語の意味」ページで最長一致により表示。
- 既知の制限：標準的な中国語の文は比較的良好。**ネットスラングを含む文**はモデルが字義どおりに誤訳することがあります（例：「破防了，真的绷不住了」→「止めろ、本当に我慢できない」）。スラングの信頼できる対応は「単語の意味」の辞書カードを参照してください。1 行が俗語だけのときは辞書の日本語を直接使います。

### 原文上書き

- OCR が各行の文字の外接矩形を取得 → 矩形内の主な色で下地を塗る → 下地の明るさに応じて濃い文字／白文字を自動選択 → 日本語・中国語の自動改行と文字サイズ縮小 → 縦長の矩形は縦書きとして処理。
- 元の画像に切り替えて確認できます。

## プラットフォームと状態

- **Android 8.0 以上**（minSdk 26、arm64-v8a / armeabi-v7a）。
- 現在のテスト版：**v0.5.0**（debug 署名、versionCode 7）。
- **iOS は未対応です。** iOS は Swift/SwiftUI で別に書き直し、iOS 向けの OCR／ONNX ライブラリを用意し、macOS と Xcode でビルド・署名する必要があります。このリポジトリは今のところ Android 実装だけです。
- これは開発・テスト版です。翻訳結果は参考程度にしてください。契約書や診断書など大事な書類の翻訳には使わないでください。

## インストール

1. [Releases](../../releases) を開き、最新の `yichajian-v0.5.0-debug.apk`（約 225MB）をダウンロード。
2. Android 端末に転送し、「提供元不明のアプリ」を許可してインストール（同じ署名なら旧版に上書き可能）。
3. 初めて「中文 → 日本語」の文翻訳を選ぶとき、約 139MB のモデルをインストールパッケージからアプリの領域にコピーして読み込むため、数秒余分にかかります。

## リポジトリの構成

```
android/                 Android プロジェクト（Kotlin + Jetpack Compose）
  app/src/main/java/com/yichajian/app/
    AppScreen.kt          メイン画面（画像選択 / 結果 / 上書き）
    DictDb.kt             オフライン辞書 SQLite
    Segmenter.kt          kuromoji 分かち書き
    SentenceTranslator.kt 日→中 ルール文翻訳＋確信度による括弧付き逐語訳へのフォールバック
    OverlayRenderer.kt    原文上書き（下地の色の抽出、コントラストのある文字色、自動サイズ、縦書き）
    OcrEngine.kt          ML Kit オフライン日本語／中国語 OCR
    ZhJaTranslator.kt     中→日 ONNX 文翻訳＋SentencePiece Viterbi
    ZhJaGlossary.kt       中国語ネット用語 → 日本語 マッチング
    UiStrings.kt          中文／日本語の UI 文言、翻訳方向
    MainActivity.kt
  app/src/main/assets/
    zhja_glossary.json    自作の中国語ネット用語表（リポジトリに含む）
    dict.db               （git に含まない。下記参照）
    zhja/…onnx, spm_zh.json（git に含まない。下記参照）
data/slang_zh.json       自作の日本語スラング中国語語釈表
design/                  アイコンとプレビュー
tools/                   データパイプライン、プロトタイプ、評価スクリプト（rule_mt.py、build_dict.py など）
research/                スラング調査の元データ
```

## 自分でビルドする

必要なもの：JDK 17 以上、Android SDK Platform 35 と Build-Tools 35.0.0（または Android Studio）。

大きなファイルの一部は git に含めていません（GitHub の単一ファイルの推奨サイズを超えるため）。[Releases](../../releases) の該当バージョンからダウンロードし、以下に置いてください：

```
android/app/src/main/assets/dict.db
android/app/src/main/assets/zhja/encoder_model_int8.onnx
android/app/src/main/assets/zhja/decoder_model_int8.onnx
android/app/src/main/assets/zhja/spm_zh.json
```

その後：

```bash
cd android
./gradlew assembleDebug        # Windows: gradlew.bat assembleDebug
```

`local.properties` はコミットしていません。`ANDROID_HOME` を設定するか、SDK のパスを書いたファイルを自分で置いてください。このプロジェクトのフォルダ名は中国語なので、`gradle.properties` に `android.overridePathCheck=true` を入れています。英数字だけのパスに置けばそのままで大丈夫です。

## データの出典とライセンス

詳しくは [THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md) を参照。要点：

- 辞書 `dict.db` は **Tomoshi Japanese Dictionary — Open Data Layer · v2026-11-16** に由来。ほとんどのテーブルが **CC-BY-SA 4.0**（JMdict / KANJIDIC2 © EDRDG の派生データ © Y1Z を含む）。配布や改変の際はクレジット表示と同一条件での共有が必要です。
- 日本語の分かち書き **kuromoji 0.9.0**（Apache-2.0）、**ONNX Runtime**（MIT）、**ML Kit** は Google のプロプライエタリなコンポーネント（Google APIs Terms に従う）。
- 中→日モデル `shun89/opus-mt-zh-ja`：上流の OPUS-MT は Apache-2.0 ですが、このコミュニティモデルのカードにはライセンスが明記されていません。再配布や商用利用の前に作者へ確認してください。
- このリポジトリの**コードのオープンソースライセンスは未選択**（TBD）です。LICENSE を追加するまでは、すべての権利を保留します。

## 予定

- iOS 版（macOS 環境が必要）
- 日→中のルール文翻訳の日常表現と評価セットを増やし、「自信を持って出力できる文」を増やす
- 語義の並び順や上書き表示の改善

問題があれば Issue を立ててください。学習・個人利用のためのプロジェクトなので、対応速度は保証しません。
