"""1.12 texture name -> modern (1.13+) texture name, for blocks and items.

Used by tools/convert_pack.py, and to generate PackRenames.java (the same
table used by the in-game pack importer). Run directly to print coverage:
  python3 tools/texture_renames.py <names.json>
"""
import json
import sys

COLORS = ['white', 'orange', 'magenta', 'light_blue', 'yellow', 'lime', 'pink', 'gray', 'silver', 'cyan', 'purple',
          'blue', 'brown', 'green', 'red', 'black']
WOODS = {'oak': 'oak', 'spruce': 'spruce', 'birch': 'birch', 'jungle': 'jungle', 'acacia': 'acacia', 'big_oak': 'dark_oak'}


def col(c):
    return 'light_gray' if c == 'silver' else c


BLOCK = {
    'anvil_base': 'anvil', 'anvil_top_damaged_0': 'anvil_top', 'anvil_top_damaged_1': 'chipped_anvil_top',
    'anvil_top_damaged_2': 'damaged_anvil_top', 'brick': 'bricks', 'cobblestone_mossy': 'mossy_cobblestone',
    'comparator_off': 'comparator', 'deadbush': 'dead_bush', 'dirt_podzol_side': 'podzol_side', 'dirt_podzol_top': 'podzol_top',
    'dispenser_front_horizontal': 'dispenser_front', 'dropper_front_horizontal': 'dropper_front', 'end_bricks': 'end_stone_bricks',
    'endframe_eye': 'end_portal_frame_eye', 'endframe_side': 'end_portal_frame_side', 'endframe_top': 'end_portal_frame_top',
    'farmland_dry': 'farmland', 'farmland_wet': 'farmland_moist', 'fire_layer_0': 'fire_0', 'fire_layer_1': 'fire_1',
    'furnace_front_off': 'furnace_front', 'flower_allium': 'allium', 'flower_blue_orchid': 'blue_orchid',
    'flower_dandelion': 'dandelion', 'flower_houstonia': 'azure_bluet', 'flower_oxeye_daisy': 'oxeye_daisy',
    'flower_rose': 'poppy', 'flower_paeonia': 'peony_top', 'hardened_clay': 'terracotta', 'grass_top': 'grass_block_top',
    'grass_side': 'grass_block_side', 'grass_side_overlay': 'grass_block_side_overlay', 'grass_side_snowed': 'grass_block_snow',
    'grass_path_side': 'dirt_path_side', 'grass_path_top': 'dirt_path_top', 'ice_packed': 'packed_ice',
    'iron_trapdoor': 'iron_trapdoor', 'trapdoor': 'oak_trapdoor', 'leaves_big_oak': 'dark_oak_leaves',
    'log_big_oak': 'dark_oak_log', 'log_big_oak_top': 'dark_oak_log_top', 'planks_big_oak': 'dark_oak_planks',
    'sapling_roofed_oak': 'dark_oak_sapling', 'sapling_oak': 'oak_sapling', 'magma': 'magma', 'mob_spawner': 'spawner',
    'mushroom_block_inside': 'mushroom_block_inside', 'mushroom_block_skin_brown': 'brown_mushroom_block',
    'mushroom_block_skin_red': 'red_mushroom_block', 'mushroom_block_skin_stem': 'mushroom_stem', 'mushroom_brown': 'brown_mushroom',
    'mushroom_red': 'red_mushroom', 'mycelium_side': 'mycelium_side', 'nether_brick': 'nether_bricks', 'netherrack': 'netherrack',
    'noteblock': 'note_block', 'piston_top_normal': 'piston_top', 'portal': 'nether_portal', 'prismarine_dark': 'dark_prismarine',
    'prismarine_rough': 'prismarine', 'pumpkin_face_off': 'carved_pumpkin', 'pumpkin_face_on': 'jack_o_lantern',
    'quartz_block_chiseled': 'chiseled_quartz_block', 'quartz_block_chiseled_top': 'chiseled_quartz_block_top',
    'quartz_block_lines': 'quartz_pillar', 'quartz_block_lines_top': 'quartz_pillar_top', 'quartz_ore': 'nether_quartz_ore',
    'rail_activator': 'activator_rail', 'rail_activator_powered': 'activator_rail_on', 'rail_detector': 'detector_rail',
    'rail_detector_powered': 'detector_rail_on', 'rail_golden': 'powered_rail', 'rail_golden_powered': 'powered_rail_on',
    'rail_normal': 'rail', 'rail_normal_turned': 'rail_corner', 'red_nether_brick': 'red_nether_bricks', 'red_sand': 'red_sand',
    'red_sandstone_carved': 'chiseled_red_sandstone', 'red_sandstone_normal': 'red_sandstone', 'red_sandstone_smooth': 'cut_red_sandstone',
    'redstone_dust_cross': 'redstone_dust_dot', 'redstone_dust_line': 'redstone_dust_line0', 'redstone_lamp_off': 'redstone_lamp',
    'redstone_torch_on': 'redstone_torch', 'reeds': 'sugar_cane', 'repeater_off': 'repeater', 'sandstone_carved': 'chiseled_sandstone',
    'sandstone_normal': 'sandstone', 'sandstone_smooth': 'cut_sandstone', 'slime': 'slime_block', 'snow': 'snow',
    'sponge_wet': 'wet_sponge', 'stone_andesite': 'andesite', 'stone_andesite_smooth': 'polished_andesite', 'stone_diorite': 'diorite',
    'stone_diorite_smooth': 'polished_diorite', 'stone_granite': 'granite', 'stone_granite_smooth': 'polished_granite',
    'stone_slab_side': 'smooth_stone_slab_side', 'stone_slab_top': 'smooth_stone', 'stonebrick': 'stone_bricks',
    'stonebrick_carved': 'chiseled_stone_bricks', 'stonebrick_cracked': 'cracked_stone_bricks', 'stonebrick_mossy': 'mossy_stone_bricks',
    'tallgrass': 'short_grass', 'torch_on': 'torch', 'trip_wire': 'tripwire', 'trip_wire_source': 'tripwire_hook',
    'waterlily': 'lily_pad', 'web': 'cobweb', 'melon_stem_connected': 'attached_melon_stem', 'melon_stem_disconnected': 'melon_stem',
    'pumpkin_stem_connected': 'attached_pumpkin_stem', 'pumpkin_stem_disconnected': 'pumpkin_stem', 'cauldron_water': 'water_still',
    'command_block_back': 'command_block_back', 'chain_command_block_back': 'chain_command_block_back', 'itemframe_background': 'item_frame',
    'daylight_detector_inverted_top': 'daylight_detector_inverted_top', 'enchanting_table_bottom': 'enchanting_table_bottom',
    'hay_block_side': 'hay_block_side', 'hay_block_top': 'hay_block_top', 'jukebox_side': 'jukebox_side',
    'slime_block': 'slime_block', 'structure_block': 'structure_block', 'frosted_ice_0': 'frosted_ice_0',
    'cactus_bottom': 'cactus_bottom', 'chorus_flower_dead': 'chorus_flower_dead', 'end_rod': 'end_rod',
    'purpur_pillar': 'purpur_pillar', 'purpur_pillar_top': 'purpur_pillar_top', 'glass_pane_top': 'glass_pane_top',
    'water_flow': 'water_flow', 'lava_flow': 'lava_flow', 'destroy_stage_0': 'destroy_stage_0',
    'observer_back_lit': 'observer_back_on', 'purpur_pillar': 'purpur_pillar_side', 'quartz_block_lines': 'quartz_pillar_side',
}

ITEM = {
    'apple_golden': 'golden_apple', 'beef_cooked': 'cooked_beef', 'beef_raw': 'beef', 'book_enchanted': 'enchanted_book',
    'book_normal': 'book', 'book_writable': 'writable_book', 'book_written': 'written_book', 'bow_standby': 'bow',
    'broken_elytra': 'broken_elytra', 'bucket_empty': 'bucket', 'bucket_lava': 'lava_bucket', 'bucket_milk': 'milk_bucket',
    'bucket_water': 'water_bucket', 'carrot_golden': 'golden_carrot', 'chicken_cooked': 'cooked_chicken', 'chicken_raw': 'chicken',
    'chorus_fruit_popped': 'popped_chorus_fruit', 'door_acacia': 'acacia_door', 'door_birch': 'birch_door',
    'door_dark_oak': 'dark_oak_door', 'door_iron': 'iron_door', 'door_jungle': 'jungle_door', 'door_spruce': 'spruce_door',
    'door_wood': 'oak_door', 'dye_powder_black': 'ink_sac', 'dye_powder_blue': 'lapis_lazuli', 'dye_powder_brown': 'cocoa_beans',
    'dye_powder_white': 'bone_meal', 'fireball': 'fire_charge', 'fireworks': 'firework_rocket', 'fireworks_charge': 'firework_star',
    'fireworks_charge_overlay': 'firework_star_overlay', 'fish_clownfish_raw': 'tropical_fish', 'fish_cod_cooked': 'cooked_cod',
    'fish_cod_raw': 'cod', 'fish_pufferfish_raw': 'pufferfish', 'fish_salmon_cooked': 'cooked_salmon', 'fish_salmon_raw': 'salmon',
    'fishing_rod_uncast': 'fishing_rod', 'gold_axe': 'golden_axe', 'gold_boots': 'golden_boots', 'gold_chestplate': 'golden_chestplate',
    'gold_helmet': 'golden_helmet', 'gold_hoe': 'golden_hoe', 'gold_horse_armor': 'golden_horse_armor', 'gold_leggings': 'golden_leggings',
    'gold_pickaxe': 'golden_pickaxe', 'gold_shovel': 'golden_shovel', 'gold_sword': 'golden_sword', 'map_empty': 'map',
    'map_filled': 'filled_map', 'map_filled_markings': 'filled_map_markings', 'melon': 'melon_slice', 'melon_speckled': 'glistering_melon_slice',
    'minecart_chest': 'chest_minecart', 'minecart_command_block': 'command_block_minecart', 'minecart_furnace': 'furnace_minecart',
    'minecart_hopper': 'hopper_minecart', 'minecart_normal': 'minecart', 'minecart_tnt': 'tnt_minecart', 'mutton_cooked': 'cooked_mutton',
    'mutton_raw': 'mutton', 'netherbrick': 'nether_brick', 'porkchop_cooked': 'cooked_porkchop', 'porkchop_raw': 'porkchop',
    'potato_baked': 'baked_potato', 'potato_poisonous': 'poisonous_potato', 'potion_bottle_drinkable': 'potion',
    'potion_bottle_empty': 'glass_bottle', 'potion_bottle_lingering': 'lingering_potion', 'potion_bottle_splash': 'splash_potion',
    'rabbit_cooked': 'cooked_rabbit', 'rabbit_raw': 'rabbit', 'redstone_dust': 'redstone', 'reeds': 'sugar_cane',
    'seeds_melon': 'melon_seeds', 'seeds_pumpkin': 'pumpkin_seeds', 'seeds_wheat': 'wheat_seeds', 'sign': 'oak_sign', 'slimeball': 'slime_ball',
    'spider_eye_fermented': 'fermented_spider_eye', 'totem': 'totem_of_undying', 'wood_axe': 'wooden_axe', 'wood_hoe': 'wooden_hoe',
    'wood_pickaxe': 'wooden_pickaxe', 'wood_shovel': 'wooden_shovel', 'wood_sword': 'wooden_sword', 'wooden_armorstand': 'armor_stand',
    'broken_elytra': 'elytra_broken',
    'bc_mace': 'mace',
    'bc_netherite_sword': 'netherite_sword',
    'bc_netherite_pickaxe': 'netherite_pickaxe',
    'bc_netherite_axe': 'netherite_axe',
    'bc_netherite_shovel': 'netherite_shovel',
    'bc_netherite_hoe': 'netherite_hoe',
    'bc_netherite_helmet': 'netherite_helmet',
    'bc_netherite_chestplate': 'netherite_chestplate',
    'bc_netherite_leggings': 'netherite_leggings',
    'bc_netherite_boots': 'netherite_boots',
    'bc_crossbow_standby': 'crossbow_standby', 'bc_crossbow_pulling_0': 'crossbow_pulling_0', 'bc_crossbow_pulling_1': 'crossbow_pulling_1',
    'bc_crossbow_pulling_2': 'crossbow_pulling_2', 'bc_crossbow_arrow': 'crossbow_arrow', 'bc_crossbow_firework': 'crossbow_firework',
}
for c in COLORS:
    ITEM['dye_powder_' + c] = ITEM.get('dye_powder_' + c, col(c) + '_dye')
for d in ('11', '13', 'blocks', 'cat', 'chirp', 'far', 'mall', 'mellohi', 'stal', 'strad', 'wait', 'ward'):
    ITEM['record_' + d] = 'music_disc_' + d


def block_candidates(o):
    if o in BLOCK:
        yield BLOCK[o]
    yield o
    for pre, fmt in (('concrete_powder_', '{}_concrete_powder'), ('concrete_', '{}_concrete'), ('glass_pane_top_', '{}_stained_glass_pane_top'),
                     ('glass_', '{}_stained_glass'), ('glazed_terracotta_', '{}_glazed_terracotta'),
                     ('hardened_clay_stained_', '{}_terracotta'), ('wool_colored_', '{}_wool'), ('shulker_top_', '{}_shulker_box')):
        if o.startswith(pre) and o[len(pre):] in COLORS:
            yield fmt.format(col(o[len(pre):]))
    if o.startswith('door_'):
        parts = o.split('_')
        wood = '_'.join(parts[1:-1])
        pos = {'lower': 'bottom', 'upper': 'top'}.get(parts[-1], parts[-1])
        yield ('oak' if wood == 'wood' else wood) + '_door_' + pos
    if o.startswith('double_plant_'):
        rest = o[len('double_plant_'):]
        kind, part = rest.rsplit('_', 1)
        kind = {'fern': 'large_fern', 'grass': 'tall_grass', 'paeonia': 'peony', 'rose': 'rose_bush', 'syringa': 'lilac'}.get(kind, kind)
        yield kind + '_' + part
    if o.startswith('flower_tulip_'):
        yield o[len('flower_tulip_'):] + '_tulip'
    for crop in ('beetroots', 'carrots', 'potatoes', 'wheat', 'cocoa', 'nether_wart'):
        if o.startswith(crop + '_stage_'):
            yield crop + '_stage' + o[len(crop + '_stage_'):]
    for w, nw in WOODS.items():
        for kind in ('planks', 'log', 'leaves', 'sapling'):
            if o == kind + '_' + w:
                yield nw + '_' + kind
            if o == kind + '_' + w + '_top':
                yield nw + '_' + kind + '_top'
        if o == 'door_' + w:
            yield nw + '_door'
    if o.startswith('log_') and o.endswith('_top'):
        yield o[4:-4] + '_log_top'
    if o.startswith('repeater_') or o.startswith('comparator_'):
        yield o
    if o.endswith('_off'):
        yield o[:-4]
    if o.endswith('_on'):
        yield o[:-3] + '_on'
    yield o.replace('_stage_', '_stage')


def item_candidates(o):
    if o in ITEM:
        yield ITEM[o]
    yield o
    if o.startswith('spawn_egg'):
        yield 'pig_spawn_egg'


def build(new_blocks, new_items, old_blocks, old_items):
    nb, ni = set(new_blocks), set(new_items)
    bmap, imap = {}, {}
    for o in old_blocks:
        for c in block_candidates(o):
            if c in nb:
                bmap[o] = c
                break
    for o in old_items:
        for c in item_candidates(o):
            if c in ni:
                imap[o] = c
                break
            if c in nb:  # some 1.12 item textures are block textures now (e.g. sugar cane)
                imap[o] = 'block:' + c
                break
    return bmap, imap


if __name__ == '__main__':
    d = json.load(open(sys.argv[1]))
    b, i = build(d['new']['block'], d['new']['item'], d['old']['blocks'], d['old']['items'])
    mb = [o for o in d['old']['blocks'] if o not in b]
    mi = [o for o in d['old']['items'] if o not in i]
    print('blocks', len(b), '/', len(d['old']['blocks']), 'missing:', ' '.join(mb))
    print('items', len(i), '/', len(d['old']['items']), 'missing:', ' '.join(mi))
