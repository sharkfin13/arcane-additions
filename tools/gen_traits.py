# -*- coding: utf-8 -*-
"""Trait idea table. Used by the ideas site and, at build time, to write combo_traits.json for the mod."""
import json, random, hashlib, sys

def rng(key):
    return random.Random(int(hashlib.md5(key.encode()).hexdigest()[:8], 16))

def pick_step(r, lo, hi, step, bias):
    n = int((hi - lo) / step)
    frac = min(1.0, max(0.0, bias * 0.6 + r.random() * 0.4))
    return lo + step * round(frac * n)

# (id, title, condition text, category, difficulty, tags)
TRIGGERS = [
    ("lowhp", "背水", "体力が30%以下のとき", "体の状態", 1, {"hp"}),
    ("fullhp", "無傷", "体力が満タンのとき", "体の状態", 1, {"hp"}),
    ("fullmana", "満ち潮", "マナが満タンのとき", "体の状態", 1, {"mana"}),
    ("lowmana", "枯渇", "マナが20%以下のとき", "体の状態", 1, {"mana"}),
    ("hit", "被弾", "ダメージを受けた直後の3秒間", "体の状態", 2, set()),
    ("healed", "癒え", "体力を回復した直後の3秒間", "体の状態", 2, set()),
    ("fed", "食後", "食事をした直後の30秒間", "体の状態", 2, {"food"}),
    ("hungry", "空腹", "満腹度が6以下のとき", "体の状態", 1, {"food"}),
    ("highxp", "熟練", "経験値レベルが30以上のとき", "体の状態", 1, set()),
    ("still", "不動", "2秒以上立ち止まっているとき", "行動", 2, {"still"}),
    ("sprint", "疾走", "ダッシュしているとき", "行動", 1, {"move"}),
    ("sneak", "忍び", "スニークしているとき", "行動", 1, {"stealth"}),
    ("jump", "跳躍", "ジャンプした直後の2秒間", "行動", 2, {"air"}),
    ("air", "浮遊", "空中にいるとき", "行動", 1, {"air"}),
    ("fall", "落下", "落下しているとき", "行動", 1, {"air", "fall"}),
    ("water", "水辺", "水の中にいるとき", "行動", 1, {"water"}),
    ("ride", "騎乗", "馬などに乗っているとき", "行動", 2, set()),
    ("shield", "守り", "盾を構えているとき", "行動", 1, set()),
    ("night", "夜", "夜のあいだ", "時間・天候", 1, set()),
    ("day", "日中", "日中の明るい時間", "時間・天候", 1, set()),
    ("dawn", "暁", "夜明けの前後", "時間・天候", 2, set()),
    ("rain", "雨", "雨が降っているとき", "時間・天候", 1, set()),
    ("storm", "雷雲", "雷雨のとき", "時間・天候", 1, set()),
    ("fullmoon", "満月", "満月の夜", "時間・天候", 2, set()),
    ("respawn", "再起", "ログインまたは復活の直後5分間", "時間・天候", 2, set()),
    ("deep", "地底", "地下(Y=40より下)にいるとき", "環境", 1, set()),
    ("high", "高所", "高い場所(Y=120より上)にいるとき", "環境", 1, {"air"}),
    ("nether", "地獄", "ネザーにいるとき", "環境", 1, set()),
    ("end", "果て", "ジ・エンドにいるとき", "環境", 1, set()),
    ("snow", "氷上", "雪や氷のそばにいるとき", "環境", 2, set()),
    ("fire", "火の傍ら", "炎や溶岩の近く(5ブロック以内)にいるとき", "環境", 2, {"fire"}),
    ("village", "里", "村人の近く(16ブロック以内)にいるとき", "環境", 2, set()),
    ("forest", "森", "森のバイオームにいるとき", "環境", 2, set()),
    ("desert", "砂漠", "砂漠のバイオームにいるとき", "環境", 2, set()),
    ("dark", "暗がり", "明るさが4以下の場所にいるとき", "環境", 2, {"dark"}),
    ("light", "日なた", "明るさが12以上の場所にいるとき", "環境", 2, set()),
    ("crowd", "多勢", "敵が3体以上近く(12ブロック以内)にいるとき", "戦闘", 2, {"enemy"}),
    ("duel", "一騎打ち", "近くの敵がちょうど1体のとき", "戦闘", 2, {"enemy"}),
    ("strong", "強敵", "最大体力100以上の敵が近くにいるとき", "戦闘", 2, {"enemy"}),
    ("kill", "勝利", "敵を倒した直後の5秒間", "戦闘", 2, set()),
    ("first", "先手", "体力満タンの敵に攻撃を当てた直後の3秒間", "戦闘", 3, set()),
    ("back", "不意打ち", "敵の背後から攻撃した直後の3秒間", "戦闘", 3, set()),
    ("ally", "共闘", "味方プレイヤーが近く(8ブロック以内)にいるとき", "仲間", 2, set()),
    ("pet", "相棒", "ペットが近く(8ブロック以内)にいるとき", "仲間", 2, set()),
    ("noarmor", "無防備", "防具を何も着けていないとき", "装備", 1, set()),
    ("fullarmor", "重装", "防具を4つ全部着けているとき", "装備", 1, set()),
    ("bare", "素手", "両手に何も持っていないとき", "装備", 1, set()),
    ("sword", "剣士", "剣を持っているとき", "装備", 1, set()),
    ("afterspell", "余韻", "呪文を撃った直後の2秒間", "呪文の使い方", 2, {"spell"}),
    ("repeat", "反復", "同じ呪文を連続で撃った直後の3秒間", "呪文の使い方", 3, {"spell"}),
    ("variety", "多彩", "直前と違う流派の呪文を撃った直後の3秒間", "呪文の使い方", 3, {"spell"}),
    ("longcast", "集中", "詠唱の長い呪文を撃った直後の3秒間", "呪文の使い方", 3, {"spell"}),
    ("hold", "温存", "10秒以上呪文を撃っていないとき", "呪文の使い方", 2, {"spell"}),
]

# (id, title, text with {p}, (lo,hi,step) or None, difficulty, tags)
EFFECTS = [
    ("power", "威力", "呪文威力が+{p}%", (8, 30, 2), 1, {"spell"}),
    ("manacost", "節約", "マナ消費が-{p}%", (8, 30, 2), 1, {"spell"}),
    ("castspeed", "早口", "詠唱速度が+{p}%", (10, 40, 5), 1, {"spell"}),
    ("cooldown", "短縮", "呪文のクールダウンが-{p}%", (8, 30, 2), 1, {"spell"}),
    ("manaregen", "湧き水", "マナ回復速度が+{p}%", (15, 60, 5), 1, {"mana"}),
    ("maxmana", "器", "最大マナが+{p}%", (8, 25, 1), 1, {"mana"}),
    ("guard", "頑丈", "受けるダメージが-{p}%", (6, 20, 1), 1, {"def"}),
    ("regen", "自癒", "体力の自然回復が{p}%速くなる", (30, 120, 10), 1, {"hp"}),
    ("speed", "俊足", "移動速度が+{p}%", (8, 25, 1), 1, {"move"}),
    ("jumpup", "跳力", "ジャンプ力が+{p}%", (15, 50, 5), 1, {"jump"}),
    ("nofall", "軽身", "落下ダメージを受けない", None, 1, {"fall"}),
    ("lifesteal", "吸命", "与えたダメージの{p}%を体力で回復する", (3, 12, 1), 2, {"hp"}),
    ("manasteal", "吸魔", "与えたダメージの{p}%をマナで回復する", (5, 20, 1), 2, {"mana"}),
    ("levelup", "格上げ", "次に撃つ呪文のレベルが+1される(5秒に1回まで)", None, 2, {"spell"}),
    ("free", "無償", "{p}%の確率で、マナを消費せずに呪文を撃てる", (5, 20, 1), 2, {"spell"}),
    ("double", "二重", "{p}%の確率で、呪文が2回発動する", (3, 10, 1), 3, {"spell"}),
    ("kbres", "踏ん張り", "ノックバックを受けにくくなる", None, 1, {"def"}),
    ("melee", "剛腕", "近接攻撃のダメージが+{p}%", (8, 30, 2), 1, {"melee"}),
    ("arrow", "狙撃", "弓矢のダメージが+{p}%", (8, 30, 2), 1, {"bow"}),
    ("xp", "学び", "得られる経験値が+{p}%", (15, 60, 5), 1, set()),
    ("hunger", "節食", "満腹度の減りが-{p}%になる", (20, 70, 5), 1, {"food"}),
    ("nightvis", "暗視", "暗い場所でもよく見える(暗視)", None, 1, {"sense", "dark"}),
    ("breath", "水息", "水中で息が長く続く", None, 1, {"water"}),
    ("fireres", "耐火", "炎や溶岩のダメージが-{p}%", (30, 80, 10), 1, {"fireres"}),
    ("sense", "索敵", "近くの敵が光って見える(発光)", None, 2, {"sense"}),
    ("stealthe", "気配遮断", "敵に気づかれにくくなる(索敵範囲-{p}%)", (20, 50, 5), 2, {"stealth"}),
    ("thorns", "棘", "受けたダメージの{p}%を攻撃者に返す", (10, 30, 2), 2, {"def"}),
    ("manashield", "魔盾", "受けるダメージの{p}%を、体力の代わりにマナで受ける", (15, 40, 5), 3, {"def", "mana"}),
    ("shock", "衝撃波", "呪文を撃つと、周囲の敵が少し押し返される", None, 2, {"spell"}),
    ("grace", "猶予", "ダメージを受けたとき、10秒に1回だけ、そのダメージを無効にする", None, 3, {"def"}),
    ("convert", "変換", "あふれたマナが、体力の回復に変わる", None, 3, {"mana", "hp"}),
    ("recast", "再演", "呪文を撃つと、1秒後に同じ呪文がもう一度自動で発動する(30秒に1回まで)", None, 3, {"spell"}),
    ("looting", "略奪", "敵の落とすアイテムが、{p}%の確率で増える", (5, 20, 1), 2, set()),
    ("mining", "掘り", "ブロックを壊す速さが+{p}%", (10, 40, 5), 1, set()),
    ("swim", "泳力", "水中での移動速度が+{p}%", (20, 80, 10), 1, {"swim"}),
    ("glide", "滑空", "落下中にゆっくり降りられる", None, 2, {"fall"}),
    ("lowgrav", "浮き足", "ジャンプしたあとの落ちる速さが遅くなる", None, 2, {"fall"}),
    ("allyboost", "鼓舞", "近くの味方の呪文威力が+{p}%になる", (3, 10, 1), 3, {"ally"}),
    ("petboost", "絆", "ペットの攻撃力と体力が+{p}%になる", (10, 40, 5), 2, {"ally"}),
]

TWISTS = [
    ("ただし、条件が切れると効果が消え、5秒間は再発動しない", 1),
    ("ただし、効果が出ている間は移動速度が10%下がる", 1),
    ("ただし、効果が出ている間は受けるダメージが10%増える", 1),
    ("ただし、効果が出るたびに満腹度が少し減る", 2),
    ("ただし、効果は重なり、最大5回まで強くなる(1回ごとに半分の強さ)", 3),
    ("ただし、条件を満たさない間は、逆に呪文威力が少し下がる(最大-10%)", 3),
    ("ただし、効果が出ている間は最大マナが10%下がる", 2),
    ("ただし、発動のたびに体力が1だけ減る(HPは1以下にならない)", 2),
    ("ただし、効果が出たあと10秒間は、次の発動まで待たされる", 2),
    ("ただし、近くに他のプレイヤーがいると効果が半分になる", 2),
]

EXCLUDE = [("air", "jump"), ("stealth", "stealth"),
           ("dark", "dark"), ("fire", "fireres_dup"), ("fall", "lowgrav_dup")]


def build_traits():
    items = []
    pairs = [(t, e) for t in TRIGGERS for e in EFFECTS]
    ONLY = {
        "nightvis": {"dark", "night", "deep", "nether", "end", "fullmoon"},
        "sense": {"dark", "night", "deep", "nether", "end", "fullmoon", "crowd", "strong", "duel", "hit", "sneak"},
        "breath": {"water", "rain"}, "swim": {"water", "rain"},
        "nofall": {"air", "fall", "jump", "high", "sprint"}, "glide": {"air", "fall", "jump", "high"},
        "lowgrav": {"air", "fall", "jump", "high"}, "jumpup": {"sprint", "forest", "deep", "light", "day", "dawn", "respawn", "fed", "ride", "snow"},
        "fireres": {"fire", "nether", "desert", "hit", "fullarmor", "lowhp"},
        "allyboost": {"ally", "village", "pet"}, "petboost": {"pet", "ally", "forest", "village"},
        "looting": {"kill", "strong", "first", "back", "crowd", "duel", "sword", "bare"},
        "mining": {"deep", "hungry", "fed", "bare", "sword", "dawn", "day", "night", "high", "respawn", "highxp"},
        "hunger": {"hungry", "fed", "sprint", "still", "dawn", "respawn", "sneak", "ride"},
        "stealthe": {"sneak", "night", "dark", "back", "first", "forest", "deep", "noarmor"},
        "kbres": {"shield", "fullarmor", "crowd", "strong", "hit", "duel"},
        "thorns": {"hit", "shield", "fullarmor", "crowd", "strong", "lowhp", "duel"},
        "grace": {"hit", "lowhp", "crowd", "strong", "shield"},
        "melee": {"sword", "bare", "sprint", "crowd", "duel", "first", "back", "kill", "fullarmor", "lowhp", "fullhp", "hit", "strong"},
        "arrow": {"first", "back", "sneak", "high", "still", "duel", "strong", "crowd", "ride", "air", "night", "day"},
    }
    NOSPELL = {"melee", "arrow"}
    pairs = [(t, e) for t, e in pairs
             if not any(a in t[5] and b in e[5] for a, b in EXCLUDE)
             and (e[0] not in ONLY or t[0] in ONLY[e[0]])
             and not ("spell" in t[5] and e[0] in NOSPELL)
             and not (t[0] == "afterspell" and e[0] == "recast")]
    r = random.Random(20261210)
    r.shuffle(pairs)
    pairs = pairs[:1000]
    for i, (t, e) in enumerate(pairs):
        k = rng(t[0] + e[0])
        bias = (t[4] - 1) / 2.0
        txt = e[2]
        pv = 0
        tw_i = -1
        if e[3]:
            p = pick_step(k, e[3][0], e[3][1], e[3][2], bias)
            txt = txt.format(p=p)
            pv = p
        desc = f"{t[2]}、{txt}。"
        diff = t[4] + e[4]
        if k.random() < 0.45:
            tw_i = k.randrange(len(TWISTS))
            tw = TWISTS[tw_i]
            desc += tw[0] + "。"
            diff += tw[1]
        stars = 1 if diff <= 3 else (2 if diff <= 5 else 3)
        items.append(dict(name=f"{t[1]}の{e[1]}体質", desc=desc, cat=t[3], stars=stars, trig=t[0], eff=e[0], p=pv, tw=tw_i))
    items.sort(key=lambda x: (x["cat"], x["name"]))
    for i, it in enumerate(items):
        it["id"] = "T%04d" % (i + 1)
    return items


if __name__ == "__main__":
    out = sys.argv[1] if len(sys.argv) > 1 else "combo_traits.json"
    items = build_traits()
    print("traits", len(items))
    with open(out, "w", encoding="utf-8") as f:
        json.dump(items, f, ensure_ascii=False, separators=(",", ":"))
