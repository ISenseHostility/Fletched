#!/usr/bin/env python3
"""Draws the mod's textures and writes the models, tags and texts that repeat for all 35 arrows.

    pip install pillow
    python art/make_assets.py
"""
import json
from itertools import product
from pathlib import Path

from PIL import Image

ROOT = Path(__file__).resolve().parent.parent
COMMON = ROOT / 'common/resources'
NEW_ITEMS = ROOT / 'versions/26.x/common/resources'  # Item definitions only exist in newer versions.
ASSETS = COMMON / 'assets/fletched'
DATA = COMMON / 'data'

TIPS = ['', 'torch', 'bouncy', 'growing']
SHAFTS = ['', 'blazing', 'diving']
TAILS = ['', 'straight', 'fetching']

# What goes in each slot. Tags are optional, because not every loader and version has the same ones.
PARTS = {
    'tips/plain': ['minecraft:flint'],
    'tips/torch': ['minecraft:coal', 'minecraft:charcoal'],
    'tips/bouncy': ['minecraft:slime_ball', '#c:slime_balls', '#c:slimeballs', '#forge:slimeballs'],
    'tips/growing': ['minecraft:bone_meal'],
    'shafts/plain': ['minecraft:stick', '#c:rods/wooden', '#c:wooden_rods', '#forge:rods/wooden'],
    'shafts/blazing': ['minecraft:blaze_rod', '#c:rods/blaze', '#c:blaze_rods', '#forge:rods/blaze'],
    'shafts/diving': ['minecraft:bamboo'],
    'tails/plain': ['minecraft:feather', '#c:feathers', '#forge:feathers'],
    'tails/straight': ['minecraft:phantom_membrane'],
    'tails/fetching': ['minecraft:string', '#c:strings', '#c:string', '#forge:string'],
}

COLORS = {
    # shafts
    'a': '#8a6233', 'b': '#5b3f1f', 'c': '#ffc63d', 'd': '#d9730f', 'e': '#7fa33a', 'f': '#4c6b24', 'g': '#a9c95a', 'h': '#fff0a0',
    # flint
    'k': '#23252b', 'l': '#4a4d57', 'm': '#767a86', 'n': '#a9adb8',
    # coal and its flame
    'o': '#17171b', 'p': '#34343c', 'q': '#5a5a66', 'r': '#ffe98a', 's': '#ffb52e', 't': '#ef6a1a',
    # slime
    'u': '#3f7a34', 'v': '#6fc05b', 'w': '#a5ea8f', 'x': '#4f9a42',
    # feather
    'F': '#f4f4ef', 'G': '#c9c9c6', 'H': '#8f908f',
    # phantom membrane
    'P': '#d6d3ec', 'Q': '#9a93c4', 'R': '#5d5689', 'S': '#8fe08a',
    # string
    'T': '#f2efe6', 'U': '#c4bda8', 'V': '#8d8570',
    # drops, colored by the potion
    '1': '#ffffff', '2': '#d0d0d0', '3': '#a0a0a0',
}

SHAFT_ITEM = """
................
................
................
...........A....
..........AB....
.........AB.....
........AB......
.......AB.......
......AB........
.....AB.........
....AB..........
...AB...........
..AB............
..B.............
................
................
"""

SHAFT_COLORS = {'': 'ab', 'blazing': 'cd', 'diving': 'ef'}
# Glowing specks on the blaze rod, joints on the bamboo.
SHAFT_MARKS = {'': [], 'blazing': [(10, 4, 'h'), (7, 7, 'h'), (4, 10, 'h')], 'diving': [(9, 5, 'g'), (10, 5, 'g'), (6, 8, 'g'), (7, 8, 'g'), (3, 11, 'g')]}

TIP_ITEMS = {
    '': """
................
..........lnnnn.
...........mmmk.
...........kmlk.
............klk.
.............kk.
""",
    'torch': """
.............r..
...........r.sr.
..........pstsr.
.........opqtst.
.........oppqp..
..........oopo..
...........oo...
""",
    'bouncy': """
................
..........uuuu..
.........uvwwvu.
.........uvvwvu.
.........uxvvvu.
.........uxxvvu.
..........uuuu..
""",
    'growing': """
...........gg.gg
............gef.
.............f..
..........lllfl.
.........lFFFfGl
.........lFFFGGl
.........lFGGGl.
..........llll..
""",
}

TAIL_ITEMS = {
    '': """
................
................
................
................
................
................
................
.....HF.........
...HFG..GH......
..HFG..GFH......
.HFG..GFH.......
.HG..GFH........
.H..GFH.........
...GFH..........
...HH...........
""",
    'straight': """
................
................
................
................
................
................
......RR........
....RPQ.........
..RPPQ..RR......
.RPPQ..QPR......
.RPS..QPPR......
.RQ..SPPR.......
.R..QPPR........
...QPRR.........
...RR...........
""",
    'fetching': """
................
................
................
................
................
................
................
.......T........
......TUT.......
.....UTVU.......
....TUTU........
...UTVU.........
..TUTU..........
.TVUU...........
TV.VT..TT.......
.TT..TTVVT......
""",
}

DROPS_ITEM = """
................
................
.........1......
........12......
.........3.1....
...........2.1..
.............21.
..........1..3..
.........12.....
..........3.....
"""

# The arrow in flight: 16 by 5 for the side, and 5 by 5 below it for the feathers seen from behind.
SHAFT_ENTITY = {'': 'abaabaabaaba', 'blazing': 'cchcdcchcdcc', 'diving': 'eegeeegeeege'}
TIP_ENTITY = {
    '': ['.kk.', '.nmk', 'lmnk', '.lmk', '.kk.'],
    'torch': ['.st.', 'ppsr', 'opts', 'opsr', '.st.'],
    'bouncy': ['uuu.', 'uwvu', 'uvvu', 'uxvu', 'uuu.'],
    'growing': ['.ll.', 'lFFe', 'FFfg', 'lFFe', '.ll.'],
}
TAIL_ENTITY = {
    '': ['FGFGH..', '.GFGH..', '.......', '.GFGH..', 'FGFGH..'],
    'straight': ['PPQQR..', 'QPPSQR.', '.......', 'QPPSQR.', 'PPQQR..'],
    'fetching': ['T..T...', '.TU.T..', 'TUTVTU.', '.TU.T..', 'T..T...'],
}
BACK_ENTITY = {
    '': ['..F..', '..G..', 'FGbGF', '..G..', '..F..'],
    'straight': ['..P..', '..Q..', 'PQbQP', '..Q..', '..P..'],
    'fetching': ['.T.T.', '..U..', 'TUbUT', '..U..', '.T.T.'],
}


def color(code):
    value = COLORS[code].lstrip('#')
    return tuple(int(value[i:i + 2], 16) for i in (0, 2, 4)) + (255,)


def draw(rows, size=(16, 16), at=(0, 0), swap=None, image=None):
    image = image or Image.new('RGBA', size)
    if isinstance(rows, str):
        rows = rows.strip('\n').split('\n')
    for y, row in enumerate(rows):
        for x, code in enumerate(row):
            code = (swap or {}).get(code, code)
            if code != '.':
                image.putpixel((at[0] + x, at[1] + y), color(code))
    return image


def save(image, path):
    path = ASSETS / 'textures' / f'{path}.png'
    path.parent.mkdir(parents=True, exist_ok=True)
    image.save(path, optimize=True)


def write(path, content):
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text(json.dumps(content, indent='\t', ensure_ascii=False) + '\n', encoding='utf-8')


def item_layers():
    layers = {}
    for name in SHAFTS:
        light, dark = SHAFT_COLORS[name]
        image = draw(SHAFT_ITEM, swap={'A': light, 'B': dark})
        for x, y, code in SHAFT_MARKS[name]:
            image.putpixel((x, y), color(code))
        layers['shaft_' + (name or 'plain')] = image
    for name in TIPS:
        layers['tip_' + (name or 'plain')] = draw(TIP_ITEMS[name])
    for name in TAILS:
        layers['tail_' + (name or 'plain')] = draw(TAIL_ITEMS[name])
    layers['drops'] = draw(DROPS_ITEM)
    return layers


def entity(tip, shaft, tail):
    image = Image.new('RGBA', (32, 32))
    draw([SHAFT_ENTITY[shaft]], at=(1, 2), image=image)
    draw(TAIL_ENTITY[tail], at=(0, 0), image=image)
    draw(TIP_ENTITY[tip], at=(12, 0), image=image)
    draw(BACK_ENTITY[tail], at=(0, 5), swap={'b': SHAFT_COLORS[shaft][1]}, image=image)
    return image


def rect(image, x, y, w, h, fill):
    image.paste(fill, (x, y, x + w, y + h))


def slot(image, x, y, size=16):
    """A sunken slot around an item at x, y."""
    border = (size - 16) // 2 + 1
    x, y, size = x - border, y - border, size + 2
    rect(image, x, y, size, size, (139, 139, 139, 255))
    rect(image, x, y, size - 1, 1, (55, 55, 55, 255))
    rect(image, x, y, 1, size - 1, (55, 55, 55, 255))
    rect(image, x + 1, y + size - 1, size - 1, 1, (255, 255, 255, 255))
    rect(image, x + size - 1, y + 1, 1, size - 1, (255, 255, 255, 255))


def ghost(rows, swap=None):
    """A faint, colorless version of something, for slots that are still empty."""
    image = draw(rows, swap=swap)
    out = Image.new('RGBA', image.size)
    for x, y in product(range(image.width), range(image.height)):
        r, g, b, a = image.getpixel((x, y))
        if a:
            light = (r * 3 + g * 6 + b) / 10
            shade = round(78 + light * 0.18)
            out.putpixel((x, y), (shade, shade, shade, 255))
    return out


FEATHER = """
................
...........FFF..
..........FFGFF.
.........FFGFFF.
........FFGFFF..
.......FFGFFFF..
......FFGFFFF...
.....FFGFFFF....
.....FGFFFF.....
....FGFFFF......
....GFFFF.......
...GFFF.........
...G............
..G.............
.G..............
................
"""
STICK = """
................
................
............AA..
...........AAB..
..........AAB...
.........AAB....
........AAB.....
.......AAB......
......AAB.......
.....AAB........
....AAB.........
...AAB..........
..AAB...........
..AB............
................
................
"""
FLINT = """
................
................
.......mm.......
......mnnm......
.....mnnmm......
.....mnmmml.....
....mnnmmml.....
....mnmmmlm.....
...mnnmmlmml....
...mnmmmlmml....
...mmmmlmmll....
...lmmlmmll.....
....llmmll......
......ll........
................
................
"""
POTION = """
................
......kkkk......
......kUUk......
......kFGk......
......kFGk......
.....kFGGGk.....
....kFGGGGGk....
...kFGGGGGGGk...
...kmmmmmmmmk...
...knmmmmmmmk...
...knmmmmmmmk...
...kmmmmmmmmk...
....kmmmmmmk....
.....kkkkkk.....
................
................
"""


def gui():
    image = Image.new('RGBA', (256, 256))
    w, h = 176, 166
    rect(image, 0, 0, w, h, (0, 0, 0, 255))
    rect(image, 1, 1, w - 2, h - 2, (198, 198, 198, 255))
    rect(image, 1, 1, w - 3, 2, (255, 255, 255, 255))
    rect(image, 1, 1, 2, h - 3, (255, 255, 255, 255))
    rect(image, 2, h - 3, w - 3, 2, (85, 85, 85, 255))
    rect(image, w - 3, 2, 2, h - 3, (85, 85, 85, 255))
    for x, y in ((0, 0), (1, 0), (0, 1), (w - 1, 0), (w - 2, 0), (w - 1, 1), (0, h - 1), (1, h - 1), (0, h - 2), (w - 1, h - 1), (w - 2, h - 1), (w - 1, h - 2)):
        image.putpixel((x, y), (0, 0, 0, 0))
    for x, y in ((1, 1), (w - 2, 1), (1, h - 2), (w - 2, h - 2)):
        image.putpixel((x, y), (0, 0, 0, 255))

    # The parts lie on an arrow, in the order they have on it.
    wood, edge = (138, 98, 51, 255), (91, 63, 31, 255)
    rect(image, 11, 33, 91, 1, wood)
    rect(image, 11, 34, 91, 1, edge)
    for away in range(1, 7):
        for x in range(13 - away, 24 - away):
            shade = [(244, 244, 239, 255), (244, 244, 239, 255), (201, 201, 198, 255)][(x + away) % 3]
            if away == 6 or x == 13 - away:
                shade = (143, 144, 143, 255)
            image.putpixel((x, 33 - away), shade)
            image.putpixel((x, 34 + away), shade)
    for i in range(6):
        rect(image, 102 + i, 28 + i, 1, 12 - 2 * i, (74, 77, 87, 255) if i % 2 else (118, 122, 134, 255))
        image.putpixel((102 + i, 28 + i), (35, 37, 43, 255))
        image.putpixel((102 + i, 39 - i), (35, 37, 43, 255))
    # The potion goes on the tip.
    for y in range(44, 52, 3):
        rect(image, 87, y, 2, 2, (139, 139, 139, 255))
    # An arrow to the result, like on every other table.
    rect(image, 113, 33, 9, 3, (139, 139, 139, 255))
    for i in range(6):
        rect(image, 122 + i, 29 + i, 1, 11 - 2 * i, (139, 139, 139, 255))

    for x, y in ((26, 26), (53, 26), (80, 26), (80, 53)):
        slot(image, x, y)
    slot(image, 138, 26, 24)
    for row, column in product(range(3), range(9)):
        slot(image, 8 + column * 18, 84 + row * 18)
    for column in range(9):
        slot(image, 8 + column * 18, 142)

    for i, icon in enumerate([ghost(FEATHER), ghost(STICK, {'A': 'a', 'B': 'b'}), ghost(FLINT), ghost(POTION)]):
        image.paste(icon, (w, i * 16), icon)
    return image


def advancement(name, parent, icon, frame, criteria):
    """Something to do on the Adventure tab. Each criterion is a list of items, and you need to have had one of them."""
    write(DATA / f'fletched/advancement/adventure/{name}.json', {
        'parent': parent,
        'display': {
            # 1.20.1 looks for "item", and newer versions look for "id".
            'icon': {'item': f'fletched:{icon}', 'id': f'fletched:{icon}'},
            'title': {'translate': f'advancements.fletched.{name}.title'},
            'description': {'translate': f'advancements.fletched.{name}.description'},
            'frame': frame,
        },
        'criteria': {key: {'trigger': 'minecraft:inventory_changed', 'conditions': {'items': [{'items': items}]}} for key, items in criteria.items()},
    })


def main():
    for name, image in item_layers().items():
        save(image, f'item/{name}')
    save(gui(), 'gui/fletching_table')

    texts = {}
    names = []
    for tip, shaft, tail in product(TIPS, SHAFTS, TAILS):
        words = [word for word in (tail, shaft, tip) if word]
        name = '_'.join([*words, 'arrow'])
        save(entity(tip, shaft, tail), f'entity/{name}')
        if not words:
            continue
        names.append(f'fletched:{name}')
        texts[f'item.fletched.{name}'] = ' '.join(word.capitalize() for word in [*words, 'arrow'])
        layers = {f'layer{i}': f'fletched:item/{part}' for i, part in enumerate(
            [f"shaft_{shaft or 'plain'}", f"tail_{tail or 'plain'}", f"tip_{tip or 'plain'}"])}
        write(ASSETS / f'models/item/{name}.json', {
            'parent': 'minecraft:item/generated',
            'textures': layers,
            'overrides': [{'predicate': {'fletched:tipped': 1}, 'model': f'fletched:item/tipped/{name}'}],
        })
        write(ASSETS / f'models/item/tipped/{name}.json', {
            'parent': 'minecraft:item/generated',
            'textures': {**layers, 'layer3': 'fletched:item/drops'},
        })
        white = {'type': 'minecraft:constant', 'value': -1}
        write(NEW_ITEMS / f'assets/fletched/items/{name}.json', {'model': {
            'type': 'minecraft:condition',
            'property': 'minecraft:has_component',
            'component': 'minecraft:potion_contents',
            'on_true': {
                'type': 'minecraft:model',
                'model': f'fletched:item/tipped/{name}',
                'tints': [white, white, white, {'type': 'minecraft:potion', 'default': -13083194}],
            },
            'on_false': {'type': 'minecraft:model', 'model': f'fletched:item/{name}'},
        }})

    advancement('make_arrow', 'minecraft:adventure/root', 'straight_torch_arrow', 'task', {'arrow': names})
    advancement('make_every_arrow', 'fletched:adventure/make_arrow', 'fetching_diving_bouncy_arrow', 'goal', {name.split(':')[1]: [name] for name in names})

    texts.update({
        'advancements.fletched.make_arrow.title': 'Tail, Shaft, Tip',
        'advancements.fletched.make_arrow.description': 'Put together an arrow at a fletching table that does a job for you',
        'advancements.fletched.make_every_arrow.title': 'Every Job There Is',
        'advancements.fletched.make_every_arrow.description': f'Make all {len(names)} special arrows at a fletching table',
        'entity.fletched.arrow': 'Arrow',
        'fletched.effect.torch': 'Becomes a torch where it lands',
        'fletched.effect.bouncy': 'Bounces off walls',
        'fletched.effect.growing': 'Makes plants grow where it lands',
        'fletched.effect.blazing': 'Sets fire to what it hits',
        'fletched.effect.diving': "Water doesn't slow it down",
        'fletched.effect.straight': 'Flies dead straight',
        'fletched.effect.fetching': 'Brings back items and XP',
        'fletched.slot.tail': 'Tail',
        'fletched.slot.tail.feather': 'Feather: an ordinary arrow',
        'fletched.slot.tail.phantom_membrane': 'Phantom Membrane: dead straight',
        'fletched.slot.tail.string': 'String: fetches items and XP',
        'fletched.slot.shaft': 'Shaft',
        'fletched.slot.shaft.stick': 'Stick: an ordinary arrow',
        'fletched.slot.shaft.blaze_rod': 'Blaze Rod: starts fires',
        'fletched.slot.shaft.bamboo': "Bamboo: fast under water",
        'fletched.slot.tip': 'Tip',
        'fletched.slot.tip.flint': 'Flint: an ordinary arrow',
        'fletched.slot.tip.coal': 'Coal: lands as a torch',
        'fletched.slot.tip.slimeball': 'Slimeball: bounces off walls',
        'fletched.slot.tip.bone_meal': 'Bone Meal: makes plants grow',
        'fletched.slot.potion': 'Potion, if you like',
        'fletched.slot.potion.any': 'Tips all 8. You keep the bottle.',
    })
    write(ASSETS / 'lang/en_us.json', texts)

    write(DATA / 'minecraft/tags/item/arrows.json', {'values': names})
    write(DATA / 'minecraft/tags/entity_type/arrows.json', {'values': ['fletched:arrow']})
    write(DATA / 'fletched/tags/block/fletching_tables.json', {'values': ['minecraft:fletching_table']})
    for name, items in PARTS.items():
        write(DATA / f'fletched/tags/item/{name}.json', {
            'values': [{'id': item, 'required': False} if item.startswith('#') else item for item in items]})


if __name__ == '__main__':
    main()
