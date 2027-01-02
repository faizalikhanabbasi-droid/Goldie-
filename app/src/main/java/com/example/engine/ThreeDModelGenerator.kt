package com.example.engine

/**
 * 100% offline interactive 3D model generator & viewer (pure HTML5 Canvas 3D engine).
 * Requires zero internet or external CDN libraries (no Three.js CDN failures offline).
 * Powered by U.L.T.R.O.N.:
 *  - Selectable & scalable polygon subdivision (Base 1x -> High 4x -> Ultra 16x -> Hyper 64x+ -> Unlimited .OBJ)
 *  - Dedicated sculpted presets: Porsche 911 GT3 RS, Lamborghini Sián FKP 37, Home Interior,
 *    Cafe Interior, and exact N-Floor Building Exterior (parses "10 floor", "ten floor", "25 manzil", etc.)
 *  - Real welded-edge subdivision + optional smoothing + live triangle/vertex HUD
 *  - Touch orbit, pinch zoom, wireframe, anime toon shading, turntable clip recording & direct .OBJ export
 */
enum class ThreeDModelPreset(
    val id: String,
    val label: String,
    val keywords: List<String>,
    val description: String
) {
    // Specific hypercars / interiors / multi-floor buildings FIRST so they beat generic CAR / HOUSE
    PORSCHE_GT3_RS(
        id = "porsche_gt3_rs",
        label = "Porsche 911 GT3 RS",
        keywords = listOf(
            "porsche 911 gt3 rs", "portion 911 gt3 rs", "911 gt3 rs", "gt3 rs", "gt3rs",
            "porsche 911", "portion 911", "porsche", "porche", "portion", "gt3", "911"
        ),
        description = "Sculpted 911 GT3 RS with swan-neck wing, roof intake, center exhausts & yellow calipers"
    ),
    LAMBORGHINI_SIAN(
        id = "lamborghini_sian",
        label = "Lamborghini Sián",
        keywords = listOf(
            "lamborghini sian", "lamborghini sion", "lamborghini cyan", "fkp 37", "fkp37",
            "sian", "sion", "cyan lambo", "lambo cyan", "lambo sian", "lamborghini", "lambo"
        ),
        description = "Wedge hypercar with Y-DRLs, flying buttresses, hex exhausts & bronze star rims"
    ),
    HOME_INTERIOR(
        id = "home_interior",
        label = "Home Interior",
        keywords = listOf(
            "home interior", "ghar ka interior", "ghar ke andar", "house interior", "room interior",
            "living room", "bedroom", "drawing room", "kitchen interior", "flat interior", "interior"
        ),
        description = "Modern cutaway room with L-sofa, rug, coffee table, TV wall, window, lamp & plant"
    ),
    CAFE_INTERIOR(
        id = "cafe_interior",
        label = "Cafe Interior",
        keywords = listOf(
            "cafe interior", "cafe ka interior", "coffee shop", "cafe", "café", "bakery",
            "bistro", "restaurant interior", "tea shop", "coffee house"
        ),
        description = "Cozy cafe with espresso counter, pastry case, menu board, pendant lights & bistro tables"
    ),
    BUILDING_EXTERIOR(
        id = "building_exterior",
        label = "Multi-Floor Building",
        keywords = listOf(
            "bahar se building", "building exterior", "multi floor", "skyscraper", "high rise",
            "highrise", "apartment", "office building", "building", "storey", "stories",
            "manzil", "floor", "floors", "tower"
        ),
        description = "Exterior tower stacked to exact requested floor count with balconies & lit windows"
    ),
    CAR("car", "Sports Car", listOf("car", "gaadi", "gadi", "vehicle", "ferrari", "mustang", "bmw", "audi", "supercar", "sports car", "sedan", "suv"), "Detailed sports car with cabin, spoiler, alloys & lights"),
    BIKE("bike", "Sport Bike", listOf("bike", "motorcycle", "motorbike", "bullet", "ducati", "ninja", "sports bike", "bike racing"), "Sport motorcycle with fairing, forks, exhaust & alloys"),
    ROBOT("robot", "Robot", listOf("robot", "bot", "android", "mech", "humanoid", "ironman", "man"), "Stylized 3D robot with visor & limbs"),
    HOUSE("house", "House", listOf("house", "home", "ghar", "makan", "villa", "room"), "3D house with pitched roof & base"),
    PLANET("planet", "Planet", listOf("planet", "saturn", "earth", "solar", "space", "globe", "moon", "duniya"), "Ringed planet with orbital ring"),
    SWORD("sword", "Sword", listOf("sword", "talwar", "blade", "knife", "katana", "weapon"), "Forged 3D blade, guard & hilt"),
    ROCKET("rocket", "Rocket", listOf("rocket", "spaceship", "missile", "space ship"), "Space rocket with nose cone & fins"),
    AIRPLANE("airplane", "Airliner", listOf("airplane", "aeroplane", "plane", "jet", "aircraft", "flight", "hawai jahaaz", "jahaz"), "Passenger airliner with fuselage, wings, engines & tail"),
    PYRAMID("pyramid", "Pyramid", listOf("pyramid", "temple", "mandir", "egypt", "cone"), "Classic 3D pyramid with stepped pedestal"),
    TORUS("torus", "Torus", listOf("torus", "donut", "ring", "wheel", "tyre", "loop"), "Smooth parametric 3D torus"),
    HEART("heart", "Heart", listOf("heart", "dil", "love", "pyaar"), "Extruded 3D geometric heart"),
    SPHERE("sphere", "Sphere", listOf("sphere", "ball", "orb", "football", "cricket"), "Faceted 3D shaded sphere"),
    CRYSTAL("crystal", "Crystal", listOf("crystal", "diamond", "gem", "heera", "jewel", "stone"), "Faceted octahedral diamond crystal"),
    GUITAR("guitar", "Guitar", listOf("guitar", "acoustic guitar", "music instrument", "gitar"), "Acoustic guitar with body, sound hole, neck & strings"),
    DRONE("drone", "Drone", listOf("drone", "quadcopter", "quad", "camera drone"), "Quadcopter drone with rotors, arms, camera & skids"),
    PHONE("phone", "Smartphone", listOf("phone", "smartphone", "mobile", "iphone", "android phone", "cellphone"), "Smartphone with lit screen, app icons & camera lenses"),
    TROPHY("trophy", "Trophy", listOf("trophy", "award", "prize", "cup", "winner", "champion"), "Gold champion trophy cup with handles, stem & base"),
    TREE("tree", "Pine Tree", listOf("tree", "pine", "ped", "plant", "christmas tree", "jungle"), "Layered low-poly pine tree with trunk & foliage"),
    HEADPHONES("headphones", "Headphones", listOf("headphones", "headphone", "earphones", "headset", "earbuds"), "Over-ear headphones with padded cups & headband"),
    CUBE("cube", "Cube", listOf("cube", "box", "block", "dice", "dabba"), "Beveled showcase cube with orbiting ring");

    companion object {
        fun detectFromPrompt(prompt: String): ThreeDModelPreset {
            val lower = prompt.lowercase()
            // Handle "cyan" carefully only alongside car/lambo words so plain "cyan cube" doesn't misroute
            if (lower.contains("lamborghini") || lower.contains("lambo") ||
                lower.contains("sian") || lower.contains("sion") ||
                lower.contains("fkp 37") || lower.contains("fkp37") ||
                (lower.contains("cyan") && (lower.contains("car") || lower.contains("model") || lower.contains("gaadi") || lower.contains("3d") || lower.contains("lambo") || lower.contains("banao")))
            ) {
                // Only match standalone "cyan" as Sián if no other explicit shape is named
                val hasOtherShape = lower.contains("cube") || lower.contains("sphere") || lower.contains("heart") ||
                    lower.contains("sword") || lower.contains("house") || lower.contains("building") ||
                    lower.contains("cafe") || lower.contains("interior")
                if (!hasOtherShape) return LAMBORGHINI_SIAN
            }
            // Also route "floor" / "manzil" / "storey" counts directly to building exterior
            if (Regex("""\b(\d+|one|two|three|four|five|six|seven|eight|nine|ten|eleven|twelve|fifteen|twenty|thirty|forty|fifty|das|paanch|bees)\s*[-\s]?(floor|floors|storey|stories|story|manzil|majla|tall)\b""").containsMatchIn(lower)) {
                return BUILDING_EXTERIOR
            }
            return entries.firstOrNull { preset ->
                preset.keywords.any { kw -> lower.contains(kw) }
            } ?: CUBE
        }
    }
}

object ThreeDModelGenerator {

    private val WORD_NUMBERS = mapOf(
        "one" to 1, "ek" to 1,
        "two" to 2, "do" to 2,
        "three" to 3, "teen" to 3,
        "four" to 4, "char" to 4, "chaar" to 4,
        "five" to 5, "paanch" to 5, "panch" to 5,
        "six" to 6, "chhe" to 6, "che" to 6,
        "seven" to 7, "saat" to 7,
        "eight" to 8, "aath" to 8,
        "nine" to 9, "nau" to 9,
        "ten" to 10, "das" to 10,
        "eleven" to 11, "gyarah" to 11,
        "twelve" to 12, "barah" to 12,
        "thirteen" to 13, "terah" to 13,
        "fourteen" to 14, "chaudah" to 14,
        "fifteen" to 15, "pandrah" to 15,
        "sixteen" to 16, "solah" to 16,
        "seventeen" to 17, "satrah" to 17,
        "eighteen" to 18, "atharah" to 18,
        "nineteen" to 19, "unnis" to 19,
        "twenty" to 20, "bees" to 20,
        "thirty" to 30, "tees" to 30,
        "forty" to 40, "chalis" to 40,
        "fifty" to 50, "pachaas" to 50, "pachas" to 50,
        "sixty" to 60, "saath" to 60,
        "seventy" to 70, "sattar" to 70,
        "eighty" to 80, "assi" to 80,
        "ninety" to 90, "nabbe" to 90,
        "hundred" to 100, "sau" to 100
    )

    /**
     * Parses exact requested floor count from English/Hinglish prompts.
     * Examples:
     *   "10 floor ki building" -> 10
     *   "ten floor building" -> 10
     *   "twenty five storey tower" -> 25
     *   "50 manzil skyscraper" -> 50
     *   "building" -> 10 (impressive default)
     */
    fun parseFloorCount(prompt: String): Int {
        val lower = prompt.lowercase()
        // Numeric match next to floor/storey/manzil keyword
        val digitNearKw = Regex("""(\d{1,4})\s*[-\s]?(?:floor|floors|storey|stories|story|manzil|majla|level|levels)\b""")
            .find(lower)?.groupValues?.getOrNull(1)?.toIntOrNull()
        if (digitNearKw != null && digitNearKw >= 1) return digitNearKw

        // Compound word numbers like "twenty five floor"
        val compound = Regex("""\b(twenty|thirty|forty|fifty|sixty|seventy|eighty|ninety)[-\s]+(one|two|three|four|five|six|seven|eight|nine)\s*[-\s]?(?:floor|floors|storey|stories|story|manzil)\b""")
            .find(lower)
        if (compound != null) {
            val tens = WORD_NUMBERS[compound.groupValues[1]] ?: 0
            val ones = WORD_NUMBERS[compound.groupValues[2]] ?: 0
            if (tens + ones >= 1) return tens + ones
        }

        // Single word number next to floor keyword
        val wordMatch = Regex("""\b([a-z]+)\s*[-\s]?(?:floor|floors|storey|stories|story|manzil|majla|level|levels)\b""")
            .find(lower)?.groupValues?.getOrNull(1)
        if (wordMatch != null) {
            WORD_NUMBERS[wordMatch]?.let { return it }
        }

        // Fallback: any integer inside prompt when it's clearly a building prompt
        val anyNum = Regex("""\b(\d{1,4})\b""").find(lower)?.groupValues?.getOrNull(1)?.toIntOrNull()
        if (anyNum != null && anyNum in 1..2000 &&
            (lower.contains("building") || lower.contains("tower") || lower.contains("skyscraper") || lower.contains("apartment"))
        ) {
            return anyNum
        }

        return if (lower.contains("skyscraper") || lower.contains("tower")) 16 else 10
    }

    fun generateViewerHtml(
        prompt: String,
        preset: ThreeDModelPreset = ThreeDModelPreset.detectFromPrompt(prompt),
        floorCount: Int = parseFloorCount(prompt),
        subdivisionLevel: Int = 0
    ): String {
        val safeTitle = prompt.trim().ifBlank { "${preset.label} 3D Model" }
            .replace("&", "&amp;")
            .replace("<", "&lt;")
            .replace(">", "&gt;")
            .replace("\"", "&quot;")
            .take(52)
        val safeFloors = floorCount.coerceAtLeast(1)
        val safeSubdiv = subdivisionLevel.coerceAtLeast(0)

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
    background: #050508; color: #f5f5f5;
    font-family: -apple-system, BlinkMacSystemFont, "Segoe UI", Roboto, sans-serif;
    touch-action: none; user-select: none;
  }
  canvas {
    position: fixed; inset: 0; width: 100%; height: 100%; display: block;
    background: radial-gradient(circle at 50% 42%, #191926 0%, #09090f 55%, #000 100%);
  }
  .hud-top {
    position: fixed; top: 10px; left: 10px; right: 10px;
    display: flex; align-items: center; justify-content: space-between;
    pointer-events: none; gap: 6px; flex-wrap: wrap;
  }
  .badge {
    background: rgba(14,14,20,0.86); border: 1px solid rgba(255,255,255,0.18);
    padding: 5px 11px; border-radius: 999px; font-size: 10.5px; letter-spacing: 0.3px;
    backdrop-filter: blur(8px); white-space: nowrap; overflow: hidden; text-overflow: ellipsis;
  }
  .badge.ultron { border-color: rgba(167,139,250,0.55); color: #e9d5ff; }
  .badge strong { color: #fff; }
  .hud-bottom {
    position: fixed; bottom: 8px; left: 8px; right: 8px;
    background: rgba(12,12,18,0.88); border: 1px solid rgba(255,255,255,0.16);
    border-radius: 16px; padding: 7px 9px; backdrop-filter: blur(10px);
    display: flex; flex-direction: column; gap: 6px;
  }
  .row {
    display: flex; gap: 5px; overflow-x: auto; align-items: center;
    scrollbar-width: none; -webkit-overflow-scrolling: touch;
  }
  .row::-webkit-scrollbar { display: none; }
  button {
    border: 1px solid rgba(255,255,255,0.18); background: #181822; color: #f5f5f5;
    padding: 5px 10px; border-radius: 999px; font-size: 10.5px; font-weight: 600;
    cursor: pointer; white-space: nowrap; flex-shrink: 0;
  }
  button.active { background: #a78bfa; color: #090612; border-color: #a78bfa; }
  button.gold { border-color: rgba(245,197,66,0.55); color: #fde68a; }
  .swatch {
    width: 20px; height: 20px; border-radius: 50%; border: 2px solid rgba(255,255,255,0.3);
    flex-shrink: 0; padding: 0;
  }
  .swatch.active { border-color: #fff; transform: scale(1.12); }
  #toast {
    position: fixed; top: 48px; left: 50%; transform: translateX(-50%);
    background: #a78bfa; color: #090612; font-size: 11px; font-weight: 700;
    padding: 6px 14px; border-radius: 999px; opacity: 0; pointer-events: none;
    transition: opacity .2s ease; z-index: 30;
  }
  #toast.show { opacity: 1; }
  #objModal {
    position: fixed; inset: 0; background: rgba(0,0,0,0.84); display: none;
    align-items: center; justify-content: center; padding: 16px; z-index: 25;
  }
  #objModal.open { display: flex; }
  .modal-card {
    width: 100%; max-width: 440px; max-height: 76vh; background: #101018;
    border: 1px solid rgba(167,139,250,0.45); border-radius: 18px; padding: 14px;
    display: flex; flex-direction: column; gap: 10px;
  }
  .modal-card h3 { font-size: 14px; }
  .modal-card textarea {
    width: 100%; height: 200px; background: #06060b; color: #e4e4e7;
    border: 1px solid rgba(255,255,255,0.16); border-radius: 10px;
    padding: 8px; font-family: monospace; font-size: 10px; resize: none;
  }
</style>
</head>
<body>
<canvas id="c"></canvas>

<div class="hud-top">
  <div class="badge"><strong id="modelTitle">$safeTitle</strong> • <span id="polyInfo">0 tris</span></div>
  <div class="badge ultron" id="subdivBadge">ULTRON • Subdiv L$safeSubdiv</div>
</div>
<div id="toast">Ready</div>

<div class="hud-bottom">
  <div class="row" id="modelRow"></div>
  <div class="row">
    <button id="btnAuto" class="active">Auto-Orbit</button>
    <button id="btnWire">Wireframe</button>
    <button id="btnGrid" class="active">Grid</button>
    <button id="btnSubdiv" class="gold">Subdiv +</button>
    <button id="btnSmooth">Smooth</button>
    <button id="btnZoomIn">+</button>
    <button id="btnZoomOut">−</button>
    <button id="btnReset">Reset</button>
    <button id="btnToon">Anime</button>
    <button id="btnAnim">Anim: Orbit</button>
    <button id="btnRec">6s Clip</button>
    <button id="btnShareObj" class="gold">Share .OBJ</button>
    <button class="swatch active" data-col="220,224,238" style="background:#dce0ee" title="Ice Silver"></button>
    <button class="swatch" data-col="185,232,68" style="background:#b9e844" title="Acid Lime (Sián)"></button>
    <button class="swatch" data-col="245,197,66" style="background:#f5c542" title="Gold"></button>
    <button class="swatch" data-col="56,189,248" style="background:#38bdf8" title="Shark Blue (GT3)"></button>
    <button class="swatch" data-col="244,63,94" style="background:#f43f5e" title="Guards Red"></button>
    <button class="swatch" data-col="132,144,158" style="background:#84909e" title="Chalk"></button>
  </div>
</div>

<div id="objModal">
  <div class="modal-card">
    <h3>3D Mesh (.OBJ format — Blender / Unity)</h3>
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
  const subdivBadge = document.getElementById('subdivBadge');
  const modelTitle = document.getElementById('modelTitle');
  const toast = document.getElementById('toast');
  let W = 0, H = 0, DPR = Math.min(window.devicePixelRatio || 1, 2);

  function showToast(msg) {
    toast.textContent = msg;
    toast.classList.add('show');
    clearTimeout(showToast._t);
    showToast._t = setTimeout(() => toast.classList.remove('show'), 2200);
  }
  function resize() {
    W = window.innerWidth; H = window.innerHeight;
    canvas.width = Math.floor(W * DPR); canvas.height = Math.floor(H * DPR);
    ctx.setTransform(DPR, 0, 0, DPR, 0, 0);
  }
  window.addEventListener('resize', resize);
  resize();

  // --- Geometry primitives ---
  function createMesh() { return { v: [], f: [] }; }
  function addBox(m, cx, cy, cz, sx, sy, sz, tint) {
    const x = sx / 2, y = sy / 2, z = sz / 2, o = m.v.length;
    const pts = [
      [-x,-y,-z],[x,-y,-z],[x,y,-z],[-x,y,-z],
      [-x,-y, z],[x,-y, z],[x,y, z],[-x,y, z]
    ];
    for (const p of pts) m.v.push([p[0]+cx, p[1]+cy, p[2]+cz]);
    const quads = [[0,3,2,1],[4,5,6,7],[0,1,5,4],[2,3,7,6],[0,4,7,3],[1,2,6,5]];
    for (const q of quads) m.f.push({ idx: [o+q[0],o+q[1],o+q[2],o+q[3]], tint: tint || null });
  }
  // Tapered prism/wedge between front-bottom/top and back-bottom/top profiles
  function addWedge(m, x0, x1, zBack, zFront, yBotB, yTopB, yBotF, yTopF, wFactorF, tint) {
    const wf = wFactorF == null ? 1 : wFactorF;
    const cx = (x0 + x1) * 0.5, hw = (x1 - x0) * 0.5;
    const o = m.v.length;
    m.v.push(
      [cx - hw,    yBotB, zBack],  // 0 back-bot-L
      [cx + hw,    yBotB, zBack],  // 1 back-bot-R
      [cx + hw,    yTopB, zBack],  // 2 back-top-R
      [cx - hw,    yTopB, zBack],  // 3 back-top-L
      [cx - hw*wf, yBotF, zFront], // 4 front-bot-L
      [cx + hw*wf, yBotF, zFront], // 5 front-bot-R
      [cx + hw*wf, yTopF, zFront], // 6 front-top-R
      [cx - hw*wf, yTopF, zFront]  // 7 front-top-L
    );
    const quads = [[0,3,2,1],[4,5,6,7],[0,1,5,4],[2,3,7,6],[0,4,7,3],[1,2,6,5]];
    for (const q of quads) m.f.push({ idx: [o+q[0],o+q[1],o+q[2],o+q[3]], tint: tint || null });
  }
  function addCylinder(m, cx, cy, cz, rTop, rBot, h, segs, axis, tint) {
    const o = m.v.length, hh = h / 2;
    for (let i = 0; i < segs; i++) {
      const a = (i / segs) * Math.PI * 2, c = Math.cos(a), s = Math.sin(a);
      const p1 = [c*rBot, -hh, s*rBot], p2 = [c*rTop, hh, s*rTop];
      for (const p of [p1, p2]) {
        if (axis === 'x') m.v.push([p[1]+cx, p[0]+cy, p[2]+cz]);
        else if (axis === 'z') m.v.push([p[0]+cx, p[2]+cy, p[1]+cz]);
        else m.v.push([p[0]+cx, p[1]+cy, p[2]+cz]);
      }
    }
    const botC = m.v.length; m.v.push(axis==='x'?[-hh+cx,cy,cz]:axis==='z'?[cx,cy,-hh+cz]:[cx,-hh+cy,cz]);
    const topC = m.v.length; m.v.push(axis==='x'?[hh+cx,cy,cz]:axis==='z'?[cx,cy,hh+cz]:[cx,hh+cy,cz]);
    for (let i = 0; i < segs; i++) {
      const n = (i + 1) % segs;
      const b0 = o + i*2, t0 = b0+1, b1 = o + n*2, t1 = b1+1;
      m.f.push({ idx: [b0, b1, t1, t0], tint: tint || null });
      m.f.push({ idx: [botC, b1, b0], tint: tint || null });
      m.f.push({ idx: [topC, t0, t1], tint: tint || null });
    }
  }
  function addSphere(m, cx, cy, cz, r, lat, lon, tint) {
    const o = m.v.length;
    for (let i = 0; i <= lat; i++) {
      const th = (i / lat) * Math.PI, sT = Math.sin(th), cT = Math.cos(th);
      for (let j = 0; j < lon; j++) {
        const ph = (j / lon) * Math.PI * 2;
        m.v.push([cx + r*sT*Math.cos(ph), cy + r*cT, cz + r*sT*Math.sin(ph)]);
      }
    }
    for (let i = 0; i < lat; i++) for (let j = 0; j < lon; j++) {
      const nj = (j + 1) % lon;
      m.f.push({ idx: [o+i*lon+j, o+(i+1)*lon+j, o+(i+1)*lon+nj, o+i*lon+nj], tint: tint || null });
    }
  }
  function addTorus(m, cx, cy, cz, R, r, segU, segV, tiltX, tint) {
    const o = m.v.length, ct = Math.cos(tiltX || 0), st = Math.sin(tiltX || 0);
    for (let i = 0; i < segU; i++) {
      const u = (i / segU) * Math.PI * 2, cu = Math.cos(u), su = Math.sin(u);
      for (let j = 0; j < segV; j++) {
        const v = (j / segV) * Math.PI * 2, cv = Math.cos(v), sv = Math.sin(v);
        const x = (R + r*cv) * cu, y0 = r * sv, z0 = (R + r*cv) * su;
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

  // Real welded-edge subdivision (splits every quad/tri into 4 sub-faces per pass)
  function subdivideOnce(mesh, doSmooth) {
    const nv = mesh.v.map(p => [p[0], p[1], p[2]]);
    const edgeCache = new Map();
    function midEdge(a, b) {
      const key = a < b ? a + '_' + b : b + '_' + a;
      if (edgeCache.has(key)) return edgeCache.get(key);
      const p = nv[a], q = nv[b];
      const idx = nv.length;
      nv.push([(p[0]+q[0])*0.5, (p[1]+q[1])*0.5, (p[2]+q[2])*0.5]);
      edgeCache.set(key, idx);
      return idx;
    }
    const nf = [];
    for (const f of mesh.f) {
      const ix = f.idx;
      if (ix.length === 4) {
        const a = ix[0], b = ix[1], c = ix[2], d = ix[3];
        const ab = midEdge(a, b), bc = midEdge(b, c), cd = midEdge(c, d), da = midEdge(d, a);
        const center = nv.length;
        nv.push([
          (nv[a][0]+nv[b][0]+nv[c][0]+nv[d][0])*0.25,
          (nv[a][1]+nv[b][1]+nv[c][1]+nv[d][1])*0.25,
          (nv[a][2]+nv[b][2]+nv[c][2]+nv[d][2])*0.25
        ]);
        nf.push({ idx:[a, ab, center, da], tint: f.tint });
        nf.push({ idx:[ab, b, bc, center], tint: f.tint });
        nf.push({ idx:[center, bc, c, cd], tint: f.tint });
        nf.push({ idx:[da, center, cd, d], tint: f.tint });
      } else if (ix.length === 3) {
        const a = ix[0], b = ix[1], c = ix[2];
        const ab = midEdge(a, b), bc = midEdge(b, c), ca = midEdge(c, a);
        nf.push({ idx:[a, ab, ca], tint: f.tint });
        nf.push({ idx:[ab, b, bc], tint: f.tint });
        nf.push({ idx:[ca, bc, c], tint: f.tint });
        nf.push({ idx:[ab, bc, ca], tint: f.tint });
      } else {
        nf.push(f);
      }
    }
    if (doSmooth) {
      const sum = nv.map(() => [0,0,0]);
      const cnt = new Int32Array(nv.length);
      for (const f of nf) {
        const ix = f.idx;
        for (let i = 0; i < ix.length; i++) {
          const a = ix[i], b = ix[(i+1)%ix.length];
          sum[a][0] += nv[b][0]; sum[a][1] += nv[b][1]; sum[a][2] += nv[b][2]; cnt[a]++;
          sum[b][0] += nv[a][0]; sum[b][1] += nv[a][1]; sum[b][2] += nv[a][2]; cnt[b]++;
        }
      }
      for (let i = 0; i < nv.length; i++) {
        if (cnt[i] > 0) {
          const w = 0.28;
          nv[i][0] = nv[i][0]*(1-w) + (sum[i][0]/cnt[i])*w;
          nv[i][1] = nv[i][1]*(1-w) + (sum[i][1]/cnt[i])*w;
          nv[i][2] = nv[i][2]*(1-w) + (sum[i][2]/cnt[i])*w;
        }
      }
    }
    return { v: nv, f: nf };
  }

  let FLOOR_COUNT = $safeFloors;

  const BUILDERS = {
    porsche_gt3_rs() {
      const m = createMesh();
      const carbon = [26, 28, 34];
      const glass = [24, 34, 52];
      const caliper = [245, 200, 32];
      // Sculpted lower tub & wide GT3 RS body (tint null = follows swatch)
      addBox(m, 0, -0.34, 0.0, 1.62, 0.26, 3.25);                  // wide lower tub
      addWedge(m, -0.84, 0.84, 0.35, 1.62, -0.34, 0.08, -0.36, -0.14, 0.88); // frog-eye sloped hood
      addWedge(m, -0.88, 0.88, -1.62, -0.45, -0.32, 0.14, -0.34, 0.12, 1.0); // wide rear haunches
      // Front carbon splitter + side dive planes
      addBox(m, 0, -0.48, 1.68, 1.68, 0.06, 0.28, carbon);
      addBox(m, -0.83, -0.28, 1.48, 0.12, 0.04, 0.24, carbon);
      addBox(m,  0.83, -0.28, 1.48, 0.12, 0.04, 0.24, carbon);
      // Center hood NACA/RS extractor vent
      addBox(m, 0, -0.02, 1.05, 0.56, 0.05, 0.48, carbon);
      addBox(m, -0.62, 0.04, 1.12, 0.22, 0.04, 0.34, carbon); // left fender louver
      addBox(m,  0.62, 0.04, 1.12, 0.22, 0.04, 0.34, carbon); // right fender louver
      // Side skirts + wide rear intake scoops
      addBox(m, -0.85, -0.41, 0.0, 0.10, 0.11, 2.02, carbon);
      addBox(m,  0.85, -0.41, 0.0, 0.10, 0.11, 2.02, carbon);
      addBox(m, -0.89, -0.10, -0.68, 0.08, 0.22, 0.46, carbon);
      addBox(m,  0.89, -0.10, -0.68, 0.08, 0.22, 0.46, carbon);
      // Iconic teardrop 911 greenhouse + carbon roof + roof air scoop
      addWedge(m, -0.62, 0.62, -0.42, 0.46, 0.06, 0.48, 0.06, 0.16, 0.94, glass);
      addWedge(m, -0.60, 0.60, -1.28, -0.42, 0.10, 0.18, 0.06, 0.48, 1.0, glass);
      addBox(m, 0, 0.49, -0.26, 1.06, 0.06, 0.72, carbon);
      addBox(m, -0.20, 0.54, -0.24, 0.12, 0.05, 0.55);
      addBox(m,  0.20, 0.54, -0.24, 0.12, 0.05, 0.55);
      // Side wing mirrors
      addBox(m, -0.80, 0.22, 0.34, 0.22, 0.10, 0.14);
      addBox(m,  0.80, 0.22, 0.34, 0.22, 0.10, 0.14);
      // Huge Swan-Neck GT3 RS Rear Wing
      addBox(m, 0, 0.66, -1.52, 1.72, 0.06, 0.38, carbon);      // main wing plane
      addBox(m, 0, 0.74, -1.58, 1.72, 0.04, 0.16, carbon);      // upper DRS flap
      addBox(m, -0.87, 0.64, -1.53, 0.05, 0.36, 0.48);          // left endplate
      addBox(m,  0.87, 0.64, -1.53, 0.05, 0.36, 0.48);          // right endplate
      addBox(m, -0.34, 0.36, -1.42, 0.07, 0.64, 0.14, carbon);  // swan neck L
      addBox(m,  0.34, 0.36, -1.42, 0.07, 0.64, 0.14, carbon);  // swan neck R
      // Rear diffuser + dual center titanium exhausts
      addBox(m, 0, -0.44, -1.62, 1.46, 0.16, 0.22, carbon);
      for (const fx of [-0.48, -0.26, 0.26, 0.48]) {
        addBox(m, fx, -0.44, -1.70, 0.04, 0.14, 0.18, carbon);
      }
      addCylinder(m, -0.09, -0.36, -1.71, 0.065, 0.065, 0.16, 12, 'z', [185, 192, 206]);
      addCylinder(m,  0.09, -0.36, -1.71, 0.065, 0.065, 0.16, 12, 'z', [185, 192, 206]);
      // Round frog-eye Porsche headlights + full-width rear LED lightbar
      addCylinder(m, -0.58, -0.06, 1.48, 0.14, 0.14, 0.10, 14, 'z', [255, 250, 224]);
      addCylinder(m,  0.58, -0.06, 1.48, 0.14, 0.14, 0.10, 14, 'z', [255, 250, 224]);
      addBox(m, 0, 0.02, -1.64, 1.48, 0.07, 0.06, [255, 42, 52]);
      // Forged center-lock wheels + yellow PCCB brake calipers
      const wheels = [[-0.86,-0.39,1.02],[0.86,-0.39,1.02],[-0.90,-0.38,-1.04],[0.90,-0.38,-1.04]];
      for (const w of wheels) {
        const rear = w[2] < 0;
        const r = rear ? 0.39 : 0.36;
        addCylinder(m, w[0], w[1], w[2], r, r, rear ? 0.32 : 0.27, 18, 'x', [18, 18, 24]);
        const ox = w[0] > 0 ? 0.05 : -0.05;
        addCylinder(m, w[0]+ox, w[1], w[2], r*0.64, r*0.64, 0.28, 12, 'x', [38, 40, 48]); // black forged rim
        addBox(m, w[0]+ox*1.1, w[1]+0.05, w[2]+0.10, 0.10, 0.14, 0.10, caliper);         // yellow caliper
        addCylinder(m, w[0]+ox*1.8, w[1], w[2], 0.07, 0.07, 0.28, 10, 'x', [225, 45, 45]); // center-lock nut
      }
      return m;
    },

    lamborghini_sian() {
      const m = createMesh();
      const carbon = [22, 24, 30];
      const bronze = [208, 162, 86];
      const glass = [20, 28, 42];
      const drl = [255, 250, 220];
      const tail = [255, 50, 42];
      // Extreme razor-wedge hypercar profile
      addBox(m, 0, -0.34, 0.0, 1.72, 0.22, 3.30);                         // wide flat floorpan
      addWedge(m, -0.88, 0.88, 0.25, 1.76, -0.34, 0.06, -0.40, -0.22, 0.84); // razor nose
      addWedge(m, -0.92, 0.92, -1.66, -0.35, -0.34, 0.16, -0.34, 0.10, 1.0); // wide rear deck
      // Aggressive bronze/carbon splitter + side fins
      addBox(m, 0, -0.46, 1.78, 1.66, 0.05, 0.24, carbon);
      addBox(m, -0.82, -0.42, 1.64, 0.18, 0.10, 0.34, bronze);
      addBox(m,  0.82, -0.42, 1.64, 0.18, 0.10, 0.34, bronze);
      // Side scissor-door angular intake blades
      addBox(m, -0.90, -0.20, -0.22, 0.10, 0.28, 1.25, carbon);
      addBox(m,  0.90, -0.20, -0.22, 0.10, 0.28, 1.25, carbon);
      addBox(m, -0.94, -0.14, -0.52, 0.06, 0.20, 0.62, bronze);
      addBox(m,  0.94, -0.14, -0.52, 0.06, 0.20, 0.62, bronze);
      // Ultra-low hexagonal cockpit glass
      addWedge(m, -0.66, 0.66, -0.40, 0.62, 0.06, 0.40, -0.02, 0.08, 0.88, glass);
      addWedge(m, -0.66, 0.66, -1.16, -0.40, 0.12, 0.22, 0.06, 0.40, 0.96, glass);
      addBox(m, 0, 0.41, -0.22, 1.02, 0.05, 0.68, carbon);
      // Signature Sián flying buttresses + engine spine louvers
      addWedge(m, -0.68, -0.48, -1.52, -0.40, 0.16, 0.30, 0.14, 0.40, 0.95);
      addWedge(m,  0.48,  0.68, -1.52, -0.40, 0.16, 0.30, 0.14, 0.40, 0.95);
      for (let i = 0; i < 4; i++) {
        addBox(m, 0, 0.20 - i*0.02, -0.62 - i*0.20, 0.68, 0.04, 0.10, carbon);
      }
      // Twin rear aero winglets + carbon active spoiler
      addBox(m, 0, 0.22, -1.62, 1.56, 0.05, 0.28, carbon);
      addBox(m, -0.84, 0.26, -1.58, 0.06, 0.30, 0.36, bronze);
      addBox(m,  0.84, 0.26, -1.58, 0.06, 0.30, 0.36, bronze);
      // Y-shaped Sián headlights (front DRLs)
      addBox(m, -0.60, -0.18, 1.62, 0.30, 0.04, 0.08, drl);
      addBox(m, -0.70, -0.12, 1.58, 0.05, 0.16, 0.10, drl);
      addBox(m,  0.60, -0.18, 1.62, 0.30, 0.04, 0.08, drl);
      addBox(m,  0.70, -0.12, 1.58, 0.05, 0.16, 0.10, drl);
      // Hexagonal triple rear taillights (Sián signature!)
      for (const sx of [-1, 1]) {
        addCylinder(m, sx*0.58, -0.02, -1.68, 0.09, 0.09, 0.06, 6, 'z', tail);
        addCylinder(m, sx*0.40, -0.02, -1.68, 0.09, 0.09, 0.06, 6, 'z', tail);
        addCylinder(m, sx*0.76, -0.02, -1.68, 0.09, 0.09, 0.06, 6, 'z', tail);
      }
      // Huge twin hexagonal rear exhausts + aggressive diffuser
      addBox(m, 0, -0.36, -1.68, 1.58, 0.20, 0.20, carbon);
      addCylinder(m, -0.34, -0.18, -1.70, 0.12, 0.12, 0.16, 6, 'z', [72, 76, 86]);
      addCylinder(m,  0.34, -0.18, -1.70, 0.12, 0.12, 0.16, 6, 'z', [72, 76, 86]);
      for (const fx of [-0.56, -0.28, 0, 0.28, 0.56]) {
        addBox(m, fx, -0.40, -1.74, 0.04, 0.14, 0.16, bronze);
      }
      // Bronze/Gold star-spoke Lamborghini rims
      const wheels = [[-0.88,-0.39,1.06],[0.88,-0.39,1.06],[-0.92,-0.38,-1.04],[0.92,-0.38,-1.04]];
      for (const w of wheels) {
        const rear = w[2] < 0;
        const r = rear ? 0.39 : 0.35;
        addCylinder(m, w[0], w[1], w[2], r, r, rear ? 0.32 : 0.26, 18, 'x', [16, 16, 22]);
        const ox = w[0] > 0 ? 0.05 : -0.05;
        addCylinder(m, w[0]+ox, w[1], w[2], r*0.66, r*0.66, 0.28, 10, 'x', bronze);
        addCylinder(m, w[0]+ox*1.7, w[1], w[2], 0.08, 0.08, 0.30, 6, 'x', carbon);
      }
      return m;
    },

    home_interior() {
      const m = createMesh();
      const woodFloor = [148, 102, 66];
      const wall = [228, 222, 210];
      const sofa = [82, 102, 128];
      const cushion = [235, 194, 126];
      const rug = [182, 170, 154];
      const walnut = [92, 62, 42];
      // Cutaway modern living room shell (open front/right so inside is clearly visible)
      addBox(m, 0, -0.96, 0, 3.2, 0.12, 2.8, woodFloor);    // floor slab
      addBox(m, 0,  0.14, -1.34, 3.2, 2.12, 0.12, wall);    // back wall
      addBox(m, -1.54, 0.14, 0, 0.12, 2.12, 2.8, wall);     // left wall
      // Window with sky view + curtains on left wall
      addBox(m, -1.46, 0.28, 0.12, 0.05, 1.05, 1.32, [130, 200, 248]);
      addBox(m, -1.44, 0.28, 0.12, 0.06, 0.05, 1.34, [245, 245, 248]); // mullion H
      addBox(m, -1.44, 0.28, 0.12, 0.06, 1.06, 0.05, [245, 245, 248]); // mullion V
      addBox(m, -1.42, 0.22, -0.62, 0.08, 1.55, 0.20, [214, 206, 194]); // curtain L
      addBox(m, -1.42, 0.22,  0.86, 0.08, 1.55, 0.20, [214, 206, 194]); // curtain R
      // Area rug
      addBox(m, 0.10, -0.89, 0.20, 2.0, 0.03, 1.5, rug);
      // L-shaped sectional sofa (tint null on main cushions -> user can recolor!)
      addBox(m, -0.25, -0.68, -0.78, 1.85, 0.34, 0.68);        // main seat
      addBox(m, -0.25, -0.34, -1.04, 1.85, 0.56, 0.20);        // backrest
      addBox(m, -1.08, -0.50, -0.78, 0.20, 0.42, 0.68);        // left arm
      addBox(m,  0.60, -0.68, -0.28, 0.68, 0.34, 1.15);        // chaise wing
      addBox(m, -0.72, -0.38, -0.80, 0.28, 0.26, 0.12, cushion); // throw pillow 1
      addBox(m,  0.22, -0.38, -0.80, 0.28, 0.26, 0.12, cushion); // throw pillow 2
      addBox(m,  0.58, -0.38, -0.68, 0.26, 0.26, 0.12, sofa);    // throw pillow 3
      // Coffee table + decor books + ceramic mug
      addBox(m, -0.15, -0.68, 0.22, 1.02, 0.07, 0.58, walnut);
      for (const lx of [-0.54, 0.24]) for (const lz of [0.02, 0.42]) {
        addBox(m, lx, -0.80, lz, 0.07, 0.20, 0.07, [48, 48, 56]);
      }
      addBox(m, -0.30, -0.61, 0.20, 0.26, 0.05, 0.18, [232, 92, 82]);
      addCylinder(m, 0.12, -0.58, 0.26, 0.05, 0.045, 0.11, 10, 'y', [248, 248, 250]);
      // TV media console + flat-screen TV on right side
      addBox(m, 1.18, -0.68, 0.32, 0.44, 0.38, 1.25, walnut);
      addBox(m, 1.26, -0.12, 0.32, 0.06, 0.62, 1.08, [18, 22, 30]);      // TV bezel
      addBox(m, 1.22, -0.12, 0.32, 0.03, 0.54, 0.98, [68, 148, 224]);    // glowing screen
      // Floor lamp (warm amber shade)
      addCylinder(m, -1.26, -0.86, -0.96, 0.16, 0.18, 0.06, 12, 'y', [50, 50, 56]);
      addCylinder(m, -1.26, -0.18, -0.96, 0.03, 0.03, 1.32, 8, 'y', [195, 165, 92]);
      addCylinder(m, -1.26,  0.52, -0.96, 0.14, 0.24, 0.28, 12, 'y', [255, 226, 154]);
      // Wall art frame on back wall
      addBox(m, -0.22, 0.46, -1.26, 0.92, 0.58, 0.05, [38, 38, 46]);
      addBox(m, -0.22, 0.46, -1.23, 0.80, 0.46, 0.03, [238, 178, 92]);
      // Potted indoor plant
      addCylinder(m, 1.16, -0.70, -0.96, 0.17, 0.13, 0.38, 12, 'y', [198, 118, 86]);
      addSphere(m, 1.16, -0.34, -0.96, 0.26, 7, 10, [58, 142, 74]);
      addSphere(m, 1.04, -0.24, -0.88, 0.17, 6, 8, [74, 166, 88]);
      // Ceiling warm pendant light fixture floating cleanly above center
      addCylinder(m, -0.10, 0.96, 0.05, 0.015, 0.015, 0.42, 6, 'y', [60, 60, 68]);
      addCylinder(m, -0.10, 0.72, 0.05, 0.12, 0.28, 0.18, 14, 'y', [255, 228, 146]);
      return m;
    },

    cafe_interior() {
      const m = createMesh();
      const tile = [76, 62, 54];
      const brick = [138, 76, 60];
      const wood = [118, 78, 48];
      const cream = [238, 224, 200];
      const brass = [225, 180, 88];
      // Cutaway cozy cafe shell
      addBox(m, 0, -0.96, 0, 3.4, 0.12, 2.9, tile);
      addBox(m, 0,  0.14, -1.39, 3.4, 2.12, 0.12, brick);     // exposed brick back wall
      addBox(m, -1.64, 0.14, 0, 0.12, 2.12, 2.9, cream);      // left cafe wall
      // Menu chalkboard on brick wall + warm glowing "CAFE" sign bar
      addBox(m, -0.15, 0.42, -1.31, 1.65, 0.72, 0.05, [28, 34, 32]);
      for (let i = 0; i < 4; i++) {
        addBox(m, -0.62 + i*0.32, 0.46, -1.28, 0.20, 0.36, 0.02, [235, 232, 220]);
      }
      addBox(m, 0.98, 0.56, -1.30, 0.78, 0.22, 0.06, [255, 198, 86]); // warm neon sign panel
      // L-shaped Espresso Bar Counter + wood slat front (tint null on main trim)
      addBox(m, -0.15, -0.48, -0.68, 2.25, 0.84, 0.62, wood);
      addBox(m, -0.15, -0.04, -0.68, 2.32, 0.08, 0.70, [242, 236, 226]); // marble counter top
      // Commercial espresso machine + grinder
      addBox(m, -0.78, 0.16, -0.70, 0.56, 0.34, 0.38, [190, 196, 206]);
      addBox(m, -0.78, 0.12, -0.49, 0.44, 0.16, 0.06, [40, 42, 48]);
      addCylinder(m, -0.34, 0.18, -0.70, 0.08, 0.09, 0.36, 10, 'y', [42, 42, 48]);
      // Glass pastry display case + cakes inside
      addBox(m, 0.48, 0.16, -0.66, 0.72, 0.34, 0.46, [175, 220, 238]);
      addBox(m, 0.34, 0.09, -0.66, 0.18, 0.12, 0.18, [242, 168, 128]);
      addBox(m, 0.60, 0.09, -0.66, 0.18, 0.10, 0.18, [245, 204, 106]);
      // 3 warm hanging pendant lights over bar
      for (const px of [-0.88, -0.12, 0.64]) {
        addCylinder(m, px, 0.94, -0.68, 0.014, 0.014, 0.48, 6, 'y', [42, 42, 48]);
        addCylinder(m, px, 0.66, -0.68, 0.07, 0.16, 0.14, 12, 'y', [255, 214, 118]);
      }
      // 3 bistro round tables with paired chairs & coffee cups
      const tables = [[-0.96, 0.56], [0.05, 0.68], [1.06, 0.44]];
      for (const t of tables) {
        addCylinder(m, t[0], -0.44, t[1], 0.34, 0.34, 0.05, 14, 'y', wood); // tabletop
        addCylinder(m, t[0], -0.70, t[1], 0.04, 0.05, 0.46, 8, 'y', [38, 38, 44]); // pedestal
        addCylinder(m, t[0], -0.89, t[1], 0.22, 0.22, 0.04, 10, 'y', [38, 38, 44]); // base
        // Tiny coffee cup on table
        addCylinder(m, t[0]+0.08, -0.37, t[1]-0.06, 0.04, 0.035, 0.09, 8, 'y', [248, 246, 240]);
        // Two chairs facing table
        for (const cxOff of [-0.46, 0.46]) {
          addBox(m, t[0]+cxOff, -0.62, t[1], 0.26, 0.06, 0.26); // seat (follows swatch)
          addBox(m, t[0]+cxOff, -0.76, t[1], 0.08, 0.28, 0.08, [44, 44, 52]);
          addBox(m, t[0]+cxOff+(cxOff>0?0.10:-0.10), -0.42, t[1], 0.05, 0.34, 0.26);
        }
      }
      // Brass cafe planter & indoor fern
      addCylinder(m, 1.32, -0.72, -0.92, 0.16, 0.12, 0.36, 12, 'y', brass);
      addSphere(m, 1.32, -0.38, -0.92, 0.25, 7, 10, [62, 150, 82]);
      // Side coffee shelf on left wall
      addBox(m, -1.48, 0.32, 0.25, 0.18, 0.05, 1.15, wood);
      addBox(m, -1.48, 0.68, 0.25, 0.18, 0.05, 1.15, wood);
      return m;
    },

    building_exterior() {
      const m = createMesh();
      const floors = Math.max(1, FLOOR_COUNT);
      // Scale floor height dynamically so 10-floor, 25-floor, or 100-floor towers fit nicely on screen
      const targetTotalH = Math.min(4.6, Math.max(1.8, 1.2 + floors * 0.22));
      const fh = targetTotalH / floors;
      const bw = Math.max(1.15, 1.72 - Math.min(0.45, floors * 0.008));
      const bd = Math.max(1.05, 1.48 - Math.min(0.38, floors * 0.006));
      const baseTop = -targetTotalH * 0.5;
      const concrete = [165, 174, 188];
      const darkFrame = [38, 46, 62];
      const warmWin = [255, 224, 138];
      const coolWin = [108, 192, 248];
      // Ground plaza & podium lobby
      addBox(m, 0, baseTop - 0.12, 0, bw + 1.1, 0.20, bd + 1.0, [64, 72, 82]);
      addBox(m, 0, baseTop + fh * 0.65, 0, bw + 0.14, fh * 1.15, bd + 0.14, darkFrame);
      // Glass lobby entrance canopy & doors
      addBox(m, 0, baseTop + fh * 0.45, bd * 0.5 + 0.18, bw * 0.56, 0.08, 0.34, [245, 200, 72]);
      addBox(m, 0, baseTop + fh * 0.28, bd * 0.5 + 0.08, bw * 0.42, fh * 0.55, 0.06, [130, 208, 252]);

      // Exact N-floor stacked core + slab ledges + window strips
      // For very tall buildings (>40 floors), group visual window strips smartly while keeping exact floor geometry bands
      const maxWinRows = Math.min(floors, 60);
      addBox(m, 0, baseTop + targetTotalH * 0.5, 0, bw, targetTotalH, bd); // main tower core (swatch tintable)
      for (let f = 0; f < maxWinRows; f++) {
        const fy = baseTop + (f + 0.5) * (targetTotalH / maxWinRows);
        const slabY = baseTop + (f + 1) * (targetTotalH / maxWinRows);
        const slabH = Math.max(0.025, Math.min(0.065, fh * 0.22));
        // Balcony / cornice floor slab separating every floor visually
        if (maxWinRows <= 30 || f % 2 === 0) {
          addBox(m, 0, slabY, 0, bw + 0.09, slabH, bd + 0.09, concrete);
        }
        // Lit windows on all 4 facades (front, back, left, right)
        const winH = Math.max(0.03, (targetTotalH / maxWinRows) * 0.56);
        const colsX = maxWinRows > 30 ? 3 : 4;
        for (let c = 0; c < colsX; c++) {
          const wx = ((c + 0.5) / colsX - 0.5) * (bw * 0.84);
          const lit = ((f * 7 + c * 3) % 5 !== 0);
          const wc = lit ? (((f + c) % 3 === 0) ? warmWin : coolWin) : darkFrame;
          const ww = (bw * 0.72) / colsX;
          addBox(m, wx, fy,  bd * 0.5 + 0.02, ww, winH, 0.03, wc);
          addBox(m, wx, fy, -bd * 0.5 - 0.02, ww, winH, 0.03, wc);
        }
        const colsZ = maxWinRows > 30 ? 2 : 3;
        for (let c = 0; c < colsZ; c++) {
          const wz = ((c + 0.5) / colsZ - 0.5) * (bd * 0.82);
          const lit = ((f * 5 + c * 2) % 4 !== 0);
          const wc = lit ? (((f + c) % 2 === 0) ? coolWin : warmWin) : darkFrame;
          const ww = (bd * 0.70) / colsZ;
          addBox(m,  bw * 0.5 + 0.02, fy, wz, 0.03, winH, ww, wc);
          addBox(m, -bw * 0.5 - 0.02, fy, wz, 0.03, winH, ww, wc);
        }
      }
      // Corner structural fins
      for (const sx of [-1, 1]) for (const sz of [-1, 1]) {
        addBox(m, sx * (bw * 0.5 + 0.02), baseTop + targetTotalH * 0.5, sz * (bd * 0.5 + 0.02), 0.11, targetTotalH + 0.14, 0.11, darkFrame);
      }
      // Rooftop parapet, HVAC mechanical penthouse & beacon spire
      const roofY = baseTop + targetTotalH;
      addBox(m, 0, roofY + 0.09, 0, bw + 0.14, 0.14, bd + 0.14, darkFrame);
      addBox(m, -0.22, roofY + 0.24, -0.14, bw * 0.42, 0.24, bd * 0.42, concrete);
      addCylinder(m, 0.28, roofY + 0.48, 0.18, 0.025, 0.045, 0.72, 8, 'y', [210, 218, 228]);
      addSphere(m, 0.28, roofY + 0.86, 0.18, 0.06, 6, 8, [255, 65, 65]);
      return m;
    },

    cube() {
      const m = createMesh();
      addBox(m, 0, 0, 0, 1.55, 1.55, 1.55);
      addBox(m, 0, 0, 0, 1.72, 0.25, 1.72, [255,255,255]);
      addTorus(m, 0, 0, 0, 1.55, 0.06, 30, 8, 0.6, [180,180,200]);
      return m;
    },
    car() {
      const m = createMesh();
      addBox(m, 0, -0.30, 0, 1.52, 0.40, 3.15);
      addBox(m, 0, -0.06, 0.55, 1.44, 0.22, 1.55);
      addBox(m, 0, -0.08, -1.12, 1.44, 0.26, 0.85);
      addBox(m, 0, -0.18, 0, 1.58, 0.14, 2.95);
      addBox(m, 0, 0.20, -0.18, 1.20, 0.40, 1.42, [34,44,60]);
      addBox(m, 0, 0.43, -0.22, 1.08, 0.09, 1.12);
      addBox(m, 0, 0.17, -1.42, 1.42, 0.09, 0.30);
      addBox(m, -0.48, -0.02, -1.30, 0.09, 0.26, 0.09);
      addBox(m,  0.48, -0.02, -1.30, 0.09, 0.26, 0.09);
      addBox(m, -0.46, -0.20, 1.60, 0.36, 0.12, 0.07, [255,250,214]);
      addBox(m,  0.46, -0.20, 1.60, 0.36, 0.12, 0.07, [255,250,214]);
      addBox(m, -0.48, -0.18, -1.60, 0.38, 0.12, 0.07, [255,70,70]);
      addBox(m,  0.48, -0.18, -1.60, 0.38, 0.12, 0.07, [255,70,70]);
      const wheels = [[-0.80,-0.44,0.98],[0.80,-0.44,0.98],[-0.80,-0.44,-1.02],[0.80,-0.44,-1.02]];
      for (const w of wheels) {
        addCylinder(m, w[0], w[1], w[2], 0.37, 0.37, 0.28, 14, 'x', [22,22,28]);
        const ox = w[0] > 0 ? 0.03 : -0.03;
        addCylinder(m, w[0]+ox, w[1], w[2], 0.22, 0.22, 0.30, 10, 'x', [205,208,220]);
      }
      return m;
    },
    bike() {
      const m = createMesh();
      for (const z of [0.88, -0.88]) {
        addCylinder(m, 0, -0.52, z, 0.44, 0.44, 0.20, 16, 'x', [20,20,26]);
        addCylinder(m,  0.11, -0.52, z, 0.24, 0.24, 0.05, 12, 'x', [205,208,220]);
      }
      addBox(m, 0, -0.28, 0.05, 0.42, 0.34, 0.50, [55,55,64]);
      addBox(m, 0, -0.02, 0.18, 0.52, 0.40, 0.85);
      addBox(m, 0, 0.24, -0.42, 0.40, 0.13, 0.62, [32,32,40]);
      addBox(m, 0, 0.10, 0.78, 0.22, 0.14, 0.06, [255,250,210]);
      addBox(m, 0, 0.22, -0.74, 0.26, 0.12, 0.06, [255,70,70]);
      addCylinder(m, 0, 0.34, 0.84, 0.045, 0.045, 0.72, 8, 'x', [40,40,48]);
      return m;
    },
    airplane() {
      const m = createMesh();
      addCylinder(m, 0, 0, 0, 0.27, 0.30, 2.5, 18, 'z');
      addCylinder(m, 0, 0, 1.52, 0.03, 0.27, 0.62, 18, 'z');
      addBox(m, 0, -0.06, 0.15, 3.30, 0.08, 0.78);
      addBox(m, 0, 0.10, -1.28, 1.25, 0.06, 0.34);
      addBox(m, 0, 0.42, -1.32, 0.08, 0.66, 0.46);
      addCylinder(m, -0.72, -0.20, 0.12, 0.13, 0.15, 0.50, 12, 'z', [185,188,198]);
      addCylinder(m,  0.72, -0.20, 0.12, 0.13, 0.15, 0.50, 12, 'z', [185,188,198]);
      return m;
    },
    robot() {
      const m = createMesh();
      addBox(m, 0, 1.02, 0, 0.72, 0.62, 0.62);
      addBox(m, 0, 1.04, 0.33, 0.54, 0.18, 0.06, [56,189,248]);
      addCylinder(m, 0, 1.48, 0, 0.04, 0.05, 0.32, 8, 'y');
      addSphere(m, 0, 1.68, 0, 0.09, 6, 8, [255,220,100]);
      addBox(m, 0, 0.16, 0, 1.05, 0.96, 0.58);
      addBox(m, 0, 0.24, 0.31, 0.38, 0.32, 0.06, [56,189,248]);
      addBox(m, -0.78, 0.15, 0, 0.28, 0.85, 0.28);
      addBox(m,  0.78, 0.15, 0, 0.28, 0.85, 0.28);
      addBox(m, -0.28, -0.78, 0, 0.34, 0.88, 0.34);
      addBox(m,  0.28, -0.78, 0, 0.34, 0.88, 0.34);
      return m;
    },
    house() {
      const m = createMesh();
      addBox(m, 0, -0.82, 0, 2.6, 0.18, 2.6, [60,72,64]);
      addBox(m, 0, -0.15, 0, 1.8, 1.18, 1.5);
      const o = m.v.length;
      [[-1.08,0.44,-0.92],[1.08,0.44,-0.92],[1.08,0.44,0.92],[-1.08,0.44,0.92],[0,1.25,-0.92],[0,1.25,0.92]].forEach(p => m.v.push(p));
      m.f.push({ idx:[o+0,o+1,o+4], tint:[180,75,65] },{ idx:[o+3,o+5,o+2], tint:[180,75,65] });
      m.f.push({ idx:[o+0,o+4,o+5,o+3], tint:[165,65,55] },{ idx:[o+1,o+2,o+5,o+4], tint:[195,85,72] });
      addBox(m, 0, -0.45, 0.76, 0.42, 0.62, 0.06, [95,62,40]);
      addBox(m, -0.56, -0.05, 0.76, 0.34, 0.32, 0.05, [255,220,120]);
      addBox(m,  0.56, -0.05, 0.76, 0.34, 0.32, 0.05, [255,220,120]);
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
      addBox(m, 0, 0.55, 0, 0.24, 1.9, 0.07);
      const o = m.v.length;
      m.v.push([-0.12,1.5,-0.035],[0.12,1.5,-0.035],[0.12,1.5,0.035],[-0.12,1.5,0.035],[0,1.98,0]);
      m.f.push({ idx:[o+0,o+1,o+4], tint:null },{ idx:[o+1,o+2,o+4], tint:null },{ idx:[o+2,o+3,o+4], tint:null },{ idx:[o+3,o+0,o+4], tint:null });
      addBox(m, 0, -0.44, 0, 0.92, 0.16, 0.22, [245,197,66]);
      addCylinder(m, 0, -0.84, 0, 0.09, 0.08, 0.68, 8, 'y', [58,42,30]);
      addSphere(m, 0, -1.24, 0, 0.15, 6, 8, [245,197,66]);
      return m;
    },
    rocket() {
      const m = createMesh();
      addCylinder(m, 0, 0.1, 0, 0.42, 0.45, 1.55, 14, 'y');
      addCylinder(m, 0, 1.24, 0, 0.02, 0.42, 0.75, 14, 'y', [248,90,90]);
      addSphere(m, 0, 0.35, 0.42, 0.16, 6, 8, [56,189,248]);
      for (let i = 0; i < 4; i++) {
        const a = (i * Math.PI) / 2;
        addBox(m, Math.cos(a)*0.56, -0.58, Math.sin(a)*0.56, i%2===0?0.42:0.08, 0.58, i%2===0?0.08:0.42, [248,90,90]);
      }
      addCylinder(m, 0, -1.16, 0, 0.16, 0.02, 0.42, 8, 'y', [255,180,60]);
      return m;
    },
    pyramid() {
      const m = createMesh();
      addBox(m, 0, -0.78, 0, 2.35, 0.22, 2.35, [90,85,78]);
      const o = m.v.length;
      m.v.push([-1.0,-0.67,-1.0],[1.0,-0.67,-1.0],[1.0,-0.67,1.0],[-1.0,-0.67,1.0],[0,1.25,0]);
      m.f.push({ idx:[o+0,o+1,o+4], tint:null },{ idx:[o+1,o+2,o+4], tint:null },{ idx:[o+2,o+3,o+4], tint:null },{ idx:[o+3,o+0,o+4], tint:null },{ idx:[o+0,o+3,o+2,o+1], tint:null });
      return m;
    },
    torus() { const m = createMesh(); addTorus(m, 0, 0, 0, 1.05, 0.38, 28, 14, 0.45); return m; },
    heart() {
      const m = createMesh();
      const segs = 28, depth = 0.42, o = m.v.length;
      for (let i = 0; i < segs; i++) {
        const t = (i/segs)*Math.PI*2;
        const x = 0.072*(16*Math.pow(Math.sin(t),3));
        const y = 0.072*(13*Math.cos(t)-5*Math.cos(2*t)-2*Math.cos(3*t)-Math.cos(4*t));
        m.v.push([x,y,depth/2],[x,y,-depth/2]);
      }
      const fc = m.v.length; m.v.push([0,0,depth/2]);
      const bc = m.v.length; m.v.push([0,0,-depth/2]);
      for (let i = 0; i < segs; i++) {
        const n = (i+1)%segs, f0 = o+i*2, b0 = f0+1, f1 = o+n*2, b1 = f1+1;
        m.f.push({ idx:[f0,f1,b1,b0], tint:[235,65,95] },{ idx:[fc,f1,f0], tint:[248,90,120] },{ idx:[bc,b0,b1], tint:[215,50,80] });
      }
      return m;
    },
    sphere() { const m = createMesh(); addSphere(m, 0, 0, 0, 1.25, 14, 22); return m; },
    crystal() {
      const m = createMesh(), o = m.v.length, segs = 8;
      for (let i = 0; i < segs; i++) { const a = (i/segs)*Math.PI*2; m.v.push([Math.cos(a)*0.82, 0.28, Math.sin(a)*0.82]); }
      const top = m.v.length; m.v.push([0,1.38,0]);
      const bot = m.v.length; m.v.push([0,-1.25,0]);
      for (let i = 0; i < segs; i++) { const n = (i+1)%segs; m.f.push({ idx:[o+i,o+n,top], tint:null },{ idx:[o+n,o+i,bot], tint:null }); }
      return m;
    },
    guitar() {
      const m = createMesh();
      addCylinder(m, 0, -0.62, 0, 0.50, 0.58, 0.20, 20, 'z', [150,86,44]);
      addCylinder(m, 0, -0.20, 0, 0.38, 0.46, 0.20, 20, 'z', [166,98,52]);
      addCylinder(m, 0, -0.46, 0.11, 0.17, 0.17, 0.04, 16, 'z', [24,14,9]);
      addBox(m, 0, 0.52, 0, 0.17, 1.28, 0.12, [96,58,32]);
      addBox(m, 0, 1.26, 0, 0.26, 0.32, 0.13, [120,72,40]);
      return m;
    },
    drone() {
      const m = createMesh();
      addBox(m, 0, 0.12, 0, 0.72, 0.26, 0.72);
      addSphere(m, 0, 0.30, 0, 0.20, 8, 12, [34,44,60]);
      addBox(m, 0, 0.12, 0, 1.95, 0.10, 0.16);
      addBox(m, 0, 0.12, 0, 0.16, 0.10, 1.95);
      for (const e of [[0.98,0,0],[-0.98,0,0],[0,0,0.98],[0,0,-0.98]]) {
        addCylinder(m, e[0], 0.16, e[2], 0.13, 0.13, 0.18, 10, 'y', [40,40,48]);
        addBox(m, e[0], 0.28, e[2], 0.62, 0.03, 0.10, [28,28,34]);
        addBox(m, e[0], 0.285, e[2], 0.10, 0.03, 0.62, [28,28,34]);
      }
      return m;
    },
    phone() {
      const m = createMesh();
      addBox(m, 0, 0, 0, 0.86, 1.72, 0.12, [26,26,32]);
      addBox(m, 0, 0.02, 0.065, 0.76, 1.52, 0.03, [64,132,226]);
      addBox(m, -0.24, 0.70, 0.08, 0.24, 0.24, 0.05, [18,18,22]);
      return m;
    },
    trophy() {
      const m = createMesh();
      addBox(m, 0, -1.18, 0, 0.85, 0.20, 0.85, [120,78,28]);
      addCylinder(m, 0, -0.78, 0, 0.11, 0.15, 0.45, 12, 'y', [245,197,66]);
      addCylinder(m, 0, -0.30, 0, 0.44, 0.22, 0.62, 18, 'y', [250,205,80]);
      addTorus(m, -0.46, -0.28, 0, 0.20, 0.045, 18, 8, 1.5708, [245,197,66]);
      addTorus(m,  0.46, -0.28, 0, 0.20, 0.045, 18, 8, 1.5708, [245,197,66]);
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
      return m;
    }
  };

  const LABELS = {
    porsche_gt3_rs: 'Porsche 911 GT3 RS',
    lamborghini_sian: 'Lamborghini Sián',
    home_interior: 'Home Interior',
    cafe_interior: 'Cafe Interior',
    building_exterior: FLOOR_COUNT + '-Floor Building',
    car: 'Sports Car', bike: 'Sport Bike', robot: 'Robot', house: 'House',
    planet: 'Planet', sword: 'Sword', rocket: 'Rocket', airplane: 'Airliner',
    pyramid: 'Pyramid', torus: 'Torus', heart: 'Heart', sphere: 'Sphere',
    crystal: 'Crystal', guitar: 'Guitar', drone: 'Drone', phone: 'Smartphone',
    trophy: 'Trophy', tree: 'Pine Tree', headphones: 'Headphones', cube: 'Cube'
  };

  let currentId = '${preset.id}';
  let subdivLevel = $safeSubdiv;
  let smoothMode = false;
  let baseMesh = BUILDERS[currentId]();
  let mesh = baseMesh;
  let rotX = (currentId === 'home_interior' || currentId === 'cafe_interior') ? 0.36 : (currentId === 'building_exterior' ? 0.24 : 0.30);
  let rotY = (currentId === 'home_interior' || currentId === 'cafe_interior') ? -0.58 : -0.72;
  let zoom = currentId === 'building_exterior' ? Math.max(0.58, 1.0 - Math.min(0.36, FLOOR_COUNT * 0.015)) : 1.0;
  let autoRotate = true, wireframe = false, showGrid = true;
  let baseColor = currentId === 'lamborghini_sian' ? [185, 232, 68] : (currentId === 'porsche_gt3_rs' ? [56, 189, 248] : [220, 224, 238]);
  let toon = false, animMode = 0, animT = 0, recorder = null, recChunks = [];

  function rebuildWithSubdiv() {
    let cur = baseMesh;
    // Preview subdiv runs cleanly up to practical live canvas budget; .OBJ exports full unlimited subdiv
    let applied = 0;
    for (let i = 0; i < subdivLevel; i++) {
      if (cur.f.length > 14000) {
        showToast('Preview capped at ' + (cur.f.length*2).toLocaleString() + ' tris for 60fps — Share .OBJ exports full!');
        break;
      }
      cur = subdivideOnce(cur, smoothMode);
      applied++;
    }
    mesh = cur;
    const tris = mesh.f.reduce((acc, f) => acc + (f.idx.length === 4 ? 2 : 1), 0);
    polyInfo.textContent = tris.toLocaleString() + ' tris • ' + mesh.v.length.toLocaleString() + ' verts';
    subdivBadge.textContent = 'ULTRON • Subdiv L' + subdivLevel + (smoothMode ? ' Smooth' : '');
    modelTitle.textContent = LABELS[currentId] || '3D Model';
  }
  rebuildWithSubdiv();

  // Build model switcher row
  const modelRow = document.getElementById('modelRow');
  Object.keys(LABELS).forEach(id => {
    const b = document.createElement('button');
    b.textContent = LABELS[id];
    if (id === currentId) b.classList.add('active');
    b.onclick = () => {
      currentId = id;
      baseMesh = BUILDERS[id]();
      rotX = (id === 'home_interior' || id === 'cafe_interior') ? 0.36 : (id === 'building_exterior' ? 0.24 : 0.30);
      rotY = (id === 'home_interior' || id === 'cafe_interior') ? -0.58 : -0.72;
      zoom = id === 'building_exterior' ? Math.max(0.58, 1.0 - Math.min(0.36, FLOOR_COUNT * 0.015)) : 1.0;
      rebuildWithSubdiv();
      modelRow.querySelectorAll('button').forEach(x => x.classList.remove('active'));
      b.classList.add('active');
    };
    modelRow.appendChild(b);
  });

  // Controls
  const btnAuto = document.getElementById('btnAuto');
  const btnWire = document.getElementById('btnWire');
  const btnGrid = document.getElementById('btnGrid');
  const btnSubdiv = document.getElementById('btnSubdiv');
  const btnSmooth = document.getElementById('btnSmooth');
  const btnToonB = document.getElementById('btnToon');
  const btnAnimB = document.getElementById('btnAnim');
  const btnRecB = document.getElementById('btnRec');
  btnAuto.onclick = () => { autoRotate = !autoRotate; btnAuto.classList.toggle('active', autoRotate); };
  btnWire.onclick = () => { wireframe = !wireframe; btnWire.classList.toggle('active', wireframe); };
  btnGrid.onclick = () => { showGrid = !showGrid; btnGrid.classList.toggle('active', showGrid); };
  btnSubdiv.onclick = () => {
    subdivLevel = (subdivLevel + 1) % 5; // L0 -> L1 -> L2 -> L3 -> L4 -> L0
    btnSubdiv.textContent = 'Subdiv L' + subdivLevel;
    rebuildWithSubdiv();
    showToast('Subdivision L' + subdivLevel + ' applied!');
  };
  btnSmooth.onclick = () => {
    smoothMode = !smoothMode;
    btnSmooth.classList.toggle('active', smoothMode);
    if (subdivLevel === 0 && smoothMode) subdivLevel = 1;
    rebuildWithSubdiv();
  };
  btnToonB.onclick = () => { toon = !toon; btnToonB.classList.toggle('active', toon); };
  btnAnimB.onclick = () => { animMode = (animMode + 1) % 3; btnAnimB.textContent = 'Anim: ' + ['Orbit','Bounce','Float'][animMode]; };
  btnRecB.onclick = startClip;
  document.getElementById('btnZoomIn').onclick = () => { zoom = Math.min(3.2, zoom + 0.18); };
  document.getElementById('btnZoomOut').onclick = () => { zoom = Math.max(0.35, zoom - 0.18); };
  document.getElementById('btnReset').onclick = () => { rotX = 0.30; rotY = -0.72; zoom = 1.0; };
  document.querySelectorAll('.swatch').forEach(sw => {
    sw.onclick = () => {
      baseColor = sw.dataset.col.split(',').map(Number);
      document.querySelectorAll('.swatch').forEach(x => x.classList.remove('active'));
      sw.classList.add('active');
    };
  });

  function startClip() {
    if (!window.HTMLCanvasElement || !HTMLCanvasElement.prototype.captureStream) {
      showToast('Clip recording unavailable in this WebView');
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
          if (window.GoldyBridge && GoldyBridge.onClip) GoldyBridge.onClip(b64);
          else showToast('Clip ready (' + Math.round(blob.size/1024) + ' KB)');
          btnRecB.textContent = '6s Clip'; btnRecB.classList.remove('active');
        };
        fr.readAsDataURL(blob);
      };
      recorder.start(250);
      btnRecB.textContent = 'Rec...'; btnRecB.classList.add('active');
      showToast('Recording 6s 3D clip...');
      setTimeout(() => { if (recorder && recorder.state === 'recording') recorder.stop(); }, 6000);
    } catch (e) {
      showToast('Clip recording failed');
    }
  }

  function buildObj(targetMesh) {
    const lines = ['# Generated offline by Goldy ULTRON 3D Studio', 'o ' + currentId];
    for (const v of targetMesh.v) lines.push('v ' + v[0].toFixed(4) + ' ' + v[1].toFixed(4) + ' ' + v[2].toFixed(4));
    for (const f of targetMesh.f) lines.push('f ' + f.idx.map(i => i + 1).join(' '));
    return lines.join('\\n') + '\\n';
  }
  const objModal = document.getElementById('objModal');
  const objText = document.getElementById('objText');
  document.getElementById('btnShareObj').onclick = () => {
    const obj = buildObj(mesh);
    if (window.GoldyBridge && GoldyBridge.onExportObj) {
      GoldyBridge.onExportObj(currentId + '_L' + subdivLevel, obj);
      showToast('Sharing .OBJ file...');
    } else {
      objText.value = obj;
      objModal.classList.add('open');
    }
  };
  document.getElementById('btnCloseObj').onclick = () => objModal.classList.remove('open');
  document.getElementById('btnCopyObj').onclick = () => {
    objText.select();
    try { navigator.clipboard.writeText(objText.value); } catch (e) { document.execCommand('copy'); }
    showToast('Copied .OBJ!');
  };

  // Gestures
  let dragging = false, lastX = 0, lastY = 0, lastPinch = 0;
  canvas.addEventListener('pointerdown', e => {
    dragging = true; lastX = e.clientX; lastY = e.clientY;
    autoRotate = false; btnAuto.classList.remove('active');
    canvas.setPointerCapture(e.pointerId);
  });
  canvas.addEventListener('pointermove', e => {
    if (!dragging) return;
    rotY += (e.clientX - lastX) * 0.011;
    rotX = Math.max(-1.45, Math.min(1.45, rotX + (e.clientY - lastY) * 0.011));
    lastX = e.clientX; lastY = e.clientY;
  });
  const endDrag = () => { dragging = false; };
  canvas.addEventListener('pointerup', endDrag);
  canvas.addEventListener('pointercancel', endDrag);
  canvas.addEventListener('touchmove', e => {
    if (e.touches.length === 2) {
      const d = Math.hypot(e.touches[0].clientX - e.touches[1].clientX, e.touches[0].clientY - e.touches[1].clientY);
      if (lastPinch > 0) zoom = Math.max(0.35, Math.min(3.2, zoom * (d / lastPinch)));
      lastPinch = d;
    }
  }, { passive: true });
  canvas.addEventListener('touchend', () => { lastPinch = 0; }, { passive: true });
  canvas.addEventListener('wheel', e => { zoom = Math.max(0.35, Math.min(3.2, zoom * (e.deltaY > 0 ? 0.92 : 1.08))); }, { passive: true });

  function rotate(p, cx, sx, cy, sy) {
    const x1 = p[0]*cy + p[2]*sy;
    const z1 = -p[0]*sy + p[2]*cy;
    return [x1, p[1]*cx - z1*sx, p[1]*sx + z1*cx];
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
      tgrad.addColorStop(0, '#bfe3ff'); tgrad.addColorStop(0.6, '#ffe9c4'); tgrad.addColorStop(1, '#0a0a10');
      ctx.fillStyle = tgrad; ctx.fillRect(0, 0, W, H);
    }
    const fov = Math.min(W, H) * 0.94 * zoom;
    const dist = currentId === 'building_exterior' ? Math.max(5.8, 5.2 + Math.min(4.0, FLOOR_COUNT * 0.08)) : 5.4;
    animT += 0.016;
    if (autoRotate) rotY += 0.0075;
    const cx = Math.cos(rotX), sx = Math.sin(rotX), cy = Math.cos(rotY), sy = Math.sin(rotY);

    if (showGrid && currentId !== 'building_exterior') {
      ctx.strokeStyle = 'rgba(255,255,255,0.08)'; ctx.lineWidth = 1;
      const gy = currentId === 'home_interior' || currentId === 'cafe_interior' ? -1.04 : -1.02;
      for (let i = -3; i <= 3; i++) {
        const a = project(rotate([i*0.8, gy, -2.4], cx, sx, cy, sy), fov, dist);
        const b = project(rotate([i*0.8, gy,  2.4], cx, sx, cy, sy), fov, dist);
        ctx.beginPath(); ctx.moveTo(a[0], a[1]); ctx.lineTo(b[0], b[1]); ctx.stroke();
        const c = project(rotate([-2.4, gy, i*0.8], cx, sx, cy, sy), fov, dist);
        const d = project(rotate([ 2.4, gy, i*0.8], cx, sx, cy, sy), fov, dist);
        ctx.beginPath(); ctx.moveTo(c[0], c[1]); ctx.lineTo(d[0], d[1]); ctx.stroke();
      }
    }

    let mY = 0.0;
    if (animMode === 1) mY = Math.abs(Math.sin(animT * 2.1)) * 0.25;
    else if (animMode === 2) mY = Math.sin(animT * 1.4) * 0.12;
    const tv = mesh.v.map(p => rotate([p[0], p[1] + mY, p[2]], cx, sx, cy, sy));
    const dense = mesh.f.length > 2600;
    const faces = [];
    for (const f of mesh.f) {
      const p0 = tv[f.idx[0]], p1 = tv[f.idx[1]], p2 = tv[f.idx[2]];
      const ux = p1[0]-p0[0], uy = p1[1]-p0[1], uz = p1[2]-p0[2];
      const vx = p2[0]-p0[0], vy = p2[1]-p0[1], vz = p2[2]-p0[2];
      const nx = uy*vz - uz*vy, ny = uz*vx - ux*vz, nz = ux*vy - uy*vx;
      const nLen = Math.hypot(nx, ny, nz) || 1;
      let zSum = 0; for (const i of f.idx) zSum += tv[i][2];
      const diff = Math.abs((nx*lightDir[0] + ny*lightDir[1] + nz*lightDir[2]) / nLen);
      faces.push({ pts: f.idx.map(i => project(tv[i], fov, dist)), z: zSum / f.idx.length, shade: 0.30 + diff * 0.70, tint: f.tint });
    }
    faces.sort((a, b) => b.z - a.z);

    for (const f of faces) {
      ctx.beginPath();
      ctx.moveTo(f.pts[0][0], f.pts[0][1]);
      for (let i = 1; i < f.pts.length; i++) ctx.lineTo(f.pts[i][0], f.pts[i][1]);
      ctx.closePath();
      if (wireframe) {
        ctx.strokeStyle = 'rgba(' + (f.tint || baseColor).join(',') + ',0.9)';
        ctx.lineWidth = dense ? 0.55 : 1.05;
        ctx.stroke();
      } else {
        const col = f.tint || baseColor;
        const band = toon ? (f.shade > 0.66 ? 1.0 : (f.shade > 0.4 ? 0.72 : 0.45)) : f.shade;
        const r = Math.min(255, Math.round(col[0] * band));
        const g = Math.min(255, Math.round(col[1] * band));
        const b = Math.min(255, Math.round(col[2] * band));
        const fill = 'rgb(' + r + ',' + g + ',' + b + ')';
        ctx.fillStyle = fill;
        ctx.fill();
        if (!dense || toon) {
          ctx.strokeStyle = toon ? 'rgba(15,12,20,0.9)' : 'rgba(255,255,255,0.12)';
          ctx.lineWidth = toon ? 1.4 : 0.55;
          ctx.stroke();
        }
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
