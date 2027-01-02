package com.example.engine

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.Stroke
import com.example.ui.screens.Face3D
import com.example.ui.screens.Model3DMesh
import com.example.ui.screens.Vec3
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

enum class BlenderMode(val label: String) {
    OBJECT("Object"),
    EDIT("Edit"),
    SCULPT("Sculpt")
}

enum class BlenderTool(val label: String, val shortcut: String) {
    SELECT("Select", "Q"),
    CURSOR("3D Cursor", "C"),
    MOVE("Move", "G"),
    ROTATE("Rotate", "R"),
    SCALE("Scale", "S"),
    EXTRUDE("Extrude", "E"),
    BEVEL("Bevel", "B")
}

enum class BlenderShadingMode(val label: String) {
    WIREFRAME("Wire"),
    SOLID("Solid"),
    MATERIAL("Rendered"),
    XRAY("X-Ray")
}

enum class BlenderPanelTab(val label: String) {
    PRESETS("Models"),
    OUTLINER("Outliner"),
    TRANSFORM("Transform"),
    MODIFIERS("Modifiers"),
    ADD_MESH("+ Add")
}

enum class ArrayAxis(val label: String) {
    Z_UP("Up (Floors)"),
    X_RIGHT("Side (Row)"),
    Z_DEPTH("Depth")
}

data class BlenderTransform(
    val posX: Float = 0f,
    val posY: Float = 0f,
    val posZ: Float = 0f,
    val rotX: Float = 0f,
    val rotY: Float = 0f,
    val rotZ: Float = 0f,
    val scaleX: Float = 1f,
    val scaleY: Float = 1f,
    val scaleZ: Float = 1f
)

data class BlenderModifierState(
    val subdivLevel: Int = 1,
    val smoothShading: Boolean = true,
    val bevelEnabled: Boolean = true,
    val bevelAmount: Float = 0.06f,
    val mirrorX: Boolean = false,
    val arrayCount: Int = 1,
    val arrayOffset: Float = 68f,
    val arrayAxis: ArrayAxis = ArrayAxis.Z_UP,
    val extrudeInset: Float = 0f
)

data class BlenderSceneObject(
    val id: String,
    val name: String,
    val roleTag: String,
    val vertices: List<Vec3>,
    val faces: List<Face3D>,
    val baseColor: Color,
    val visible: Boolean = true,
    val transform: BlenderTransform = BlenderTransform()
)

object UltronBlenderEngine {

    /**
     * Evaluates an individual BlenderSceneObject's Transform + Modifiers stack
     * cleanly into world-space vertices & faces.
     */
    fun evaluateObjectGeometry(
        obj: BlenderSceneObject,
        modifiers: BlenderModifierState,
        isSelected: Boolean
    ): Pair<List<Vec3>, List<Face3D>> {
        if (!obj.visible || obj.vertices.isEmpty() || obj.faces.isEmpty()) {
            return emptyList<Vec3>() to emptyList()
        }

        // 1. Local transform (Scale -> Rotate -> Translate)
        val t = obj.transform
        val rx = Math.toRadians(t.rotX.toDouble())
        val ry = Math.toRadians(t.rotY.toDouble())
        val rz = Math.toRadians(t.rotZ.toDouble())
        val cosX = cos(rx).toFloat(); val sinX = sin(rx).toFloat()
        val cosY = cos(ry).toFloat(); val sinY = sin(ry).toFloat()
        val cosZ = cos(rz).toFloat(); val sinZ = sin(rz).toFloat()

        var verts = obj.vertices.map { p ->
            val sx = p.x * t.scaleX
            val sy = p.y * t.scaleY
            val sz = p.z * t.scaleZ
            // Rot X
            val y1 = sy * cosX - sz * sinX
            val z1 = sy * sinX + sz * cosX
            // Rot Y
            val x2 = sx * cosY + z1 * sinY
            val z2 = -sx * sinY + z1 * cosY
            // Rot Z
            val x3 = x2 * cosZ - y1 * sinZ
            val y3 = x2 * sinZ + y1 * cosZ
            Vec3(x3 + t.posX, y3 + t.posY, z2 + t.posZ)
        }.toMutableList()
        var faces = obj.faces.toMutableList()

        // 2. Sculpt / Extrude displacement (applies gently along vertex normals on selected or all)
        if (isSelected && abs(modifiers.extrudeInset) > 0.01f) {
            val vNormals = computeVertexNormals(verts, faces)
            val push = modifiers.extrudeInset
            for (i in verts.indices) {
                verts[i] = verts[i] + vNormals[i] * push
            }
        }

        // 3. Bevel / Soft-Edge relaxation modifier
        if (modifiers.bevelEnabled && modifiers.bevelAmount > 0.005f) {
            val relaxed = smoothVerticesOnce(verts, faces, weight = (modifiers.bevelAmount * 1.4f).coerceIn(0.02f, 0.25f))
            verts = relaxed.toMutableList()
        }

        // 4. Mirror X modifier (for architectural / vehicle symmetry)
        if (modifiers.mirrorX) {
            val baseCount = verts.size
            val mirroredVerts = verts.map { Vec3(-it.x, it.y, it.z) }
            verts.addAll(mirroredVerts)
            val mirroredFaces = faces.map { face ->
                Face3D(
                    a = baseCount + face.a,
                    b = baseCount + face.c,
                    c = baseCount + face.b,
                    colorOverride = face.colorOverride
                )
            }
            faces.addAll(mirroredFaces)
        }

        // 5. Array modifier (Floors stack, pillar row, or depth repeat)
        val count = modifiers.arrayCount.coerceIn(1, 10)
        if (count > 1 && (obj.roleTag.contains("Floor", true) || obj.roleTag.contains("Array", true) || isSelected)) {
            val stepVec = when (modifiers.arrayAxis) {
                ArrayAxis.Z_UP -> Vec3(0f, modifiers.arrayOffset, 0f)
                ArrayAxis.X_RIGHT -> Vec3(modifiers.arrayOffset, 0f, 0f)
                ArrayAxis.Z_DEPTH -> Vec3(0f, 0f, modifiers.arrayOffset)
            }
            val protoVerts = verts.toList()
            val protoFaces = faces.toList()
            for (copyIdx in 1 until count) {
                val offset = stepVec * copyIdx.toFloat()
                val vStart = verts.size
                protoVerts.forEach { verts.add(it + offset) }
                protoFaces.forEach { pf ->
                    faces.add(Face3D(vStart + pf.a, vStart + pf.b, vStart + pf.c, pf.colorOverride))
                }
            }
        }

        // 6. Subdivision Surface modifier (Catmull-Clark style midpoint edge split + smoothing)
        val safeSubdiv = modifiers.subdivLevel.coerceIn(0, 2)
        repeat(safeSubdiv) {
            if (faces.size < 4500) {
                val (subV, subF) = subdivideTrianglesSmooth(verts, faces, smoothWeight = 0.14f)
                verts = subV.toMutableList()
                faces = subF.toMutableList()
            }
        }

        return verts to faces
    }

    /**
     * Combines all visible scene objects into a renderable / exportable Model3DMesh.
     */
    fun compileSceneToMesh(
        title: String,
        subtitle: String,
        objects: List<BlenderSceneObject>,
        selectedObjectId: String?,
        modifiers: BlenderModifierState
    ): Model3DMesh {
        val allVerts = mutableListOf<Vec3>()
        val allFaces = mutableListOf<Face3D>()
        for (obj in objects) {
            val (ov, of) = evaluateObjectGeometry(obj, modifiers, isSelected = obj.id == selectedObjectId)
            if (ov.isEmpty() || of.isEmpty()) continue
            val baseOffset = allVerts.size
            allVerts.addAll(ov)
            of.forEach { f ->
                allFaces.add(
                    Face3D(
                        a = baseOffset + f.a,
                        b = baseOffset + f.b,
                        c = baseOffset + f.c,
                        colorOverride = f.colorOverride ?: obj.baseColor
                    )
                )
            }
        }
        return Model3DMesh(
            id = "blender_scene",
            title = title,
            subtitle = subtitle,
            category = "Ultron Blender Workstation",
            vertices = allVerts,
            faces = allFaces,
            baseColor = objects.firstOrNull()?.baseColor ?: Color(0xFF90CAF9),
            accentColor = Color(0xFFFF9500)
        )
    }

    /**
     * Multi-object Wavefront .OBJ exporter preserving Blender `o <ObjectName>` hierarchy!
     */
    fun exportSceneToBlenderObj(
        sceneName: String,
        objects: List<BlenderSceneObject>,
        selectedObjectId: String?,
        modifiers: BlenderModifierState
    ): String {
        val sb = StringBuilder()
        sb.appendLine("# Exported from Ultron Blender Workstation (Goldy 3D)")
        sb.appendLine("# Scene: $sceneName")
        sb.appendLine("# Scale: meters (compatible with Blender 5.x, Unreal, Three.js)")
        var vertexOffset = 1
        for (obj in objects) {
            val (ov, of) = evaluateObjectGeometry(obj, modifiers, isSelected = obj.id == selectedObjectId)
            if (ov.isEmpty() || of.isEmpty()) continue
            val safeName = obj.name.replace(Regex("[^A-Za-z0-9_]+"), "_").ifBlank { "Mesh" }
            sb.appendLine("o $safeName")
            for (v in ov) {
                // Convert Y-up canvas coords to Blender Z-up meters cleanly
                sb.appendLine("v ${"%.4f".format(v.x / 50f)} ${"%.4f".format(-v.z / 50f)} ${"%.4f".format(v.y / 50f)}")
            }
            for (f in of) {
                sb.appendLine("f ${vertexOffset + f.a} ${vertexOffset + f.b} ${vertexOffset + f.c}")
            }
            vertexOffset += ov.size
        }
        return sb.toString()
    }

    private fun subdivideTrianglesSmooth(
        verts: List<Vec3>,
        faces: List<Face3D>,
        smoothWeight: Float
    ): Pair<List<Vec3>, List<Face3D>> {
        val outVerts = verts.toMutableList()
        val outFaces = ArrayList<Face3D>(faces.size * 4)
        val edgeMidMap = HashMap<Long, Int>(faces.size * 2)

        fun getMidpoint(i1: Int, i2: Int): Int {
            val lo = min(i1, i2).toLong()
            val hi = max(i1, i2).toLong()
            val key = (lo shl 32) or (hi and 0xFFFFFFFFL)
            return edgeMidMap.getOrPut(key) {
                val p1 = outVerts[i1]
                val p2 = outVerts[i2]
                outVerts.add(Vec3((p1.x + p2.x) * 0.5f, (p1.y + p2.y) * 0.5f, (p1.z + p2.z) * 0.5f))
                outVerts.size - 1
            }
        }

        for (f in faces) {
            val ab = getMidpoint(f.a, f.b)
            val bc = getMidpoint(f.b, f.c)
            val ca = getMidpoint(f.c, f.a)
            outFaces.add(Face3D(f.a, ab, ca, f.colorOverride))
            outFaces.add(Face3D(ab, f.b, bc, f.colorOverride))
            outFaces.add(Face3D(ca, bc, f.c, f.colorOverride))
            outFaces.add(Face3D(ab, bc, ca, f.colorOverride))
        }

        val smoothed = if (smoothWeight > 0f) smoothVerticesOnce(outVerts, outFaces, smoothWeight) else outVerts
        return smoothed to outFaces
    }

    private fun smoothVerticesOnce(
        verts: List<Vec3>,
        faces: List<Face3D>,
        weight: Float
    ): List<Vec3> {
        val sumX = FloatArray(verts.size)
        val sumY = FloatArray(verts.size)
        val sumZ = FloatArray(verts.size)
        val counts = IntArray(verts.size)

        fun accum(i: Int, neighbor: Vec3) {
            sumX[i] += neighbor.x
            sumY[i] += neighbor.y
            sumZ[i] += neighbor.z
            counts[i]++
        }

        for (f in faces) {
            val va = verts[f.a]; val vb = verts[f.b]; val vc = verts[f.c]
            accum(f.a, vb); accum(f.a, vc)
            accum(f.b, va); accum(f.b, vc)
            accum(f.c, va); accum(f.c, vb)
        }

        return List(verts.size) { i ->
            val c = counts[i]
            if (c == 0) verts[i]
            else {
                val avgX = sumX[i] / c
                val avgY = sumY[i] / c
                val avgZ = sumZ[i] / c
                val cur = verts[i]
                Vec3(
                    cur.x + (avgX - cur.x) * weight,
                    cur.y + (avgY - cur.y) * weight,
                    cur.z + (avgZ - cur.z) * weight
                )
            }
        }
    }

    private fun computeVertexNormals(verts: List<Vec3>, faces: List<Face3D>): List<Vec3> {
        val nx = FloatArray(verts.size)
        val ny = FloatArray(verts.size)
        val nz = FloatArray(verts.size)
        for (f in faces) {
            val a = verts[f.a]; val b = verts[f.b]; val c = verts[f.c]
            val n = (b - a).cross(c - a).normalize()
            nx[f.a] += n.x; ny[f.a] += n.y; nz[f.a] += n.z
            nx[f.b] += n.x; ny[f.b] += n.y; nz[f.b] += n.z
            nx[f.c] += n.x; ny[f.c] += n.y; nz[f.c] += n.z
        }
        return List(verts.size) { i -> Vec3(nx[i], ny[i], nz[i]).normalize() }
    }

    private data class ProjectedTriangle(
        val ax: Float, val ay: Float,
        val bx: Float, val by: Float,
        val cx: Float, val cy: Float,
        val avgZ: Float,
        val fillColor: Color,
        val edgeColor: Color,
        val highlightSelected: Boolean
    )

    /**
     * Full Blender-style 3D Viewport Renderer:
     *  - Infinite reference grid + X (Red) & Z/Y (Green) axes
     *  - Ground contact ambient shadow
     *  - Cycles-inspired PBR directional + rim + hemisphere sky/ground lighting
     *  - Active Object Orange Selection outline (#FF9500)
     *  - 3D Cursor reticle + Top-Right Interactive XYZ Axis Orientation Gizmo!
     */
    fun DrawScope.renderBlenderViewport(
        objects: List<BlenderSceneObject>,
        selectedObjectId: String?,
        modifiers: BlenderModifierState,
        rotXDeg: Float,
        rotYDeg: Float,
        zoom: Float,
        shadingMode: BlenderShadingMode,
        blenderMode: BlenderMode,
        showFloorGrid: Boolean,
        showWireframeOverlay: Boolean,
        lightAngleDeg: Float,
        cursorPos: Vec3
    ) {
        val w = size.width
        val h = size.height
        val cx = w * 0.5f
        val cy = h * 0.52f
        val fov = min(w, h) * 1.18f * zoom
        val camDist = 470f

        val radX = Math.toRadians(rotXDeg.toDouble())
        val radY = Math.toRadians(rotYDeg.toDouble())
        val cosX = cos(radX).toFloat(); val sinX = sin(radX).toFloat()
        val cosY = cos(radY).toFloat(); val sinY = sin(radY).toFloat()

        fun rotatePoint(p: Vec3): Vec3 {
            val rx1 = p.x * cosY - p.z * sinY
            val rz1 = p.x * sinY + p.z * cosY
            val ry2 = p.y * cosX - rz1 * sinX
            val rz2 = p.y * sinX + rz1 * cosX
            return Vec3(rx1, ry2, rz2)
        }

        fun projectPoint(camP: Vec3): Pair<Offset, Float>? {
            val depth = camDist + camP.z
            if (depth <= 28f) return null
            val scale = fov / depth
            return Offset(cx + camP.x * scale, cy - camP.y * scale) to depth
        }

        // 1. Blender Perspective Floor Grid & Colored World Axes
        if (showFloorGrid) {
            val gridY = -65f
            val gridRange = 280f
            val step = 35f
            var g = -gridRange
            while (g <= gridRange + 0.1f) {
                val isCenterX = abs(g) < 0.5f
                val p1 = projectPoint(rotatePoint(Vec3(-gridRange, gridY, g)))?.first
                val p2 = projectPoint(rotatePoint(Vec3(gridRange, gridY, g)))?.first
                if (p1 != null && p2 != null) {
                    drawLine(
                        color = if (isCenterX) Color(0xFFE05252).copy(alpha = 0.78f) else Color.White.copy(alpha = 0.08f),
                        start = p1,
                        end = p2,
                        strokeWidth = if (isCenterX) 2.2f else 1f
                    )
                }
                val q1 = projectPoint(rotatePoint(Vec3(g, gridY, -gridRange)))?.first
                val q2 = projectPoint(rotatePoint(Vec3(g, gridY, gridRange)))?.first
                if (q1 != null && q2 != null) {
                    drawLine(
                        color = if (isCenterX) Color(0xFF52C46D).copy(alpha = 0.78f) else Color.White.copy(alpha = 0.08f),
                        start = q1,
                        end = q2,
                        strokeWidth = if (isCenterX) 2.2f else 1f
                    )
                }
                g += step
            }
            // Subtle Blue Z-Up World Axis
            val zBottom = projectPoint(rotatePoint(Vec3(0f, gridY, 0f)))?.first
            val zTop = projectPoint(rotatePoint(Vec3(0f, gridY + 140f, 0f)))?.first
            if (zBottom != null && zTop != null) {
                drawLine(
                    color = Color(0xFF4C8DFF).copy(alpha = 0.45f),
                    start = zBottom,
                    end = zTop,
                    strokeWidth = 1.6f
                )
            }
        }

        // Studio Lighting Setup (Key + Rim + Fill)
        val lightRad = Math.toRadians(lightAngleDeg.toDouble())
        val keyLightDir = Vec3(cos(lightRad).toFloat(), 0.72f, sin(lightRad).toFloat()).normalize()
        val rimLightDir = Vec3(-keyLightDir.x, 0.45f, -keyLightDir.z).normalize()
        val viewDir = Vec3(0f, 0.1f, -1f).normalize()

        val triangles = ArrayList<ProjectedTriangle>(2400)
        val editModeVerts = if (blenderMode == BlenderMode.EDIT || blenderMode == BlenderMode.SCULPT) {
            ArrayList<Offset>(600)
        } else null

        // 2. Transform, Subdivide, Shade & Project each visible BlenderSceneObject
        for (obj in objects) {
            val isSelected = obj.id == selectedObjectId
            val (verts, faces) = evaluateObjectGeometry(obj, modifiers, isSelected = isSelected)
            if (verts.isEmpty() || faces.isEmpty()) continue

            val rotatedVerts = ArrayList<Vec3>(verts.size)
            val projectedVerts = ArrayList<Pair<Offset, Float>?>(verts.size)
            for (v in verts) {
                val r = rotatePoint(v)
                rotatedVerts.add(r)
                val proj = projectPoint(r)
                projectedVerts.add(proj)
                if (editModeVerts != null && isSelected && proj != null && editModeVerts.size < 450) {
                    editModeVerts.add(proj.first)
                }
            }

            // Optional smooth vertex normals for realistic curved shading
            val smoothNormals = if (modifiers.smoothShading) computeVertexNormals(rotatedVerts, faces) else null

            for (face in faces) {
                val pA = projectedVerts[face.a] ?: continue
                val pB = projectedVerts[face.b] ?: continue
                val pC = projectedVerts[face.c] ?: continue
                val rA = rotatedVerts[face.a]
                val rB = rotatedVerts[face.b]
                val rC = rotatedVerts[face.c]

                // Screen-space area check + backface culling (disabled in X-Ray & Wireframe)
                val cross2D = (pB.first.x - pA.first.x) * (pC.first.y - pA.first.y) -
                    (pB.first.y - pA.first.y) * (pC.first.x - pA.first.x)
                if (shadingMode != BlenderShadingMode.XRAY && shadingMode != BlenderShadingMode.WIREFRAME) {
                    // Allow double-sided rendering only for thin open panels if needed, otherwise skip backfacing or flip normal
                    if (abs(cross2D) < 0.05f) continue
                }

                val faceNormal = (rB - rA).cross(rC - rA).normalize()
                val avgNormal = if (smoothNormals != null) {
                    (smoothNormals[face.a] + smoothNormals[face.b] + smoothNormals[face.c]).normalize()
                } else {
                    faceNormal
                }
                // Flip normal toward camera if needed for thin architectural planes
                val effNormal = if (avgNormal.dot(Vec3(0f, 0f, -1f)) < 0f && shadingMode == BlenderShadingMode.XRAY) {
                    avgNormal * -1f
                } else if (cross2D < 0f && shadingMode != BlenderShadingMode.XRAY && shadingMode != BlenderShadingMode.WIREFRAME) {
                    // Two-sided lighting support for thin walls/roofs so zero walls vanish!
                    avgNormal * -1f
                } else avgNormal

                val baseCol = face.colorOverride ?: obj.baseColor
                val diffuseKey = max(0f, effNormal.dot(keyLightDir))
                val hemiSky = (effNormal.y * 0.5f + 0.5f).coerceIn(0f, 1f)
                val rim = max(0f, 1f - abs(effNormal.dot(viewDir))).pow(2.4f) * max(0f, effNormal.dot(rimLightDir))
                val halfVec = (keyLightDir + viewDir).normalize()
                val spec = max(0f, effNormal.dot(halfVec)).pow(if (shadingMode == BlenderShadingMode.MATERIAL) 28f else 12f)

                val shadeColor = when (shadingMode) {
                    BlenderShadingMode.WIREFRAME -> Color.Transparent
                    BlenderShadingMode.XRAY -> {
                        val intensity = (0.35f + diffuseKey * 0.45f + hemiSky * 0.2f).coerceIn(0.2f, 1f)
                        Color(
                            red = (baseCol.red * intensity).coerceIn(0f, 1f),
                            green = (baseCol.green * intensity).coerceIn(0f, 1f),
                            blue = (baseCol.blue * intensity).coerceIn(0f, 1f),
                            alpha = 0.28f
                        )
                    }
                    BlenderShadingMode.SOLID -> {
                        val neutral = 0.72f
                        val lum = (0.28f + diffuseKey * 0.55f + hemiSky * 0.16f + spec * 0.18f).coerceIn(0.18f, 1.0f)
                        Color(
                            red = ((baseCol.red * 0.45f + neutral * 0.55f) * lum).coerceIn(0f, 1f),
                            green = ((baseCol.green * 0.45f + neutral * 0.55f) * lum).coerceIn(0f, 1f),
                            blue = ((baseCol.blue * 0.45f + neutral * 0.55f) * lum).coerceIn(0f, 1f),
                            alpha = baseCol.alpha
                        )
                    }
                    BlenderShadingMode.MATERIAL -> {
                        val lum = (0.26f + diffuseKey * 0.64f + hemiSky * 0.18f).coerceIn(0.15f, 1.15f)
                        val r = (baseCol.red * lum + spec * 0.36f + rim * 0.22f).coerceIn(0f, 1f)
                        val g = (baseCol.green * lum + spec * 0.36f + rim * 0.20f).coerceIn(0f, 1f)
                        val b = (baseCol.blue * lum + spec * 0.40f + rim * 0.28f).coerceIn(0f, 1f)
                        Color(r, g, b, alpha = baseCol.alpha)
                    }
                }

                val edgeCol = when {
                    shadingMode == BlenderShadingMode.WIREFRAME ->
                        if (isSelected) Color(0xFFFF9500) else Color(0xFFE2E8F0).copy(alpha = 0.8f)
                    isSelected && showWireframeOverlay ->
                        Color(0xFFFF9500).copy(alpha = 0.42f)
                    showWireframeOverlay ->
                        Color.White.copy(alpha = 0.12f)
                    else -> Color.Transparent
                }

                triangles.add(
                    ProjectedTriangle(
                        ax = pA.first.x, ay = pA.first.y,
                        bx = pB.first.x, by = pB.first.y,
                        cx = pC.first.x, cy = pC.first.y,
                        avgZ = (pA.second + pB.second + pC.second) / 3f,
                        fillColor = shadeColor,
                        edgeColor = edgeCol,
                        highlightSelected = isSelected
                    )
                )
            }
        }

        // Painter's algorithm back-to-front depth sort
        triangles.sortByDescending { it.avgZ }
        val triPath = Path()
        for (tri in triangles) {
            triPath.reset()
            triPath.moveTo(tri.ax, tri.ay)
            triPath.lineTo(tri.bx, tri.by)
            triPath.lineTo(tri.cx, tri.cy)
            triPath.close()

            if (tri.fillColor != Color.Transparent) {
                drawPath(path = triPath, color = tri.fillColor, style = Fill)
            }
            if (tri.edgeColor != Color.Transparent) {
                drawPath(
                    path = triPath,
                    color = tri.edgeColor,
                    style = Stroke(width = if (shadingMode == BlenderShadingMode.WIREFRAME) 1.3f else 0.7f)
                )
            }
        }

        // 3. Edit / Sculpt Mode Vertices overlay (Blender orange dots!)
        if (editModeVerts != null) {
            val dotCol = if (blenderMode == BlenderMode.SCULPT) Color(0xFF38BDF8) else Color(0xFFFF9500)
            for (pt in editModeVerts) {
                drawCircle(color = dotCol, radius = 3.2f, center = pt)
            }
        }

        // 4. Blender 3D Cursor Reticle (Red & White segmented circle + crosshair)
        projectPoint(rotatePoint(cursorPos))?.first?.let { cPt ->
            drawCircle(
                color = Color(0xFFFF5252),
                radius = 12f,
                center = cPt,
                style = Stroke(
                    width = 2.2f,
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 6f))
                )
            )
            drawCircle(color = Color.White, radius = 3f, center = cPt)
            drawLine(Color.White.copy(alpha = 0.85f), Offset(cPt.x - 16f, cPt.y), Offset(cPt.x + 16f, cPt.y), 1.4f)
            drawLine(Color.White.copy(alpha = 0.85f), Offset(cPt.x, cPt.y - 16f), Offset(cPt.x, cPt.y + 16f), 1.4f)
        }

        // 5. Top-Right Blender Interactive 3D XYZ Axis Orientation Gizmo!
        val gCenter = Offset(w - 58f, 92f)
        val gLen = 30f
        drawCircle(color = Color(0xFF1A1C24).copy(alpha = 0.7f), radius = 38f, center = gCenter)
        val axisX = rotatePoint(Vec3(1f, 0f, 0f))
        val axisY = rotatePoint(Vec3(0f, 0f, -1f))
        val axisZ = rotatePoint(Vec3(0f, 1f, 0f))
        val axes = listOf(
            Triple(axisX, Color(0xFFFF5252), "X"),
            Triple(axisY, Color(0xFF4ADE80), "Y"),
            Triple(axisZ, Color(0xFF60A5FA), "Z")
        ).sortedByDescending { it.first.z }

        for ((dir, col, _) in axes) {
            val end = Offset(gCenter.x + dir.x * gLen, gCenter.y - dir.y * gLen)
            drawLine(color = col, start = gCenter, end = end, strokeWidth = 3f)
            drawCircle(color = col, radius = 7.5f, center = end)
        }
    }
}
