"""Backport assets: textures, models, blockstates, lang lines and recipes for the
blocks and items in src/game/java/net/minecraft/backport, in 1.12.2 format.

Textures (and models where a shape is needed) come from a modern resource pack
template (the 26.3 template). They are copied into the repo, so builds don't
need the pack. Everything this writes is listed in
desktopRuntime/resources/assets/minecraft/backport_assets.txt, and running it
again rewrites the same files.

usage: python3 tools/backport_assets.py <modern template.zip>
then:  python3 tools/build_epk.py
"""
import json
import os
import re
import sys
import zipfile

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
MC = os.path.join(ROOT, 'desktopRuntime', 'resources', 'assets', 'minecraft')
ZIP = zipfile.ZipFile(sys.argv[1])
SRC = 'assets/minecraft/'
written = []
lang = {}
recipes = {}


def write(rel, data):
    p = os.path.join(MC, rel)
    os.makedirs(os.path.dirname(p), exist_ok=True)
    if isinstance(data, (dict, list)):
        data = json.dumps(data, indent=2) + '\n'
    if isinstance(data, str):
        data = data.encode('utf-8')
    with open(p, 'wb') as f:
        f.write(data)
    written.append(rel)


def tex(modern, kind='block', name=None):
    """Copies textures/<kind>/<modern>.png from the template to textures/<kind>s/<name>.png; returns the 1.12 path."""
    name = name or modern
    data = ZIP.read(SRC + 'textures/%s/%s.png' % (kind, modern))
    write('textures/%ss/%s.png' % (kind, name), data)
    meta = SRC + 'textures/%s/%s.png.mcmeta' % (kind, modern)
    if meta in ZIP.namelist():
        m = json.loads(ZIP.read(meta))
        if 'animation' in m:  # 1.12 only knows the animation section
            write('textures/%ss/%s.png.mcmeta' % (kind, name), {'animation': m['animation']})
    return '%ss/%s' % (kind, name)


def modern_model(name):
    return json.loads(ZIP.read(SRC + 'models/block/%s.json' % name))


def model(name, parent, textures=None, elements=None, ao=None):
    m = {'parent': parent} if parent else {}
    if ao is not None:
        m['ambientocclusion'] = ao
    if textures:
        m['textures'] = textures
    if elements:
        m['elements'] = elements
    write('models/block/%s.json' % name, m)


def item_block(name, block_model):
    write('models/item/%s.json' % name, {'parent': 'block/%s' % block_model})


def item_flat(name, texture):
    write('models/item/%s.json' % name, {'parent': 'item/generated', 'textures': {'layer0': texture}})


def states(name, variants):
    write('blockstates/%s.json' % name, {'variants': variants})


def tile_name(unloc, text):
    lang['tile.%s.name' % unloc] = text


def item_name(unloc, text):
    lang['item.%s.name' % unloc] = text


def recipe(name, r):
    recipes[name] = r


def shaped(result, count, pattern, key, group=None, data=None):
    r = {'type': 'crafting_shaped', 'pattern': pattern, 'key': key,
         'result': dict({'item': 'minecraft:' + result}, **({'count': count} if count > 1 else {}))}
    if data is not None:
        r['result']['data'] = data
    if group:
        r['group'] = group
    return r


def item(name, data=None):
    d = {'item': 'minecraft:' + name}
    if data is not None:
        d['data'] = data
    return d


def title(s):
    return ' '.join(w.capitalize() for w in s.split('_'))


# ---- water inside plants -------------------------------------------------------------
# A waterlogged block draws a water box (tinted like water, tintindex 0) around its own
# shape. The block hides each box face next to water or solid blocks (BackportWater).
WATER = 'blocks/water_still'


SURFACE_H = 14.22  # a still water surface is 8/9 of a block high


def water_box(surface=False):
    """The water around a waterlogged plant; at the surface it stops at water height."""
    h = SURFACE_H if surface else 16
    faces = {}
    for f in ('down', 'up', 'north', 'south', 'west', 'east'):
        uv = [0, 0, 16, 16] if f in ('down', 'up') else [0, 16 - h, 16, 16]
        face = {'uv': uv, 'texture': '#water', 'tintindex': 0}
        if not (surface and f == 'up'):
            face['cullface'] = f
        faces[f] = face
    return {'from': [0, 0, 0], 'to': [16, h, 16], 'shade': False, 'faces': faces}


def wet_model(name, textures, plant_elements):
    """A waterlogged plant: <name> (under water) and <name>_surface (top block of the water)."""
    # just the plant: the chunk renderer draws real water in waterlogged blocks (RenderChunk), so
    # the surface joins the water around it and works from below and with realistic water shaders
    model(name, 'block/block', textures, plant_elements, ao=False)
    model(name + '_surface', 'block/block', textures, plant_elements, ao=False)


def fix_paths(elements):
    """Modern elements -> 1.12: drops keys 1.12 doesn't know."""
    out = []
    for e in elements:
        e = {k: v for k, v in e.items() if k in ('from', 'to', 'rotation', 'shade', 'faces')}
        out.append(e)
    return out


def cross_elements(texture_key='cross'):
    """1.12's block/cross elements (two crossed planes), so a water box can sit next to them."""
    base = json.load(open(os.path.join(MC, 'models/block/cross.json')))
    els = json.loads(json.dumps(base['elements']).replace('#cross', '#' + texture_key))
    return els


# ======================================================================================
# 1.13 Update Aquatic
# ======================================================================================
WOODS = ['oak', 'spruce', 'birch', 'jungle', 'acacia', 'dark_oak']
OLD = {'oak': 'oak', 'spruce': 'spruce', 'birch': 'birch', 'jungle': 'jungle', 'acacia': 'acacia', 'dark_oak': 'big_oak'}
PILLAR = {'axis=y': {'model': None}, 'axis=z': {'model': None, 'x': 90}, 'axis=x': {'model': None, 'x': 90, 'y': 90}}


def pillar_states(name, model_name):
    v = {}
    for k, d in PILLAR.items():
        d = dict(d)
        d['model'] = model_name
        v[k] = d
    states(name, v)


for i, w in enumerate(WOODS):
    side = tex('stripped_%s_log' % w)
    top = tex('stripped_%s_log_top' % w)
    n = 'stripped_%s_log' % w
    model(n, 'block/cube_column', {'end': top, 'side': side})
    pillar_states(n, n)
    item_block(n, n)
    tile_name(n, 'Stripped %s Log' % title(w))
    recipe(n.replace('_log', '_log_planks'), shaped('planks', 4, ['#'], {'#': item(n)}, 'planks', data=i))

    n = '%s_wood' % w
    model(n, 'block/cube_all', {'all': 'blocks/log_%s' % OLD[w]})
    pillar_states(n, n)
    item_block(n, n)
    tile_name(n, '%s Wood' % title(w))
    log = 'log' if i < 4 else 'log2'
    recipe(n, shaped(n, 3, ['##', '##'], {'#': item(log, i % 4)}, 'bark'))
    recipe(n + '_planks', shaped('planks', 4, ['#'], {'#': item(n)}, 'planks', data=i))

    n = 'stripped_%s_wood' % w
    model(n, 'block/cube_all', {'all': side})
    pillar_states(n, n)
    item_block(n, n)
    tile_name(n, 'Stripped %s Wood' % title(w))
    recipe(n, shaped(n, 3, ['##', '##'], {'#': item('stripped_%s_log' % w)}, 'bark'))
    recipe(n + '_planks', shaped('planks', 4, ['#'], {'#': item(n)}, 'planks', data=i))

for i, w in enumerate(WOODS[1:], start=1):
    planks = 'blocks/planks_%s' % OLD[w]
    # trapdoor: 1.12 trapdoor shapes with the modern texture
    t = tex('%s_trapdoor' % w)
    n = '%s_trapdoor' % w
    for part in ('bottom', 'top', 'open'):
        model('%s_%s' % (n, part), 'block/trapdoor_%s' % part, {'texture': t})
    base = json.load(open(os.path.join(MC, 'blockstates/trapdoor.json')))
    states(n, {k: dict(v, model=v['model'].replace('wooden_trapdoor', n)) for k, v in base['variants'].items()})
    item_block(n, n + '_bottom')
    tile_name(n, '%s Trapdoor' % title(w))
    recipe(n, shaped(n, 2, ['###', '###'], {'#': item('planks', i)}, 'wooden_trapdoor'))

    n = '%s_button' % w
    model(n, 'block/button', {'texture': planks})
    model(n + '_pressed', 'block/button_pressed', {'texture': planks})
    model(n + '_inventory', 'block/button_inventory', {'texture': planks})
    base = json.load(open(os.path.join(MC, 'blockstates/wooden_button.json')))
    states(n, {k: dict(v, model=v['model'].replace('wooden_button', n)) for k, v in base['variants'].items()})
    item_block(n, n + '_inventory')
    tile_name(n, '%s Button' % title(w))
    recipe(n, {'type': 'crafting_shapeless', 'group': 'wooden_button', 'ingredients': [item('planks', i)],
               'result': {'item': 'minecraft:' + n}})

    n = '%s_pressure_plate' % w
    model(n + '_up', 'block/pressure_plate_up', {'texture': planks})
    model(n + '_down', 'block/pressure_plate_down', {'texture': planks})
    states(n, {'powered=false': {'model': n + '_up'}, 'powered=true': {'model': n + '_down'}})
    item_block(n, n + '_up')
    tile_name(n, '%s Pressure Plate' % title(w))
    recipe(n, shaped(n, 1, ['##'], {'#': item('planks', i)}, 'wooden_pressure_plate'))

# 1.12's own oak recipes accepted any planks; in 1.13 they are oak only
for f, key in (('wooden_button', None), ('trapdoor', None), ('wooden_pressure_plate', None)):
    p = os.path.join(MC, 'recipes/%s.json' % f)
    r = json.load(open(p))
    if 'key' in r:
        r['key']['#'] = item('planks', 0)
    r['group'] = {'wooden_button': 'wooden_button', 'trapdoor': 'wooden_trapdoor', 'wooden_pressure_plate': 'wooden_pressure_plate'}[f]
    write('recipes/%s.json' % f, r)

# blue ice, dried kelp block, prismarine stairs
model('blue_ice', 'block/cube_all', {'all': tex('blue_ice')})
states('blue_ice', {'normal': {'model': 'blue_ice'}})
item_block('blue_ice', 'blue_ice')
tile_name('blue_ice', 'Blue Ice')
recipe('blue_ice', shaped('blue_ice', 1, ['###', '###', '###'], {'#': item('packed_ice')}))

model('dried_kelp_block', 'block/cube_bottom_top',
      {'top': tex('dried_kelp_top'), 'bottom': tex('dried_kelp_bottom'), 'side': tex('dried_kelp_side')})
states('dried_kelp_block', {'normal': {'model': 'dried_kelp_block'}})
item_block('dried_kelp_block', 'dried_kelp_block')
tile_name('dried_kelp_block', 'Dried Kelp Block')
recipe('dried_kelp_block', shaped('dried_kelp_block', 1, ['###', '###', '###'], {'#': item('dried_kelp')}))
recipe('dried_kelp', {'type': 'crafting_shapeless', 'ingredients': [item('dried_kelp_block')], 'result': {'item': 'minecraft:dried_kelp', 'count': 9}})
item_flat('dried_kelp', tex('dried_kelp', 'item'))
item_name('dried_kelp', 'Dried Kelp')

base = json.load(open(os.path.join(MC, 'blockstates/stone_brick_stairs.json')))
for n, t, data, label in (('prismarine_stairs', 'blocks/prismarine_rough', 0, 'Prismarine Stairs'),
                          ('prismarine_brick_stairs', 'blocks/prismarine_bricks', 1, 'Prismarine Brick Stairs'),
                          ('dark_prismarine_stairs', 'blocks/prismarine_dark', 2, 'Dark Prismarine Stairs')):
    for kind in ('', 'inner_', 'outer_'):
        model(n.replace('stairs', kind + 'stairs'), 'block/%sstairs' % kind, {'bottom': t, 'top': t, 'side': t})
    states(n, {k: dict(v, model=v['model'].replace('stone_brick_', n.replace('stairs', ''))) for k, v in base['variants'].items()})
    item_block(n, n)
    tile_name(n, label)
    recipe(n, shaped(n, 4, ['#  ', '## ', '###'], {'#': item('prismarine', data)}))

# kelp, seagrass, sea pickles: plant + water box
kelp_t = tex('kelp')
kelp_plant_t = tex('kelp_plant')
for n, t in (('kelp', kelp_t), ('kelp_plant', kelp_plant_t)):
    wet_model(n, {'particle': t, 'cross': t, 'water': WATER}, cross_elements())
SURF = {'false': '', 'true': '_surface'}
states('kelp', {'age=%d,surface=%s' % (a, k): {'model': 'kelp' + v} for a in range(16) for k, v in SURF.items()})
states('kelp_plant', {'surface=%s' % k: {'model': 'kelp_plant' + v} for k, v in SURF.items()})
item_flat('kelp', tex('kelp', 'item', 'kelp_item'))
tile_name('kelp', 'Kelp')
tile_name('kelp_plant', 'Kelp Plant')

sg = fix_paths(modern_model('template_seagrass')['elements'])
for n, mt in (('seagrass', 'seagrass'), ('tall_seagrass_top', 'tall_seagrass_top'), ('tall_seagrass_bottom', 'tall_seagrass_bottom')):
    t = tex(mt)
    wet_model(n, {'particle': t, 'texture': t, 'water': WATER}, sg)
states('seagrass', {'surface=%s' % k: {'model': 'seagrass' + v} for k, v in SURF.items()})
states('tall_seagrass', {'half=%s,surface=%s' % (h, k): {'model': m + v} for h, m in (('upper', 'tall_seagrass_top'), ('lower', 'tall_seagrass_bottom'))
                         for k, v in SURF.items()})
item_flat('seagrass', tex('seagrass', 'item', 'seagrass_item'))
tile_name('seagrass', 'Seagrass')
tile_name('tall_seagrass', 'Tall Seagrass')

pickle_t = tex('sea_pickle')
pv = {}
for count, mname in ((1, 'sea_pickle'), (2, 'two_sea_pickles'), (3, 'three_sea_pickles'), (4, 'four_sea_pickles')):
    els = fix_paths(modern_model(mname)['elements'])
    wet_model(mname, {'particle': pickle_t, 'all': pickle_t, 'water': WATER}, els)
    dead = mname.replace('sea_pickle', 'dead_sea_pickle') if count == 1 else mname.replace('sea_pickles', 'dead_sea_pickles')
    model(dead, 'block/block', {'particle': pickle_t, 'all': pickle_t}, els)
    for k, v in SURF.items():
        pv['pickles=%d,surface=%s,waterlogged=true' % (count, k)] = {'model': mname + v}
        pv['pickles=%d,surface=%s,waterlogged=false' % (count, k)] = {'model': dead}
states('sea_pickle', pv)
item_flat('sea_pickle', tex('sea_pickle', 'item', 'sea_pickle_item'))
tile_name('sea_pickle', 'Sea Pickle')

# ======================================================================================
# generic modern -> 1.12 model conversion
# ======================================================================================
SAME_PARENTS = {'block', 'cube', 'cube_all', 'cube_column', 'cube_bottom_top', 'cross', 'orientable', 'stairs', 'inner_stairs',
                'outer_stairs', 'thin_block', 'leaves', 'button', 'button_pressed', 'button_inventory', 'pressure_plate_up',
                'pressure_plate_down', 'fence_post', 'fence_side', 'fence_inventory', 'fence_gate_closed', 'fence_gate_open',
                'wall_gate_closed', 'wall_gate_open', 'cube_mirrored_all', 'cube_top'}
converted = set()


def tex_ref(v):
    """A modern texture value -> 1.12 path (copying the texture); '#ref' stays."""
    if v.startswith('#'):
        return v
    v = v.replace('minecraft:', '')
    kind, name = v.split('/', 1)
    if kind == 'block':
        if not os.path.exists(os.path.join(MC, 'textures/blocks/%s.png' % name)) or name in COPIED or 'textures/blocks/%s.png' % name in OURS:
            tex(name)
            COPIED.add(name)
        return 'blocks/' + name
    if kind == 'item':
        tex(name, 'item')
        return 'items/' + name
    return v


COPIED = set()
_man = os.path.join(MC, 'backport_assets.txt')
OURS = set(open(_man).read().split()) if os.path.exists(_man) else set()  # files an earlier run wrote


def conv(modern, name=None):
    """Converts models/block/<modern>.json (and its parents) to 1.12; returns 'block/<name>'."""
    name = name or modern
    if name in converted:
        return 'block/' + name
    m = modern_model(modern)
    out = {}
    parent = m.get('parent', '').replace('minecraft:', '')
    if parent:
        pn = parent.split('/', 1)[1]
        out['parent'] = 'block/' + pn if pn in SAME_PARENTS else conv(pn)
    for k in ('ambientocclusion', 'display'):
        if k in m:
            out[k] = m[k]
    if 'textures' in m:
        out['textures'] = {k: tex_ref(v) for k, v in m['textures'].items()}
    if 'elements' in m:
        els = []
        for e in m['elements']:
            e2 = {k: v for k, v in e.items() if k in ('from', 'to', 'rotation', 'shade', 'faces')}
            if 'rotation' in e2:  # 1.12 only accepts -45..45 in 22.5 steps on one axis
                r = dict(e2['rotation'])
                r['angle'] = max(-45.0, min(45.0, round(float(r.get('angle', 0)) / 22.5) * 22.5))
                r = {k: v for k, v in r.items() if k in ('origin', 'axis', 'angle', 'rescale')}
                if 'axis' not in r:
                    r['axis'] = 'y'
                e2['rotation'] = r
            e2['faces'] = {f: {k: v for k, v in d.items() if k in ('uv', 'texture', 'cullface', 'rotation', 'tintindex')}
                           for f, d in e['faces'].items()}
            els.append(e2)
        out['elements'] = els
    write('models/block/%s.json' % name, out)
    converted.add(name)
    return 'block/' + name


def modern_states(name, rename=None, extra=None):
    """Modern blockstate variants -> 1.12, dropping properties 1.12 blocks don't have."""
    d = json.loads(ZIP.read(SRC + 'blockstates/%s.json' % name))
    v = {}
    for key, val in d['variants'].items():
        if isinstance(val, list):
            val = val[0]
        props = [p for p in key.split(',') if p and not p.startswith('waterlogged=') and not p.startswith('signal_fire=')]
        k = ','.join(sorted(props)) or 'normal'
        mname = val['model'].replace('minecraft:', '').split('/', 1)[1]
        conv(mname)
        e = {'model': mname}
        for r in ('x', 'y', 'uvlock'):
            if r in val:
                e[r] = val[r]
        v[k] = e
    states(rename or name, v)


def simple_block(name, label, modern=None):
    conv(modern or name, name)
    states(name, {'normal': {'model': name}})
    item_block(name, name)
    tile_name(name, label)


def pillar_block(name, label):
    conv(name)
    pillar_states(name, name)
    item_block(name, name)
    tile_name(name, label)


def stairs_block(name, label, t_side, t_top=None, t_bottom=None):
    t_top = t_top or t_side
    t_bottom = t_bottom or t_top
    base = json.load(open(os.path.join(MC, 'blockstates/stone_brick_stairs.json')))
    for kind in ('', 'inner_', 'outer_'):
        model(name.replace('stairs', kind + 'stairs'), 'block/%sstairs' % kind, {'bottom': t_bottom, 'top': t_top, 'side': t_side})
    states(name, {k: dict(v, model=v['model'].replace('stone_brick_', name.replace('stairs', ''))) for k, v in base['variants'].items()})
    item_block(name, name)
    tile_name(name, label)


def cross_plant(name, label, item_tex=None):
    conv(name)
    states(name, {'normal': {'model': name}})
    item_flat(name, item_tex or 'blocks/' + name)
    tile_name(name, label)


PLANKS_ANY = [item('planks', d) for d in range(6)]
LOGS_ANY = [item('log', d) for d in range(4)] + [item('log2', d) for d in range(2)]


def stairs_recipe(name, ing):
    recipe(name, shaped(name, 4, ['#  ', '## ', '###'], {'#': ing}, None))


# ======================================================================================
# 1.14 Village & Pillage
# ======================================================================================
for n, label, light_src in (('lantern', 'Lantern', 'torch'), ('soul_lantern', 'Soul Lantern', 'soul_torch')):
    conv(n)
    conv(n + '_hanging')
    states(n, {'hanging=false': {'model': n}, 'hanging=true': {'model': n + '_hanging'}})
    item_flat(n, tex(n, 'item', n + '_item'))
    tile_name(n, label)
    recipe(n, shaped(n, 1, ['NNN', 'NTN', 'NNN'], {'N': item('iron_nugget'), 'T': item(light_src)}))

for n, label, center in (('campfire', 'Campfire', [item('coal', 0), item('coal', 1)]), ('soul_campfire', 'Soul Campfire', [item('soul_sand'), item('soul_soil')])):
    d = json.loads(ZIP.read(SRC + 'blockstates/%s.json' % n))
    v = {}
    for key, val in d['variants'].items():
        props = dict(p.split('=') for p in key.split(','))
        if props.get('signal_fire') == 'true' or props.get('waterlogged') == 'true':
            continue
        mname = val['model'].replace('minecraft:', '').split('/', 1)[1]
        conv(mname)
        e = {'model': mname}
        if 'y' in val:
            e['y'] = val['y']
        v['facing=%s,lit=%s' % (props['facing'], props['lit'])] = e
    states(n, v)
    item_flat(n, tex(n, 'item', n + '_item'))
    tile_name(n, label)
    recipe(n, shaped(n, 1, [' S ', 'SCS', 'LLL'], {'S': item('stick'), 'C': center, 'L': LOGS_ANY}))

for a in range(4):
    conv('sweet_berry_bush_stage%d' % a)
states('sweet_berry_bush', {'age=%d' % a: {'model': 'sweet_berry_bush_stage%d' % a} for a in range(4)})
tile_name('sweet_berry_bush', 'Sweet Berry Bush')
item_flat('sweet_berries', tex('sweet_berries', 'item'))
item_name('sweet_berries', 'Sweet Berries')
lang['death.attack.sweetBerryBush'] = '%1$s was poked to death by a sweet berry bush'

for n, label in (('cornflower', 'Cornflower'), ('lily_of_the_valley', 'Lily of the Valley'), ('wither_rose', 'Wither Rose')):
    cross_plant(n, label)

simple_block('smooth_stone', 'Smooth Stone')
modern_states('barrel')
item_block('barrel', 'barrel')
tile_name('barrel', 'Barrel')
lang['container.barrel'] = 'Barrel'
recipe('barrel', shaped('barrel', 1, ['PSP', 'P P', 'PSP'], {'P': PLANKS_ANY, 'S': [item('wooden_slab', d) for d in range(6)]}))
for n, label, rec in (('smoker', 'Smoker', shaped('smoker', 1, [' L ', 'LFL', ' L '], {'L': LOGS_ANY, 'F': item('furnace')})),
                      ('blast_furnace', 'Blast Furnace', shaped('blast_furnace', 1, ['III', 'IFI', 'SSS'], {'I': item('iron_ingot'), 'F': item('furnace'), 'S': item('smooth_stone')}))):
    d = json.loads(ZIP.read(SRC + 'blockstates/%s.json' % n))
    v = {}
    for key, val in d['variants'].items():
        mname = val['model'].replace('minecraft:', '').split('/', 1)[1]
        conv(mname)
        e = {'model': mname}
        if 'y' in val:
            e['y'] = val['y']
        props = dict(p.split('=') for p in key.split(','))
        v['facing=%s,lit=%s' % (props['facing'], props['lit'])] = e
    states(n, v)
    item_block(n, n)
    tile_name(n, label)
    lang['container.' + n] = label
    recipe(n, rec)

for n, label, rec in (('smithing_table', 'Smithing Table', shaped('smithing_table', 1, ['II', 'PP', 'PP'], {'I': item('iron_ingot'), 'P': PLANKS_ANY})),
                      ('fletching_table', 'Fletching Table', shaped('fletching_table', 1, ['FF', 'PP', 'PP'], {'F': item('flint'), 'P': PLANKS_ANY})),
                      ('cartography_table', 'Cartography Table', shaped('cartography_table', 1, ['AA', 'PP', 'PP'], {'A': item('paper'), 'P': PLANKS_ANY}))):
    simple_block(n, label)
    recipe(n, rec)

STAIRS14 = [('plain_stone_stairs', 'Stone Stairs', 'blocks/stone', item('stone', 0)),  # 1.12's stone_stairs is cobblestone stairs
            ('granite_stairs', 'Granite Stairs', 'blocks/stone_granite', item('stone', 1)),
            ('polished_granite_stairs', 'Polished Granite Stairs', 'blocks/stone_granite_smooth', item('stone', 2)),
            ('diorite_stairs', 'Diorite Stairs', 'blocks/stone_diorite', item('stone', 3)),
            ('polished_diorite_stairs', 'Polished Diorite Stairs', 'blocks/stone_diorite_smooth', item('stone', 4)),
            ('andesite_stairs', 'Andesite Stairs', 'blocks/stone_andesite', item('stone', 5)),
            ('polished_andesite_stairs', 'Polished Andesite Stairs', 'blocks/stone_andesite_smooth', item('stone', 6)),
            ('mossy_cobblestone_stairs', 'Mossy Cobblestone Stairs', 'blocks/cobblestone_mossy', item('mossy_cobblestone')),
            ('mossy_stone_brick_stairs', 'Mossy Stone Brick Stairs', 'blocks/stonebrick_mossy', item('stonebrick', 1)),
            ('end_stone_brick_stairs', 'End Stone Brick Stairs', 'blocks/end_bricks', item('end_bricks')),
            ('red_nether_brick_stairs', 'Red Nether Brick Stairs', 'blocks/red_nether_brick', item('red_nether_brick')),
            ('smooth_sandstone_stairs', 'Smooth Sandstone Stairs', 'blocks/sandstone_top', item('sandstone', 2)),
            ('smooth_red_sandstone_stairs', 'Smooth Red Sandstone Stairs', 'blocks/red_sandstone_top', item('red_sandstone', 2))]
for n, label, t, ing in STAIRS14:
    stairs_block(n, label, t)
    stairs_recipe(n, ing)

# ======================================================================================
# 1.15 Buzzy Bees
# ======================================================================================
simple_block('honey_block', 'Honey Block')
simple_block('honeycomb_block', 'Honeycomb Block')
item_flat('honey_bottle', tex('honey_bottle', 'item'))
item_name('honey_bottle', 'Honey Bottle')
item_flat('honeycomb', tex('honeycomb', 'item'))
item_name('honeycomb', 'Honeycomb')
recipe('honey_block', shaped('honey_block', 1, ['HH', 'HH'], {'H': item('honey_bottle')}))
recipe('honey_bottle', {'type': 'crafting_shapeless', 'ingredients': [item('honey_block')] + [item('glass_bottle')] * 4,
                        'result': {'item': 'minecraft:honey_bottle', 'count': 4}})
recipe('honeycomb_block', shaped('honeycomb_block', 1, ['HH', 'HH'], {'H': item('honeycomb')}))

# ======================================================================================
# 1.16 Nether Update
# ======================================================================================
simple_block('ancient_debris', 'Ancient Debris')  # a plain block in Java, even though its model is a column
simple_block('netherite_block', 'Block of Netherite')
for i, w in enumerate(('crimson', 'warped')):
    W = title(w)
    for n, label in (('%s_stem' % w, '%s Stem' % W), ('stripped_%s_stem' % w, 'Stripped %s Stem' % W),
                     ('%s_hyphae' % w, '%s Hyphae' % W), ('stripped_%s_hyphae' % w, 'Stripped %s Hyphae' % W)):
        conv(n)
        pillar_states(n, n)
        item_block(n, n)
        tile_name(n, label)
    planks = '%s_planks' % w
    simple_block(planks, '%s Planks' % W)
    pt = 'blocks/' + planks
    for src in ('%s_stem' % w, 'stripped_%s_stem' % w, '%s_hyphae' % w, 'stripped_%s_hyphae' % w):
        recipe(planks + '_from_' + src, shaped(planks, 4, ['#'], {'#': item(src)}, 'planks'))
    recipe('%s_hyphae' % w, shaped('%s_hyphae' % w, 3, ['##', '##'], {'#': item('%s_stem' % w)}, 'bark'))
    recipe('stripped_%s_hyphae' % w, shaped('stripped_%s_hyphae' % w, 3, ['##', '##'], {'#': item('stripped_%s_stem' % w)}, 'bark'))
    stairs_block('%s_stairs' % w, '%s Stairs' % W, pt)
    stairs_recipe('%s_stairs' % w, item(planks))
    t = tex('%s_trapdoor' % w)
    n = '%s_trapdoor' % w
    for part in ('bottom', 'top', 'open'):
        model('%s_%s' % (n, part), 'block/trapdoor_%s' % part, {'texture': t})
    base = json.load(open(os.path.join(MC, 'blockstates/trapdoor.json')))
    states(n, {k: dict(v, model=v['model'].replace('wooden_trapdoor', n)) for k, v in base['variants'].items()})
    item_block(n, n + '_bottom')
    tile_name(n, '%s Trapdoor' % W)
    recipe(n, shaped(n, 2, ['###', '###'], {'#': item(planks)}, 'wooden_trapdoor'))
    n = '%s_button' % w
    model(n, 'block/button', {'texture': pt})
    model(n + '_pressed', 'block/button_pressed', {'texture': pt})
    model(n + '_inventory', 'block/button_inventory', {'texture': pt})
    base = json.load(open(os.path.join(MC, 'blockstates/wooden_button.json')))
    states(n, {k: dict(v, model=v['model'].replace('wooden_button', n)) for k, v in base['variants'].items()})
    item_block(n, n + '_inventory')
    tile_name(n, '%s Button' % W)
    recipe(n, {'type': 'crafting_shapeless', 'group': 'wooden_button', 'ingredients': [item(planks)], 'result': {'item': 'minecraft:' + n}})
    n = '%s_pressure_plate' % w
    model(n + '_up', 'block/pressure_plate_up', {'texture': pt})
    model(n + '_down', 'block/pressure_plate_down', {'texture': pt})
    states(n, {'powered=false': {'model': n + '_up'}, 'powered=true': {'model': n + '_down'}})
    item_block(n, n + '_up')
    tile_name(n, '%s Pressure Plate' % W)
    recipe(n, shaped(n, 1, ['##'], {'#': item(planks)}, 'wooden_pressure_plate'))
    n = '%s_fence' % w
    for part in ('post', 'side', 'inventory'):
        model('%s_%s' % (n, part), 'block/fence_%s' % part, {'texture': pt})
    base = json.load(open(os.path.join(MC, 'blockstates/dark_oak_fence.json')))
    states_mp = json.loads(json.dumps(base).replace('dark_oak_fence', n))
    write('blockstates/%s.json' % n, states_mp)
    item_block(n, n + '_inventory')
    tile_name(n, '%s Fence' % W)
    recipe(n, shaped(n, 3, ['PSP', 'PSP'], {'P': item(planks), 'S': item('stick')}, 'wooden_fence'))
    n = '%s_fence_gate' % w
    for part in ('closed', 'open', 'wall_closed', 'wall_open'):
        src = json.load(open(os.path.join(MC, 'models/block/dark_oak_fence_gate_%s.json' % part))) if os.path.exists(os.path.join(MC, 'models/block/dark_oak_fence_gate_%s.json' % part)) else None
        parent = src['parent'] if src else ('block/fence_gate_' + part if 'wall' not in part else 'block/wall_gate_' + part.split('_')[1])
        model('%s_%s' % (n, part), parent, {'texture': pt})
    base = json.load(open(os.path.join(MC, 'blockstates/dark_oak_fence_gate.json')))
    write('blockstates/%s.json' % n, json.loads(json.dumps(base).replace('dark_oak_fence_gate', n)))
    item_block(n, n + '_closed')
    tile_name(n, '%s Fence Gate' % W)
    recipe(n, shaped(n, 1, ['SPS', 'SPS'], {'P': item(planks), 'S': item('stick')}, 'wooden_fence_gate'))
    simple_block('%s_nylium' % w, '%s Nylium' % W)
    cross_plant('%s_fungus' % w, '%s Fungus' % W)
    cross_plant('%s_roots' % w, '%s Roots' % W)
cross_plant('nether_sprouts', 'Nether Sprouts')
simple_block('warped_wart_block', 'Warped Wart Block')
simple_block('shroomlight', 'Shroomlight')
simple_block('soul_soil', 'Soul Soil')
conv('soul_torch')
conv('soul_wall_torch')
states('soul_torch', {'facing=up': {'model': 'soul_torch'}, 'facing=east': {'model': 'soul_wall_torch'}, 'facing=south': {'model': 'soul_wall_torch', 'y': 90},
                      'facing=west': {'model': 'soul_wall_torch', 'y': 180}, 'facing=north': {'model': 'soul_wall_torch', 'y': 270}})
item_flat('soul_torch', 'blocks/soul_torch')
tile_name('soul_torch', 'Soul Torch')
recipe('soul_torch', shaped('soul_torch', 4, ['C', 'S', 'O'], {'C': [item('coal', 0), item('coal', 1)], 'S': item('stick'), 'O': [item('soul_sand'), item('soul_soil')]}))
pillar_block('basalt', 'Basalt')
pillar_block('polished_basalt', 'Polished Basalt')
recipe('polished_basalt', shaped('polished_basalt', 4, ['##', '##'], {'#': item('basalt')}))
for n, label in (('blackstone', 'Blackstone'), ('polished_blackstone', 'Polished Blackstone'), ('polished_blackstone_bricks', 'Polished Blackstone Bricks'),
                 ('chiseled_polished_blackstone', 'Chiseled Polished Blackstone'), ('cracked_polished_blackstone_bricks', 'Cracked Polished Blackstone Bricks'),
                 ('gilded_blackstone', 'Gilded Blackstone')):
    simple_block(n, label)
recipe('polished_blackstone', shaped('polished_blackstone', 4, ['##', '##'], {'#': item('blackstone')}))
recipe('polished_blackstone_bricks', shaped('polished_blackstone_bricks', 4, ['##', '##'], {'#': item('polished_blackstone')}))
stairs_block('blackstone_stairs', 'Blackstone Stairs', 'blocks/blackstone', 'blocks/blackstone_top')
stairs_recipe('blackstone_stairs', item('blackstone'))
stairs_block('polished_blackstone_stairs', 'Polished Blackstone Stairs', 'blocks/polished_blackstone')
stairs_recipe('polished_blackstone_stairs', item('polished_blackstone'))
stairs_block('polished_blackstone_brick_stairs', 'Polished Blackstone Brick Stairs', 'blocks/polished_blackstone_bricks')
stairs_recipe('polished_blackstone_brick_stairs', item('polished_blackstone_bricks'))
simple_block('crying_obsidian', 'Crying Obsidian')
conv('iron_chain', 'chain')  # renamed iron_chain in newer versions
pillar_states('chain', 'chain')
item_flat('chain', tex('iron_chain', 'item', 'chain_item'))
tile_name('chain', 'Chain')
recipe('chain', shaped('chain', 1, ['N', 'I', 'N'], {'N': item('iron_nugget'), 'I': item('iron_ingot')}))
conv('target')
states('target', {'power=%d' % i: {'model': 'target'} for i in range(16)})
item_block('target', 'target')
tile_name('target', 'Target')
recipe('target', shaped('target', 1, [' R ', 'RHR', ' R '], {'R': item('redstone'), 'H': item('hay_block')}))
simple_block('lodestone', 'Lodestone')
recipe('lodestone', shaped('lodestone', 1, ['SSS', 'SNS', 'SSS'], {'S': item('stonebrick', 3), 'N': item('netherite_ingot')}))
simple_block('quartz_bricks', 'Quartz Bricks')
recipe('quartz_bricks', shaped('quartz_bricks', 4, ['##', '##'], {'#': item('quartz_block', 0)}))
for n, label in (('netherite_scrap', 'Netherite Scrap'), ('netherite_ingot', 'Netherite Ingot')):
    item_flat(n, tex(n, 'item'))
    item_name(n, label)
recipe('netherite_ingot', {'type': 'crafting_shapeless', 'group': 'netherite_ingot', 'ingredients': [item('netherite_scrap')] * 4 + [item('gold_ingot')] * 4,
                           'result': {'item': 'minecraft:netherite_ingot'}})
recipe('netherite_block', shaped('netherite_block', 1, ['###', '###', '###'], {'#': item('netherite_ingot')}))
recipe('netherite_ingot_from_block', {'type': 'crafting_shapeless', 'ingredients': [item('netherite_block')], 'result': {'item': 'minecraft:netherite_ingot', 'count': 9}})
for n in ('sword', 'shovel', 'pickaxe', 'axe', 'hoe', 'helmet', 'chestplate', 'leggings', 'boots'):
    nm = 'netherite_' + n
    item_flat(nm, tex(nm, 'item'))
    item_name(nm, 'Netherite ' + title(n))
for n in ('sword', 'shovel', 'pickaxe', 'axe', 'hoe'):
    m = json.load(open(os.path.join(MC, 'models/item/diamond_%s.json' % n)))
    if m.get('parent') == 'item/handheld':
        write('models/item/netherite_%s.json' % n, {'parent': 'item/handheld', 'textures': {'layer0': 'items/netherite_' + n}})
write('textures/models/armor/netherite_layer_1.png', ZIP.read(SRC + 'textures/entity/equipment/humanoid/netherite.png'))
write('textures/models/armor/netherite_layer_2.png', ZIP.read(SRC + 'textures/entity/equipment/humanoid_leggings/netherite.png'))

# ======================================================================================
# mobs: entity textures, spawn egg names, items
# ======================================================================================
for src, dst in (('entity/zombie/drowned', 'entity/zombie/drowned'), ('entity/zombie/drowned_outer_layer', 'entity/zombie/drowned_outer_layer'),
                 ('entity/phantom/phantom', 'entity/phantom'), ('entity/phantom/phantom_eyes', 'entity/phantom_eyes'),
                 ('entity/dolphin/dolphin', 'entity/dolphin'), ('entity/fish/cod', 'entity/fish/cod'), ('entity/fish/salmon', 'entity/fish/salmon'),
                 ('entity/bee/bee', 'entity/bee/bee'), ('entity/bee/bee_angry', 'entity/bee/bee_angry'), ('entity/bee/bee_nectar', 'entity/bee/bee_nectar'),
                 ('entity/bee/bee_angry_nectar', 'entity/bee/bee_angry_nectar'), ('entity/bee/bee_stinger', 'entity/bee/bee_stinger'),
                 ('entity/piglin/piglin', 'entity/piglin/piglin'), ('entity/piglin/zombified_piglin', 'entity/piglin/zombified_piglin')):
    write('textures/%s.png' % dst, ZIP.read(SRC + 'textures/%s.png' % src))
for n, label in (('drowned', 'Drowned'), ('phantom', 'Phantom'), ('dolphin', 'Dolphin'), ('cod', 'Cod'), ('salmon', 'Salmon'), ('bee', 'Bee'), ('piglin', 'Piglin')):
    lang['entity.%s.name' % n] = label
item_flat('phantom_membrane', tex('phantom_membrane', 'item'))
item_name('phantom_membrane', 'Phantom Membrane')
for n, label in (('beehive', 'Beehive'), ('bee_nest', 'Bee Nest')):
    for full in ('', '_honey'):
        side = 'blocks/' + n + '_side'
        if n == 'beehive':
            t = {'particle': tex('beehive_side'), 'north': tex('beehive_front' + full), 'south': side, 'east': side, 'west': side,
                 'up': tex('beehive_end'), 'down': 'blocks/beehive_end'}
        else:
            t = {'particle': tex('bee_nest_side'), 'north': tex('bee_nest_front' + full), 'south': side, 'east': side, 'west': side,
                 'up': tex('bee_nest_top'), 'down': tex('bee_nest_bottom')}
        model(n + full, 'block/cube', t)
    v = {}
    for f, y in (('north', 0), ('east', 90), ('south', 180), ('west', 270)):
        for full in ('false', 'true'):
            e = {'model': n + ('_honey' if full == 'true' else '')}
            if y:
                e['y'] = y
            v['facing=%s,full=%s' % (f, full)] = e
    states(n, v)
    item_block(n, n)
    tile_name(n, label)
recipe('beehive', shaped('beehive', 1, ['PPP', 'HHH', 'PPP'], {'P': PLANKS_ANY, 'H': item('honeycomb')}))

# mobs, second batch
mob_tex = ['entity/turtle/turtle', 'entity/fish/pufferfish', 'entity/fish/tropical_a', 'entity/fish/tropical_b',
           'entity/fox/fox', 'entity/fox/fox_sleep', 'entity/fox/fox_snow', 'entity/fox/fox_snow_sleep',
           'entity/illager/pillager', 'entity/illager/ravager', 'entity/wandering_trader/wandering_trader',
           'entity/hoglin/hoglin', 'entity/hoglin/zoglin', 'entity/strider/strider', 'entity/strider/strider_cold', 'entity/cat/cat_collar']
mob_tex += ['entity/fish/tropical_%s_pattern_%d' % (s_, i) for s_ in 'ab' for i in range(1, 7)]
mob_tex += ['entity/panda/panda' + ('' if g == 'normal' else '_' + g) for g in ('normal', 'lazy', 'worried', 'playful', 'brown', 'weak', 'aggressive')]
mob_tex += ['entity/cat/cat_' + c for c in ('tabby', 'black', 'red', 'siamese', 'british_shorthair', 'calico', 'persian', 'ragdoll', 'white', 'jellie', 'all_black')]
for t in mob_tex:
    write('textures/%s.png' % t, ZIP.read(SRC + 'textures/%s.png' % t))
write('textures/entity/strider/strider_saddle.png', ZIP.read(SRC + 'textures/entity/equipment/strider_saddle/saddle.png'))
for n, label in (('turtle', 'Turtle'), ('pufferfish', 'Pufferfish'), ('tropical_fish', 'Tropical Fish'), ('fox', 'Fox'), ('panda', 'Panda'),
                 ('cat', 'Cat'), ('pillager', 'Pillager'), ('ravager', 'Ravager'), ('wandering_trader', 'Wandering Trader'),
                 ('hoglin', 'Hoglin'), ('zoglin', 'Zoglin'), ('strider', 'Strider')):
    lang['entity.%s.name' % n] = label
item_flat('scute', tex('turtle_scute', 'item', 'scute'))
item_name('scute', 'Turtle Scute')
item_flat('turtle_helmet', tex('turtle_helmet', 'item'))
item_name('turtle_helmet', 'Turtle Shell')
write('textures/models/armor/turtle_layer_1.png', ZIP.read(SRC + 'textures/entity/equipment/humanoid/turtle_scute.png'))
recipe('turtle_helmet', shaped('turtle_helmet', 1, ['SSS', 'S S'], {'S': item('scute')}))
write('models/item/warped_fungus_on_a_stick.json', {'parent': 'item/handheld_rod', 'textures': {'layer0': tex('warped_fungus_on_a_stick', 'item')}})
item_name('warped_fungus_on_a_stick', 'Warped Fungus on a Stick')
recipe('warped_fungus_on_a_stick', shaped('warped_fungus_on_a_stick', 1, ['# ', ' X'], {'#': item('fishing_rod'), 'X': item('warped_fungus')}))

# crossbows, bamboo, raids
xb = json.loads(ZIP.read(SRC + 'models/item/crossbow.json'))
write('models/item/crossbow_base.json', {'parent': 'item/generated', 'display': xb['display']})
for n in ('pulling_0', 'pulling_1', 'pulling_2', 'arrow', 'firework'):
    write('models/item/crossbow_%s.json' % n, {'parent': 'item/crossbow_base', 'textures': {'layer0': 'items/bc_crossbow_' + n}})
write('models/item/crossbow.json', {'parent': 'item/crossbow_base', 'textures': {'layer0': 'items/bc_crossbow_standby'}, 'overrides': [
    {'predicate': {'pulling': 1}, 'model': 'item/crossbow_pulling_0'},
    {'predicate': {'pulling': 1, 'pull': 0.58}, 'model': 'item/crossbow_pulling_1'},
    {'predicate': {'pulling': 1, 'pull': 1.0}, 'model': 'item/crossbow_pulling_2'},
    {'predicate': {'charged': 1}, 'model': 'item/crossbow_arrow'},
    {'predicate': {'charged': 1, 'firework': 1}, 'model': 'item/crossbow_firework'}]})
item_name('crossbow', 'Crossbow')
recipe('crossbow', shaped('crossbow', 1, ['#&#', '~$~', ' # '], {'#': item('stick'), '&': item('iron_ingot'), '~': item('string'), '$': item('tripwire_hook')}))
for n, label in (('quick_charge', 'Quick Charge'), ('multishot', 'Multishot'), ('piercing', 'Piercing')):
    lang['enchantment.' + n] = label
for n in ('bamboo1_age0', 'bamboo2_age0', 'bamboo3_age0', 'bamboo4_age0', 'bamboo1_age1', 'bamboo2_age1', 'bamboo3_age1', 'bamboo4_age1',
          'bamboo_small_leaves', 'bamboo_large_leaves', 'bamboo_sapling'):
    conv(n)
mp = json.loads(ZIP.read(SRC + 'blockstates/bamboo.json'))
def strip_model(a):
    if isinstance(a, list):
        return [strip_model(x) for x in a]
    a = dict(a)
    a['model'] = a['model'].replace('minecraft:', '').split('/', 1)[1]
    return a
write('blockstates/bamboo.json', {'multipart': [{'when': part['when'], 'apply': strip_model(part['apply'])} for part in mp['multipart']]})
states('bamboo_sapling', {'normal': {'model': 'bamboo_sapling'}})
item_flat('bamboo', tex('bamboo', 'item'))
tile_name('bamboo', 'Bamboo')
tile_name('bamboo_sapling', 'Bamboo Shoot')
recipe('stick_from_bamboo', shaped('stick', 1, ['#', '#'], {'#': item('bamboo')}, 'sticks'))
for n, label in (('bad_omen', 'Bad Omen'), ('hero_of_the_village', 'Hero of the Village')):
    write('textures/mob_effect/%s.png' % n, ZIP.read(SRC + 'textures/mob_effect/%s.png' % n))
lang['effect.badOmen'] = 'Bad Omen'
lang['effect.heroOfTheVillage'] = 'Hero of the Village'

# ======================================================================================
# generic conversion of modern blocks (1.17+): blockstates (variants and multipart),
# models, items and names straight from the template
# ======================================================================================
DROP_PROPS = ('waterlogged', 'signal_fire')


def _apply(a):
    if isinstance(a, list):
        return [_apply(x) for x in a]
    a = dict(a)
    m = a['model'].replace('minecraft:', '').split('/', 1)[1]
    conv(m)
    a['model'] = m
    return {k: v for k, v in a.items() if k in ('model', 'x', 'y', 'uvlock', 'weight')}


def _when(w):
    if 'OR' in w:
        return {'OR': [_when(x) for x in w['OR']]}
    if 'AND' in w:  # 1.12 has no AND: merge the conditions
        out = {}
        for x in w['AND']:
            out.update(_when(x))
        return out
    return {k: v for k, v in w.items() if k not in DROP_PROPS}


def auto_states(name, modern=None, keep=None, rename=None, fixed=None):
    """Converts blockstates/<modern>.json. keep: only these properties survive (others must
    match `fixed` or are dropped); fixed: {prop: value} variants must match (used to split blocks)."""
    d = json.loads(ZIP.read(SRC + 'blockstates/%s.json' % (modern or name)))
    out_name = rename or name
    if 'variants' in d:
        v = {}
        for key, val in d['variants'].items():
            props = dict(p.split('=') for p in key.split(',') if p)
            if fixed and any(props.get(k) != str(x) for k, x in fixed.items() if k in props):
                continue
            props = {k: x for k, x in props.items() if k not in DROP_PROPS and (keep is None or k in keep) and not (fixed and k in fixed)}
            k = ','.join('%s=%s' % kv for kv in sorted(props.items())) or 'normal'
            if k not in v:
                v[k] = _apply(val)
        write('blockstates/%s.json' % out_name, {'variants': v})
    else:
        parts = []
        for part in d['multipart']:
            w = part.get('when')
            if w and fixed:
                ok = True
                ws = w.get('OR', [w]) if 'OR' in w else [w]
                keep_ors = []
                for alt in ws:
                    good = all(str(alt[k]).split('|').count(str(fixed[k]).lower()) > 0 for k in alt if k in fixed)
                    if good:
                        keep_ors.append({k: x for k, x in alt.items() if k not in fixed})
                if not keep_ors:
                    continue
                w = {'OR': keep_ors} if 'OR' in part['when'] else keep_ors[0]
            e = {'apply': _apply(part['apply'])}
            if w:
                w = _when(w)
                if w and w != {'OR': [{}]}:
                    e['when'] = w
            parts.append(e)
        write('blockstates/%s.json' % out_name, {'multipart': parts})


def _first_model(node):
    if isinstance(node, dict):
        if node.get('type', '').endswith('model') and 'model' in node:
            return node['model']
        for k in ('model', 'fallback', 'on_false', 'on_true'):
            if k in node:
                r = _first_model(node[k])
                if r:
                    return r
        for v in node.values():
            r = _first_model(v)
            if r:
                return r
    if isinstance(node, list):
        for v in node:
            r = _first_model(v)
            if r:
                return r
    return None


def auto_item(name, modern=None):
    """Item model from items/<modern>.json: a block model, or a flat/handheld item model."""
    modern = modern or name
    try:
        d = json.loads(ZIP.read(SRC + 'items/%s.json' % modern))
        m = _first_model(d.get('model'))
    except KeyError:
        m = 'minecraft:item/' + modern
    m = (m or 'minecraft:item/' + modern).replace('minecraft:', '')
    kind, mn = m.split('/', 1)
    if kind == 'block':
        conv(mn)
        write('models/item/%s.json' % name, {'parent': 'block/' + mn})
        return
    im = json.loads(ZIP.read(SRC + 'models/item/%s.json' % mn))
    parent = im.get('parent', 'item/generated').replace('minecraft:', '')
    if parent.startswith('block/'):
        conv(parent.split('/', 1)[1])
        out = {'parent': parent}
    else:
        out = {'parent': parent if parent in ('item/generated', 'item/handheld', 'item/handheld_rod') else 'item/generated'}
    if 'textures' in im:
        out['textures'] = {k: tex_ref(v) for k, v in im['textures'].items()}
    if 'display' in im:
        out['display'] = im['display']
    write('models/item/%s.json' % name, out)


def nice(n):
    return ' '.join(w.capitalize() if w not in ('of', 'on', 'a', 'with') else w for w in n.split('_'))


def auto(name, label=None, item=True, keep=None, modern=None, fixed=None, rename=None):
    """Blockstate + models + item + name for a block whose 1.12 properties match the modern ones."""
    auto_states(name, modern=modern, keep=keep, fixed=fixed, rename=rename)
    if item:
        auto_item(rename or name, modern or name)
    tile_name(rename or name, label or nice(name))


def flat_item(name, label=None, modern=None):
    auto_item(name, modern)
    item_name(name, label or nice(name))


def family_recipes(base, stairs=None, slab=None, wall=None, data=None):
    b = item(base, data)
    if stairs:
        recipe(stairs, shaped(stairs, 4, ['#  ', '## ', '###'], {'#': b}))
    if slab:
        recipe(slab, shaped(slab, 6, ['###'], {'#': b}))
    if wall:
        recipe(wall, shaped(wall, 6, ['###', '###'], {'#': b}))


def shapeless(name, count, ingredients, result=None, group=None):
    r = {'type': 'crafting_shapeless', 'ingredients': ingredients, 'result': {'item': 'minecraft:' + (result or name)}}
    if count > 1:
        r['result']['count'] = count
    if group:
        r['group'] = group
    recipe(name, r)


exec(open(os.path.join(os.path.dirname(os.path.abspath(__file__)), 'backport_assets_modern.py')).read())

# ======================================================================================
# write lang, recipes and the recipe index
# ======================================================================================
for n, r in recipes.items():
    write('recipes/%s.json' % n, r)
idx_p = os.path.join(MC, 'recipes/eagler_recipe_loader/recipes.json')
idx = json.load(open(idx_p))
for n in recipes:
    idx['recipes/%s.json' % n] = {}
with open(idx_p, 'w') as f:
    json.dump(idx, f, indent=2)
    f.write('\n')

lang_p = os.path.join(MC, 'lang/en_us.lang')
text = open(lang_p, encoding='utf-8').read()
text = re.sub(r'\n# Backport begin\n.*?# Backport end\n', '\n', text, flags=re.S).rstrip('\n') + '\n'
text += '\n# Backport begin\n' + ''.join('%s=%s\n' % kv for kv in sorted(lang.items())) + '# Backport end\n'
with open(lang_p, 'w', encoding='utf-8') as f:
    f.write(text)

with open(os.path.join(MC, 'backport_assets.txt'), 'w') as f:
    f.write('\n'.join(sorted(set(written))) + '\n')
print('wrote %d files, %d lang lines, %d recipes' % (len(set(written)), len(lang), len(recipes)))
