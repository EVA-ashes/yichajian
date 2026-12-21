#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""离线规则句译原型 v0：janome 分词 + 我们的离线词典 + 语法重排 + 句式模板。

不是逐词串烧：选义 -> 拆短语 -> 用助词/活用重排 -> 成句；没把握就退化成词义要点。
仅桌面验证用，规则之后照搬进 Kotlin。
"""
import json
import re
import sqlite3
import sys

from janome.tokenizer import Tokenizer

DICT_PATH = r"G:\译插件测试\android\app\src\main\assets\dict.db"
_tok = Tokenizer()

# ---------------- 词义覆盖表（常用词义优先，修 "库里第一义不对路" 的坑） ----------------
OV = {
    # 指示词 / 功能词
    "この": "这", "その": "那", "あの": "那", "どの": "哪",
    "この度": "此次",
    # 名词
    "店": "店", "地元": "当地", "人気": "受欢迎", "定食屋": "定食店",
    "毎日": "每天", "行列": "队伍", "本論文": "本文", "論文": "论文",
    "大規模": "大规模", "言語": "语言", "モデル": "模型", "日本語": "日语",
    "機械翻訳": "机器翻译", "手法": "方法", "推し": "我推", "生誕祭": "生日庆典",
    "チケット": "票", "期間限定": "期间限定", "メニュー": "菜单", "オリジナル": "原创",
    "グッズ": "周边商品", "オリジナルグッズ": "原创周边商品", "アルバイト先": "打工处",
    "先輩": "前辈", "仕事": "工作", "コツ": "诀窍", "イベント": "活动", "雨天": "雨天",
    "雨天中止": "遇雨取消", "中止": "取消", "駅": "车站", "徒歩": "步行", "ところ": "地方",
    "カフェ": "咖啡馆", "会計": "结账", "先払い": "先付款", "番号": "号码",
    "提出期限": "提交截止日期", "期限": "截止日期", "来週": "下周", "金曜日": "周五",
    "弊社": "本公司", "新製品発売": "新产品上市", "新製品": "新产品", "発売": "发售",
    "キャンペーン": "促销活动", "キャンペーン": "促销活动", "入場": "入场", "無料": "免费",
    "予約": "预约", "営業時間": "营业时间", "定休日": "休息日", "水曜日": "周三",
    "入場無料": "免费入场", "予約不要": "无需预约", "不要": "无需", "本日": "今天",
    "限定": "限定", "毎週": "每周", "OK": "可以", "オフ": "折扣",
    "店内": "店内", "飲食": "饮食", "撮影": "拍照", "全品": "全部商品", "オフ": "减价",
    # 动词
    "用いる": "使用", "提案する": "提出", "行く": "去", "取れる": "能拿到",
    "注文する": "点", "もらう": "得到", "もらえる": "能得到", "教える": "教",
    "なる": "成为", "オープンする": "开业", "呼ばれる": "被叫到", "待つ": "等待",
    "お待ち": "等候", "遅れる": "迟到", "注意する": "注意", "記念する": "纪念",
    "開催する": "举办", "提案": "提案", "記念": "纪念", "開催": "举办",
    "教えてもらう": "学到",
    # 形容词 / 副词
    "新しい": "新", "いい": "好", "ない": "不", "絶対": "绝对", "あらかじめ": "事先",
    "了承": "谅解", "ご了承": "谅解", "ください": "请",
    # —— 日常场景补充（海报/告示/菜单/店内） ——
    "注文": "点餐", "ご注文": "点餐", "食券機": "售票机", "入荷": "到货", "新商品": "新商品",
    "送料": "运费", "会員登録": "会员注册", "スタッフ": "工作人员", "募集": "招募",
    "時給": "时薪", "土日祝": "周末及节假日", "混雑": "拥挤", "改装中": "正在装修",
    "只今": "目前", "完売": "售罄", "日替わり": "每日更换", "おすすめ": "推荐", "大盛り": "大份",
    "アレルギー": "过敏", "お持ち": "有", "方": "人", "お申し付け": "告知", "申し付け": "告知",
    "関係者": "相关人员", "立入禁止": "禁止入内", "足元": "脚下", "貴重品": "贵重物品",
    "ご自身": "自己", "手すり": "扶手", "おつかまり": "扶好", "非常口": "紧急出口",
    "東京行き": "开往东京", "降りる": "下车", "切符": "车票", "購入": "购买", "事前": "提前",
    "荷物": "行李", "お預かり": "寄存", "預かる": "保管", "朝": "早上", "夜": "晚上",
    "会議": "会议", "連絡": "联系", "向かう": "前往", "週末": "周末", "友達": "朋友",
    "映画": "电影", "見る": "看", "お時間": "时间", "お越し": "光临", "応募": "应聘",
    "払い戻し": "退款", "到着": "送达", "今しばらく": "稍等", "伝票": "单据", "内容": "内容",
    "確認": "确认", "QRコード": "二维码", "読み取る": "扫描", "駐車場": "停车场",
    "台数": "车位数量", "限り": "有限", "子供連れ": "带孩子", "連れ": "带", "安心": "安心",
    "ご利用": "使用", "利用": "使用", "恐れ入ります": "不好意思", "お支払い": "支付",
    "支払い": "支付", "現金": "现金", "ご来店": "光临本店", "来店": "来店", "所定": "指定",
    "場所": "地点", "喫煙": "吸烟", "改装": "改装", "土日": "周末", "祝日": "节假日",
    "予告": "预告", "終了": "结束", "場合": "情况", "当日券": "当日票", "販売": "销售",
    "写真": "照片", "お問い合わせ": "咨询", "お気軽に": "请随时", "不明": "不明白",
}
PREFIX_DROP = {"お", "ご"}  # 敬语接头词：お会計→会計
ADV_WORDS = {"毎日", "絶対", "あらかじめ", "先に", "本日", "今回", "来週", "この度", "今回"}
EXTRA_MERGE = {"生誕祭", "雨天中止", "新製品発売", "営業時間", "定休日", "入場無料", "提出期限"}
# 动词固定搭配（避免 "教えてもらう" 拼成 "教 得到"）
VERB_PHRASES = {"教えてもらう": "学到", "教えてもらえる": "能学到"}

CONN_JOIN = {
    "comma": "，", "te": "，", "te_cop": "，",
    "ga": "，但是", "kedo": "，但是", "keredo": "，但是", "noni": "，却",
    "kara": "，所以", "node": "，所以", "shi": "，而且",
}

# ----------------------------------------------------------------------------------------


class T:
    __slots__ = ("surface", "p", "base", "itype", "iform")

    def __init__(self, surface, p, base="", itype="*", iform="*"):
        self.surface = surface
        self.p = list(p) + ["*"] * (4 - len(p))
        self.base = base or surface
        self.itype = itype
        self.iform = iform

    @property
    def p1(self): return self.p[0]
    @property
    def p2(self): return self.p[1]

    def __repr__(self): return self.surface


class RuleMT:
    def __init__(self, db_path=DICT_PATH):
        self.db = sqlite3.connect(db_path)
        self.forms = {r[0] for r in self.db.execute("SELECT DISTINCT text FROM forms")}
        self._gloss_cache = {}

    # ---------- 词典 ----------
    def lookup(self, text):
        rows = self.db.execute(
            "SELECT e.id, e.kanji, e.kana, e.senses, e.source FROM forms f JOIN entries e "
            "ON e.id = f.entry_id WHERE f.text = ? ORDER BY CASE WHEN e.source='slang' THEN 0 "
            "ELSE 1 END, e.common DESC, COALESCE(e.rank, 2147483647) LIMIT 3", (text,)).fetchall()
        return rows

    def raw_gloss(self, key):
        if not key:
            return None
        if key in self._gloss_cache:
            return self._gloss_cache[key]
        g = None
        if key in OV:
            g = OV[key]
        else:
            # 数字+量词
            m = re.match(r"^(\d+)(分|時間|日|週間|ヶ月|か月|年|円|人|個|枚|回|％|%|時|点)$", key)
            if m:
                unit = {"分": "分钟", "時間": "小时", "日": "天", "週間": "周", "ヶ月": "个月",
                        "か月": "个月", "年": "年", "円": "日元", "人": "人", "個": "个",
                        "枚": "张", "回": "次", "％": "%", "%": "%", "時": "点", "点": "件"}[m.group(2)]
                g = m.group(1) + unit if m.group(2) not in ("％", "%") else m.group(1) + "%"
            if g is None and key.endswith("する") and len(key) > 2:
                g = self.raw_gloss(key[:-2])
        if g is None:
            rows = self.lookup(key)
            if rows:
                try:
                    senses = json.loads(rows[0][3])
                    if senses and senses[0].get("gloss"):
                        raw = senses[0]["gloss"][0]
                        raw = re.sub(r"（[^）]*）|\([^)]*\)", "", raw)
                        g = re.split(r"[；;]", raw)[0].strip(" 、。")
                except Exception:
                    g = None
        self._gloss_cache[key] = g
        return g

    def word_zh(self, tok):
        if tok.surface in (":", "："):
            return ":"
        if tok.surface in ("〜", "~"):
            return "~"
        if tok.p2 == "数":
            return self.raw_gloss(tok.surface) or tok.surface
        for key in (tok.surface, tok.base):
            g = self.raw_gloss(key)
            if g:
                return g
        return ""

    # ---------- 分词 / 合并 ----------
    def tokenize(self, text):
        out = []
        for jt in _tok.tokenize(text):
            p = jt.part_of_speech.split(",")
            out.append(T(jt.surface, p[:4], jt.base_form, jt.infl_type, jt.infl_form))
        return out

    def merge(self, toks):
        # この度 / 数字+量词 / 名词复合词
        out = []
        i = 0
        while i < len(toks):
            t = toks[i]
            if t.surface == "この" and i + 1 < len(toks) and toks[i + 1].surface == "度":
                out.append(T("この度", ["名詞", "一般"], "この度")); i += 2; continue
            if t.p1 == "名詞" and t.p2 == "数" and i + 1 < len(toks) and toks[i + 1].p1 == "名詞" and toks[i + 1].p2 == "接尾" and toks[i + 1].surface in ("分", "時間", "日", "円", "人", "個", "枚", "回", "％", "%", "点"):
                out.append(T(t.surface + toks[i + 1].surface, ["名詞", "数"], t.surface + toks[i + 1].surface)); i += 2; continue
            if t.p1 in ("名詞", "接頭詞", "接尾") and t.surface not in PREFIX_DROP:
                best = None
                for j in range(i + 2, min(i + 6, len(toks)) + 1):
                    sub = toks[i:j]
                    if not all(x.p1 in ("名詞", "接頭詞", "接尾") for x in sub):
                        break
                    joined = "".join(x.surface for x in sub)
                    if joined in self.forms or joined in OV or joined in EXTRA_MERGE:
                        best = (j, joined)
                if best and best[0] - i >= 2:
                    out.append(T(best[1], ["名詞", "一般"], best[1])); i = best[0]; continue
            out.append(t); i += 1
        for t in out:
            if t.surface == "推し":
                t.p = ["名詞", "一般", "*", "*"]
        return out

    # ---------- 子句切分 ----------
    @staticmethod
    def _clause_end(cur):
        if not cur:
            return False
        last = cur[-1]
        if last.p1 in ("動詞", "形容詞", "助動詞"):
            return True
        if last.p1 == "助詞":
            if last.p2 == "接続助詞":
                return True
            if last.surface == "で" and len(cur) >= 2 and cur[-2].p1 in ("名詞", "形容動詞語幹", "形容詞"):
                return True
        return False

    def split_clauses(self, toks):
        clauses, cur = [], []
        aux_next = ("くださる", "もらう", "もらえる", "くれる", "あげる", "いただく", "しまう",
                    "おく", "みる", "いる", "ある", "いく", "くる", "いたす")
        for i, t in enumerate(toks):
            if t.surface in ("、", "，", ","):
                if cur and self._clause_end(cur):
                    conn = "comma"
                    if cur[-1].p1 == "助詞" and cur[-1].surface == "で" and cur[-1].p2 == "格助詞" and len(cur) >= 2 and cur[-2].p1 in ("名詞", "形容動詞語幹"):
                        cur = cur[:-1]
                        conn = "te_cop"
                    clauses.append((cur, conn)); cur = []
                continue
            if t.p1 == "助詞" and t.p2 == "接続助詞":
                nxt = toks[i + 1] if i + 1 < len(toks) else None
                if t.surface in ("て", "で"):
                    if nxt is not None and ((nxt.p1 == "動詞" and nxt.p2 == "非自立") or nxt.base in ("くださる", "もらう", "くれる", "あげる", "いただく", "しまう", "おく", "みる", "いる", "ある", "いく", "くる", "いたす")):
                        cur.append(t); continue
                    if nxt is not None and nxt.p1 == "助動詞":
                        cur.append(t); continue
                    clauses.append((cur, "te")); cur = []; continue
                if t.surface == "と":
                    clauses.append((cur, "to")); cur = []; continue
                if t.surface in ("ば", "たら", "なら"):
                    clauses.append((cur, t.surface)); cur = []; continue
                if t.surface in ("が", "けど", "けれど", "けれども", "のに", "から", "ので", "し", "ながら", "たり"):
                    clauses.append((cur, t.surface)); cur = []; continue
            cur.append(t)
        if cur:
            clauses.append((cur, "end"))
        return clauses

    # ---------- 名词短语 ----------
    def np_zh(self, toks, depth=0):
        if not toks or depth > 6:
            return ""
        toks = list(toks)
        # 去掉敬语接头词 お/ご
        while toks and toks[0].p1 == "接頭詞" and toks[0].surface in PREFIX_DROP:
            toks = toks[1:]
        if not toks:
            return ""
        # 末尾 まで
        if toks[-1].surface == "まで" and len(toks) > 1:
            return "到" + self.np_zh(toks[:-1], depth + 1) + "为止"
        # 疑问词/数量词单 token
        if len(toks) == 1:
            return self.word_zh(toks[0])
        # 指示词
        if toks[0].p1 == "連体詞":
            det = {"この": "这", "その": "那", "あの": "那", "どの": "哪"}.get(toks[0].surface, "")
            rest = toks[1:]
            nz = self.np_zh(rest, depth + 1)
            if nz:
                measure = "家" if any(k in nz for k in ("店", "咖啡馆", "餐厅", "定食")) else "个"
                return det + measure + nz
        # 关系从句 + 名词：…を用いた 日本語の機械翻訳手法
        last_pred = None
        for i, t in enumerate(toks[:-1]):
            if t.p1 == "動詞" or (t.p1 == "助動詞" and t.base in ("た", "ない", "たい")):
                last_pred = i
        if last_pred is not None:
            lz = self.translate_clause(toks[:last_pred + 1], relative=True)
            rz = self.np_zh(toks[last_pred + 1:], depth + 1)
            if lz and rz:
                if rz.startswith(("日语", "英语", "中文", "汉语")):
                    rz = rz.replace("的", "", 1)
                return lz + "的" + rz
        # の：找第一个顶层 の
        for k, t in enumerate(toks):
            if t.p1 == "助詞" and t.surface == "の":
                left, right = toks[:k], toks[k + 1:]
                if not left or not right:
                    continue
                rz = self.np_zh(right, depth + 1)
                # 来週の金曜日 -> 下周五
                if len(left) == 1 and left[0].surface in ("来週", "今週", "先週"):
                    return self.np_zh(left, depth + 1) + rz
                # Aで人気
                if len(left) >= 3 and left[-1].surface == "人気" and any(x.surface == "で" for x in left):
                    di = max(i for i, x in enumerate(left) if x.surface == "で")
                    a = self.np_zh(left[:di], depth + 1)
                    return "在" + a + "很受欢迎" + "的" + rz
                # 左边含动词 -> 关系从句
                if any(x.p1 in ("動詞", "形容詞") or x.base in ("た",) for x in left):
                    lz = self.translate_clause(left, relative=True)
                    if lz:
                        return lz + "的" + rz
                lz = self.np_zh(left, depth + 1)
                if lz:
                    return lz + "的" + rz
                return rz
        # 形容词 + 名词
        out = []
        for i, t in enumerate(toks):
            if t.p1 == "形容詞":
                g = self.word_zh(t)
                if g:
                    out.append(g)
            elif t.p1 == "助詞":
                if t.surface == "で":
                    # AでB（例：地元で人気）已在上面处理；其余简单加"在"
                    pass
                continue
            elif t.p1 == "接頭詞" and t.surface in PREFIX_DROP:
                continue
            elif t.p1 == "動詞" or t.p1 == "助動詞":
                continue
            else:
                g = self.word_zh(t)
                if g:
                    out.append(g)
        return "".join(out)

    # ---------- 要求句：〜てください ----------
    def _req(self, toks):
        # toks 最后一个 token 是 ください
        rest = toks[:-1]
        if not rest:
            return "请"
        # 〜ないように (注意して) ください
        for i, t in enumerate(rest):
            if t.surface == "よう" and i >= 2 and rest[i - 1].surface == "ない":
                v = rest[i - 2]
                after = rest[i + 2:] if i + 2 < len(rest) else []
                # after 可能是 [注意, し] 或 [注意, し, て]
                while after and after[-1].surface == "て":
                    after = after[:-1]
                z = self._req_core(after) if after else ""
                vzh = self.raw_gloss(v.base) or self.word_zh(v) or ""
                return ("请" + z + "不要" + vzh).strip()
        return "请" + self._req_core(rest)

    def _req_core(self, rest):
        # 〜までお待ちください → 请等到……
        if any(t.surface == "まで" for t in rest):
            mi = max(i for i, t in enumerate(rest) if t.surface == "まで")
            sub, after = rest[:mi], rest[mi + 1:]
            if after:
                return "等到" + self.translate_clause(sub) + "为止"
        if rest[-1].surface == "て":
            core = rest[:-1]
            if core and core[-1].p1 == "動詞" and core[-1].p2 == "非自立" and core[-1].base in ("いたす",):
                core = core[:-1]
            return self.translate_clause(core)
        # ご確認ください / お申し付けください：接头词 + サ変名詞 → 动词
        if rest[-1].p1 == "名詞" and rest[-1].p2 == "サ変接続":
            if len(rest) >= 2 and rest[-2].p1 == "接頭詞" and rest[-2].surface in PREFIX_DROP:
                core = rest[:-2] + [rest[-1], T("する", ["動詞", "自立"], "する")]
                return self.translate_clause(core)
            if rest[-1].surface.startswith(("お", "ご")) and len(rest[-1].surface) > 1:
                core = rest[:-1] + [T(rest[-1].surface[1:], ["名詞", "サ変接続"], rest[-1].surface[1:]),
                                    T("する", ["動詞", "自立"], "する")]
                return self.translate_clause(core)
        return self.translate_clause(rest)

    def _polite_request(self, rest):
        """…は…でお願いします → 请在…做…"""
        if not rest:
            return "请"
        for i, t in enumerate(rest):
            if t.p1 == "助詞" and t.p2 == "係助詞" and t.surface in ("は", "も"):
                topic = self.np_zh(rest[:i])
                after = rest[i + 1:]
                if after and after[-1].p1 == "助詞" and after[-1].surface in ("で", "に"):
                    role = after[-1].surface
                    z = self.np_zh(after[:-1])
                    if z.startswith("到") and z.endswith("为止"):
                        return "请在" + z[1:-2] + "之前" + topic
                    if role == "で":
                        return "请在" + z + topic
                    return "请" + z + topic
                z = self.np_zh(after)
                return "请" + z + topic
        if rest and rest[-1].p1 == "助詞" and rest[-1].surface == "を":
            return "请" + self.np_zh(rest[:-1])
        return "请" + self.translate_clause(rest)

    # ---------- 子句翻译 ----------
    def translate_clause(self, toks, relative=False):
        toks = list(toks)
        # 句尾语气词
        q = False
        while toks and toks[-1].p1 == "助詞" and toks[-1].p2 == "終助詞":
            if toks[-1].surface == "か":
                q = True
            toks = toks[:-1]
        if not toks:
            return ""
        # ください
        if toks[-1].p1 == "動詞" and toks[-1].base == "くださる":
            return self._req(toks) + ("吗" if q else "")
        # 句尾 で（中顿 copula）理论上已被切走
        if len(toks) >= 2 and toks[-1].surface == "で" and toks[-1].p1 == "助詞" and toks[-1].p2 == "格助詞" and toks[-2].p1 in ("名詞", "形容動詞語幹"):
            toks = toks[:-1]
        # 助动词链
        aux = []
        while len(toks) > 1 and toks[-1].p1 == "助動詞":
            aux.insert(0, toks.pop())
        if not toks:
            return ""
        # 非自立补助动词（いたす、しまう 等）：吃掉后继续
        benefactive = None
        progressive = False
        while len(toks) >= 2 and toks[-1].p1 == "動詞" and toks[-1].p2 == "非自立":
            v = toks[-1].base
            if v == "いたす":
                toks = toks[:-1]
                if toks and toks[-1].p1 == "名詞" and toks[-1].p2 == "サ変接続":
                    toks.append(T("する", ["動詞", "自立"], "する"))
                continue
            if v in ("もらう", "もらえる", "くれる", "あげる", "いただく"):
                benefactive = v
                toks = toks[:-1]
                if toks and toks[-1].surface in ("て", "で"):
                    toks = toks[:-1]
                break
            if v in ("いる", "おる"):
                toks = toks[:-1]
                if toks and toks[-1].surface in ("て", "で"):
                    toks = toks[:-1]
                progressive = True
                continue
            if v in ("しまう", "おく", "みる", "ある", "いく", "くる"):
                toks = toks[:-1]
                continue
            break

        has = lambda b: any(a.base == b or a.surface == b for a in aux)
        neg = any(a.base in ("ない", "ぬ", "ず", "ん") or a.surface in ("ん", "ず") for a in aux)
        want = has("たい")
        past = has("た")
        question = q or has("か")

        last = toks[-1]
        # ---- 动词结尾 ----
        if last.p1 == "動詞":
            # れる/られる 接尾 passive
            args = []
            pred = None
            passive = False
            if last.p2 == "接尾" and last.base in ("れる", "られる") and len(toks) >= 2 and toks[-2].p1 == "動詞":
                comb = toks[-2].surface + last.surface
                pred = self.raw_gloss(comb)
                if not pred and len(toks) >= 3 and toks[-3].p1 == "名詞":
                    pred = "被" + (self.raw_gloss(toks[-3].surface + "する") or self.word_zh(toks[-3]))
                    args = toks[:-3]
                else:
                    args = toks[:-2]
                if not pred:
                    pred = "被" + self.word_zh(toks[-2])
                passive = True
            # いただける：ご利用いただけます → 可以使用
            elif last.base in ("いただける", "いただく") and len(toks) >= 2 and toks[-2].p1 == "名詞":
                j = len(toks) - 2
                if j >= 1 and toks[j - 1].p1 == "接頭詞" and toks[j - 1].surface in PREFIX_DROP:
                    j -= 1
                noun = toks[-2]
                pred = "可以" + (self.raw_gloss(noun.surface + "する") or self.word_zh(noun))
                if progressive:
                    pred = "正在" + pred
                return self._assemble(toks[:j], pred, neg=neg, want=want, past=past,
                                      benefactive=benefactive, relative=relative)
            # となる
            elif last.base == "なる" and len(toks) >= 3 and toks[-2].surface == "と":
                # と 之前的名词短语（到上一个助词为止）
                j = 0
                for k in range(len(toks) - 3, -1, -1):
                    if toks[k].p1 == "助詞" and toks[k].p2 in ("係助詞", "格助詞"):
                        j = k + 1
                        break
                noun = toks[j:-2]
                nz = self.np_zh(noun)
                pred = "将" + nz if nz else "成为"
                args = toks[:j]
            elif last.base == "する" and len(toks) >= 2 and toks[-2].surface == "お願い":
                return self._polite_request(toks[:-2])
            elif last.base == "する" and len(toks) >= 2 and toks[-2].p1 == "名詞":
                phrase = toks[-2].surface + "する"
                pred = self.raw_gloss(phrase) or self.raw_gloss("する") or "做"
                args = toks[:-2]
            else:
                b = last.base if last.base != "*" else last.surface
                pred = self.raw_gloss(b)
                if not pred:
                    # 可能 base 形式不在库里，试 surface
                    pred = self.raw_gloss(last.surface) or self.word_zh(last)[:]
                args = toks[:-1]
            if not pred:
                pred = self.word_zh(last) or ""
            if benefactive:
                # 组合固定搭配：教えてもらう -> 学到
                full = (toks[-1].base if last.p1 == "動詞" else "") + "てもらう"
                for cand in (full, toks[-1].surface + "てもらう"):
                    if cand in VERB_PHRASES:
                        pred = VERB_PHRASES[cand]; break
            if progressive and not passive:
                pred = "正在" + pred
            if want:
                pred = "想" + pred
            if neg:
                pred = "不" + pred
            if past and not relative:
                pred += "了"
            if question:
                pred += "吗"
            return self._assemble(args, pred, neg=neg, want=want, past=past,
                                  benefactive=benefactive, relative=relative)
        # ---- 形容词结尾 ----
        if last.p1 == "形容詞":
            pred = self.word_zh(last)
            if neg:
                pred = "不" + pred
            if past and not relative:
                pred += "了"
            if question:
                pred += "吗"
            return self._assemble(toks[:-1], pred, neg=neg, want=want, past=past,
                                  benefactive=benefactive, relative=relative)
        # ---- 名词 / 形容动词：名词谓语句 ----
        # 助动词里可能有 です/だ；若没有则也算名词句
        copula = any(a.base in ("です", "だ", "である") for a in aux) or not aux
        return self._nominal(toks, question)

    def _nominal(self, toks, question=False):
        # は/も 主题
        topic = None
        for i, t in enumerate(toks):
            if t.p1 == "助詞" and t.p2 == "係助詞" and t.surface in ("は", "も"):
                topic = self.np_zh(toks[:i])
                rest = toks[i + 1:]
                break
        if topic is None:
            rest = toks
        rz = self.np_zh(rest)
        if not rz:
            return topic or ""
        if topic and rz.endswith("为止"):
            s = topic + rz
        elif topic:
            s = topic + "是" + rz
        else:
            s = rz
        return s + ("吗" if question else "")

    # ---------- 动词句组装 ----------
    def _assemble(self, args, pred, neg=False, want=False, past=False, benefactive=None, relative=False):
        phrases = []
        cur = []
        i = 0
        last_idx = {}
        for idx, tt in enumerate(args):
            if tt.p1 == "助詞" and tt.p2 in ("係助詞", "格助詞", "副助詞"):
                last_idx[tt.surface] = idx
        while i < len(args):
            t = args[i]
            if t.p1 == "副詞" or (t.p1 == "名詞" and (t.p2 == "副詞可能" or t.surface in ADV_WORDS)):
                if cur:
                    phrases.append(("bare", cur)); cur = []
                phrases.append(("adv", [t])); i += 1; continue
            cur.append(t)
            if t.p1 == "助詞" and t.p2 in ("係助詞", "格助詞", "副助詞") and i == last_idx.get(t.surface, -1):
                role = t.surface
                ph = cur[:-1]
                cur = []
                # では
                if role == "は" and not ph and phrases and phrases[-1][0] == "で":
                    role0, ph0 = phrases.pop(); phrases.append(("では", ph0)); i += 1; continue
                phrases.append((role, ph))
            i += 1
        if cur:
            phrases.append(("bare", cur))

        receive = (benefactive in ("もらう", "もらえる", "いただく")) or (pred in ("能得到", "得到"))
        topics, advs, fronts, subject, obj = [], [], [], "", ""
        obj_ph = None
        for role, ph in phrases:
            if not ph:
                continue
            z = self.np_zh(ph)
            if role == "adv" or role == "bare" and len(ph) == 1 and ph[0].p1 in ("副詞",) :
                if z: advs.append(z)
            elif role in ("は", "も"):
                if z: topics.append(z + ("也" if role == "も" else ""))
            elif role == "が":
                if receive: obj_ph = z
                else: subject = z
            elif role == "を":
                obj_ph = z
            elif role == "では":
                if z: fronts.append("在" + z + "中")
            elif role == "に":
                if benefactive:
                    fronts.append("从" + z + "那里")
                else:
                    fronts.append("在" + z)
            elif role == "で":
                fronts.append("在" + z)
            elif role == "から":
                fronts.append("从" + z)
            elif role == "へ":
                fronts.append("向" + z)
            elif role == "まで":
                fronts.append("到" + z + "为止")
            elif role == "と":
                fronts.append("和" + z)
            elif role == "より":
                fronts.append("比" + z)
            elif role == "bare":
                if z:
                    # 带 の 的裸名词短语一般是话题（推しの生誕祭、絶対行きたい）；不然按宾语处理
                    if any(x.surface == "の" for x in ph):
                        topics.append(z)
                    elif obj_ph is None:
                        obj_ph = z
                    else:
                        fronts.append(z)
            else:
                if z: fronts.append(z)

        # 特殊：〜行列ができる → 排队
        if pred in ("能够", "可以", "能") and "队伍" in subject:
            subject = ""
            pred = "排队"
        # 从车站 + 在步行5分钟的地方 → 从车站步行5分钟的地方
        merged_fronts = []
        k = 0
        while k < len(fronts):
            if k + 1 < len(fronts) and fronts[k].startswith("从") and fronts[k + 1].startswith("在") and "步行" in fronts[k + 1]:
                merged_fronts.append(fronts[k] + fronts[k + 1][1:]); k += 2
            else:
                merged_fronts.append(fronts[k]); k += 1
        fronts = merged_fronts

        parts = []
        if topics: parts.append("".join(topics) + ("，" if advs else ""))
        if advs: parts.append("".join(advs))
        for f in fronts: parts.append(f)
        if subject: parts.append(subject)
        parts.append(pred)
        if obj_ph: parts.append(obj_ph)
        return "".join(parts)

    # ---------- 整句 ----------
    def translate(self, text):
        toks = self.tokenize(text)
        # 按句末标点切
        segs, cur = [], []
        for t in toks:
            if t.p1 == "記号" and t.surface in ("。", "！", "？", "!", "?"):
                if cur: segs.append((cur, t.surface)); cur = []
            elif t.p1 == "記号" and t.surface == "・":
                if cur: segs.append((cur, "，")); cur = []
            else:
                cur.append(t)
        if cur: segs.append((cur, ""))
        out = []
        for stoks, endmark in segs:
            mt = self.merge(stoks)
            clauses = self.split_clauses(mt)
            s = ""
            for i, (ct, conn) in enumerate(clauses):
                if not ct:
                    continue
                txt = self.translate_clause(ct)
                if conn == "to":
                    # …といい → 要是…就好了
                    nxt = clauses[i + 1][0] if i + 1 < len(clauses) else []
                    nxt_txt = self.translate_clause(nxt) if nxt else ""
                    if nxt_txt in ("好", "不错", "好。", ""):
                        s += txt + "就好了"
                        # 跳过下一个子句
                        clauses[i + 1] = ([], "skip")
                        continue
                    s += txt + "的话，"
                elif conn == "te":
                    s += txt + "，"
                elif conn == "te_cop":
                    s += txt + "，"
                elif conn in CONN_JOIN:
                    s += txt + CONN_JOIN[conn]
                else:
                    s += txt
            s = s.rstrip("，")
            s += endmark or ""
            out.append(s)
        return "".join(out)


if __name__ == "__main__":
    mt = RuleMT()
    TESTS = [
        "この店は地元で人気の定食屋で、毎日行列ができる。",
        "本論文では、大規模言語モデルを用いた日本語の機械翻訳手法を提案する。",
        "推しの生誕祭、絶対行きたい！チケット取れるといいな。",
        "期間限定メニューを注文すると、オリジナルグッズがもらえます。",
        "アルバイト先の先輩に、仕事のコツを教えてもらった。",
        "このイベントは雨天中止となります。あらかじめご了承ください。",
        "駅から徒歩5分のところに、新しいカフェがオープンしました。",
        "お会計は先払いです。番号が呼ばれるまでお待ちください。",
        "提出期限は来週の金曜日までです。遅れないように注意してください。",
        "この度、弊社の新製品発売を記念して、キャンペーンを開催いたします。",
        "本日限定！全品10％オフ",
        "入場無料・予約不要",
        "営業時間 10:00〜19:00",
        "定休日：毎週水曜日",
        "店内飲食禁止",
        "撮影OK",
    ]
    for s in TESTS:
        try:
            print("日:", s)
            print("中:", mt.translate(s))
        except Exception as e:
            print("!! ERROR:", type(e).__name__, e)
        print()
