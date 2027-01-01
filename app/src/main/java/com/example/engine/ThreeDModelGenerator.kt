package com.example.engine

/**
 * 100% offline interactive 3D model generator & viewer (pure HTML5 Canvas 3D engine).
 * Requires zero internet or external CDN libraries (no Three.js CDN failures offline).
 * Supports touch orbit rotation, zoom, wireframe, auto-rotate, lighting, color presets,
 * live model switching, and real .OBJ mesh export for Blender/SketchUp/Unity.
 */
enum class ThreeDModelPreset(
    val id: String,
    val label: String,
    val keywords: List<String>,
    val description: String
) {
    CUBE("cube", "Cube", listOf("cube", "box", "block", "dice", "dabba"), "Beveled showcase cube with orbiting ring"),
    CAR("car", "Sports Car", listOf("car", "gaadi", "gadi", "vehicle", "lamborghini", "lambo", "ferrari", "porsche", "porche", "mustang", "bmw", "audi", "supercar", "sports car", "sedan", "suv"), "Detailed sports car with cabin, spoiler, alloys & lights"),
    BIKE("bike", "Sport Bike", listOf("bike", "motorcycle", "motorbike", "bullet", "ducati", "ninja", "sports bike", "bike racing"), "Sport motorcycle with fairing, forks, exhaust & alloys"),
    ROBOT("robot", "Robot", listOf("robot", "bot", "android", "mech", "humanoid", "ironman", "man"), "Stylized 3D robot with visor & limbs"),
    HOUSE("house", "House", listOf("house", "home", "ghar", "makan", "building", "villa", "room"), "3D house with pitched roof & base"),
    PLANET("planet", "Planet", listOf("planet", "saturn", "earth", "solar", "space", "globe", "moon", "duniya"), "Ringed planet with orbital ring"),
    SWORD("sword", "Sword", listOf("sword", "talwar", "blade", "knife", "katana", "weapon"), "Forged 3D blade, guard & hilt"),
    ROCKET("rocket", "Rocket", listOf("rocket", "spaceship", "missile", "space ship"), "Space rocket with nose cone & fins"),
    AIRPLANE("airplane", "Airliner", listOf("airplane", "aeroplane", "plane", "jet", "aircraft", "flight", "hawai jahaaz", "jahaz"), "Passenger airliner with fuselage, wings, engines & tail"),
    PYRAMID("pyramid", "Pyramid", listOf("pyramid", "temple", "mandir", "egypt", "tower", "cone"), "Classic 3D pyramid with stepped pedestal"),
    TORUS("torus", "Torus", listOf("torus", "donut", "ring", "wheel", "tyre", "loop"), "Smooth parametric 3D torus"),
    HEART("heart", "Heart", listOf("heart", "dil", "love", "pyaar"), "Extruded 3D geometric heart"),
    SPHERE("sphere", "Sphere", listOf("sphere", "ball", "orb", "football", "cricket"), "Faceted 3D shaded sphere"),
    CRYSTAL("crystal", "Crystal", listOf("crystal", "diamond", "gem", "heera", "jewel", "stone"), "Faceted octahedral diamond crystal"),
    GUITAR("guitar", "Guitar", listOf("guitar", "acoustic guitar", "music instrument", "gitar"), "Acoustic guitar with body, sound hole, neck & strings"),
    DRONE("drone", "Drone", listOf("drone", "quadcopter", "quad", "camera drone"), "Quadcopter drone with rotors, arms, camera & skids"),
    PHONE("phone", "Smartphone", listOf("phone", "smartphone", "mobile", "iphone", "android phone", "cellphone"), "Smartphone with lit screen, app icons & camera lenses"),
    TROPHY("trophy", "Trophy", listOf("trophy", "award", "prize", "cup", "winner", "champion"), "Gold champion trophy cup with handles, stem & base"),
    TREE("tree", "Pine Tree", listOf("tree", "pine", "ped", "plant", "christmas tree", "jungle"), "Layered low-poly pine tree with trunk & foliage"),
    HEADPHONES("headphones", "Headphones", listOf("headphones", "headphone", "earphones", "headset", "earbuds"), "Over-ear headphones with padded cups & headband");

    companion object {
        fun detectFromPrompt(prompt: String): ThreeDModelPreset {
            val lower = prompt.lowercase()
            return entries.firstOrNull { preset ->
                preset.keywords.any { kw -> lower.contains(kw) }
            } ?: CUBE
        }
    }
}

object ThreeDModelGenerator {

    fun generateViewerHtml(
        prompt: String,
        preset: ThreeDModelPreset = ThreeDModelPreset.detectFromPrompt(prompt)
    ): String {
        val safeTitle = prompt.trim().ifBlank { "${preset.label} 3D Model" }
            .replace("&", "&amp;")
            .replace("<", "&lt;")
            .replace(">", "&gt;")
            .replace("\"", "&quot;")
            .take(48)

        return """
<!DOCTYPE html>
<html lang="en">
<head>
<meta charset="UTF-8">
<meta name="viewport" content="width=device-width,initial-scale=1.0,maximum-scale=1.0,user-scalable=no">
<title>$safeTitle</title>
<style>
  * { box-sizing: border-box; margin: 0; padding: 0; -webkit-tap-highlight-color: transparent; }
  html, body {
    width: 100%; height: 100%; overflow: hidden;
    background: #050507; color: #f5f5f5;
    font-family: -apple-system, BlinkMacSystemFont, "Segoe UI", Roboto, sans-serif;
    touch-action: none; user-select: none;
  }
  canvas {
    position: fixed; inset: 0; width: 100%; height: 100%; display: block;
    background: radial-gradient(circle at 50% 42%, #191922 0%, #09090d 55%, #000 100%);
  }
  .hud-top {
    position: fixed; top: 10px; left: 12px; right: 12px;
    display: flex; align-items: center; justify-content: space-between;
    pointer-events: none; gap: 8px;
  }
  .badge {
    background: rgba(14,14,18,0.82); border: 1px solid rgba(255,255,255,0.16);
    padding: 6px 12px; border-radius: 999px; font-size: 11px; letter-spacing: 0.4px;
    backdrop-filter: blur(8px); white-space: nowrap; overflow: hidden; text-overflow: ellipsis;
  }
  .badge strong { color: #fff; }
  .hint { color: #a1a1aa; font-size: 10px; }
  .hud-bottom {
    position: fixed; bottom: 10px; left: 10px; right: 10px;
    background: rgba(12,12,16,0.86); border: 1px solid rgba(255,255,255,0.16);
    border-radius: 18px; padding: 8px 10px; backdrop-filter: blur(10px);
    display: flex; flex-direction: column; gap: 7px;
  }
  .row {
    display: flex; gap: 6px; overflow-x: auto; align-items: center;
    scrollbar-width: none; -webkit-overflow-scrolling: touch;
  }
  .row::-webkit-scrollbar { display: none; }
  button {
    border: 1px solid rgba(255,255,255,0.18); background: #17171d; color: #f5f5f5;
    padding: 6px 11px; border-radius: 999px; font-size: 11px; font-weight: 600;
    cursor: pointer; white-space: nowrap; flex-shrink: 0;
  }
  button.active { background: #ffffff; color: #000000; border-color: #ffffff; }
  .swatch {
    width: 22px; height: 22px; border-radius: 50%; border: 2px solid rgba(255,255,255,0.3);
    flex-shrink: 0; padding: 0;
  }
  .swatch.active { border-color: #fff; transform: scale(1.12); }
  #toast {
    position: fixed; top: 52px; left: 50%; transform: translateX(-50%);
    background: #fff; color: #000; font-size: 11px; font-weight: 700;
    padding: 6px 14px; border-radius: 999px; opacity: 0; pointer-events: none;
    transition: opacity .2s ease;
  }
  #toast.show { opacity: 1; }
  #objModal {
    position: fixed; inset: 0; background: rgba(0,0,0,0.82); display: none;
    align-items: center; justify-content: center; padding: 16px; z-index: 20;
  }
  #objModal.open { display: flex; }
  .modal-card {
    width: 100%; max-width: 440px; max-height: 75vh; background: #101015;
    border: 1px solid rgba(255,255,255,0.22); border-radius: 18px; padding: 14px;
    display: flex; flex-direction: column; gap: 10px;
  }
  .modal-card h3 { font-size: 14px; }
  .modal-card textarea {
    width: 100%; height: 200px; background: #07070a; color: #e4e4e7;
    border: 1px solid rgba(255,255,255,0.16); border-radius: 10px;
    padding: 8px; font-family: monospace; font-size: 10px; resize: none;
  }
</style>
</head>
<body>
<canvas id="c"></canvas>

<div class="hud-top">
  <div class="badge"><strong id="modelTitle">$safeTitle</strong> • <span id="polyInfo">0 faces</span></div>
  <div class="badge hint">Drag to rotate • Pinch/Zoom</div>
</div>
<div id="toast">Copied .OBJ</div>

<div class="hud-bottom">
  <div class="row" id="modelRow"></div>
  <div class="row">
    <button id="btnAuto" class="active">Auto-Rotate</button>
    <button id="btnWire">Wireframe</button>
    <button id="btnGrid" class="active">Grid</button>
    <button id="btnZoomIn">+</button>
    <button id="btnZoomOut">−</button>
    <button id="btnReset">Reset</button>
    <button id="btnToon">Anime</button>
    <button id="btnAnim">Anim: Turntable</button>
    <button id="btnRec">Clip</button>
    <button id="btnObj">Export .OBJ</button>
    <button class="swatch active" data-col="220,220,235" style="background:#dcdceb" title="Silver"></button>
    <button class="swatch" data-col="245,197,66" style="background:#f5c542" title="Gold"></button>
    <button class="swatch" data-col="56,189,248" style="background:#38bdf8" title="Cyan"></button>
    <button class="swatch" data-col="248,113,113" style="background:#f87171" title="Crimson"></button>
    <button class="swatch" data-col="74,222,128" style="background:#4ade80" title="Emerald"></button>
  </div>
</div>

<div id="objModal">
  <div class="modal-card">
    <h3>3D Mesh (.OBJ format for Blender / Unity)</h3>
    <textarea id="objText" readonly></textarea>
    <div class="row" style="justify-content:flex-end">
      <button id="btnCopyObj" class="active">Copy .OBJ</button>
      <button id="btnCloseObj">Close</button>
    </div>
  </div>
</div>

<script>
(() => {
  const canvas = document.getElementById('c');
  const ctx = canvas.getContext('2d');
  const polyInfo = document.getElementById('polyInfo');
  const modelTitle = document.getElementById('modelTitle');
  const toast = document.getElementById('toast');
  let W = 0, H = 0, DPR = Math.min(window.devicePixelRatio || 1, 2);

  function resize() {
    W = window.innerWidth; H = window.innerHeight;
    canvas.width = Math.floor(W * DPR); canvas.height = Math.floor(H * DPR);
    ctx.setTransform(DPR, 0, 0, DPR, 0, 0);
  }
  window.addEventListener('resize', resize);
  resize();

  // --- Geometry helpers ---
  function createMesh() { return { v: [], f: [] }; }
  function addBox(m, cx, cy, cz, sx, sy, sz, tint) {
    const x = sx / 2, y = sy / 2, z = sz / 2, o = m.v.length;
    const pts = [
      [-x,-y,-z],[x,-y,-z],[x,y,-z],[-x,y,-z],
      [-x,-y, z],[x,-y, z],[x,y, z],[-x,y, z]
    ];
    for (const p of pts) m.v.push([p[0]+cx, p[1]+cy, p[2]+cz]);
    const quads = [
      [0,3,2,1],[4,5,6,7],[0,1,5,4],
      [2,3,7,6],[0,4,7,3],[1,2,6,5]
    ];
    for (const q of quads) m.f.push({ idx: [o+q[0],o+q[1],o+q[2],o+q[3]], tint: tint || null });
  }
  function addCylinder(m, cx, cy, cz, rTop, rBot, h, segs, axis, tint) {
    const o = m.v.length, hh = h / 2;
    for (let i = 0; i < segs; i++) {
      const a = (i / segs) * Math.PI * 2;
      const c = Math.cos(a), s = Math.sin(a);
      const p1 = [c*rBot, -hh, s*rBot];
      const p2 = [c*rTop,  hh, s*rTop];
      for (const p of [p1, p2]) {
        if (axis === 'x') m.v.push([p[1]+cx, p[0]+cy, p[2]+cz]);
        else if (axis === 'z') m.v.push([p[0]+cx, p[2]+cy, p[1]+cz]);
        else m.v.push([p[0]+cx, p[1]+cy, p[2]+cz]);
      }
    }
    const botCenter = m.v.length; m.v.push(axis==='x'?[-hh+cx,cy,cz]:axis==='z'?[cx,cy,-hh+cz]:[cx,-hh+cy,cz]);
    const topCenter = m.v.length; m.v.push(axis==='x'?[hh+cx,cy,cz]:axis==='z'?[cx,cy,hh+cz]:[cx,hh+cy,cz]);
    for (let i = 0; i < segs; i++) {
      const n = (i + 1) % segs;
      const b0 = o + i*2, t0 = b0+1, b1 = o + n*2, t1 = b1+1;
      m.f.push({ idx: [b0, b1, t1, t0], tint: tint || null });
      m.f.push({ idx: [botCenter, b1, b0], tint: tint || null });
      m.f.push({ idx: [topCenter, t0, t1], tint: tint || null });
    }
  }
  function addSphere(m, cx, cy, cz, r, lat, lon, tint) {
    const o = m.v.length;
    for (let i = 0; i <= lat; i++) {
      const th = (i / lat) * Math.PI;
      const sinT = Math.sin(th), cosT = Math.cos(th);
      for (let j = 0; j < lon; j++) {
        const ph = (j / lon) * Math.PI * 2;
        m.v.push([cx + r * sinT * Math.cos(ph), cy + r * cosT, cz + r * sinT * Math.sin(ph)]);
      }
    }
    for (let i = 0; i < lat; i++) {
      for (let j = 0; j < lon; j++) {
        const nj = (j + 1) % lon;
        const a = o + i*lon + j, b = o + i*lon + nj;
        const c = o + (i+1)*lon + nj, d = o + (i+1)*lon + j;
        m.f.push({ idx: [a, d, c, b], tint: tint || null });
      }
    }
  }
  function addTorus(m, cx, cy, cz, R, r, segU, segV, tiltX, tint) {
    const o = m.v.length, ct = Math.cos(tiltX || 0), st = Math.sin(tiltX || 0);
    for (let i = 0; i < segU; i++) {
      const u = (i / segU) * Math.PI * 2, cu = Math.cos(u), su = Math.sin(u);
      for (let j = 0; j < segV; j++) {
        const v = (j / segV) * Math.PI * 2, cv = Math.cos(v), sv = Math.sin(v);
        const x = (R + r*cv) * cu;
        const y0 = r * sv;
        const z0 = (R + r*cv) * su;
        m.v.push([cx + x, cy + y0*ct - z0*st, cz + y0*st + z0*ct]);
      }
    }
    for (let i = 0; i < segU; i++) {
      const ni = (i + 1) % segU;
      for (let j = 0; j < segV; j++) {
        const nj = (j + 1) % segV;
        m.f.push({ idx: [o+i*segV+j, o+ni*segV+j, o+ni*segV+nj, o+i*segV+nj], tint: tint || null });
      }
    }
  }

  const BUILDERS = {
    cube() {
      const m = createMesh();
      addBox(m, 0, 0, 0, 1.55, 1.55, 1.55);
      addBox(m, 0, 0, 0, 1.72, 0.25, 1.72, [255,255,255]);
      addTorus(m, 0, 0, 0, 1.55, 0.06, 30, 8, 0.6, [180,180,200]);
      return m;
    },
    car() {
      const m = createMesh();
      // Main body (tint null -> follows the color swatch)
      addBox(m, 0, -0.30, 0, 1.52, 0.40, 3.15);            // lower chassis
      addBox(m, 0, -0.06, 0.55, 1.44, 0.22, 1.55);          // hood / front
      addBox(m, 0, -0.08, -1.12, 1.44, 0.26, 0.85);         // rear deck
      addBox(m, 0, -0.18, 0, 1.58, 0.14, 2.95);             // side skirt
      // Cabin glass + roof
      addBox(m, 0, 0.20, -0.18, 1.20, 0.40, 1.42, [34,44,60]);
      addBox(m, 0, 0.43, -0.22, 1.08, 0.09, 1.12);
      addBox(m, 0, 0.15, 0.56, 1.08, 0.15, 0.10, [34,44,60]);
      // Gold racing stripes
      addBox(m, 0, 0.065, 0.62, 0.20, 0.03, 1.35, [245,197,66]);
      addBox(m, 0, 0.485, -0.22, 0.18, 0.03, 0.95, [245,197,66]);
      // Rear spoiler
      addBox(m, 0, 0.17, -1.42, 1.42, 0.09, 0.30);
      addBox(m, -0.48, -0.02, -1.30, 0.09, 0.26, 0.09);
      addBox(m,  0.48, -0.02, -1.30, 0.09, 0.26, 0.09);
      // Mirrors
      addBox(m, -0.75, 0.26, 0.32, 0.16, 0.10, 0.12);
      addBox(m,  0.75, 0.26, 0.32, 0.16, 0.10, 0.12);
      // Lights
      addBox(m, -0.46, -0.20, 1.60, 0.36, 0.12, 0.07, [255,250,214]);
      addBox(m,  0.46, -0.20, 1.60, 0.36, 0.12, 0.07, [255,250,214]);
      addBox(m, -0.48, -0.18, -1.60, 0.38, 0.12, 0.07, [255,70,70]);
      addBox(m,  0.48, -0.18, -1.60, 0.38, 0.12, 0.07, [255,70,70]);
      // Wheels: tire + alloy + gold hub
      const wheels = [[-0.80,-0.44,0.98],[0.80,-0.44,0.98],[-0.80,-0.44,-1.02],[0.80,-0.44,-1.02]];
      for (const w of wheels) {
        addCylinder(m, w[0], w[1], w[2], 0.37, 0.37, 0.28, 14, 'x', [22,22,28]);
        const ox = w[0] > 0 ? 0.03 : -0.03;
        addCylinder(m, w[0]+ox, w[1], w[2], 0.22, 0.22, 0.30, 10, 'x', [205,208,220]);
        addCylinder(m, w[0]+ox*1.7, w[1], w[2], 0.08, 0.08, 0.32, 8, 'x', [245,197,66]);
      }
      return m;
    },
    bike() {
      const m = createMesh();
      for (const z of [0.88, -0.88]) {
        addCylinder(m, 0, -0.52, z, 0.44, 0.44, 0.20, 16, 'x', [20,20,26]);
        addCylinder(m,  0.11, -0.52, z, 0.24, 0.24, 0.05, 12, 'x', [205,208,220]);
        addCylinder(m, -0.11, -0.52, z, 0.24, 0.24, 0.05, 12, 'x', [205,208,220]);
        addCylinder(m, 0, -0.52, z, 0.08, 0.08, 0.24, 8, 'x', [245,197,66]);
      }
      addBox(m, 0, -0.28, 0.05, 0.42, 0.34, 0.50, [55,55,64]);
      addBox(m, 0, -0.02, 0.18, 0.52, 0.40, 0.85);
      addBox(m, 0, 0.20, 0.28, 0.44, 0.20, 0.55);
      addBox(m, 0, 0.24, -0.42, 0.40, 0.13, 0.62, [32,32,40]);
      addBox(m, 0, 0.06, 0.72, 0.34, 0.30, 0.10, [28,36,50]);
      addBox(m, 0, 0.10, 0.78, 0.22, 0.14, 0.06, [255,250,210]);
      addBox(m, 0, 0.22, -0.74, 0.26, 0.12, 0.06, [255,70,70]);
      addBox(m, -0.13, -0.18, 0.80, 0.07, 0.72, 0.07, [190,190,200]);
      addBox(m,  0.13, -0.18, 0.80, 0.07, 0.72, 0.07, [190,190,200]);
      addCylinder(m, 0, 0.34, 0.84, 0.045, 0.045, 0.72, 8, 'x', [40,40,48]);
      addCylinder(m, 0.30, -0.34, -0.55, 0.10, 0.12, 0.85, 10, 'z', [170,172,182]);
      return m;
    },
    airplane() {
      const m = createMesh();
      addCylinder(m, 0, 0, 0, 0.27, 0.30, 2.5, 18, 'z');
      addCylinder(m, 0, 0, 1.52, 0.03, 0.27, 0.62, 18, 'z');
      addCylinder(m, 0, 0.02, -1.42, 0.26, 0.10, 0.50, 14, 'z');
      addBox(m, 0, -0.06, 0.15, 3.30, 0.08, 0.78);
      addBox(m, 0, 0.10, -1.28, 1.25, 0.06, 0.34);
      addBox(m, 0, 0.42, -1.32, 0.08, 0.66, 0.46);
      addCylinder(m, -0.72, -0.20, 0.12, 0.13, 0.15, 0.50, 12, 'z', [185,188,198]);
      addCylinder(m,  0.72, -0.20, 0.12, 0.13, 0.15, 0.50, 12, 'z', [185,188,198]);
      addBox(m, 0, 0.17, 1.12, 0.34, 0.14, 0.22, [24,34,52]);
      for (let i = 0; i < 6; i++) {
        const z = 0.75 - i * 0.32;
        addBox(m, -0.275, 0.08, z, 0.03, 0.10, 0.13, [28,40,60]);
        addBox(m,  0.275, 0.08, z, 0.03, 0.10, 0.13, [28,40,60]);
      }
      return m;
    },
    robot() {
      const m = createMesh();
      addBox(m, 0, 1.02, 0, 0.72, 0.62, 0.62); // head
      addBox(m, 0, 1.04, 0.33, 0.54, 0.18, 0.06, [56,189,248]); // visor
      addCylinder(m, 0, 1.48, 0, 0.04, 0.05, 0.32, 8, 'y'); // antenna
      addSphere(m, 0, 1.68, 0, 0.09, 6, 8, [255,220,100]);
      addBox(m, 0, 0.16, 0, 1.05, 0.96, 0.58); // torso
      addBox(m, 0, 0.24, 0.31, 0.38, 0.32, 0.06, [56,189,248]); // core
      addBox(m, -0.78, 0.15, 0, 0.28, 0.85, 0.28); // left arm
      addBox(m,  0.78, 0.15, 0, 0.28, 0.85, 0.28); // right arm
      addBox(m, -0.28, -0.78, 0, 0.34, 0.88, 0.34); // left leg
      addBox(m,  0.28, -0.78, 0, 0.34, 0.88, 0.34); // right leg
      addBox(m, -0.28, -1.25, 0.12, 0.38, 0.16, 0.52, [45,45,55]); // feet
      addBox(m,  0.28, -1.25, 0.12, 0.38, 0.16, 0.52, [45,45,55]);
      return m;
    },
    house() {
      const m = createMesh();
      addBox(m, 0, -0.82, 0, 2.6, 0.18, 2.6, [60,72,64]); // lawn base
      addBox(m, 0, -0.15, 0, 1.8, 1.18, 1.5); // walls
      // Pitched roof prism
      const o = m.v.length;
      const pts = [[-1.08,0.44,-0.92],[1.08,0.44,-0.92],[1.08,0.44,0.92],[-1.08,0.44,0.92],[0,1.25,-0.92],[0,1.25,0.92]];
      for (const p of pts) m.v.push(p);
      m.f.push({ idx:[o+0,o+1,o+4], tint:[180,75,65] });
      m.f.push({ idx:[o+3,o+5,o+2], tint:[180,75,65] });
      m.f.push({ idx:[o+0,o+4,o+5,o+3], tint:[165,65,55] });
      m.f.push({ idx:[o+1,o+2,o+5,o+4], tint:[195,85,72] });
      m.f.push({ idx:[o+0,o+3,o+2,o+1], tint:[90,50,45] });
      addBox(m, 0, -0.45, 0.76, 0.42, 0.62, 0.06, [95,62,40]); // door
      addBox(m, -0.56, -0.05, 0.76, 0.34, 0.32, 0.05, [255,220,120]); // window
      addBox(m,  0.56, -0.05, 0.76, 0.34, 0.32, 0.05, [255,220,120]);
      addBox(m, 0.55, 0.92, -0.35, 0.28, 0.62, 0.28, [120,120,130]); // chimney
      return m;
    },
    planet() {
      const m = createMesh();
      addSphere(m, 0, 0, 0, 0.95, 12, 18);
      addTorus(m, 0, 0, 0, 1.55, 0.07, 32, 8, 1.15, [240,220,175]);
      addTorus(m, 0, 0, 0, 1.82, 0.04, 32, 6, 1.15, [200,190,170]);
      addSphere(m, 1.65, 0.55, 0.2, 0.2, 6, 10, [215,215,225]);
      return m;
    },
    sword() {
      const m = createMesh();
      addBox(m, 0, 0.55, 0, 0.24, 1.9, 0.07); // blade
      const o = m.v.length; // tip
      m.v.push([-0.12,1.5,-0.035],[0.12,1.5,-0.035],[0.12,1.5,0.035],[-0.12,1.5,0.035],[0,1.98,0]);
      m.f.push({ idx:[o+0,o+1,o+4], tint:null },{ idx:[o+1,o+2,o+4], tint:null });
      m.f.push({ idx:[o+2,o+3,o+4], tint:null },{ idx:[o+3,o+0,o+4], tint:null });
      addBox(m, 0, -0.44, 0, 0.92, 0.16, 0.22, [245,197,66]); // crossguard
      addCylinder(m, 0, -0.84, 0, 0.09, 0.08, 0.68, 8, 'y', [58,42,30]); // grip
      addSphere(m, 0, -1.24, 0, 0.15, 6, 8, [245,197,66]); // pommel
      return m;
    },
    rocket() {
      const m = createMesh();
      addCylinder(m, 0, 0.1, 0, 0.42, 0.45, 1.55, 14, 'y'); // body
      addCylinder(m, 0, 1.24, 0, 0.02, 0.42, 0.75, 14, 'y', [248,90,90]); // nose
      addSphere(m, 0, 0.35, 0.42, 0.16, 6, 8, [56,189,248]); // porthole
      for (let i = 0; i < 4; i++) {
        const a = (i * Math.PI) / 2;
        const fx = Math.cos(a) * 0.56, fz = Math.sin(a) * 0.56;
        addBox(m, fx, -0.58, fz, i%2===0?0.42:0.08, 0.58, i%2===0?0.08:0.42, [248,90,90]);
      }
      addCylinder(m, 0, -0.82, 0, 0.28, 0.18, 0.32, 10, 'y', [70,70,80]); // nozzle
      addCylinder(m, 0, -1.16, 0, 0.16, 0.02, 0.42, 8, 'y', [255,180,60]); // flame
      return m;
    },
    pyramid() {
      const m = createMesh();
      addBox(m, 0, -0.78, 0, 2.35, 0.22, 2.35, [90,85,78]);
      const o = m.v.length;
      m.v.push([-1.0,-0.67,-1.0],[1.0,-0.67,-1.0],[1.0,-0.67,1.0],[-1.0,-0.67,1.0],[0,1.25,0]);
      m.f.push({ idx:[o+0,o+1,o+4], tint:null });
      m.f.push({ idx:[o+1,o+2,o+4], tint:null });
      m.f.push({ idx:[o+2,o+3,o+4], tint:null });
      m.f.push({ idx:[o+3,o+0,o+4], tint:null });
      m.f.push({ idx:[o+0,o+3,o+2,o+1], tint:null });
      return m;
    },
    torus() {
      const m = createMesh();
      addTorus(m, 0, 0, 0, 1.05, 0.38, 28, 14, 0.45);
      return m;
    },
    heart() {
      const m = createMesh();
      const segs = 28, depth = 0.42, o = m.v.length;
      for (let i = 0; i < segs; i++) {
        const t = (i / segs) * Math.PI * 2;
        const x = 0.072 * (16 * Math.pow(Math.sin(t), 3));
        const y = 0.072 * (13*Math.cos(t) - 5*Math.cos(2*t) - 2*Math.cos(3*t) - Math.cos(4*t));
        m.v.push([x, y, depth/2]);
        m.v.push([x, y, -depth/2]);
      }
      const fc = m.v.length; m.v.push([0, 0, depth/2]);
      const bc = m.v.length; m.v.push([0, 0, -depth/2]);
      for (let i = 0; i < segs; i++) {
        const n = (i + 1) % segs;
        const f0 = o+i*2, b0 = f0+1, f1 = o+n*2, b1 = f1+1;
        m.f.push({ idx:[f0, f1, b1, b0], tint:[235,65,95] });
        m.f.push({ idx:[fc, f1, f0], tint:[248,90,120] });
        m.f.push({ idx:[bc, b0, b1], tint:[215,50,80] });
      }
      return m;
    },
    sphere() {
      const m = createMesh();
      addSphere(m, 0, 0, 0, 1.25, 14, 22);
      return m;
    },
    crystal() {
      const m = createMesh();
      const o = m.v.length, segs = 8;
      for (let i = 0; i < segs; i++) {
        const a = (i/segs)*Math.PI*2;
        m.v.push([Math.cos(a)*0.82, 0.28, Math.sin(a)*0.82]);
      }
      const top = m.v.length; m.v.push([0, 1.38, 0]);
      const bot = m.v.length; m.v.push([0, -1.25, 0]);
      for (let i = 0; i < segs; i++) {
        const n = (i+1)%segs;
        m.f.push({ idx:[o+i, o+n, top], tint:null });
        m.f.push({ idx:[o+n, o+i, bot], tint:null });
      }
      return m;
    },
    guitar() {
      const m = createMesh();
      addCylinder(m, 0, -0.62, 0, 0.50, 0.58, 0.20, 20, 'z', [150,86,44]);
      addCylinder(m, 0, -0.20, 0, 0.38, 0.46, 0.20, 20, 'z', [166,98,52]);
      addCylinder(m, 0, -0.46, 0.11, 0.17, 0.17, 0.04, 16, 'z', [24,14,9]);
      addBox(m, 0, 0.52, 0, 0.17, 1.28, 0.12, [96,58,32]);
      addBox(m, 0, 0.52, 0.075, 0.14, 1.22, 0.03, [42,28,18]);
      addBox(m, 0, 1.26, 0, 0.26, 0.32, 0.13, [120,72,40]);
      addBox(m, 0, -0.66, 0.12, 0.30, 0.08, 0.05, [40,24,14]);
      for (let i = -1; i <= 1; i++) {
        addBox(m, i*0.045, 0.34, 0.095, 0.012, 1.55, 0.012, [232,232,238]);
      }
      for (let i = 0; i < 3; i++) {
        addCylinder(m, -0.15, 1.18 + i*0.09, 0, 0.03, 0.03, 0.12, 8, 'x', [220,220,228]);
        addCylinder(m,  0.15, 1.18 + i*0.09, 0, 0.03, 0.03, 0.12, 8, 'x', [220,220,228]);
      }
      return m;
    },
    drone() {
      const m = createMesh();
      addBox(m, 0, 0.12, 0, 0.72, 0.26, 0.72);
      addSphere(m, 0, 0.30, 0, 0.20, 8, 12, [34,44,60]);
      addBox(m, 0, 0.12, 0, 1.95, 0.10, 0.16);
      addBox(m, 0, 0.12, 0, 0.16, 0.10, 1.95);
      const ends = [[0.98,0,0],[-0.98,0,0],[0,0,0.98],[0,0,-0.98]];
      for (const e of ends) {
        addCylinder(m, e[0], 0.16, e[2], 0.13, 0.13, 0.18, 10, 'y', [40,40,48]);
        addBox(m, e[0], 0.28, e[2], 0.62, 0.03, 0.10, [28,28,34]);
        addBox(m, e[0], 0.285, e[2], 0.10, 0.03, 0.62, [28,28,34]);
      }
      addBox(m, 0, -0.10, 0.30, 0.22, 0.18, 0.20, [28,28,36]);
      addCylinder(m, 0, -0.10, 0.42, 0.08, 0.08, 0.06, 12, 'z', [12,16,24]);
      addBox(m, -0.34, -0.28, 0, 0.06, 0.06, 0.95, [60,60,68]);
      addBox(m,  0.34, -0.28, 0, 0.06, 0.06, 0.95, [60,60,68]);
      return m;
    },
    phone() {
      const m = createMesh();
      addBox(m, 0, 0, 0, 0.86, 1.72, 0.12, [26,26,32]);
      addBox(m, 0, 0.02, 0.065, 0.76, 1.52, 0.03, [64,132,226]);
      const iconCols = [[248,113,113],[245,197,66],[74,222,128],[56,189,248],[192,132,252],[255,255,255]];
      let k = 0;
      for (let r = 0; r < 3; r++) for (let c = 0; c < 2; c++) {
        addBox(m, -0.19 + c*0.38, 0.42 - r*0.34, 0.085, 0.16, 0.16, 0.02, iconCols[k % iconCols.length]);
        k++;
      }
      addBox(m, 0, -0.66, 0.085, 0.26, 0.05, 0.02, [220,220,230]);
      addBox(m, -0.24, 0.70, 0.08, 0.24, 0.24, 0.05, [18,18,22]);
      addCylinder(m, -0.29, 0.74, 0.12, 0.06, 0.06, 0.04, 12, 'z', [8,10,16]);
      addCylinder(m, -0.19, 0.66, 0.12, 0.06, 0.06, 0.04, 12, 'z', [8,10,16]);
      addBox(m, 0, 0.80, 0.07, 0.22, 0.03, 0.02, [10,10,14]);
      return m;
    },
    trophy() {
      const m = createMesh();
      addBox(m, 0, -1.18, 0, 0.85, 0.20, 0.85, [120,78,28]);
      addBox(m, 0, -1.04, 0, 0.60, 0.10, 0.60, [150,100,36]);
      addCylinder(m, 0, -0.78, 0, 0.11, 0.15, 0.45, 12, 'y', [245,197,66]);
      addCylinder(m, 0, -0.30, 0, 0.44, 0.22, 0.62, 18, 'y', [250,205,80]);
      addTorus(m, 0, 0.02, 0, 0.44, 0.045, 24, 8, 0, [255,220,120]);
      addTorus(m, -0.46, -0.28, 0, 0.20, 0.045, 18, 8, 1.5708, [245,197,66]);
      addTorus(m,  0.46, -0.28, 0, 0.20, 0.045, 18, 8, 1.5708, [245,197,66]);
      addBox(m, 0, -0.30, 0.30, 0.26, 0.18, 0.05, [255,235,170]);
      return m;
    },
    tree() {
      const m = createMesh();
      addCylinder(m, 0, -1.05, 0, 0.13, 0.20, 0.80, 10, 'y', [108,68,38]);
      addCylinder(m, 0, -0.42, 0, 0.0, 0.78, 1.15, 12, 'y', [40,120,58]);
      addCylinder(m, 0, 0.28, 0, 0.0, 0.60, 1.00, 12, 'y', [52,142,68]);
      addCylinder(m, 0, 0.92, 0, 0.0, 0.42, 0.85, 12, 'y', [66,162,82]);
      return m;
    },
    headphones() {
      const m = createMesh();
      addTorus(m, 0, 0.18, 0, 0.62, 0.075, 26, 10, 1.5708, [38,38,46]);
      addCylinder(m, -0.62, -0.28, 0, 0.27, 0.27, 0.22, 16, 'x', [28,28,34]);
      addCylinder(m,  0.62, -0.28, 0, 0.27, 0.27, 0.22, 16, 'x', [28,28,34]);
      addCylinder(m, -0.70, -0.28, 0, 0.19, 0.19, 0.10, 14, 'x', [70,72,84]);
      addCylinder(m,  0.70, -0.28, 0, 0.19, 0.19, 0.10, 14, 'x', [70,72,84]);
      addBox(m, -0.62, 0.02, 0, 0.10, 0.34, 0.12, [48,48,58]);
      addBox(m,  0.62, 0.02, 0, 0.10, 0.34, 0.12, [48,48,58]);
      return m;
    }
  };

  const LABELS = {
    cube:'Cube', car:'Sports Car', bike:'Sport Bike', robot:'Robot', house:'House',
    planet:'Planet', sword:'Sword', rocket:'Rocket', airplane:'Airliner', pyramid:'Pyramid',
    torus:'Torus', heart:'Heart', sphere:'Sphere', crystal:'Crystal',
    guitar:'Guitar', drone:'Drone', phone:'Smartphone', trophy:'Trophy', tree:'Pine Tree', headphones:'Headphones'
  };

  let currentId = '${preset.id}';
  let mesh = BUILDERS[currentId]();
  let rotX = 0.42, rotY = -0.62, zoom = 1.0;
  let autoRotate = true, wireframe = false, showGrid = true;
  let baseColor = [220, 220, 235];
  let toon = false;
  let animMode = 0;
  let animT = 0;
  let recorder = null;
  let recChunks = [];

  function updateInfo() {
    polyInfo.textContent = mesh.f.length + ' faces • ' + mesh.v.length + ' verts';
    modelTitle.textContent = LABELS[currentId] || '3D Model';
  }
  updateInfo();

  // Build model switcher row
  const modelRow = document.getElementById('modelRow');
  Object.keys(LABELS).forEach(id => {
    const b = document.createElement('button');
    b.textContent = LABELS[id];
    if (id === currentId) b.classList.add('active');
    b.onclick = () => {
      currentId = id;
      mesh = BUILDERS[id]();
      updateInfo();
      modelRow.querySelectorAll('button').forEach(x => x.classList.remove('active'));
      b.classList.add('active');
    };
    modelRow.appendChild(b);
  });

  // Controls
  const btnAuto = document.getElementById('btnAuto');
  const btnWire = document.getElementById('btnWire');
  const btnGrid = document.getElementById('btnGrid');
  btnAuto.onclick = () => { autoRotate = !autoRotate; btnAuto.classList.toggle('active', autoRotate); };
  btnWire.onclick = () => { wireframe = !wireframe; btnWire.classList.toggle('active', wireframe); };
  btnGrid.onclick = () => { showGrid = !showGrid; btnGrid.classList.toggle('active', showGrid); };
  const btnToonB = document.getElementById('btnToon');
  const btnAnimB = document.getElementById('btnAnim');
  const btnRecB = document.getElementById('btnRec');
  btnToonB.onclick = () => { toon = !toon; btnToonB.textContent = toon ? 'Anime ✓' : 'Anime'; btnToonB.classList.toggle('active', toon); };
  btnAnimB.onclick = () => { animMode = (animMode + 1) % 3; btnAnimB.textContent = 'Anim: ' + ['Turntable','Bounce','Float'][animMode]; };
  btnRecB.onclick = startClip;
  document.getElementById('btnZoomIn').onclick = () => { zoom = Math.min(2.6, zoom + 0.18); };
  document.getElementById('btnZoomOut').onclick = () => { zoom = Math.max(0.45, zoom - 0.18); };
  document.getElementById('btnReset').onclick = () => { rotX = 0.42; rotY = -0.62; zoom = 1.0; };
  document.querySelectorAll('.swatch').forEach(sw => {
    sw.onclick = () => {
      baseColor = sw.dataset.col.split(',').map(Number);
      document.querySelectorAll('.swatch').forEach(x => x.classList.remove('active'));
      sw.classList.add('active');
    };
  });

  // 6-second clip recording via canvas.captureStream + MediaRecorder -> WebView bridge
  function startClip() {
    if (!window.HTMLCanvasElement || !HTMLCanvasElement.prototype.captureStream) {
      toast.textContent = 'Clip recording not supported in this WebView';
      toast.classList.add('show');
      setTimeout(() => toast.classList.remove('show'), 2500);
      return;
    }
    try {
      const stream = canvas.captureStream(30);
      const mime = (window.MediaRecorder && MediaRecorder.isTypeSupported && MediaRecorder.isTypeSupported('video/webm;codecs=vp9')) ? 'video/webm;codecs=vp9' : 'video/webm';
      recorder = new MediaRecorder(stream, { mimeType: mime, videoBitsPerSecond: 6000000 });
      recChunks = [];
      recorder.ondataavailable = e => { if (e.data && e.data.size > 0) recChunks.push(e.data); };
      recorder.onstop = () => {
        const blob = new Blob(recChunks, { type: 'video/webm' });
        const fr = new FileReader();
        fr.onload = () => {
          const b64 = String(fr.result).split(',')[1];
          if (window.GoldyBridge && GoldyBridge.onClip) { GoldyBridge.onClip(b64); }
          else {
            toast.textContent = 'Clip ready (' + Math.round(blob.size / 1024) + ' KB) - open in browser to save';
            toast.classList.add('show');
            setTimeout(() => toast.classList.remove('show'), 2500);
          }
        };
        fr.readAsDataURL(blob);
      };
      recorder.start(250);
      btnRecB.textContent = 'Recording...';
      btnRecB.classList.add('active');
      toast.textContent = 'Recording 6s clip...';
      toast.classList.add('show');
      setTimeout(() => toast.classList.remove('show'), 2500);
      setTimeout(() => { if (recorder && recorder.state === 'recording') recorder.stop(); }, 6000);
    } catch (e) {
      toast.textContent = 'Clip recording failed';
      toast.classList.add('show');
      setTimeout(() => toast.classList.remove('show'), 2500);
    }
  }

  // OBJ export
  function buildObj() {
    let out = '# Generated offline by Goldy 3D Studio\\no ' + currentId + '\\n';
    for (const v of mesh.v) out += 'v ' + v[0].toFixed(4) + ' ' + v[1].toFixed(4) + ' ' + v[2].toFixed(4) + '\\n';
    for (const f of mesh.f) out += 'f ' + f.idx.map(i => i + 1).join(' ') + '\\n';
    return out;
  }
  const objModal = document.getElementById('objModal');
  const objText = document.getElementById('objText');
  document.getElementById('btnObj').onclick = () => { objText.value = buildObj(); objModal.classList.add('open'); };
  document.getElementById('btnCloseObj').onclick = () => { objModal.classList.remove('open'); };
  document.getElementById('btnCopyObj').onclick = () => {
    objText.select();
    try { navigator.clipboard.writeText(objText.value); } catch (e) { document.execCommand('copy'); }
    toast.classList.add('show');
    setTimeout(() => toast.classList.remove('show'), 1400);
  };

  // Pointer & pinch gestures
  let dragging = false, lastX = 0, lastY = 0, lastPinch = 0;
  canvas.addEventListener('pointerdown', e => {
    dragging = true; lastX = e.clientX; lastY = e.clientY;
    autoRotate = false; btnAuto.classList.remove('active');
    canvas.setPointerCapture(e.pointerId);
  });
  canvas.addEventListener('pointermove', e => {
    if (!dragging) return;
    const dx = e.clientX - lastX, dy = e.clientY - lastY;
    rotY += dx * 0.011; rotX = Math.max(-1.45, Math.min(1.45, rotX + dy * 0.011));
    lastX = e.clientX; lastY = e.clientY;
  });
  const endDrag = () => { dragging = false; };
  canvas.addEventListener('pointerup', endDrag);
  canvas.addEventListener('pointercancel', endDrag);
  canvas.addEventListener('touchmove', e => {
    if (e.touches.length === 2) {
      const dx = e.touches[0].clientX - e.touches[1].clientX;
      const dy = e.touches[0].clientY - e.touches[1].clientY;
      const d = Math.hypot(dx, dy);
      if (lastPinch > 0) zoom = Math.max(0.45, Math.min(2.6, zoom * (d / lastPinch)));
      lastPinch = d;
    }
  }, { passive: true });
  canvas.addEventListener('touchend', () => { lastPinch = 0; }, { passive: true });
  canvas.addEventListener('wheel', e => {
    zoom = Math.max(0.45, Math.min(2.6, zoom * (e.deltaY > 0 ? 0.92 : 1.08)));
  }, { passive: true });

  // Projection
  function rotate(p, cx, sx, cy, sy) {
    const x1 = p[0]*cy + p[2]*sy;
    const z1 = -p[0]*sy + p[2]*cy;
    const y2 = p[1]*cx - z1*sx;
    const z2 = p[1]*sx + z1*cx;
    return [x1, y2, z2];
  }
  function project(p, fov, dist) {
    const s = fov / (dist + p[2]);
    return [W/2 + p[0]*s, H/2 - 18 - p[1]*s, p[2]];
  }

  const lightDir = [0.55, 0.72, -0.45];
  const lLen = Math.hypot(lightDir[0], lightDir[1], lightDir[2]);
  lightDir[0]/=lLen; lightDir[1]/=lLen; lightDir[2]/=lLen;

  function render() {
    ctx.clearRect(0, 0, W, H);
    if (toon) {
      const tgrad = ctx.createLinearGradient(0, 0, 0, H);
      tgrad.addColorStop(0, '#bfe3ff');
      tgrad.addColorStop(0.6, '#ffe9c4');
      tgrad.addColorStop(1, '#0a0a10');
      ctx.fillStyle = tgrad;
      ctx.fillRect(0, 0, W, H);
    }
    const fov = Math.min(W, H) * 0.95 * zoom;
    const dist = 5.4;
    animT += 0.016;
    if (autoRotate) rotY += 0.0085;
    const cx = Math.cos(rotX), sx = Math.sin(rotX);
    const cy = Math.cos(rotY), sy = Math.sin(rotY);

    // Subtle ground grid
    if (showGrid) {
      ctx.strokeStyle = 'rgba(255,255,255,0.08)';
      ctx.lineWidth = 1;
      const gy = -1.42;
      for (let i = -3; i <= 3; i++) {
        const a = project(rotate([i*0.8, gy, -2.4], cx, sx, cy, sy), fov, dist);
        const b = project(rotate([i*0.8, gy,  2.4], cx, sx, cy, sy), fov, dist);
        ctx.beginPath(); ctx.moveTo(a[0], a[1]); ctx.lineTo(b[0], b[1]); ctx.stroke();
        const c = project(rotate([-2.4, gy, i*0.8], cx, sx, cy, sy), fov, dist);
        const d = project(rotate([ 2.4, gy, i*0.8], cx, sx, cy, sy), fov, dist);
        ctx.beginPath(); ctx.moveTo(c[0], c[1]); ctx.lineTo(d[0], d[1]); ctx.stroke();
      }
    }

    const mScale = 1.0, mY = 0.0;
    if (animMode === 1) mY = Math.abs(Math.sin(animT * 2.1)) * 0.28;
    else if (animMode === 2) mY = Math.sin(animT * 1.4) * 0.12;
    const tv = mesh.v.map(p => {
      let q = [p[0] * mScale, p[1] * mScale + mY, p[2] * mScale];
      return rotate(q, cx, sx, cy, sy);
    });
    const faces = [];
    for (const f of mesh.f) {
      const p0 = tv[f.idx[0]], p1 = tv[f.idx[1]], p2 = tv[f.idx[2]];
      const ux = p1[0]-p0[0], uy = p1[1]-p0[1], uz = p1[2]-p0[2];
      const vx = p2[0]-p0[0], vy = p2[1]-p0[1], vz = p2[2]-p0[2];
      const nx = uy*vz - uz*vy, ny = uz*vx - ux*vz, nz = ux*vy - uy*vx;
      const nLen = Math.hypot(nx, ny, nz) || 1;
      let zSum = 0;
      for (const i of f.idx) zSum += tv[i][2];
      const diff = Math.abs((nx*lightDir[0] + ny*lightDir[1] + nz*lightDir[2]) / nLen);
      const shade = 0.28 + diff * 0.72;
      faces.push({ pts: f.idx.map(i => project(tv[i], fov, dist)), z: zSum / f.idx.length, shade, tint: f.tint });
    }
    faces.sort((a, b) => b.z - a.z);

    for (const f of faces) {
      ctx.beginPath();
      ctx.moveTo(f.pts[0][0], f.pts[0][1]);
      for (let i = 1; i < f.pts.length; i++) ctx.lineTo(f.pts[i][0], f.pts[i][1]);
      ctx.closePath();
      if (wireframe) {
        ctx.strokeStyle = 'rgba(' + (f.tint || baseColor).join(',') + ',0.9)';
        ctx.lineWidth = 1.1;
        ctx.stroke();
      } else {
        const col = f.tint || baseColor;
        let band = f.shade;
        if (toon) {
          band = f.shade > 0.66 ? 1.0 : (f.shade > 0.4 ? 0.72 : 0.45);
        }
        const r = Math.min(255, Math.round(col[0] * band));
        const g = Math.min(255, Math.round(col[1] * band));
        const b = Math.min(255, Math.round(col[2] * band));
        ctx.fillStyle = 'rgb(' + r + ',' + g + ',' + b + ')';
        ctx.fill();
        ctx.strokeStyle = toon ? 'rgba(15,12,20,0.95)' : 'rgba(255,255,255,0.14)';
        ctx.lineWidth = toon ? 1.6 : 0.75;
        ctx.stroke();
      }
    }
    requestAnimationFrame(render);
  }
  render();
})();
</script>
</body>
</html>
        """.trimIndent()
    }
}
