#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""自己画 App 图标：薄荷绿短发的二次元简笔画头像 + 「译」对话气泡。
生成自适应图标前景（安全区 66/108dp）和传统 mipmap 尺寸。
"""
from pathlib import Path
from PIL import Image, ImageDraw, ImageFont

HERE = Path(__file__).resolve().parent.parent
DESIGN = HERE / "design"
RES = HERE / "android" / "app" / "src" / "main" / "res"
DESIGN.mkdir(exist_ok=True)

W = 1024
SS = 2
N = W * SS
INK = (23, 63, 59, 255)
HAIR = (111, 211, 195, 255)
HAIR_LIGHT = (176, 241, 229, 255)
SKIN = (255, 232, 214, 255)
BLUSH = (255, 165, 186, 170)
EYE = (18, 54, 51, 255)
BG = (255, 247, 232, 255)
WHITE = (255, 255, 255, 255)
MOUTH = (255, 126, 149, 255)


def s(v):
    return int(round(v * SS))


def ell(d, box, fill=None, outline=None, width=0):
    d.ellipse([s(box[0]), s(box[1]), s(box[2]), s(box[3])], fill=fill, outline=outline, width=s(width) if width else 0)


def rounded(d, box, radius, fill=None, outline=None, width=0):
    d.rounded_rectangle([s(box[0]), s(box[1]), s(box[2]), s(box[3])], radius=s(radius), fill=fill,
                        outline=outline, width=s(width) if width else 0)


def build_foreground() -> Image.Image:
    img = Image.new("RGBA", (N, N), (0, 0, 0, 0))
    d = ImageDraw.Draw(img)

    # 后发：圆圆的波波头
    ell(d, (224, 208, 800, 782), fill=HAIR, outline=INK, width=15)

    # 小呆毛（头顶翘起的一撮）
    ell(d, (512, 168, 604, 252), fill=HAIR, outline=INK, width=13)
    ell(d, (548, 178, 640, 252), fill=HAIR, outline=INK, width=13)
    # 盖掉呆毛与头发之间的内部描边
    d.rectangle([s(500), s(242), s(660), s(276)], fill=HAIR)

    # 脸
    ell(d, (300, 332, 724, 764), fill=SKIN, outline=INK, width=15)

    # 两侧鬓发
    ell(d, (250, 350, 372, 734), fill=HAIR, outline=INK, width=14)
    ell(d, (652, 350, 774, 734), fill=HAIR, outline=INK, width=14)

    # 齐刘海（圆角矩形压住额头）
    rounded(d, (292, 300, 732, 536), 118, fill=HAIR, outline=INK, width=15)
    # 刘海中间的一小撮分开
    d.polygon([(s(510), s(300)), (s(526), s(300)), (s(532), s(384)), (s(518), s(384))], fill=HAIR_LIGHT)
    # 刘海高光
    d.arc([s(330), s(330), s(520), s(500)], start=205, end=285, fill=HAIR_LIGHT, width=s(18))

    # 眼睛
    ell(d, (382, 512, 478, 632), fill=EYE)
    ell(d, (546, 512, 642, 632), fill=EYE)
    # 眼睛高光
    ell(d, (398, 524, 432, 562), fill=WHITE)
    ell(d, (438, 584, 456, 602), fill=WHITE)
    ell(d, (562, 524, 596, 562), fill=WHITE)
    ell(d, (602, 584, 620, 602), fill=WHITE)
    # 眼睛下方的小亮斑
    ell(d, (410, 600, 426, 612), fill=(150, 229, 214, 220))
    ell(d, (574, 600, 590, 612), fill=(150, 229, 214, 220))

    # 腮红
    blush = Image.new("RGBA", (N, N), (0, 0, 0, 0))
    bd = ImageDraw.Draw(blush)
    ell(bd, (344, 626, 442, 674), fill=BLUSH)
    ell(bd, (582, 626, 680, 674), fill=BLUSH)
    img.alpha_composite(blush)
    d = ImageDraw.Draw(img)

    # 嘴巴：小小的笑
    d.arc([s(482), s(640), s(542), s(700)], start=20, end=160, fill=INK, width=s(11))
    d.pieslice([s(500), s(648), s(524), s(672)], start=0, end=180, fill=MOUTH)

    # 「译」对话气泡
    tail = [(586, 392), (578, 436), (628, 398)]
    d.polygon([(s(x), s(y)) for x, y in tail], fill=WHITE, outline=INK)
    rounded(d, (548, 268, 742, 404), 44, fill=WHITE, outline=INK, width=14)
    # 盖掉尾巴与气泡接缝
    d.line([(s(596), s(398)), (s(624), s(398))], fill=WHITE, width=s(14))

    font = ImageFont.truetype(r"C:\Windows\Fonts\msyhbd.ttc", s(92))
    text = "译"
    tb = d.textbbox((0, 0), text, font=font)
    tw, th = tb[2] - tb[0], tb[3] - tb[1]
    d.text((s(645) - tw / 2 - tb[0], s(336) - th / 2 - tb[1]), text, font=font, fill=INK)

    # 左下角一颗小爱心，平衡画面
    heart = Image.new("RGBA", (s(110), s(110)), (0, 0, 0, 0))
    hd = ImageDraw.Draw(heart)
    ell(hd, (6, 8, 58, 60), fill=(255, 175, 185, 255), outline=INK, width=s(8))
    ell(hd, (46, 8, 98, 60), fill=(255, 175, 185, 255), outline=INK, width=s(8))
    hd.polygon([(6, 40), (98, 40), (52, 98)], fill=(255, 175, 185, 255))
    hd.line([(6, 52), (52, 102), (98, 52)], fill=INK, width=s(8))
    img.alpha_composite(heart, (s(236), s(540)))

    return img.resize((W, W), Image.LANCZOS)


def make_legacy(fg: Image.Image, size: int) -> Image.Image:
    """传统方形图标：奶油底 + 圆角，前景留一圈边距。"""
    pad = int(W * 0.035)
    bg = Image.new("RGBA", (W, W), (0, 0, 0, 0))
    d = ImageDraw.Draw(bg)
    rounded(d, (pad, pad, W - pad, W - pad), 220, fill=BG)
    fg2 = fg.resize((int(W * 1.02), int(W * 1.02)), Image.LANCZOS)
    off = (W - fg2.width) // 2
    bg.alpha_composite(fg2, (off, off))
    return bg.resize((size, size), Image.LANCZOS)


def main():
    fg = build_foreground()
    fg.save(DESIGN / "icon_foreground_1024.png")

    # 预览：奶油底 + 圆形遮罩，看真实效果
    prev = Image.new("RGBA", (W, W), BG)
    prev.alpha_composite(fg)
    mask = Image.new("L", (W, W), 0)
    ImageDraw.Draw(mask).ellipse([75, 75, W - 75, W - 75], fill=255)
    prev.putalpha(mask)
    prev.resize((512, 512), Image.LANCZOS).save(DESIGN / "icon_preview_round.png")
    # 方形预览
    sq = Image.new("RGBA", (W, W), BG)
    sq.alpha_composite(fg)
    sq.resize((512, 512), Image.LANCZOS).save(DESIGN / "icon_preview_square.png")

    # 自适应图标前景（108dp @ xxxhdpi = 432px）
    d_dir = RES / "drawable-xxxhdpi"
    d_dir.mkdir(parents=True, exist_ok=True)
    fg.resize((432, 432), Image.LANCZOS).save(d_dir / "ic_launcher_foreground.png")

    # 传统 mipmap，给个别桌面/老系统兜底
    sizes = {"mdpi": 48, "hdpi": 72, "xhdpi": 96, "xxhdpi": 144, "xxxhdpi": 192}
    for name, size in sizes.items():
        d = RES / f"mipmap-{name}"
        d.mkdir(parents=True, exist_ok=True)
        make_legacy(fg, size).save(d / "ic_launcher.png")
        make_legacy(fg, size).save(d / "ic_launcher_round.png")

    # 自适应图标 XML（Android 8.0+）
    anydpi = RES / "mipmap-anydpi-v26"
    anydpi.mkdir(parents=True, exist_ok=True)
    xml = (
        '<?xml version="1.0" encoding="utf-8"?>\n'
        '<adaptive-icon xmlns:android="http://schemas.android.com/apk/res/android">\n'
        '    <background android:drawable="@color/ic_launcher_background" />\n'
        '    <foreground android:drawable="@drawable/ic_launcher_foreground" />\n'
        '</adaptive-icon>\n'
    )
    for n in ("ic_launcher.xml", "ic_launcher_round.xml"):
        (anydpi / n).write_text(xml, encoding="utf-8")
    values = RES / "values"
    values.mkdir(parents=True, exist_ok=True)
    (values / "colors.xml").write_text(
        '<?xml version="1.0" encoding="utf-8"?>\n<resources>\n'
        '    <color name="ic_launcher_background">#FFF7E8</color>\n</resources>\n',
        encoding="utf-8",
    )
    print("icon assets written")


if __name__ == "__main__":
    main()
