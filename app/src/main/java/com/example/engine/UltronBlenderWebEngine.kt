package com.example.engine

/**
 * Pure Offline Hardware-Accelerated WebGL Blender 5.x CAD Workstation.
 * Zero external CDN dependencies — runs natively inside Android WebView at 60 FPS with:
 *  - Real WebGL Depth Buffer + Blinn-Phong PBR Lighting + Fresnel Metallic/Glass/Water shaders
 *  - Object / Edit / Sculpt Modes (real finger-drag Sculpt Brush deformation!)
 *  - Interactive 3D Transform Gizmos (Move X/Y/Z, Rotate, Scale), 3D Cursor & XYZ Camera Gizmo
 *  - Outliner Collection Tree, Modifier Stack (Subdivide Smooth, Extrude, Mirror X, Array Floors)
 *  - High-Poly Real-Estate Villa, Skyscraper, Apartment Interior, Porsche 911 GT3 RS & Lamborghini Sian
 *  - Multi-Object Blender-scale Wavefront .OBJ Exporter
 */
object UltronBlenderWebEngine {

    fun buildBlenderWorkstationHtml(
        initialPreset: String = "villa",
        initialFloors: Int = 8
    ): String {
        val safePreset = when (initialPreset.lowercase().trim()) {
            "tower", "building_exterior" -> "tower"
            "interior", "home_interior", "apartment" -> "interior"
            "porsche", "porsche_gt3_rs" -> "porsche"
            "lambo", "lamborghini_sian" -> "lambo"
            else -> "villa"
        }
        val safeFloors = initialFloors.coerceIn(2, 30)

        return """
<!DOCTYPE html>
<html lang="en">
<head>
<meta charset="UTF-8">
<meta name="viewport" content="width=device-width,initial-scale=1,maximum-scale=1,user-scalable=no">
<title>Ultron Blender 5.3 Workstation</title>
<style>
  :root {
    --bg: #16181E;
    --panel: #252832;
    --panel-alt: #1E2028;
    --border: #383D4D;
    --text: #E5E7EB;
    --muted: #9CA3AF;
    --blue: #4772B3;
    --orange: #FF9500;
    --green: #34D399;
    --red: #EF4444;
  }
  * { box-sizing: border-box; -webkit-tap-highlight-color: transparent; user-select: none; }
  html, body {
    margin: 0; padding: 0; width: 100%; height: 100%;
    overflow: hidden; background: var(--bg); color: var(--text);
    font-family: -apple-system, BlinkMacSystemFont, "Segoe UI", Roboto, sans-serif;
    font-size: 12px;
  }
  .shell { display: flex; flex-direction: column; width: 100%; height: 100%; }

  /* Blender Top Header Bar */
  .topbar {
    display: flex; align-items: center; gap: 6px; padding: 5px 8px;
    background: var(--panel); border-bottom: 1px solid var(--border);
    overflow-x: auto; white-space: nowrap; flex-shrink: 0;
  }
  .topbar::-webkit-scrollbar { display: none; }
  .pill {
    border: 1px solid var(--border); background: var(--panel-alt); color: var(--text);
    border-radius: 7px; padding: 6px 9px; font-size: 11px; font-weight: 600;
    cursor: pointer; flex-shrink: 0;
  }
  .pill.active-orange { background: var(--orange); color: #111; border-color: var(--orange); }
  .pill.active-blue { background: var(--blue); color: #fff; border-color: #6492D8; }
  .pill.active-green { background: var(--green); color: #111; border-color: var(--green); }
  .sep { width: 1px; height: 20px; background: var(--border); flex-shrink: 0; margin: 0 2px; }

  /* Main Workspace Area */
  .workspace { display: flex; flex: 1; min-height: 0; position: relative; }

  /* Left Vertical Tool Rail */
  .toolrail {
    width: 46px; background: rgba(34, 37, 46, 0.96);
    border-right: 1px solid var(--border);
    display: flex; flex-direction: column; align-items: center;
    gap: 5px; padding: 6px 4px; overflow-y: auto; flex-shrink: 0; z-index: 5;
  }
  .toolrail::-webkit-scrollbar { display: none; }
  .toolbtn {
    width: 38px; height: 38px; border-radius: 8px;
    border: 1px solid transparent; background: transparent;
    color: var(--text); display: flex; flex-direction: column;
    align-items: center; justify-content: center; gap: 1px;
    font-size: 9px; font-weight: 700; cursor: pointer; flex-shrink: 0;
  }
  .toolbtn svg { width: 16px; height: 16px; fill: currentColor; }
  .toolbtn.active { background: var(--blue); color: #fff; border-color: #7FA7E4; }
  .toolbtn.sculpt-active { background: #38BDF8; color: #0B1220; }

  /* 3D Canvas Viewport */
  .viewport-wrap { flex: 1; position: relative; overflow: hidden; background: radial-gradient(circle at 50% 42%, #2B2F3C 0%, #191B22 65%, #111318 100%); }
  #glcanvas { width: 100%; height: 100%; display: block; touch-action: none; }

  .hud-top-left {
    position: absolute; top: 8px; left: 8px; pointer-events: none;
    background: rgba(20, 22, 28, 0.82); border: 1px solid rgba(255,255,255,0.08);
    border-radius: 8px; padding: 5px 8px; backdrop-filter: blur(6px);
  }
  .hud-title { color: var(--orange); font-weight: 700; font-size: 11px; }
  .hud-stats { color: #CBD5E1; font-size: 10px; margin-top: 1px; }

  /* Top-Right Interactive XYZ Orientation Gizmo */
  .axis-gizmo {
    position: absolute; top: 8px; right: 8px; width: 78px; height: 78px;
    border-radius: 50%; background: rgba(22, 24, 30, 0.72);
    border: 1px solid rgba(255,255,255,0.09); z-index: 4;
  }
  #gizmocanvas { width: 78px; height: 78px; display: block; cursor: pointer; }

  /* Contextual Active Tool Bar floating at bottom of viewport */
  .gizmo-bar {
    position: absolute; bottom: 8px; left: 8px; right: 8px;
    display: flex; align-items: center; gap: 5px; overflow-x: auto;
    background: rgba(24, 26, 34, 0.88); border: 1px solid var(--border);
    border-radius: 10px; padding: 5px 7px; z-index: 4;
  }
  .gizmo-bar::-webkit-scrollbar { display: none; }
  .step-btn {
    border: 1px solid var(--border); background: #2D313E; color: #F8FAFC;
    border-radius: 6px; padding: 5px 8px; font-size: 10px; font-weight: 700;
    white-space: nowrap; cursor: pointer;
  }
  .step-btn.accent { background: var(--orange); color: #111; border-color: var(--orange); }

  /* Bottom Inspector Dock (Outliner / Properties / Modifiers / Add Mesh / Real Estate) */
  .dock {
    height: 225px; background: var(--panel); border-top: 1px solid var(--border);
    display: flex; flex-direction: column; flex-shrink: 0;
  }
  .dock-tabs {
    display: flex; gap: 4px; padding: 5px 8px; background: var(--panel-alt);
    border-bottom: 1px solid var(--border); overflow-x: auto;
  }
  .dock-tabs::-webkit-scrollbar { display: none; }
  .dock-body { flex: 1; overflow-y: auto; padding: 8px 10px; }

  .row { display: flex; align-items: center; justify-content: space-between; gap: 8px; margin-bottom: 7px; }
  .grid2 { display: grid; grid-template-columns: 1fr 1fr; gap: 6px; }
  .grid3 { display: grid; grid-template-columns: 1fr 1fr 1fr; gap: 6px; }

  .card-item {
    background: var(--panel-alt); border: 1px solid var(--border);
    border-radius: 8px; padding: 7px 9px; display: flex;
    align-items: center; justify-content: space-between; gap: 6px;
    margin-bottom: 5px; cursor: pointer;
  }
  .card-item.selected { border-color: var(--orange); background: rgba(255, 149, 0, 0.14); }
  .dot { width: 10px; height: 10px; border-radius: 50%; flex-shrink: 0; }
  .mini-btn {
    border: 1px solid var(--border); background: #2B2F3B; color: #fff;
    border-radius: 6px; padding: 4px 8px; font-size: 10px; font-weight: 600; cursor: pointer;
  }
  .mini-btn.danger { color: #FCA5A5; border-color: #7F1D1D; }

  input[type=range] { flex: 1; accent-color: var(--orange); height: 18px; }
  .swatch {
    width: 24px; height: 24px; border-radius: 50%; border: 2px solid transparent; cursor: pointer;
  }
  .swatch.active { border-color: #fff; transform: scale(1.1); }
</style>
</head>
<body>
<div class="shell">
  <!-- TOP HEADER: MODE + SHADING + OVERLAYS -->
  <div class="topbar">
    <button class="pill active-orange" id="mode_object" onclick="setMode('object')">Object</button>
    <button class="pill" id="mode_edit" onclick="setMode('edit')">Edit</button>
    <button class="pill" id="mode_sculpt" onclick="setMode('sculpt')">Sculpt</button>
    <div class="sep"></div>
    <button class="pill" id="shade_wire" onclick="setShading('wire')">Wire</button>
    <button class="pill" id="shade_solid" onclick="setShading('solid')">Solid</button>
    <button class="pill active-blue" id="shade_rendered" onclick="setShading('rendered')">Rendered</button>
    <button class="pill" id="shade_xray" onclick="setShading('xray')">X-Ray</button>
    <div class="sep"></div>
    <button class="pill active-green" id="btn_grid" onclick="toggleGrid()">Grid</button>
    <button class="pill" id="btn_wire_ov" onclick="toggleWireOverlay()">WireOv</button>
    <button class="pill" onclick="exportSceneObj()">.OBJ</button>
  </div>

  <!-- MIDDLE: LEFT TOOL RAIL + HARDWARE WEBGL VIEWPORT -->
  <div class="workspace">
    <div class="toolrail">
      <button class="toolbtn active" id="tool_select" onclick="setTool('select')" title="Select">
        <svg viewBox="0 0 24 24"><path d="M7 2l12 11.2-5.8.5 3.3 7.3-2.2 1-3.2-7.4-4.4 4z"/></svg>
        <span>Sel</span>
      </button>
      <button class="toolbtn" id="tool_cursor" onclick="setTool('cursor')" title="3D Cursor">
        <svg viewBox="0 0 24 24"><path d="M12 2a10 10 0 1 0 10 10A10 10 0 0 0 12 2zm1 17.93V17h-2v2.93A8 8 0 0 1 4.07 13H7v-2H4.07A8 8 0 0 1 11 4.07V7h2V4.07A8 8 0 0 1 19.93 11H17v2h2.93A8 8 0 0 1 13 19.93z"/></svg>
        <span>Cur</span>
      </button>
      <button class="toolbtn" id="tool_move" onclick="setTool('move')" title="Move (G)">
        <svg viewBox="0 0 24 24"><path d="M13 6v5h5V8l4 4-4 4v-3h-5v5h3l-4 4-4-4h3v-5H6v3l-4-4 4-4v3h5V6H8l4-4 4 4z"/></svg>
        <span>Move</span>
      </button>
      <button class="toolbtn" id="tool_rotate" onclick="setTool('rotate')" title="Rotate (R)">
        <svg viewBox="0 0 24 24"><path d="M12 5V1L7 6l5 5V7a6 6 0 1 1-6 6H4a8 8 0 1 0 8-8z"/></svg>
        <span>Rot</span>
      </button>
      <button class="toolbtn" id="tool_scale" onclick="setTool('scale')" title="Scale (S)">
        <svg viewBox="0 0 24 24"><path d="M21 3h-7v2h3.59l-4.8 4.79 1.42 1.42L19 6.41V10h2V3zM3 21h7v-2H6.41l4.8-4.79-1.42-1.42L5 17.59V14H3v7z"/></svg>
        <span>Scale</span>
      </button>
      <button class="toolbtn" id="tool_extrude" onclick="setTool('extrude')" title="Extrude (E)">
        <svg viewBox="0 0 24 24"><path d="M19 15v4H5v-4H3v4a2 2 0 0 0 2 2h14a2 2 0 0 0 2-2v-4zM11 3v9.17l-2.59-2.58L7 11l5 5 5-5-1.41-1.41L13 12.17V3z"/></svg>
        <span>Ext</span>
      </button>
      <button class="toolbtn" id="tool_subdiv" onclick="applySubdivideSelected()" title="Subdivide Smooth">
        <svg viewBox="0 0 24 24"><path d="M3 3h18v18H3V3zm2 2v6h6V5H5zm8 0v6h6V5h-6zm-8 8v6h6v-6H5zm8 0v6h6v-6h-6z"/></svg>
        <span>Subd</span>
      </button>
      <button class="toolbtn" id="tool_sculpt" onclick="setMode('sculpt')" title="Sculpt Brush">
        <svg viewBox="0 0 24 24"><path d="M12 2C7 2 3 6.2 3 11.2c0 3.7 2.4 7.1 6.1 8.4 1.6.6 2.9-.7 2.9-2.2 0-1.1.9-2 2-2h2.3c2.6 0 4.7-2 4.7-4.6C21 6 16.9 2 12 2z"/></svg>
        <span>Sculp</span>
      </button>
    </div>

    <div class="viewport-wrap">
      <canvas id="glcanvas"></canvas>
      <div class="hud-top-left">
        <div class="hud-title" id="hud_title">Luxury Modern Villa</div>
        <div class="hud-stats" id="hud_stats">Loading WebGL GPU…</div>
      </div>
      <div class="axis-gizmo" onclick="cycleCameraSnap()" title="Tap to snap Front/Side/Top/3-4 View">
        <canvas id="gizmocanvas" width="156" height="156"></canvas>
      </div>
      <div class="gizmo-bar" id="gizmo_bar"></div>
    </div>
  </div>

  <!-- BOTTOM BLENDER DOCK -->
  <div class="dock">
    <div class="dock-tabs">
      <button class="pill active-orange" id="tab_scenes" onclick="setDockTab('scenes')">Real Estate & Models</button>
      <button class="pill" id="tab_outliner" onclick="setDockTab('outliner')">Outliner</button>
      <button class="pill" id="tab_transform" onclick="setDockTab('transform')">Transform</button>
      <button class="pill" id="tab_modifiers" onclick="setDockTab('modifiers')">Modifiers</button>
      <button class="pill" id="tab_add" onclick="setDockTab('add')">+ Add Mesh</button>
    </div>
    <div class="dock-body" id="dock_body"></div>
  </div>
</div>

<script>
// ==================== VECTOR & MATRIX MATH ====================
function v3(x,y,z){ return [x,y,z]; }
function sub3(a,b){ return [a[0]-b[0], a[1]-b[1], a[2]-b[2]]; }
function add3(a,b){ return [a[0]+b[0], a[1]+b[1], a[2]+b[2]]; }
function mul3(a,s){ return [a[0]*s, a[1]*s, a[2]*s]; }
function cross3(a,b){ return [a[1]*b[2]-a[2]*b[1], a[2]*b[0]-a[0]*b[2], a[0]*b[1]-a[1]*b[0]]; }
function norm3(a){ var l=Math.hypot(a[0],a[1],a[2])||1; return [a[0]/l,a[1]/l,a[2]/l]; }

function matIdentity(){
  return new Float32Array([1,0,0,0, 0,1,0,0, 0,0,1,0, 0,0,0,1]);
}
function matMul(a,b){
  var out = new Float32Array(16);
  for(var c=0;c<4;c++){
    for(var r=0;r<4;r++){
      out[c*4+r] = a[0*4+r]*b[c*4+0] + a[1*4+r]*b[c*4+1] + a[2*4+r]*b[c*4+2] + a[3*4+r]*b[c*4+3];
    }
  }
  return out;
}
function matPerspective(fovRad, aspect, near, far){
  var f = 1.0/Math.tan(fovRad*0.5), nf = 1/(near-far);
  return new Float32Array([
    f/aspect,0,0,0,
    0,f,0,0,
    0,0,(far+near)*nf,-1,
    0,0,2*far*near*nf,0
  ]);
}
function matLookAt(eye, center, up){
  var z = norm3(sub3(eye, center));
  var x = norm3(cross3(up, z));
  var y = cross3(z, x);
  return new Float32Array([
    x[0],y[0],z[0],0,
    x[1],y[1],z[1],0,
    x[2],y[2],z[2],0,
    -(x[0]*eye[0]+x[1]*eye[1]+x[2]*eye[2]),
    -(y[0]*eye[0]+y[1]*eye[1]+y[2]*eye[2]),
    -(z[0]*eye[0]+z[1]*eye[1]+z[2]*eye[2]),
    1
  ]);
}
function matTRS(t){
  var rx=t.rx*Math.PI/180, ry=t.ry*Math.PI/180, rz=t.rz*Math.PI/180;
  var cx=Math.cos(rx), sx=Math.sin(rx);
  var cy=Math.cos(ry), sy=Math.sin(ry);
  var cz=Math.cos(rz), sz=Math.sin(rz);
  var m = matIdentity();
  // Apply Y * X * Z rotation + scale + translation
  var r00 = cy*cz + sy*sx*sz, r01 = cy*sz - sy*sx*cz, r02 = sy*cx;
  var r10 = -cx*sz,           r11 = cx*cz,            r12 = sx;
  var r20 = -sy*cz + cy*sx*sz,r21 = -sy*sz - cy*sx*cz,r22 = cy*cx;
  m[0]=r00*t.sx; m[4]=r01*t.sy; m[8]=r02*t.sz;  m[12]=t.px;
  m[1]=r10*t.sx; m[5]=r11*t.sy; m[9]=r12*t.sz;  m[13]=t.py;
  m[2]=r20*t.sx; m[6]=r21*t.sy; m[10]=r22*t.sz; m[14]=t.pz;
  return m;
}
function transformPointMat(m, p){
  return [
    m[0]*p[0]+m[4]*p[1]+m[8]*p[2]+m[12],
    m[1]*p[0]+m[5]*p[1]+m[9]*p[2]+m[13],
    m[2]*p[0]+m[6]*p[1]+m[10]*p[2]+m[14]
  ];
}

// ==================== WEBGL ENGINE INIT ====================
var canvas = document.getElementById('glcanvas');
var gl = canvas.getContext('webgl', { antialias: true, alpha: false });
var uintExt = gl ? gl.getExtension('OES_element_index_uint') : null;

function createShader(type, src){
  var sh = gl.createShader(type);
  gl.shaderSource(sh, src);
  gl.compileShader(sh);
  return sh;
}
function createProgram(vs, fs){
  var p = gl.createProgram();
  gl.attachShader(p, createShader(gl.VERTEX_SHADER, vs));
  gl.attachShader(p, createShader(gl.FRAGMENT_SHADER, fs));
  gl.linkProgram(p);
  return p;
}

var meshVS = [
  'attribute vec3 aPos;',
  'attribute vec3 aNormal;',
  'attribute vec4 aColor;',
  'uniform mat4 uMVP;',
  'uniform mat4 uModel;',
  'varying vec3 vNormal;',
  'varying vec3 vWorldPos;',
  'varying vec4 vColor;',
  'void main(){',
  '  vec4 wp = uModel * vec4(aPos, 1.0);',
  '  vWorldPos = wp.xyz;',
  '  vNormal = normalize(mat3(uModel) * aNormal);',
  '  vColor = aColor;',
  '  gl_Position = uMVP * vec4(aPos, 1.0);',
  '}'
].join('\n');

var meshFS = [
  'precision mediump float;',
  'varying vec3 vNormal;',
  'varying vec3 vWorldPos;',
  'varying vec4 vColor;',
  'uniform vec3 uCamPos;',
  'uniform vec3 uLightDir;',
  'uniform int uShadeMode;', // 0=rendered, 1=solid, 2=wireframe_override, 3=xray
  'uniform float uSelected;',
  'void main(){',
  '  vec3 N = normalize(vNormal);',
  '  if (!gl_FrontFacing) N = -N;',
  '  vec3 V = normalize(uCamPos - vWorldPos);',
  '  vec3 L = normalize(uLightDir);',
  '  vec3 H = normalize(L + V);',
  '  float diff = max(dot(N, L), 0.0);',
  '  float hemi = N.y * 0.5 + 0.5;',
  '  float rim = pow(1.0 - max(dot(N, V), 0.0), 3.0);',
  '  float spec = pow(max(dot(N, H), 0.0), (uShadeMode == 0 ? 42.0 : 14.0));',
  '  if (uShadeMode == 2) {',
  '    vec3 wc = uSelected > 0.5 ? vec3(1.0, 0.58, 0.0) : vec3(0.88, 0.90, 0.95);',
  '    gl_FragColor = vec4(wc, 1.0);',
  '    return;',
  '  }',
  '  if (uShadeMode == 3) {',
  '    vec3 xc = vColor.rgb * (0.45 + 0.55 * diff) + rim * vec3(0.3, 0.7, 1.0);',
  '    gl_FragColor = vec4(xc, 0.34);',
  '    return;',
  '  }',
  '  vec3 base = (uShadeMode == 1) ? mix(vec3(0.68, 0.70, 0.73), vColor.rgb, 0.18) : vColor.rgb;',
  '  vec3 skyCol = vec3(0.82, 0.89, 1.0) * (0.28 + 0.22 * hemi);',
  '  vec3 lit = base * (skyCol + vec3(0.98, 0.95, 0.88) * diff * 0.88);',
  '  lit += vec3(spec * (uShadeMode == 0 ? 0.38 : 0.18));',
  '  lit += rim * (uSelected > 0.5 ? vec3(1.0, 0.58, 0.05) * 0.55 : vec3(0.22, 0.32, 0.45) * 0.28);',
  '  float a = (uShadeMode == 1) ? 1.0 : vColor.a;',
  '  gl_FragColor = vec4(clamp(lit, 0.0, 1.0), a);',
  '}'
].join('\n');

var lineVS = [
  'attribute vec3 aPos;',
  'attribute vec4 aColor;',
  'uniform mat4 uMVP;',
  'varying vec4 vColor;',
  'void main(){ vColor = aColor; gl_Position = uMVP * vec4(aPos, 1.0); gl_PointSize = 4.5; }'
].join('\n');
var lineFS = [
  'precision mediump float;',
  'varying vec4 vColor;',
  'void main(){ gl_FragColor = vColor; }'
].join('\n');

var progMesh = gl ? createProgram(meshVS, meshFS) : null;
var progLine = gl ? createProgram(lineVS, lineFS) : null;

// ==================== MESH PRIMITIVE BUILDERS ====================
function MeshBuilder(){
  this.pos = [];
  this.col = [];
  this.idx = [];
}
MeshBuilder.prototype.addV = function(x,y,z,c){
  var id = this.pos.length / 3;
  this.pos.push(x,y,z);
  this.col.push(c[0],c[1],c[2],c[3]!==undefined?c[3]:1);
  return id;
};
MeshBuilder.prototype.quad = function(a,b,c,d){
  this.idx.push(a,b,c, a,c,d);
};
MeshBuilder.prototype.box = function(cx,cy,cz,sx,sy,sz,c){
  var hx=sx*0.5, hy=sy*0.5, hz=sz*0.5;
  var p = [
    this.addV(cx-hx,cy-hy,cz+hz,c), this.addV(cx+hx,cy-hy,cz+hz,c),
    this.addV(cx+hx,cy+hy,cz+hz,c), this.addV(cx-hx,cy+hy,cz+hz,c),
    this.addV(cx-hx,cy-hy,cz-hz,c), this.addV(cx+hx,cy-hy,cz-hz,c),
    this.addV(cx+hx,cy+hy,cz-hz,c), this.addV(cx-hx,cy+hy,cz-hz,c)
  ];
  this.quad(p[0],p[1],p[2],p[3]);
  this.quad(p[5],p[4],p[7],p[6]);
  this.quad(p[4],p[0],p[3],p[7]);
  this.quad(p[1],p[5],p[6],p[2]);
  this.quad(p[3],p[2],p[6],p[7]);
  this.quad(p[4],p[5],p[1],p[0]);
};
MeshBuilder.prototype.cylinder = function(cx,cy,cz,rad,h,seg,axis,c){
  var half=h*0.5, sRing=[], eRing=[];
  for(var i=0;i<seg;i++){
    var a=2*Math.PI*i/seg, ca=Math.cos(a)*rad, sa=Math.sin(a)*rad;
    if(axis==='x'){ sRing.push(this.addV(cx-half,cy+ca,cz+sa,c)); eRing.push(this.addV(cx+half,cy+ca,cz+sa,c)); }
    else if(axis==='z'){ sRing.push(this.addV(cx+ca,cy+sa,cz-half,c)); eRing.push(this.addV(cx+ca,cy+sa,cz+half,c)); }
    else { sRing.push(this.addV(cx+ca,cy-half,cz+sa,c)); eRing.push(this.addV(cx+ca,cy+half,cz+sa,c)); }
  }
  var c0 = axis==='x'?this.addV(cx-half,cy,cz,c):(axis==='z'?this.addV(cx,cy,cz-half,c):this.addV(cx,cy-half,cz,c));
  var c1 = axis==='x'?this.addV(cx+half,cy,cz,c):(axis==='z'?this.addV(cx,cy,cz+half,c):this.addV(cx,cy+half,cz,c));
  for(var i=0;i<seg;i++){
    var n=(i+1)%seg;
    this.quad(sRing[i],sRing[n],eRing[n],eRing[i]);
    this.idx.push(c0,sRing[n],sRing[i], c1,eRing[i],eRing[n]);
  }
};
MeshBuilder.prototype.sphere = function(cx,cy,cz,rx,ry,rz,rings,sec,c){
  var grid=[];
  for(var r=0;r<=rings;r++){
    var phi=Math.PI*r/rings, y=Math.cos(phi)*ry, rr=Math.sin(phi), row=[];
    for(var s=0;s<=sec;s++){
      var th=2*Math.PI*s/sec;
      row.push(this.addV(cx+Math.cos(th)*rr*rx, cy+y, cz+Math.sin(th)*rr*rz, c));
    }
    grid.push(row);
  }
  for(var r=0;r<rings;r++){
    for(var s=0;s<sec;s++) this.quad(grid[r][s],grid[r+1][s],grid[r+1][s+1],grid[r][s+1]);
  }
};
MeshBuilder.prototype.cone = function(cx,cy,cz,rad,h,seg,c){
  var half=h*0.5, ring=[], apex=this.addV(cx,cy+half,cz,c), base=this.addV(cx,cy-half,cz,c);
  for(var i=0;i<seg;i++){
    var a=2*Math.PI*i/seg;
    ring.push(this.addV(cx+Math.cos(a)*rad, cy-half, cz+Math.sin(a)*rad, c));
  }
  for(var i=0;i<seg;i++){
    var n=(i+1)%seg;
    this.idx.push(ring[i],ring[n],apex, base,ring[n],ring[i]);
  }
};
MeshBuilder.prototype.torus = function(cx,cy,cz,R,r,maj,min,c){
  var grid=[];
  for(var i=0;i<=maj;i++){
    var u=2*Math.PI*i/maj, cu=Math.cos(u), su=Math.sin(u), row=[];
    for(var j=0;j<=min;j++){
      var v=2*Math.PI*j/min, cv=Math.cos(v), sv=Math.sin(v);
      row.push(this.addV(cx+(R+r*cv)*cu, cy+r*sv, cz+(R+r*cv)*su, c));
    }
    grid.push(row);
  }
  for(var i=0;i<maj;i++) for(var j=0;j<min;j++) this.quad(grid[i][j],grid[i+1][j],grid[i+1][j+1],grid[i][j+1]);
};
MeshBuilder.prototype.pitchedRoof = function(cx,baseY,cz,w,h,d,c){
  var hw=w*0.5, hd=d*0.5;
  var fl=this.addV(cx-hw,baseY,cz+hd,c), fr=this.addV(cx+hw,baseY,cz+hd,c);
  var bl=this.addV(cx-hw,baseY,cz-hd,c), br=this.addV(cx+hw,baseY,cz-hd,c);
  var rf=this.addV(cx,baseY+h,cz+hd*0.8,c), rb=this.addV(cx,baseY+h,cz-hd*0.8,c);
  this.quad(fl,rf,rb,bl); this.quad(fr,br,rb,rf);
  this.idx.push(fl,fr,rf, br,bl,rb); this.quad(fl,bl,br,fr);
};

// ==================== SMOOTH NORMALS & MODIFIER EVALUATION ====================
function computeNormals(pos, idx, smooth){
  var norm = new Float32Array(pos.length);
  for(var i=0;i<idx.length;i+=3){
    var ia=idx[i]*3, ib=idx[i+1]*3, ic=idx[i+2]*3;
    var ax=pos[ia], ay=pos[ia+1], az=pos[ia+2];
    var ux=pos[ib]-ax, uy=pos[ib+1]-ay, uz=pos[ib+2]-az;
    var vx=pos[ic]-ax, vy=pos[ic+1]-ay, vz=pos[ic+2]-az;
    var nx=uy*vz-uz*vy, ny=uz*vx-ux*vz, nz=ux*vy-uy*vx;
    norm[ia]+=nx; norm[ia+1]+=ny; norm[ia+2]+=nz;
    norm[ib]+=nx; norm[ib+1]+=ny; norm[ib+2]+=nz;
    norm[ic]+=nx; norm[ic+1]+=ny; norm[ic+2]+=nz;
  }
  for(var i=0;i<norm.length;i+=3){
    var l=Math.hypot(norm[i],norm[i+1],norm[i+2])||1;
    norm[i]/=l; norm[i+1]/=l; norm[i+2]/=l;
  }
  return norm;
}

function weldSubdivideSmooth(pos, col, idx, weight){
  var outPos = pos.slice(), outCol = col.slice(), outIdx = [];
  var midMap = {};
  function getMid(i1, i2){
    var lo=i1<i2?i1:i2, hi=i1<i2?i2:i1, key=lo+'_'+hi;
    if(midMap[key]!==undefined) return midMap[key];
    var a=i1*3, b=i2*3, ca=i1*4, cb=i2*4;
    var nid = outPos.length/3;
    outPos.push((outPos[a]+outPos[b])*0.5, (outPos[a+1]+outPos[b+1])*0.5, (outPos[a+2]+outPos[b+2])*0.5);
    outCol.push((outCol[ca]+outCol[cb])*0.5, (outCol[ca+1]+outCol[cb+1])*0.5, (outCol[ca+2]+outCol[cb+2])*0.5, (outCol[ca+3]+outCol[cb+3])*0.5);
    midMap[key]=nid;
    return nid;
  }
  for(var i=0;i<idx.length;i+=3){
    var a=idx[i], b=idx[i+1], c=idx[i+2];
    var ab=getMid(a,b), bc=getMid(b,c), ca=getMid(c,a);
    outIdx.push(a,ab,ca, ab,b,bc, ca,bc,c, ab,bc,ca);
  }
  if(weight>0){
    var vc=outPos.length/3, sx=new Float32Array(vc), sy=new Float32Array(vc), sz=new Float32Array(vc), cnt=new Int32Array(vc);
    for(var i=0;i<outIdx.length;i+=3){
      var a=outIdx[i], b=outIdx[i+1], c=outIdx[i+2];
      sx[a]+=outPos[b*3]+outPos[c*3]; sy[a]+=outPos[b*3+1]+outPos[c*3+1]; sz[a]+=outPos[b*3+2]+outPos[c*3+2]; cnt[a]+=2;
      sx[b]+=outPos[a*3]+outPos[c*3]; sy[b]+=outPos[a*3+1]+outPos[c*3+1]; sz[b]+=outPos[a*3+2]+outPos[c*3+2]; cnt[b]+=2;
      sx[c]+=outPos[a*3]+outPos[b*3]; sy[c]+=outPos[a*3+1]+outPos[b*3+1]; sz[c]+=outPos[a*3+2]+outPos[b*3+2]; cnt[c]+=2;
    }
    for(var v=0;v<vc;v++){
      if(cnt[v]>0){
        outPos[v*3] += (sx[v]/cnt[v]-outPos[v*3])*weight;
        outPos[v*3+1] += (sy[v]/cnt[v]-outPos[v*3+1])*weight;
        outPos[v*3+2] += (sz[v]/cnt[v]-outPos[v*3+2])*weight;
      }
    }
  }
  return { pos: outPos, col: outCol, idx: outIdx };
}

function buildEdgeArray(idx){
  var seen = {}, edges = [];
  for(var i=0;i<idx.length;i+=3){
    var pairs=[[idx[i],idx[i+1]],[idx[i+1],idx[i+2]],[idx[i+2],idx[i]]];
    for(var p=0;p<3;p++){
      var a=pairs[p][0], b=pairs[p][1], key=(a<b?a:b)+'_'+(a<b?b:a);
      if(!seen[key]){ seen[key]=1; edges.push(a,b); }
    }
  }
  return edges;
}

function buildObjectFromBuilder(id, name, role, mb, colorHex){
  var o = {
    id: id, name: name, role: role, visible: true, colorHex: colorHex || '#E5E7EB',
    basePos: mb.pos.slice(), baseCol: mb.col.slice(), baseIdx: mb.idx.slice(),
    t: { px:0, py:0, pz:0, rx:0, ry:0, rz:0, sx:1, sy:1, sz:1 },
    subdiv: 0, mirrorX: false, arrayN: 1, arrayStepY: 1.2,
    glPos: null, glNorm: null, glCol: null, glIdx: null, glEdges: null,
    vertCount: 0, triCount: 0, useUint32: false
  };
  rebuildObjectBuffers(o);
  return o;
}

function rebuildObjectBuffers(o){
  var pos = o.basePos.slice(), col = o.baseCol.slice(), idx = o.baseIdx.slice();
  if(o.mirrorX){
    var vBase = pos.length/3;
    for(var i=0;i<vBase;i++){
      pos.push(-pos[i*3], pos[i*3+1], pos[i*3+2]);
      col.push(col[i*4], col[i*4+1], col[i*4+2], col[i*4+3]);
    }
    var iBase = idx.length;
    for(var i=0;i<iBase;i+=3){
      idx.push(vBase+idx[i], vBase+idx[i+2], vBase+idx[i+1]);
    }
  }
  var copies = Math.max(1, Math.min(20, o.arrayN || 1));
  if(copies > 1){
    var p0=pos.slice(), c0=col.slice(), i0=idx.slice(), vc=p0.length/3;
    for(var k=1;k<copies;k++){
      var off = pos.length/3, dy = k * o.arrayStepY;
      for(var v=0;v<vc;v++){
        pos.push(p0[v*3], p0[v*3+1]+dy, p0[v*3+2]);
        col.push(c0[v*4], c0[v*4+1], c0[v*4+2], c0[v*4+3]);
      }
      for(var j=0;j<i0.length;j++) idx.push(off+i0[j]);
    }
  }
  for(var s=0;s<Math.min(2, o.subdiv);s++){
    if(idx.length/3 < 8500){
      var res = weldSubdivideSmooth(pos, col, idx, 0.14);
      pos=res.pos; col=res.col; idx=res.idx;
    }
  }
  var norm = computeNormals(pos, idx, true);
  var edges = buildEdgeArray(idx);
  o.evalPos = pos; o.evalNorm = norm; o.evalCol = col; o.evalIdx = idx;
  o.vertCount = pos.length/3;
  o.triCount = idx.length/3;
  if(!gl) return;
  if(!o.glPos) o.glPos=gl.createBuffer();
  if(!o.glNorm) o.glNorm=gl.createBuffer();
  if(!o.glCol) o.glCol=gl.createBuffer();
  if(!o.glIdx) o.glIdx=gl.createBuffer();
  if(!o.glEdges) o.glEdges=gl.createBuffer();

  gl.bindBuffer(gl.ARRAY_BUFFER, o.glPos);
  gl.bufferData(gl.ARRAY_BUFFER, new Float32Array(pos), gl.DYNAMIC_DRAW);
  gl.bindBuffer(gl.ARRAY_BUFFER, o.glNorm);
  gl.bufferData(gl.ARRAY_BUFFER, norm, gl.DYNAMIC_DRAW);
  gl.bindBuffer(gl.ARRAY_BUFFER, o.glCol);
  gl.bufferData(gl.ARRAY_BUFFER, new Float32Array(col), gl.STATIC_DRAW);

  o.useUint32 = (o.vertCount > 65530 && uintExt);
  gl.bindBuffer(gl.ELEMENT_ARRAY_BUFFER, o.glIdx);
  gl.bufferData(gl.ELEMENT_ARRAY_BUFFER, o.useUint32 ? new Uint32Array(idx) : new Uint16Array(idx), gl.STATIC_DRAW);

  o.edgeCount = edges.length;
  gl.bindBuffer(gl.ELEMENT_ARRAY_BUFFER, o.glEdges);
  gl.bufferData(gl.ELEMENT_ARRAY_BUFFER, o.useUint32 ? new Uint32Array(edges) : new Uint16Array(edges), gl.STATIC_DRAW);
}

// ==================== HIGH-POLY REAL ESTATE & VEHICLE PRESETS ====================
var sceneObjects = [], selectedId = null, sceneName = 'Luxury Modern Villa';
var curPreset = '$safePreset', towerFloorTarget = $safeFloors;

function loadPreset(presetId, floorsOpt){
  curPreset = presetId;
  if(floorsOpt) towerFloorTarget = floorsOpt;
  sceneObjects = [];
  if(presetId === 'tower'){
    sceneName = towerFloorTarget + '-Floor Commercial Skyscraper';
    var podiumStone=[0.30,0.34,0.40,1], glass=[0.24,0.74,0.96,0.78], steel=[0.88,0.90,0.93,1], gold=[0.98,0.75,0.16,1];
    var mb0=new MeshBuilder();
    mb0.box(0,-0.25,0, 7.2,0.5,7.2, [0.18,0.20,0.24,1]);
    mb0.box(0,0.55,0, 5.4,1.2,5.4, podiumStone);
    [-2.2,-0.8,0.8,2.2].forEach(function(cx){ mb0.cylinder(cx,0.55,2.75, 0.16,1.25,14,'y', steel); });
    sceneObjects.push(buildObjectFromBuilder('tower_base','Granite Podium & Lobby','Base',mb0,'#4B5563'));

    var mbF=new MeshBuilder();
    var stackN = Math.max(2, Math.min(20, Math.round(towerFloorTarget/2)));
    for(var f=0;f<2;f++){
      var fy = 1.45 + f*0.75;
      mbF.box(0,fy,0, 3.8,0.62,3.8, glass);
      mbF.box(0,fy+0.34,0, 4.05,0.10,4.05, steel);
      var m=1.92;
      mbF.box(-m,fy,m,0.16,0.72,0.16,podiumStone); mbF.box(m,fy,m,0.16,0.72,0.16,podiumStone);
      mbF.box(-m,fy,-m,0.16,0.72,0.16,podiumStone); mbF.box(m,fy,-m,0.16,0.72,0.16,podiumStone);
      if(f===1) mbF.box(0,fy-0.12,2.15, 2.2,0.12,0.5, steel);
    }
    var towerObj = buildObjectFromBuilder('tower_floors','Curtain Glass Floors (Array)','Floor',mbF,'#38BDF8');
    towerObj.arrayN = stackN; towerObj.arrayStepY = 1.50;
    rebuildObjectBuffers(towerObj);
    sceneObjects.push(towerObj);

    var mbC=new MeshBuilder();
    var topY = 1.45 + stackN*1.50;
    mbC.box(0,topY,0, 3.0,0.65,3.0, podiumStone);
    mbC.box(0,topY+0.42,0, 2.5,0.16,2.5, gold);
    mbC.cylinder(0,topY+1.3,0, 0.10,1.7,12,'y', steel);
    sceneObjects.push(buildObjectFromBuilder('tower_crown','Penthouse Crown & Spire','Roof',mbC,'#FBBF24'));
  }
  else if(presetId === 'interior'){
    sceneName = 'Luxury Apartment Interior';
    var oak=[0.66,0.44,0.28,1], wall=[0.95,0.93,0.89,1], sofa=[0.28,0.34,0.42,1], cush=[0.90,0.92,0.95,1], glass=[0.58,0.84,0.98,0.68], brass=[0.96,0.74,0.18,1];
    var mb1=new MeshBuilder();
    mb1.box(0,-0.1,0, 7.6,0.22,6.6, oak);
    mb1.box(0,1.8,-3.15, 7.6,3.8,0.28, wall);
    mb1.box(-3.65,1.8,0, 0.28,3.8,6.6, wall);
    mb1.box(-3.48,1.9,0.2, 0.12,2.4,3.4, glass);
    sceneObjects.push(buildObjectFromBuilder('int_shell','Cutaway Walls & Oak Floor','Structure',mb1,'#F3EFE6'));

    var mb2=new MeshBuilder();
    mb2.box(0.2,0.03,0.6, 4.6,0.06,3.2, [0.82,0.79,0.74,1]);
    mb2.box(0.3,0.42,-1.2, 4.0,0.65,1.25, sofa);
    mb2.box(0.3,1.02,-1.65, 4.0,0.75,0.32, sofa);
    mb2.box(-1.25,0.42,0.1, 1.25,0.65,2.2, sofa);
    mb2.box(-0.3,0.82,-1.2, 0.9,0.38,0.75, cush);
    mb2.box(0.9,0.82,-1.2, 0.9,0.38,0.75, cush);
    mb2.box(0.5,0.52,0.85, 2.0,0.14,1.15, [0.12,0.15,0.20,1]);
    [[-0.35,0.38],[1.35,0.38],[-0.35,1.32],[1.35,1.32]].forEach(function(p){ mb2.cylinder(p[0],0.22,p[1],0.06,0.45,10,'y',brass); });
    sceneObjects.push(buildObjectFromBuilder('int_sofa','Sectional Sofa & Table','Furniture',mb2,'#475569'));

    var mb3=new MeshBuilder();
    mb3.box(0.4,0.35,2.65, 3.6,0.55,0.65, oak);
    mb3.box(0.4,2.05,-2.98, 3.2,1.65,0.12, [0.06,0.08,0.12,1]);
    mb3.cylinder(0.4,3.15,0.7, 0.05,1.2,10,'y', brass);
    mb3.torus(0.4,2.55,0.7, 0.72,0.08,24,10, [0.99,0.94,0.55,1]);
    sceneObjects.push(buildObjectFromBuilder('int_media','TV Wall & Halo Chandelier','Lighting',mb3,'#FBBF24'));
  }
  else if(presetId === 'porsche' || presetId === 'lambo'){
    var isLambo = (presetId === 'lambo');
    sceneName = isLambo ? 'Lamborghini Sian FKP 37' : 'Porsche 911 GT3 RS';
    var paint = isLambo ? [0.08,0.72,0.78,1] : [0.88,0.15,0.16,1];
    var carbon=[0.11,0.12,0.14,1], glass=[0.55,0.80,0.96,0.78], rimGold=isLambo?[0.85,0.62,0.32,1]:[0.98,0.82,0.20,1], rubber=[0.08,0.09,0.11,1];
    var mbB=new MeshBuilder();
    var prof = isLambo ? [
      {z:-3.6,w:1.15,by:0.18,ty:0.42,rw:0.85},{z:-3.1,w:1.48,by:0.16,ty:0.75,rw:1.15},{z:-2.2,w:1.58,by:0.16,ty:0.94,rw:1.25},
      {z:-1.1,w:1.56,by:0.16,ty:1.05,rw:1.18},{z:-0.2,w:1.58,by:0.16,ty:1.68,rw:0.95},{z:0.8,w:1.60,by:0.16,ty:1.65,rw:0.98},
      {z:1.9,w:1.68,by:0.16,ty:1.22,rw:1.22},{z:2.9,w:1.64,by:0.16,ty:1.08,rw:1.30},{z:3.5,w:1.46,by:0.24,ty:0.86,rw:1.12}
    ] : [
      {z:-3.5,w:1.05,by:0.18,ty:0.55,rw:0.82},{z:-3.1,w:1.42,by:0.16,ty:0.86,rw:1.12},{z:-2.4,w:1.52,by:0.16,ty:1.04,rw:1.18},
      {z:-1.3,w:1.50,by:0.16,ty:1.14,rw:1.12},{z:-0.3,w:1.52,by:0.16,ty:1.84,rw:0.96},{z:0.7,w:1.54,by:0.16,ty:1.86,rw:0.96},
      {z:1.8,w:1.60,by:0.16,ty:1.42,rw:1.14},{z:2.8,w:1.64,by:0.16,ty:1.16,rw:1.24},{z:3.5,w:1.44,by:0.24,ty:0.92,rw:1.12}
    ];
    var rings=[];
    prof.forEach(function(s){
      rings.push([
        mbB.addV(-s.w,s.by,s.z,paint), mbB.addV(s.w,s.by,s.z,paint),
        mbB.addV(s.w,(s.by+s.ty)*0.48,s.z,paint), mbB.addV(s.rw,s.ty,s.z,paint),
        mbB.addV(-s.rw,s.ty,s.z,paint), mbB.addV(-s.w,(s.by+s.ty)*0.48,s.z,paint)
      ]);
    });
    for(var i=0;i<rings.length-1;i++){
      var r1=rings[i], r2=rings[i+1];
      for(var k=0;k<6;k++){ var kn=(k+1)%6; mbB.quad(r1[k],r1[kn],r2[kn],r2[k]); }
    }
    var f0=rings[0], b0=rings[rings.length-1];
    mbB.quad(f0[0],f0[1],f0[2],f0[5]); mbB.quad(f0[5],f0[2],f0[3],f0[4]);
    mbB.quad(b0[1],b0[0],b0[5],b0[2]); mbB.quad(b0[2],b0[5],b0[4],b0[3]);
    mbB.box(0,0.14,-3.35, 2.8,0.12,0.55, carbon);
    sceneObjects.push(buildObjectFromBuilder('car_body',sceneName+' Body','Vehicle',mbB,'#DC2626'));

    var mbG=new MeshBuilder();
    mbG.box(0,1.44,-0.65, 1.85,0.45,1.0, glass);
    mbG.box(0,1.46,1.35, 1.85,0.40,1.0, glass);
    mbG.sphere(-0.98,0.92,-2.95, 0.22,0.14,0.28, 8,12, [0.92,0.97,1,1]);
    mbG.sphere(0.98,0.92,-2.95, 0.22,0.14,0.28, 8,12, [0.92,0.97,1,1]);
    mbG.box(0,0.88,3.52, 2.4,0.12,0.08, [1.0,0.2,0.2,1]);
    sceneObjects.push(buildObjectFromBuilder('car_glass','Cockpit Glass & LEDs','Glass',mbG,'#93C5FD'));

    var mbW=new MeshBuilder();
    mbW.box(0,2.14,3.15, 2.95,0.10,0.62, carbon);
    mbW.box(-1.48,2.12,3.15, 0.08,0.48,0.74, paint);
    mbW.box(1.48,2.12,3.15, 0.08,0.48,0.74, paint);
    mbW.box(-0.56,1.62,2.95, 0.10,0.95,0.26, carbon);
    mbW.box(0.56,1.62,2.95, 0.10,0.95,0.26, carbon);
    sceneObjects.push(buildObjectFromBuilder('car_aero','Swan-Neck GT3 Wing','Aero',mbW,'#18181B'));

    var mbWh=new MeshBuilder();
    [[-1.46,0.52,-2.15],[1.46,0.52,-2.15],[-1.54,0.54,2.15],[1.54,0.54,2.15]].forEach(function(w){
      mbWh.cylinder(w[0],w[1],w[2], 0.54,0.44,24,'x', rubber);
      var sx = w[0]<0 ? w[0]-0.08 : w[0]+0.08;
      mbWh.cylinder(sx,w[1],w[2], 0.36,0.34,18,'x', rimGold);
      mbWh.cylinder(sx,w[1],w[2], 0.14,0.38,10,'x', [0.95,0.18,0.18,1]);
    });
    sceneObjects.push(buildObjectFromBuilder('car_wheels','4x Forged Alloys & Brakes','Wheels',mbWh,'#FACC15'));
  }
  else {
    // LUXURY MODERN REAL ESTATE VILLA
    sceneName = 'Luxury Modern Villa';
    var cream=[0.93,0.90,0.85,1], slate=[0.20,0.23,0.27,1], teak=[0.61,0.40,0.27,1];
    var glass=[0.48,0.83,0.98,0.72], water=[0.06,0.65,0.91,0.84], lawn=[0.24,0.50,0.28,1], glow=[0.99,0.90,0.54,1];

    var mbP=new MeshBuilder();
    mbP.box(0,-0.12,0, 9.8,0.24,7.8, [0.28,0.31,0.36,1]);
    mbP.box(-1.8,0.03,1.5, 4.9,0.08,3.6, lawn);
    mbP.box(2.5,0.03,-1.2, 3.6,0.08,4.0, [0.42,0.45,0.50,1]);
    sceneObjects.push(buildObjectFromBuilder('villa_plot','Site Plinth & Lawn','Landscape',mbP,'#475569'));

    var mbPool=new MeshBuilder();
    mbPool.box(-1.9,0.06,1.5, 3.0,0.14,1.65, [0.84,0.81,0.76,1]);
    mbPool.box(-1.9,0.12,1.5, 2.75,0.10,1.38, water);
    mbPool.box(0.45,0.06,1.5, 1.55,0.12,1.68, teak);
    sceneObjects.push(buildObjectFromBuilder('villa_pool','Infinity Pool & Teak Deck','Water',mbPool,'#0EA5E9'));

    var mbG=new MeshBuilder();
    mbG.box(-0.7,0.95,-1.3, 6.4,1.9,3.1, cream);
    mbG.box(2.1,0.95,0.55, 2.3,1.9,2.6, slate);
    [-3.4,-1.9,-0.4,0.9].forEach(function(px){ mbG.cylinder(px,0.95,0.52, 0.14,1.9,14,'y', slate); });
    for(var s=0;s<4;s++) mbG.box(0.65,0.12+s*0.16,0.5+s*0.2, 1.25,0.16,0.3, cream);
    sceneObjects.push(buildObjectFromBuilder('villa_ground','Ground Living Wing','Floor',mbG,'#EDE6DA'));

    var mbU=new MeshBuilder();
    mbU.box(-0.35,2.92,-0.65, 7.0,1.72,3.3, cream);
    mbU.box(-0.35,1.96,0.0, 7.45,0.22,3.9, slate);
    mbU.box(-0.35,3.88,-0.65, 7.35,0.22,3.6, slate);
    for(var i=0;i<8;i++) mbU.box(-3.45+i*0.38,2.92,1.02, 0.11,1.62,0.14, teak);
    for(var pz=-2.0;pz<=0.85;pz+=0.48) mbU.box(-0.65,4.12,pz, 4.4,0.12,0.12, teak);
    sceneObjects.push(buildObjectFromBuilder('villa_upper','Cantilever Suite & Pergola','Floor',mbU,'#D6CFC3'));

    var mbGl=new MeshBuilder();
    mbGl.box(-1.6,0.95,0.28, 4.0,1.62,0.12, glass);
    mbGl.box(0.4,2.92,1.02, 4.0,1.46,0.12, glass);
    mbGl.box(-0.35,2.30,1.26, 7.1,0.44,0.08, glass);
    mbGl.box(-1.6,0.95,-0.1, 3.5,1.3,0.12, glow);
    mbGl.box(0.4,2.92,0.65, 3.5,1.15,0.12, glow);
    sceneObjects.push(buildObjectFromBuilder('villa_glass','Curtain Glass & Interior Light','Glass',mbGl,'#7DD3FC'));

    var mbTr=new MeshBuilder();
    [[-3.9,2.1],[-4.0,-1.0],[3.8,2.1]].forEach(function(p){
      mbTr.cylinder(p[0],0.55,p[1], 0.12,1.1,10,'y', teak);
      mbTr.sphere(p[0],1.35,p[1], 0.58,0.66,0.58, 8,12, lawn);
    });
    sceneObjects.push(buildObjectFromBuilder('villa_trees','Courtyard Landscaping','Foliage',mbTr,'#3D7A47'));
  }
  selectedId = sceneObjects[0] ? sceneObjects[0].id : null;
  updateHud();
  renderDock();
  if(window.GoldyBlender && window.GoldyBlender.onToast){
    window.GoldyBlender.onToast('Loaded ' + sceneName);
  }
}

// ==================== WORKSPACE STATE & CONTROLS ====================
var mode = 'object', tool = 'select', shadeMode = 'rendered', dockTab = 'scenes';
var showGrid = true, showWireOverlay = false;
var camYaw = -38, camPitch = 24, camDist = 11.5, camTarget = [0, 1.1, 0];
var cursor3d = [0, 0.5, 0];
var sculptMode = 'inflate', sculptRadius = 1.25, sculptStrength = 0.22;
var activeSwatch = [0.93, 0.90, 0.85, 1.0];
var addCounter = 1;

function getSel(){
  for(var i=0;i<sceneObjects.length;i++) if(sceneObjects[i].id===selectedId) return sceneObjects[i];
  return sceneObjects[0] || null;
}

function setMode(m){
  mode = m;
  ['object','edit','sculpt'].forEach(function(k){
    var el=document.getElementById('mode_'+k);
    if(el) el.className = 'pill' + (k===m ? ' active-orange' : '');
  });
  var sb=document.getElementById('tool_sculpt');
  if(sb) sb.className='toolbtn'+(m==='sculpt'?' sculpt-active':'');
  if(m==='edit') showWireOverlay=true;
  renderGizmoBar();
}

function setShading(s){
  shadeMode = s;
  ['wire','solid','rendered','xray'].forEach(function(k){
    var el=document.getElementById('shade_'+k);
    if(el) el.className = 'pill' + (k===s ? ' active-blue' : '');
  });
}

function setTool(t){
  tool = t;
  ['select','cursor','move','rotate','scale','extrude'].forEach(function(k){
    var el=document.getElementById('tool_'+k);
    if(el) el.className = 'toolbtn' + (k===t ? ' active' : '');
  });
  renderGizmoBar();
}

function toggleGrid(){
  showGrid = !showGrid;
  document.getElementById('btn_grid').className = 'pill' + (showGrid ? ' active-green' : '');
}
function toggleWireOverlay(){
  showWireOverlay = !showWireOverlay;
  document.getElementById('btn_wire_ov').className = 'pill' + (showWireOverlay ? ' active-green' : '');
}

function setDockTab(tab){
  dockTab = tab;
  ['scenes','outliner','transform','modifiers','add'].forEach(function(k){
    var el=document.getElementById('tab_'+k);
    if(el) el.className = 'pill' + (k===tab ? ' active-orange' : '');
  });
  renderDock();
}

var snapIndex = 0;
function cycleCameraSnap(){
  var views = [
    {y:-38,p:24,l:'3/4 Perspective'}, {y:0,p:4,l:'Front Ortho (+Y)'},
    {y:-90,p:4,l:'Right Ortho (+X)'}, {y:0,p:84,l:'Top Ortho (+Z)'}
  ];
  snapIndex = (snapIndex+1)%views.length;
  camYaw = views[snapIndex].y; camPitch = views[snapIndex].p;
  if(window.GoldyBlender && window.GoldyBlender.onToast) window.GoldyBlender.onToast('View: '+views[snapIndex].l);
}

function applySubdivideSelected(){
  var o = getSel(); if(!o) return;
  if(o.subdiv < 2){ o.subdiv++; rebuildObjectBuffers(o); updateHud(); }
  else { o.subdiv = 0; rebuildObjectBuffers(o); updateHud(); }
}

function nudgeTransform(prop, delta){
  var o = getSel(); if(!o) return;
  if(prop==='scale'){ o.t.sx=Math.max(0.2,o.t.sx+delta); o.t.sy=Math.max(0.2,o.t.sy+delta); o.t.sz=Math.max(0.2,o.t.sz+delta); }
  else o.t[prop] += delta;
  if(dockTab==='transform') renderDock();
}

function extrudeSelectedFaces(amt){
  var o = getSel(); if(!o) return;
  var norm = computeNormals(o.basePos, o.baseIdx, true);
  for(var i=0;i<o.basePos.length;i++){ o.basePos[i] += norm[i]*amt; }
  rebuildObjectBuffers(o); updateHud();
}

function renderGizmoBar(){
  var bar = document.getElementById('gizmo_bar');
  var h = '';
  if(mode === 'sculpt'){
    h += '<span style="color:#38BDF8;font-weight:700">Sculpt Brush (Drag mesh):</span>';
    ['inflate','smooth','pinch'].forEach(function(b){
      h += '<button class="step-btn '+(sculptMode===b?'accent':'')+'" onclick="sculptMode=\''+b+'\';renderGizmoBar()">'+b.toUpperCase()+'</button>';
    });
    h += '<button class="step-btn" onclick="applySubdivideSelected()">Subdiv+</button>';
  } else if(tool === 'move'){
    h += '<span style="color:#FF9500;font-weight:700">Move:</span>';
    [['-X','px',-0.35],['+X','px',0.35],['-Y','py',-0.35],['+Y','py',0.35],['-Z','pz',-0.35],['+Z','pz',0.35]].forEach(function(s){
      h += '<button class="step-btn" onclick="nudgeTransform(\''+s[1]+'\','+s[2]+')">'+s[0]+'</button>';
    });
  } else if(tool === 'rotate'){
    h += '<span style="color:#FF9500;font-weight:700">Rotate:</span>';
    [['Rx-15','rx',-15],['Rx+15','rx',15],['Ry-15','ry',-15],['Ry+15','ry',15],['Rz-15','rz',-15],['Rz+15','rz',15]].forEach(function(s){
      h += '<button class="step-btn" onclick="nudgeTransform(\''+s[1]+'\','+s[2]+')">'+s[0]+'</button>';
    });
  } else if(tool === 'scale'){
    h += '<span style="color:#FF9500;font-weight:700">Scale:</span>';
    h += '<button class="step-btn" onclick="nudgeTransform(\'scale\',-0.15)">-15%</button>';
    h += '<button class="step-btn" onclick="nudgeTransform(\'scale\',0.15)">+15%</button>';
    h += '<button class="step-btn" onclick="nudgeTransform(\'sy\',0.2)">Tall +Y</button>';
  } else if(tool === 'extrude'){
    h += '<span style="color:#FF9500;font-weight:700">Extrude / Inset:</span>';
    h += '<button class="step-btn accent" onclick="extrudeSelectedFaces(0.14)">Extrude +</button>';
    h += '<button class="step-btn" onclick="extrudeSelectedFaces(-0.14)">Inset -</button>';
    h += '<button class="step-btn" onclick="applySubdivideSelected()">Subdiv Smooth</button>';
  } else if(tool === 'cursor'){
    h += '<span style="color:#FF9500;font-weight:700">3D Cursor:</span>';
    h += '<button class="step-btn" onclick="cursor3d[0]-=0.5">-X</button>';
    h += '<button class="step-btn" onclick="cursor3d[0]+=0.5">+X</button>';
    h += '<button class="step-btn" onclick="cursor3d[1]+=0.5">+Y</button>';
    h += '<button class="step-btn" onclick="cursor3d[1]-=0.5">-Y</button>';
    h += '<button class="step-btn accent" onclick="cursor3d=[0,0.5,0]">Origin</button>';
  } else {
    h += '<span style="color:#CBD5E1">Orbit: 1-Finger Drag | Zoom: Pinch | Tap Part in Outliner | Tap XYZ Gizmo to Snap</span>';
  }
  bar.innerHTML = h;
}

function updateHud(){
  var o = getSel(), tv=0, tf=0, vis=0;
  sceneObjects.forEach(function(obj){ if(obj.visible){ vis++; tv+=obj.vertCount; tf+=obj.triCount; } });
  document.getElementById('hud_title').textContent = (o?o.name:sceneName);
  document.getElementById('hud_stats').textContent = vis+' Objs | '+tv.toLocaleString()+' Verts | '+tf.toLocaleString()+' Tris | WebGL GPU';
}

function spawnAtCursor(kind){
  var mb = new MeshBuilder(), c = activeSwatch, name = kind + ' #' + addCounter++;
  if(kind==='wall'){ mb.box(0,0,0, 2.8,1.7,0.24, c); }
  else if(kind==='window'){ mb.box(0,0,0, 2.0,1.3,0.12, [0.48,0.83,0.98,0.75]); mb.box(0,0.68,0,2.1,0.10,0.18,[0.2,0.24,0.3,1]); mb.box(0,-0.68,0,2.1,0.10,0.18,[0.2,0.24,0.3,1]); }
  else if(kind==='pillar'){ mb.cylinder(0,0,0, 0.22,2.0,18,'y', c); mb.box(0,-0.96,0,0.6,0.14,0.6,c); mb.box(0,0.96,0,0.6,0.14,0.6,c); }
  else if(kind==='stairs'){ for(var s=0;s<7;s++) mb.box(0,-0.6+s*0.22,-0.6+s*0.25, 1.4,0.22,0.32, c); }
  else if(kind==='roof'){ mb.pitchedRoof(0,-0.4,0, 3.0,1.1,2.8, c); }
  else if(kind==='sphere'){ mb.sphere(0,0,0, 0.85,0.85,0.85, 16,24, c); }
  else if(kind==='cylinder'){ mb.cylinder(0,0,0, 0.68,1.65,24,'y', c); }
  else if(kind==='torus'){ mb.torus(0,0,0, 0.72,0.24, 24,14, c); }
  else if(kind==='cone'){ mb.cone(0,0,0, 0.8,1.6,22, c); }
  else { mb.box(0,0,0, 1.3,1.3,1.3, c); }
  var obj = buildObjectFromBuilder('mesh_'+Date.now()+'_'+addCounter, name, 'Mesh', mb, '#FF9500');
  obj.t.px = cursor3d[0]; obj.t.py = cursor3d[1]; obj.t.pz = cursor3d[2];
  sceneObjects.push(obj);
  selectedId = obj.id;
  updateHud();
  renderDock();
}

function renderDock(){
  var body = document.getElementById('dock_body');
  if(!body) return;
  var o = getSel();
  if(dockTab==='scenes'){
    var h = '<div class="grid2" style="margin-bottom:8px">';
    [['villa','Luxury Modern Villa'],['tower','Glass Skyscraper'],['interior','Apartment Interior'],['porsche','Porsche 911 GT3 RS'],['lambo','Lamborghini Sian']].forEach(function(p){
      h += '<button class="pill '+(curPreset===p[0]?'active-orange':'')+'" onclick="loadPreset(\''+p[0]+'\')">'+p[1]+'</button>';
    });
    h += '<button class="pill active-blue" onclick="exportSceneObj()">Export .OBJ (Blender)</button></div>';
    h += '<div class="row"><span id="floor_lbl">Skyscraper Floors ('+towerFloorTarget+')</span><input type="range" min="4" max="30" value="'+towerFloorTarget+'" oninput="towerFloorTarget=parseInt(this.value);document.getElementById(\'floor_lbl\').textContent=\'Skyscraper Floors (\'+this.value+\')\';if(curPreset===\'tower\')loadPreset(\'tower\',towerFloorTarget)"></div>';
    body.innerHTML = h;
  } else if(dockTab==='outliner'){
    var h = '';
    sceneObjects.forEach(function(obj){
      var sel = (obj.id === (o?o.id:null));
      h += '<div class="card-item '+(sel?'selected':'')+'" onclick="selectedId=\''+obj.id+'\';updateHud();renderDock()">';
      h += '<div style="display:flex;align-items:center;gap:8px;min-width:0"><span class="dot" style="background:'+obj.colorHex+'"></span><div style="overflow:hidden"><div style="font-weight:700;white-space:nowrap;overflow:hidden;text-overflow:ellipsis">'+obj.name+'</div><div style="font-size:10px;color:#9CA3AF">'+obj.role+' • '+obj.vertCount+'v / '+obj.triCount+'t</div></div></div>';
      h += '<div style="display:flex;gap:4px" onclick="event.stopPropagation()">';
      h += '<button class="mini-btn" onclick="toggleVis(\''+obj.id+'\')">'+(obj.visible?'Hide':'Show')+'</button>';
      h += '<button class="mini-btn" onclick="dupObj(\''+obj.id+'\')">Dup</button>';
      if(sceneObjects.length>1) h += '<button class="mini-btn danger" onclick="delObj(\''+obj.id+'\')">X</button>';
      h += '</div></div>';
    });
    body.innerHTML = h;
  } else if(dockTab==='transform'){
    if(!o){ body.innerHTML='No selection'; return; }
    var h = '<div class="row"><strong style="color:#FF9500">'+o.name+'</strong><button class="mini-btn" onclick="resetSelTrans()">Reset</button></div>';
    [['Loc X','px',-5,5,0.1],['Loc Y','py',-3,8,0.1],['Loc Z','pz',-5,5,0.1],['Rot Y','ry',-180,180,1],['Scale','scale',0.3,2.5,0.05]].forEach(function(r){
      var val = r[1]==='scale'?o.t.sx:o.t[r[1]];
      h += '<div class="row"><span style="width:52px">'+r[0]+'</span><input type="range" min="'+r[2]+'" max="'+r[3]+'" step="'+r[4]+'" value="'+val+'" oninput="setTransVal(\''+r[1]+'\',parseFloat(this.value));this.nextSibling.textContent=parseFloat(this.value).toFixed(1)"><span style="width:36px;text-align:right;color:#FF9500">'+val.toFixed(1)+'</span></div>';
    });
    body.innerHTML = h;
  } else if(dockTab==='modifiers'){
    if(!o){ body.innerHTML='No selection'; return; }
    var h = '<div class="row"><strong style="color:#FF9500">Modifiers: '+o.name+'</strong></div>';
    h += '<div class="row"><span>Subdivision Surface</span><div style="display:flex;gap:4px">';
    [0,1,2].forEach(function(lvl){ h += '<button class="mini-btn '+(o.subdiv===lvl?'accent':'')+'" style="'+(o.subdiv===lvl?'background:#FF9500;color:#111':'')+'" onclick="setSubdiv('+lvl+')">'+lvl+'x</button>'; });
    h += '</div></div>';
    h += '<div class="row"><span>Mirror X Symmetry</span><button class="mini-btn" style="'+(o.mirrorX?'background:#34D399;color:#111':'')+'" onclick="toggleMirror()">'+(o.mirrorX?'ON':'OFF')+'</button></div>';
    h += '<div class="row"><span>Array Stack (Floors)</span><input type="range" min="1" max="14" step="1" value="'+o.arrayN+'" oninput="setArrayN(parseInt(this.value));this.nextSibling.textContent=this.value+\'x\'"><span style="width:30px;text-align:right;color:#FF9500">'+o.arrayN+'x</span></div>';
    h += '<div class="row"><span>Array Spacing Y</span><input type="range" min="0.5" max="3.0" step="0.1" value="'+o.arrayStepY+'" oninput="setArrayStep(parseFloat(this.value));this.nextSibling.textContent=parseFloat(this.value).toFixed(1)"><span style="width:30px;text-align:right;color:#FF9500">'+o.arrayStepY.toFixed(1)+'</span></div>';
    body.innerHTML = h;
  } else if(dockTab==='add'){
    var swatches = [['#EDE6DA',[0.93,0.90,0.85,1]],['#7DD3FC',[0.48,0.83,0.98,0.75]],['#9C6644',[0.61,0.40,0.27,1]],['#333942',[0.20,0.23,0.27,1]],['#DC2626',[0.86,0.15,0.15,1]],['#FACC15',[0.98,0.80,0.08,1]],['#3D7A47',[0.24,0.48,0.28,1]]];
    var h = '<div class="row"><span>Material:</span><div style="display:flex;gap:6px">';
    swatches.forEach(function(sw, idx){ h += '<div class="swatch" style="background:'+sw[0]+'" onclick="activeSwatch=['+sw[1].join(',')+']"></div>'; });
    h += '</div></div><div class="grid3">';
    [['wall','Wall'],['window','Glass Window'],['pillar','Column'],['stairs','Stairs'],['roof','Roof'],['cube','Cube'],['sphere','UV Sphere'],['cylinder','Cylinder'],['torus','Torus']].forEach(function(m){
      h += '<button class="mini-btn" onclick="spawnAtCursor(\''+m[0]+'\')">+ '+m[1]+'</button>';
    });
    h += '</div>';
    body.innerHTML = h;
  }
}

function toggleVis(id){ sceneObjects.forEach(function(o){ if(o.id===id) o.visible=!o.visible; }); updateHud(); renderDock(); }
function dupObj(id){
  var o = sceneObjects.find(function(x){return x.id===id;}); if(!o) return;
  var mb = new MeshBuilder(); mb.pos=o.basePos.slice(); mb.col=o.baseCol.slice(); mb.idx=o.baseIdx.slice();
  var copy = buildObjectFromBuilder(id+'_c_'+Date.now(), o.name+' Copy', o.role, mb, o.colorHex);
  copy.t = Object.assign({}, o.t, { px: o.t.px + 1.2 });
  sceneObjects.push(copy); selectedId=copy.id; updateHud(); renderDock();
}
function delObj(id){
  sceneObjects = sceneObjects.filter(function(x){return x.id!==id;});
  if(selectedId===id) selectedId = sceneObjects[0]?sceneObjects[0].id:null;
  updateHud(); renderDock();
}
function resetSelTrans(){ var o=getSel(); if(o){ o.t={px:0,py:0,pz:0,rx:0,ry:0,rz:0,sx:1,sy:1,sz:1}; renderDock(); } }
function setTransVal(k,v){
  var o=getSel(); if(!o) return;
  if(k==='scale'){ o.t.sx=v; o.t.sy=v; o.t.sz=v; } else o.t[k]=v;
}
function setSubdiv(lvl){ var o=getSel(); if(o){ o.subdiv=lvl; rebuildObjectBuffers(o); updateHud(); renderDock(); } }
function toggleMirror(){ var o=getSel(); if(o){ o.mirrorX=!o.mirrorX; rebuildObjectBuffers(o); updateHud(); renderDock(); } }
function setArrayN(n){ var o=getSel(); if(o){ o.arrayN=n; rebuildObjectBuffers(o); updateHud(); } }
function setArrayStep(st){ var o=getSel(); if(o){ o.arrayStepY=st; rebuildObjectBuffers(o); } }

function exportSceneObj(){
  var lines = ['# Exported from Ultron Blender 5.3 Workstation (Goldy)', '# Scene: ' + sceneName];
  var vOff = 1;
  sceneObjects.forEach(function(o){
    if(!o.visible || !o.evalPos) return;
    lines.push('o ' + o.name.replace(/[^A-Za-z0-9_]+/g,'_'));
    var m = matTRS(o.t);
    for(var i=0;i<o.evalPos.length;i+=3){
      var p = transformPointMat(m, [o.evalPos[i], o.evalPos[i+1], o.evalPos[i+2]]);
      lines.push('v ' + p[0].toFixed(4) + ' ' + (-p[2]).toFixed(4) + ' ' + p[1].toFixed(4));
    }
    for(var i=0;i<o.evalIdx.length;i+=3){
      lines.push('f ' + (vOff+o.evalIdx[i]) + ' ' + (vOff+o.evalIdx[i+1]) + ' ' + (vOff+o.evalIdx[i+2]));
    }
    vOff += o.vertCount;
  });
  var objTxt = lines.join('\n');
  if(window.GoldyBlender && window.GoldyBlender.onExportObj){
    window.GoldyBlender.onExportObj(sceneName, objTxt);
  }
}

// ==================== GRID & GIZMO STATIC BUFFERS ====================
var gridPos=[], gridCol=[];
for(var g=-8; g<=8; g++){
  var cx = (g===0);
  gridPos.push(-8,0,g, 8,0,g);
  if(cx) gridCol.push(0.88,0.28,0.28,0.85, 0.88,0.28,0.28,0.85); else gridCol.push(1,1,1,0.11, 1,1,1,0.11);
  gridPos.push(g,0,-8, g,0,8);
  if(cx) gridCol.push(0.28,0.82,0.42,0.85, 0.28,0.82,0.42,0.85); else gridCol.push(1,1,1,0.11, 1,1,1,0.11);
}
gridPos.push(0,0,0, 0,3.2,0);
gridCol.push(0.32,0.58,1.0,0.65, 0.32,0.58,1.0,0.65);

var gridPosBuf = gl?gl.createBuffer():null, gridColBuf = gl?gl.createBuffer():null;
if(gl){
  gl.bindBuffer(gl.ARRAY_BUFFER, gridPosBuf); gl.bufferData(gl.ARRAY_BUFFER, new Float32Array(gridPos), gl.STATIC_DRAW);
  gl.bindBuffer(gl.ARRAY_BUFFER, gridColBuf); gl.bufferData(gl.ARRAY_BUFFER, new Float32Array(gridCol), gl.STATIC_DRAW);
}

var dynLinePos = gl?gl.createBuffer():null, dynLineCol = gl?gl.createBuffer():null;
function drawDynamicLines(mvp, verts, cols, asPoints){
  if(!gl || verts.length===0) return;
  gl.useProgram(progLine);
  gl.uniformMatrix4fv(gl.getUniformLocation(progLine,'uMVP'), false, mvp);
  var ap=gl.getAttribLocation(progLine,'aPos'), ac=gl.getAttribLocation(progLine,'aColor');
  gl.bindBuffer(gl.ARRAY_BUFFER, dynLinePos);
  gl.bufferData(gl.ARRAY_BUFFER, new Float32Array(verts), gl.STREAM_DRAW);
  gl.enableVertexAttribArray(ap); gl.vertexAttribPointer(ap,3,gl.FLOAT,false,0,0);
  gl.bindBuffer(gl.ARRAY_BUFFER, dynLineCol);
  gl.bufferData(gl.ARRAY_BUFFER, new Float32Array(cols), gl.STREAM_DRAW);
  gl.enableVertexAttribArray(ac); gl.vertexAttribPointer(ac,4,gl.FLOAT,false,0,0);
  gl.drawArrays(asPoints?gl.POINTS:gl.LINES, 0, verts.length/3);
}

// ==================== INTERACTIVE TOUCH: ORBIT + PINCH + SCULPT ====================
var touches = {}, lastPinch = 0, lastCamVP = matIdentity();

function sculptAtScreen(sx, sy){
  var o = getSel(); if(!o || !o.evalPos) return;
  var rect = canvas.getBoundingClientRect();
  var ndcX = ((sx - rect.left) / rect.width) * 2 - 1;
  var ndcY = 1 - ((sy - rect.top) / rect.height) * 2;
  var m = matTRS(o.t);
  var mvp = matMul(lastCamVP, m);
  var norm = o.evalNorm || computeNormals(o.basePos, o.baseIdx, true);
  var changed = false;
  // Project base vertices & sculpt vertices closest to finger ray with soft radial falloff
  var vc = o.basePos.length/3;
  var bNorm = computeNormals(o.basePos, o.baseIdx, true);
  for(var i=0;i<vc;i++){
    var p = [o.basePos[i*3], o.basePos[i*3+1], o.basePos[i*3+2]];
    var x=mvp[0]*p[0]+mvp[4]*p[1]+mvp[8]*p[2]+mvp[12];
    var y=mvp[1]*p[0]+mvp[5]*p[1]+mvp[9]*p[2]+mvp[13];
    var w=mvp[3]*p[0]+mvp[7]*p[1]+mvp[11]*p[2]+mvp[15];
    if(w <= 0.1) continue;
    var dx = (x/w) - ndcX, dy = (y/w) - ndcY;
    var d = Math.hypot(dx, dy);
    if(d < 0.24){
      var falloff = Math.cos((d/0.24) * Math.PI * 0.5);
      falloff = falloff * falloff;
      var strength = (sculptMode==='pinch' ? -0.09 : 0.11) * falloff;
      if(sculptMode==='smooth'){
        o.basePos[i*3] *= 0.992; o.basePos[i*3+1] *= 0.992; o.basePos[i*3+2] *= 0.992;
      } else {
        o.basePos[i*3]   += bNorm[i*3]   * strength;
        o.basePos[i*3+1] += bNorm[i*3+1] * strength;
        o.basePos[i*3+2] += bNorm[i*3+2] * strength;
      }
      changed = true;
    }
  }
  if(changed){ rebuildObjectBuffers(o); }
}

canvas.addEventListener('pointerdown', function(e){
  canvas.setPointerCapture(e.pointerId);
  touches[e.pointerId] = { x: e.clientX, y: e.clientY };
  if(mode === 'sculpt' && Object.keys(touches).length === 1){ sculptAtScreen(e.clientX, e.clientY); }
});
canvas.addEventListener('pointermove', function(e){
  var prev = touches[e.pointerId]; if(!prev) return;
  var dx = e.clientX - prev.x, dy = e.clientY - prev.y;
  touches[e.pointerId] = { x: e.clientX, y: e.clientY };
  var keys = Object.keys(touches);
  if(keys.length >= 2){
    var p1=touches[keys[0]], p2=touches[keys[1]];
    var dist = Math.hypot(p1.x-p2.x, p1.y-p2.y);
    if(lastPinch>0){ camDist = Math.max(3.2, Math.min(28, camDist * (lastPinch/dist))); }
    lastPinch = dist;
  } else {
    lastPinch = 0;
    if(mode === 'sculpt'){
      sculptAtScreen(e.clientX, e.clientY);
    } else if(tool === 'move' && Math.abs(dx)+Math.abs(dy) > 1){
      var o = getSel();
      if(o){ o.t.px += dx*0.015; o.t.py -= dy*0.015; }
    } else {
      camYaw = (camYaw + dx*0.55) % 360;
      camPitch = Math.max(-82, Math.min(86, camPitch + dy*0.48));
    }
  }
});
canvas.addEventListener('pointerup', function(e){ delete touches[e.pointerId]; lastPinch=0; });
canvas.addEventListener('pointercancel', function(e){ delete touches[e.pointerId]; lastPinch=0; });

// ==================== TOP-RIGHT XYZ GIZMO RENDERER ====================
var gCanvas = document.getElementById('gizmocanvas'), gCtx = gCanvas.getContext('2d');
function drawAxisGizmo(){
  gCtx.clearRect(0,0,156,156);
  var ry=camYaw*Math.PI/180, rx=camPitch*Math.PI/180;
  var cy=Math.cos(ry), sy=Math.sin(ry), cx=Math.cos(rx), sx=Math.sin(rx);
  function rot(x,y,z){
    var x1=x*cy-z*sy, z1=x*sy+z*cy;
    var y2=y*cx-z1*sx, z2=y*sx+z1*cx;
    return [x1,y2,z2];
  }
  var axes = [
    { v:rot(1,0,0), col:'#FF5252', lbl:'X' },
    { v:rot(0,0,-1), col:'#4ADE80', lbl:'Y' },
    { v:rot(0,1,0), col:'#60A5FA', lbl:'Z' }
  ].sort(function(a,b){ return a.v[2]-b.v[2]; });
  var mid=78, len=48;
  axes.forEach(function(a){
    var ex=mid+a.v[0]*len, ey=mid-a.v[1]*len;
    gCtx.strokeStyle=a.col; gCtx.lineWidth=4;
    gCtx.beginPath(); gCtx.moveTo(mid,mid); gCtx.lineTo(ex,ey); gCtx.stroke();
    gCtx.fillStyle=a.col; gCtx.beginPath(); gCtx.arc(ex,ey,14,0,Math.PI*2); gCtx.fill();
    gCtx.fillStyle='#111'; gCtx.font='bold 15px sans-serif'; gCtx.textAlign='center'; gCtx.textBaseline='middle';
    gCtx.fillText(a.lbl, ex, ey);
  });
}

// ==================== MAIN RENDER LOOP ====================
function renderLoop(){
  requestAnimationFrame(renderLoop);
  if(!gl) return;
  var dpr = Math.min(2, window.devicePixelRatio || 1);
  var w = Math.floor(canvas.clientWidth * dpr), h = Math.floor(canvas.clientHeight * dpr);
  if(canvas.width!==w || canvas.height!==h){ canvas.width=w; canvas.height=h; }
  gl.viewport(0,0,w,h);
  gl.clearColor(0.09,0.10,0.13,1.0);
  gl.clear(gl.COLOR_BUFFER_BIT | gl.DEPTH_BUFFER_BIT);
  gl.enable(gl.DEPTH_TEST);
  gl.enable(gl.BLEND);
  gl.blendFunc(gl.SRC_ALPHA, gl.ONE_MINUS_SRC_ALPHA);

  var ry=camYaw*Math.PI/180, rx=camPitch*Math.PI/180;
  var eye = [
    camTarget[0] + camDist*Math.cos(rx)*Math.sin(ry),
    camTarget[1] + camDist*Math.sin(rx),
    camTarget[2] + camDist*Math.cos(rx)*Math.cos(ry)
  ];
  var proj = matPerspective(42*Math.PI/180, w/Math.max(1,h), 0.1, 160);
  var view = matLookAt(eye, camTarget, [0,1,0]);
  var vp = matMul(proj, view);
  lastCamVP = vp;

  // 1. Floor Grid
  if(showGrid){
    gl.useProgram(progLine);
    gl.uniformMatrix4fv(gl.getUniformLocation(progLine,'uMVP'), false, vp);
    var ap=gl.getAttribLocation(progLine,'aPos'), ac=gl.getAttribLocation(progLine,'aColor');
    gl.bindBuffer(gl.ARRAY_BUFFER, gridPosBuf); gl.enableVertexAttribArray(ap); gl.vertexAttribPointer(ap,3,gl.FLOAT,false,0,0);
    gl.bindBuffer(gl.ARRAY_BUFFER, gridColBuf); gl.enableVertexAttribArray(ac); gl.vertexAttribPointer(ac,4,gl.FLOAT,false,0,0);
    gl.drawArrays(gl.LINES, 0, gridPos.length/3);
  }

  // 2. Scene Objects
  var sInt = shadeMode==='wire'?2:(shadeMode==='solid'?1:(shadeMode==='xray'?3:0));
  var lightDir = [0.62, 0.85, 0.45];

  // Draw opaque first, glass/water sorted cleanly
  var ordered = sceneObjects.slice().sort(function(a,b){
    var ag=(a.role==='Glass'||a.role==='Water')?1:0, bg=(b.role==='Glass'||b.role==='Water')?1:0;
    return ag-bg;
  });

  ordered.forEach(function(o){
    if(!o.visible || !o.glPos || o.triCount===0) return;
    var model = matTRS(o.t), mvp = matMul(vp, model);
    var isSel = (o.id === selectedId);
    var idxType = o.useUint32 ? gl.UNSIGNED_INT : gl.UNSIGNED_SHORT;

    if(shadeMode !== 'wire'){
      gl.useProgram(progMesh);
      gl.uniformMatrix4fv(gl.getUniformLocation(progMesh,'uMVP'), false, mvp);
      gl.uniformMatrix4fv(gl.getUniformLocation(progMesh,'uModel'), false, model);
      gl.uniform3fv(gl.getUniformLocation(progMesh,'uCamPos'), eye);
      gl.uniform3fv(gl.getUniformLocation(progMesh,'uLightDir'), lightDir);
      gl.uniform1i(gl.getUniformLocation(progMesh,'uShadeMode'), sInt);
      gl.uniform1f(gl.getUniformLocation(progMesh,'uSelected'), isSel ? 1.0 : 0.0);

      var aP=gl.getAttribLocation(progMesh,'aPos'), aN=gl.getAttribLocation(progMesh,'aNormal'), aC=gl.getAttribLocation(progMesh,'aColor');
      gl.bindBuffer(gl.ARRAY_BUFFER, o.glPos); gl.enableVertexAttribArray(aP); gl.vertexAttribPointer(aP,3,gl.FLOAT,false,0,0);
      gl.bindBuffer(gl.ARRAY_BUFFER, o.glNorm); gl.enableVertexAttribArray(aN); gl.vertexAttribPointer(aN,3,gl.FLOAT,false,0,0);
      gl.bindBuffer(gl.ARRAY_BUFFER, o.glCol); gl.enableVertexAttribArray(aC); gl.vertexAttribPointer(aC,4,gl.FLOAT,false,0,0);
      gl.bindBuffer(gl.ELEMENT_ARRAY_BUFFER, o.glIdx);
      gl.drawElements(gl.TRIANGLES, o.triCount*3, idxType, 0);
    }

    // Wireframe / Selection Orange Edge Overlay
    if(shadeMode==='wire' || showWireOverlay || isSel){
      gl.useProgram(progMesh);
      gl.uniformMatrix4fv(gl.getUniformLocation(progMesh,'uMVP'), false, mvp);
      gl.uniformMatrix4fv(gl.getUniformLocation(progMesh,'uModel'), false, model);
      gl.uniform1i(gl.getUniformLocation(progMesh,'uShadeMode'), 2);
      gl.uniform1f(gl.getUniformLocation(progMesh,'uSelected'), isSel ? 1.0 : 0.0);
      var aP=gl.getAttribLocation(progMesh,'aPos'), aN=gl.getAttribLocation(progMesh,'aNormal'), aC=gl.getAttribLocation(progMesh,'aColor');
      gl.bindBuffer(gl.ARRAY_BUFFER, o.glPos); gl.enableVertexAttribArray(aP); gl.vertexAttribPointer(aP,3,gl.FLOAT,false,0,0);
      gl.bindBuffer(gl.ARRAY_BUFFER, o.glNorm); gl.enableVertexAttribArray(aN); gl.vertexAttribPointer(aN,3,gl.FLOAT,false,0,0);
      gl.bindBuffer(gl.ARRAY_BUFFER, o.glCol); gl.enableVertexAttribArray(aC); gl.vertexAttribPointer(aC,4,gl.FLOAT,false,0,0);
      gl.bindBuffer(gl.ELEMENT_ARRAY_BUFFER, o.glEdges);
      gl.drawElements(gl.LINES, o.edgeCount, idxType, 0);
    }

    // Edit Mode Vertices
    if(mode==='edit' && isSel && o.evalPos){
      var vPts=[], vCols=[];
      var maxPts = Math.min(o.evalPos.length, 2400);
      for(var i=0;i<maxPts;i+=3){ vPts.push(o.evalPos[i],o.evalPos[i+1],o.evalPos[i+2]); vCols.push(1.0,0.62,0.05,1.0); }
      drawDynamicLines(mvp, vPts, vCols, true);
    }
  });

  // 3. 3D Cursor & Selected Object Transform Axis Gizmo
  gl.disable(gl.DEPTH_TEST);
  var cx=cursor3d[0], cy=cursor3d[1], cz=cursor3d[2];
  var cLines=[cx-0.35,cy,cz, cx+0.35,cy,cz, cx,cy-0.35,cz, cx,cy+0.35,cz, cx,cy,cz-0.35, cx,cy,cz+0.35];
  var cCols=[1,0.28,0.28,1, 1,0.28,0.28,1, 1,1,1,1, 1,1,1,1, 0.35,0.7,1,1, 0.35,0.7,1,1];
  drawDynamicLines(vp, cLines, cCols, false);

  var selObj = getSel();
  if(selObj && (tool==='move'||tool==='rotate'||tool==='scale')){
    var px=selObj.t.px, py=selObj.t.py+1.0, pz=selObj.t.pz, glL=2.2;
    var gLines=[px,py,pz, px+glL,py,pz, px,py,pz, px,py+glL,pz, px,py,pz, px,py,pz+glL];
    var gCols=[1,0.25,0.25,1, 1,0.25,0.25,1, 0.25,0.95,0.45,1, 0.25,0.95,0.45,1, 0.3,0.6,1,1, 0.3,0.6,1,1];
    drawDynamicLines(vp, gLines, gCols, false);
  }

  drawAxisGizmo();
}

// ==================== BOOT ====================
loadPreset(curPreset, towerFloorTarget);
renderGizmoBar();
requestAnimationFrame(renderLoop);

window.ultronLoadPreset = loadPreset;
window.ultronExportObj = exportSceneObj;
</script>
</body>
</html>
        """.trimIndent()
    }
}
