#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""把 Tomoshi 开放词典 + 自定义俚语种子表，压成 App 用的精简离线 SQLite 词典。

用法:
    python build_dict.py --tomoshi tomoshi-dict-open.db --slang data/slang_zh.json --out dict.db

输出表:
    entries(id, common, jlpt, rank, kanji, kana, senses, source, tags)
        senses = JSON: [{"pos":[], "misc":[], "gloss":["中文释义",...], "note":""}]
        kanji / kana 用 "|" 拼接多个写法
        source = "tomoshi" | "slang"
    forms(text, entry_id, is_kana, is_common)   查询索引：写法 -> 词条
    meta(key, value)
"""
import argparse
import json
import os
import sqlite3
import sys
import time
from datetime import datetime, timezone

SCHEMA = """
CREATE TABLE entries (
    id      INTEGER PRIMARY KEY,
    common  INTEGER NOT NULL DEFAULT 0,
    jlpt    INTEGER,
    rank    INTEGER,
    kanji   TEXT NOT NULL DEFAULT '',
    kana    TEXT NOT NULL DEFAULT '',
    senses  TEXT NOT NULL,
    source  TEXT NOT NULL DEFAULT 'tomoshi',
    tags    TEXT NOT NULL DEFAULT ''
);
CREATE TABLE forms (
    text     TEXT NOT NULL,
    entry_id INTEGER NOT NULL,
    is_kana  INTEGER NOT NULL DEFAULT 0,
    is_common INTEGER NOT NULL DEFAULT 0,
    PRIMARY KEY (text, entry_id)
);
CREATE TABLE meta (key TEXT PRIMARY KEY, value TEXT);
"""

SLANG_ID_BASE = 9_000_000
SLANG_TAGS = {"tags": "标签"}


def dumps(obj):
    return json.dumps(obj, ensure_ascii=False, separators=(",", ":"))


def build(tomoshi_path, slang_path, out_path):
    t0 = time.time()
    if os.path.exists(out_path):
        os.remove(out_path)
    src = sqlite3.connect(tomoshi_path)
    dst = sqlite3.connect(out_path)
    dst.executescript(SCHEMA)
    dst.execute("PRAGMA journal_mode=OFF")
    dst.execute("PRAGMA synchronous=OFF")
    dst.execute("PRAGMA temp_store=MEMORY")

    jlpt = {}
    for entry_id, level in src.execute("SELECT entry_id, level FROM vocab_jlpt"):
        jlpt[int(entry_id)] = level
    rank = {}
    for entry_id, r in src.execute("SELECT entry_id, rank FROM freq_rank"):
        rank[int(entry_id)] = r

    kept = 0
    skipped = 0
    stem_forms = []   # い形容词去掉词尾「い」的干形别名：エモい→エモ、ヤバい→ヤバ
    pending = []
    insert_sql = (
        "INSERT INTO entries(id, common, jlpt, rank, kanji, kana, senses, source) "
        "VALUES (?,?,?,?,?,?,?,?)"
    )
    for eid, is_common, data in src.execute("SELECT id, is_common, data FROM entries"):
        eid = int(eid)  # Tomoshi 这个表里 id 是 TEXT，输出库里统一成整数
        d = json.loads(data)
        senses = []
        for s in d.get("senses", []):
            gloss = [g["text"] for g in s.get("glosses", []) if g.get("lang") == "zho" and g.get("text")]
            if not gloss:
                continue
            senses.append({
                "pos": s.get("pos", []),
                "misc": s.get("misc", []),
                "gloss": gloss,
                "note": s.get("notes") or "",
            })
        if not senses:
            skipped += 1
            continue
        if any("adjective (keiyoushi)" in s.get("pos", []) for s in d.get("senses", [])):
            for k in d.get("kana", []):
                kt = k["text"]
                if len(kt) >= 3 and kt.endswith("い"):
                    stem_forms.append((kt[:-1], eid, 1, 0))
        kanji = "|".join(k["text"] for k in d.get("kanji", []))
        kana = "|".join(k["text"] for k in d.get("kana", []))
        pending.append((eid, 1 if is_common else 0, jlpt.get(eid), rank.get(eid), kanji, kana, dumps(senses), "tomoshi"))
        kept += 1
        if len(pending) >= 2000:
            dst.executemany(insert_sql, pending)
            pending.clear()
    if pending:
        dst.executemany(insert_sql, pending)
        pending.clear()

    # forms：只保留已经进 entries 的
    have = {r[0] for r in dst.execute("SELECT id FROM entries")}
    f_pending = []
    f_count = 0
    for text, entry_id, is_kana, is_common in src.execute(
        "SELECT text, entry_id, is_kana, is_common FROM forms"
    ):
        entry_id = int(entry_id)
        if entry_id in have:
            f_pending.append((text, entry_id, is_kana or 0, is_common or 0))
            f_count += 1
        if len(f_pending) >= 5000:
            dst.executemany("INSERT OR IGNORE INTO forms(text, entry_id, is_kana, is_common) VALUES (?,?,?,?)", f_pending)
            f_pending.clear()
    if f_pending:
        dst.executemany("INSERT OR IGNORE INTO forms(text, entry_id, is_kana, is_common) VALUES (?,?,?,?)", f_pending)
    dst.executemany("INSERT OR IGNORE INTO forms(text, entry_id, is_kana, is_common) VALUES (?,?,?,?)", stem_forms)

    # 自定义俚语层
    slang = json.load(open(slang_path, encoding="utf-8"))
    slang_entries = slang.get("entries", [])
    slang_rows = []
    slang_forms = []
    for i, e in enumerate(slang_entries):
        eid = SLANG_ID_BASE + i
        term = e["term"]
        reading = e.get("reading", term)
        sense = {
            "pos": e.get("pos", []),
            "misc": [x for x in e.get("tags", [])],
            "gloss": e.get("gloss", []),
            "note": e.get("note", ""),
            "tags": e.get("tags", []),
        }
        if e.get("examples"):
            sense["examples"] = e["examples"]
        slang_rows.append((eid, 1, None, 0, term, reading, dumps([sense]), "slang", "|".join(e.get("tags", []))))
        forms = {term, reading}
        for a in e.get("aliases", []):
            forms.add(a)
        # 〜み / 激〜 这类接头接尾词：去掉波浪号也能查到
        if "〜" in term:
            forms.add(term.replace("〜", ""))
        for f in forms:
            if f:
                slang_forms.append((f, eid, 0, 1))
    dst.executemany(
        "INSERT INTO entries(id, common, jlpt, rank, kanji, kana, senses, source, tags) VALUES (?,?,?,?,?,?,?,?,?)",
        slang_rows,
    )
    dst.executemany("INSERT OR IGNORE INTO forms(text, entry_id, is_kana, is_common) VALUES (?,?,?,?)", slang_forms)

    dst.execute("CREATE INDEX idx_forms_text ON forms(text)")
    dst.execute("CREATE INDEX idx_forms_entry ON forms(entry_id)")
    meta = {
        "schema_version": "1",
        "built_at": datetime.now(timezone.utc).isoformat(timespec="seconds"),
        "source_tomoshi": "tomoshi-dict-open.db v2026-11-16 (CC-BY-SA-4.0, JMdict-derived Chinese glosses © Y1Z / EDRDG)",
        "source_slang": f"slang_zh.json v{slang.get('version', '?')} ({slang.get('license', '')})",
        "slang_entries": str(len(slang_rows)),
        "entry_count": str(kept + len(slang_rows)),
    }
    dst.executemany("INSERT INTO meta(key, value) VALUES (?,?)", meta.items())
    dst.commit()
    dst.execute("VACUUM")
    dst.execute("ANALYZE")
    dst.commit()
    dst.close()
    src.close()

    size_mb = os.path.getsize(out_path) / 1024 / 1024
    print(f"完成: {out_path}  {size_mb:.1f} MB  {time.time() - t0:.1f}s")
    print(f"entries: tomoshi {kept} (跳过无中文释义 {skipped}) + slang {len(slang_rows)}")
    print(f"forms: {f_count} (另加形容词干形别名 {len(stem_forms)}) + slang {len(slang_forms)}")


if __name__ == "__main__":
    ap = argparse.ArgumentParser()
    ap.add_argument("--tomoshi", required=True)
    ap.add_argument("--slang", required=True)
    ap.add_argument("--out", required=True)
    a = ap.parse_args()
    build(a.tomoshi, a.slang, a.out)
