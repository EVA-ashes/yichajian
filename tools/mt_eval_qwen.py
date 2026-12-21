#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""桌面验证（对照）：Qwen3-0.6B 通用小模型做日译中。"""
import time, torch
from transformers import AutoTokenizer, AutoModelForCausalLM

MODEL_DIR = r"G:\AndroidToolchain\mt\qwen3-0.6b"
TESTS = [
    "この店は地元で人気の定食屋で、毎日行列ができる。",
    "推しの生誕祭、絶対行きたい！チケット取れるといいな。",
    "アルバイト先の先輩に、仕事のコツを教えてもらった。",
    "このイベントは雨天中止となります。あらかじめご了承ください。",
    "本論文では、大規模言語モデルを用いた日本語の機械翻訳手法を提案する。",
]

t0 = time.time()
tok = AutoTokenizer.from_pretrained(MODEL_DIR, local_files_only=True)
model = AutoModelForCausalLM.from_pretrained(MODEL_DIR, local_files_only=True, dtype=torch.float32).eval()
torch.set_num_threads(6)
print("loaded %.1fs" % (time.time() - t0))
SYS = "你是专业的日译中翻译。把用户给出的日语句子翻译成自然、准确的简体中文，只输出译文，不要解释。"
for s in TESTS:
    messages = [{"role": "system", "content": SYS}, {"role": "user", "content": s}]
    try:
        text = tok.apply_chat_template(messages, tokenize=False, add_generation_prompt=True, enable_thinking=False)
    except Exception:
        text = tok.apply_chat_template(messages, tokenize=False, add_generation_prompt=True)
    inputs = tok(text, return_tensors="pt")
    t = time.time()
    with torch.inference_mode():
        out = model.generate(**inputs, max_new_tokens=80, do_sample=False)
    dt = time.time() - t
    hyp = tok.decode(out[0][inputs.input_ids.shape[1]:], skip_special_tokens=True).strip()
    print("\nJP :", s)
    print("HYP:", hyp.replace("\n", " "), " (%.2fs, %d new tokens)" % (dt, out.shape[1] - inputs.input_ids.shape[1]))
