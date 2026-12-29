#!/usr/bin/env python3
"""Checks resource integrity and secondary textures of the new benches and cup."""
import json
import math
from pathlib import Path
ROOT = Path(__file__).resolve().parents[2]
ASSETS = ROOT / 'src/main/resources/assets/espiral_arsenal'
models = {'bancada_modificadora': 456, 'bancada_modificadora_sb': 276, 'bancada_amaldicoadora': 288, 'copo': 36}
for key, count in models.items():
    wrapper = json.loads((ASSETS / 'models/block' / (key + '.json')).read_text())
    mesh = json.loads((ASSETS / 'models/block/generated' / (key + '.mesh.json')).read_text())
    assert mesh['model'] == 'espiral_arsenal:block/' + key
    assert len(mesh['quads']) == count, (key, len(mesh['quads']))
    declared = set(wrapper['textures'].values())
    for face in mesh['quads']:
        assert face['texture'] in declared, (key, face['texture'])
        assert (ASSETS / 'textures' / (face['texture'].split(':')[1] + '.png')).is_file()
        assert len(face['positions']) == 4 and len(face['uvs']) == 4
        assert all(math.isfinite(v) for p in face['positions'] for v in p)
        assert all(math.isfinite(v) and 0 <= v <= 1 for uv in face['uvs'] for v in uv), key
    assert wrapper.get('display', {}).get('gui'), key
    if key == 'bancada_amaldicoadora':
        assert sum(q['texture'] == 'espiral_arsenal:item/frasco_elemental_energia' for q in mesh['quads']) == 6
for bench in ('bancada_modificadora', 'bancada_modificadora_sb'):
    variants = json.loads((ASSETS / 'blockstates' / (bench + '.json')).read_text())['variants']
    assert len(variants) == 4
    for value in variants.values():
        assert (ASSETS / 'models' / (value['model'].split(':')[1] + '.json')).is_file()
for source, target in [
    ('bancada modificadora.png', 'modificador.png'),
    ('bancada_modificadora_SB.png', 'modificador_sb.png'),
    ('bancada_amaldicoadora.png', 'maldicao.png')]:
    assert (ASSETS / 'textures/block' / target).read_bytes() == (Path('/home/yuri/Downloads/fix bug 13/bancada') / source).read_bytes()
assert (ASSETS / 'textures/block/copo.png').read_bytes() == Path('/home/yuri/Downloads/fix bug 13/armaimprovisada/copo.png').read_bytes()
print('PASS: four meshes, 1056 quads, valid UVs and textures, original PNGs, secondary flask texture and eight modification states.')
