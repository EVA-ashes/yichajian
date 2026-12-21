#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""桌面验证：NLLB-200 distilled 600M (ja->zh_Hans) 的译文质量/速度。"""
import time, torch
from transformers import AutoTokenizer, AutoModelForSeq2SeqLM

MODEL_DIR = r"G:\AndroidToolchain\mt\nllb-200-distilled-600M"
TESTS = [
    ("この店は地元で人気の定食屋で、毎日行列ができる。", "这家店是当地人气很旺的定食屋，每天都排长队。"),
    ("本論文では、大規模言語モデルを用いた日本語の機械翻訳手法を提案する。", "本文提出一种使用大语言模型的日语机器翻译方法。"),
    ("推しの生誕祭、絶対行きたい！チケット取れるといいな。", "我推的生日庆典，绝对想去！希望能抢到票。"),
    ("期間限定メニューを注文すると、オリジナルグッズがもらえます。", "点限定菜单就能获得原创周边。"),
    ("アルバイト先の先輩に、仕事のコツを教えてもらった。", "打工处的前辈教了我工作的诀窍。"),
    ("このイベントは雨天中止となります。あらかじめご了承ください。", "本活动遇雨取消，敬请谅解。"),
    ("駅から徒歩5分のところに、新しいカフェがオープンしました。", "车站步行5分钟的地方新开了一家咖啡馆。"),
    ("お会計は先払いです。番号が呼ばれるまでお待ちください。", "先付款。请等到叫号。"),
    ("提出期限は来週の金曜日までです。遅れないように注意してください。", "提交截止日期是下周五，请注意不要迟到。"),
    ("この度、弊社の新製品発売を記念して、キャンペーンを開催いたします。", "为纪念本公司新产品上市，我们将举办促销活动。"),
]

t0 = time.time()
tok = AutoTokenizer.from_pretrained(MODEL_DIR, src_lang="jpn_Jpan", local_files_only=True)
model = AutoModelForSeq2SeqLM.from_pretrained(MODEL_DIR, local_files_only=True)
model.eval()
print("loaded %.1fs  params=%.1fM" % (time.time() - t0, sum(p.numel() for p in model.parameters()) / 1e6))
torch.set_num_threads(4)
bos = tok.convert_tokens_to_ids("zho_Hans")
print("forced_bos", bos)

for beams in (1, 4):
    print("\n===== beams=%d =====" % beams)
    for src, ref in TESTS:
        t = time.time()
        inp = tok(src, return_tensors="pt", truncation=True, max_length=128)
        with torch.inference_mode():
            out = model.generate(**inp, forced_bos_token_id=bos, max_new_tokens=80, num_beams=beams)
        dt = time.time() - t
        hyp = tok.batch_decode(out, skip_special_tokens=True)[0]
        print("HYP:", hyp, " (%.2fs)" % dt)
        if beams == 1:
            print("REF:", ref)
