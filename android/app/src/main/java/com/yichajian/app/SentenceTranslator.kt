package com.yichajian.app

import com.atilika.kuromoji.ipadic.Tokenizer

data class TranslationResult(val text: String, val confident: Boolean)

/**
 * 离线规则句译（Python 原型 rule_mt.py 的 Kotlin 移植，精简版）。
 * kuromoji 分词 → 选义 → 助词/活用重排 → 成句。只覆盖常见日常句式。
 */
class SentenceTranslator(private val dict: DictDb) {
    private val tokenizer: Tokenizer? by lazy { try { Tokenizer() } catch (t: Throwable) { null } }
    private val cache = HashMap<String, String?>()
    private var uncertain = false

    private val ov = mapOf(
        "この" to "这", "その" to "那", "あの" to "那", "どの" to "哪", "この度" to "此次",
        "店" to "店", "地元" to "当地", "人気" to "受欢迎", "定食屋" to "定食店",
        "毎日" to "每天", "行列" to "队伍", "本論文" to "本文", "論文" to "论文",
        "大規模" to "大规模", "言語" to "语言", "モデル" to "模型", "日本語" to "日语",
        "機械翻訳" to "机器翻译", "手法" to "方法", "推し" to "我推", "生誕祭" to "生日庆典",
        "チケット" to "票", "期間限定" to "期间限定", "メニュー" to "菜单", "オリジナル" to "原创",
        "グッズ" to "周边商品", "オリジナルグッズ" to "原创周边商品", "アルバイト先" to "打工处",
        "先輩" to "前辈", "仕事" to "工作", "コツ" to "诀窍", "イベント" to "活动", "雨天" to "雨天",
        "雨天中止" to "遇雨取消", "中止" to "取消", "駅" to "车站", "徒歩" to "步行", "ところ" to "地方",
        "カフェ" to "咖啡馆", "会計" to "结账", "先払い" to "先付款", "番号" to "号码",
        "提出期限" to "提交截止日期", "期限" to "截止日期", "来週" to "下周", "金曜日" to "周五",
        "弊社" to "本公司", "新製品発売" to "新产品上市", "新製品" to "新产品", "発売" to "发售",
        "キャンペーン" to "促销活动", "入場" to "入场", "無料" to "免费", "入場無料" to "免费入场",
        "予約不要" to "无需预约", "不要" to "无需", "本日" to "今天", "限定" to "限定", "毎週" to "每周",
        "水曜日" to "周三", "営業時間" to "营业时间", "定休日" to "休息日", "OK" to "可以", "オフ" to "折扣",
        "予約" to "预约", "店内" to "店内", "飲食" to "饮食", "撮影" to "拍照", "全品" to "全部商品",
        "用いる" to "使用", "提案する" to "提出", "行く" to "去", "取れる" to "能拿到",
        "注文する" to "点", "注文" to "点餐", "ご注文" to "点餐", "もらう" to "得到", "もらえる" to "能得到",
        "教える" to "教", "なる" to "成为", "オープンする" to "开业", "呼ばれる" to "被叫到",
        "待つ" to "等待", "お待ち" to "等候", "遅れる" to "迟到", "注意する" to "注意", "記念する" to "纪念",
        "開催する" to "举办", "提案" to "提案", "記念" to "纪念", "開催" to "举办", "教えてもらう" to "学到",
        "新しい" to "新", "いい" to "好", "ない" to "不", "絶対" to "绝对", "あらかじめ" to "事先",
        "了承" to "谅解", "ご了承" to "谅解", "ください" to "请",
        "食券機" to "售票机", "入荷" to "到货", "新商品" to "新商品", "送料" to "运费",
        "会員登録" to "会员注册", "スタッフ" to "工作人员", "募集" to "招募", "時給" to "时薪",
        "土日祝" to "周末及节假日", "混雑" to "拥挤", "改装中" to "正在装修", "只今" to "目前",
        "完売" to "售罄", "日替わり" to "每日更换", "おすすめ" to "推荐", "大盛り" to "大份",
        "アレルギー" to "过敏", "お持ち" to "有", "方" to "人", "お申し付け" to "告知", "申し付け" to "告知",
        "関係者" to "相关人员", "立入禁止" to "禁止入内", "足元" to "脚下", "貴重品" to "贵重物品",
        "ご自身" to "自己", "手すり" to "扶手", "おつかまり" to "扶好", "つかまり" to "扶住",
        "非常口" to "紧急出口", "東京行き" to "开往东京", "降りる" to "下车", "切符" to "车票",
        "購入" to "购买", "事前" to "提前", "荷物" to "行李", "お預かり" to "寄存", "預かる" to "保管",
        "朝" to "早上", "夜" to "晚上", "会議" to "会议", "連絡" to "联系", "向かう" to "前往",
        "週末" to "周末", "友達" to "朋友", "映画" to "电影", "見る" to "看", "お時間" to "时间",
        "お越し" to "光临", "応募" to "应聘", "払い戻し" to "退款", "到着" to "送达", "今しばらく" to "稍等",
        "伝票" to "单据", "内容" to "内容", "確認" to "确认", "QRコード" to "二维码", "読み取る" to "扫描",
        "駐車場" to "停车场", "台数" to "车位数量", "限り" to "有限", "子供連れ" to "带孩子", "連れ" to "带",
        "安心" to "安心", "ご利用" to "使用", "利用" to "使用", "恐れ入ります" to "不好意思",
        "お支払い" to "支付", "支払い" to "支付", "現金" to "现金", "ご来店" to "光临本店", "来店" to "来店",
        "所定" to "指定", "場所" to "地点", "喫煙" to "吸烟", "改装" to "改装", "土日" to "周末",
        "祝日" to "节假日", "予告" to "预告", "終了" to "结束", "場合" to "情况", "当日券" to "当日票",
        "販売" to "销售", "写真" to "照片", "お問い合わせ" to "咨询", "お気軽に" to "请随时", "不明" to "不明白",
    )
    private val prefixDrop = setOf("お", "ご")
    private val advWords = setOf("毎日", "絶対", "あらかじめ", "先に", "本日", "今回", "来週", "この度")
    private val extraMerge = setOf("生誕祭", "雨天中止", "新製品発売", "営業時間", "定休日", "入場無料", "提出期限")
    private val verbPhrases = mapOf("教えてもらう" to "学到", "教えてもらえる" to "能学到")
    private val connJoin = mapOf("ga" to "，但是", "kedo" to "，但是", "keredo" to "，但是", "noni" to "，却", "kara" to "，所以", "node" to "，所以", "shi" to "，而且")

    private data class ST(val surface: String, val p: List<String>, val base: String) {
        val p1 get() = p[0]
        val p2 get() = if (p.size > 1) p[1] else "*"
    }

    private val numRe = Regex("^(\\d+)(分|時間|日|週間|ヶ月|か月|年|円|人|個|枚|回|％|%|時|点)$")
    private val unitMap = mapOf("分" to "分钟", "時間" to "小时", "日" to "天", "週間" to "周", "ヶ月" to "个月", "か月" to "个月", "年" to "年", "円" to "日元", "人" to "人", "個" to "个", "枚" to "张", "回" to "次", "％" to "%", "%" to "%", "時" to "点", "点" to "件")

    // ---------------- 词典 ----------------
    private fun clean(raw: String): String {
        var s = raw.replace(Regex("（[^）]*）|\\([^)]*\\)"), "")
        s = s.split(Regex("[；;]")).first().trim(' ', '、', '。')
        return s
    }

    private fun rawGloss(keyIn: String?): String? {
        if (keyIn.isNullOrEmpty()) return null
        if (cache.containsKey(keyIn)) return cache[keyIn]
        var g: String? = null
        if (ov.containsKey(keyIn)) {
            g = ov[keyIn]
        } else {
            val m = numRe.matchEntire(keyIn)
            if (m != null) {
                val n = m.groupValues[1]; val u = unitMap[m.groupValues[2]] ?: ""
                g = if (u == "%") n + "%" else n + u
            }
            if (g == null && keyIn.endsWith("する") && keyIn.length > 2) g = rawGloss(keyIn.dropLast(2))
        }
        if (g == null) {
            val raw = dict.lookup(keyIn, 1).firstOrNull()?.senses?.firstOrNull()?.gloss?.firstOrNull()
            if (raw != null) g = clean(raw)
        }
        cache[keyIn] = g
        return g
    }

    private fun wordZh(t: ST): String {
        if (t.surface == ":" || t.surface == "：") return ":"
        if (t.surface == "〜" || t.surface == "~") return "~"
        if (t.p2 == "数") return rawGloss(t.surface) ?: t.surface
        for (k in listOf(t.surface, t.base)) rawGloss(k)?.let { return it }
        if (t.p1 in setOf("名詞", "動詞", "形容詞", "形容動詞", "副詞", "連体詞", "接頭詞")) uncertain = true
        return ""
    }

    // ---------------- 分词 / 合并 ----------------
    private fun tokenize(text: String): List<ST> {
        val tk = tokenizer ?: return emptyList()
        return tk.tokenize(text).map { t ->
            ST(
                t.surface,
                listOf(t.partOfSpeechLevel1 ?: "*", t.partOfSpeechLevel2 ?: "*", t.partOfSpeechLevel3 ?: "*", t.partOfSpeechLevel4 ?: "*"),
                if (t.baseForm == null || t.baseForm == "*") t.surface else t.baseForm,
            )
        }
    }

    private fun merge(toks: List<ST>): List<ST> {
        val out = ArrayList<ST>(); var i = 0
        val nounish = setOf("名詞", "接頭詞", "接尾")
        while (i < toks.size) {
            val t = toks[i]
            if (t.surface == "この" && i + 1 < toks.size && toks[i + 1].surface == "度") {
                out.add(ST("この度", listOf("名詞", "一般"), "この度")); i += 2; continue
            }
            if (t.p1 == "名詞" && t.p2 == "数" && i + 1 < toks.size && toks[i + 1].p1 == "名詞" && toks[i + 1].p2 == "接尾" && toks[i + 1].surface in setOf("分", "時間", "日", "円", "人", "個", "枚", "回", "％", "%", "点")) {
                val j = t.surface + toks[i + 1].surface
                out.add(ST(j, listOf("名詞", "数"), j)); i += 2; continue
            }
            if (t.p1 in nounish && t.surface !in prefixDrop) {
                var bestJ = -1; var bestS = ""
                for (j in i + 2..minOf(i + 5, toks.size)) {
                    val sub = toks.subList(i, j)
                    if (sub.any { it.p1 !in nounish }) break
                    val joined = sub.joinToString("") { it.surface }
                    if (dict.exists(joined) || ov.containsKey(joined) || joined in extraMerge) { bestJ = j; bestS = joined }
                }
                if (bestJ >= 0) { out.add(ST(bestS, listOf("名詞", "一般"), bestS)); i = bestJ; continue }
            }
            out.add(t); i++
        }
        return out.map { if (it.surface == "推し") ST(it.surface, listOf("名詞", "一般"), it.base) else it }
    }

    private fun clauseEnd(cur: List<ST>): Boolean {
        if (cur.isEmpty()) return false
        val last = cur.last()
        if (last.p1 in setOf("動詞", "形容詞", "助動詞")) return true
        if (last.p1 == "助詞") {
            if (last.p2 == "接続助詞") return true
            if (last.surface == "で" && cur.size >= 2 && cur[cur.size - 2].p1 in setOf("名詞", "形容動詞語幹", "形容詞")) return true
        }
        return false
    }

    private fun splitClauses(toks: List<ST>): List<Pair<List<ST>, String>> {
        val clauses = ArrayList<Pair<List<ST>, String>>()
        var cur = ArrayList<ST>()
        val auxNext = setOf("くださる", "もらう", "もらえる", "くれる", "あげる", "いただく", "しまう", "おく", "みる", "いる", "おる", "ある", "いく", "くる", "いたす")
        for ((i, t) in toks.withIndex()) {
            if (t.surface in setOf("、", "，", ",")) {
                if (cur.isNotEmpty() && clauseEnd(cur)) {
                    var conn = "comma"
                    if (cur.last().p1 == "助詞" && cur.last().surface == "で" && cur.last().p2 == "格助詞" && cur.size >= 2 && cur[cur.size - 2].p1 in setOf("名詞", "形容動詞語幹")) {
                        cur.removeAt(cur.size - 1); conn = "te_cop"
                    }
                    clauses.add(cur.toList() to conn); cur = ArrayList()
                }
                continue
            }
            if (t.p1 == "助詞" && t.p2 == "接続助詞") {
                val nxt = toks.getOrNull(i + 1)
                if (t.surface == "て" || t.surface == "で") {
                    if (nxt != null && ((nxt.p1 == "動詞" && nxt.p2 == "非自立") || nxt.base in auxNext)) { cur.add(t); continue }
                    if (nxt != null && nxt.p1 == "助動詞") { cur.add(t); continue }
                    clauses.add(cur.toList() to "te"); cur = ArrayList(); continue
                }
                if (t.surface == "と") { clauses.add(cur.toList() to "to"); cur = ArrayList(); continue }
                if (t.surface in setOf("ば", "たら", "なら")) { clauses.add(cur.toList() to t.surface); cur = ArrayList(); continue }
                if (t.surface in setOf("が", "けど", "けれど", "けれども", "のに", "から", "ので", "し", "ながら", "たり")) {
                    clauses.add(cur.toList() to t.surface); cur = ArrayList(); continue
                }
            }
            cur.add(t)
        }
        if (cur.isNotEmpty()) clauses.add(cur.toList() to "end")
        return clauses
    }

    // ---------------- 名词短语 ----------------
    private fun npZh(toksIn: List<ST>, depth: Int = 0): String {
        if (toksIn.isEmpty() || depth > 6) return ""
        var toks = toksIn
        while (toks.isNotEmpty() && toks[0].p1 == "接頭詞" && toks[0].surface in prefixDrop) toks = toks.drop(1)
        if (toks.isEmpty()) return ""
        if (toks.size > 1 && toks.last().surface == "まで") return "到" + npZh(toks.dropLast(1), depth + 1) + "为止"
        if (toks.size == 1) return wordZh(toks[0])
        if (toks[0].p1 == "連体詞") {
            val det = mapOf("この" to "这", "その" to "那", "あの" to "那", "どの" to "哪")[toks[0].surface] ?: ""
            val nz = npZh(toks.drop(1), depth + 1)
            if (nz.isNotEmpty()) {
                val measure = if (listOf("店", "咖啡馆", "餐厅", "定食").any { nz.contains(it) }) "家" else "个"
                return det + measure + nz
            }
        }
        var lastPred = -1
        for (i in 0 until toks.size - 1) {
            val t = toks[i]
            if (t.p1 == "動詞" || (t.p1 == "助動詞" && t.base in setOf("た", "ない", "たい"))) lastPred = i
        }
        if (lastPred >= 0) {
            val lz = translateClause(toks.subList(0, lastPred + 1), true)
            var rz = npZh(toks.drop(lastPred + 1), depth + 1)
            if (lz.isNotEmpty() && rz.isNotEmpty()) {
                if (rz.startsWith("日语") || rz.startsWith("英语") || rz.startsWith("中文") || rz.startsWith("汉语")) rz = rz.replaceFirst("的", "")
                return lz + "的" + rz
            }
        }
        for (k in toks.indices) {
            val t = toks[k]
            if (t.p1 == "助詞" && t.surface == "の") {
                val left = toks.subList(0, k); val right = toks.drop(k + 1)
                if (left.isEmpty() || right.isEmpty()) continue
                val rz = npZh(right, depth + 1)
                if (left.size == 1 && left[0].surface in setOf("来週", "今週", "先週")) return npZh(left, depth + 1) + rz
                if (left.size >= 3 && left.last().surface == "人気" && left.any { it.surface == "で" }) {
                    val di = left.indexOfLast { it.surface == "で" }
                    return "在" + npZh(left.subList(0, di), depth + 1) + "很受欢迎的" + rz
                }
                if (left.any { it.p1 == "動詞" || it.p1 == "形容詞" || it.base == "た" }) {
                    val lz = translateClause(left, true); if (lz.isNotEmpty()) return lz + "的" + rz
                }
                val lz = npZh(left, depth + 1); if (lz.isNotEmpty()) return lz + "的" + rz
                return rz
            }
        }
        val out = StringBuilder()
        for (t in toks) {
            when {
                t.p1 == "形容詞" -> out.append(wordZh(t))
                t.p1 == "助詞" -> {}
                t.p1 == "接頭詞" && t.surface in prefixDrop -> {}
                t.p1 == "動詞" || t.p1 == "助動詞" -> {}
                else -> out.append(wordZh(t))
            }
        }
        return out.toString()
    }

    // ---------------- 请求句 ----------------
    private fun req(toks: List<ST>): String {
        val rest = toks.dropLast(1)
        if (rest.isEmpty()) return "请"
        for (i in rest.indices) {
            val t = rest[i]
            if (t.surface == "よう" && i >= 2 && rest[i - 1].surface == "ない") {
                val v = rest[i - 2]
                val after = rest.drop(i + 2).toMutableList()
                while (after.isNotEmpty() && after.last().surface == "て") after.removeAt(after.size - 1)
                val z = if (after.isNotEmpty()) reqCore(after) else ""
                val vzh = rawGloss(v.base) ?: wordZh(v)
                return ("请" + z + "不要" + vzh).trim()
            }
        }
        return "请" + reqCore(rest)
    }

    private fun reqCore(rest: List<ST>): String {
        if (rest.any { it.surface == "まで" }) {
            val mi = rest.indexOfLast { it.surface == "まで" }
            val sub = rest.subList(0, mi); val after = rest.drop(mi + 1)
            if (after.isNotEmpty()) return "等到" + translateClause(sub) + "为止"
        }
        if (rest.isNotEmpty() && rest.last().surface == "て") {
            var core = rest.dropLast(1)
            if (core.isNotEmpty() && core.last().p1 == "動詞" && core.last().p2 == "非自立" && core.last().base == "いたす") core = core.dropLast(1)
            return translateClause(core)
        }
        if (rest.isNotEmpty() && rest.last().p1 == "名詞" && rest.last().p2 == "サ変接続") {
            if (rest.size >= 2 && rest[rest.size - 2].p1 == "接頭詞" && rest[rest.size - 2].surface in prefixDrop) {
                val core = rest.dropLast(2) + listOf(rest.last(), ST("する", listOf("動詞", "自立"), "する"))
                return translateClause(core)
            }
            if (rest.last().surface.length > 1 && (rest.last().surface.startsWith("お") || rest.last().surface.startsWith("ご"))) {
                val s = rest.last().surface.drop(1)
                val core = rest.dropLast(1) + listOf(ST(s, listOf("名詞", "サ変接続"), s), ST("する", listOf("動詞", "自立"), "する"))
                return translateClause(core)
            }
        }
        return translateClause(rest)
    }

    private fun politeRequest(rest: List<ST>): String {
        if (rest.isEmpty()) return "请"
        for (i in rest.indices) {
            val t = rest[i]
            if (t.p1 == "助詞" && t.p2 == "係助詞" && (t.surface == "は" || t.surface == "も")) {
                val topic = npZh(rest.subList(0, i)); val after = rest.drop(i + 1)
                if (after.isNotEmpty() && after.last().p1 == "助詞" && (after.last().surface == "で" || after.last().surface == "に")) {
                    val role = after.last().surface; var z = npZh(after.dropLast(1))
                    if (z.startsWith("到") && z.endsWith("为止")) {
                        z = z.substring(1, z.length - 2) + "之前"
                        return "请在" + z + topic
                    }
                    return if (role == "で") "请在" + z + topic else "请" + z + topic
                }
                return "请" + npZh(after) + topic
            }
        }
        if (rest.isNotEmpty() && rest.last().p1 == "助詞" && rest.last().surface == "を") return "请" + npZh(rest.dropLast(1))
        return "请" + translateClause(rest)
    }

    // ---------------- 子句翻译 ----------------
    private fun translateClause(toksIn: List<ST>, relative: Boolean = false): String {
        var toks = toksIn.toMutableList()
        var q = false
        while (toks.isNotEmpty() && toks.last().p1 == "助詞" && toks.last().p2 == "終助詞") {
            if (toks.last().surface == "か") q = true
            toks.removeAt(toks.size - 1)
        }
        if (toks.isEmpty()) return ""
        if (toks.last().p1 == "動詞" && toks.last().base == "くださる") return req(toks) + if (q) "吗" else ""
        if (toks.size >= 2 && toks.last().surface == "で" && toks.last().p1 == "助詞" && toks.last().p2 == "格助詞" && toks[toks.size - 2].p1 in setOf("名詞", "形容動詞語幹")) toks.removeAt(toks.size - 1)
        val aux = ArrayList<ST>()
        while (toks.size > 1 && toks.last().p1 == "助動詞") aux.add(0, toks.removeAt(toks.size - 1))
        if (toks.isEmpty()) return ""
        // 没把握的助动词（推量、传闻、样态…）一律不硬翻，交给括号拆词
        val knownAux = setOf("ます", "た", "ない", "ぬ", "ず", "ん", "です", "だ", "である", "たい", "ませ", "まし", "でし")
        if (aux.any { it.base !in knownAux }) uncertain = true
        var benefactive: String? = null
        var progressive = false
        while (toks.size >= 2) {
            val last = toks.last()
            if (!(last.p1 == "動詞" && last.p2 == "非自立")) break
            val v = last.base
            if (v == "いたす") {
                toks.removeAt(toks.size - 1)
                if (toks.isNotEmpty() && toks.last().p1 == "名詞" && toks.last().p2 == "サ変接続") toks.add(ST("する", listOf("動詞", "自立"), "する"))
                continue
            }
            if (v in setOf("もらう", "もらえる", "くれる", "あげる", "いただく")) {
                benefactive = v; toks.removeAt(toks.size - 1)
                if (toks.isNotEmpty() && (toks.last().surface == "て" || toks.last().surface == "で")) toks.removeAt(toks.size - 1)
                break
            }
            if (v in setOf("いる", "おる")) {
                toks.removeAt(toks.size - 1)
                if (toks.isNotEmpty() && (toks.last().surface == "て" || toks.last().surface == "で")) toks.removeAt(toks.size - 1)
                progressive = true; continue
            }
            if (v in setOf("しまう", "おく", "みる", "ある", "いく", "くる")) { toks.removeAt(toks.size - 1); continue }
            break
        }
        val has = { b: String -> aux.any { it.base == b || it.surface == b } }
        val neg = aux.any { it.base in setOf("ない", "ぬ", "ず", "ん") || it.surface in setOf("ん", "ず") }
        val want = has("たい"); val past = has("た"); val question = q || has("か")
        val last = toks.last()
        if (last.p1 == "動詞") {
            var args: List<ST> = emptyList()
            var pred = ""; var passive = false
            if (last.p2 == "接尾" && last.base in setOf("れる", "られる") && toks.size >= 2 && toks[toks.size - 2].p1 == "動詞") {
                val comb = toks[toks.size - 2].surface + last.surface
                pred = rawGloss(comb) ?: ""
                if (pred.isEmpty() && toks.size >= 3 && toks[toks.size - 3].p1 == "名詞") {
                    pred = "被" + (rawGloss(toks[toks.size - 3].surface + "する") ?: wordZh(toks[toks.size - 3])); args = toks.dropLast(3)
                } else {
                    args = toks.dropLast(2)
                    if (pred.isEmpty()) pred = "被" + wordZh(toks[toks.size - 2])
                }
                passive = true
            } else if ((last.base == "いただける" || last.base == "いただく") && toks.size >= 2 && toks[toks.size - 2].p1 == "名詞") {
                var j = toks.size - 2
                if (j >= 1 && toks[j - 1].p1 == "接頭詞" && toks[j - 1].surface in prefixDrop) j -= 1
                val noun = toks[toks.size - 2]
                pred = "可以" + (rawGloss(noun.surface + "する") ?: wordZh(noun))
                return assemble(toks.subList(0, j), pred, neg, want, past, benefactive, relative)
            } else if (last.base == "なる" && toks.size >= 3 && toks[toks.size - 2].surface == "と") {
                var j = 0
                for (k in toks.size - 3 downTo 0) if (toks[k].p1 == "助詞" && (toks[k].p2 == "係助詞" || toks[k].p2 == "格助詞")) { j = k + 1; break }
                val nz = npZh(toks.subList(j, toks.size - 2))
                pred = if (nz.isNotEmpty()) "将" + nz else "成为"; args = toks.subList(0, j)
            } else if (last.base == "する" && toks.size >= 2 && toks[toks.size - 2].surface == "お願い") {
                return politeRequest(toks.dropLast(2))
            } else if (last.base == "する" && toks.size >= 2 && toks[toks.size - 2].p1 == "名詞") {
                val phrase = toks[toks.size - 2].surface + "する"
                pred = rawGloss(phrase) ?: rawGloss("する") ?: "做"; args = toks.dropLast(2)
            } else {
                val b = if (last.base != "*") last.base else last.surface
                pred = rawGloss(b) ?: rawGloss(last.surface) ?: ""; args = toks.dropLast(1)
            }
            if (pred.isEmpty()) pred = wordZh(last)
            if (benefactive != null) {
                for (cand in listOf(last.base + "てもらう", last.surface + "てもらう")) {
                    val hit = verbPhrases[cand]; if (hit != null) { pred = hit; break }
                }
            }
            if (progressive && !passive) pred = "正在" + pred
            if (want) pred = "想" + pred
            if (neg) pred = "不" + pred
            if (past && !relative) pred += "了"
            if (question) pred += "吗"
            return assemble(args, pred, neg, want, past, benefactive, relative)
        }
        if (last.p1 == "形容詞") {
            var pred = wordZh(last)
            if (neg) pred = "不" + pred
            if (past && !relative) pred += "了"
            if (question) pred += "吗"
            return assemble(toks.dropLast(1), pred, neg, want, past, benefactive, relative)
        }
        if (toks.any { it.p1 == "動詞" }) uncertain = true
        return nominal(toks, question)
    }

    private fun nominal(toks: List<ST>, question: Boolean): String {
        var topic: String? = null; var rest = toks
        for (i in toks.indices) {
            val t = toks[i]
            if (t.p1 == "助詞" && t.p2 == "係助詞" && (t.surface == "は" || t.surface == "も")) {
                topic = npZh(toks.subList(0, i)); rest = toks.drop(i + 1); break
            }
        }
        val rz = npZh(rest)
        if (rz.isEmpty()) return topic ?: ""
        val s = when {
            topic != null && rz.endsWith("为止") -> topic + rz
            topic != null -> topic + "是" + rz
            else -> rz
        }
        return s + if (question) "吗" else ""
    }

    private fun assemble(argsIn: List<ST>, predIn: String, neg: Boolean = false, want: Boolean = false, past: Boolean = false, benefactive: String? = null, relative: Boolean = false): String {
        var pred = predIn
        val phrases = ArrayList<Pair<String, List<ST>>>()
        var cur = ArrayList<ST>()
        val lastIdx = HashMap<String, Int>()
        for ((idx, t) in argsIn.withIndex()) if (t.p1 == "助詞" && t.p2 in setOf("係助詞", "格助詞", "副助詞")) lastIdx[t.surface] = idx
        var i = 0
        while (i < argsIn.size) {
            val t = argsIn[i]
            if (t.p1 == "副詞" || (t.p1 == "名詞" && (t.p2 == "副詞可能" || t.surface in advWords))) {
                if (cur.isNotEmpty()) { phrases.add("bare" to cur.toList()); cur = ArrayList() }
                phrases.add("adv" to listOf(t)); i++; continue
            }
            cur.add(t)
            if (t.p1 == "助詞" && t.p2 in setOf("係助詞", "格助詞", "副助詞") && i == lastIdx[t.surface]) {
                val role = t.surface
                val ph = cur.dropLast(1).toList(); cur = ArrayList()
                if (role == "は" && ph.isEmpty() && phrases.isNotEmpty() && phrases.last().first == "で") {
                    val prev = phrases.removeAt(phrases.size - 1); phrases.add("では" to prev.second); i++; continue
                }
                phrases.add(role to ph)
            }
            i++
        }
        if (cur.isNotEmpty()) phrases.add("bare" to cur.toList())
        val receive = (benefactive == "もらう" || benefactive == "もらえる" || benefactive == "いただく") || pred in setOf("能得到", "得到")
        val topics = ArrayList<String>(); val advs = ArrayList<String>(); val fronts = ArrayList<String>()
        var subject = ""; var objPh: String? = null
        for ((role, ph) in phrases) {
            if (ph.isEmpty()) continue
            if (ph.any { it.p1 == "動詞" }) uncertain = true
            val z = npZh(ph)
            when {
                role == "adv" || (role == "bare" && ph.size == 1 && ph[0].p1 == "副詞") -> if (z.isNotEmpty()) advs.add(z)
                role == "は" || role == "も" -> if (z.isNotEmpty()) topics.add(z + if (role == "も") "也" else "")
                role == "が" -> if (receive) objPh = z else subject = z
                role == "を" -> objPh = z
                role == "では" -> if (z.isNotEmpty()) fronts.add("在" + z + "中")
                role == "に" -> fronts.add(if (benefactive != null) "从" + z + "那里" else "在" + z)
                role == "で" -> fronts.add("在" + z)
                role == "から" -> fronts.add("从" + z)
                role == "へ" -> fronts.add("向" + z)
                role == "まで" -> fronts.add("到" + z + "为止")
                role == "と" -> fronts.add("和" + z)
                role == "より" -> fronts.add("比" + z)
                role == "bare" -> if (z.isNotEmpty()) {
                    if (ph.any { it.surface == "の" }) topics.add(z) else if (objPh == null) objPh = z else fronts.add(z)
                }
                else -> if (z.isNotEmpty()) { uncertain = true; fronts.add(z) }
            }
        }
        if (pred in setOf("能够", "可以", "能") && subject.contains("队伍")) { subject = ""; pred = "排队" }
        val merged = ArrayList<String>(); var k = 0
        while (k < fronts.size) {
            if (k + 1 < fronts.size && fronts[k].startsWith("从") && fronts[k + 1].startsWith("在") && fronts[k + 1].contains("步行")) {
                merged.add(fronts[k] + fronts[k + 1].substring(1)); k += 2
            } else { merged.add(fronts[k]); k++ }
        }
        val parts = ArrayList<String>()
        if (topics.isNotEmpty()) parts.add(topics.joinToString("") + if (advs.isNotEmpty()) "，" else "")
        if (advs.isNotEmpty()) parts.add(advs.joinToString(""))
        parts.addAll(merged)
        if (subject.isNotEmpty()) parts.add(subject)
        parts.add(pred)
        if (objPh != null) parts.add(objPh!!)
        return parts.joinToString("")
    }

    fun translate(text: String): String {
        val toks0 = try { tokenize(text) } catch (t: Throwable) { return text }
        if (toks0.isEmpty()) return text
        val segs = ArrayList<Pair<List<ST>, String>>()
        var cur = ArrayList<ST>()
        for (t in toks0) {
            if (t.p1 == "記号" && t.surface in setOf("。", "！", "？", "!", "?")) {
                if (cur.isNotEmpty()) { segs.add(cur.toList() to t.surface); cur = ArrayList() }
            } else if (t.p1 == "記号" && t.surface == "・") {
                if (cur.isNotEmpty()) { segs.add(cur.toList() to "，"); cur = ArrayList() }
            } else cur.add(t)
        }
        if (cur.isNotEmpty()) segs.add(cur.toList() to "")
        val sb = StringBuilder()
        for ((stoks, end) in segs) {
            val mt = merge(stoks)
            val clauses = splitClauses(mt)
            val s = StringBuilder(); var idx = 0
            while (idx < clauses.size) {
                val (ct, conn) = clauses[idx]
                if (ct.isEmpty()) { idx++; continue }
                val txt = translateClause(ct)
                if (conn in setOf("ば", "たら", "なら", "ながら", "たり")) uncertain = true
                when (conn) {
                    "to" -> {
                        val nxt = if (idx + 1 < clauses.size) clauses[idx + 1].first else emptyList()
                        val nxtTxt = if (nxt.isNotEmpty()) translateClause(nxt) else ""
                        if (nxtTxt in setOf("好", "不错", "好。", "")) { s.append(txt).append("就好了"); idx += 2; continue }
                        s.append(txt).append("的话，")
                    }
                    "te", "te_cop", "comma" -> s.append(txt).append("，")
                    "ga", "kedo", "keredo", "noni", "kara", "node", "shi" -> s.append(txt).append(connJoin[conn] ?: "，")
                    else -> s.append(txt)
                }
                idx++
            }
            var out = s.toString().trimEnd('，')
            out += end
            sb.append(out)
        }
        return sb.toString()
    }

    /** 规则有把握 → 本地化句子；没把握 → 括号里的逐词拆译（不用「机翻」字样）。 */
    fun translateResult(text: String): TranslationResult {
        uncertain = false
        val raw = try { translate(text) } catch (t: Throwable) { "" }
        val ok = !uncertain && raw.isNotBlank() && !raw.contains("……")
        if (!ok) return TranslationResult(fallbackGloss(text), false)
        return TranslationResult(raw, true)
    }

    fun fallbackGloss(text: String): String {
        val toks = try { merge(tokenize(text)) } catch (t: Throwable) { emptyList() }
        val parts = ArrayList<String>()
        val skipAux = setOf("する", "いたす", "なる", "いる", "おる", "ある", "しまう", "みる", "いく", "くる", "いう", "できる")
        for (t in toks) {
            when (t.p1) {
                "記号", "助詞", "助動詞" -> continue
                "接頭詞" -> if (t.surface in prefixDrop) continue
                "動詞" -> if (t.base in skipAux) continue
            }
            val g = if (t.p1 == "動詞") (rawGloss(t.base) ?: rawGloss(t.surface)) else (rawGloss(t.surface) ?: rawGloss(t.base))
            if (!g.isNullOrEmpty()) parts.add(g) else if (t.surface.isNotBlank()) parts.add(t.surface)
        }
        if (parts.isEmpty()) return "（$text）"
        return "（" + parts.joinToString("·") + "）"
    }
}
