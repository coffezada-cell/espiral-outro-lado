"""Convert the supplied Blockbench exports to attached armor meshes."""
import json, math, sys, shutil
from pathlib import Path
source_dir=Path(sys.argv[1])
dest=Path(__file__).resolve().parents[2]/'src/main/resources/assets/espiral_arsenal/models/entity'
FACES={'north':[0,3,2,1],'south':[4,5,6,7],'west':[0,4,7,3],'east':[1,2,6,5],'down':[0,1,5,4],'up':[3,7,6,2]}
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
        if group['name'] not in ['head','body','left_arm','right_arm','waist','left_leg','right_leg','left_shoe','right_shoe']:return
        bone=group['name'];pivot=[8,24,8] if bone=='waist' else group['origin']
    for child in group.get('children',[]):visit(child,bone,pivot,parents+[group])

models={p.stem.replace(' ','_').replace('mascar_de','mascara_de'):p for p in source_dir.rglob('*.json')}
if '--update-models' in sys.argv:
    # New exports can update the wearable model without supplying a new inventory icon.
    assets=dest.parents[1]
    def write(path,data):
        path.parent.mkdir(parents=True,exist_ok=True)
        path.write_text(json.dumps(data,separators=(',',':'))+'\n')
    for name,path in models.items():
        if path.parent.name not in ('botas','capacete','peitoral'):continue
        source=json.loads(path.read_text())
        head=path.parent.name=='capacete'
        tex=assets/'textures/models/armor'/f'{name}.png'
        if path.with_suffix('.png').exists():
            tex=path.with_suffix('.png')
        if not tex.exists(): raise FileNotFoundError(tex)
        icon=path.with_name(path.stem+'icon.png')
        if icon.exists(): shutil.copyfile(icon,assets/'textures/item'/f'{name}.png')
        if head:
            target=assets/'textures/item/head'/f'{name}.png'
            target.parent.mkdir(parents=True,exist_ok=True)
            shutil.copyfile(tex,target)
            texture='espiral_arsenal:item/head/'+name
        else:
            if tex==path.with_suffix('.png'): shutil.copyfile(tex,assets/'textures/models/armor'/f'{name}.png')
            texture='textures/models/armor/'+name+'.png'
        textures={'#'+k:texture for k in source['textures']}
        quads=[]
        if not head:
            for group in source['groups']:visit(group)
            assert quads,name
            write(dest/(name+'.attached.json'),{'quads':quads})
            continue
        # Head exports are item models. Bake non-vanilla rotations, retaining display.head.
        for i in range(len(source['elements'])):element(i,'head',[0,0,0],[])
        for q in quads:
            del q['bone']
            q['positions']=[[-x,-y,z] for x,y,z in q['positions']]
        model='item/head/'+name
        write(assets/'models'/(model+'.json'),{'parent':'minecraft:block/cube_all',
              'textures':{'all':texture,'particle':texture},'display':source['display']})
        write(assets/'models/item/generated'/(name+'_head.mesh.json'),
              {'model':'espiral_arsenal:'+model,'quads':quads})
        if name=='capacete_romano':
            # No flat icon was supplied. Center the same mesh for hand and inventory.
            points=[p for q in quads for p in q['positions']]
            mid=[(min(axis)+max(axis))/2 for axis in zip(*points)]
            for q in quads:
                q['positions']=[[v-center+.5 for v,center in zip(p,mid)] for p in q['positions']]
            write(assets/'models/item/generated/capacete_romano.mesh.json',
                  {'model':'espiral_arsenal:item/'+name,'quads':quads})
            write(assets/'models/item/capacete_romano.json',{'parent':'minecraft:block/cube_all',
                  'textures':{'all':texture,'particle':texture},
                  'display':{'gui':{'rotation':[15,145,0],'scale':[.75]*3}}})
    sys.exit(0)
for icon in source_dir.rglob('*icon.png'):
    name=icon.stem[:-4]
    source=json.loads(models.get(name,models['armadura_generica']).read_text())
    textures={'#'+key:'textures/models/armor/'+name+'.png' for key in source['textures']}
    quads=[]
    for group in source['groups']:
        if name not in models and group['name'] not in (['head'] if icon.parent.name=='capacete' else ['left_shoe','right_shoe']):continue
        if isinstance(group,int):element(group,'head',[8,24,8],[])
        else:visit(group)
    assert quads, name
    (dest/(name+'.attached.json')).write_text(json.dumps({'quads':quads},separators=(',',':'))+'\n')
