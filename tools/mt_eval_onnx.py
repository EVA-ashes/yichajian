#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""桌面验证：int8 ONNX 版 OPUS-MT-ja-zh 的译文与耗时（无 past，逐步重算）。"""
import time
import numpy as np
import onnxruntime as ort
from transformers import AutoTokenizer, AutoConfig

ORIG = r"G:\AndroidToolchain\mt\opus-mt-ja-zh"
ENC = r"G:\AndroidToolchain\mt\opus-mt-ja-zh-int8\encoder_model_int8.onnx"
DEC = r"G:\AndroidToolchain\mt\opus-mt-ja-zh-int8\decoder_model_int8.onnx"

tok = AutoTokenizer.from_pretrained(ORIG, local_files_only=True)
cfg = AutoConfig.from_pretrained(ORIG, local_files_only=True)
dec_start = cfg.decoder_start_token_id
eos = cfg.eos_token_id
print("dec_start", dec_start, "eos", eos, "pad", tok.pad_token_id)

so = ort.SessionOptions()
so.intra_op_num_threads = 4
enc = ort.InferenceSession(ENC, so, providers=["CPUExecutionProvider"])
dec = ort.InferenceSession(DEC, so, providers=["CPUExecutionProvider"])
print("enc in:", [i.name for i in enc.get_inputs()], "dec in:", [i.name for i in dec.get_inputs()])

TESTS = [
    "この店は地元で人気の定食屋で、毎日行列ができる。",
    "本論文では、大規模言語モデルを用いた日本語の機械翻訳手法を提案する。",
    "推しの生誕祭、絶対行きたい！チケット取れるといいな。",
    "期間限定メニューを注文すると、オリジナルグッズがもらえます。",
    "アルバイト先の先輩に、仕事のコツを教えてもらった。",
    "このイベントは雨天中止となります。あらかじめご了承ください。",
    "駅から徒歩5分のところに、新しいカフェがオープンしました。",
    "本日限定！全品10％オフ",
    "ご注文は食券機でお願いします。",
    "こちらのQRコードを読み取ってください。",
]

def translate(src, max_new=80, beams=1):
    ids = tok(src, return_tensors="np")
    input_ids = ids["input_ids"].astype(np.int64)
    att = ids["attention_mask"].astype(np.int64)
    hidden = enc.run(None, {"input_ids": input_ids, "attention_mask": att})[0]
    d = np.array([[dec_start]], dtype=np.int64)
    for _ in range(max_new):
        logits = dec.run(None, {"encoder_attention_mask": att, "input_ids": d,
                               "encoder_hidden_states": hidden})[0]
        nxt = int(logits[0, -1].argmax())
        if nxt == eos:
            break
        d = np.concatenate([d, [[nxt]]], axis=1)
    return tok.decode(d[0][1:], skip_special_tokens=True)

for s in TESTS:
    t = time.time()
    out = translate(s)
    print("JP:", s)
    print("ZH:", out, " (%.2fs)" % (time.time() - t))
