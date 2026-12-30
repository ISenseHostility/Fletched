<img src="logo.gif" alt="Fletched" width="420">

# Branding

The logo, banners, scenes, section headers and badges for Fletched. They are all
drawn in code, from the HTML pages in [`src/`](src), and rendered to GIF and PNG
with Chromium, so they stay crisp and can be rendered again when something
changes. The arrows in them are the mod's own textures.

## Assets

| File | Size | Used for |
| --- | --- | --- |
| [`icon.gif`](icon.gif) | 512 × 512 | Project avatar on CurseForge |
| [`logo.gif`](logo.gif) | 300 px high | Icon and wordmark, transparent background |
| [`banner.gif`](banner.gif) | 1600 × 512 | Top of the README and the CurseForge page |
| [`chores.gif`](chores.gif) | 1600 × 480 | Three arrows at work |
| [`footer.gif`](footer.gif) | 1600 × 208 | Closing banner |
| [`headers/`](headers) | 1600 × 160 | Section headers |
| [`arrows/`](arrows) | 144 × 144 | One arrow for each part, for the tables |
| [`badges/`](badges) | 80 px high | Download, loader, LTS, license and dependency badges. Show them at `height="40"` |
| [`mod-icon.png`](mod-icon.png) | 256 × 256 | The icon in the game's mod list. The build puts it in every jar |

Every GIF has a PNG of the same name next to it: its first frame, for places that
don't show GIFs.

[`docs/curseforge.html`](../docs/curseforge.html) (pasted into CurseForge's
description editor in source mode) loads the images from
`https://raw.githubusercontent.com/ISenseHostility/Fletched/main/branding/…`, so
they only show up once this folder is on the `main` branch.

## Rendering

```bash
cd branding
npm install
npx playwright install chromium
npm run render              # everything
npm run render -- headers/  # only outputs whose path contains "headers/"
npm run render -- .gif      # only what moves
```

[`render.js`](render.js) lists every output: to add a section header or a badge,
add a line to its `headers` or `badges` list and run the render again.

[`src/lib/pixel.js`](src/lib/pixel.js) holds the palette, the sprites and the
helpers for dithered light, gradients and frames. A page hands its drawing to
`show`, which draws one frame at a time, 80 ms each. `clock` holds the current
frame, and everything that moves reads it. The first frame is also the PNG, so
it has to look good on its own.

## Palette

| Name | Hex | Use |
| --- | --- | --- |
| Ink | `#0a1019` | Outlines |
| Night | `#1f4050` | Panels, badges, headers, the sky |
| Mist | `#eef6f2` | Text, "Fletch" in the wordmark |
| Torchlight | `#ffb52e` | Accent colour, "ed" in the wordmark, flames |
| Wood | `#a8763e` | Shafts, bows, the table |
| Slime | `#6fc05b` | Bouncy things |
| Gem | `#5de0dc` | Things worth fetching |

## Credits

- Fonts: [Jersey 10](https://fonts.google.com/specimen/Jersey+10),
  [Silkscreen](https://fonts.google.com/specimen/Silkscreen) and
  [Pixelify Sans](https://fonts.google.com/specimen/Pixelify+Sans), under the
  SIL Open Font License 1.1 (see [`src/fonts/OFL.txt`](src/fonts/OFL.txt)).
- CurseForge and GitHub glyphs: [Simple Icons](https://simpleicons.org/) (CC0).
  The names and logos belong to their owners.
- Everything else is part of Fletched, under the [MIT License](../LICENSE).
