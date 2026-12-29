#!/usr/bin/env python3
"""Eight supplied red needle tips run clockwise: up, NE, right, SE, down, SW, left, NW.
Minecraft's angle property is zero for the needle pointing up, and increases clockwise.
Keep the PNGs unchanged and center each frame's angular interval around its direction.
"""
import json
from pathlib import Path
import shutil
import sys
ROOT = Path(__file__).resolve().parents[2]
SOURCE = Path(sys.argv[1]) if len(sys.argv) > 1 else Path('/home/yuri/Downloads/fix bug 13/bussula_ordem')
ASSETS = ROOT / 'src/main/resources/assets/espiral_arsenal'
MODELS = ASSETS / 'models/item'
for index in range(8):
    key = 'bussola_da_ordem_' + str(index)
    shutil.copyfile(SOURCE / ('bussola ordem' + str(index) + '.png'), ASSETS / 'textures/item' / (key + '.png'))
    (MODELS / (key + '.json')).write_text(json.dumps({
        'parent': 'minecraft:item/generated', 'textures': {'layer0': 'espiral_arsenal:item/' + key}
    }, indent=2) + '\n')
model = {
    'parent': 'minecraft:item/generated',
    'textures': {'layer0': 'espiral_arsenal:item/bussola_da_ordem_0'},
    'overrides': [{'predicate': {'minecraft:angle': 0}, 'model': 'espiral_arsenal:item/bussola_da_ordem_0'}]
}
for index in range(1, 9):
    model['overrides'].append({
        'predicate': {'minecraft:angle': (index - .5) / 8},
        'model': 'espiral_arsenal:item/bussola_da_ordem_' + str(index % 8)
    })
(MODELS / 'bussola_da_ordem.json').write_text(json.dumps(model, indent=2) + '\n')
print('Imported eight unchanged textures and directional models, with wraparound.')
