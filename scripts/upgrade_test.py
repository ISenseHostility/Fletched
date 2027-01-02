#!/usr/bin/env python3
"""Fills worlds with the last release, opens them with the finished jars from dist/, and checks that everything is still there.

    python3 scripts/upgrade_test.py [fabric|forge|neoforge ...] [--only text] [--jobs 3] [--list]

Every world has a chest with every arrow and every potion, and the same arrows stuck in a block. Some stay on the same
Minecraft version, and some move to newer ones. The last release is the newest "published" one in releases.json, and is
built into build/last-release the first time. Uses the same servers as smoke_test.py, so don't run both at once.
"""
import argparse
import concurrent.futures
import fcntl
import json
import pathlib
import shutil
import subprocess
import sys
import threading
import time

from smoke_test import NAMES, ROOT, Server, Tests, complaints, find_jar, find_target, free_port, loader_version, prepare

RELEASES = json.loads((ROOT / 'releases.json').read_text())
VERSION, RELEASE = max(((v, r) for v, r in RELEASES.items() if r['status'] == 'published'), key=lambda pair: [int(n) for n in pair[0].split('.')])
# The ones the last release had. Newer ones can't be in a world from back then.
ARROWS = json.loads(subprocess.run(['git', 'show', f'{RELEASE["commit"]}:common/resources/data/minecraft/tags/item/arrows.json'],
                                   cwd=ROOT, check=True, capture_output=True, text=True).stdout)['values']
# Every potion with an effect that all versions have.
POTIONS = [f'minecraft:{potion}' for potion in '''
    night_vision long_night_vision invisibility long_invisibility leaping long_leaping strong_leaping fire_resistance long_fire_resistance
    swiftness long_swiftness strong_swiftness slowness long_slowness strong_slowness turtle_master long_turtle_master strong_turtle_master
    water_breathing long_water_breathing healing strong_healing harming strong_harming poison long_poison strong_poison
    regeneration long_regeneration strong_regeneration strength long_strength strong_strength weakness long_weakness
    luck slow_falling long_slow_falling'''.split()]
LIFE = 'life:-30000s'  # Arrows in a block vanish after a minute. These have some more time.


class Thing:
    """An arrow, and how each Minecraft version writes it."""

    def __init__(self, name, potion=None, effect=False, title=False):
        self.name, self.potion, self.effect, self.title = name, potion, effect, title

    def data(self, minecraft):
        """What makes it special, as SNBT parts."""
        old, parts = minecraft == '1.20.1', []
        if old:
            if self.potion:
                parts.append(f'Potion:"{self.potion}"')
            if self.effect:
                parts.append('CustomPotionEffects:[{Id:19,Amplifier:1b,Duration:400}],CustomPotionColor:255')
            if self.title:
                parts.append('''display:{Name:'{"text":"Old friend"}'}''')
            return parts
        contents = [f'potion:"{self.potion}"'] if self.potion else []
        if self.effect:
            contents.append('custom_effects:[{id:"minecraft:poison",amplifier:1b,duration:400}],custom_color:255')
        if contents:
            parts.append(('minecraft:potion_contents', '{%s}' % ','.join(contents)))
        if self.title:
            parts.append(('minecraft:custom_name', """'"Old friend"'""" if minecraft == '1.21.1' else '"Old friend"'))
        return parts

    def argument(self, minecraft):
        """For the item command."""
        data = self.data(minecraft)
        if not data:
            return self.name
        return self.name + ('{%s}' % ','.join(data) if minecraft == '1.20.1' else '[%s]' % ','.join(f'{key}={value}' for key, value in data))

    def stack(self, minecraft, count, bare=False):
        """For chests and entities."""
        data = [] if bare else self.data(minecraft)
        if minecraft == '1.20.1':
            return f'id:"{self.name}",Count:{count}b' + (',tag:{%s}' % ','.join(data) if data else '')
        return f'id:"{self.name}",count:{count}' + (',components:{%s}' % ','.join(f'"{key}":{value}' for key, value in data) if data else '')


# Each of these is one line in the result.
GROUPS = {
    'every arrow': [Thing(name) for name in ARROWS],
    'every arrow with a potion': [Thing(name, POTIONS[i]) for i, name in enumerate(ARROWS)],
    'every other potion': [Thing(ARROWS[i], potion) for i, potion in enumerate(POTIONS[len(ARROWS):])],
    'an arrow with effects of its own': [Thing('fletched:bouncy_arrow', effect=True), Thing('fletched:diving_arrow', 'minecraft:luck', effect=True)],
    'an arrow with a name': [Thing('fletched:straight_arrow', 'minecraft:poison', title=True)],
}


class World:
    """Everything is in two places, 500 blocks apart, so that one of them can be left alone for a while."""

    def __init__(self, tests, minecraft, x):
        self.tests, self.minecraft, self.x = tests, minecraft, x
        self.spots = [(group, thing) for group, things in GROUPS.items() for thing in things]

    def run(self, *commands):
        for i in range(0, len(commands), 40):
            self.tests.server.run(*commands[i:i + 40])

    def load(self):
        self.run(f'forceload add {self.x} 0 {self.x + 31} 15')

    def chest(self, i):
        return f'{self.x + 1 + i // 27 * 2} 100 1', i % 27

    def tag(self, i):
        return f'stuck-{self.x}-{i}'

    def fill(self):
        self.load()
        x, commands = self.x, []
        commands += [f'fill {x} 99 0 {x + 31} 99 15 stone', f'fill {x} 104 0 {x + 31} 104 15 stone']
        commands.append(f'setblock {x + 9} 100 1 fletching_table')
        commands += [f'setblock {self.chest(i)[0]} chest' for i in range(0, len(self.spots), 27)]
        for i, (_, thing) in enumerate(self.spots):
            chest, slot = self.chest(i)
            commands.append(f'item replace block {chest} container.{slot} with {thing.argument(self.minecraft)} 7')
            # Up into a ceiling, where torches stay arrows too. With its bounces used up, a bouncy one stays as well.
            commands.append(f'summon fletched:arrow {x + 1.5 + i % 15 * 2} 102.5 {4.5 + i // 15 * 2} {{Motion:[0d,1d,0d],pickup:1b,Bounces:6,{LIFE},'
                            f'Tags:["{self.tag(i)}"],item:{{{thing.stack(self.minecraft, 1)}}}}}')
        self.run(*commands)
        self.check('filled')

    def all_hold(self, conditions):
        """Asks everything at once, and returns which ones are true."""
        text = []
        for i in range(0, len(conditions), 40):
            text += self.tests.server.run(*(f'execute {condition} run say holds-{i + j}-' for j, condition in enumerate(conditions[i:i + 40])))
        text = ''.join(text)
        return [f'holds-{i}-' in text for i in range(len(conditions))]

    def check(self, when, stuck_potions=True):
        self.tests.expect(f'{when}: the table still counts as one', f'if block {self.x + 9} 100 1 #fletched:fletching_tables')
        for group in GROUPS:
            mine = [(i, thing) for i, (name, thing) in enumerate(self.spots) if name == group]
            chests, stuck = [], []
            for i, thing in mine:
                chest, slot = self.chest(i)
                where = f'data block {chest} Items[{{Slot:{slot}b'
                # Nothing may be left over either, or these arrows don't stack with new ones.
                clean = f'unless {where}}}].components."minecraft:custom_data"' if thing.data('1.21.1') else f'unless {where}}}].components unless {where}}}].tag'
                chests.append(f'if {where},{thing.stack(self.minecraft, 7)}}}] {clean}')
                stuck.append(f'if entity @e[tag={self.tag(i)},nbt={{inGround:1b,item:{{{thing.stack(self.minecraft, 1, not stuck_potions)}}}}}]')
            for place, conditions in (('in a chest', chests), ('stuck in a block', stuck)):
                end = time.time() + 10
                while not all(holds := self.all_hold(conditions)) and time.time() < end and ('chest' not in place or time.time() < end - 7):
                    time.sleep(0.5)
                self.tests.report(f'{when}: {group} {place}', all(holds))
                if not all(holds):
                    wrong = holds.index(False)
                    show = f'data get entity @e[tag={self.tag(mine[wrong][0])},limit=1] item' if 'stuck' in place else \
                        'data get block {} Items[{{Slot:{}b}}]'.format(*self.chest(mine[wrong][0]))
                    self.tests.say(f'      {holds.count(False)} of {len(holds)} are wrong, like {"".join(self.tests.server.run(show)[:1]).strip()[-260:]}')


class QuietTests(Tests):
    """Keeps its lines together, because several worlds are tested at once."""

    def __init__(self, minecraft):
        super().__init__(None, minecraft)
        self.text = []

    def say(self, line):
        self.text.append(line)

    def report(self, what, ok):
        self.say(f'  {"ok  " if ok else "FAIL"} {what}')
        self.passed += ok
        if not ok:
            self.failed.append(what)


def trips(loader):
    """Which way a world goes. Each step is a Minecraft version, with "old" if the last release still opens it there."""
    versions = list(json.loads((ROOT / 'scripts' / 'servers.json').read_text())[loader])
    newest, first = versions[-1], '1.20.1'
    # Not from one version to the next, but the first of every line.
    chain = [version for version in versions if version in (first, '1.21.1', '26.1', newest)]
    return [
        *([f'{version} old', version] for version in versions),
        [f'{first} old', *chain[1:]],
        [f'{first} old', newest],
        # Worlds that moved while they still had the last release.
        [f'{first} old', '1.21.1 old', '1.21.1', newest],
        [f'{first} old', f'{newest} old', newest],
    ]


def travel(loader, trip, folders, work):
    started = time.time()
    name = f'{NAMES[loader]} {" > ".join(trip)}'
    world = 'upgrade-' + '-'.join(trip).replace(' ', '')
    tests, before, moved = QuietTests(None), None, sum('old' in step for step in trip) > 1
    for number, step in enumerate(trip):
        minecraft, _, old = step.partition(' ')
        version, place = loader_version(loader, minecraft), work / f'{loader}-{minecraft}'
        place.mkdir(parents=True, exist_ok=True)
        with open(place / 'upgrade.lock', 'w') as lock:
            fcntl.flock(lock, fcntl.LOCK_EX)
            jar = find_jar(find_target(loader, minecraft), folders['old' if old else 'new'])
            command, java = prepare(loader, minecraft, version, place, jar, free_port(), world)
            if before != place:
                shutil.rmtree(place / world, ignore_errors=True)
                if before:
                    shutil.move(before / world, place / world)
            before = place
            server = tests.server = Server(command, place, java)
            tests.minecraft = minecraft
            near, far = World(tests, minecraft, 0), World(tests, minecraft, 512)
            try:
                server.wait_for(r'Done \(', 240)
                if number == 0:
                    near.fill()
                    far.fill()
                    far.run('forceload remove all')
                elif old:
                    near.load()
                    # It loads them once more, and that is where they lose what it doesn't know.
                    tests.expect(f'{step}: the world is there', 'if entity @e[tag=stuck-0-0]')
                else:
                    near.load()
                    far.load()
                    # What the last release saved again in a newer version is gone for good.
                    near.check(step, stuck_potions=not moved)
                    far.check(f'{step}, far away')
                server.run('save-all flush')
            except (TimeoutError, OSError) as error:
                tests.report(f'{step}: {error}', False)
                tests.say('\n'.join(server.lines[-15:]))
                break
            finally:
                server.stop()
            (place / f'{world}.log').write_text('\n'.join(server.lines))
            if not old:
                # Forge and NeoForge have changed what they call a mod's data pack, and say this about every mod.
                # Forge also numbers items again when a mod has more of them than before, and mentions each one that is new.
                trouble = [line for line in complaints(server.lines, place) if not line.endswith('Missing data pack mod:fletched')
                           and not ('Object did not get ID it asked for' in line and not any(f'Name: {name} ' in line for name in ARROWS))]
                tests.report(f'{step}: no complaints about the mod in the log', not trouble)
                for line in trouble[:5]:
                    tests.say('      ' + line[:220])
    if before and not tests.failed:
        shutil.rmtree(before / world, ignore_errors=True)
    return f'{name}: {tests.passed} passed, {len(tests.failed)} failed, in {time.time() - started:.0f} s', tests


def last_release():
    """Builds the jars of the last release, unless that was done before."""
    folder = ROOT / 'build' / 'last-release' / VERSION
    if not (folder / 'built').exists():
        print(f'building {VERSION} from {RELEASE["commit"]}', flush=True)
        shutil.rmtree(folder, ignore_errors=True)
        subprocess.run(['git', 'clone', '-q', str(ROOT), str(folder)], check=True)
        subprocess.run(['git', 'checkout', '-q', RELEASE['commit']], cwd=folder, check=True)
        subprocess.run(['./gradlew', '--max-workers=2', 'dist'], cwd=folder, check=True)
        subprocess.run(['./gradlew', '--stop'], cwd=folder, check=True)
        (folder / 'built').touch()
    return folder / 'dist'


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument('loaders', nargs='*', help='default: all of them')
    parser.add_argument('--only', help='only the ways with this in their name, for example "1.20.1 old > 26"')
    parser.add_argument('--list', action='store_true', help='only show which ways there are')
    parser.add_argument('--new', default=str(ROOT / 'dist'), help='the folder with the jars to test')
    parser.add_argument('--jobs', type=int, default=3)
    parser.add_argument('--work', default=str(ROOT / 'build' / 'smoke'))
    args = parser.parse_args()
    todo = [(loader, trip) for loader in args.loaders or NAMES for trip in trips(loader) if (args.only or '') in f'{NAMES[loader]} {" > ".join(trip)}']
    # The long ones first, and the loaders by turns, so that they don't wait for each other's servers.
    todo.sort(key=lambda way: -len(way[1]))
    if args.list or not todo:
        raise SystemExit('\n'.join(f'{NAMES[loader]} {" > ".join(trip)}' for loader, trip in todo) or 'nothing to do')
    folders, failed, lock = {'old': last_release(), 'new': args.new}, 0, threading.Lock()
    with concurrent.futures.ThreadPoolExecutor(args.jobs) as pool:
        for done in concurrent.futures.as_completed(pool.submit(travel, *way, folders, pathlib.Path(args.work).resolve()) for way in todo):
            result, tests = done.result()
            with lock:
                print('\n'.join([result, *(tests.text if tests.failed else ())]), flush=True)
                failed += bool(tests.failed)
    print(f'{len(todo) - failed} of {len(todo)} worlds are fine', flush=True)
    sys.exit(1 if failed else 0)


if __name__ == '__main__':
    main()
