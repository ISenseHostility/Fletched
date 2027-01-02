#!/usr/bin/env python3
"""Plays the real game with the finished jar from dist/, the way a person would: with the mouse and the keyboard.

    python3 scripts/client_test.py <fabric|forge|neoforge> <minecraft version> [--work folder]

Installs the game with its loader into the work folder (kept for next time), and joins a server with the same jar. What
happened is checked on the server's console, and the screenshots are in <work>/screens. Needs Linux with Xvfb, xdotool,
ImageMagick and Pillow, and the same Java as smoke_test.py.
"""
import argparse
import concurrent.futures
import fcntl
import hashlib
import io
import json
import os
import pathlib
import re
import shutil
import signal
import subprocess
import sys
import threading
import time
import urllib.request
import uuid
import zipfile

from PIL import Image, ImageChops

from smoke_test import FABRIC_LOADER, NAMES, NOTHING_GROWS, ROOT, Server, complaints, find_jar, find_target, free_port, java_home, loader_version, prepare

MANIFEST = 'https://piston-meta.mojang.com/mc/game/version_manifest_v2.json'
PLAYER = 'Fletcher'
# The window, and how big the game draws its menus in it.
WIDTH, HEIGHT, SCALE = 1280, 720, 2
OPTIONS = {
    'guiScale': SCALE, 'onboardAccessibility': 'false', 'skipMultiplayerWarning': 'true', 'joinedFirstServer': 'true', 'tutorialStep': 'none',
    'pauseOnLostFocus': 'false', 'soundCategory_master': '0.0', 'narrator': 0, 'renderDistance': 4, 'simulationDistance': 5, 'maxFps': 30,
    'rawMouseInput': 'false', 'fullscreen': 'false', 'graphicsMode': 0, 'enableVsync': 'false', 'chatVisibility': 2, 'toggleSprint': 'false',
}


# Installing the game. What the versions have in common is shared, so a second loader doesn't download it all again.

def fetch(url, path, sha1=None):
    if path.exists() and (not sha1 or hashlib.sha1(path.read_bytes()).hexdigest() == sha1):
        return path
    path.parent.mkdir(parents=True, exist_ok=True)
    for attempt in range(5):
        try:
            request = urllib.request.Request(url, headers={'User-Agent': 'fletched-client-test'})
            with urllib.request.urlopen(request, timeout=60) as response:
                data = response.read()
            if sha1 and hashlib.sha1(data).hexdigest() != sha1:
                raise OSError('it arrived damaged')
            part = path.with_name(f'{path.name}.{os.getpid()}-{threading.get_ident()}.part')
            part.write_bytes(data)
            part.rename(path)
            return path
        except OSError as error:
            print(f'  download of {path.name} failed ({error}), trying again', flush=True)
            time.sleep(4 * (attempt + 1))
    raise SystemExit(f'could not download {url}')


def allowed(thing):
    """Whether the rules of a library or an argument let it be used here."""
    ok = not thing.get('rules')
    for rule in thing.get('rules', ()):
        system, features = rule.get('os', {}), rule.get('features', {})
        if system.get('name', 'linux') == 'linux' and system.get('arch', 'x86_64') == 'x86_64' and 'versionRange' not in system \
                and all(key in ('has_custom_resolution', 'is_quick_play_multiplayer') for key in features):
            ok = rule['action'] == 'allow'
    return ok


def maven_path(name):
    name, _, kind = name.partition('@')
    group, artifact, version, *classifier = name.split(':')
    return f'{group.replace(".", "/")}/{artifact}/{version}/{"-".join([artifact, version, *classifier])}.{kind or "jar"}'


def install_client(loader, minecraft, version, home, java):
    """Puts the game into the launcher's folder. Returns what is needed to start it."""
    entry = next(v for v in json.loads(urllib.request.urlopen(MANIFEST, timeout=60).read())['versions'] if v['id'] == minecraft)
    game = json.loads(fetch(entry['url'], home / f'versions/{minecraft}/{minecraft}.json', entry['sha1']).read_text())
    client = fetch(game['downloads']['client']['url'], home / f'versions/{minecraft}/{minecraft}.jar', game['downloads']['client']['sha1'])

    if loader == 'fabric':
        profile = json.loads(fetch(f'https://meta.fabricmc.net/v2/versions/loader/{minecraft}/{FABRIC_LOADER}/profile/json',
                                   home / f'versions/fabric-{minecraft}.json').read_text())
    else:
        if loader == 'forge':
            url = f'https://maven.minecraftforge.net/net/minecraftforge/forge/{minecraft}-{version}/forge-{minecraft}-{version}-installer.jar'
        elif minecraft == '1.20.1':
            url = f'https://maven.neoforged.net/releases/net/neoforged/forge/{version}/forge-{version}-installer.jar'
        else:
            url = f'https://maven.neoforged.net/releases/net/neoforged/neoforge/{version}/neoforge-{version}-installer.jar'
        installer = fetch(url, home / f'installers/{loader}-{version}.jar')
        profile = json.loads(zipfile.ZipFile(installer).read('version.json'))
        done = home / f'installers/{loader}-{version}.done'
        (home / 'launcher_profiles.json').write_text('{"profiles":{}}')
        if not done.exists():
            with open(home / 'running', 'w') as running:
                # Wait until no game is running. Forge and NeoForge 1.20.1 share a jar, and a game crashes when it's replaced.
                fcntl.flock(running, fcntl.LOCK_EX)
                for attempt in range(4):
                    result = subprocess.run([java / 'bin' / 'java', '-jar', installer, '--installClient', home], cwd=home / 'installers', capture_output=True, text=True)
                    if result.returncode == 0:
                        done.touch()
                        break
                    print(f'  install failed, trying again: {result.stdout[-200:]!r}', flush=True)
                    time.sleep(5)
        if not done.exists():
            raise SystemExit('could not install the game')

    downloads, classpath, seen = [], [], set()
    for library in profile['libraries'] + game['libraries']:
        name = library['name'].split('@')[0].split(':')
        if not allowed(library) or (key := (name[0], name[1], *name[3:])) in seen:
            continue
        seen.add(key)
        artifact = library.get('downloads', {}).get('artifact')
        path = home / 'libraries' / (artifact['path'] if artifact else maven_path(library['name']))
        if artifact and artifact['url']:
            downloads.append((artifact['url'], path, artifact['sha1']))
        elif not artifact:
            downloads.append((library['url'] + maven_path(library['name']), path, library.get('sha1')))
        classpath.append(path)
    index = json.loads(fetch(game['assetIndex']['url'], home / f'assets/indexes/{game["assetIndex"]["id"]}.json', game['assetIndex']['sha1']).read_text())
    for asset in index['objects'].values():
        place = f'{asset["hash"][:2]}/{asset["hash"]}'
        path = home / 'assets/objects' / place
        if not path.exists():
            downloads.append((f'https://resources.download.minecraft.net/{place}', path, asset['hash']))
    with concurrent.futures.ThreadPoolExecutor(24) as pool:
        list(pool.map(lambda download: fetch(*download), downloads))
    # The loaders look for the game's jar under their own name.
    jar = home / 'versions' / profile['id'] / f'{profile["id"]}.jar'
    if not jar.exists():
        jar.parent.mkdir(parents=True, exist_ok=True)
        shutil.copy(client, jar)
    return game, profile, [*classpath, jar]


def start_command(game, profile, classpath, home, folder, java, address):
    values = {
        'auth_player_name': PLAYER, 'version_name': profile['id'], 'game_directory': folder, 'assets_root': home / 'assets',
        'assets_index_name': game['assetIndex']['id'], 'auth_uuid': uuid.uuid3(uuid.NAMESPACE_DNS, PLAYER).hex, 'auth_access_token': '0',
        'clientid': '0', 'auth_xuid': '0', 'user_type': 'legacy', 'version_type': 'release', 'user_properties': '{}',
        'resolution_width': WIDTH, 'resolution_height': HEIGHT, 'quickPlayMultiplayer': address,
        'natives_directory': folder / 'natives', 'launcher_name': 'fletched-client-test', 'launcher_version': '1',
        'classpath': os.pathsep.join(map(str, classpath)), 'classpath_separator': os.pathsep, 'library_directory': home / 'libraries',
    }

    def fill(kind):
        for source in (game, profile):
            for argument in source['arguments'].get(kind, ()):
                if isinstance(argument, str):
                    argument = {'value': argument}
                if allowed(argument):
                    texts = argument['value'] if isinstance(argument['value'], list) else [argument['value']]
                    yield from (re.sub(r'\$\{(\w+)\}', lambda found: str(values[found.group(1)]), text) for text in texts)

    return [java / 'bin' / 'java', '-Xmx2G', *fill('jvm'), profile['mainClass'], *fill('game')]


class Game:
    """The running game, on a screen of its own."""

    def __init__(self, command, folder, screens, java):
        self.screens, self.shots = screens, 0
        self.screen = subprocess.Popen(['Xvfb', '-displayfd', '1', '-screen', '0', f'{WIDTH}x{HEIGHT}x24', '-nolisten', 'tcp'],
                                       stdout=subprocess.PIPE, stderr=subprocess.DEVNULL, text=True)
        self.env = dict(os.environ, DISPLAY=f':{self.screen.stdout.readline().strip()}', LIBGL_ALWAYS_SOFTWARE='1', SDL_VIDEO_FORCE_EGL='1',
                        SDL_VIDEODRIVER='x11', JAVA_HOME=str(java))
        self.log = open(folder / 'client.log', 'w+', errors='replace')
        self.process = subprocess.Popen([str(c) for c in command], cwd=folder, env=self.env, stdout=self.log, stderr=subprocess.STDOUT, start_new_session=True)

    def tool(self, *arguments):
        subprocess.run(['xdotool', *map(str, arguments)], env=self.env, check=True, capture_output=True)

    def focus(self):
        """There is no window manager here to do it."""
        found = subprocess.run(['xdotool', 'search', '--onlyvisible', '--name', 'Minecraft'], env=self.env, capture_output=True, text=True).stdout.split()
        if found:
            self.tool('windowfocus', found[-1])

    def look(self):
        """What is on the screen now."""
        data = subprocess.run(['import', '-silent', '-window', 'root', 'ppm:-'], env=self.env, check=True, capture_output=True).stdout
        return Image.open(io.BytesIO(data)).convert('RGB')

    def shot(self, name):
        self.shots += 1
        self.look().save(self.screens / f'{self.shots:02}-{name}.png')

    def point(self, x, y):
        """At a spot, in the size the game draws its menus in."""
        # A little wiggle, because the game only looks where the mouse is when it moves.
        self.tool('mousemove', x * SCALE - 2, y * SCALE)
        time.sleep(0.1)
        self.tool('mousemove', x * SCALE, y * SCALE)
        time.sleep(0.2)

    def click(self, x, y, shift=False):
        self.point(x, y)
        if shift:
            self.tool('keydown', 'Shift_L')
            time.sleep(0.15)
        self.press()
        if shift:
            # The game looks whether shift is down when it gets to the click, which takes a slow machine a while.
            time.sleep(0.5)
            self.tool('keyup', 'Shift_L')
        time.sleep(0.3)

    def press(self, button=1, seconds=0.1):
        self.tool('mousedown', button)
        time.sleep(seconds)
        self.tool('mouseup', button)

    def key(self, name):
        self.tool('keydown', name)
        time.sleep(0.1)
        self.tool('keyup', name)

    def lines(self):
        self.log.flush()
        return pathlib.Path(self.log.name).read_text(errors='replace').splitlines()

    def stop(self):
        self.process.terminate()
        try:
            self.process.wait(20)
        except subprocess.TimeoutExpired:
            self.process.kill()
        self.screen.terminate()
        self.screen.wait()


class Play:
    LEFT, TOP = (WIDTH // SCALE - 176) // 2, (HEIGHT // SCALE - 166) // 2
    TAIL, TIP, POTION, RESULT = (26, 26), (80, 26), (80, 53), (138, 26)

    def __init__(self, server, game, minecraft):
        self.server, self.game, self.old, self.passed, self.failed = server, game, minecraft == '1.20.1', 0, []

    def report(self, what, ok):
        print(f'  {"ok  " if ok else "FAIL"} {what}', flush=True)
        self.passed += bool(ok)
        if not ok:
            self.failed.append(what)
            self.game.shot('FAILED')
        return ok

    def wait(self, condition, seconds=20):
        end = time.time() + seconds
        while not (ok := condition()) and time.time() < end:
            time.sleep(0.2)
        return ok

    def expect(self, what, condition, seconds=20):
        return self.report(what, self.wait(condition, seconds))

    def slot(self, spot):
        return self.LEFT + spot[0] + 8, self.TOP + spot[1] + 8

    def hotbar(self, column):
        return self.slot((8 + column * 18, 142))

    def count(self, item, potion=None):
        """How many of an item the player has, which is what clearing none of them says."""
        if potion:
            item += f'{{Potion:"minecraft:{potion}"}}' if self.old else f'[minecraft:potion_contents={{potion:"minecraft:{potion}"}}]'
        found = re.search(rf'Found (\d+) matching item', ''.join(self.server.run(f'clear {PLAYER} {item} 0')))
        return int(found.group(1)) if found else 0

    def earned(self, advancement):
        return self.server.check(f'if entity @a[advancements={{fletched:adventure/{advancement}=true}}]')

    def give(self, *items, first=0):
        """Fills the inventory with exactly these. The first nine are at the bottom of the screen."""
        self.server.run(f'clear {PLAYER}', *(
            f'item replace entity {PLAYER} {f"hotbar.{i}" if i < 9 else f"inventory.{i - 9}"} with {item}' for i, item in enumerate(items, first)))

    def potion(self, item, potion):
        return f'{item}{{Potion:"minecraft:{potion}"}}' if self.old else f'{item}[minecraft:potion_contents={{potion:"minecraft:{potion}"}}]'

    def is_open(self, width=176, height=166):
        """Whether a menu of this size is on the screen, by the light line along its top and the grey just below it."""
        image, left, top = self.game.look(), (WIDTH // SCALE - width) // 2, (HEIGHT // SCALE - height) // 2
        spots = [image.getpixel(((left + x) * SCALE, (top + y) * SCALE)) for x in (60, 100, 150) for y in (1, 4)]
        return all(max(spot) - min(spot) < 12 and min(spot) > 180 for spot in spots)

    def open(self, how, what, **size):
        """Tries again if the game was still busy."""
        for _ in range(4):
            how()
            if self.wait(lambda: self.is_open(**size), 5):
                return self.report(what, True)
        return self.report(what, False)

    def close(self):
        for _ in range(4):
            self.game.key('Escape')
            if self.wait(lambda: not self.is_open(), 5):
                return
        self.report('the menu closes', False)

    def hint(self, spot, name):
        """Whether something shows up when the mouse is over an empty slot."""
        self.game.point(self.LEFT - 60, self.TOP + 20)
        time.sleep(0.4)
        before = self.game.look()
        self.game.point(*self.slot(spot))

        def changed():
            difference = ImageChops.difference(before, self.game.look()).convert('L').point(lambda value: 255 if value > 40 else 0)
            box = difference.getbbox()
            return box and box[2] - box[0] > 150 and box[3] - box[1] > 40
        ok = self.wait(changed, 10)
        self.game.shot(name)
        return ok

    def craft(self, parts, make=None, count=0, look=False):
        """Fills the table from the bottom row of the inventory, and takes what it makes."""
        self.give(*parts)
        if not self.open(lambda: self.game.press(3), 'right-clicking opens the table'):
            return
        if look:
            self.game.shot('empty-table')
            self.report('an empty tail slot says what fits', self.hint(self.TAIL, 'hint-tail'))
            self.report('and the one for the tip', self.hint(self.TIP, 'hint-tip'))
            self.report('and so does the one for the potion', self.hint(self.POTION, 'hint-potion'))
        for column in range(len(parts)):
            self.game.click(*self.hotbar(column), shift=True)
        self.expect('shift-click puts everything on the table', lambda: not any(self.count(part.split('{')[0].split('[')[0].split(' ')[0]) for part in parts))
        if not make:
            return
        self.game.point(*self.slot(self.RESULT))
        time.sleep(0.5)
        self.game.shot(f'made-{make.split(":")[1]}')
        self.game.click(*self.slot(self.RESULT), shift=True)
        self.expect(f'and it makes {count} of {make}', lambda: self.count(make) == count)

    def shoot(self, pitch):
        self.server.run(f'tp {PLAYER} 4.5 100 12.5 -90 {pitch}')
        time.sleep(0.7)
        self.game.press(3, 2)

    def run(self):
        s, game = self.server, self.game
        s.run('forceload add 0 0 47 24', 'fill 0 99 0 47 99 24 stone', 'fill 0 100 0 47 112 24 air', 'fill 20 100 0 20 108 24 stone', 'time set 6000',
              'setblock 6 100 12 fletching_table', f'gamemode survival {PLAYER}', f'tp {PLAYER} 4.5 100 12.5 -90 29')
        time.sleep(2)
        game.focus()
        # Click once, in case the window only starts listening then.
        game.tool('mousemove', WIDTH // 2, HEIGHT // 2)

        torch, fetching, growing = 'fletched:straight_torch_arrow', 'fletched:fetching_arrow', 'fletched:straight_growing_arrow'
        s.run(f'advancement revoke {PLAYER} everything')
        self.craft(['phantom_membrane', 'stick', 'coal', self.potion('potion', 'poison')], torch, 8, look=True)
        self.report('with the potion on all of them', self.count(torch, 'poison') == 8)
        self.report('and the bottle comes back', self.count('glass_bottle') == 1)
        self.expect('it earns an advancement', lambda: self.earned('make_arrow'))
        self.report('but not the one for every arrow', not self.earned('make_every_arrow'))
        self.close()
        self.craft(['string 2', 'stick 2', 'flint 2'], fetching, 16)
        self.close()
        self.craft(['phantom_membrane', 'stick', 'bone_meal'], growing, 8)
        self.close()
        self.craft(['bamboo 3'])
        self.close()
        self.expect('what is left on the table comes back', lambda: self.count('bamboo') == 3)
        s.run('setblock 6 100 12 air')

        self.give('bow', f'{torch} 8')
        self.shoot(0)
        self.expect('a Straight Torch Arrow puts a torch on the wall', lambda: s.check('if block 19 101 12 wall_torch'))
        self.expect('and is used up', lambda: self.count(torch) == 7 and s.check('unless entity @e[type=fletched:arrow]'))
        game.shot('torch-on-the-wall')

        s.run(*NOTHING_GROWS, 'fill 10 99 9 19 99 15 farmland[moisture=7]', 'fill 10 100 9 19 100 15 wheat')
        self.give('bow', f'{growing} 8')
        # Into the field, 10 blocks away. Nobody shoots precisely, so any plant will do.
        self.shoot(9.2)
        self.expect('a Straight Growing Arrow is used up in a field', lambda: self.count(growing) == 7 and s.check('unless entity @e[type=fletched:arrow]'))
        game.shot('grown')
        found = re.search(r'filled (\d+) block', ''.join(s.run('fill 10 100 9 19 100 15 air replace wheat[age=0]')))
        self.report('and makes one plant grow', found and int(found.group(1)) == 10 * 7 - 1)
        s.run('fill 10 100 9 19 100 15 air', 'fill 10 99 9 19 99 15 stone', 'kill @e[type=item]')

        self.give('bow', f'{fetching} 8')
        s.run('summon item 14.5 100.2 12.5 {Item:{id:"minecraft:diamond",%s}}' % ('Count:3b' if self.old else 'count:3'))
        self.wait(lambda: s.check('if entity @e[type=item,nbt={OnGround:1b}]'))
        self.shoot(9.5)
        self.expect('a Fetching Arrow brings back what lies on the ground', lambda: self.count('diamond') == 3)
        self.expect('and comes back itself', lambda: self.count(fetching) == 8 and s.check('unless entity @e[type=fletched:arrow]'))

        names = json.loads((ROOT / 'common/resources/data/minecraft/tags/item/arrows.json').read_text())['values']
        s.run(f'tp {PLAYER} 4.5 100 12.5 -90 0', *(
            f'summon fletched:arrow 8 {102.6 - i // 6 * 0.45} {10.7 + i % 6 * 0.7} '
            f'{{NoGravity:1b,Motion:[0.0d,0.0d,0.01d],item:{{id:"{name}",{"Count:1b" if self.old else "count:1"}}}}}' for i, name in enumerate(names)))
        time.sleep(1)
        game.shot('in-the-air')
        s.run('kill @e[type=fletched:arrow]')

        self.give(*names)
        self.expect('every arrow there is earns the other advancement', lambda: self.earned('make_every_arrow'))
        if self.open(lambda: game.key('l'), 'the advancements open', width=252, height=140):
            time.sleep(0.5)
            game.shot('advancements')
            game.key('Escape')
            time.sleep(0.5)
        if self.open(lambda: game.key('e'), 'the inventory opens'):
            game.point(*self.hotbar(4))
            time.sleep(0.5)
            game.shot('all-items')
            self.give(*(self.potion(name, 'poison') for name in names))
            time.sleep(0.5)
            game.shot('all-tipped')
            self.close()

        s.run(f'clear {PLAYER}', f'gamemode creative {PLAYER}')
        time.sleep(1)
        size = {'width': 195, 'height': 136}
        left, top = (WIDTH // SCALE - 195) // 2, (HEIGHT // SCALE - 136) // 2
        if self.open(lambda: game.key('e'), 'the creative inventory opens', **size):
            game.click(left + 40, top + 136 + 10)
            for i in range(3):
                time.sleep(0.5)
                game.shot(f'creative-{i + 1}')
                game.point(left + 80, top + 60)
                for _ in range(4):
                    game.press(5)
                    time.sleep(0.1)
            game.click(left + 195 - 14, top - 12)
            time.sleep(0.5)
            game.tool('type', '--delay', '60', 'fetching diving bouncy')
            time.sleep(1)
            game.click(left + 9 + 8, top + 18 + 8)
            game.click(left + 9 + 8, top + 112 + 8)
            game.shot('creative-search')
            self.expect('and has the arrows', lambda: self.count('fletched:fetching_diving_bouncy_arrow') > 0)
            game.key('Escape')


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument('loader', choices=NAMES)
    parser.add_argument('minecraft')
    parser.add_argument('--work', default=str(ROOT / 'build' / 'client'))
    args = parser.parse_args()
    # So that the game and the server are stopped as well.
    signal.signal(signal.SIGTERM, lambda *_: sys.exit(1))
    started = time.time()
    work, pair = pathlib.Path(args.work).resolve(), f'{args.loader}-{args.minecraft}'
    target, version = find_target(args.loader, args.minecraft), loader_version(args.loader, args.minecraft)
    jar, java = find_jar(target), java_home(target['java'])
    print(f'{NAMES[args.loader]} {args.minecraft} ({version}) with {jar.name}', flush=True)

    home, folder, screens = work / 'launcher', work / 'games' / pair, work / 'screens' / pair
    for path in (home / 'installers', folder / 'config', screens):
        path.mkdir(parents=True, exist_ok=True)
    for old in screens.glob('*.png'):
        old.unlink()
    with open(home / 'lock', 'w') as lock:
        # One at a time, because the loaders' installers write to the same folder.
        fcntl.flock(lock, fcntl.LOCK_EX)
        installed = install_client(args.loader, args.minecraft, version, home, java)
        # Kept until this script ends, so that nothing is replaced under the game.
        running = open(home / 'running', 'w')
        fcntl.flock(running, fcntl.LOCK_SH)
    port = free_port()
    command, _ = prepare(args.loader, args.minecraft, version, work / 'servers' / pair, jar, port)
    shutil.rmtree(work / 'servers' / pair / 'world', ignore_errors=True)
    shutil.rmtree(folder / 'mods', ignore_errors=True)
    shutil.copytree(work / 'servers' / pair / 'mods', folder / 'mods')
    (folder / 'options.txt').write_text(''.join(f'{key}:{value}\n' for key, value in OPTIONS.items()))
    (folder / 'config' / 'fml.toml').write_text('earlyWindowControl = false\n')

    server, game = Server(command, work / 'servers' / pair, java), None
    play = Play(server, None, args.minecraft)
    try:
        server.wait_for(r'Done \(', 240)
        game = play.game = Game(start_command(*installed, home, folder, java, f'127.0.0.1:{port}'), folder, screens, java)
        server.wait_for(rf'{PLAYER} joined the game', 240)
        play.run()
    except (TimeoutError, OSError, subprocess.CalledProcessError) as error:
        play.failed.append(str(error))
        print(f'  FAIL {error}')
        if game:
            game.shot('FAILED')
            print('\n'.join(game.lines()[-25:]))
    finally:
        if game:
            game.stop()
        server.stop()
    trouble = complaints(server.lines + (game.lines() if game else []), work)
    play.report('no complaints about the mod in the logs', not trouble) if game and not trouble else play.failed.extend(trouble[:1])
    for line in trouble[:8]:
        print('      ' + line[:220])
    print(f'{NAMES[args.loader]} {args.minecraft}: {play.passed} passed, {len(play.failed)} failed, in {time.time() - started:.0f} s. Screenshots: {screens}', flush=True)
    sys.exit(1 if play.failed else 0)


if __name__ == '__main__':
    main()
