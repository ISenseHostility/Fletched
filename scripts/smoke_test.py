#!/usr/bin/env python3
"""Plays through the mod's rules on a real server, with the finished jar from dist/ in its mods folder.

    python3 scripts/smoke_test.py <fabric|forge|neoforge> <minecraft version> [--loader-version x] [--work folder]

Installs the server into the work folder (kept for next time), then types vanilla commands into its console. Needs the
right Java for that Minecraft version, in JAVA_HOME_17_X64 / _21_ / _25_ (as on GitHub's runners) or JAVA_HOME.
"""
import argparse
import json
import os
import pathlib
import queue
import re
import shutil
import socket
import subprocess
import sys
import threading
import time
import urllib.request

ROOT = pathlib.Path(__file__).resolve().parent.parent
FABRIC_LOADER, FABRIC_INSTALLER = '0.20.1', '2.0.1'
NAMES = {'fabric': 'Fabric', 'forge': 'Forge', 'neoforge': 'NeoForge'}
ARROW = 'fletched:arrow'
# So that plants only grow because of an arrow. The rule has had two names, and the server only minds the one it doesn't know.
NOTHING_GROWS = ('gamerule randomTickSpeed 0', 'gamerule random_tick_speed 0')
# Ours to worry about if one of these shows up next to the mod's name.
TROUBLE = re.compile(r'ERROR|WARN|Exception|Couldn.t|Failed|Unknown', re.I)


def download(url, path):
    if path.exists():
        return path
    for attempt in range(5):
        try:
            # Forge's site turns away Python's default user agent.
            request = urllib.request.Request(url, headers={'User-Agent': 'fletched-smoke-test'})
            with urllib.request.urlopen(request, timeout=60) as response:
                part = path.with_suffix('.part')
                part.write_bytes(response.read())
                part.rename(path)
                return path
        except OSError as error:
            print(f'  download failed ({error}), trying again', flush=True)
            time.sleep(4 * (attempt + 1))
    raise SystemExit(f'could not download {url}')


def java_home(version):
    for home in (os.environ.get(f'JAVA_HOME_{version}_X64'), f'/usr/lib/jvm/java-{version}-openjdk-amd64', os.environ.get('JAVA_HOME')):
        if home and pathlib.Path(home, 'bin', 'java').exists():
            return pathlib.Path(home)
    raise SystemExit(f'Java {version} not found')


def install(loader, minecraft, version, work, java):
    """Returns the command that starts the server."""
    if loader == 'fabric':
        base = 'https://meta.fabricmc.net/v2/versions/loader'
        download(f'{base}/{minecraft}/{FABRIC_LOADER}/{FABRIC_INSTALLER}/server/jar', work / 'server-launch.jar')
        return [java / 'bin' / 'java', '-Xmx1500M', '-jar', 'server-launch.jar', 'nogui']
    if not (work / 'run.sh').exists():
        if loader == 'forge':
            url = f'https://maven.minecraftforge.net/net/minecraftforge/forge/{minecraft}-{version}/forge-{minecraft}-{version}-installer.jar'
        elif minecraft == '1.20.1':
            url = f'https://maven.neoforged.net/releases/net/neoforged/forge/{version}/forge-{version}-installer.jar'
        else:
            url = f'https://maven.neoforged.net/releases/net/neoforged/neoforge/{version}/neoforge-{version}-installer.jar'
        installer = download(url, work / 'installer.jar')
        for attempt in range(4):
            result = subprocess.run([java / 'bin' / 'java', '-jar', installer.name, '--installServer'], cwd=work, capture_output=True, text=True)
            if result.returncode == 0 and (work / 'run.sh').exists():
                break
            print(f'  install failed, trying again: {result.stdout[-200:]!r}', flush=True)
            time.sleep(5)
        else:
            raise SystemExit('could not install the server')
    (work / 'user_jvm_args.txt').write_text('-Xmx1500M\n')
    return ['bash', 'run.sh', 'nogui']


class Server:
    def __init__(self, command, work, java):
        env = dict(os.environ, JAVA_HOME=str(java), PATH=f'{java}/bin:{os.environ["PATH"]}')
        self.process = subprocess.Popen([str(c) for c in command], cwd=work, env=env, text=True, errors='replace', bufsize=1,
                                        stdin=subprocess.PIPE, stdout=subprocess.PIPE, stderr=subprocess.STDOUT, start_new_session=True)
        self.lines, self.fresh, self.count = [], queue.Queue(), 0
        threading.Thread(target=self.read, daemon=True).start()

    def read(self):
        for line in self.process.stdout:
            self.lines.append(line.rstrip())
            self.fresh.put(line)
        self.fresh.put(None)

    def wait_for(self, pattern, seconds):
        """Everything up to the first line that matches."""
        seen, end = [], time.time() + seconds
        while True:
            try:
                line = self.fresh.get(timeout=max(0.01, end - time.time()))
            except queue.Empty:
                raise TimeoutError(f'no {pattern!r} after {seconds} s') from None
            if line is None:
                raise TimeoutError(f'the server stopped while waiting for {pattern!r}')
            seen.append(line)
            if re.search(pattern, line):
                return seen

    def run(self, *commands):
        """Runs commands and returns what the server printed."""
        self.count += 1
        token = f'sync-{self.count}-'
        self.process.stdin.write('\n'.join(commands) + f'\nsay {token}\n')
        self.process.stdin.flush()
        return self.wait_for(token, 30)

    def check(self, condition):
        return any('yes-it-is' in line for line in self.run(f'execute {condition} run say yes-it-is'))

    def stop(self):
        if self.process.poll() is None:
            try:
                self.process.stdin.write('stop\n')
                self.process.stdin.flush()
                self.process.wait(60)
            except (OSError, subprocess.TimeoutExpired):
                self.process.kill()


class Tests:
    def __init__(self, server, minecraft):
        self.server, self.minecraft, self.failed, self.passed = server, minecraft, [], 0

    def expect(self, what, *conditions, seconds=15):
        """Passes as soon as all conditions hold."""
        end = time.time() + seconds
        while not (ok := all(self.server.check(c) for c in conditions)) and time.time() < end:
            time.sleep(0.1)
        self.report(what, ok)

    def stays(self, what, *conditions, seconds=1.5):
        """Passes only if the conditions keep holding for a while."""
        end = time.time() + seconds
        ok = True
        while ok and time.time() < end:
            ok = all(self.server.check(c) for c in conditions)
        self.report(what, ok)

    def report(self, what, ok):
        print(f'  {"ok  " if ok else "FAIL"} {what}', flush=True)
        self.passed += ok
        if not ok:
            self.failed.append(what)

    def item(self, name, potion=None):
        """An item the way this Minecraft version writes it."""
        if self.minecraft == '1.20.1':
            return f'{{id:"fletched:{name}",Count:1b' + (f',tag:{{Potion:"minecraft:{potion}"}}' if potion else '') + '}'
        return f'{{id:"fletched:{name}",count:1' + (f',components:{{"minecraft:potion_contents":{{potion:"minecraft:{potion}"}}}}' if potion else '') + '}'

    def shoot(self, name, x, y, z, motion, potion=None, tag='shot'):
        dx, dy, dz = motion
        self.server.run(f'summon {ARROW} {x} {y} {z} {{Motion:[{dx}d,{dy}d,{dz}d],item:{self.item(name, potion)},Tags:["{tag}"]}}')

    def dispense(self, name, x, y, z, facing='east'):
        stack = self.item(name).replace('{', '{Slot:0b,', 1)
        self.server.run(f'setblock {x} {y} {z} air', f'setblock {x} {y} {z} dispenser[facing={facing}]{{Items:[{stack}]}}')
        self.server.run(f'setblock {x} {y - 1} {z} redstone_block')

    def clear(self):
        self.server.run(f'kill @e[type={ARROW}]', 'kill @e[type=item]', 'kill @e[tag=target]', 'fill 0 100 0 47 112 24 air')

    def torches(self, *box):
        """Counts the torches in a box, and takes them away."""
        text = ''.join(self.server.run('fill {} {} {} {} {} {} air replace wall_torch'.format(*box)))
        found = re.search(r'filled (\d+) block', text)
        return int(found.group(1)) if found else 0

    def first_run(self):
        s = self.server
        arrow = f'@e[type={ARROW}'
        s.run('forceload add 0 0 111 24', 'fill 0 99 0 47 99 24 stone')
        s.run(*NOTHING_GROWS)
        self.clear()

        s.run('fill 9 100 2 9 110 14 stone')
        self.dispense('torch_arrow', 4, 103, 8)
        end = time.time() + 10
        while not (found := self.torches(8, 100, 2, 8, 110, 14)) and time.time() < end:
            time.sleep(0.1)
        self.report('a torch arrow from a dispenser puts a torch on the wall', found == 1)
        self.expect('and is gone', f'unless entity {arrow}]', 'unless entity @e[type=item]')
        self.shoot('torch_arrow', 5.5, 102.5, 8.5, (0, -1, 0))
        self.expect('on the floor it becomes a standing torch', 'if block 5 100 8 torch', f'unless entity {arrow}]')
        self.shoot('torch_arrow', 5.5, 102.5, 8.5, (0, -1, 0))
        self.expect('where a torch already is, it is just an arrow', f'if entity {arrow},nbt={{inGround:1b}}]', 'if block 5 100 8 torch')
        self.clear()
        s.run('setblock 5 99 8 stone', f'summon {ARROW} 5.5 102.5 8.5 {{Motion:[0d,-1d,0d],Owner:[I;1,2,3,4],item:{self.item("torch_arrow")}}}')
        self.expect('when whoever shot it has left, it is just an arrow', f'if entity {arrow},nbt={{inGround:1b}}]', 'if block 5 100 8 air')
        self.clear()
        s.run('fill 2 104 5 8 104 11 stone')
        self.shoot('torch_arrow', 5.5, 102.5, 8.5, (0, 1, 0))
        self.expect('in a ceiling it is just an arrow', f'if entity {arrow},nbt={{inGround:1b}}]', 'if block 5 103 8 air')
        self.clear()
        s.run('fill 2 100 5 8 100 11 stone', 'fill 3 100 6 7 100 10 water')
        self.shoot('torch_arrow', 5.5, 102.5, 8.5, (0, -1, 0))
        self.expect('under water it is just an arrow', f'if entity {arrow},nbt={{inGround:1b}}]', 'if block 5 100 8 water')

        self.clear()
        # Wheat drops off where it's dark, and it stays dark for a moment where a wall was. Nothing was built here before.
        s.run('fill 30 99 5 30 99 11 farmland[moisture=7]', 'fill 30 100 5 30 100 11 wheat')
        self.shoot('growing_arrow', 30.5, 102.5, 8.5, (0, -1, 0))
        self.expect('a growing arrow makes wheat grow', 'if block 30 100 8 wheat', 'unless block 30 100 8 wheat[age=0]')
        self.expect('and is gone', f'unless entity {arrow}]', 'unless entity @e[type=item]')
        self.report('and the wheat next to it stays the same', s.check('if block 30 100 7 wheat[age=0]') and s.check('if block 30 100 9 wheat[age=0]'))
        # Dispensers don't aim precisely, so there is wheat all around the spot it's aimed at.
        self.clear()
        s.run('fill 25 99 2 46 99 14 farmland[moisture=7]', 'fill 25 100 2 46 100 14 wheat')
        self.dispense('growing_arrow', 24, 103, 8)
        self.expect('one from a dispenser is used up in a field', 'if block 24 102 8 redstone_block', 'unless data block 24 103 8 Items[0]', f'unless entity {arrow}]')
        text = ''.join(s.run('fill 25 100 2 46 100 14 air replace wheat[age=0]'))
        found = re.search(r'filled (\d+) block', text)
        self.report('and makes one plant grow', bool(found) and int(found.group(1)) == 22 * 13 - 1)
        self.clear()
        s.run('fill 25 99 2 46 99 14 stone', 'setblock 30 99 8 farmland[moisture=7]', 'setblock 30 100 8 wheat',
              f'summon {ARROW} 30.5 102.5 8.5 {{Motion:[0d,-1d,0d],Owner:[I;1,2,3,4],item:{self.item("growing_arrow")}}}')
        self.expect('when whoever shot it has left, nothing grows', f'if entity {arrow},nbt={{inGround:1b}}]', 'if block 30 100 8 wheat[age=0]')
        self.clear()
        s.run('setblock 30 99 8 stone', 'fill 3 99 6 7 99 10 grass_block')
        self.shoot('growing_arrow', 5.5, 102.5, 8.5, (0, -1, 0))
        self.expect('grass grows too', 'unless block 5 100 8 air', f'unless entity {arrow}]')
        self.clear()
        s.run('setblock 5 100 8 oak_sapling')
        self.shoot('growing_arrow', 5.5, 102.5, 8.5, (0, -1, 0))
        self.expect('and a sapling uses up the arrow', f'unless entity {arrow}]', 'unless block 5 100 8 air')
        self.clear()
        s.run('fill 3 99 6 7 99 10 stone')
        self.shoot('growing_arrow', 5.5, 102.5, 8.5, (0, -1, 0))
        self.expect('on stone it is just an arrow', f'if entity {arrow},nbt={{inGround:1b}}]')
        self.clear()
        s.run('fill 2 100 5 8 101 11 stone', 'fill 3 100 6 7 101 10 water')
        self.shoot('diving_growing_arrow', 5.5, 103.5, 8.5, (0, -1, 0))
        self.expect('under water it makes seagrass grow', 'unless block 5 100 8 water', 'unless block 5 100 8 air', f'unless entity {arrow}]')

        self.clear()
        s.run('fill 9 100 2 9 110 14 stone', 'fill 2 100 2 2 110 14 stone')
        self.shoot('bouncy_arrow', 5.5, 106.5, 8.5, (2, 0, 0))
        self.expect('a bouncy arrow bounces', f'if entity {arrow},nbt={{Bounces:1}}]')
        self.expect('several times', f'unless entity {arrow},nbt={{Bounces:1}}]', f'if entity {arrow},nbt=!{{Bounces:0}}]')
        self.expect('and ends up stuck, between the walls', f'positioned 3 100 2 if entity {arrow},nbt={{inGround:1b}},dx=5,dy=10,dz=12]')
        self.clear()
        s.run('fill 9 100 2 9 110 14 stone', 'fill 2 100 2 2 110 14 stone')
        s.run('summon arrow 5.5 106.5 8.5 {Motion:[2d,0d,0d]}')
        self.expect('an ordinary arrow does not', 'if entity @e[type=arrow,nbt={inGround:1b}]')
        s.run('kill @e[type=arrow]')

        self.clear()
        s.run('fill 7 100 6 7 106 10 tnt')
        self.dispense('blazing_arrow', 4, 103, 8)
        self.expect('a blazing arrow lights TNT', 'if entity @e[type=tnt]')
        s.run('kill @e[type=tnt]')
        self.clear()
        s.run('fill 7 100 6 7 106 10 tnt')
        self.dispense('bouncy_arrow', 4, 103, 8)
        self.stays('and others do not', 'unless entity @e[type=tnt]')

        self.clear()
        # Dispensers don't aim precisely. From lower down, one arrow in a hundred or so hits the stone floor on the way.
        self.dispense('straight_arrow', 4, 109, 12)
        self.expect('a straight arrow is still in the air after 50 blocks', f'positioned 54 88 -8 if entity {arrow},dx=30,dy=40,dz=40,nbt={{NoGravity:1b}}]')
        self.expect('but it does come down', f'if entity {arrow}]', f'unless entity {arrow},nbt={{NoGravity:1b}}]')

        self.clear()
        s.run('fill 9 100 5 40 104 11 stone', 'fill 10 100 6 39 103 10 water')
        self.shoot('diving_arrow', 11.5, 103.5, 8.5, (2, 0.1, 0))
        self.expect('a diving arrow gets far under water', f'positioned 25 100 6 if entity {arrow},dx=16,dy=4,dz=4]')
        s.run(f'kill {arrow}]')
        self.shoot('bouncy_arrow', 11.5, 103.5, 8.5, (2, 0.1, 0))
        self.stays('and others do not', f'positioned 25 100 6 unless entity {arrow},dx=16,dy=4,dz=4]', seconds=2.5)

        self.clear()
        s.run('summon zombie 9.5 100 8.5 {NoAI:1b,Silent:1b,PersistenceRequired:1b,Tags:["target"]}')
        self.shoot('diving_arrow', 6.5, 101, 8.5, (2, 0, 0), potion='slowness')
        self.expect('an arrow is used up when it hits someone', f'unless entity {arrow}]', 'unless entity @e[tag=target,nbt={Health:20.0f}]')
        effects = 'ActiveEffects[0].Duration' if self.minecraft == '1.20.1' else 'active_effects[0].duration'
        found = re.search(r'entity data: (\d+)', ''.join(s.run(f'data get entity @e[tag=target,limit=1] {effects}')))
        # A potion of slowness lasts 1800 ticks.
        self.report('with a potion on it, they get an eighth of the effect', bool(found) and 100 < int(found.group(1)) <= 225)

        if self.minecraft != '1.20.1':
            self.old_potions()

        self.clear()
        s.run('setblock 5 100 8 stone')
        self.shoot('fetching_diving_bouncy_arrow', 5.5, 103.5, 8.5, (0, -0.2, 0), potion='poison', tag='kept')
        self.expect('without an owner, a fetching arrow stays where it is', 'if entity @e[tag=kept,nbt={inGround:1b}]')
        s.run('save-all flush')

    def old_potions(self):
        """In a world from 1.20.1, this is what the game leaves of an arrow with a potion. upgrade_test.py tries it with whole worlds."""
        s = self.server
        self.clear()
        potion = '{potion:"minecraft:long_poison"}'
        s.run('setblock 2 100 2 chest', 'item replace block 2 100 2 container.0 with fletched:torch_arrow[minecraft:custom_data={Potion:"minecraft:long_poison",Mine:1b}]')
        self.expect('an arrow from an old chest has its potion back', 'if data block 2 100 2 Items[{Slot:0b,components:{"minecraft:potion_contents":%s}}]' % potion)
        self.expect('and nothing else about it changes', 'if data block 2 100 2 Items[0].components."minecraft:custom_data".Mine',
                    'unless data block 2 100 2 Items[0].components."minecraft:custom_data".Potion')
        s.run('setblock 5 100 8 stone', f'summon {ARROW} 5.5 102.5 8.5 {{Motion:[0d,-0.5d,0d],Tags:["old"],'
              'item:{id:"fletched:diving_arrow",Count:1b,tag:{Potion:"minecraft:long_poison"}}}')
        self.expect('and so does one from an old block', 'if entity @e[tag=old,nbt={inGround:1b,item:{id:"fletched:diving_arrow",components:{"minecraft:potion_contents":%s}}}]' % potion)

    def second_run(self):
        self.expect('it is still there after a restart', 'if entity @e[tag=kept,nbt={inGround:1b}]')
        self.expect('and still the same arrow', 'if entity @e[tag=kept,nbt={item:%s}]' % self.item('fetching_diving_bouncy_arrow', 'poison'))


def complaints(log, work):
    """Lines where something went wrong with the mod. Paths don't count: the project's own folder is named after it."""
    lines = (line.replace(str(work.resolve()), '').replace(str(ROOT), '') for line in log)
    return [line for line in lines if 'fletched' in line.lower() and TROUBLE.search(line)]


def free_port():
    with socket.socket() as s:
        s.bind(('127.0.0.1', 0))
        return s.getsockname()[1]


def find_target(loader, minecraft):
    """The jar for this pair, as listed in targets.json."""
    return next(t for t in json.loads((ROOT / 'targets.json').read_text()) if minecraft in t['minecraft'] and NAMES[loader] in t['loaders'])


def loader_version(loader, minecraft):
    return json.loads((ROOT / 'scripts' / 'servers.json').read_text())[loader][minecraft]


def find_jar(target, folder=ROOT / 'dist'):
    jars = sorted(pathlib.Path(folder).glob(f'fletched-{target["name"]}-*.jar'))
    if len(jars) != 1:
        raise SystemExit(f'expected one jar for {target["name"]} in {folder}, found {len(jars)}')
    return jars[0]


def put_mods(folder, loader, version, jar):
    """Leaves only this jar in the mods folder, and what it needs."""
    folder.mkdir(parents=True, exist_ok=True)
    for old in folder.glob('*.jar'):
        if old.name.startswith('fletched'):
            old.unlink()
    shutil.copy(jar, folder)
    if loader == 'fabric':
        download(f'https://maven.fabricmc.net/net/fabricmc/fabric-api/fabric-api/{version}/fabric-api-{version}.jar', folder / f'fabric-api-{version}.jar')


def prepare(loader, minecraft, version, work, jar, port, world='world'):
    """Gets a server ready with this jar. Returns the command that starts it, and its Java."""
    work.mkdir(parents=True, exist_ok=True)
    java = java_home(find_target(loader, minecraft)['java'])
    command = install(loader, minecraft, version, work, java)
    put_mods(work / 'mods', loader, version, jar)
    # Running this script means agreeing to https://aka.ms/MinecraftEULA for the test server.
    (work / 'eula.txt').write_text('eula=true\n')
    (work / 'server.properties').write_text('\n'.join((
        f'level-name={world}', 'level-type=minecraft\\:flat', 'generate-structures=false', 'spawn-monsters=false', 'spawn-protection=0',
        'online-mode=false', 'enforce-secure-profile=false', 'white-list=false', 'server-ip=127.0.0.1', f'server-port={port}',
        'view-distance=4', 'simulation-distance=4', 'pause-when-empty-seconds=-1', 'max-tick-time=-1', 'difficulty=normal', '')))
    return command, java


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument('loader', choices=NAMES)
    parser.add_argument('minecraft')
    parser.add_argument('--loader-version', help='default: the one in servers.json')
    parser.add_argument('--work', default=str(ROOT / 'build' / 'smoke'))
    args = parser.parse_args()
    name = NAMES[args.loader]
    version = args.loader_version or loader_version(args.loader, args.minecraft)
    jar = find_jar(find_target(args.loader, args.minecraft))

    work = pathlib.Path(args.work) / f'{args.loader}-{args.minecraft}{"-" + version if args.loader_version else ""}'
    print(f'{name} {args.minecraft} ({version}) with {jar.name}', flush=True)
    command, java = prepare(args.loader, args.minecraft, version, work, jar, free_port())
    shutil.rmtree(work / 'world', ignore_errors=True)

    log, tests = [], None
    for part in ('first_run', 'second_run'):
        server = Server(command, work, java)
        tests = tests or Tests(server, args.minecraft)
        tests.server = server
        try:
            server.wait_for(r'Done \(', 240)
            getattr(tests, part)()
        except (TimeoutError, OSError) as error:
            tests.report(f'{part}: {error}', False)
            print('\n'.join(server.lines[-25:]))
        finally:
            server.stop()
        log += server.lines
    (work / 'smoke.log').write_text('\n'.join(log))
    trouble = complaints(log, work)
    tests.report('no complaints about the mod in the log', not trouble)
    for line in trouble[:8]:
        print('      ' + line[:220])
    print(f'{name} {args.minecraft}: {tests.passed} passed, {len(tests.failed)} failed', flush=True)
    sys.exit(1 if tests.failed else 0)


if __name__ == '__main__':
    main()
