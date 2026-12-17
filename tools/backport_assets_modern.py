# Content for 1.17+ (run from backport_assets.py, which defines auto(), flat_item(), recipe helpers...)

def states_same(name, keys, modern=None):
    """A block whose modern blockstate has one model for every state (writes each 1.12 variant key)."""
    d = json.loads(ZIP.read(SRC + 'blockstates/%s.json' % (modern or name)))
    val = list(d['variants'].values())[0]
    write('blockstates/%s.json' % name, {'variants': {k: _apply(val) for k in keys}})


# ---------------------------------------------------------------- 1.17: deepslate & stone
LABELS = {'copper_block': 'Block of Copper', 'waxed_copper_block': 'Waxed Block of Copper', 'raw_iron_block': 'Block of Raw Iron',
          'raw_copper_block': 'Block of Raw Copper', 'raw_gold_block': 'Block of Raw Gold', 'amethyst_block': 'Block of Amethyst',
          'glow_lichen': 'Glow Lichen', 'moss_block': 'Moss Block'}
for n in ('deepslate', 'cobbled_deepslate', 'polished_deepslate', 'deepslate_bricks', 'cracked_deepslate_bricks', 'deepslate_tiles',
          'cracked_deepslate_tiles', 'chiseled_deepslate', 'infested_deepslate', 'tuff', 'calcite', 'smooth_basalt', 'dripstone_block',
          'pointed_dripstone', 'raw_iron_block', 'raw_copper_block', 'raw_gold_block', 'copper_ore', 'amethyst_block', 'budding_amethyst',
          'small_amethyst_bud', 'medium_amethyst_bud', 'large_amethyst_bud', 'amethyst_cluster', 'tinted_glass', 'lightning_rod',
          'moss_block', 'moss_carpet', 'azalea', 'flowering_azalea', 'azalea_leaves', 'flowering_azalea_leaves', 'rooted_dirt',
          'hanging_roots', 'spore_blossom', 'big_dripleaf', 'small_dripleaf', 'sculk_sensor'):
    auto(n, LABELS.get(n))
# light: invisible (no shape), a barrier-like model only for its particle; infested deepslate looks like deepslate
item_flat('light', tex('light_15', 'item', 'light'))
write('models/block/light.json', {'textures': {'particle': 'items/light'}})
write('blockstates/light.json', {'variants': {'level=%d' % i: {'model': 'light'} for i in range(16)}})
tile_name('light', 'Light')
write('blockstates/infested_deepslate.json', {'variants': {'normal': {'model': 'deepslate'}}})
write('models/item/infested_deepslate.json', {'parent': 'block/deepslate'})
for pre in ('cobbled_deepslate', 'polished_deepslate', 'deepslate_brick', 'deepslate_tile'):
    for kind in ('stairs', 'slab', 'wall'):
        auto('%s_%s' % (pre, kind))
for ore in ('coal', 'iron', 'copper', 'gold', 'emerald', 'lapis', 'diamond'):
    auto('deepslate_%s_ore' % ore)
states_same('deepslate_redstone_ore', ['lit=false', 'lit=true'])
auto_item('deepslate_redstone_ore')
tile_name('deepslate_redstone_ore', 'Deepslate Redstone Ore')
auto('big_dripleaf_stem', item=False)
auto('cave_vines', item=False)
auto('cave_vines_plant', item=False)
auto('powder_snow', item=False)
tile_name('cave_vines', 'Cave Vines')
for i, (u, d) in enumerate(((False, False), (True, False), (False, True), (True, True))):
    n = ['glow_lichen', 'glow_lichen_up', 'glow_lichen_down', 'glow_lichen_up_down'][i]
    auto_states('glow_lichen', fixed={'up': u, 'down': d}, rename=n)
auto_item('glow_lichen')
tile_name('glow_lichen', 'Glow Lichen')
# copper: 4 stages x block / cut / stairs / slab, and the waxed set
STAGES = ['', 'exposed_', 'weathered_', 'oxidized_']
for wx in ('', 'waxed_'):
    for i, st in enumerate(STAGES):
        full = 'copper_block' if i == 0 else st + 'copper'
        auto(wx + full, LABELS.get(wx + full))
        for kind in ('cut_copper', 'cut_copper_stairs', 'cut_copper_slab'):
            auto(wx + st + kind)
# candles
COLOURS = ['white', 'orange', 'magenta', 'light_blue', 'yellow', 'lime', 'pink', 'gray', 'light_gray', 'cyan', 'purple', 'blue', 'brown',
           'green', 'red', 'black']
for c in [''] + [c + '_' for c in COLOURS]:
    auto(c + 'candle')
    auto(c + 'candle_cake', item=False)
    tile_name(c + 'candle_cake', 'Cake with %s Candle' % nice(c[:-1]) if c else 'Cake with Candle')
item_flat('spyglass', tex('spyglass', 'item'))
item_name('spyglass', 'Spyglass')
for n in ('copper_ingot', 'raw_copper', 'raw_iron', 'raw_gold', 'amethyst_shard', 'glow_ink_sac', 'glow_berries', 'powder_snow_bucket'):
    flat_item(n)
for t in ('spyglass_scope', 'powder_snow_outline'):
    write('textures/misc/%s.png' % t, ZIP.read(SRC + 'textures/misc/%s.png' % t))
lang['death.attack.freeze'] = '%1$s froze to death'
lang['generator.modern'] = 'Modern (1.21)'
lang['options.chat.opacity'] = 'Chat Text Opacity'
lang['options.chat.scale'] = 'Chat Text Size'
lang['resourcePack.available.title'] = 'Available'
lang['resourcePack.selected.title'] = 'Selected'
lang['generator.default'] = 'Legacy (1.12)'
lang['death.attack.freeze.player'] = '%1$s was frozen to death by %2$s'

# 1.17 recipes
for pre, base in (('cobbled_deepslate', 'cobbled_deepslate'), ('polished_deepslate', 'polished_deepslate'), ('deepslate_brick', 'deepslate_bricks'),
                  ('deepslate_tile', 'deepslate_tiles')):
    family_recipes(base, pre + '_stairs', pre + '_slab', pre + '_wall')
recipe('polished_deepslate', shaped('polished_deepslate', 4, ['##', '##'], {'#': item('cobbled_deepslate')}))
recipe('deepslate_bricks', shaped('deepslate_bricks', 4, ['##', '##'], {'#': item('polished_deepslate')}))
recipe('deepslate_tiles', shaped('deepslate_tiles', 4, ['##', '##'], {'#': item('deepslate_bricks')}))
recipe('chiseled_deepslate', shaped('chiseled_deepslate', 1, ['#', '#'], {'#': item('cobbled_deepslate_slab')}))
for n, i in (('copper', 'copper_ingot'), ('raw_copper', 'raw_copper'), ('raw_iron', 'raw_iron'), ('raw_gold', 'raw_gold')):
    block = 'copper_block' if n == 'copper' else n + '_block'
    recipe(block, shaped(block, 1, ['###', '###', '###'], {'#': item(i)}))
    shapeless(i + '_from_block', 9, [item(block)], result=i)
for wx in ('', 'waxed_'):
    for i, st in enumerate(STAGES):
        full = wx + ('copper_block' if i == 0 else st + 'copper')
        cut = wx + st + 'cut_copper'
        recipe(cut, shaped(cut, 4, ['##', '##'], {'#': item(full)}))
        family_recipes(cut, cut + '_stairs', cut + '_slab')
        if wx:
            shapeless(full + '_from_honeycomb', 1, [item(full[6:]), item('honeycomb')], result=full)
recipe('lightning_rod', shaped('lightning_rod', 1, ['#', '#', '#'], {'#': item('copper_ingot')}))
recipe('spyglass', shaped('spyglass', 1, ['A', '#', '#'], {'A': item('amethyst_shard'), '#': item('copper_ingot')}))
recipe('amethyst_block', shaped('amethyst_block', 1, ['##', '##'], {'#': item('amethyst_shard')}))
recipe('tinted_glass', shaped('tinted_glass', 2, [' A ', 'AGA', ' A '], {'A': item('amethyst_shard'), 'G': item('glass')}))
recipe('dripstone_block', shaped('dripstone_block', 1, ['##', '##'], {'#': item('pointed_dripstone')}))
recipe('moss_carpet', shaped('moss_carpet', 3, ['##'], {'#': item('moss_block')}))
recipe('candle', shaped('candle', 1, ['S', 'H'], {'S': item('string'), 'H': item('honeycomb')}))
for d, c in enumerate(COLOURS):
    shapeless(c + '_candle', 1, [item('candle'), item('dye', 15 - d)])

# ---------------------------------------------------------------- 1.17 mobs, mob buckets, glow item frame
for v in ('lucy', 'wild', 'gold', 'cyan', 'blue'):
    write('textures/entity/axolotl/axolotl_%s.png' % v, ZIP.read(SRC + 'textures/entity/axolotl/axolotl_%s.png' % v))
for t in ('goat/goat', 'squid/glow_squid'):
    write('textures/entity/%s.png' % t, ZIP.read(SRC + 'textures/entity/%s.png' % t))
for n, label in (('axolotl', 'Axolotl'), ('glow_squid', 'Glow Squid'), ('goat', 'Goat'), ('glow_item_frame', 'Glow Item Frame')):
    lang['entity.%s.name' % n] = label
for n, label in (('cod_bucket', 'Bucket of Cod'), ('salmon_bucket', 'Bucket of Salmon'), ('pufferfish_bucket', 'Bucket of Pufferfish'),
                 ('tropical_fish_bucket', 'Bucket of Tropical Fish'), ('axolotl_bucket', 'Bucket of Axolotl'), ('glow_item_frame', 'Glow Item Frame')):
    flat_item(n, label)
gtex = tex('glow_item_frame')
for part in ('item_frame', 'item_frame_map'):
    m = json.load(open(os.path.join(MC, 'models/block/%s.json' % part)))
    m['textures']['back'] = gtex
    write('models/block/glow_%s.json' % part, m)
write('blockstates/glow_item_frame.json', {'variants': {'normal': {'model': 'glow_item_frame'}, 'map': {'model': 'glow_item_frame_map'}}})
shapeless('glow_item_frame', 1, [item('item_frame'), item('glow_ink_sac')])


# ---------------------------------------------------------------- shared: whole wood sets (1.19 mangrove, 1.20 cherry/bamboo, 1.21 pale oak)
def button_states(name):
    """1.12 buttons use facing=up/down for floor/ceiling; modern ones use face=floor/wall/ceiling."""
    d = json.loads(ZIP.read(SRC + 'blockstates/%s.json' % name))
    v = {}
    for key, val in d['variants'].items():
        p = dict(x.split('=') for x in key.split(','))
        f = {'floor': 'up', 'ceiling': 'down'}.get(p['face'], p['facing'])
        if p['face'] != 'wall' and p['facing'] != 'north':
            continue
        v['facing=%s,powered=%s' % (f, p['powered'])] = _apply(val)
    write('blockstates/%s.json' % name, {'variants': v})


def wood_set(w, log='log', wood='wood', leaves=None, sapling=None, sapling_fixed=None, boat=True):
    W = nice(w)
    if log:
        for n in ('%s_%s' % (w, log), 'stripped_%s_%s' % (w, log), '%s_%s' % (w, wood), 'stripped_%s_%s' % (w, wood)):
            auto(n)
    for n in ('planks', 'stairs', 'slab', 'fence', 'fence_gate', 'door', 'pressure_plate'):
        auto('%s_%s' % (w, n))
    auto('%s_trapdoor' % w, keep=('facing', 'half', 'open'))
    button_states('%s_button' % w)
    auto_item('%s_button' % w)
    tile_name('%s_button' % w, '%s Button' % W)
    if leaves:
        auto(leaves)
    if sapling:
        auto(sapling, keep=(), fixed=sapling_fixed)
    planks = '%s_planks' % w
    if log:
        for src in ('%s_%s' % (w, log), 'stripped_%s_%s' % (w, log), '%s_%s' % (w, wood), 'stripped_%s_%s' % (w, wood)):
            recipe(planks + '_from_' + src, shaped(planks, 4, ['#'], {'#': item(src)}, 'planks'))
        recipe('%s_%s' % (w, wood), shaped('%s_%s' % (w, wood), 3, ['##', '##'], {'#': item('%s_%s' % (w, log))}, 'bark'))
        recipe('stripped_%s_%s' % (w, wood), shaped('stripped_%s_%s' % (w, wood), 3, ['##', '##'], {'#': item('stripped_%s_%s' % (w, log))}, 'bark'))
    family_recipes(planks, '%s_stairs' % w, '%s_slab' % w)
    p = item(planks)
    recipe('%s_fence' % w, shaped('%s_fence' % w, 3, ['PSP', 'PSP'], {'P': p, 'S': item('stick')}, 'wooden_fence'))
    recipe('%s_fence_gate' % w, shaped('%s_fence_gate' % w, 1, ['SPS', 'SPS'], {'P': p, 'S': item('stick')}, 'wooden_fence_gate'))
    recipe('%s_door' % w, shaped('%s_door' % w, 3, ['##', '##', '##'], {'#': p}, 'wooden_door'))
    recipe('%s_trapdoor' % w, shaped('%s_trapdoor' % w, 2, ['###', '###'], {'#': p}, 'wooden_trapdoor'))
    shapeless('%s_button' % w, 1, [p], group='wooden_button')
    recipe('%s_pressure_plate' % w, shaped('%s_pressure_plate' % w, 1, ['##'], {'#': p}, 'wooden_pressure_plate'))
    if boat:
        bn = 'bamboo_raft' if w == 'bamboo' else '%s_boat' % w
        flat_item(bn, '%s Raft' % W if w == 'bamboo' else '%s Boat' % W)
        recipe(bn, shaped(bn, 1, ['# #', '###'], {'#': p}, 'boat'))
        cb = 'bamboo_chest_raft' if w == 'bamboo' else '%s_chest_boat' % w
        flat_item(cb, '%s Raft with Chest' % W if w == 'bamboo' else '%s Boat with Chest' % W)
        shapeless(cb, 1, [item(bn), item('chest')], group='chest_boat')
        write('textures/entity/boat/%s.png' % w, ZIP.read(SRC + 'textures/entity/boat/%s.png' % w))
        write('textures/entity/chest_boat/%s.png' % w, ZIP.read(SRC + 'textures/entity/chest_boat/%s.png' % w))


# substitute sounds for sound events 1.12 doesn't have (core/BPSounds.java registers the names)
SOUNDS = {}


def sound(name, file, pitch=1.0, volume=1.0, stream=False):
    e = {'name': file}
    if pitch != 1.0:
        e['pitch'] = pitch
    if volume != 1.0:
        e['volume'] = volume
    if stream:
        e['stream'] = True
    SOUNDS.setdefault(name, []).append(e)


def save_sounds():
    p = os.path.join(MC, 'sounds.json')
    d = json.load(open(p))
    for k, v in SOUNDS.items():
        if all(os.path.exists(os.path.join(MC, 'sounds', s['name'] + '.ogg')) or s.get('stream') for s in v):
            d[k] = {'sounds': v}
        else:
            d[k] = {'sounds': [{'name': 'random/click', 'volume': 0.01}]}
    with open(p, 'w') as f:
        json.dump(d, f, indent=2)


# ---------------------------------------------------------------- 1.19 The Wild Update
wood_set('mangrove', leaves='mangrove_leaves', sapling='mangrove_propagule', sapling_fixed={'hanging': 'false'})
for i, (u, d) in enumerate(((False, False), (True, False), (False, True), (True, True))):
    n = ['sculk_vein', 'sculk_vein_up', 'sculk_vein_down', 'sculk_vein_up_down'][i]
    auto_states('sculk_vein', fixed={'up': u, 'down': d}, rename=n)
auto_item('sculk_vein')
tile_name('sculk_vein', 'Sculk Vein')
for n in ('mangrove_roots', 'muddy_mangrove_roots', 'mud', 'packed_mud', 'mud_bricks', 'mud_brick_stairs', 'mud_brick_slab', 'mud_brick_wall',
          'sculk', 'sculk_catalyst', 'sculk_shrieker', 'reinforced_deepslate', 'ochre_froglight', 'verdant_froglight', 'pearlescent_froglight'):
    auto(n)
auto('frogspawn', item=False)
flat_item('frogspawn', 'Frogspawn')
for n, label in (('echo_shard', 'Echo Shard'), ('disc_fragment_5', 'Disc Fragment'), ('goat_horn', 'Goat Horn'), ('tadpole_bucket', 'Bucket of Tadpole')):
    flat_item(n, label)
flat_item('music_disc_5', 'Music Disc')
lang['item.record.5.desc'] = 'Samuel Åberg - 5'
# recovery compass: 32 pictures picked by the "angle" the item reports
rc = []
for i in range(32):
    t = tex('recovery_compass_%02d' % i, 'item')
    write('models/item/recovery_compass_%02d.json' % i, {'parent': 'item/generated', 'textures': {'layer0': t}})
    rc.append({'predicate': {'angle': max(0.0, (i - 0.5) / 32.0)}, 'model': 'item/recovery_compass_%02d' % i})
rc.append({'predicate': {'angle': 31.5 / 32.0}, 'model': 'item/recovery_compass_00'})
write('models/item/recovery_compass.json', {'parent': 'item/generated', 'textures': {'layer0': 'items/recovery_compass_16'}, 'overrides': rc})
item_name('recovery_compass', 'Recovery Compass')
for t in ('frog/frog_temperate', 'frog/frog_warm', 'frog/frog_cold', 'tadpole/tadpole', 'allay/allay', 'warden/warden', 'warden/warden_bioluminescent_layer',
          'warden/warden_heart', 'warden/warden_pulsating_spots_1', 'warden/warden_pulsating_spots_2'):
    write('textures/entity/%s.png' % t, ZIP.read(SRC + 'textures/entity/%s.png' % t))
for w in ('oak', 'spruce', 'birch', 'jungle', 'acacia', 'dark_oak'):
    write('textures/entity/chest_boat/%s.png' % w, ZIP.read(SRC + 'textures/entity/chest_boat/%s.png' % w))
    flat_item('%s_chest_boat' % w, '%s Boat with Chest' % nice(w))
    shapeless('%s_chest_boat' % w, 1, [item('boat' if w == 'oak' else '%s_boat' % w), item('chest')], group='chest_boat')
write('textures/mob_effect/darkness.png', ZIP.read(SRC + 'textures/mob_effect/darkness.png'))
for n, label in (('frog', 'Frog'), ('tadpole', 'Tadpole'), ('allay', 'Allay'), ('warden', 'Warden'), ('chest_boat', 'Boat with Chest')):
    lang['entity.%s.name' % n] = label
lang['effect.darkness'] = 'Darkness'
lang['enchantment.swiftSneak'] = 'Swift Sneak'
lang['death.attack.sonic_boom'] = '%1$s was obliterated by a sonically-charged shriek'
lang['death.attack.sonic_boom.player'] = '%1$s was obliterated by a sonically-charged shriek whilst trying to escape %2$s'
# 1.19 recipes
shapeless('packed_mud', 1, [item('mud'), item('wheat')])
recipe('mud_bricks', shaped('mud_bricks', 4, ['##', '##'], {'#': item('packed_mud')}))
family_recipes('mud_bricks', 'mud_brick_stairs', 'mud_brick_slab', 'mud_brick_wall')
shapeless('muddy_mangrove_roots', 1, [item('mud'), item('mangrove_roots')])
recipe('recovery_compass', shaped('recovery_compass', 1, ['###', '#C#', '###'], {'#': item('echo_shard'), 'C': item('compass')}))
shapeless('music_disc_5', 1, [item('disc_fragment_5')] * 9)
# 1.19 substitute sounds
for i in range(8):
    sound('item.goat_horn.sound.%d' % i, 'mob/enderdragon/growl%d' % (1 + i % 4), pitch=0.9 + i * 0.1, volume=0.8)
sound('music_disc.5', 'records/11', stream=True)
for n, f, p in (('ambient', 'mob/wither/idle1', 0.5), ('angry', 'mob/wither/idle2', 0.4), ('heartbeat', 'mob/irongolem/hit1', 0.5),
                ('sonic_boom', 'random/explode1', 1.4), ('sonic_charge', 'mob/guardian/attack_loop', 0.5), ('emerge', 'dig/gravel1', 0.5),
                ('dig', 'dig/gravel2', 0.5), ('roar', 'mob/enderdragon/growl3', 0.5), ('sniff', 'mob/wolf/panting', 0.5),
                ('step', 'mob/irongolem/walk2', 0.6), ('hurt', 'mob/irongolem/hit2', 0.5), ('death', 'mob/irongolem/death', 0.5),
                ('attack_impact', 'mob/irongolem/throw', 0.6), ('tendril_clicks', 'random/click', 0.5)):
    sound('entity.warden.' + n, f, pitch=p)
sound('block.sculk_shrieker.shriek', 'mob/guardian/curse', pitch=0.7)
sound('block.sculk_catalyst.bloom', 'block/chorus_flower/grow1', pitch=0.6)
sound('block.sculk.spread', 'dig/cloth1')
for n, f, p in (('ambient_with_item', 'mob/vex/idle1', 1.6), ('ambient_without_item', 'mob/vex/idle2', 1.6), ('item_given', 'random/orb', 1.5),
                ('item_taken', 'random/pop', 1.0), ('item_thrown', 'random/bow', 1.4), ('hurt', 'mob/vex/hurt1', 1.4), ('death', 'mob/vex/death1', 1.4)):
    sound('entity.allay.' + n, f, pitch=p)
for n, f, p in (('ambient', 'mob/slime/big1', 1.5), ('eat', 'random/eat1', 1.2), ('tongue', 'mob/slime/attack1', 1.5), ('lay_spawn', 'mob/slime/small2', 1.0),
                ('hurt', 'mob/slime/small3', 1.4), ('death', 'mob/slime/big2', 1.4), ('step', 'mob/slime/small1', 1.6), ('long_jump', 'mob/slime/big3', 1.6)):
    sound('entity.frog.' + n, f, pitch=p)
sound('entity.tadpole.grow_up', 'random/levelup', pitch=1.5, volume=0.3)
for n in ('flop', 'hurt', 'death'):
    sound('entity.tadpole.' + n, 'mob/guardian/flop1', pitch=1.6)

save_sounds()


# ---------------------------------------------------------------- 1.20 Trails & Tales
from PIL import Image as _Img
import io as _io


def _tex_img(name):
    return _Img.open(_io.BytesIO(ZIP.read(SRC + 'textures/block/%s.png' % name))).convert('RGBA').crop((0, 0, 16, 16))


def _fill(img, src, x0, y0, x1, y1, ox=0, oy=0):
    for x in range(x0, x1):
        for y in range(y0, y1):
            img.putpixel((x, y), src.getpixel(((x - x0 + ox) % 16, (y - y0 + oy) % 16)))


def _png(img):
    b = _io.BytesIO()
    img.save(b, 'PNG')
    return b.getvalue()


def sign_texture(planks, log):
    """A 64x32 texture in the 1.12 sign layout (board 24x12x2 at 0,0; stick 2x14x2 at 0,14) made from the wood's textures."""
    p, l = _tex_img(planks), _tex_img(log)
    img = _Img.new('RGBA', (64, 32), (0, 0, 0, 0))
    _fill(img, p, 0, 0, 52, 14, 3, 2)     # board: every face from the planks
    _fill(img, l, 0, 14, 8, 30)           # stick: from the log's bark
    return _png(img)


def hanging_sign_texture(stripped, log):
    """A 64x32 texture in the 1.20 hanging sign layout: plank 16x2x4 at 0,0; chains at 0,6 / 6,6 / 14,6; board 14x10x2 at 0,12."""
    s, l = _tex_img(stripped), _tex_img(log)
    img = _Img.new('RGBA', (64, 32), (0, 0, 0, 0))
    _fill(img, l, 0, 0, 40, 6)            # the bracket plank
    _fill(img, s, 0, 12, 32, 24, 1, 3)    # the board
    dark, light = (52, 56, 66, 255), (110, 116, 130, 255)
    for x0, w in ((0, 3), (3, 3), (6, 3), (9, 3), (14, 12), (26, 12)):  # chain links
        for y in range(6, 12):
            cx = x0 + w // 2
            for x in (cx - 1, cx) if w == 3 else (x0 + 2, x0 + 3, x0 + w - 4, x0 + w - 3):
                if 0 <= x < 64:
                    img.putpixel((x, y), dark if (y % 3 == 0) else light)
    return _png(img)


wood_set('cherry', leaves='cherry_leaves', sapling='cherry_sapling')
wood_set('bamboo', log=None)
for n in ('bamboo_block', 'stripped_bamboo_block', 'bamboo_mosaic', 'bamboo_mosaic_stairs', 'bamboo_mosaic_slab'):
    auto(n)
recipe('bamboo_block', shaped('bamboo_block', 1, ['###', '###', '###'], {'#': item('bamboo')}))
recipe('bamboo_planks', shaped('bamboo_planks', 2, ['#'], {'#': item('bamboo_block')}, 'planks'))
recipe('bamboo_planks_from_stripped', shaped('bamboo_planks', 2, ['#'], {'#': item('stripped_bamboo_block')}, 'planks'))
recipe('bamboo_mosaic', shaped('bamboo_mosaic', 1, ['#', '#'], {'#': item('bamboo_slab')}))
family_recipes('bamboo_mosaic', 'bamboo_mosaic_stairs', 'bamboo_mosaic_slab')
auto('pink_petals')
auto('torchflower')
auto('torchflower_crop', item=False)
auto('pitcher_crop', item=False, keep=('age',), fixed={'half': 'lower'})
pp = json.loads(ZIP.read(SRC + 'blockstates/pitcher_plant.json'))
write('blockstates/pitcher_plant.json', {'variants': {'upper=false': _apply(pp['variants']['half=lower']), 'upper=true': _apply(pp['variants']['half=upper'])}})
auto_item('pitcher_plant')
tile_name('pitcher_plant', 'Pitcher Plant')
for n in ('sniffer_egg', 'suspicious_sand', 'suspicious_gravel', 'calibrated_sculk_sensor', 'chiseled_bookshelf'):
    auto(n)
# block entity blocks: their blockstate just picks a model for the breaking particles
write('blockstates/decorated_pot.json', {'variants': {'facing=%s' % f: {'model': 'hardened_clay'} for f in ('north', 'south', 'west', 'east')}})
write('models/item/decorated_pot.json', {'parent': 'item/generated', 'textures': {'layer0': tex('decorated_pot_base', 'entity/decorated_pot', 'decorated_pot_item') if False else tex('flower_pot', 'item', 'decorated_pot')}})
tile_name('decorated_pot', 'Decorated Pot')
SIGN_LOGS = {'oak': 'oak_log', 'spruce': 'spruce_log', 'birch': 'birch_log', 'jungle': 'jungle_log', 'acacia': 'acacia_log', 'dark_oak': 'dark_oak_log',
             'crimson': 'crimson_stem', 'warped': 'warped_stem', 'mangrove': 'mangrove_log', 'cherry': 'cherry_log', 'bamboo': 'bamboo_block'}
for w in ('crimson', 'warped', 'mangrove', 'cherry', 'bamboo'):
    write('textures/entity/signs/%s.png' % w, sign_texture(w + '_planks', SIGN_LOGS[w]))
    for b in ('%s_sign' % w, '%s_wall_sign' % w):
        d = json.loads(ZIP.read(SRC + 'blockstates/%s.json' % b))
        write('blockstates/%s.json' % b, {'variants': {k: {'model': 'oak_planks' if w in ('oak',) else w + '_planks'} for k in d['variants']}})
    flat_item('%s_sign' % w, '%s Sign' % nice(w))
    recipe('%s_sign' % w, shaped('%s_sign' % w, 3, ['###', '###', ' S '], {'#': item(w + '_planks'), 'S': item('stick')}, 'wooden_sign'))
for w in SIGN_LOGS:
    stripped = 'stripped_' + SIGN_LOGS[w]
    write('textures/entity/signs/hanging/%s.png' % w, hanging_sign_texture(stripped, SIGN_LOGS[w]))
    planks_model = {'oak': 'oak_planks', 'spruce': 'spruce_planks', 'birch': 'birch_planks', 'jungle': 'jungle_planks', 'acacia': 'acacia_planks',
                    'dark_oak': 'dark_oak_planks'}.get(w, w + '_planks')
    write('blockstates/%s_hanging_sign.json' % w, {'variants': {'rotation=%d' % r: {'model': planks_model} for r in range(16)}})
    write('blockstates/%s_wall_hanging_sign.json' % w, {'variants': {'facing=%s' % f: {'model': planks_model} for f in ('north', 'south', 'west', 'east')}})
    flat_item('%s_hanging_sign' % w)
    tile_name('%s_hanging_sign' % w, '%s Hanging Sign' % nice(w))
    recipe('%s_hanging_sign' % w, shaped('%s_hanging_sign' % w, 6, ['C C', '###', '###'], {'#': item(stripped), 'C': item('chain') if os.path.exists(os.path.join(MC, 'blockstates/chain.json')) else item('iron_nugget')}, 'hanging_sign'))
for w in ('oak', 'spruce', 'birch', 'jungle', 'acacia', 'dark_oak'):
    if not os.path.exists(os.path.join(MC, 'models/block/%s_planks.json' % w)):
        write('models/block/%s_planks.json' % w, {'parent': 'block/cube_all', 'textures': {'all': 'blocks/planks_%s' % {'dark_oak': 'big_oak'}.get(w, w)}})
for n, label in (('brush', 'Brush'), ('torchflower_seeds', 'Torchflower Seeds'), ('pitcher_pod', 'Pitcher Pod'), ('netherite_upgrade_smithing_template', 'Netherite Upgrade')):
    flat_item(n, label)
flat_item('music_disc_relic', 'Music Disc')
lang['item.record.relic.desc'] = 'Aaron Cherof - Relic'
for s in ('angler', 'archer', 'arms_up', 'blade', 'brewer', 'burn', 'danger', 'explorer', 'flow', 'friend', 'guster', 'heart', 'heartbreak', 'howl',
          'miner', 'mourner', 'plenty', 'prize', 'scrape', 'sheaf', 'shelter', 'skull', 'snort'):
    flat_item('%s_pottery_sherd' % s)
    write('textures/entity/decorated_pot/%s_pottery_pattern.png' % s, ZIP.read(SRC + 'textures/entity/decorated_pot/%s_pottery_pattern.png' % s))
for t in ('decorated_pot_base', 'decorated_pot_side'):
    write('textures/entity/decorated_pot/%s.png' % t, ZIP.read(SRC + 'textures/entity/decorated_pot/%s.png' % t))
for t in ('sentry', 'vex', 'wild', 'coast', 'dune', 'wayfinder', 'raiser', 'shaper', 'host', 'ward', 'silence', 'tide', 'snout', 'rib', 'eye', 'spire', 'flow', 'bolt'):
    flat_item('%s_armor_trim_smithing_template' % t, 'Smithing Template (%s Armor Trim)' % nice(t))
for t in ('sniffer/sniffer', 'sniffer/snifflet', 'camel/camel'):
    write('textures/entity/%s.png' % t, ZIP.read(SRC + 'textures/entity/%s.png' % t))
write('models/item/skull_piglin.json', {'parent': 'item/skull'})
lang['item.skull.piglin.name'] = 'Piglin Head'
for n, label in (('sniffer', 'Sniffer'), ('camel', 'Camel')):
    lang['entity.%s.name' % n] = label
# 1.20 recipes
recipe('brush', shaped('brush', 1, ['F', 'C', 'S'], {'F': item('feather'), 'C': item('copper_ingot'), 'S': item('stick')}))
shapeless('torchflower_dye', 1, [item('torchflower')], result='dye')  # orange (fixed below)
recipes['torchflower_dye']['result'] = {'item': 'minecraft:dye', 'data': 14}
shapeless('pitcher_plant_dye', 2, [item('pitcher_plant')], result='dye')
recipes['pitcher_plant_dye']['result'] = {'item': 'minecraft:dye', 'data': 6, 'count': 2}
shapeless('pink_petals_dye', 1, [item('pink_petals')], result='dye')
recipes['pink_petals_dye']['result'] = {'item': 'minecraft:dye', 'data': 9}
recipe('chiseled_bookshelf', shaped('chiseled_bookshelf', 1, ['###', 'XXX', '###'], {'#': {'item': 'minecraft:planks', 'data': 32767}, 'X': {'item': 'minecraft:wooden_slab', 'data': 32767}}))
recipe('calibrated_sculk_sensor', shaped('calibrated_sculk_sensor', 1, [' A ', 'ASA'], {'A': item('amethyst_shard'), 'S': item('sculk_sensor')}))
# 1.20 substitute sounds
sound('music_disc.relic', 'records/ward', stream=True)
for n, f, p in (('ambient', 'mob/horse/idle1', 0.6), ('hurt', 'mob/horse/hit1', 0.7), ('death', 'mob/horse/death', 0.7), ('dash', 'mob/horse/gallop1', 0.7)):
    sound('entity.camel.' + n, f, pitch=p)
for n, f, p in (('idle', 'mob/pig/say1', 0.5), ('hurt', 'mob/pig/say2', 0.6), ('death', 'mob/pig/death', 0.5), ('step', 'mob/pig/step1', 0.6),
                ('sniffing', 'mob/wolf/panting', 0.6), ('drop_seed', 'random/pop', 0.8)):
    sound('entity.sniffer.' + n, f, pitch=p)
sound('block.sniffer_egg.plop', 'mob/chicken/plop', pitch=0.6)
sound('block.sniffer_egg.crack', 'dig/stone1', pitch=1.4)
sound('item.brush.brushing', 'dig/sand1', pitch=1.2)
save_sounds()


# ---------------------------------------------------------------- 1.20 smithing & trims, 1.20.5 armadillo and wolves
for n in ZIP.namelist():
    if n.startswith(SRC + 'textures/trims/entity/') and n.endswith('.png'):
        write(n[len(SRC):], ZIP.read(n))
write('textures/gui/container/smithing.png', ZIP.read(SRC + 'textures/gui/container/smithing.png'))
write('textures/entity/armadillo/armadillo.png', ZIP.read(SRC + 'textures/entity/armadillo/armadillo.png'))
for n in ZIP.namelist():
    if (n.startswith(SRC + 'textures/entity/wolf/wolf_') or n.startswith(SRC + 'textures/entity/equipment/wolf_body/')) and n.endswith('.png') and '_baby' not in n:
        write(n[len(SRC):], ZIP.read(n))
flat_item('armadillo_scute', 'Armadillo Scute')
wt = tex('wolf_armor', 'item')
wo = tex('wolf_armor_overlay', 'item')
write('models/item/wolf_armor_dyed.json', {'parent': 'item/generated', 'textures': {'layer0': wt, 'layer1': wo}})
write('models/item/wolf_armor.json', {'parent': 'item/generated', 'textures': {'layer0': wt},
                                      'overrides': [{'predicate': {'dyed': 1}, 'model': 'item/wolf_armor_dyed'}]})
item_name('wolf_armor', 'Wolf Armor')
lang['entity.armadillo.name'] = 'Armadillo'
recipe('wolf_armor', shaped('wolf_armor', 1, ['X  ', 'XXX', 'X X'], {'X': item('armadillo_scute')}))
for n, f, p in (('ambient', 'mob/pig/say3', 1.4), ('hurt', 'mob/pig/say1', 1.4), ('hurt_reduced', 'dig/stone2', 1.4), ('death', 'mob/pig/death', 1.3),
                ('roll', 'mob/turtle/shamble1' if os.path.exists(os.path.join(MC, 'sounds/mob/turtle')) else 'dig/stone3', 1.2),
                ('unroll_finish', 'dig/stone4', 1.3), ('scute_drop', 'random/pop', 0.8), ('brush', 'dig/sand2', 1.3)):
    sound('entity.armadillo.' + n, f, pitch=p)
save_sounds()


# ---------------------------------------------------------------- 1.21 Tricky Trials
for n in ('tuff_stairs', 'tuff_slab', 'tuff_wall', 'polished_tuff', 'polished_tuff_stairs', 'polished_tuff_slab', 'polished_tuff_wall', 'tuff_bricks',
          'tuff_brick_stairs', 'tuff_brick_slab', 'tuff_brick_wall', 'chiseled_tuff', 'chiseled_tuff_bricks', 'trial_spawner', 'heavy_core'):
    auto(n)
for wx in ('', 'waxed_'):
    for st in ('', 'exposed_', 'weathered_', 'oxidized_'):
        for k in ('chiseled_copper', 'copper_grate', 'copper_bulb', 'copper_door'):
            auto(wx + st + k)
        auto(wx + st + 'copper_trapdoor', keep=('facing', 'half', 'open'))
cr = json.loads(ZIP.read(SRC + 'blockstates/crafter.json'))['variants']
ORIENT = {'north': 'north_up', 'south': 'south_up', 'west': 'west_up', 'east': 'east_up', 'up': 'up_north', 'down': 'down_north'}
write('blockstates/crafter.json', {'variants': {'facing=%s,triggered=%s' % (f, t): _apply(cr['crafting=false,orientation=%s,triggered=%s' % (o, t)])
                                                for f, o in ORIENT.items() for t in ('false', 'true')}})
auto_item('crafter')
tile_name('crafter', 'Crafter')
auto('vault', keep=('facing', 'vault_state'), fixed={'ominous': 'false'})
auto_states('vault', keep=('facing', 'vault_state'), fixed={'ominous': 'true'}, rename='ominous_vault')
write('models/item/ominous_vault.json', {'parent': 'item/vault'})
for n, label in (('wind_charge', 'Wind Charge'), ('breeze_rod', 'Breeze Rod'), ('trial_key', 'Trial Key'), ('ominous_trial_key', 'Ominous Trial Key'),
                 ('ominous_bottle', 'Ominous Bottle'), ('mace', 'Mace')):
    flat_item(n, label)
for d, desc in (('creator', 'Lena Raine - Creator'), ('creator_music_box', 'Lena Raine - Creator (Music Box)'), ('precipice', 'Aaron Cherof - Precipice')):
    flat_item('music_disc_' + d, 'Music Disc')
    lang['item.record.%s.desc' % d] = desc
    sound('music_disc.' + d, 'records/' + {'creator': 'otherside', 'creator_music_box': 'blocks', 'precipice': 'far'}.get(d, 'cat'), stream=True)
for t in ('breeze/breeze', 'breeze/breeze_wind', 'skeleton/bogged', 'skeleton/bogged_overlay'):
    write('textures/entity/%s.png' % t, ZIP.read(SRC + 'textures/entity/%s.png' % t))
for e in ('wind_charged', 'weaving', 'oozing', 'infested', 'trial_omen', 'raid_omen'):
    write('textures/mob_effect/%s.png' % e, ZIP.read(SRC + 'textures/mob_effect/%s.png' % e))
    lang['effect.' + e] = nice(e)
for e, label in (('wind_charged', 'Wind Charging'), ('weaving', 'Weaving'), ('oozing', 'Oozing'), ('infested', 'Infestation')):
    lang['potion.effect.' + e] = 'Potion of ' + label
    lang['splash_potion.effect.' + e] = 'Splash Potion of ' + label
    lang['lingering_potion.effect.' + e] = 'Lingering Potion of ' + label
    lang['tipped_arrow.effect.' + e] = 'Arrow of ' + label
for e in ('density', 'breach', 'wind_burst'):
    lang['enchantment.' + e] = nice(e)
for n, label in (('breeze', 'Breeze'), ('bogged', 'Bogged'), ('wind_charge', 'Wind Charge')):
    lang['entity.%s.name' % n] = label
# 1.21 recipes
recipe('mace', shaped('mace', 1, ['H', 'R'], {'H': item('heavy_core'), 'R': item('breeze_rod')}))
shapeless('wind_charge', 4, [item('breeze_rod')])
recipe('crafter', shaped('crafter', 1, ['###', '#C#', 'RDR'], {'#': item('iron_ingot'), 'C': item('crafting_table'), 'R': item('redstone'), 'D': item('dropper')}))
recipe('polished_tuff', shaped('polished_tuff', 4, ['##', '##'], {'#': item('tuff')}))
recipe('tuff_bricks', shaped('tuff_bricks', 4, ['##', '##'], {'#': item('polished_tuff')}))
recipe('chiseled_tuff', shaped('chiseled_tuff', 1, ['#', '#'], {'#': item('tuff_slab')}))
recipe('chiseled_tuff_bricks', shaped('chiseled_tuff_bricks', 1, ['#', '#'], {'#': item('tuff_brick_slab')}))
family_recipes('tuff', 'tuff_stairs', 'tuff_slab', 'tuff_wall')
family_recipes('polished_tuff', 'polished_tuff_stairs', 'polished_tuff_slab', 'polished_tuff_wall')
family_recipes('tuff_bricks', 'tuff_brick_stairs', 'tuff_brick_slab', 'tuff_brick_wall')
for wx in ('', 'waxed_'):
    for i, st in enumerate(('', 'exposed_', 'weathered_', 'oxidized_')):
        full = wx + ('copper_block' if i == 0 else st + 'copper')
        recipe(wx + st + 'chiseled_copper', shaped(wx + st + 'chiseled_copper', 1, ['#', '#'], {'#': item(wx + st + 'cut_copper_slab')}))
        recipe(wx + st + 'copper_grate', shaped(wx + st + 'copper_grate', 4, [' # ', '# #', ' # '], {'#': item(full)}))
        recipe(wx + st + 'copper_bulb', shaped(wx + st + 'copper_bulb', 4, [' C ', 'CBC', ' R '], {'C': item(full), 'B': item('blaze_rod'), 'R': item('redstone')}))
        if wx:
            for k in ('chiseled_copper', 'copper_grate', 'copper_bulb', 'copper_door', 'copper_trapdoor'):
                shapeless(wx + st + k + '_from_honeycomb', 1, [item(st + k), item('honeycomb')], result=wx + st + k)
recipe('copper_door', shaped('copper_door', 3, ['##', '##', '##'], {'#': item('copper_ingot')}))
recipe('copper_trapdoor', shaped('copper_trapdoor', 2, ['##', '##'], {'#': item('copper_ingot')}))
for n, f, p in (('entity.wind_charge.wind_burst', 'random/explode2', 1.6), ('entity.wind_charge.throw', 'random/bow', 0.7),
                ('item.mace.smash_ground', 'random/anvil_land', 1.2), ('item.mace.smash_ground_heavy', 'random/anvil_land', 0.8),
                ('item.ominous_bottle.dispose', 'random/glass1', 0.8), ('entity.breeze.idle_ground', 'mob/blaze/breathe1', 1.4),
                ('entity.breeze.hurt', 'mob/blaze/hit1', 1.4), ('entity.breeze.death', 'mob/blaze/death', 1.4), ('entity.breeze.jump', 'mob/ghast/fireball4', 1.6),
                ('entity.breeze.shoot', 'mob/ghast/fireball4', 1.3), ('entity.breeze.deflect', 'random/break', 1.6), ('entity.bogged.ambient', 'mob/skeleton/say1', 0.8),
                ('entity.bogged.hurt', 'mob/skeleton/hurt1', 0.8), ('entity.bogged.death', 'mob/skeleton/death', 0.8)):
    sound(n, f, pitch=p)

# ---------------------------------------------------------------- 1.21.2 - 1.21.4 The Garden Awakens
wood_set('pale_oak', leaves='pale_oak_leaves', sapling='pale_oak_sapling')
auto('pale_moss_block')
write('blockstates/pale_moss_carpet.json', {'variants': {'normal': {'model': 'pale_moss_carpet'}}})
conv('pale_moss_carpet')
auto_item('pale_moss_carpet')
tile_name('pale_moss_carpet', 'Pale Moss Carpet')
auto('pale_hanging_moss')
auto('creaking_heart', keep=('axis', 'creaking_heart_state'))
for i, (u, d) in enumerate(((False, False), (True, False), (False, True), (True, True))):
    n = ['resin_clump', 'resin_clump_up', 'resin_clump_down', 'resin_clump_up_down'][i]
    auto_states('resin_clump', fixed={'up': u, 'down': d}, rename=n)
auto_item('resin_clump')
tile_name('resin_clump', 'Resin Clump')
for n in ('resin_block', 'resin_bricks', 'resin_brick_stairs', 'resin_brick_slab', 'resin_brick_wall', 'chiseled_resin_bricks', 'open_eyeblossom', 'closed_eyeblossom'):
    auto(n)
flat_item('resin_brick', 'Resin Brick')
write('textures/entity/signs/pale_oak.png', sign_texture('pale_oak_planks', 'pale_oak_log'))
write('textures/entity/signs/hanging/pale_oak.png', hanging_sign_texture('stripped_pale_oak_log', 'pale_oak_log'))
for b in ('pale_oak_sign', 'pale_oak_wall_sign'):
    d = json.loads(ZIP.read(SRC + 'blockstates/%s.json' % b))
    write('blockstates/%s.json' % b, {'variants': {k: {'model': 'pale_oak_planks'} for k in d['variants']}})
write('blockstates/pale_oak_hanging_sign.json', {'variants': {'rotation=%d' % r: {'model': 'pale_oak_planks'} for r in range(16)}})
write('blockstates/pale_oak_wall_hanging_sign.json', {'variants': {'facing=%s' % f: {'model': 'pale_oak_planks'} for f in ('north', 'south', 'west', 'east')}})
flat_item('pale_oak_sign', 'Pale Oak Sign')
flat_item('pale_oak_hanging_sign')
tile_name('pale_oak_hanging_sign', 'Pale Oak Hanging Sign')
recipe('pale_oak_sign', shaped('pale_oak_sign', 3, ['###', '###', ' S '], {'#': item('pale_oak_planks'), 'S': item('stick')}, 'wooden_sign'))
recipe('pale_oak_hanging_sign', shaped('pale_oak_hanging_sign', 6, ['C C', '###', '###'], {'#': item('stripped_pale_oak_log'), 'C': item('chain') if os.path.exists(os.path.join(MC, 'blockstates/chain.json')) else item('iron_nugget')}, 'hanging_sign'))
for t in ('creaking/creaking', 'creaking/creaking_eyes'):
    write('textures/entity/%s.png' % t, ZIP.read(SRC + 'textures/entity/%s.png' % t))
lang['entity.creaking.name'] = 'Creaking'
recipe('resin_block', shaped('resin_block', 1, ['###', '###', '###'], {'#': item('resin_clump')}))
shapeless('resin_clump_from_block', 9, [item('resin_block')], result='resin_clump')
recipe('resin_bricks', shaped('resin_bricks', 1, ['##', '##'], {'#': item('resin_brick')}))
recipe('chiseled_resin_bricks', shaped('chiseled_resin_bricks', 1, ['#', '#'], {'#': item('resin_brick_slab')}))
family_recipes('resin_bricks', 'resin_brick_stairs', 'resin_brick_slab', 'resin_brick_wall')
recipe('pale_moss_carpet', shaped('pale_moss_carpet', 3, ['##'], {'#': item('pale_moss_block')}))
recipe('creaking_heart', shaped('creaking_heart', 1, ['L', 'R', 'L'], {'L': item('pale_oak_log'), 'R': item('resin_block')}))
shapeless('open_eyeblossom_dye', 1, [item('open_eyeblossom')], result='dye')
recipes['open_eyeblossom_dye']['result'] = {'item': 'minecraft:dye', 'data': 14}
shapeless('closed_eyeblossom_dye', 1, [item('closed_eyeblossom')], result='dye')
recipes['closed_eyeblossom_dye']['result'] = {'item': 'minecraft:dye', 'data': 8}
for n, f, p in (('block.creaking_heart.idle', 'dig/wood1', 0.6), ('block.creaking_heart.spawn', 'mob/zombie/woodbreak', 0.8), ('block.creaking_heart.hurt', 'dig/wood3', 0.7),
                ('entity.creaking.ambient', 'mob/zombie/wood1', 0.6), ('entity.creaking.freeze', 'dig/wood2', 0.5), ('entity.creaking.unfreeze', 'dig/wood4', 0.6),
                ('entity.creaking.sway', 'mob/zombie/wood2', 0.7), ('entity.creaking.death', 'mob/zombie/woodbreak', 0.6),
                ('block.eyeblossom.open', 'step/grass1', 1.4), ('block.eyeblossom.close', 'step/grass2', 1.2)):
    sound(n, f, pitch=p)
# ---------------------------------------------------------------- 1.21.5 Spring to Life
class _ZipOverride:
    """Lets a section hand auto_states() an edited copy of a modern file."""
    def __init__(self, z):
        self.z, self.over = z, {}

    def read(self, n):
        return self.over[n] if n in self.over else self.z.read(n)

    def namelist(self):
        return self.z.namelist() + list(self.over)


if not isinstance(ZIP, _ZipOverride):
    ZIP = _ZipOverride(ZIP)
ZIP.over[SRC + 'blockstates/leaf_litter.json'] = ZIP.z.read(SRC + 'blockstates/leaf_litter.json').replace(b'segment_amount', b'flower_amount')
for n in ('leaf_litter', 'wildflowers', 'bush', 'firefly_bush', 'cactus_flower', 'short_dry_grass', 'tall_dry_grass'):
    auto(n)
for n, label in (('blue_egg', 'Blue Egg'), ('brown_egg', 'Brown Egg')):
    flat_item(n, label)
for mob in ('cow', 'pig', 'chicken'):
    for v in ('warm', 'cold'):
        data = ZIP.read(SRC + 'textures/entity/%s/%s_%s.png' % (mob, mob, v))
        if mob in ('cow', 'pig'):  # the modern 64x64 sheet: the 1.12 layout is its top half
            img = _Img.open(_io.BytesIO(data)).convert('RGBA')
            if img.size[1] == img.size[0]:
                img = img.crop((0, 0, img.size[0], img.size[1] // 2))
            data = _png(img)
        write('textures/entity/%s/%s_%s.png' % (mob, mob, v), data)
shapeless('wildflowers_dye', 1, [item('wildflowers')], result='dye')
recipes['wildflowers_dye']['result'] = {'item': 'minecraft:dye', 'data': 11}
shapeless('cactus_flower_dye', 1, [item('cactus_flower')], result='dye')
recipes['cactus_flower_dye']['result'] = {'item': 'minecraft:dye', 'data': 9}
sound('block.dry_grass.ambient', 'step/sand1', pitch=1.3, volume=0.4)

# ---------------------------------------------------------------- 1.21.9 The Copper Age
def _colorize(img, rgb, keep=0.25):
    """Recolour a texture to a tint, keeping its shading (for 1.12-layout copper chests and horse armour)."""
    img = img.convert('RGBA')
    px = img.load()
    for y in range(img.size[1]):
        for x in range(img.size[0]):
            r, g, b, a = px[x, y]
            if a == 0:
                continue
            l = (r * 0.3 + g * 0.59 + b * 0.11) / 255.0
            l = min(1.0, l * 1.35)
            px[x, y] = tuple(int(min(255, c * l * (1 - keep) + o * keep)) for c, o in zip(rgb, (r, g, b))) + (a,)
    return img


COPPER_TINTS = [(224, 128, 92), (178, 136, 110), (110, 168, 128), (82, 170, 146)]
CSTAGE = ['', 'exposed_', 'weathered_', 'oxidized_']
CSUFFIX = ['', '_exposed', '_weathered', '_oxidized']
_base_chest = _Img.open(os.path.join(MC, 'textures/entity/chest/normal.png'))
_base_double = _Img.open(os.path.join(MC, 'textures/entity/chest/normal_double.png'))
for i in range(4):
    write('textures/entity/chest/copper%s.png' % CSUFFIX[i], _png(_colorize(_base_chest, COPPER_TINTS[i], 0.08)))
    write('textures/entity/chest/copper%s_double.png' % CSUFFIX[i], _png(_colorize(_base_double, COPPER_TINTS[i], 0.08)))
_horse = _Img.open(os.path.join(MC, 'textures/entity/horse/armor/horse_armor_iron.png'))
write('textures/entity/horse/armor/horse_armor_copper.png', _png(_colorize(_horse, COPPER_TINTS[0], 0.1)))
write('textures/entity/horse/armor/horse_armor_netherite.png', _png(_colorize(_horse, (74, 64, 72), 0.05)))
write('textures/models/armor/copper_layer_1.png', ZIP.read(SRC + 'textures/entity/equipment/humanoid/copper.png'))
write('textures/models/armor/copper_layer_2.png', ZIP.read(SRC + 'textures/entity/equipment/humanoid_leggings/copper.png'))
for st in ('', '_exposed', '_weathered', '_oxidized'):
    write('textures/entity/copper_golem/copper_golem%s.png' % st, ZIP.read(SRC + 'textures/entity/copper_golem/copper_golem%s.png' % st))
conv('copper_torch')
conv('copper_wall_torch')
states('copper_torch', {'facing=up': {'model': 'copper_torch'}, 'facing=east': {'model': 'copper_wall_torch'}, 'facing=south': {'model': 'copper_wall_torch', 'y': 90},
                        'facing=west': {'model': 'copper_wall_torch', 'y': 180}, 'facing=north': {'model': 'copper_wall_torch', 'y': 270}})
auto_item('copper_torch')
tile_name('copper_torch', 'Copper Torch')
for wx in ('', 'waxed_'):
    for i, st in enumerate(CSTAGE):
        auto(wx + st + 'copper_lantern', keep=('hanging',), fixed={'waterlogged': 'false'})
        auto(wx + st + 'copper_bars', fixed={'waterlogged': 'false'})
        auto(wx + st + 'copper_chain', keep=('axis',), fixed={'waterlogged': 'false'})
        n = wx + st + 'copper_chest'
        conv(st + 'copper_chest')
        write('blockstates/%s.json' % n, {'variants': {'facing=%s' % f: {'model': st + 'copper_chest'} for f in ('north', 'south', 'west', 'east')}})
        write('models/item/%s.json' % n, {'parent': 'item/chest'})
        tile_name(n, nice(n))
for w in ('oak', 'spruce', 'birch', 'jungle', 'acacia', 'dark_oak', 'mangrove', 'cherry', 'pale_oak', 'bamboo', 'crimson', 'warped'):
    n = w + '_shelf'
    conv(n)
    conv(n + '_unpowered')
    mp = []
    for f, y in (('north', 0), ('east', 90), ('south', 180), ('west', 270)):
        for m in (n, n + '_unpowered'):
            a = {'model': m}
            if y:
                a['y'] = y
            mp.append({'apply': a, 'when': {'facing': f}})
    write('blockstates/%s.json' % n, {'multipart': mp})
    auto_item(n)
    tile_name(n, nice(n))
    stripped = {'bamboo': 'stripped_bamboo_block', 'crimson': 'stripped_crimson_stem', 'warped': 'stripped_warped_stem'}.get(w, 'stripped_%s_log' % w)
    recipe(n, shaped(n, 6, ['###', '   ', '###'], {'#': item(stripped)}, 'shelf'))
for n in ('copper_sword', 'copper_shovel', 'copper_pickaxe', 'copper_axe', 'copper_hoe', 'copper_helmet', 'copper_chestplate', 'copper_leggings', 'copper_boots',
          'copper_horse_armor', 'copper_nugget'):
    flat_item(n)
flat_item('netherite_horse_armor')
lang['entity.copper_golem.name'] = 'Copper Golem'
lang['container.copper_chest'] = 'Copper Chest'
for i, stg in enumerate(CSTAGE):  # copper golem statues (drawn by a block entity renderer; the model only gives break particles)
    n = stg + 'copper_golem_statue'
    write('models/block/%s.json' % n, {'textures': {'particle': 'blocks/' + (stg + 'copper' if stg else 'copper_block')}})
    write('blockstates/%s.json' % n, {'variants': {'facing=%s,pose=%d' % (f, p): {'model': n} for f in ('north', 'south', 'west', 'east') for p in range(4)}})
    write('models/item/%s.json' % n, {'parent': 'item/chest'})
    tile_name(n, nice(n))
lang['enchantment.lunge'] = 'Lunge'
cu = item('copper_ingot')
st = item('stick')
recipe('copper_sword', shaped('copper_sword', 1, ['C', 'C', 'S'], {'C': cu, 'S': st}))
recipe('copper_shovel', shaped('copper_shovel', 1, ['C', 'S', 'S'], {'C': cu, 'S': st}))
recipe('copper_pickaxe', shaped('copper_pickaxe', 1, ['CCC', ' S ', ' S '], {'C': cu, 'S': st}))
recipe('copper_axe', shaped('copper_axe', 1, ['CC', 'CS', ' S'], {'C': cu, 'S': st}))
recipe('copper_hoe', shaped('copper_hoe', 1, ['CC', ' S', ' S'], {'C': cu, 'S': st}))
recipe('copper_helmet', shaped('copper_helmet', 1, ['CCC', 'C C'], {'C': cu}))
recipe('copper_chestplate', shaped('copper_chestplate', 1, ['C C', 'CCC', 'CCC'], {'C': cu}))
recipe('copper_leggings', shaped('copper_leggings', 1, ['CCC', 'C C', 'C C'], {'C': cu}))
recipe('copper_boots', shaped('copper_boots', 1, ['C C', 'C C'], {'C': cu}))
recipe('copper_horse_armor', shaped('copper_horse_armor', 1, ['  C', 'CWC', 'CCC'], {'C': cu, 'W': item('wool', 32767)}))
shapeless('copper_nugget', 9, [cu])
recipe('copper_ingot_from_nuggets', shaped('copper_ingot', 1, ['###', '###', '###'], {'#': item('copper_nugget')}))
recipe('copper_torch', shaped('copper_torch', 4, ['N', 'C', 'S'], {'N': item('copper_nugget'), 'C': [item('coal', 0), item('coal', 1)], 'S': st}))
recipe('copper_lantern', shaped('copper_lantern', 1, ['NNN', 'NTN', 'NNN'], {'N': item('copper_nugget'), 'T': item('copper_torch')}))
recipe('copper_bars', shaped('copper_bars', 16, ['###', '###'], {'#': cu}))
recipe('copper_chain', shaped('copper_chain', 1, ['N', 'I', 'N'], {'N': item('copper_nugget'), 'I': cu}))
recipe('copper_chest', shaped('copper_chest', 1, ['CCC', 'CHC', 'CCC'], {'C': cu, 'H': item('chest')}))
for wx in ('waxed_',):
    for i, stg in enumerate(CSTAGE):
        for k in ('copper_lantern', 'copper_bars', 'copper_chain', 'copper_chest'):
            shapeless(wx + stg + k + '_from_honeycomb', 1, [item(stg + k), item('honeycomb')], result=wx + stg + k)
for n, f, p in (('entity.copper_golem.step', 'step/stone1', 1.6), ('entity.copper_golem.hurt', 'random/anvil_land', 1.8), ('entity.copper_golem.death', 'random/anvil_break', 1.6),
                ('entity.copper_golem.spawn', 'random/anvil_use', 1.5), ('entity.copper_golem.item_get', 'random/pop', 1.2), ('entity.copper_golem.item_drop', 'random/pop', 0.9),
                ('entity.copper_golem.item_no_drop', 'random/click', 0.6)):
    sound(n, f, pitch=p)
# ---------------------------------------------------------------- 1.21.6 Chase the Skies / 1.21.11 Mounts of Mayhem
auto('dried_ghast', keep=('facing', 'hydration'), fixed={'waterlogged': 'false'})
DYES = ['white', 'orange', 'magenta', 'light_blue', 'yellow', 'lime', 'pink', 'gray', 'light_gray', 'cyan', 'purple', 'blue', 'brown', 'green', 'red', 'black']
for i, c in enumerate(DYES):
    flat_item(c + '_harness', nice(c) + ' Harness')
    write('textures/entity/equipment/happy_ghast_body/%s_harness.png' % c, ZIP.read(SRC + 'textures/entity/equipment/happy_ghast_body/%s_harness.png' % c))
    recipe(c + '_harness', shaped(c + '_harness', 1, ['LLL', 'GWG'], {'L': item('leather'), 'G': item('glass'), 'W': item('wool', i)}, 'harness'))
for t in ('ghast/happy_ghast', 'ghast/happy_ghast_baby', 'nautilus/nautilus', 'nautilus/zombie_nautilus', 'camel/camel_husk'):
    write('textures/entity/%s.png' % t, ZIP.read(SRC + 'textures/entity/%s.png' % t))
for t in ('copper', 'iron', 'gold', 'diamond', 'netherite'):
    write('textures/entity/equipment/nautilus_body/%s.png' % t, ZIP.read(SRC + 'textures/entity/equipment/nautilus_body/%s.png' % t))
write('textures/entity/skeleton/parched.png', _png(_colorize(_Img.open(os.path.join(MC, 'textures/entity/skeleton/skeleton.png')), (226, 196, 142), 0.35)))
for d, desc, sub in (('tears', 'Amos Roddy - Tears', 'ward'), ('lava_chicken', 'Hyper Potions - Lava Chicken', 'chirp')):
    flat_item('music_disc_' + d, 'Music Disc')
    lang['item.record.%s.desc' % d] = desc
    sound('music_disc.' + d, 'records/' + sub, stream=True)
SPEAR_MAT = {'wooden': item('planks', 32767), 'stone': item('cobblestone'), 'copper': item('copper_ingot'), 'iron': item('iron_ingot'), 'golden': item('gold_ingot'),
             'diamond': item('diamond'), 'netherite': item('netherite_ingot')}
for t, m in SPEAR_MAT.items():
    flat_item(t + '_spear')
    recipe(t + '_spear', shaped(t + '_spear', 1, ['  M', ' S ', 'S  '], {'M': m, 'S': item('stick')}, 'spear'))
for t, m in (('copper', item('copper_ingot')), ('iron', item('iron_ingot')), ('golden', item('gold_ingot')), ('diamond', item('diamond')), ('netherite', item('netherite_ingot'))):
    flat_item(t + '_nautilus_armor')
    recipe(t + '_nautilus_armor', shaped(t + '_nautilus_armor', 1, ['M M', 'MMM', ' M '], {'M': m}, 'nautilus_armor'))
shapeless('netherite_horse_armor', 1, [item('diamond_horse_armor'), item('netherite_ingot')])
recipe('dried_ghast', shaped('dried_ghast', 1, ['###', '#T#', '###'], {'#': item('soul_sand'), 'T': item('ghast_tear')}))
for n, label in (('happy_ghast', 'Happy Ghast'), ('nautilus', 'Nautilus'), ('zombie_nautilus', 'Zombie Nautilus'), ('camel_husk', 'Camel Husk'), ('parched', 'Parched')):
    lang['entity.%s.name' % n] = label
for n, f, p in (('entity.happy_ghast.ambient', 'mob/ghast/moan1', 1.6), ('entity.happy_ghast.riding', 'mob/ghast/moan3', 1.8), ('entity.happy_ghast.hurt', 'mob/ghast/scream1', 1.6),
                ('entity.happy_ghast.death', 'mob/ghast/death', 1.5), ('entity.happy_ghast.equip', 'mob/horse/leather', 0.8), ('entity.happy_ghast.unequip', 'mob/sheep/shear', 1.0),
                ('entity.ghastling.spawn', 'mob/ghast/affectionate_scream', 2.0), ('block.dried_ghast.transition', 'liquid/splash', 1.4), ('item.spear.hit', 'game/player/attack/strong1', 0.9),
                ('entity.nautilus.ambient', 'mob/squid/ambient1', 1.3), ('entity.nautilus.hurt', 'mob/squid/hurt1', 1.3), ('entity.nautilus.death', 'mob/squid/death1', 1.3),
                ('entity.zombie_nautilus.ambient', 'mob/squid/ambient2', 0.7), ('entity.zombie_nautilus.hurt', 'mob/zombie/hurt1', 1.4), ('entity.zombie_nautilus.death', 'mob/zombie/death', 1.4),
                ('entity.parched.ambient', 'mob/skeleton/say2', 0.8), ('entity.parched.hurt', 'mob/skeleton/hurt2', 0.8), ('entity.parched.death', 'mob/skeleton/death', 0.8),
                ('entity.camel_husk.ambient', 'mob/zombie/say1', 0.6), ('entity.camel_husk.hurt', 'mob/zombie/hurt2', 0.6), ('entity.camel_husk.death', 'mob/zombie/death', 0.6)):
    sound(n, f, pitch=p)
# ---------------------------------------------------------------- 1.21.2 bundles
for c in [''] + DYES:
    n = (c + '_bundle') if c else 'bundle'
    t = tex(n, 'item', n)
    tf = tex(n + '_open_front', 'item', n + '_open_front')
    write('models/item/%s_filled.json' % n, {'parent': 'item/generated', 'textures': {'layer0': 'items/' + n + '_open_front'}})
    write('models/item/%s.json' % n, {'parent': 'item/generated', 'textures': {'layer0': t},
                                       'overrides': [{'predicate': {'filled': 1}, 'model': 'item/%s_filled' % n}]})
    item_name(n, nice(n))
    if c:
        shapeless(n, 1, [item('bundle'), item('dye', 15 - DYES.index(c))], group='bundle_dye')
recipe('bundle', shaped('bundle', 1, ['S', 'L'], {'S': item('string'), 'L': item('leather')}))
sound('item.bundle.insert', 'step/cloth1', pitch=1.2)
sound('item.bundle.remove_one', 'step/cloth2', pitch=1.0)
sound('item.bundle.drop_contents', 'step/cloth3', pitch=0.8)
save_sounds()

# ---------------------------------------------------------------- modern (1.21) menu widgets for Borealis' ModernUI
for n in ('button', 'button_highlighted', 'button_disabled', 'slider', 'slider_highlighted', 'slider_handle', 'slider_handle_highlighted',
          'text_field', 'text_field_highlighted', 'scroller', 'scroller_background', 'checkbox', 'checkbox_highlighted',
          'checkbox_selected', 'checkbox_selected_highlighted'):
    write('textures/gui/modern/%s.png' % n, ZIP.read(SRC + 'textures/gui/sprites/widget/%s.png' % n))
for n in ('header_separator', 'footer_separator', 'inworld_header_separator', 'inworld_footer_separator',
          'menu_list_background', 'inworld_menu_list_background', 'menu_background', 'inworld_menu_background'):
    write('textures/gui/modern/%s.png' % n, ZIP.read(SRC + 'textures/gui/%s.png' % n))
for n in ('language', 'accessibility', 'info', 'news', 'invite'):
    write('textures/gui/modern/icon_%s.png' % n, ZIP.read(SRC + 'textures/gui/sprites/icon/%s.png' % n))
write('textures/gui/modern/title_minecraft.png', ZIP.read(SRC + 'textures/gui/title/minecraft.png'))
write('textures/gui/modern/title_edition.png', ZIP.read(SRC + 'textures/gui/title/edition.png'))
