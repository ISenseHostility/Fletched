<div align="center">

<img src="branding/banner.gif" alt="Fletched: the fletching table finally works. Craft arrows that do your chores!" width="100%">

[![Build](https://img.shields.io/github/actions/workflow/status/ISenseHostility/Fletched/build.yml?branch=main&style=for-the-badge&logo=githubactions&logoColor=white&label=Build&labelColor=12222f)](https://github.com/ISenseHostility/Fletched/actions/workflows/build.yml)
[![LTS: 1.20.1, 1.21.1 and 26.x](https://img.shields.io/badge/LTS-1.20.1%20%C2%B7%201.21.1%20%C2%B7%2026.x-ffb52e?style=for-the-badge&labelColor=12222f)](#versions)
[![License: MIT](https://img.shields.io/badge/License-MIT-47828f?style=for-the-badge&labelColor=12222f)](LICENSE)

<a href="https://www.curseforge.com/minecraft/mc-mods/fletched"><img src="branding/badges/curseforge.png" alt="Download on CurseForge" height="40"></a>
<a href="#versions"><img src="branding/badges/lts-versions.png" alt="LTS versions: 1.20.1, 1.21.1 and 26.x" height="40"></a>
<a href="LICENSE"><img src="branding/badges/license.png" alt="License: MIT" height="40"></a>
<br>
<a href="https://fabricmc.net/use/"><img src="branding/badges/fabric.png" alt="Runs on Fabric" height="40"></a>
<a href="https://files.minecraftforge.net/"><img src="branding/badges/forge.png" alt="Runs on Forge" height="40"></a>
<a href="https://neoforged.net/"><img src="branding/badges/neoforge.png" alt="Runs on NeoForge" height="40"></a>
<a href="https://www.curseforge.com/minecraft/mc-mods/fabric-api"><img src="branding/badges/requires-fabric-api.png" alt="Requires Fabric API on Fabric" height="40"></a>

[The parts](#parts) · [How to use it](#how-to) · [Good to know](#good-to-know) · [Versions](#versions) · [Installation](#installation) · [Data packs](#data-packs) · [FAQ](#faq) · [Building](#building) · [Support](#support)

</div>

<a name="about"></a>
<img src="branding/headers/about.gif" alt="About" width="100%">

Use a fletching table and nothing happens. **Fletched** makes it work: swap the tail, the shaft or the tip of an arrow for something else you have lying around, and the arrow does a job for you.

<img src="branding/chores.gif" alt="A torch arrow lands as a torch in a dark tunnel, a bouncy arrow hits a slime around a corner, and a fetching arrow brings a gem back across a lava lake" width="100%">

- **🔦 Light a cave from the entrance.** Shoot torches onto walls and ledges you can't reach.
- **🌱 Farm from a distance.** An arrow with bone meal on its tip makes a plant grow where it lands.
- **🎒 Get your loot without the walk.** An arrow can bring back the drops and XP from where it hits, even from across a lava lake.
- **🧩 Mix any three parts.** Every combination works, which makes 36 different arrows.
- **🧪 Add a potion.** One potion tips all eight arrows, with no dragon's breath needed.
- **🪶 Nothing to grind for.** No new ores and no new blocks. It's all made from ordinary items.

<a name="parts"></a>
<img src="branding/headers/parts.gif" alt="The parts" width="100%">

| | Part | Made from | What the arrow does |
| :-: | --- | --- | --- |
| <img src="branding/arrows/torch.png" alt="" width="48"> | **Torch** tip | Coal or charcoal | Becomes a torch where it lands |
| <img src="branding/arrows/bouncy.png" alt="" width="48"> | **Bouncy** tip | Slimeball | Bounces off walls, up to six times |
| <img src="branding/arrows/growing.png" alt="" width="48"> | **Growing** tip | Bone meal | Makes plants grow where it lands |
| <img src="branding/arrows/blazing.png" alt="" width="48"> | **Blazing** shaft | Blaze rod | Sets fire to what it hits, and lights TNT, campfires and candles |
| <img src="branding/arrows/diving.png" alt="" width="48"> | **Diving** shaft | Bamboo | Stays fast under water |
| <img src="branding/arrows/straight.png" alt="" width="48"> | **Straight** tail | Phantom membrane | Flies dead straight, for about 190 blocks from a fully drawn bow |
| <img src="branding/arrows/fetching.png" alt="" width="48"> | **Fetching** tail | String | Comes back to you, with the items and XP it finds within 2.5 blocks |
| <img src="branding/arrows/plain.png" alt="" width="48"> | Ordinary parts | Flint, stick, feather | Make an ordinary arrow |

**Some good ones to start with:**

- **Straight Torch Arrow:** aim at a spot far away and it gets a torch.
- **Straight Growing Arrow:** bone meal for the far end of your field.
- **Fetching Arrow:** shoot a chicken, and dinner comes to you.
- **Fetching Diving Arrow:** fishing, but faster.
- **Straight Blazing Arrow:** light TNT from a safe distance.
- **Bouncy Arrow** with a potion of poison: for whoever hides around the corner.

<a name="how-to"></a>
<img src="branding/headers/how-to.gif" alt="How to use it" width="100%">

<div align="center">
<img src="docs/table.png" alt="The fletching table's menu: a phantom membrane, a blaze rod, charcoal and a potion make eight Straight Blazing Torch Arrows. Next to it, the hint that shows what each item does" width="100%">
</div>

1. **Right-click** a fletching table.
2. Put in a **tail**, a **shaft** and a **tip**. Point at an empty slot to see what fits, and what it does.
3. Add a **potion** if you like. You get the bottle back.
4. Take your **eight arrows**. Shift-click makes as many as you have parts for.

They work in every bow, crossbow and dispenser, with all the enchantments you're used to. Two advancements on the Adventure tab keep track: one for your first arrow, and one for making all 35.

<a name="good-to-know"></a>
<img src="branding/headers/good-to-know.gif" alt="Good to know" width="100%">

- **Torches need a place to go.** Under water, on a ceiling or on a block that can't hold a torch, the arrow just sticks, and you can pick it up again.
- **Torches follow the rules.** They're placed as if you did it by hand, so not in adventure mode, under spawn protection or in land that others have claimed. If you leave before the arrow lands, it stays an arrow.
- **Plants don't stop an arrow.** To make a crop or a sapling grow, shoot at the ground it stands on. One arrow is one use of bone meal, also on grass and under water.
- **Growing follows the same rules.** Where you can't use bone meal by hand, or when there's nothing to grow, the arrow stays an arrow.
- **The torch is the end of the arrow.** A Fetching Torch Arrow only comes back when it couldn't leave its torch, and a Fetching Growing Arrow when nothing grew.
- **Items ride on the arrow.** A fetching arrow never has your things in its pocket, so nothing gets lost. If your inventory is full, they drop at your feet. Other players can't take the arrow or its items while it flies back to you.
- **A fetching arrow comes back to players.** From a dispenser, or when you're in another dimension, it stays where it lands.
- **A potion lasts an eighth as long** on an arrow, just like on the tipped arrows you know. With only ordinary parts you get exactly those.
- **Infinity** works on ordinary arrows only, as it does with tipped and spectral ones.

<a name="versions"></a>
<img src="branding/headers/versions.gif" alt="Versions" width="100%">

Every version below has **long-term support (LTS)**: new features and fixes come to all of them.

| Minecraft | Support | Fabric | Forge | NeoForge |
| --- | :-: | :-: | :-: | :-: |
| **26.4, 26.4.1** | 🛡️ LTS | ✅ | ✅ | ✅ |
| **26.1, 26.1.1, 26.1.2, 26.2, 26.3** | 🛡️ LTS | ✅ | ✅ | ✅ |
| **1.21.1** | 🛡️ LTS | ✅ | ✅ | ✅ |
| **1.20.1** | 🛡️ LTS | ✅ | ✅ | ✅ (the Forge jar) |

Each row is one jar per loader.

<a name="installation"></a>
<img src="branding/headers/installation.gif" alt="Installation" width="100%">

1. Install [Fabric](https://fabricmc.net/use/), [Forge](https://files.minecraftforge.net/) or [NeoForge](https://neoforged.net/) for one of the [versions above](#versions).
2. Download Fletched from [CurseForge](https://www.curseforge.com/minecraft/mc-mods/fletched).
3. On Fabric, also download [**Fabric API**](https://www.curseforge.com/minecraft/mc-mods/fabric-api).
4. Put everything in your `mods` folder.

Playing multiplayer? Install it on the server and on every client.

<a name="data-packs"></a>
<img src="branding/headers/data-packs.gif" alt="Data packs" width="100%">

There's no config file. What counts as a part is up to item tags, so a data pack or another mod can add more:

| Tag | Holds |
| --- | --- |
| `fletched:tips/plain`, `fletched:tips/torch`, `fletched:tips/bouncy`, `fletched:tips/growing` | Tips |
| `fletched:shafts/plain`, `fletched:shafts/blazing`, `fletched:shafts/diving` | Shafts |
| `fletched:tails/plain`, `fletched:tails/straight`, `fletched:tails/fetching` | Tails |
| `fletched:fletching_tables` (blocks) | Blocks that open the menu |

For example, `data/fletched/tags/item/tips/bouncy.json` in a data pack (on 1.20.1 the folder is called `items`):

```json
{
	"values": ["minecraft:honeycomb"]
}
```

The arrows are in `minecraft:arrows`, so other mods' bows and quivers know what to do with them.

<a name="faq"></a>
<img src="branding/headers/faq.gif" alt="FAQ" width="100%">

**Nothing happens when I use the table. Why?**<br>
On a server, the mod has to be there too. Other mods that change the fletching table can also get in the way, so use only one of them.

**My arrow didn't turn into a torch. Why?**<br>
There was no room for one, or you're not allowed to build there. Pick it up and try another spot.

**Can it fetch my things after I die?**<br>
If you can see them, yes. Shoot a fetching arrow at the pile, and every item within 2.5 blocks comes back with it.

**Do villagers still use the table?**<br>
Yes. Fletchers work at it like before, and you still get arrows from the crafting table too.

**Can I use it in my modpack?**<br>
Yes, go ahead.

<a name="building"></a>
<img src="branding/headers/building.gif" alt="Building from source" width="100%">

Gradle has to run on Java 25. It downloads the older Java versions it needs by itself.

```bash
git clone https://github.com/ISenseHostility/Fletched.git
cd Fletched
./gradlew build
```

That builds every jar into `dist/` and runs the game tests. The first time takes a while, because it sets up Minecraft for each version. For a single jar, name it: `./gradlew :fabric-26.4:build`. To try it in a development client, use `./gradlew :fabric-26.4:runClient`. If you run out of memory, add `--max-workers=1`.

**One branch for every version:** a jar is the shared code, plus a layer for its Minecraft version, plus an entry point for its loader.

| Path | What's in it |
| --- | --- |
| [`common/`](common) | The menu, the arrow and its parts, and all assets |
| [`versions/1.x/`](versions/1.x), [`versions/26.x/`](versions/26.x) | What the versions of that family share |
| [`versions/<line>/`](versions) | What only that line needs, and a project for each loader |
| [`targets.json`](targets.json) | Every jar, and what it runs on |
| [`art/`](art) | Draws the textures and writes the models, names and tags |
| [`scripts/`](scripts) | The tests with a real server and the real game, and the upload to CurseForge |
| [`releases.json`](releases.json) | What was uploaded to CurseForge |
| [`branding/`](branding) | Banner, icon, headers and badges, drawn in code |
| [`docs/curseforge.html`](docs/curseforge.html) | The description on CurseForge |

**Testing:** `python3 scripts/smoke_test.py fabric 26.4.1` starts a real server with the finished jar and shoots arrows on it from the console. The [Build](.github/workflows/build.yml) workflow does that for every version and loader.

Two more tests are for your own computer. `python3 scripts/client_test.py fabric 26.4.1` plays the real game with the mouse and the keyboard, on Linux with Xvfb, xdotool, ImageMagick and Pillow. `python3 scripts/upgrade_test.py` opens worlds from the last release with the new jars, on the same Minecraft version and on newer ones.

**Releasing:** raise `mod_version` in `gradle.properties`, add what's new to `CHANGELOG.md`, and run [Publish to CurseForge](.github/workflows/publish.yml) from the Actions tab. It tests everything first, then uploads all jars. Tick "Only show what would be uploaded" to try it. Under Settings > Secrets and variables > Actions it needs:

| Name | Kind | What it is |
| --- | --- | --- |
| `CURSEFORGE_TOKEN` | Secret | An API token from [CurseForge](https://www.curseforge.com/account/api-tokens) |
| `CURSEFORGE_PROJECT_ID` | Variable | The project's number, on the right side of its CurseForge page |

<a name="support"></a>
<img src="branding/headers/support.gif" alt="Support" width="100%">

Bugs, crashes and ideas go to the [issue tracker](https://github.com/ISenseHostility/Fletched/issues). Please include your Minecraft version, mod loader and a log if something crashed.

Fletched is © 2026 ISenseHostility and released under the [MIT License](LICENSE). It's not made or endorsed by Mojang or Microsoft.

<img src="branding/footer.gif" alt="Happy hunting. Every arrow has a job to do." width="100%">
