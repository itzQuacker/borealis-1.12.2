"""Convert a modern (1.13 - 1.21+) Java texture pack into a 1.12.2 pack for Borealis.

Works for small PvP packs and for complete vanilla-style templates:
  - every 1.12 block / item texture is looked up under its modern name
    (tools/texture_renames.py), animations (.mcmeta) included
  - crossbow textures -> Borealis' crossbow models (bc_crossbow_*)
  - entity textures with the same layout (mobs, beds, shulkers, boats, signs...)
  - armour (old or new layout), end crystal, elytra, glint, fire, sky, colour maps
  - HUD sprites -> gui/icons.png and gui/widgets.png; chest, furnace, inventory
    GUIs (with potion effect icons); particles -> particles.png; explosion; paintings
  - item models from customised packs (held sizes etc.), with 1.12 texture paths
Keeps 1.12's own water (modern water is grey until tinted) and chests (new layout).

usage: python3 tools/convert_pack.py <pack.zip> <1.12 resources dir> <out.zip> [description]
"""
import io
import json
import os
import re
import sys
import zipfile

from PIL import Image

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import texture_renames as tr  # noqa: E402

src_zip, base_dir, out_zip = sys.argv[1:4]
desc = sys.argv[4] if len(sys.argv) > 4 else None
BASE = base_dir.rstrip('/') + '/assets/minecraft/'
SRC = 'assets/minecraft/'

zin = zipfile.ZipFile(src_zip)
names = set(n for n in zin.namelist() if not n.endswith('/') and '.DS_Store' not in n and 'desktop.ini' not in n)
out = {}
log = {}


def count(k, n=1):
    log[k] = log.get(k, 0) + n


def put(rel, data):
    if rel.endswith('.png'):
        data = as_rgba_png(data)
    out['assets/minecraft/' + rel] = data


def as_rgba_png(data):
    """Modern packs store most images as palette PNGs; 1.12's own textures (and what
    Eaglercraft is tested with) are plain 8-bit RGBA, so save them that way."""
    im = Image.open(io.BytesIO(data))
    if im.mode == 'RGBA' and im.info.get('transparency') is None:
        return data
    buf = io.BytesIO()
    im.convert('RGBA').save(buf, 'PNG', optimize=True)
    return buf.getvalue()


def has(rel):
    return SRC + rel in names


def read(rel):
    return zin.read(SRC + rel)


def img(rel):
    return Image.open(io.BytesIO(read(rel))).convert('RGBA')


def png(im):
    b = io.BytesIO()
    im.save(b, 'PNG')
    return b.getvalue()


def base_exists(rel):
    return os.path.isfile(BASE + rel)


def base_img(rel):
    return Image.open(BASE + rel).convert('RGBA')


def copy_tex(src_rel, dst_rel):
    """Copy a texture (and its animation file) if the pack has it."""
    if not has(src_rel):
        return False
    put(dst_rel, read(src_rel))
    if has(src_rel + '.mcmeta'):
        put(dst_rel + '.mcmeta', read(src_rel + '.mcmeta'))
    return True


# ---- blocks and items: every 1.12 texture, under its modern name -------------------------
old_blocks = sorted(f[:-4] for f in os.listdir(BASE + 'textures/blocks') if f.endswith('.png'))
old_items = sorted(f[:-4] for f in os.listdir(BASE + 'textures/items') if f.endswith('.png'))
new_blocks = [n.split('/')[-1][:-4] for n in names if n.startswith(SRC + 'textures/block/') and n.endswith('.png')]
new_items = [n.split('/')[-1][:-4] for n in names if n.startswith(SRC + 'textures/item/') and n.endswith('.png')]
bmap, imap = tr.build(new_blocks, new_items, old_blocks, old_items)
# Modern water textures are grey: the modern game tints them with the biome's water
# colour, which is #3F76E4 almost everywhere. 1.12 expects ready-coloured water, so the
# tint is baked in here (1.12's own swamp tint still applies on top).
MODERN_WATER = (0x3F, 0x76, 0xE4)
WATER = {'water_still', 'water_flow', 'water_overlay', 'cauldron_water'}


def copy_water(src_rel, dst_rel):
    if not has(src_rel):
        return False
    im = Image.open(io.BytesIO(read(src_rel))).convert('RGBA')
    r, g, b, a = im.split()
    r, g, b = (ch.point(lambda v, m=m: v * m // 255) for ch, m in zip((r, g, b), MODERN_WATER))
    buf = io.BytesIO()
    Image.merge('RGBA', (r, g, b, a)).save(buf, 'PNG')
    put(dst_rel, buf.getvalue())
    if has(src_rel + '.mcmeta'):
        put(dst_rel + '.mcmeta', read(src_rel + '.mcmeta'))
    return True


for old, new in bmap.items():
    copy = copy_water if old in WATER else copy_tex
    if copy('textures/block/%s.png' % new, 'textures/blocks/%s.png' % old):
        count('blocks')
for old, new in imap.items():
    src = 'textures/block/%s.png' % new[6:] if new.startswith('block:') else 'textures/item/%s.png' % new
    if copy_tex(src, 'textures/items/%s.png' % old):
        count('items')
# empty armour slot icons live in the GUI sprites now
for part in ('helmet', 'chestplate', 'leggings', 'boots', 'shield'):
    if copy_tex('textures/gui/sprites/container/slot/%s.png' % part, 'textures/items/empty_armor_slot_%s.png' % part):
        count('items')

# ---- entities -----------------------------------------------------------------------------
ENTITY = {
    'entity/steve.png': 'entity/player/wide/steve.png', 'entity/alex.png': 'entity/player/slim/alex.png',
    'entity/sign.png': 'entity/signs/oak.png', 'entity/endercrystal/endercrystal.png': 'entity/end_crystal/end_crystal.png',
    'entity/iron_golem.png': 'entity/iron_golem/iron_golem.png', 'entity/snowman.png': 'entity/snow_golem.png',
    'entity/elytra.png': 'entity/equipment/wings/elytra.png', 'entity/arrow.png': 'entity/projectiles/arrow.png',
    'entity/tipped_arrow.png': 'entity/projectiles/tipped_arrow.png', 'entity/spectral_arrow.png': 'entity/projectiles/spectral_arrow.png',
    'entity/chicken.png': 'entity/chicken/temperate_chicken.png', 'entity/cow/cow.png': 'entity/cow/temperate_cow.png',
    'entity/pig/pig.png': 'entity/pig/temperate_pig.png', 'entity/boat/boat_darkoak.png': 'entity/boat/dark_oak.png',
}
for w in ('oak', 'spruce', 'birch', 'jungle', 'acacia'):
    ENTITY['entity/boat/boat_%s.png' % w] = 'entity/boat/%s.png' % w
SKIP_ENTITY = ('entity/chest/', 'entity/villager/', 'entity/zombie_villager/', 'entity/banner/', 'entity/shield/', 'entity/horse/')
for root, _, files in os.walk(BASE + 'textures/entity'):
    for f in files:
        if not f.endswith('.png'):
            continue
        rel = os.path.relpath(os.path.join(root, f), BASE + 'textures').replace(os.sep, '/')
        if rel.startswith(SKIP_ENTITY):
            continue
        cands = [ENTITY.get(rel), rel, rel.replace('silver', 'light_gray')]
        if rel.startswith('entity/llama/llama_'):
            cands.append('entity/llama/' + rel.split('llama_', 2)[-1])
        for c in cands:
            if c and has('textures/' + c):
                src = img('textures/' + c)
                old = base_img('textures/' + rel)
                # only when the layout matches (same shape, maybe higher resolution)
                if src.size[0] * old.size[1] == src.size[1] * old.size[0] and src.size[0] % old.size[0] == 0:
                    put('textures/' + rel, read('textures/' + c))
                    count('entities')
                break

# ---- armour (old or new layout) ---------------------------------------------------------------
for f in os.listdir(BASE + 'textures/models/armor'):
    if copy_tex('textures/models/armor/' + f, 'textures/models/armor/' + f):
        count('armor')
for kind, layer in (('humanoid', 1), ('humanoid_leggings', 2)):
    for mat in ('diamond', 'gold', 'iron', 'leather', 'chainmail', 'netherite'):
        for overlay in ('', '_overlay'):
            dst = 'textures/models/armor/%s_layer_%d%s.png' % (mat, layer, overlay)
            if 'assets/minecraft/' + dst not in out and copy_tex('textures/entity/equipment/%s/%s%s.png' % (kind, mat, overlay), dst):
                count('armor')

# ---- small things at the same path, or renamed ---------------------------------------------------
SIMPLE = {
    'textures/misc/enchanted_item_glint.png': 'textures/misc/enchanted_glint_item.png',
    'textures/environment/sun.png': None, 'textures/environment/moon_phases.png': None, 'textures/environment/clouds.png': None,
    'textures/environment/rain.png': None, 'textures/environment/snow.png': None, 'textures/environment/end_sky.png': None,
    'textures/colormap/grass.png': None, 'textures/colormap/foliage.png': None, 'textures/misc/pumpkinblur.png': None,
    'textures/misc/underwater.png': None, 'textures/misc/vignette.png': None, 'textures/misc/shadow.png': None,
    'textures/font/ascii.png': None, 'textures/map/map_background.png': None,
}
for dst, src in SIMPLE.items():
    if copy_tex(src or dst, dst):
        count('misc')
for n in names:  # extra fonts some packs ship
    if n.startswith(SRC + 'textures/font/unicode_page_'):
        put(n[len(SRC):], zin.read(n))

# ---- item models from customised packs (skipped for complete vanilla templates) -----------------
item_models = [n for n in names if n.startswith(SRC + 'models/item/') and n.endswith('.json')]
MODEL_NAME = {'melon_slice': 'melon', 'glistering_melon_slice': 'speckled_melon', 'firework_rocket': 'fireworks',
              'totem_of_undying': 'totem', 'potion': 'bottle_drinkable', 'splash_potion': 'bottle_splash', 'cobweb': 'web',
              'tropical_fish': 'clownfish'}
inv_item = {v: k for k, v in imap.items() if not v.startswith('block:')}
inv_block = {v: k for k, v in bmap.items()}


def tex_ref(ref):
    r = ref.replace('minecraft:', '')
    if r.startswith('item/'):
        n = inv_item.get(r[5:], r[5:])
        return 'items/' + n if ('assets/minecraft/textures/items/%s.png' % n in out or base_exists('textures/items/%s.png' % n)) else None
    if r.startswith('block/'):
        n = inv_block.get(r[6:], r[6:])
        return 'blocks/' + n if ('assets/minecraft/textures/blocks/%s.png' % n in out or base_exists('textures/blocks/%s.png' % n)) else None
    return r


if len(item_models) < 600:
    for n in item_models:
        base = n[len(SRC + 'models/item/'):-5]
        target = MODEL_NAME.get(base, base)
        is_util = base.endswith('_util')
        if not is_util and not base_exists('models/item/%s.json' % target):
            continue
        try:
            m = json.loads(zin.read(n).decode('utf-8'))
        except ValueError:
            continue
        m.pop('gui_light', None)
        tex = m.get('textures', {})
        if any(tex_ref(v) is None for v in tex.values()):
            continue
        for k in list(tex):
            tex[k] = tex_ref(tex[k])
        if 'parent' in m:
            p = m['parent'].replace('minecraft:', '')
            if p.startswith('item/'):
                p = 'item/' + MODEL_NAME.get(p[5:], p[5:])
            m['parent'] = p
        put('models/item/%s.json' % target, json.dumps(m, indent=2).encode('utf-8'))
        count('models')
    if 'assets/minecraft/models/item/bow.json' in out:  # keep the crossbow overrides
        bow = json.loads(out['assets/minecraft/models/item/bow.json'])
        ours = json.load(open(BASE + 'models/item/bow.json'))
        bow['overrides'] = [o for o in bow.get('overrides', []) if 'bc_crossbow' not in o['predicate']] + \
            [o for o in ours['overrides'] if 'bc_crossbow' in o['predicate']]
        put('models/item/bow.json', json.dumps(bow, indent=2).encode('utf-8'))
    # a pack's own sword / tool / armour models keep Borealis' netherite and mace overrides
    for k in list(out):
        if not k.startswith('assets/minecraft/models/item/'):
            continue
        name = k[len('assets/minecraft/models/item/'):-5]
        theirs = json.loads(out[k])
        if not os.path.exists(BASE + 'models/item/%s.json' % name):
            continue
        ours = [o for o in json.load(open(BASE + 'models/item/%s.json' % name)).get('overrides', [])
                if 'bc_netherite' in o['predicate'] or 'bc_mace' in o['predicate']]
        if not ours:
            continue
        rest = [o for o in theirs.get('overrides', []) if 'bc_netherite' not in o['predicate'] and 'bc_mace' not in o['predicate']]
        net = [o for o in ours if 'bc_netherite' in o['predicate']]
        mace = [o for o in ours if 'bc_mace' in o['predicate']]
        theirs['overrides'] = net + rest + mace  # last listed wins in 1.12: mace, then theirs, then netherite
        put('models/item/%s.json' % name, json.dumps(theirs, indent=2).encode('utf-8'))


# ---- modern blocks and items as stand-ins ------------------------------------------------------
# Items added after 1.12 reach a 1.12 client as some old item, usually named after the real
# one ("Deepslate Bricks") or keeping its id. Their modern models and textures go under
# bc_modern/ so they never clash with 1.12's, and bc_modern_items.txt lists them (id, name)
# for Borealis to swap the model in when it sees such a stand-in.
def modern_items():
    if not any(n.startswith(SRC + 'items/') for n in names):
        return
    root = os.path.dirname(os.path.dirname(os.path.dirname(BASE.rstrip('/'))))
    old_ids = set()
    for java, pat in (('src/game/java/net/minecraft/block/Block.java', r'registerBlock\(\d+, "([a-z_]+)"'),
                      ('src/game/java/net/minecraft/item/Item.java', r'registerItem\(\d+, "([a-z_]+)"')):
        path = os.path.join(root, java)
        if os.path.exists(path):
            old_ids.update(re.findall(pat, open(path, encoding='utf-8').read()))
    special = {'mace', 'crossbow'} | {'netherite_' + t for t in ('sword', 'pickaxe', 'axe', 'shovel', 'hoe',
                                                                   'helmet', 'chestplate', 'leggings', 'boots')}
    # generic 1.12 templates that mean the same thing in modern packs
    same = {'block/block', 'block/cube', 'block/cube_all', 'block/cube_column', 'block/cube_bottom_top',
            'block/cube_top', 'block/orientable', 'block/cross', 'block/tinted_cross', 'item/generated',
            'item/handheld', 'item/handheld_rod', 'builtin/generated', 'builtin/entity'}
    lang = {}
    if has('lang/en_us.json'):
        lang = json.loads(read('lang/en_us.json').decode('utf-8'))
    done_models, done_tex = set(), set()

    def ref(r):
        return r.split(':', 1)[1] if ':' in r else r

    def tex(r):
        if r.startswith('#'):
            return r
        r = ref(r)
        if r not in done_tex and has('textures/%s.png' % r):
            done_tex.add(r)
            data = read('textures/%s.png' % r)
            if not has('textures/%s.png.mcmeta' % r):
                im = Image.open(io.BytesIO(data)).convert('RGBA')
                if im.width != im.height:  # 1.12 refuses non-square images that aren't animations
                    sq = Image.new('RGBA', (max(im.size),) * 2, (0, 0, 0, 0))
                    sq.paste(im, (0, 0))
                    buf = io.BytesIO()
                    sq.save(buf, 'PNG')
                    data = buf.getvalue()
            put('textures/bc_modern/%s.png' % r, data)
            if has('textures/%s.png.mcmeta' % r):
                put('textures/bc_modern/%s.png.mcmeta' % r, read('textures/%s.png.mcmeta' % r))
        return 'bc_modern/' + r

    def model(r):
        """Copies a model (and its parents) under bc_modern/; returns the 1.12 parent path."""
        r = ref(r)
        if r in same and os.path.exists(BASE + 'models/%s.json' % r):
            return r
        if r.startswith('builtin/'):
            return r
        if r in done_models:
            return 'bc_modern/' + r
        if not has('models/%s.json' % r):
            return None
        done_models.add(r)
        m = json.loads(read('models/%s.json' % r).decode('utf-8'))
        for k in ('gui_light', 'render_type', 'texture_size'):
            m.pop(k, None)
        if 'parent' in m:
            p = model(m['parent'])
            if p is None:
                return None
            m['parent'] = p
        if 'textures' in m:
            m['textures'] = {k: tex(v) for k, v in m['textures'].items() if isinstance(v, str)}
        for e in m.get('elements', []):
            rot = e.get('rotation')
            if rot:  # 1.12 only allows these angles
                rot['angle'] = min((-45, -22.5, 0, 22.5, 45), key=lambda a: abs(a - rot.get('angle', 0)))
            for f in e.get('faces', {}).values():
                if 'texture' in f:
                    f['texture'] = tex(f['texture']) if not f['texture'].startswith('#') else f['texture']
        put('models/bc_modern/%s.json' % r, json.dumps(m).encode('utf-8'))
        return 'bc_modern/' + r

    def gui_and_hand(node):
        """(inventory model, held model or None) of an item definition."""
        if isinstance(node, dict) and node.get('type', '').endswith('select') and \
                node.get('property', '').endswith('display_context'):
            gui = None
            for c in node.get('cases', []):
                when = c.get('when')
                when = when if isinstance(when, list) else [when]
                if 'gui' in when:
                    gui = first_model(c.get('model'))
            hand = first_model(node.get('fallback'))
            if gui:
                return gui, (hand if hand != gui else None)
        return first_model(node), None

    def first_model(node):
        if isinstance(node, dict):
            if node.get('type') in ('minecraft:model', 'model') and 'model' in node:
                return node['model']
            if node.get('type') in ('minecraft:special', 'special'):
                return None
            for k in ('fallback', 'on_false', 'on_true', 'cases', 'entries', 'models', 'model'):
                v = node.get(k)
                r = first_model(v)
                if r:
                    return r
        elif isinstance(node, list):
            for v in node:
                r = first_model(v)
                if r:
                    return r
        return None

    listed = []
    for n in sorted(names):
        if not (n.startswith(SRC + 'items/') and n.endswith('.json')):
            continue
        iid = n[len(SRC + 'items/'):-5]
        if iid in old_ids or iid in special:
            continue
        try:
            d = json.loads(zin.read(n).decode('utf-8'))
        except ValueError:
            continue
        mr, hr = gui_and_hand(d.get('model'))
        if not mr:
            continue
        p = model(mr)
        if p is None:
            continue
        put('models/item/bc_modern/%s.json' % iid, json.dumps({'parent': p}).encode('utf-8'))
        held = ''
        hp = model(hr) if hr else None
        if hp:
            put('models/item/bc_modern/%s__hand.json' % iid, json.dumps({'parent': hp}).encode('utf-8'))
            held = 'h'
        name = lang.get('block.minecraft.' + iid) or lang.get('item.minecraft.' + iid) or ''
        # the modern tint for layer 0 (leaves, grass...), so 1.12's tint of the stand-in isn't used
        tint = ''
        tints = (d.get('model') or {}).get('tints') or []
        if tints:
            t0 = tints[0]
            if t0.get('type', '').endswith('constant'):
                tint = '%06X' % (t0.get('value', -1) & 0xFFFFFF)
            elif t0.get('type', '').endswith('grass'):
                tint = '91BD59'
        listed.append('%s\t%s\t%s\t%s' % (iid, name, tint, held))
    # items drawn by special code in modern Minecraft: simple 3D models from their real textures
    for iid, elements, texmap in special_models():
        if iid in old_ids or not all(has('textures/%s.png' % t) for t in texmap.values()):
            continue
        m = {'parent': 'block/block', 'textures': {k: tex(v) for k, v in texmap.items()}, 'elements': elements}
        m['textures']['particle'] = m['textures'][next(iter(texmap))]
        put('models/item/bc_modern/%s.json' % iid, json.dumps(m).encode('utf-8'))
        name = lang.get('block.minecraft.' + iid) or lang.get('item.minecraft.' + iid) or ''
        listed.append('%s\t%s\t\t' % (iid, name))
    if listed:
        out['assets/minecraft/bc_modern_items.txt'] = ('\n'.join(listed) + '\n').encode('utf-8')
        count('modern items', len(listed))


def special_models():
    """Chest, pot, conduit and piglin head shapes, textured like the entities they are."""
    def box(frm, to, u, v, w, h, d, tw, th, t, sides):
        """A cuboid with entity-style UVs (box at u,v sized w,h,d on a tw x th texture).
        sides maps world faces to the box's regions; entity models are upside down, so
        side regions are flipped vertically."""
        su, sv = 16.0 / tw, 16.0 / th
        reg = {'up_m': (u + d, v, u + d + w, v + d), 'down_m': (u + d + w, v, u + d + 2 * w, v + d),
               's1': (u, v + d, u + d, v + d + h), 's2': (u + d, v + d, u + d + w, v + d + h),
               's3': (u + d + w, v + d, u + 2 * d + w, v + d + h), 's4': (u + 2 * d + w, v + d, u + 2 * d + 2 * w, v + d + h)}
        faces = {}
        for face, (r, flip) in sides.items():
            x1, y1, x2, y2 = reg[r]
            uv = [x1 * su, y2 * sv, x2 * su, y1 * sv] if flip else [x1 * su, y1 * sv, x2 * su, y2 * sv]
            faces[face] = {'uv': [round(c, 4) for c in uv], 'texture': '#' + t}
        return {'from': frm, 'to': to, 'faces': faces}

    # world face -> (box region, upside down?) for models drawn flipped like chests
    flipped = {'up': ('down_m', False), 'down': ('up_m', False), 'north': ('s2', True), 'south': ('s4', True),
               'west': ('s1', True), 'east': ('s3', True)}
    upright = {'up': ('up_m', False), 'down': ('down_m', False), 'north': ('s2', False), 'south': ('s4', False),
               'west': ('s1', False), 'east': ('s3', False)}
    out = []
    for tex_name, ids in (('copper', ('copper_chest', 'waxed_copper_chest')),
                          ('copper_exposed', ('exposed_copper_chest', 'waxed_exposed_copper_chest')),
                          ('copper_weathered', ('weathered_copper_chest', 'waxed_weathered_copper_chest')),
                          ('copper_oxidized', ('oxidized_copper_chest', 'waxed_oxidized_copper_chest'))):
        el = [box([1, 0, 1], [15, 10, 15], 0, 19, 14, 10, 14, 64, 64, 'c', flipped),
              box([1, 9, 1], [15, 14, 15], 0, 0, 14, 5, 14, 64, 64, 'c', flipped),
              box([7, 7, 0], [9, 11, 1], 0, 0, 2, 4, 1, 64, 64, 'c', flipped)]
        for iid in ids:
            out.append((iid, el, {'c': 'entity/chest/' + tex_name}))
    pot = [{'from': [1, 0, 1], 'to': [15, 13, 15], 'faces': dict(
        [(f, {'uv': [0, 0, 16, 13], 'texture': '#side'}) for f in ('north', 'south', 'east', 'west')] +
        [('up', {'uv': [0, 6.5, 7, 13.5], 'texture': '#base'}), ('down', {'uv': [7, 6.5, 14, 13.5], 'texture': '#base'})])},
        {'from': [5, 13, 5], 'to': [11, 16, 11], 'faces': dict(
            [(f, {'uv': [0, 0, 4, 1.5], 'texture': '#base'}) for f in ('north', 'south', 'east', 'west')] +
            [('up', {'uv': [0, 6.5, 7, 13.5], 'texture': '#base'})])}]
    out.append(('decorated_pot', pot, {'side': 'entity/decorated_pot/decorated_pot_side',
                                       'base': 'entity/decorated_pot/decorated_pot_base'}))
    out.append(('conduit', [box([5, 5, 5], [11, 11, 11], 0, 0, 6, 6, 6, 32, 32, 'b', upright)],  # padded square
                {'b': 'entity/conduit/base'}))
    out.append(('piglin_head', [box([3, 0, 4], [13, 8, 12], 0, 0, 10, 8, 8, 64, 64, 'p', upright)],
                {'p': 'entity/piglin/piglin'}))
    return out


modern_items()


# ---- stitching sprites into 1.12 atlases ----------------------------------------------------------
def stitch(base_rel, placements, start=None):
    """placements: (sprite rel path under textures/, x, y, w, h) in 1.12 pixels of the base image."""
    scale = 1
    for name, x, y, w, h in placements:
        if has('textures/' + name):
            scale = max(1, round(img('textures/' + name).size[0] / w))
            break
    base = start if start is not None else base_img(base_rel)
    bw = base.size[0] // 256 if base.size[0] >= 256 else 1
    atlas = base.resize((base.size[0] * scale // bw, base.size[1] * scale // bw), Image.NEAREST)
    used = 0
    for name, x, y, w, h in placements:
        if not has('textures/' + name):
            continue
        s = img('textures/' + name)
        sw, sh = w * scale, h * scale
        if s.size != (sw, sh):
            s = s.resize((sw, sh), Image.NEAREST)
        atlas.paste(Image.new('RGBA', (sw, sh), (0, 0, 0, 0)), (x * scale, y * scale))
        atlas.paste(s, (x * scale, y * scale))
        used += 1
    if used:
        put(base_rel, png(atlas))
    return used


S = 'gui/sprites/'
icons = [(S + 'hud/crosshair.png', 0, 0, 15, 15),
         (S + 'hud/heart/container.png', 16, 0, 9, 9), (S + 'hud/heart/container_blinking.png', 25, 0, 9, 9),
         (S + 'hud/heart/full.png', 52, 0, 9, 9), (S + 'hud/heart/half.png', 61, 0, 9, 9),
         (S + 'hud/heart/full_blinking.png', 70, 0, 9, 9), (S + 'hud/heart/half_blinking.png', 79, 0, 9, 9),
         (S + 'hud/heart/poisoned_full.png', 88, 0, 9, 9), (S + 'hud/heart/poisoned_half.png', 97, 0, 9, 9),
         (S + 'hud/heart/poisoned_full_blinking.png', 106, 0, 9, 9), (S + 'hud/heart/poisoned_half_blinking.png', 115, 0, 9, 9),
         (S + 'hud/heart/withered_full.png', 124, 0, 9, 9), (S + 'hud/heart/withered_half.png', 133, 0, 9, 9),
         (S + 'hud/heart/withered_full_blinking.png', 142, 0, 9, 9), (S + 'hud/heart/withered_half_blinking.png', 151, 0, 9, 9),
         (S + 'hud/heart/absorbing_full.png', 160, 0, 9, 9), (S + 'hud/heart/absorbing_half.png', 169, 0, 9, 9),
         (S + 'hud/heart/container_hardcore.png', 16, 45, 9, 9), (S + 'hud/heart/container_hardcore_blinking.png', 25, 45, 9, 9),
         (S + 'hud/heart/hardcore_full.png', 52, 45, 9, 9), (S + 'hud/heart/hardcore_half.png', 61, 45, 9, 9),
         (S + 'hud/heart/hardcore_full_blinking.png', 70, 45, 9, 9), (S + 'hud/heart/hardcore_half_blinking.png', 79, 45, 9, 9),
         (S + 'hud/heart/absorbing_hardcore_full.png', 160, 45, 9, 9), (S + 'hud/heart/absorbing_hardcore_half.png', 169, 45, 9, 9),
         (S + 'hud/armor_empty.png', 16, 9, 9, 9), (S + 'hud/armor_half.png', 25, 9, 9, 9), (S + 'hud/armor_full.png', 34, 9, 9, 9),
         (S + 'hud/heart/vehicle_container.png', 52, 9, 9, 9), (S + 'hud/heart/vehicle_full.png', 88, 9, 9, 9),
         (S + 'hud/heart/vehicle_half.png', 97, 9, 9, 9), (S + 'hud/air.png', 16, 18, 9, 9), (S + 'hud/air_bursting.png', 25, 18, 9, 9),
         (S + 'hud/food_empty.png', 16, 27, 9, 9), (S + 'hud/food_full.png', 52, 27, 9, 9), (S + 'hud/food_half.png', 61, 27, 9, 9),
         (S + 'hud/food_full_hunger.png', 88, 27, 9, 9), (S + 'hud/food_half_hunger.png', 97, 27, 9, 9),
         (S + 'hud/food_empty_hunger.png', 133, 27, 9, 9),
         (S + 'hud/experience_bar_background.png', 0, 64, 182, 5), (S + 'hud/experience_bar_progress.png', 0, 69, 182, 5),
         (S + 'hud/jump_bar_background.png', 0, 84, 182, 5), (S + 'hud/jump_bar_progress.png', 0, 89, 182, 5),
         (S + 'hud/hotbar_attack_indicator_background.png', 0, 94, 18, 18),
         (S + 'hud/hotbar_attack_indicator_progress.png', 18, 94, 18, 18),
         (S + 'hud/crosshair_attack_indicator_background.png', 36, 94, 16, 4),
         (S + 'hud/crosshair_attack_indicator_progress.png', 52, 94, 16, 4),
         (S + 'hud/crosshair_attack_indicator_full.png', 68, 94, 16, 16)]
widgets = [(S + 'hud/hotbar.png', 0, 0, 182, 22), (S + 'hud/hotbar_selection.png', 0, 22, 24, 23),
           (S + 'hud/hotbar_offhand_left.png', 24, 22, 29, 24), (S + 'hud/hotbar_offhand_right.png', 53, 22, 29, 24),
           (S + 'widget/button_disabled.png', 0, 46, 200, 20), (S + 'widget/button.png', 0, 66, 200, 20),
           (S + 'widget/button_highlighted.png', 0, 86, 200, 20)]
count('hud icons', stitch('textures/gui/icons.png', icons))
count('hud widgets', stitch('textures/gui/widgets.png', widgets))

# containers with the same layout as 1.12
for c in ('generic_54', 'dispenser', 'hopper', 'shulker_box', 'crafting_table'):
    rel = 'textures/gui/container/%s.png' % c
    if has(rel) and base_exists(rel) and img(rel).size[0] % 256 == 0:
        put(rel, read(rel))
        count('gui')
if has('textures/gui/container/furnace.png'):  # flame and arrow are separate sprites now
    count('gui', stitch('textures/gui/container/furnace.png',
                        [(S + 'container/furnace/lit_progress.png', 176, 0, 14, 14),
                         (S + 'container/furnace/burn_progress.png', 176, 14, 24, 16)], img('textures/gui/container/furnace.png')) and 1)
if has('textures/gui/container/inventory.png'):  # potion effect icons go back into the inventory image
    # (column, row) of each effect icon in 1.12 (Potion.setIconIndex)
    EFFECTS = {'speed': (0, 0), 'slowness': (1, 0), 'haste': (2, 0), 'mining_fatigue': (3, 0), 'strength': (4, 0),
               'weakness': (5, 0), 'poison': (6, 0), 'regeneration': (7, 0), 'invisibility': (0, 1), 'hunger': (1, 1),
               'jump_boost': (2, 1), 'nausea': (3, 1), 'night_vision': (4, 1), 'blindness': (5, 1), 'resistance': (6, 1),
               'fire_resistance': (7, 1), 'water_breathing': (0, 2), 'wither': (1, 2), 'absorption': (2, 2),
               'levitation': (3, 2), 'glowing': (4, 2), 'luck': (5, 2), 'unluck': (6, 2), 'health_boost': (7, 2)}
    placements = [('mob_effect/%s.png' % e, c * 18, 198 + r * 18, 18, 18) for e, (c, r) in EFFECTS.items()]
    placements.insert(0, (S + 'container/inventory/effect_background_large.png', 0, 166, 120, 32))
    # start from 1.12's image (effect boxes, recipe book button) with the modern panel on top
    inv = img('textures/gui/container/inventory.png')
    k = max(1, inv.size[0] // 256)
    start = base_img('textures/gui/container/inventory.png').resize((256 * k, 256 * k), Image.NEAREST)
    start.paste(inv.crop((0, 0, 176 * k, 166 * k)), (0, 0))
    count('gui', stitch('textures/gui/container/inventory.png', placements, start) and 1)

# particles: one 128x128 sheet in 1.12, separate files now
P = {'critical_hit': [65], 'enchanted_hit': [66], 'bubble': [32], 'flame': [48], 'lava': [49], 'note': [64],
     'heart': [80], 'angry': [81], 'glint': [82]}
for i in range(8):
    P['generic_%d' % i] = [i]
    P['effect_%d' % i] = [128 + i]
    P['glitter_%d' % i] = [160 + i]
for i in range(4):
    P['splash_%d' % i] = [19 + i]
for i, ch in enumerate('abcdefghijklmnopqrstuvwxyz'):
    P['sga_' + ch] = [224 + i]
pl = []
for name, idxs in P.items():
    for idx in idxs:
        pl.append(('particle/%s.png' % name, (idx % 16) * 8, (idx // 16) * 8, 8, 8))
count('particles', stitch('textures/particle/particles.png', pl, base_img('textures/particle/particles.png')))
expl = [('particle/explosion_%d.png' % i, (i % 4) * 32, (i // 4) * 32, 32, 32) for i in range(16)]
if base_exists('textures/entity/explosion.png'):
    count('explosion', stitch('textures/entity/explosion.png', expl, base_img('textures/entity/explosion.png')))

# paintings: one atlas in 1.12
ART = {'kebab': (0, 0, 16, 16), 'aztec': (16, 0, 16, 16), 'alban': (32, 0, 16, 16), 'aztec2': (48, 0, 16, 16),
       'bomb': (64, 0, 16, 16), 'plant': (80, 0, 16, 16), 'wasteland': (96, 0, 16, 16), 'pool': (0, 32, 32, 16),
       'courbet': (32, 32, 32, 16), 'sea': (64, 32, 32, 16), 'sunset': (96, 32, 32, 16), 'creebet': (128, 32, 32, 16),
       'wanderer': (0, 64, 16, 32), 'graham': (16, 64, 16, 32), 'match': (0, 128, 32, 32), 'bust': (32, 128, 32, 32),
       'stage': (64, 128, 32, 32), 'void': (96, 128, 32, 32), 'skull_and_roses': (128, 128, 32, 32), 'wither': (160, 128, 32, 32),
       'fighters': (0, 96, 64, 32), 'pointer': (0, 192, 64, 64), 'pigscene': (64, 192, 64, 64), 'burning_skull': (128, 192, 64, 64),
       'skeleton': (192, 64, 64, 48), 'donkey_kong': (192, 112, 64, 48), 'back': (192, 0, 16, 16)}
prel = 'textures/painting/paintings_kristoffer_zetterstrand.png'
if base_exists(prel):
    count('paintings', stitch(prel, [('painting/%s.png' % k, x, y, w, h) for k, (x, y, w, h) in ART.items()], base_img(prel)))

# ---- pack info -----------------------------------------------------------------------------------
meta = {"pack": {"pack_format": 3, "description": desc or "Converted for 1.12.2 / Borealis"}}
out['pack.mcmeta'] = json.dumps(meta, indent=2).encode('utf-8')
if 'pack.png' in names:
    out['pack.png'] = zin.read('pack.png')
with zipfile.ZipFile(out_zip, 'w', zipfile.ZIP_DEFLATED) as z:
    for k in sorted(out):
        z.writestr(k, out[k])
print(json.dumps(log))
print('wrote', out_zip, len(out), 'files')
