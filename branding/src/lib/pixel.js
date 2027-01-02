/*
 * Fletched: a tiny pixel-art engine shared by every branding page.
 *
 * Art is drawn on small canvases (1 canvas pixel = 1 art pixel) and scaled up
 * with nearest-neighbour sampling, so every output image stays crisp.
 * Everything is deterministic: random scenery uses a seeded generator.
 */
(function (global) {
  'use strict';

  // ---------------------------------------------------------------- palette
  const C = {
    ink: '#0a1019',        // outlines

    // A forest at night: panels, headers, badges and the sky.
    p0: '#0c1722',
    p1: '#12222f',
    p2: '#18303f',
    p3: '#1f4050',
    p4: '#285263',
    p5: '#336777',
    p6: '#47828f',
    p7: '#6aa5ad',
    p8: '#a0d0d2',

    white: '#ffffff',
    mist: '#eef6f2',       // text
    mistDim: '#c6d8d4',
    mistDark: '#8ba5a3',

    // Torchlight.
    glow: '#ffb52e',
    glowLight: '#ffe98a',
    glowDark: '#e06f1c',
    glowDeep: '#8c3f0c',

    // Flint.
    silver: '#8b93a3',
    silverLight: '#cdd3de',
    silverDark: '#5b6273',

    wood: '#a8763e',
    woodLight: '#cf9d5b',
    woodDark: '#6e4a24',
    woodDeep: '#3d2814',

    // Rock.
    s0: '#2c323d',
    s1: '#3b424f',
    s2: '#4c5462',
    s3: '#626b7a',
    s4: '#7b8493',

    slime: '#6fc05b',
    slimeLight: '#a5ea8f',
    slimeDark: '#3f7a34',
    water: '#2c6fa8',
    waterLight: '#4d9bd0',
    waterDark: '#1c4c7c',
    gem: '#5de0dc',
    gemLight: '#d2fffb',
    gemDark: '#2a9aa6',
    red: '#d8452f',
    redLight: '#f27a5a',
    redDark: '#97281e',
  };

  // ----------------------------------------------------------------- random
  function rng(seed) {
    let a = seed >>> 0;
    return function () {
      a = (a + 0x6d2b79f5) >>> 0;
      let t = a;
      t = Math.imul(t ^ (t >>> 15), t | 1);
      t ^= t + Math.imul(t ^ (t >>> 7), t | 61);
      return ((t ^ (t >>> 14)) >>> 0) / 4294967296;
    };
  }

  // ---------------------------------------------------------------- canvas
  function canvas(w, h) {
    const c = document.createElement('canvas');
    c.width = w;
    c.height = h;
    const ctx = c.getContext('2d');
    ctx.imageSmoothingEnabled = false;
    return c;
  }

  function px(ctx, x, y, color) {
    if (!color) return;
    ctx.fillStyle = color;
    ctx.fillRect(x, y, 1, 1);
  }

  function rect(ctx, x, y, w, h, color) {
    ctx.fillStyle = color;
    ctx.fillRect(x, y, w, h);
  }

  /** Nearest-neighbour upscale of an art canvas into a new canvas. */
  function scaled(src, s) {
    const c = canvas(src.width * s, src.height * s);
    const ctx = c.getContext('2d');
    ctx.imageSmoothingEnabled = false;
    ctx.drawImage(src, 0, 0, c.width, c.height);
    return c;
  }

  /** Shades a hex colour by factor `f` (below 1 darkens, above 1 lightens). */
  function shade(hex, f) {
    return '#' + [0, 2, 4].map((i) => Math.max(0, Math.min(255,
      Math.round(parseInt(hex.slice(1 + i, 3 + i), 16) * f))).toString(16).padStart(2, '0')).join('');
  }

  /** Mixes `t` (0..1) of colour `b` into colour `a`. */
  function mix(a, b, t) {
    return '#' + [1, 3, 5].map((i) => Math.round(parseInt(a.slice(i, i + 2), 16) * (1 - t) + parseInt(b.slice(i, i + 2), 16) * t).toString(16).padStart(2, '0')).join('');
  }

  // ------------------------------------------------------------- dithering
  const BAYER4 = [
    [0, 8, 2, 10],
    [12, 4, 14, 6],
    [3, 11, 1, 9],
    [15, 7, 13, 5],
  ];

  /** Picks between two colours using an ordered dither (t in 0..1). */
  function dither(x, y, t, a, b) {
    return (BAYER4[y & 3][x & 3] + 0.5) / 16 < t ? b : a;
  }

  /** Vertical gradient through `stops` (array of colours) with ordered dithering. */
  function vGradient(ctx, x0, y0, w, h, stops) {
    const n = stops.length - 1;
    for (let y = 0; y < h; y++) {
      const f = (y / Math.max(1, h - 1)) * n;
      const i = Math.min(n - 1, Math.floor(f));
      const t = f - i;
      for (let x = 0; x < w; x++) {
        px(ctx, x0 + x, y0 + y, dither(x0 + x, y0 + y, t, stops[i], stops[i + 1]));
      }
    }
  }

  /** Soft circular glow made of dithered rings, drawn only where `mask` allows. */
  function glow(ctx, cx, cy, radius, colors, mask, squash = 1) {
    const n = colors.length;
    for (let y = Math.floor(cy - radius); y <= cy + radius; y++) {
      for (let x = Math.floor(cx - radius); x <= cx + radius; x++) {
        if (mask && !mask(x, y)) continue;
        const d = Math.hypot(x + 0.5 - cx, (y + 0.5 - cy) / squash) / radius;
        if (d >= 1) continue;
        const f = (1 - d) * n; // 0 at the rim, n at the centre
        const i = Math.floor(f);
        const t = f - i;
        if (i === 0) {
          if ((BAYER4[y & 3][x & 3] + 0.5) / 16 < t) px(ctx, x, y, colors[0]);
        } else {
          px(ctx, x, y, dither(x, y, t, colors[i - 1], colors[Math.min(i, n - 1)]));
        }
      }
    }
  }

  // ---------------------------------------------------------------- sprites
  /**
   * A sprite from an ASCII map. `.` and space are transparent; every other
   * character is looked up in `pal`.
   */
  function sprite(rows, pal) {
    const w = rows[0].length;
    rows.forEach((r, i) => {
      if (r.length !== w) throw new Error(`sprite row ${i} is ${r.length} wide, expected ${w}`);
      [...r].forEach((ch) => {
        if (ch !== '.' && ch !== ' ' && !(ch in pal)) throw new Error(`no colour for '${ch}'`);
      });
    });
    const data = rows.map((r) => [...r].map((ch) => (ch === '.' || ch === ' ' ? null : pal[ch])));
    return { w, h: rows.length, data };
  }

  /**
   * A shaded sprite from an inside-test: pixels touching the outside on the top
   * or left get the light shade, on the bottom or right the dark shade, and a
   * one-pixel outline is added around the shape (so the sprite grows by 2).
   */
  function bevel(w, h, inside, col) {
    const ins = (x, y) => x >= 0 && y >= 0 && x < w && y < h && inside(x, y);
    const data = [];
    for (let y = -1; y <= h; y++) {
      const row = [];
      for (let x = -1; x <= w; x++) {
        let c = null;
        if (ins(x, y)) {
          if (!ins(x, y - 1) || !ins(x - 1, y)) c = col.light || col.fill;
          else if (!ins(x, y + 1) || !ins(x + 1, y)) c = col.dark || col.fill;
          else c = col.fill;
          if (col.paint) c = col.paint(x, y, c) || c;
        } else if (col.outline && (ins(x - 1, y) || ins(x + 1, y) || ins(x, y - 1) || ins(x, y + 1))) {
          c = col.outline;
        }
        row.push(c);
      }
      data.push(row);
    }
    return { w: w + 2, h: h + 2, data };
  }

  /** Shaded sprite from a mask drawn with `#` (inside) and `.` (outside). */
  function mask(rows, col) {
    const w = rows[0].length;
    return bevel(w, rows.length, (x, y) => rows[y][x] === '#', col);
  }

  function draw(ctx, spr, x, y, opts = {}) {
    for (let j = 0; j < spr.h; j++) {
      for (let i = 0; i < spr.w; i++) {
        const c = spr.data[j][opts.flip ? spr.w - 1 - i : i];
        if (c) px(ctx, x + i, y + j, opts.tint || c);
      }
    }
  }

  /** Stacks sprites into one: each part is [sprite, x, y]; later parts sit on top. */
  function compose(w, h, parts) {
    const data = Array.from({ length: h }, () => Array(w).fill(null));
    parts.forEach(([spr, ox, oy]) => spr.data.forEach((row, j) => row.forEach((c, i) => {
      const X = ox + i, Y = oy + j;
      if (c && X >= 0 && Y >= 0 && X < w && Y < h) data[Y][X] = c;
    })));
    return { w, h, data };
  }

  /** Adds a one-pixel outline around every opaque pixel (the sprite grows by 2). */
  function outline(spr, color = C.ink) {
    const at = (x, y) => (x >= 0 && y >= 0 && x < spr.w && y < spr.h ? spr.data[y][x] : null);
    const data = [];
    for (let y = -1; y <= spr.h; y++) {
      const row = [];
      for (let x = -1; x <= spr.w; x++) {
        const c = at(x, y);
        row.push(c || (at(x - 1, y) || at(x + 1, y) || at(x, y - 1) || at(x, y + 1) ? color : null));
      }
      data.push(row);
    }
    return { w: spr.w + 2, h: spr.h + 2, data };
  }

  /** Draws a sprite onto its own canvas, scaled by `s`. */
  function spriteCanvas(spr, s) {
    const c = canvas(spr.w, spr.h);
    draw(c.getContext('2d'), spr, 0, 0);
    return scaled(c, s);
  }

  // ------------------------------------------------------------- textures
  /** The mod's own textures, relative to the pages in branding/src. */
  const TEX = '../../common/resources/assets/fletched/textures/';

  /**
   * Loads one of the mod's textures (e.g. 'item/tip_torch') as a sprite.
   * Needs Chromium started with --allow-file-access-from-files (render.js does).
   */
  function texture(name) {
    return new Promise((resolve, reject) => {
      const img = new Image();
      img.onload = () => {
        const c = canvas(img.width, img.height);
        const ctx = c.getContext('2d');
        ctx.drawImage(img, 0, 0);
        const d = ctx.getImageData(0, 0, img.width, img.height).data;
        const data = [];
        for (let y = 0; y < img.height; y++) {
          const row = [];
          for (let x = 0; x < img.width; x++) {
            const i = (y * img.width + x) * 4;
            row.push(d[i + 3] < 128 ? null : '#' + [d[i], d[i + 1], d[i + 2]].map((v) => v.toString(16).padStart(2, '0')).join(''));
          }
          data.push(row);
        }
        resolve({ w: img.width, h: img.height, data });
      };
      img.onerror = () => reject(new Error('missing texture ' + name));
      img.src = TEX + name + '.png';
    });
  }

  /** Loads several textures at once: resolves to { name: sprite }. */
  function textures(names) {
    return Promise.all(names.map(texture)).then((list) => Object.fromEntries(names.map((n, i) => [n, list[i]])));
  }

  // -------------------------------------------------------- sprite library
  const S = {};

  /**
   * A sprite from an ASCII map of materials: each character names a material
   * ({ fill, light, dark }). Pixels on the top or left edge of the shape get the
   * light shade, on the bottom or right edge the dark shade, and the shape gets
   * a one-pixel outline (so the sprite grows by 2). `flat` lists characters that
   * keep their fill colour wherever they are (for hand-placed details).
   */
  function shaded(rows, mats, opts = {}) {
    const h = rows.length, w = rows[0].length;
    rows.forEach((r, i) => { if (r.length !== w) throw new Error(`row ${i} is ${r.length} wide, expected ${w}`); });
    const at = (x, y) => (x >= 0 && y >= 0 && x < w && y < h && rows[y][x] !== '.' ? rows[y][x] : null);
    const flat = opts.flat || '';
    const data = [];
    for (let y = -1; y <= h; y++) {
      const row = [];
      for (let x = -1; x <= w; x++) {
        const ch = at(x, y);
        let c = null;
        if (ch) {
          const m = mats[ch];
          if (!m) throw new Error(`no material for '${ch}'`);
          if (flat.includes(ch)) c = m.fill;
          else if (!at(x, y - 1) || !at(x - 1, y)) c = m.light || m.fill;
          else if (!at(x, y + 1) || !at(x + 1, y)) c = m.dark || m.fill;
          else c = m.fill;
        } else if (at(x - 1, y) || at(x + 1, y) || at(x, y - 1) || at(x, y + 1)) {
          c = opts.outline === undefined ? C.ink : opts.outline;
        }
        row.push(c);
      }
      data.push(row);
    }
    return { w: w + 2, h: h + 2, data };
  }

  // Four-pointed twinkle star.
  S.star = () => mask([
    '....#....',
    '....#....',
    '...###...',
    '..#####..',
    '#########',
    '..#####..',
    '...###...',
    '....#....',
    '....#....',
  ], { fill: C.glow, light: C.glowLight, dark: C.glowDark, outline: C.ink });

  /** A four-pointed twinkle, `r` pixels from the centre to each point. */
  S.twinkle = (r = 2, core = C.white, mid = C.glowLight, tip = C.glow) => {
    const n = r * 2 + 1;
    const data = Array.from({ length: n }, (_, y) => Array.from({ length: n }, (__, x) => {
      const dx = Math.abs(x - r), dy = Math.abs(y - r);
      if (dx && dy) return dx === 1 && dy === 1 && r > 2 ? mid : null;
      const d = dx + dy;
      return d === 0 ? core : d < r ? mid : tip;
    }));
    return { w: n, h: n, data };
  };

  /** A shield with a tick, for the versions that keep getting updates. */
  S.shield = () => sprite([
    '.oooooooooooo.',
    'ollllllllllllo',
    'olggggggggggdo',
    'olggggggggkgdo',
    'olgggggggkkgdo',
    'olgkgggggkggdo',
    'olgkkgggkkggdo',
    'olggkkgkkgggdo',
    '.olggkkkgggdo.',
    '.olgggkggggdo.',
    '..olgggggddo..',
    '...olgggddo...',
    '....oldddo....',
    '.....oooo.....',
  ], { o: C.ink, l: C.glowLight, g: C.glow, d: C.glowDark, k: C.p2 });

  S.arrow = () => mask([
    '..#####..',
    '..#####..',
    '..#####..',
    '..#####..',
    '#########',
    '.#######.',
    '..#####..',
    '...###...',
    '....#....',
  ], { fill: C.glow, light: C.glowLight, dark: C.glowDark, outline: C.ink });

  S.tray = () => mask([
    '#.........#',
    '#.........#',
    '###########',
  ], { fill: C.mist, light: C.white, dark: C.mistDark, outline: C.ink });

  S.question = () => mask([
    '.#####.',
    '###.###',
    '##...##',
    '....###',
    '...###.',
    '..###..',
    '..##...',
    '.......',
    '..##...',
    '..##...',
  ], { fill: C.mist, light: C.white, dark: C.mistDark, outline: C.ink });

  S.gear = (d = 13, turned = 0) => {
    const c = d / 2;
    const inside = (x, y) => {
      const dx = x + 0.5 - c, dy = y + 0.5 - c;
      const r = Math.hypot(dx, dy);
      const a = Math.atan2(dy, dx) + Math.PI / 8 - turned;
      const tooth = ((a / (Math.PI / 4)) % 1 + 1) % 1 < 0.5;
      if (r < d * 0.16) return false;
      return r <= d * 0.36 || (r <= d * 0.5 && tooth);
    };
    return bevel(d, d, inside, { fill: C.glow, light: C.glowLight, dark: C.glowDark, outline: C.ink });
  };

  S.puzzle = () => mask([
    '...####.......',
    '...####.......',
    '...####.......',
    '##########....',
    '##########....',
    '##########....',
    '#############.',
    '.#############',
    '.#############',
    '#############.',
    '##########....',
    '##########....',
    '##########....',
  ], { fill: C.p7, light: C.p8, dark: C.p5, outline: C.ink });

  S.bubble = (typed = 3) => {
    const inside = (x, y) => {
      const X = x + 0.5, Y = y + 0.5;
      const inRect = (X >= 1 && X <= 14 && Y >= 0 && Y <= 9) && !(
        (X < 2 && Y < 1) || (X > 13 && Y < 1) || (X < 2 && Y > 8) || (X > 13 && Y > 8));
      const tail = Y > 9 && Y <= 12 && X >= 3 && X <= 3 + (12 - Y) * 1.4 + 0.5;
      return inRect || tail;
    };
    const dots = [[4, 4], [5, 4], [4, 5], [5, 5], [7, 4], [8, 4], [7, 5], [8, 5], [10, 4], [11, 4], [10, 5], [11, 5]].slice(0, typed * 4);
    return bevel(15, 12, inside, {
      fill: C.mist, light: C.white, dark: C.mistDark, outline: C.ink,
      paint: (x, y) => (dots.some(([a, b]) => a === x && b === y) ? C.p3 : null),
    });
  };

  S.hammer = () => {
    const head = mask([
      '.##########.',
      '############',
      '############',
      '.##########.',
    ], { fill: C.silver, light: C.silverLight, dark: C.silverDark, outline: C.ink });
    const handle = mask(['##', '##', '##', '##', '##', '##', '##', '##'],
      { fill: C.wood, light: C.woodLight, dark: C.woodDark, outline: C.ink });
    return compose(head.w, head.h + handle.h - 1, [[handle, 5, head.h - 1], [head, 0, 0]]);
  };

  // ------------------------------------------------------------- scenery
  /** Blocky heightmap: steps of random width, flat across `flats` ([x0, x1, y]). */
  function heights(w, seed, base, spread, step, flats = []) {
    const rand = rng(seed), h = [];
    let cur = base, run = 0;
    for (let x = 0; x < w; x++) {
      const flat = flats.find(([a, b]) => x >= a && x <= b);
      if (flat) { cur = flat[2]; run = 0; } else if (run-- <= 0) {
        cur = Math.max(base - spread, Math.min(base + spread, cur + Math.round((rand() - 0.5) * 2 * step)));
        run = 2 + Math.floor(rand() * 6);
      }
      h.push(cur);
    }
    return h;
  }

  /**
   * Rock texture: sprinkles darker and lighter specks over whatever is there,
   * where `mask` allows. `cols` are [dark, light].
   */
  function grain(ctx, x0, y0, w, h, seed, density, cols, mask) {
    const rand = rng(seed);
    for (let y = y0; y < y0 + h; y++) {
      for (let x = x0; x < x0 + w; x++) {
        const r = rand();
        if (r >= density || (mask && !mask(x, y))) continue;
        px(ctx, x, y, r < density * 0.6 ? cols[0] : cols[1]);
      }
    }
  }

  /** Rounded-rectangle frame: clears the corners and draws a 1px outline. */
  function frame(ctx, w, h, r, outlineColor, inner) {
    const inside = (x, y) => {
      if (x < 0 || y < 0 || x >= w || y >= h) return false;
      const cx = x < r ? r : x >= w - r ? w - r : x + 0.5;
      const cy = y < r ? r : y >= h - r ? h - r : y + 0.5;
      return Math.hypot(x + 0.5 - cx, y + 0.5 - cy) <= r;
    };
    for (let y = 0; y < h; y++) {
      for (let x = 0; x < w; x++) {
        if (!inside(x, y)) ctx.clearRect(x, y, 1, 1);
        else if (!inside(x - 1, y) || !inside(x + 1, y) || !inside(x, y - 1) || !inside(x, y + 1)) px(ctx, x, y, outlineColor);
        else if (inner && (!inside(x, y - 2) || !inside(x - 2, y) || !inside(x + 2, y))) px(ctx, x, y, inner);
      }
    }
    return inside;
  }

  // ------------------------------------------------------------- movement
  /** Where the loop is: frame `at` of `frames`. `show` sets it and everything that moves reads it. A PNG is frame 0. */
  const clock = { at: 0, frames: 24 };

  /** A sine wave from -1 to 1 that fits `times` whole periods into 24 frames. It is 0 on the first frame. */
  function sway(times = 1) {
    return Math.sin(2 * Math.PI * clock.at * times / 24);
  }

  /** How far (0..1) something is on its way that starts over `times` times per loop. It is `phase` on the first frame. */
  function loop(times = 1, phase = 0) {
    return ((clock.at * times / clock.frames + phase) % 1 + 1) % 1;
  }

  /** How far (0..1) something is that starts at frame `from` and takes `long` frames. */
  function part(from, long) {
    return Math.max(0, Math.min(1, (clock.at - from) / long));
  }

  /** A shine that sweeps over a sprite once per loop, from the top left. `t` is how far it is. */
  function glint(spr, t = loop(), color = '#ffffff', keep = C.ink) {
    const at = Math.round(t * 2.2 * (spr.w + spr.h)) - 3;
    return { w: spr.w, h: spr.h, data: spr.data.map((row, y) => row.map((c, x) => (
      c && c !== keep && at > 0 && x + y >= at && x + y < at + 3 ? mix(c, color, x + y === at + 1 ? 0.6 : 0.3) : c))) };
  }

  /** How bright a block is that changes at one of these frames: it lights up, and fades on the next frame. */
  function flash(...at) {
    return at.includes(clock.at) ? 0.55 : at.includes(clock.at - 1) ? 0.25 : 0;
  }

  /** The same sprite with `much` (0..1) of the torch's light on it. */
  function lit(spr, much) {
    return much ? { ...spr, data: spr.data.map((row) => row.map((c) => c && mix(c, C.glowLight, much))) } : spr;
  }

  /** Twinkles ([x, y, r] each). One after the other they shrink to a dot and grow back, or `size` (0..1) tells how big they are. */
  function twinkles(ctx, list, size = (i) => Math.abs(Math.cos(Math.PI * part(1 + (i * 7) % (clock.frames - 12), 11)))) {
    list.forEach(([x, y, most], i) => {
      const k = size(i), r = Math.round(most * k);
      if (k > 0.1) draw(ctx, S.twinkle(r), x - r, y - r);
    });
  }

  /** Dust that rises slowly. Each speck goes back to its start at a moment of its own, so the loop has no seam. */
  function rise(seed) {
    const when = rng(seed);
    return () => {
      const turnsAt = 1 + Math.floor(when() * clock.frames);
      return Math.round((clock.at - (clock.at >= turnsAt ? clock.frames : 0)) * (0.08 + 0.1 * when()));
    };
  }

  /** Paints the art `scale` times as big into `into`, and lets the renderer ask for every other frame of the loop. */
  function show(w, h, scale, paint, frames = 1, into = document.getElementById('art')) {
    const big = canvas(w * scale, h * scale), out = big.getContext('2d');
    out.imageSmoothingEnabled = false;
    into.prepend(big);
    global.FRAMES = frames;
    global.renderFrame = (at) => {
      clock.at = at;
      clock.frames = frames;
      const art = canvas(w, h);
      paint(art.getContext('2d', { willReadFrequently: true }));
      out.clearRect(0, 0, big.width, big.height);
      out.drawImage(art, 0, 0, big.width, big.height);
    };
    global.renderFrame(0);
    ready();
  }

  // ----------------------------------------------------------- the mod's own
  /** The mod's arrows, put together from its textures: `item(tip, shaft, tail)` lies in a slot, `side(id)` is in flight. */
  async function arrows() {
    const parts = ['tip_plain', 'tip_torch', 'tip_bouncy', 'tip_growing', 'shaft_plain', 'shaft_blazing', 'shaft_diving', 'tail_plain', 'tail_straight', 'tail_fetching'];
    const ids = ['arrow', 'torch_arrow', 'bouncy_arrow', 'blazing_arrow', 'diving_arrow', 'straight_arrow', 'fetching_arrow'];
    const layers = await textures(parts.map((name) => 'item/' + name)), flying = await textures(ids.map((id) => 'entity/' + id));
    return {
      item: (tip = 'plain', shaft = 'plain', tail = 'plain') => compose(16, 16, ['shaft_' + shaft, 'tail_' + tail, 'tip_' + tip].map((name) => [layers['item/' + name], 0, 0])),
      side: (id) => compose(16, 5, [[flying['entity/' + id], 0, 0]]),
    };
  }

  /** Turns a sprite around: `x` left to right, `y` upside down. */
  function turn(spr, x, y) {
    const rows = y ? [...spr.data].reverse() : spr.data;
    return { ...spr, data: x ? rows.map((row) => [...row].reverse()) : rows };
  }

  /** A fletching table from the front. */
  S.table = () => sprite([
    'oooooooooooooooo',
    'oLLLLLLLLLLLLLLo',
    'oLllllllllllllDo',
    'oDDDDDDDDDDDDDDo',
    'oewwwwwwwwwwwweo',
    'oewmmwwwwwwkkweo',
    'oewmhmwwwwwfkweo',
    'oewwmhmwwwaswweo',
    'oevvvmhmvaavvveo',
    'oewwwwmhaawwwweo',
    'oewwwwwaamwwwweo',
    'oewwwwaawmmwwweo',
    'oevggaavvvmmvveo',
    'oewgagwwwwwwwweo',
    'oeegggeeeeeeeeeo',
    'oooooooooooooooo',
  ], {
    o: C.ink, L: '#f0dca6', l: '#d8bd80', D: C.woodDark, e: '#8a6738', w: '#d3b67c', v: '#b8965c',
    a: C.wood, m: '#b9a27a', h: '#cbb48a', k: C.silverDark, f: C.silverLight, s: C.silver, g: C.mist,
  });

  /** A torch on a wall to its right, or standing. The flame flickers with the clock. */
  S.torch = (wall = true) => {
    const high = Math.floor(clock.at / 3) % 2;
    const flame = high ? ['.r..', 'rYr.', 'YWY.', 'OYO.'] : ['..r.', '.rY.', 'rYWr', 'OYO.'];
    const rows = wall ? [...flame, '.kk.', '.wk.', '..wd', '..wd', '...w'] : [...flame, '.kk.', '.wd.', '.wd.', '.wd.', '.wd.'];
    return outline(sprite(rows, { r: C.glow, Y: C.glowLight, W: C.white, O: C.glowDark, k: C.woodDeep, w: C.woodLight, d: C.woodDark }));
  };

  S.gem = () => sprite([
    '..ooooo..',
    '.oLLlldo.',
    'oLWLlllDo',
    'oDLLllDDo',
    '.oDlldDo.',
    '..oDdDo..',
    '...oDo...',
    '....o....',
  ], { o: C.ink, L: C.gemLight, W: C.white, l: C.gem, d: C.gem, D: C.gemDark });

  S.tnt = () => sprite([
    'oooooooooooooooo',
    'oRRrRRrRRrRRrRRo',
    'oRrdRrdRrdRrdRdo',
    'oRrdRrdRrdRrdRdo',
    'oRrdRrdRrdRrdRdo',
    'oWWWWWWWWWWWWWWo',
    'oWkkkWkWWkWkkkWo',
    'oWWkWWkkWkWWkWWo',
    'oWWkWWkWkkWWkWWo',
    'oWWkWWkWWkWWkWWo',
    'owwwwwwwwwwwwwwo',
    'oRrdRrdRrdRrdRdo',
    'oRrdRrdRrdRrdRdo',
    'oRrdRrdRrdRrdRdo',
    'oddddddddddddddo',
    'oooooooooooooooo',
  ], { o: C.ink, R: C.redLight, r: C.red, d: C.redDark, W: C.mist, w: C.mistDim, k: C.ink });

  /** A bow, seen from the side of the one who holds it. `pull` (0..1) is how far the string is back. */
  S.bow = (pull = 0) => {
    const grid = Array.from({ length: 15 }, () => Array(9).fill(null));
    const back = Math.round(pull * 3);
    for (let y = 0; y < 15; y++) {
      const bend = Math.abs(y - 7) / 7;
      grid[y][Math.max(0, 3 - Math.round((1 - bend) * back))] = C.mistDim;
      const x = 7 - Math.round(4 * bend * bend);
      grid[y][x] = y > 5 && y < 9 ? C.woodDeep : C.woodLight;
      if (x < 8) grid[y][x + 1] = y > 5 && y < 9 ? C.woodDark : C.wood;
    }
    return outline({ w: 9, h: 15, data: grid });
  };

  /** Someone in a green hood, from the side, who holds an arm out to the right. */
  S.archer = () => shaded([
    '..hhhhh......',
    '.hhhhhhh.....',
    '.hhhhfff.....',
    '.hhhfefe.....',
    '.hhhffff.....',
    '.hhhffff.....',
    '..hhhhh......',
    '..tttttt.....',
    '.ttttaaaaaaff',
    '.ttttaaaaaaff',
    '.tttttt......',
    '.bbbybb......',
    '.tttttt......',
    '..llll.......',
    '..llll.......',
    '..llll.......',
    '..ssss.......',
    '..sssss......',
  ], {
    h: { fill: '#3f7d43', light: '#5fa355', dark: '#2a5a35' }, t: { fill: '#356b3c', light: '#4c8a4a', dark: '#234c2e' },
    a: { fill: '#4c8a4a', light: '#5fa355', dark: '#2f6138' }, f: { fill: '#d9a47c', light: '#eabf98', dark: '#b07d58' }, e: { fill: C.ink },
    b: { fill: C.woodDeep, light: C.woodDark, dark: C.woodDeep }, y: { fill: C.glow }, l: { fill: '#5b4a3c', light: '#76614f', dark: '#43362c' }, s: { fill: C.woodDeep, light: C.woodDark, dark: C.woodDeep },
  }, { flat: 'ey' });

  /** A wall of rock in 8×8 blocks, from x0 on, with a rough look. `ore` puts gems in some of them. */
  function rock(ctx, x0, y0, w, h, seed, inner, ore = 0) {
    const rand = rng(seed);
    for (let y = y0; y < y0 + h; y += 8) for (let x = x0; x < x0 + w; x += 8) {
      const gems = rand() < ore;
      for (let j = 0; j < 8; j++) for (let i = 0; i < 8; i++) {
        const r = rand(), X = x + i, Y = y + j;
        if (X >= x0 + w || Y >= y0 + h || (inner && !inner(X, Y))) continue;
        let color = r < 0.14 ? C.s2 : r > 0.88 ? C.s4 : C.s3;
        if (i === 7 || j === 7) color = C.s1;
        else if (i === 0 || j === 0) color = r < 0.3 ? C.s3 : C.s4;
        if (gems && [[2, 2], [3, 2], [2, 3], [5, 4], [5, 5], [4, 5], [2, 6]].some(([a, b]) => a === i && b === j)) color = (i + j) % 2 ? C.gem : C.gemLight;
        px(ctx, X, Y, color);
      }
    }
  }

  /** Makes everything in a box darker, but for the round spots of light ([x, y, radius] each), whose edges are dithered. */
  function night(ctx, x0, y0, w, h, lights, dark = 0.38, to = C.p1) {
    const image = ctx.getImageData(x0, y0, w, h), d = image.data;
    const cold = [1, 3, 5].map((i) => parseInt(to.slice(i, i + 2), 16)), warm = [255, 181, 46];
    for (let y = 0; y < h; y++) for (let x = 0; x < w; x++) {
      const X = x0 + x, Y = y0 + y, i = (y * w + x) * 4;
      let light = 0;
      lights.forEach(([lx, ly, r]) => { light = Math.max(light, r > 0 ? 1 - Math.hypot(X + 0.5 - lx, Y + 0.5 - ly) / r : 0); });
      const steps = light * 4, level = Math.max(0, Math.min(4, Math.floor(steps) + ((BAYER4[Y & 3][X & 3] + 0.5) / 16 < steps - Math.floor(steps) ? 1 : 0))) / 4;
      for (let k = 0; k < 3; k++) {
        const shaded = d[i + k] * dark + cold[k] * (1 - dark) * 0.8;
        const lit = Math.min(255, d[i + k] * (0.8 + 0.35 * level) * [1.08, 0.98, 0.84][k] + warm[k] * 0.2 * level);
        d[i + k] = Math.round(shaded + (lit - shaded) * Math.min(1, level * 1.3));
      }
    }
    ctx.putImageData(image, x0, y0);
  }

  /** Stars, some of which twinkle. */
  function stars(ctx, w, h, seed, count, inner) {
    const rand = rng(seed);
    for (let k = 0; k < count; k++) {
      const x = 2 + Math.floor(rand() * (w - 4)), y = 2 + Math.floor(rand() * h), bright = rand(), phase = Math.floor(rand() * 24);
      const dim = bright > 0.7 && (clock.at + phase) % 24 < 5;
      if (!inner || inner(x, y)) px(ctx, x, y, dim ? C.p4 : bright > 0.88 ? C.mist : bright > 0.6 ? C.p8 : C.p6);
    }
  }

  /** A row of firs up to the ground at y. */
  function firs(ctx, x0, x1, ground, seed, color, inner, [low, high] = [10, 22]) {
    const rand = rng(seed);
    for (let x = x0; x < x1; x += 5 + Math.floor(rand() * 5)) {
      const tall = low + Math.floor(rand() * (high - low));
      for (let y = 0; y < tall; y++) {
        const wide = Math.floor((y % 6) * 0.7 + y * 0.18);
        for (let i = -wide; i <= wide; i++) if (!inner || inner(x + i, ground - tall + y)) px(ctx, x + i, ground - tall + y, color);
      }
    }
  }

  /** The ground: a lit edge of grass on dark soil. */
  function soil(ctx, x0, x1, y0, y1, inner) {
    for (let x = x0; x < x1; x++) for (let y = y0; y < y1; y++) {
      if (!inner || inner(x, y)) px(ctx, x, y, y === y0 ? '#4c8a4a' : y === y0 + 1 ? '#2f6138' : (x * 7 + y * 13) % 11 === 0 ? C.p2 : C.p1);
    }
    for (let x = x0; x < x1; x++) if ((x * 5) % 7 === 0 && (!inner || inner(x, y0 + 2))) px(ctx, x, y0 + 2, '#2f6138');
  }

  /** Bits that fly apart from a spot. `t` (0..1) is how far they are. */
  function burst(ctx, x, y, t, colors, seed = 1, count = 10, reach = 9) {
    if (t <= 0 || t >= 1) return;
    const rand = rng(seed);
    for (let k = 0; k < count; k++) {
      const angle = rand() * Math.PI * 2, far = reach * (0.4 + 0.6 * rand()) * Math.sqrt(t);
      if (rand() > t * 0.7) px(ctx, Math.round(x + Math.cos(angle) * far), Math.round(y + Math.sin(angle) * far + 4 * t * t), colors[k % colors.length]);
    }
  }

  /**
   * The 32×32 mod icon: a big arrow in front of the night, with a tip of coal
   * that burns. In icon.gif the flame flickers; the first of its frames is icon.png.
   */
  function icon(f = 0) {
    const W = 32, H = 32, art = canvas(W, H), c = art.getContext('2d', { willReadFrequently: true });
    const inside = frame(c, W, H, 3, C.ink, null), inner = (x, y) => inside(x, y) && x > 0 && y > 0 && x < W - 1 && y < H - 1;
    for (let y = 0; y < H; y++) for (let x = 0; x < W; x++) if (inner(x, y)) px(c, x, y, dither(x, y, y / 31, C.p2, C.p4));
    [[5, 5, 0], [12, 3, 7], [4, 13, 13], [9, 9, 19], [27, 21, 4], [22, 27, 16], [28, 28, 10], [17, 24, 1]].forEach(([x, y, k]) => px(c, x, y, (f + k) % 24 < 6 ? C.p6 : C.p8));
    const pulse = 11 + Math.sin(2 * Math.PI * f / 12) * 0.8;
    glow(c, 23, 9, pulse + 2, ['#3b4a46', '#7a5a2c', '#c97a22', C.glow], inner);

    // u runs along the arrow from its tail to its tip, v across it.
    const data = Array.from({ length: H }, () => Array(W).fill(null));
    const set = (x, y, color) => { if (color && x >= 0 && y >= 0 && x < W && y < H) data[y][x] = color; };
    for (let y = 0; y < H; y++) for (let x = 0; x < W; x++) {
      const u = (x + 31 - y) / 2 - 5, v = x + y - 31;
      if (u >= 0 && u <= 18 && Math.abs(v) <= 1) set(x, y, v < 0 ? C.woodLight : v === 0 ? C.wood : C.woodDark);
      // Feathers: two vanes that lean back.
      const a = Math.abs(v), along = u + a * 0.5;
      if (a >= 2 && a <= 7 && along >= 1.5 && along <= 9) {
        const rib = Math.floor(along * 2) % 5 === 0;
        set(x, y, a === 7 || along > 8.2 ? (v < 0 ? C.mistDim : C.mistDark) : rib ? C.mistDark : v < 0 ? C.white : C.mistDim);
      }
    }
    const lump = (cx, cy, r) => {
      for (let y = 0; y < H; y++) for (let x = 0; x < W; x++) {
        const d = Math.hypot(x + 0.5 - cx, y + 0.5 - cy);
        if (d < r) set(x, y, (x - cx) + (y - cy) < -r * 0.55 ? '#6a6a78' : (x - cx) + (y - cy) < r * 0.2 ? '#3a3a44' : '#1b1b21');
      }
    };
    // The flame licks up around the coal.
    const flame = (reach, r, color) => {
      for (let y = 0; y < H; y++) for (let x = 0; x < W; x++) {
        const dy = 10 - (y + 0.5), lean = Math.sin(f * Math.PI / 6 + dy * 0.55) * 0.9 * Math.max(0, dy) / 6;
        const dx = x + 0.5 - 23.5 - lean, up = dy / reach;
        const wide = dy < 0 ? Math.sqrt(Math.max(0, 1 - (dy / r) ** 2)) * r : r * Math.pow(Math.max(0, 1 - up), 0.7);
        if (dy > -r && dy < reach && Math.abs(dx) < wide) set(x, y, color);
      }
    };
    const lick = Math.sin(2 * Math.PI * f / 8) * 0.7;
    flame(7.4 + lick, 5.6, C.glowDark);
    flame(5.8 + lick, 4.3, C.glow);
    lump(22, 11, 3.9);
    flame(4 + lick, 2.4, C.glowLight);
    const spr = outline({ w: W, h: H, data });
    spr.data.forEach((row, j) => row.forEach((color, i) => { if (color && inner(i - 1, j - 1)) px(c, i - 1, j - 1, color); }));
    [[27, 5, 0], [18, 4, 5], [28, 11, 9]].forEach(([x, y, k]) => { const t = ((f + k * 2) % 12) / 12; if (t < 0.7) px(c, x, y - Math.round(t * 3), t < 0.35 ? C.glowLight : C.glow); });

    frame(c, W, H, 3, C.ink, null);
    for (let y = 0; y < H; y++) for (let x = 0; x < W; x++) {
      if (!inner(x, y)) continue;
      const tl = !inner(x - 1, y) || !inner(x, y - 1), br = !inner(x + 1, y) || !inner(x, y + 1);
      if (tl && !br) px(c, x, y, C.p6);
      else if (br && !tl) px(c, x, y, C.p1);
    }
    return art;
  }

  /** Marks the page as finished once fonts are loaded (the renderer waits on this). */
  function ready() {
    document.fonts.ready.then(() => requestAnimationFrame(() => { document.body.dataset.ready = '1'; }));
  }

  function param(name, fallback) {
    const v = new URLSearchParams(location.search).get(name);
    return v === null ? fallback : v;
  }

  global.PX = {
    C, rng, canvas, px, rect, scaled, shade, mix, dither, vGradient, glow, sprite, bevel, mask, draw, compose,
    outline, shaded, spriteCanvas, texture, textures, S, heights, grain, frame, icon, arrows, turn, rock, night, stars, firs, soil, burst,
    clock, sway, loop, part, glint, flash, lit, twinkles, rise, show, ready, param,
  };
})(window);
