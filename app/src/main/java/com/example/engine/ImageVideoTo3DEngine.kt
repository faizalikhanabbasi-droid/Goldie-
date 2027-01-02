package com.example.engine

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.media.MediaMetadataRetriever
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.BufferedWriter
import java.io.File
import java.io.FileWriter
import java.util.Locale
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

/**
 * Result of reconstructing a 2D photo or video into a 3D depth+color representation.
 */
data class MediaTo3DSource(
    val title: String,
    val isVideo: Boolean,
    val colorBitmap: Bitmap,
    val depthBitmap: Bitmap,
    val framesSampled: Int
)

/**
 * U.L.T.R.O.N. Photo & Video -> 3D Reconstruction Engine.
 * - Zero-permission compatible (reads URIs from Android Photo Picker).
 * - For videos, extracts multiple evenly spaced keyframes via MediaMetadataRetriever
 *   and fuses their luminance/edge detail for cleaner depth recovery.
 * - Interactive WebView preview uses a responsive vertex-colored HTML5 Canvas 3D mesh.
 * - .OBJ export streams directly to disk via BufferedWriter so users can export ultra-high /
 *   virtually unlimited polygon counts (256x256, 512x512, 1024x1024+) without OOMing heap.
 */
object ImageVideoTo3DEngine {

    suspend fun loadPhotoSource(
        context: Context,
        uri: Uri,
        maxDim: Int = 512
    ): MediaTo3DSource? = withContext(Dispatchers.IO) {
        try {
            val bitmap = decodeScaledBitmap(context, uri, maxDim) ?: return@withContext null
            MediaTo3DSource(
                title = "Photo 3D Mesh",
                isVideo = false,
                colorBitmap = bitmap,
                depthBitmap = bitmap,
                framesSampled = 1
            )
        } catch (_: Throwable) {
            null
        }
    }

    suspend fun loadVideoSource(
        context: Context,
        uri: Uri,
        maxDim: Int = 384
    ): MediaTo3DSource? = withContext(Dispatchers.IO) {
        val retriever = MediaMetadataRetriever()
        try {
            retriever.setDataSource(context, uri)
            val durationMs = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                ?.toLongOrNull()?.coerceAtLeast(1000L) ?: 3000L

            val sampleFractions = listOf(0.18, 0.50, 0.82)
            val frames = mutableListOf<Bitmap>()
            for (frac in sampleFractions) {
                val timeUs = (durationMs * frac * 1000.0).toLong()
                val raw = retriever.getFrameAtTime(timeUs, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
                    ?: retriever.getFrameAtTime(timeUs)
                if (raw != null) {
                    val scaled = scaleBitmapDown(raw, maxDim)
                    if (scaled !== raw) raw.recycle()
                    frames.add(scaled)
                }
            }
            if (frames.isEmpty()) {
                val first = retriever.frameAtTime ?: return@withContext null
                val scaled = scaleBitmapDown(first, maxDim)
                if (scaled !== first) first.recycle()
                frames.add(scaled)
            }

            val midFrame = frames[frames.size / 2]
            val fusedDepth = if (frames.size >= 2) {
                fuseFramesForDepth(frames, midFrame.width, midFrame.height)
            } else {
                midFrame
            }

            // Recycle unused extra frames while keeping midFrame and fusedDepth
            frames.forEach { f ->
                if (f !== midFrame && f !== fusedDepth && !f.isRecycled) f.recycle()
            }

            MediaTo3DSource(
                title = "Video 3D Mesh (${frames.size} frames)",
                isVideo = true,
                colorBitmap = midFrame,
                depthBitmap = fusedDepth,
                framesSampled = frames.size
            )
        } catch (_: Throwable) {
            null
        } finally {
            try {
                retriever.release()
            } catch (_: Throwable) {
            }
        }
    }

    private fun decodeScaledBitmap(context: Context, uri: Uri, maxDim: Int): Bitmap? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        context.contentResolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream, null, bounds)
        }
        val w = bounds.outWidth
        val h = bounds.outHeight
        if (w <= 0 || h <= 0) return null

        var sample = 1
        while ((w / sample) > maxDim * 2 || (h / sample) > maxDim * 2) {
            sample *= 2
        }
        val opts = BitmapFactory.Options().apply {
            inSampleSize = sample
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        val decoded = context.contentResolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream, null, opts)
        } ?: return null

        val scaled = scaleBitmapDown(decoded, maxDim)
        if (scaled !== decoded) decoded.recycle()
        return scaled
    }

    private fun scaleBitmapDown(src: Bitmap, maxDim: Int): Bitmap {
        val maxSide = max(src.width, src.height)
        if (maxSide <= maxDim) return src
        val ratio = maxDim.toFloat() / maxSide.toFloat()
        val nw = max(8, (src.width * ratio).toInt())
        val nh = max(8, (src.height * ratio).toInt())
        return Bitmap.createScaledBitmap(src, nw, nh, true)
    }

    private fun fuseFramesForDepth(frames: List<Bitmap>, targetW: Int, targetH: Int): Bitmap {
        val normalized = frames.map {
            if (it.width == targetW && it.height == targetH) it
            else Bitmap.createScaledBitmap(it, targetW, targetH, true)
        }
        val out = Bitmap.createBitmap(targetW, targetH, Bitmap.Config.ARGB_8888)
        val count = normalized.size
        val rowPixels = Array(count) { IntArray(targetW) }
        val outRow = IntArray(targetW)
        val baseRow = IntArray(targetW)
        val mid = normalized[count / 2]

        for (y in 0 until targetH) {
            mid.getPixels(baseRow, 0, targetW, 0, y, targetW, 1)
            for (i in 0 until count) {
                normalized[i].getPixels(rowPixels[i], 0, targetW, 0, y, targetW, 1)
            }
            for (x in 0 until targetW) {
                var lumSum = 0f
                var lumVar = 0f
                val lums = FloatArray(count)
                for (i in 0 until count) {
                    val p = rowPixels[i][x]
                    val l = (0.299f * Color.red(p) + 0.587f * Color.green(p) + 0.114f * Color.blue(p))
                    lums[i] = l
                    lumSum += l
                }
                val mean = lumSum / count
                for (i in 0 until count) {
                    val d = lums[i] - mean
                    lumVar += d * d
                }
                // Regions that stay consistent or show parallax boost foreground depth slightly
                val parallaxHint = min(40f, sqrt(lumVar / count) * 0.65f)
                val fused = min(255, max(0, (mean * 0.85f + parallaxHint).toInt()))
                outRow[x] = Color.rgb(fused, fused, fused)
            }
            out.setPixels(outRow, 0, targetW, 0, y, targetW, 1)
        }
        normalized.forEachIndexed { idx, bmp ->
            if (bmp !== frames[idx] && !bmp.isRecycled) bmp.recycle()
        }
        return out
    }

    /**
     * Generates a depth array in [0, 1] combining luminance, edge sharpness, and optional
     * gentle radial dome weighting so foreground subjects pop naturally in 3D.
     */
    private fun computeDepthField(
        depthBmp: Bitmap,
        cols: Int,
        rows: Int,
        volumetric360: Boolean,
        smoothPasses: Int
    ): FloatArray {
        val sample = Bitmap.createScaledBitmap(depthBmp, cols, rows, true)
        val pixels = IntArray(cols * rows)
        sample.getPixels(pixels, 0, cols, 0, 0, cols, rows)
        if (sample !== depthBmp) sample.recycle()

        val lum = FloatArray(cols * rows)
        for (i in pixels.indices) {
            val c = pixels[i]
            lum[i] = (0.299f * Color.red(c) + 0.587f * Color.green(c) + 0.114f * Color.blue(c)) / 255f
        }

        // Edge boost (Sobel magnitude) so silhouettes and details stand out cleanly
        val depth = FloatArray(cols * rows)
        for (y in 0 until rows) {
            val ny = (y.toFloat() / max(1, rows - 1)) * 2f - 1f
            for (x in 0 until cols) {
                val nx = (x.toFloat() / max(1, cols - 1)) * 2f - 1f
                val xm = max(0, x - 1)
                val xp = min(cols - 1, x + 1)
                val ym = max(0, y - 1)
                val yp = min(rows - 1, y + 1)
                val gx = abs(lum[y * cols + xp] - lum[y * cols + xm])
                val gy = abs(lum[yp * cols + x] - lum[ym * cols + x])
                val edge = min(1f, (gx + gy) * 1.4f)
                val radial = sqrt(nx * nx + ny * ny)
                val dome = max(0f, 1f - radial * radial * 0.72f)
                val idx = y * cols + x
                depth[idx] = if (volumetric360) {
                    (lum[idx] * 0.55f + edge * 0.18f + dome * 0.35f).coerceIn(0f, 1f)
                } else {
                    (lum[idx] * 0.74f + edge * 0.26f).coerceIn(0f, 1f)
                }
            }
        }

        // Light box-blur smoothing passes to eliminate jagged noise spikes
        var current = depth
        repeat(smoothPasses.coerceIn(0, 4)) {
            val next = FloatArray(cols * rows)
            for (y in 0 until rows) {
                for (x in 0 until cols) {
                    var sum = 0f
                    var cnt = 0
                    for (dy in -1..1) {
                        val yy = y + dy
                        if (yy < 0 || yy >= rows) continue
                        for (dx in -1..1) {
                            val xx = x + dx
                            if (xx < 0 || xx >= cols) continue
                            sum += current[yy * cols + xx]
                            cnt++
                        }
                    }
                    next[y * cols + x] = sum / max(1, cnt)
                }
            }
            current = next
        }
        return current
    }

    /**
     * Streams a real Wavefront .OBJ mesh with vertex RGB colors (`v x y z r g b`)
     * straight to cacheDir/models/ using BufferedWriter.
     * Supports arbitrary high resolution (e.g., 256x256, 512x512, 768x768+).
     */
    suspend fun exportStreamingObjToFile(
        context: Context,
        source: MediaTo3DSource,
        modelName: String,
        gridSize: Int,
        volumetric360: Boolean,
        depthScale: Float = 0.78f,
        smoothPasses: Int = 1
    ): File = withContext(Dispatchers.IO) {
        val aspect = source.colorBitmap.width.toFloat() / max(1, source.colorBitmap.height).toFloat()
        val safeMax = gridSize.coerceAtLeast(16)
        val cols: Int
        val rows: Int
        if (aspect >= 1f) {
            cols = safeMax
            rows = max(12, (safeMax / aspect).toInt())
        } else {
            rows = safeMax
            cols = max(12, (safeMax * aspect).toInt())
        }

        val depth = computeDepthField(source.depthBitmap, cols, rows, volumetric360, smoothPasses)
        val colorSample = Bitmap.createScaledBitmap(source.colorBitmap, cols, rows, true)
        val pixels = IntArray(cols * rows)
        colorSample.getPixels(pixels, 0, cols, 0, 0, cols, rows)
        if (colorSample !== source.colorBitmap) colorSample.recycle()

        val widthWorld = if (aspect >= 1f) 3.0f else 3.0f * aspect
        val heightWorld = if (aspect >= 1f) 3.0f / aspect else 3.0f

        val modelsDir = File(context.cacheDir, "models").apply { mkdirs() }
        val cleanName = modelName.replace(Regex("[^a-zA-Z0-9_-]"), "_").take(40).ifBlank { "ultron_3d" }
        val outFile = File(modelsDir, "${cleanName}_${cols}x${rows}_${System.currentTimeMillis()}.obj")

        BufferedWriter(FileWriter(outFile), 64 * 1024).use { w ->
            w.write("# Generated by Goldy U.L.T.R.O.N. Photo/Video -> 3D Engine\n")
            w.write("# Source: ${if (source.isVideo) "Video (${source.framesSampled} frames)" else "Image"}\n")
            w.write("# Grid: ${cols}x${rows} | Mode: ${if (volumetric360) "360 Volumetric Shell" else "Relief Depth Mesh"}\n")
            w.write("o $cleanName\n")

            // Front surface vertices (1..cols*rows)
            for (y in 0 until rows) {
                val py = (0.5f - y.toFloat() / max(1, rows - 1)) * heightWorld
                for (x in 0 until cols) {
                    val px = (x.toFloat() / max(1, cols - 1) - 0.5f) * widthWorld
                    val idx = y * cols + x
                    val pz = (depth[idx] - 0.35f) * depthScale
                    val c = pixels[idx]
                    w.write(
                        String.format(
                            Locale.US,
                            "v %.4f %.4f %.4f %.3f %.3f %.3f\n",
                            px, py, pz,
                            Color.red(c) / 255f,
                            Color.green(c) / 255f,
                            Color.blue(c) / 255f
                        )
                    )
                }
            }

            // Front surface faces
            for (y in 0 until rows - 1) {
                for (x in 0 until cols - 1) {
                    val a = y * cols + x + 1
                    val b = a + 1
                    val c = (y + 1) * cols + x + 2
                    val d = c - 1
                    w.write("f $a $d $c\n")
                    w.write("f $a $c $b\n")
                }
            }

            if (volumetric360) {
                val offset = cols * rows
                for (y in 0 until rows) {
                    val py = (0.5f - y.toFloat() / max(1, rows - 1)) * heightWorld
                    for (x in 0 until cols) {
                        val px = (x.toFloat() / max(1, cols - 1) - 0.5f) * widthWorld
                        val idx = y * cols + x
                        val pz = -(depth[idx] * 0.58f + 0.08f) * depthScale
                        val c = pixels[idx]
                        w.write(
                            String.format(
                                Locale.US,
                                "v %.4f %.4f %.4f %.3f %.3f %.3f\n",
                                px, py, pz,
                                (Color.red(c) / 255f) * 0.85f,
                                (Color.green(c) / 255f) * 0.85f,
                                (Color.blue(c) / 255f) * 0.85f
                            )
                        )
                    }
                }
                // Back faces (reversed winding)
                for (y in 0 until rows - 1) {
                    for (x in 0 until cols - 1) {
                        val a = offset + y * cols + x + 1
                        val b = a + 1
                        val c = offset + (y + 1) * cols + x + 2
                        val d = c - 1
                        w.write("f $a $b $c\n")
                        w.write("f $a $c $d\n")
                    }
                }
                // Stitch perimeter edges so the shell is closed/watertight
                for (x in 0 until cols - 1) {
                    val f1 = x + 1
                    val f2 = x + 2
                    val b1 = offset + f1
                    val b2 = offset + f2
                    w.write("f $f1 $f2 $b2 $b1\n")

                    val rf1 = (rows - 1) * cols + x + 1
                    val rf2 = rf1 + 1
                    val rb1 = offset + rf1
                    val rb2 = offset + rf2
                    w.write("f $rf1 $rb1 $rb2 $rf2\n")
                }
                for (y in 0 until rows - 1) {
                    val lf1 = y * cols + 1
                    val lf2 = (y + 1) * cols + 1
                    val lb1 = offset + lf1
                    val lb2 = offset + lf2
                    w.write("f $lf1 $lb1 $lb2 $lf2\n")

                    val ef1 = y * cols + cols
                    val ef2 = (y + 1) * cols + cols
                    val eb1 = offset + ef1
                    val eb2 = offset + ef2
                    w.write("f $ef1 $ef2 $eb2 $eb1\n")
                }
            }
        }
        outFile
    }

    /**
     * Generates an interactive offline HTML5 Canvas 3D viewer for the reconstructed photo/video mesh.
     */
    fun buildInteractiveViewerHtml(
        source: MediaTo3DSource,
        previewGrid: Int = 46,
        volumetric360: Boolean = true,
        smoothPasses: Int = 1,
        depthScale: Float = 0.85f
    ): String {
        val aspect = source.colorBitmap.width.toFloat() / max(1, source.colorBitmap.height).toFloat()
        val safeGrid = previewGrid.coerceIn(18, 72)
        val cols: Int
        val rows: Int
        if (aspect >= 1f) {
            cols = safeGrid
            rows = max(14, (safeGrid / aspect).toInt())
        } else {
            rows = safeGrid
            cols = max(14, (safeGrid * aspect).toInt())
        }

        val depth = computeDepthField(source.depthBitmap, cols, rows, volumetric360, smoothPasses)
        val colorSample = Bitmap.createScaledBitmap(source.colorBitmap, cols, rows, true)
        val pixels = IntArray(cols * rows)
        colorSample.getPixels(pixels, 0, cols, 0, 0, cols, rows)
        if (colorSample !== source.colorBitmap) colorSample.recycle()

        val sbDepth = StringBuilder(cols * rows * 4)
        val sbColor = StringBuilder(cols * rows * 8)
        for (i in pixels.indices) {
            if (i > 0) {
                sbDepth.append(',')
                sbColor.append(',')
            }
            sbDepth.append((depth[i] * 255f).toInt().coerceIn(0, 255))
            val c = pixels[i]
            sbColor.append(String.format(Locale.US, "\"#%02x%02x%02x\"", Color.red(c), Color.green(c), Color.blue(c)))
        }

        val safeTitle = source.title
            .replace("&", "&amp;")
            .replace("<", "&lt;")
            .replace(">", "&gt;")
            .replace("\"", "&quot;")
        val trisCount = (cols - 1) * (rows - 1) * 2 * (if (volumetric360) 2 else 1)
        val vertsCount = cols * rows * (if (volumetric360) 2 else 1)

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
    background: #06060b; color: #f4f4f8;
    font-family: -apple-system, BlinkMacSystemFont, "Segoe UI", Roboto, sans-serif;
    touch-action: none; user-select: none;
  }
  canvas {
    position: fixed; inset: 0; width: 100%; height: 100%; display: block;
    background: radial-gradient(circle at 50% 42%, #1d1a33 0%, #090912 58%, #020205 100%);
  }
  .hud-top {
    position: fixed; top: 10px; left: 12px; right: 12px;
    display: flex; align-items: center; justify-content: space-between;
    pointer-events: none; gap: 8px;
  }
  .badge {
    background: rgba(16,14,26,0.84); border: 1px solid rgba(167,139,250,0.45);
    padding: 6px 12px; border-radius: 999px; font-size: 11px;
    backdrop-filter: blur(8px); white-space: nowrap; overflow: hidden; text-overflow: ellipsis;
  }
  .hud-bottom {
    position: fixed; bottom: 10px; left: 10px; right: 10px;
    background: rgba(12,12,20,0.88); border: 1px solid rgba(255,255,255,0.16);
    border-radius: 16px; padding: 8px 10px; backdrop-filter: blur(10px);
    display: flex; flex-direction: column; gap: 6px;
  }
  .row { display: flex; gap: 6px; overflow-x: auto; align-items: center; scrollbar-width: none; }
  .row::-webkit-scrollbar { display: none; }
  button {
    border: 1px solid rgba(255,255,255,0.2); background: #191827; color: #f4f4f8;
    padding: 6px 11px; border-radius: 999px; font-size: 11px; font-weight: 600;
    white-space: nowrap; flex-shrink: 0;
  }
  button.active { background: #a78bfa; color: #0b0714; border-color: #a78bfa; }
  .lbl { font-size: 10px; color: #b4b4c4; white-space: nowrap; }
  input[type=range] { width: 92px; accent-color: #a78bfa; }
</style>
</head>
<body>
<canvas id="c"></canvas>
<div class="hud-top">
  <div class="badge"><strong>ULTRON • $safeTitle</strong></div>
  <div class="badge" id="polyBadge">$trisCount tris • $vertsCount verts</div>
</div>
<div class="hud-bottom">
  <div class="row">
    <button id="btnAuto" class="active">Auto-Orbit</button>
    <button id="btnWire">Wireframe</button>
    <button id="btnShell" class="${if (volumetric360) "active" else ""}">${if (volumetric360) "360° Shell" else "Relief"}</button>
    <button id="btnZoomIn">+</button>
    <button id="btnZoomOut">−</button>
    <button id="btnReset">Reset</button>
    <button id="btnObj">Share .OBJ</button>
  </div>
  <div class="row">
    <span class="lbl">Depth</span>
    <input id="depthSlider" type="range" min="0.2" max="1.9" step="0.05" value="$depthScale">
    <span class="lbl" id="depthVal">${String.format(Locale.US, "%.2f", depthScale)}x</span>
    <span class="lbl">• Drag to rotate • Pinch to zoom</span>
  </div>
</div>
<script>
(() => {
  const COLS = $cols, ROWS = $rows;
  const ASPECT = ${String.format(Locale.US, "%.4f", aspect)};
  const DEPTH = [${sbDepth}];
  const COLORS = [${sbColor}];
  let isShell = $volumetric360;
  let depthScale = $depthScale;
  let autoRotate = true, wireframe = false;
  let rotX = 0.22, rotY = -0.38, zoom = 1.0;

  const canvas = document.getElementById('c');
  const ctx = canvas.getContext('2d');
  const polyBadge = document.getElementById('polyBadge');
  let W = 0, H = 0, DPR = Math.min(window.devicePixelRatio || 1, 2);
  function resize() {
    W = window.innerWidth; H = window.innerHeight;
    canvas.width = Math.floor(W * DPR); canvas.height = Math.floor(H * DPR);
    ctx.setTransform(DPR, 0, 0, DPR, 0, 0);
  }
  window.addEventListener('resize', resize);
  resize();

  const wWorld = ASPECT >= 1 ? 3.0 : 3.0 * ASPECT;
  const hWorld = ASPECT >= 1 ? 3.0 / ASPECT : 3.0;

  let mesh = { v: [], f: [] };
  function hexToRgb(hex) {
    const n = parseInt(hex.slice(1), 16);
    return [(n >> 16) & 255, (n >> 8) & 255, n & 255];
  }
  const RGB = COLORS.map(hexToRgb);

  function rebuildMesh() {
    const v = [], f = [];
    for (let y = 0; y < ROWS; y++) {
      const py = (0.5 - y / Math.max(1, ROWS - 1)) * hWorld;
      for (let x = 0; x < COLS; x++) {
        const px = (x / Math.max(1, COLS - 1) - 0.5) * wWorld;
        const i = y * COLS + x;
        const pz = (DEPTH[i] / 255 - 0.35) * depthScale;
        v.push([px, py, pz]);
      }
    }
    for (let y = 0; y < ROWS - 1; y++) {
      for (let x = 0; x < COLS - 1; x++) {
        const a = y * COLS + x, b = a + 1, c = (y + 1) * COLS + x + 1, d = c - 1;
        f.push({ idx: [a, d, c, b], rgb: RGB[a] });
      }
    }
    if (isShell) {
      const off = COLS * ROWS;
      for (let y = 0; y < ROWS; y++) {
        const py = (0.5 - y / Math.max(1, ROWS - 1)) * hWorld;
        for (let x = 0; x < COLS; x++) {
          const px = (x / Math.max(1, COLS - 1) - 0.5) * wWorld;
          const i = y * COLS + x;
          const pz = -(DEPTH[i] / 255 * 0.58 + 0.08) * depthScale;
          v.push([px, py, pz]);
        }
      }
      for (let y = 0; y < ROWS - 1; y++) {
        for (let x = 0; x < COLS - 1; x++) {
          const a = off + y * COLS + x, b = a + 1, c = off + (y + 1) * COLS + x + 1, d = c - 1;
          const rc = RGB[y * COLS + x];
          f.push({ idx: [a, b, c, d], rgb: [rc[0]*0.82, rc[1]*0.82, rc[2]*0.82] });
        }
      }
    }
    mesh = { v, f };
    const tris = f.length * 2;
    polyBadge.textContent = tris.toLocaleString() + ' tris • ' + v.length.toLocaleString() + ' verts';
  }
  rebuildMesh();

  document.getElementById('btnAuto').onclick = e => { autoRotate = !autoRotate; e.target.classList.toggle('active', autoRotate); };
  document.getElementById('btnWire').onclick = e => { wireframe = !wireframe; e.target.classList.toggle('active', wireframe); };
  document.getElementById('btnShell').onclick = e => {
    isShell = !isShell;
    e.target.textContent = isShell ? '360° Shell' : 'Relief';
    e.target.classList.toggle('active', isShell);
    rebuildMesh();
  };
  document.getElementById('btnZoomIn').onclick = () => { zoom = Math.min(3.2, zoom + 0.2); };
  document.getElementById('btnZoomOut').onclick = () => { zoom = Math.max(0.4, zoom - 0.2); };
  document.getElementById('btnReset').onclick = () => { rotX = 0.22; rotY = -0.38; zoom = 1.0; };
  document.getElementById('depthSlider').oninput = e => {
    depthScale = parseFloat(e.target.value);
    document.getElementById('depthVal').textContent = depthScale.toFixed(2) + 'x';
    rebuildMesh();
  };
  document.getElementById('btnObj').onclick = () => {
    let out = '# Generated by Goldy ULTRON Photo/Video to 3D\\no ultron_media_3d\\n';
    for (let i = 0; i < mesh.v.length; i++) {
      const p = mesh.v[i];
      const c = RGB[i % RGB.length];
      out += 'v ' + p[0].toFixed(4) + ' ' + p[1].toFixed(4) + ' ' + p[2].toFixed(4) + ' ' + (c[0]/255).toFixed(3) + ' ' + (c[1]/255).toFixed(3) + ' ' + (c[2]/255).toFixed(3) + '\\n';
    }
    for (const face of mesh.f) out += 'f ' + face.idx.map(k => k + 1).join(' ') + '\\n';
    if (window.GoldyBridge && GoldyBridge.onExportObj) {
      GoldyBridge.onExportObj('ultron_media_3d', out);
    }
  };

  let dragging = false, lx = 0, ly = 0, lastPinch = 0;
  canvas.addEventListener('pointerdown', e => {
    dragging = true; lx = e.clientX; ly = e.clientY;
    autoRotate = false; document.getElementById('btnAuto').classList.remove('active');
    canvas.setPointerCapture(e.pointerId);
  });
  canvas.addEventListener('pointermove', e => {
    if (!dragging) return;
    rotY += (e.clientX - lx) * 0.011;
    rotX = Math.max(-1.45, Math.min(1.45, rotX + (e.clientY - ly) * 0.011));
    lx = e.clientX; ly = e.clientY;
  });
  canvas.addEventListener('pointerup', () => dragging = false);
  canvas.addEventListener('pointercancel', () => dragging = false);
  canvas.addEventListener('touchmove', e => {
    if (e.touches.length === 2) {
      const d = Math.hypot(e.touches[0].clientX - e.touches[1].clientX, e.touches[0].clientY - e.touches[1].clientY);
      if (lastPinch > 0) zoom = Math.max(0.4, Math.min(3.2, zoom * (d / lastPinch)));
      lastPinch = d;
    }
  }, { passive: true });
  canvas.addEventListener('touchend', () => lastPinch = 0, { passive: true });

  const L = [0.48, 0.65, 0.6];
  const Ll = Math.hypot(L[0], L[1], L[2]); L[0]/=Ll; L[1]/=Ll; L[2]/=Ll;

  function render() {
    ctx.clearRect(0, 0, W, H);
    if (autoRotate) rotY += 0.008;
    const cx = Math.cos(rotX), sx = Math.sin(rotX);
    const cy = Math.cos(rotY), sy = Math.sin(rotY);
    const fov = Math.min(W, H) * 0.96 * zoom;
    const dist = 5.0;

    const tv = mesh.v.map(p => {
      const x1 = p[0]*cy + p[2]*sy;
      const z1 = -p[0]*sy + p[2]*cy;
      const y2 = p[1]*cx - z1*sx;
      const z2 = p[1]*sx + z1*cx;
      return [x1, y2, z2];
    });
    const proj = tv.map(p => {
      const s = fov / (dist + p[2]);
      return [W/2 + p[0]*s, H/2 - 18 - p[1]*s, p[2]];
    });

    const faces = [];
    for (const face of mesh.f) {
      const i0 = face.idx[0], i1 = face.idx[1], i2 = face.idx[2], i3 = face.idx[3];
      const p0 = tv[i0], p1 = tv[i1], p2 = tv[i2];
      const ux = p1[0]-p0[0], uy = p1[1]-p0[1], uz = p1[2]-p0[2];
      const vx = p2[0]-p0[0], vy = p2[1]-p0[1], vz = p2[2]-p0[2];
      const nx = uy*vz - uz*vy, ny = uz*vx - ux*vz, nz = ux*vy - uy*vx;
      const nl = Math.hypot(nx, ny, nz) || 1;
      const diff = Math.abs((nx*L[0] + ny*L[1] + nz*L[2]) / nl);
      const shade = 0.42 + diff * 0.58;
      const z = (tv[i0][2] + tv[i1][2] + tv[i2][2] + tv[i3][2]) * 0.25;
      faces.push({ pts: [proj[i0], proj[i1], proj[i2], proj[i3]], z, shade, rgb: face.rgb });
    }
    faces.sort((a, b) => b.z - a.z);

    for (const f of faces) {
      ctx.beginPath();
      ctx.moveTo(f.pts[0][0], f.pts[0][1]);
      ctx.lineTo(f.pts[1][0], f.pts[1][1]);
      ctx.lineTo(f.pts[2][0], f.pts[2][1]);
      ctx.lineTo(f.pts[3][0], f.pts[3][1]);
      ctx.closePath();
      if (wireframe) {
        ctx.strokeStyle = 'rgba(' + Math.round(f.rgb[0]) + ',' + Math.round(f.rgb[1]) + ',' + Math.round(f.rgb[2]) + ',0.85)';
        ctx.lineWidth = 0.8;
        ctx.stroke();
      } else {
        const r = Math.min(255, Math.round(f.rgb[0] * f.shade));
        const g = Math.min(255, Math.round(f.rgb[1] * f.shade));
        const b = Math.min(255, Math.round(f.rgb[2] * f.shade));
        const col = 'rgb(' + r + ',' + g + ',' + b + ')';
        ctx.fillStyle = col;
        ctx.fill();
        ctx.strokeStyle = col;
        ctx.lineWidth = 0.45;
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
