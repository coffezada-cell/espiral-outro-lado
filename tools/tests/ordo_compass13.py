#!/usr/bin/env python3
"""Check the red reference tips, all eight angle sectors and the circular seam."""
import json
import math
from pathlib import Path
from PIL import Image
ROOT = Path(__file__).resolve().parents[2]
ASSETS = ROOT / 'src/main/resources/assets/espiral_arsenal'
SOURCE = Path('/home/yuri/Downloads/fix bug 13/bussula_ordem')
model = json.loads((ASSETS / 'models/item/bussola_da_ordem.json').read_text())
assert len(model['overrides']) == 9
for index in range(8):
    source = SOURCE / ('bussola ordem' + str(index) + '.png')
    key = 'bussola_da_ordem_' + str(index)
    texture = ASSETS / 'textures/item' / (key + '.png')
    assert texture.read_bytes() == source.read_bytes()
    frame = json.loads((ASSETS / 'models/item' / (key + '.json')).read_text())
    assert frame['textures']['layer0'] == 'espiral_arsenal:item/' + key
    image = Image.open(source).convert('RGBA')
    red = [(x,y) for y in range(image.height) for x in range(image.width)
           if (lambda c: c[0] > 150 and c[1] < 100 and c[2] < 100 and c[3] > 100)(image.getpixel((x,y)))]
    assert red, source
    x = sum(p[0] for p in red) / len(red) - 11.5
    y = sum(p[1] for p in red) / len(red) - 10
    direction = math.atan2(x,-y) / math.tau % 1
    assert math.floor(direction * 8 + .5) % 8 == index, (index, direction)
for step in range(8193):
    angle = step / 8192
    chosen = None
    for entry in model['overrides']:
        if angle >= entry['predicate']['minecraft:angle']: chosen = entry['model']
    assert chosen == 'espiral_arsenal:item/bussola_da_ordem_' + str(math.floor(angle * 8 + .5) % 8), angle
assert 'CompassItemPropertyFunction' in (ROOT / 'src/client/java/dev/espiral/arsenal/client/EspiralArsenalClient.java').read_text()
print('PASS: eight original PNGs, red reference tips aligned, 8193 angle samples and wraparound; existing compass angle property preserved.')
