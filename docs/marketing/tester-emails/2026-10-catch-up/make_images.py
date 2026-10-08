import sys
from PIL import Image, ImageDraw

src, out = sys.argv[1], sys.argv[2]
BG = (13, 13, 16)
PAD = 36


def load(n):
    return Image.open(f"{src}/{n}").convert("RGB")


def frame(parts, name, width=720):
    # Stack the crops on a dark rounded card.
    imgs = [load(f).crop(box) for f, box in parts]
    inner = width - 2 * PAD
    imgs = [i.resize((inner, round(i.height * inner / i.width)), Image.LANCZOS) for i in imgs]
    h = sum(i.height for i in imgs) + PAD * (len(imgs) + 1)
    card = Image.new("RGB", (width, h), BG)
    y = PAD
    for i in imgs:
        card.paste(i, (PAD, y))
        y += i.height + PAD
    mask = Image.new("L", card.size, 0)
    ImageDraw.Draw(mask).rounded_rectangle([0, 0, width - 1, h - 1], radius=40, fill=255)
    result = Image.new("RGB", card.size, (255, 255, 255))
    result.paste(card, (0, 0), mask)
    result.save(f"{out}/{name}", optimize=True)
    print(name, result.size)


frame([("phone_1_remote.png", (225, 540, 855, 1720))], "vmote-1.0-remote.png")
frame([("phone_4_lens.png", (212, 1140, 868, 1840))], "vmote-1.1-lens.png")
frame([("phone_3_advanced.png", (225, 1168, 855, 1310)),
       ("phone_1_remote.png", (400, 1410, 680, 1660))], "vmote-1.2-locked-and-mute.png")
frame([("phone_2_picture.png", (222, 932, 858, 1258)),
       ("phone_1_remote.png", (350, 850, 730, 1230))], "vmote-1.4-picture-and-dpad.png")
frame([("phone_6_themes.png", (225, 840, 855, 1590))], "vmote-1.5-themes.png")
