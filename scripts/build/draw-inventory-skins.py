"""Rebuild both inventory PNG sets from the launcher's original vector drawings. Requires Pillow."""

import argparse
import colorsys
import json
import runpy
from pathlib import Path

from PIL import Image, ImageColor, ImageDraw, ImageOps

ROOT = Path(__file__).resolve().parents[2]
ART = runpy.run_path(str(Path(__file__).with_name("draw-control-art.py")))
SIZES = ROOT / "managed/MobileLauncher.Controls/Assets/sprite-sizes.json"
DEFAULT_OUTPUT = ROOT / "ui/launcher/public/inventory-skins"
NEAREST = Image.Resampling.NEAREST


def raster(commands):
    image = Image.new("RGBA", (32, 32))
    draw = ImageDraw.Draw(image)
    for kind, coords, *args in commands:
        if kind == "layer":
            rotation, mirror, children = args
            layer = raster(children)
            if mirror:
                layer = ImageOps.mirror(layer)
            if rotation:
                layer = layer.rotate(-rotation, resample=NEAREST)
            x, y, w, h = coords
            image.alpha_composite(layer.resize((w, h), NEAREST), (x, y))
        elif kind == "polygon":
            draw.polygon(coords, fill=args[0], outline=args[1])
        elif kind == "line":
            draw.line(coords, fill=args[0], width=args[1], joint="curve")
        elif kind == "box":
            fill, outline, radius, width = args
            draw.rounded_rectangle(coords, radius=radius, fill=fill, outline=outline, width=width)
        elif kind == "oval":
            draw.ellipse(coords, fill=args[0], outline=args[1], width=args[2])
        elif kind == "arc":
            color, start, sweep, width = args
            draw.arc(coords, start, start + sweep, fill=color, width=width)
        else:
            raise ValueError(f"Unknown drawing primitive: {kind}")
    return image


def blend(low, high, amount):
    return tuple(round(a + (b - a) * amount) for a, b in zip(low, high))


def icon_color(rgb, style):
    r, g, b = (n / 255 for n in rgb)
    hue, light, saturation = colorsys.rgb_to_hls(r, g, b)
    if light < .22:
        return (19, 26, 33) if style == "calamity" else (35, 22, 44)
    if style == "calamity":
        # Cold steel with pale highlights. Retain warm signals on coins and warnings.
        hue = hue * .38 + .012 if hue < .15 else .51 + hue * .09
        saturation = .22 + saturation * .35
        light = .12 + light * .85
    else:
        # Warm brass and brighter enamel for the player's equipment.
        hue = (hue + .023) % 1 if saturation > .18 else (.107 if light > .53 else .758)
        saturation = max(.27, min(.86, saturation * 1.14))
        light = .15 + light * .84
    return tuple(round(c * 255) for c in colorsys.hls_to_rgb(hue, light, saturation))


# State colors are functional: gear, dye, chest, merchant and newly acquired items.
SURFACE_COLORS = {
    "Slot": "#637889", "SlotOccupied": "#848ea0", "SlotSelected": "#ffdf87",
    "SlotFavorite": "#ddac55", "SlotFavoriteSelected": "#ffdd68", "SlotNew": "#93c9ed",
    "SlotGreen": "#7dc18d", "SlotPink": "#de8aaf", "SlotPurple": "#ad93d4",
    "SlotShop": "#c4be7c", "SlotTeal": "#75bcb7", "Tool": "#8babae",
    "ToolSelected": "#dbc498", "TabSelected": "#ebcd85", "ToolOutline": "#fff1be",
}


def octagon(inset, radius, n=52):
    a, b = inset, n - 1 - inset
    return [(a + radius, a), (b - radius, a), (b, a + radius), (b, b - radius),
            (b - radius, b), (a + radius, b), (a, b - radius), (a, a + radius)]


def surface(name, style):
    canvas = Image.new("RGBA", (52, 52))
    draw = ImageDraw.Draw(canvas)
    color = ImageColor.getrgb(SURFACE_COLORS[name])
    selected = name.endswith("Selected")
    if name == "ToolOutline":
        if style == "calamity":
            draw.line(octagon(1, 6) + [octagon(1, 6)[0]], fill="#c7eaf6", width=2)
        else:
            draw.rounded_rectangle((1, 1, 50, 50), radius=9, outline="#ffe5aa", width=3)
        return canvas
    if style == "calamity":
        # Inset steel tray with a clipped rim and two machined corner grooves.
        draw.polygon(octagon(0, 6), fill=(16, 22, 29, 235))
        draw.polygon(octagon(1, 5), fill=blend((70, 81, 94), color, .68 if selected else .37))
        draw.polygon(octagon(3, 4), fill=blend((51, 62, 73), color, .15))
        draw.polygon(octagon(5, 3), fill=(*blend((24, 30, 37), color, .20), 227))
        draw.line([(3, 12), (3, 7), (7, 3), (16, 3)], fill=color, width=2)
        draw.line([(35, 48), (44, 48), (48, 44), (48, 39)], fill=blend((37, 49, 62), color, .69))
        if selected:
            draw.line([(16, 2), (36, 2)], fill="#fff0b3", width=2)
            draw.line([(19, 48), (32, 48)], fill="#efdba4")
    else:
        # Rounded leather bezel, colored lining and four small brass corner studs.
        draw.rounded_rectangle((0, 0, 51, 51), radius=8, fill=(33, 24, 38, 242))
        draw.rounded_rectangle((1, 1, 50, 49), radius=7, fill=blend((75, 53, 78), color, .43))
        draw.rounded_rectangle((3, 3, 48, 46), radius=5, fill=blend((56, 41, 67), color, .39))
        draw.rounded_rectangle((5, 6, 46, 44), radius=4, fill=(*blend((42, 30, 52), color, .29), 231))
        draw.line([(9, 3), (42, 3)], fill=blend((168, 133, 128), color, .55))
        brass = "#ffe29e" if selected else "#a48b76"
        for x, y in ((4, 4), (47, 4), (4, 46), (47, 46)):
            draw.point((x, y), fill=brass)
        if selected:
            draw.rounded_rectangle((1, 1, 50, 49), radius=7, outline="#f8d582", width=2)
            draw.polygon([(23, 47), (26, 44), (29, 47), (26, 50)], fill="#ffe5a3")
    if "Favorite" in name:
        draw.polygon([(35, 3), (45, 3), (45, 17), (40, 13), (35, 17)], fill="#e7b35f", outline="#825237")
    if name == "SlotNew":
        draw.line([(40, 6), (40, 14)], fill="#dbf7ff", width=2)
        draw.line([(37, 10), (44, 10)], fill="#dbf7ff", width=2)
    return canvas


def pictogram(name):
    sprite = ART["Sprite"]()
    if name in ("Deposit", "Loot"):
        sprite.paste(ART["glyph"]("chest"), (4, 13, 24, 20))
        transfer = ART["Sprite"]()
        transfer.poly([(13, 1), (19, 1), (19, 10), (24, 10), (16, 18), (8, 10), (13, 10)], "#83c6d5")
        if name.startswith("Loot"):
            sprite.paste(transfer, (0, -11, 32, 32), rotation=180)
        else:
            sprite.paste(transfer)
    elif name == "Sort":
        for y, w in [(6, 7), (14, 12), (22, 18)]:
            sprite.box((2, y, 2 + w, y + 4), "#d9ba7a")
        sprite.poly([(23, 3), (27, 3), (27, 19), (31, 19), (25, 27), (19, 19), (23, 19)], "#b7dbe4")
    elif name == "EmptyDye":
        sprite.box((12, 2, 20, 6), "#d6b17d")
        sprite.poly([(11, 7), (21, 7), (20, 13), (26, 21), (25, 28), (21, 30),
                     (10, 30), (6, 27), (6, 20), (12, 13)], "#c7e2ed")
        sprite.poly([(9, 20), (14, 18), (20, 20), (23, 19), (24, 25), (21, 28), (11, 28), (8, 25)], "#ae61b7")
    elif name == "EmptyPet":
        for box in [(2, 10, 8, 18), (8, 3, 15, 12), (17, 3, 24, 12), (25, 10, 31, 18)]:
            sprite.oval(box, "#e2c29a")
        sprite.poly([(4, 25), (8, 19), (14, 14), (18, 14), (27, 22), (28, 27),
                     (24, 29), (18, 27), (13, 27), (8, 29)], "#c4a080")
    elif name == "VisibilityOff":
        sprite = ART["glyph"]("eye-off")
        sprite.line([(3, 28), (29, 3)], "#202038", 5)
        sprite.line([(3, 27), (28, 3)], "#d67e65", 3)
    elif name == "EmptyVanityLegs":
        # Tailored trousers with a sash and contrasting turned-up cuffs.
        sprite = ART["glyph"]("pants")
        sprite.box((8, 7, 23, 10), "#a776b4")
        sprite.line([(6, 25), (12, 26)], "#e8c26f", 2)
        sprite.line([(19, 26), (26, 25)], "#e8c26f", 2)
    else:
        return ART["render"]("MobileInventory", name)
    return sprite


def make_icon(name, style, size):
    src = raster(pictogram(name).ops)
    pixels = src.load()
    for y in range(src.height):
        for x in range(src.width):
            r, g, b, a = pixels[x, y]
            if a:
                pixels[x, y] = (*icon_color((r, g, b), style), a)
    if name == "SliderTrack":
        return src.resize(size, NEAREST)
    # Use the complete long side for a narrow arrow, coin or shield.
    src = src.crop(src.getbbox())
    src = ImageOps.contain(src, size, NEAREST)
    dest = Image.new("RGBA", size)
    dest.alpha_composite(src, ((size[0] - src.width) // 2, (size[1] - src.height) // 2))
    return dest


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--output", type=Path, default=DEFAULT_OUTPUT)
    output = parser.parse_args().output
    sizes = {k.split("/")[1]: tuple(v) for k, v in json.loads(SIZES.read_text()).items()
             if k.startswith("MobileInventory/") and not k.endswith(("/EquipmentGlyphs", "/Link"))}
    for key in ("Category1", "Category3"):
        sizes[key] = (32, 32)
    for style in ("calamity", "player"):
        directory = output / style
        directory.mkdir(parents=True, exist_ok=True)
        for key, size in sizes.items():
            if key in SURFACE_COLORS:
                image = surface(key, style).resize(size, NEAREST)
            else:
                image = make_icon(key, style, size)
            image.save(directory / f"{key}.png", optimize=True)
    (output / "catalog.json").write_text(json.dumps(sorted(sizes), indent=2) + "\n", encoding="utf-8")
    print(f"{len(sizes)} inventory textures per style")


if __name__ == "__main__":
    main()
