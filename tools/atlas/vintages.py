"""Generate pixel sprites and models for the six cellar products."""
from pathlib import Path
import json
from PIL import Image, ImageDraw

root = Path(__file__).resolve().parents[2] / "src/main/resources/assets/marches"
for folder in ["textures/item", "models/item"]:
    (root / folder).mkdir(parents=True, exist_ok=True)
for i, (key, pigment, width, shoulder) in enumerate([
    ("ale", "bb7028", 9, 12), ("cider", "92ac48", 7, 10),
    ("mead", "efa334", 10, 14), ("wine", "ad3852", 6, 12),
    ("stout", "71412c", 8, 9), ("cordial", "478798", 9, 15),
]):
    name = "vintage_" + key
    im = Image.new("RGBA", (32, 32))
    d = ImageDraw.Draw(im)
    outline = "#201821"
    d.rectangle((12, 2, 19, 6), outline)
    d.rectangle((13, 3, 18, 5), "#bd8353")
    d.rectangle((13, 3, 15, 4), "#f9d393")
    for y in range(5, 30):
        w = 5 if y in (5, 6) else max(3, min(width, 3 + y - shoulder)) - max(0, y - 27)
        x = 16 - w
        d.line((x, y, 31-x, y), outline)
        if y in (5, 29):
            continue
        color = "#50706a" if y < shoulder else "#" + pigment
        d.line((x+1, y, 30-x, y), color)
        d.point((x+1, y), "#b0c9a7")
        d.line((29-x, y, 30-x, y), "#393335")
        if y in (6, 8, 26):
            d.line((x+1, y, 30-x, y), "#cd9951")
    d.polygon([(10,20),(15,15),(21,20),(16,25)], "#f2cf83", outline)
    d.rectangle((14,19,17,22), "#" + pigment)
    d.line((15,18,16,18), "#fff3cd")
    d.line((18-width,18,18-width,21), "#ffefcb")
    im.resize((64,64), Image.Resampling.NEAREST).save(root / f"textures/item/{name}.png")
    model = {"parent": "minecraft:item/generated", "textures": {"layer0": "marches:item/" + name}}
    (root / f"models/item/{name}.json").write_text(json.dumps(model) + chr(10))
