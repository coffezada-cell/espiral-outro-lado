#!/usr/bin/env python3
"""Import Aaron's artwork, and bind his outfit to avatar bones."""
import json, math, shutil, sys
from pathlib import Path
ROOT=Path(__file__).resolve().parents[2]
SOURCE=Path(sys.argv[1]) if len(sys.argv)>1 else Path('/home/yuri/Downloads/aaron')
ASSETS=ROOT/'src/main/resources/assets/espiral_arsenal'
for src,dest in [('aaron.png','textures/entity/npc/aaron.png'),('aaron_dialogo.png','textures/gui/npc/aaron_dialogue.png'),
                 ('sniper.png','textures/models/armor/traje_aaron_costas.png'),('aarontrajes.png','textures/models/armor/traje_aaron.png'),
                 ('aarontrajesicon.png','textures/item/traje_aaron.png')]:
    path=ASSETS/dest;path.parent.mkdir(parents=True,exist_ok=True);shutil.copyfile(SOURCE/src,path)
(ASSETS/'models/item/traje_aaron.json').write_text(json.dumps({'parent':'minecraft:item/generated','textures':{'layer0':'espiral_arsenal:item/traje_aaron'}},indent=2)+'\n')
# The textured Java export includes the rifle carried on the back. Its sibling BBModel has no textures.
source=json.loads((SOURCE/'aarontrajes.json').read_text())
archive=ROOT/'model_sources/reference/aaron';archive.mkdir(parents=True,exist_ok=True)
for name in ['aarontrajes.json','aarontrajes.bbmodel','dialogos aaron.txt']:shutil.copyfile(SOURCE/name,archive/name)
FACES={'north':[0,3,2,1],'south':[4,5,6,7],'west':[0,4,7,3],'east':[1,2,6,5],'down':[0,1,5,4],'up':[3,7,6,2]}
textures={'#1':'textures/models/armor/traje_aaron_costas.png','#2':'textures/models/armor/traje_aaron.png'}
quads=[]
def rotate(point, r, origin):
    if not r:return point
    if isinstance(r,dict):
        origin=r.get('origin',origin)
        r=[r.get(a,0) if 'axis' not in r else r.get('angle',0) if r['axis']==a else 0 for a in ['x','y','z']]
    x,y,z=[v-o for v,o in zip(point,origin)];rx,ry,rz=[math.radians(a) for a in r]
    y,z=y*math.cos(rx)-z*math.sin(rx),y*math.sin(rx)+z*math.cos(rx)
    x,z=x*math.cos(ry)+z*math.sin(ry),-x*math.sin(ry)+z*math.cos(ry)
    x,y=x*math.cos(rz)-y*math.sin(rz),x*math.sin(rz)+y*math.cos(rz)
    return [x+origin[0],y+origin[1],z+origin[2]]
def element(index,bone,pivot,parents):
    e=source['elements'][index];x,y,z=e['from'];X,Y,Z=e['to']
    points=[[x,y,z],[X,y,z],[X,Y,z],[x,Y,z],[x,y,Z],[X,y,Z],[X,Y,Z],[x,Y,Z]]
    for n,p in enumerate(points):
        p=rotate(p,e.get('rotation'),[8,8,8])
        for group in reversed(parents):p=rotate(p,group.get('rotation'),group.get('origin',[8,8,8]))
        points[n]=[-(p[0]-pivot[0])/16,(pivot[1]-p[1])/16,(p[2]-pivot[2])/16]
    for side,ids in FACES.items():
        face=e.get('faces',{}).get(side)
        if not face or face.get('texture') not in textures:continue
        u,v,U,V=[a/16 for a in face['uv']]
        uv=[[u,V],[u,v],[U,v],[U,V]] if side in ['north','east','up'] else [[u,V],[U,V],[U,v],[u,v]]
        for _ in range(int(face.get('rotation',0)/90)%4):uv=[uv[3],uv[0],uv[1],uv[2]]
        quads.append({'bone':bone,'texture':textures[face['texture']], 'positions':[points[n] for n in ids],'uvs':uv})
def visit(group,bone=None,pivot=None,parents=None):
    parents=parents or []
    if isinstance(group,int):element(group,bone,pivot,parents);return
    if bone is None:
        if group['name'] not in ['head','body','left_arm','right_arm']:return
        bone=group['name'];pivot=group['origin']
    for child in group.get('children',[]):visit(child,bone,pivot,parents+[group])
for group in source['groups']:visit(group)
path=ASSETS/'models/entity/traje_aaron.attached.json';path.parent.mkdir(parents=True,exist_ok=True)
path.write_text(json.dumps({'quads':quads},ensure_ascii=False,separators=(',',':'))+'\n')
print('Imported Aaron, dialogue layout, outfit icon and',len(quads),'attached outfit faces.')
