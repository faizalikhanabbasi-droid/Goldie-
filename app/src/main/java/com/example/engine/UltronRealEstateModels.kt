package com.example.engine

import androidx.compose.ui.graphics.Color
import com.example.ui.screens.Face3D
import com.example.ui.screens.Vec3
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * High-Detail Architectural Real-Estate & Sculpted Vehicle / Object Generators for Ultron.
 * Every model outputs clean multi-part BlenderSceneObject collections so Sir can inspect,
 * hide, transform, subdivide, mirror, array-stack, and export to Blender .OBJ cleanly.
 */
object UltronRealEstateModels {

    private class MeshBuilder {
        val verts = mutableListOf<Vec3>()
        val faces = mutableListOf<Face3D>()

        fun v(x: Float, y: Float, z: Float): Int {
            verts.add(Vec3(x, y, z))
            return verts.size - 1
        }

        fun quad(a: Int, b: Int, c: Int, d: Int, col: Color? = null) {
            faces.add(Face3D(a, b, c, col))
            faces.add(Face3D(a, c, d, col))
        }

        fun addBox(cx: Float, cy: Float, cz: Float, sx: Float, sy: Float, sz: Float, col: Color? = null) {
            val hx = sx * 0.5f; val hy = sy * 0.5f; val hz = sz * 0.5f
            val p0 = v(cx - hx, cy - hy, cz + hz)
            val p1 = v(cx + hx, cy - hy, cz + hz)
            val p2 = v(cx + hx, cy + hy, cz + hz)
            val p3 = v(cx - hx, cy + hy, cz + hz)
            val p4 = v(cx - hx, cy - hy, cz - hz)
            val p5 = v(cx + hx, cy - hy, cz - hz)
            val p6 = v(cx + hx, cy + hy, cz - hz)
            val p7 = v(cx - hx, cy + hy, cz - hz)
            quad(p0, p1, p2, p3, col) // front +Z
            quad(p5, p4, p7, p6, col) // back -Z
            quad(p4, p0, p3, p7, col) // left -X
            quad(p1, p5, p6, p2, col) // right +X
            quad(p3, p2, p6, p7, col) // top +Y
            quad(p4, p5, p1, p0, col) // bottom -Y
        }

        fun addCylinder(
            cx: Float,
            cy: Float,
            cz: Float,
            radius: Float,
            height: Float,
            segments: Int = 18,
            axis: String = "Y",
            col: Color? = null
        ) {
            val half = height * 0.5f
            val capStart = mutableListOf<Int>()
            val capEnd = mutableListOf<Int>()
            for (i in 0 until segments) {
                val a = (2.0 * PI * i / segments).toFloat()
                val c = cos(a) * radius
                val s = sin(a) * radius
                when (axis) {
                    "X" -> {
                        capStart.add(v(cx - half, cy + c, cz + s))
                        capEnd.add(v(cx + half, cy + c, cz + s))
                    }
                    "Z" -> {
                        capStart.add(v(cx + c, cy + s, cz - half))
                        capEnd.add(v(cx + c, cy + s, cz + half))
                    }
                    else -> {
                        capStart.add(v(cx + c, cy - half, cz + s))
                        capEnd.add(v(cx + c, cy + half, cz + s))
                    }
                }
            }
            val centerStart = when (axis) {
                "X" -> v(cx - half, cy, cz)
                "Z" -> v(cx, cy, cz - half)
                else -> v(cx, cy - half, cz)
            }
            val centerEnd = when (axis) {
                "X" -> v(cx + half, cy, cz)
                "Z" -> v(cx, cy, cz + half)
                else -> v(cx, cy + half, cz)
            }
            for (i in 0 until segments) {
                val next = (i + 1) % segments
                quad(capStart[i], capStart[next], capEnd[next], capEnd[i], col)
                faces.add(Face3D(centerStart, capStart[next], capStart[i], col))
                faces.add(Face3D(centerEnd, capEnd[i], capEnd[next], col))
            }
        }

        fun addSphere(cx: Float, cy: Float, cz: Float, rx: Float, ry: Float, rz: Float, rings: Int = 10, sectors: Int = 14, col: Color? = null) {
            val grid = Array(rings + 1) { IntArray(sectors + 1) }
            for (r in 0..rings) {
                val phi = (PI * r / rings).toFloat()
                val y = cos(phi) * ry
                val ringRad = sin(phi)
                for (s in 0..sectors) {
                    val theta = (2.0 * PI * s / sectors).toFloat()
                    val x = cos(theta) * ringRad * rx
                    val z = sin(theta) * ringRad * rz
                    grid[r][s] = v(cx + x, cy + y, cz + z)
                }
            }
            for (r in 0 until rings) {
                for (s in 0 until sectors) {
                    quad(grid[r][s], grid[r + 1][s], grid[r + 1][s + 1], grid[r][s + 1], col)
                }
            }
        }

        fun addPitchedRoof(cx: Float, baseY: Float, cz: Float, width: Float, height: Float, depth: Float, col: Color? = null) {
            val hw = width * 0.5f; val hd = depth * 0.5f
            val fl = v(cx - hw, baseY, cz + hd)
            val fr = v(cx + hw, baseY, cz + hd)
            val bl = v(cx - hw, baseY, cz - hd)
            val br = v(cx + hw, baseY, cz - hd)
            val ridgeF = v(cx, baseY + height, cz + hd * 0.78f)
            val ridgeB = v(cx, baseY + height, cz - hd * 0.78f)
            quad(fl, ridgeF, ridgeB, bl, col)
            quad(fr, br, ridgeB, ridgeF, col)
            faces.add(Face3D(fl, fr, ridgeF, col))
            faces.add(Face3D(br, bl, ridgeB, col))
            quad(fl, bl, br, fr, col)
        }
    }

    /**
     * 1. LUXURY MODERN VILLA (Real Estate Architectural Showcase)
     */
    fun createLuxuryVillaScene(): Pair<String, List<BlenderSceneObject>> {
        val objects = mutableListOf<BlenderSceneObject>()

        val creamConcrete = Color(0xFFEDE6DA)
        val slateConcrete = Color(0xFF333942)
        val teakWood = Color(0xFF9C6644)
        val curtainGlass = Color(0xFF7DD3FC).copy(alpha = 0.78f)
        val poolWater = Color(0xFF0EA5E9).copy(alpha = 0.85f)
        val lawnGreen = Color(0xFF3D7A47)
        val warmGoldLight = Color(0xFFFDE68A)

        // Plot Plinth + Garden Courtyard
        MeshBuilder().apply {
            addBox(0f, -60f, 0f, 260f, 10f, 210f, Color(0xFF474E57))
            addBox(-55f, -54f, 45f, 130f, 4f, 95f, lawnGreen)
            addBox(68f, -54f, -35f, 98f, 4f, 110f, Color(0xFF6B7280)) // Driveway apron
            objects.add(BlenderSceneObject("villa_plot", "Site Plinth & Lawn", "Landscape", verts, faces, creamConcrete))
        }

        // Infinity Swimming Pool + Deck
        MeshBuilder().apply {
            addBox(-56f, -53f, 44f, 82f, 5f, 44f, Color(0xFFD6CFC3)) // Pool coping
            addBox(-56f, -50.5f, 44f, 74f, 3f, 36f, poolWater)
            addBox(12f, -53f, 44f, 44f, 4f, 46f, teakWood) // Sun deck
            objects.add(BlenderSceneObject("villa_pool", "Infinity Pool & Teak Deck", "Water", verts, faces, poolWater))
        }

        // Ground Floor Living Wing + Columns
        MeshBuilder().apply {
            addBox(-20f, -28f, -36f, 178f, 52f, 86f, creamConcrete)
            addBox(58f, -28f, 16f, 64f, 52f, 72f, slateConcrete) // Garage / Lounge wing
            // Architectural Colonnade Pillars
            for (px in listOf(-95f, -55f, -15f, 25f)) {
                addCylinder(px, -28f, 14f, 4.5f, 52f, 14, "Y", slateConcrete)
            }
            // Terrace Steps
            for (s in 0..3) {
                addBox(18f, -52f + s * 4.5f, 14f + s * 5f, 34f, 4.5f, 8f, creamConcrete)
            }
            objects.add(BlenderSceneObject("villa_ground", "Ground Floor Living Wing", "Floor", verts, faces, creamConcrete))
        }

        // Cantilevered Upper Suite + Balcony Railing + Pergola
        MeshBuilder().apply {
            addBox(-10f, 24f, -18f, 194f, 48f, 92f, creamConcrete) // Cantilever slab + upper mass
            addBox(-10f, -2f, 0f, 206f, 6f, 108f, slateConcrete)   // Mid floor overhang
            addBox(-10f, 50f, -18f, 204f, 6f, 100f, slateConcrete) // Parapet roof slab
            // Wooden Louver Slats
            for (i in 0..7) {
                addBox(-96f + i * 11f, 24f, 29f, 3.2f, 44f, 4f, teakWood)
            }
            // Rooftop Pergola Beams
            for (pz in -54..24 step 14) {
                addBox(-20f, 57f, pz.toFloat(), 120f, 3.5f, 3.5f, teakWood)
            }
            objects.add(BlenderSceneObject("villa_upper", "Cantilever Upper Floor & Pergola", "Floor", verts, faces, creamConcrete))
        }

        // Curtain Glass Walls & Interior Warm Light Core
        MeshBuilder().apply {
            addBox(-46f, -27f, 8f, 110f, 44f, 4f, curtainGlass)
            addBox(12f, 24f, 29f, 112f, 40f, 4f, curtainGlass)
            addBox(-10f, 7f, 34f, 198f, 12f, 2f, curtainGlass) // Glass balcony railing
            // Interior warm light glow panels
            addBox(-46f, -27f, -4f, 96f, 36f, 4f, warmGoldLight)
            addBox(12f, 24f, 18f, 96f, 32f, 4f, warmGoldLight)
            objects.add(BlenderSceneObject("villa_glass", "Curtain Glass & Warm Interior", "Glass", verts, faces, curtainGlass))
        }

        // Landscaping Trees
        MeshBuilder().apply {
            for ((tx, tz) in listOf(-108f to 58f, -110f to -28f, 104f to 56f)) {
                addCylinder(tx, -38f, tz, 3.5f, 32f, 10, "Y", teakWood)
                addSphere(tx, -16f, tz, 16f, 18f, 16f, 8, 12, lawnGreen)
            }
            objects.add(BlenderSceneObject("villa_trees", "Courtyard Trees", "Foliage", verts, faces, lawnGreen))
        }

        return "Luxury Modern Villa" to objects
    }

    /**
     * 2. COMMERCIAL GLASS SKYSCRAPER / REAL-ESTATE TOWER (Stackable via Array Modifier!)
     */
    fun createRealEstateTowerScene(): Pair<String, List<BlenderSceneObject>> {
        val objects = mutableListOf<BlenderSceneObject>()
        val podiumStone = Color(0xFF4B5563)
        val glassBlue = Color(0xFF38BDF8).copy(alpha = 0.84f)
        val steelTrim = Color(0xFFE5E7EB)
        val spireGold = Color(0xFFFBBF24)

        // Urban Podium & Grand Lobby
        MeshBuilder().apply {
            addBox(0f, -58f, 0f, 190f, 14f, 190f, Color(0xFF2B303B))
            addBox(0f, -34f, 0f, 148f, 34f, 148f, podiumStone)
            for (c in listOf(-64f to 76f, -24f to 76f, 24f to 76f, 64f to 76f)) {
                addCylinder(c.first, -34f, c.second, 4.5f, 36f, 12, "Y", steelTrim)
            }
            objects.add(BlenderSceneObject("tower_podium", "Granite Podium & Columns", "Base", verts, faces, podiumStone))
        }

        // Stacked Tower Floors (Tagged "Floor" so Array Z modifier stacks even more floors!)
        MeshBuilder().apply {
            for (f in 0 until 6) {
                val fy = -4f + f * 24f
                val taper = 1f - f * 0.025f
                addBox(0f, fy, 0f, 108f * taper, 19f, 108f * taper, glassBlue)
                addBox(0f, fy + 10.5f, 0f, 114f * taper, 3.2f, 114f * taper, steelTrim) // Floor slab
                // Corner structural mullions
                val m = 53f * taper
                addBox(-m, fy, m, 5f, 22f, 5f, podiumStone)
                addBox(m, fy, m, 5f, 22f, 5f, podiumStone)
                addBox(-m, fy, -m, 5f, 22f, 5f, podiumStone)
                addBox(m, fy, -m, 5f, 22f, 5f, podiumStone)
                // Cantilever sky balcony on alternate floors
                if (f % 2 == 1) {
                    addBox(0f, fy - 4f, 59f * taper, 62f * taper, 4f, 14f, steelTrim)
                }
            }
            objects.add(BlenderSceneObject("tower_floors", "Glass Curtain Floors (Stackable)", "Floor", verts, faces, glassBlue))
        }

        // Crown Penthouse & Helipad Spire
        MeshBuilder().apply {
            addBox(0f, 140f, 0f, 82f, 18f, 82f, podiumStone)
            addBox(0f, 152f, 0f, 70f, 5f, 70f, spireGold)
            addCylinder(0f, 174f, 0f, 3.5f, 42f, 12, "Y", steelTrim)
            objects.add(BlenderSceneObject("tower_crown", "Penthouse Crown & Spire", "Roof", verts, faces, spireGold))
        }

        return "Commercial Glass Tower" to objects
    }

    /**
     * 3. ARCHITECTURAL APARTMENT INTERIOR CUTAWAY
     */
    fun createApartmentInteriorScene(): Pair<String, List<BlenderSceneObject>> {
        val objects = mutableListOf<BlenderSceneObject>()
        val oakFloor = Color(0xFFA47148)
        val plasterWall = Color(0xFFF3EFE6)
        val sofaFabric = Color(0xFF475569)
        val cushionCream = Color(0xFFE2E8F0)
        val glassCyan = Color(0xFF93C5FD).copy(alpha = 0.72f)
        val brassGold = Color(0xFFFBBF24)

        // Floor & Cutaway L-Walls
        MeshBuilder().apply {
            addBox(0f, -52f, 0f, 190f, 8f, 165f, oakFloor)
            addBox(0f, 2f, -78f, 190f, 102f, 9f, plasterWall)
            addBox(-90f, 2f, 0f, 9f, 102f, 165f, plasterWall)
            addBox(-86f, 6f, 4f, 5f, 64f, 82f, glassCyan) // Floor-to-ceiling window
            objects.add(BlenderSceneObject("int_shell", "Cutaway Walls & Oak Floor", "Structure", verts, faces, plasterWall))
        }

        // L-Sectional Sofa + Coffee Table + Rug
        MeshBuilder().apply {
            addBox(6f, -46f, 18f, 118f, 2.5f, 84f, Color(0xFFD6CFC2)) // Woven rug
            addBox(8f, -35f, -32f, 104f, 18f, 34f, sofaFabric)        // Main sofa base
            addBox(8f, -18f, -45f, 104f, 24f, 10f, sofaFabric)        // Backrest
            addBox(-34f, -35f, 2f, 32f, 18f, 54f, sofaFabric)         // Chaise L
            addBox(-8f, -24f, -32f, 24f, 11f, 22f, cushionCream)
            addBox(24f, -24f, -32f, 24f, 11f, 22f, cushionCream)
            // Coffee Table
            addBox(12f, -32f, 22f, 52f, 4f, 30f, Color(0xFF1E293B))
            for ((lx, lz) in listOf(-10f to 10f, 34f to 10f, -10f to 34f, 34f to 34f)) {
                addCylinder(lx, -40f, lz, 2f, 14f, 8, "Y", brassGold)
            }
            objects.add(BlenderSceneObject("int_furniture", "Sectional Sofa & Coffee Table", "Furniture", verts, faces, sofaFabric))
        }

        // TV Media Wall & Pendant Chandelier
        MeshBuilder().apply {
            addBox(10f, -40f, 68f, 92f, 14f, 18f, oakFloor) // Console
            addBox(10f, 12f, -72f, 84f, 46f, 4f, Color(0xFF0F172A)) // Smart TV
            addCylinder(10f, 56f, 18f, 1.8f, 34f, 8, "Y", brassGold) // Lamp stem
            addCylinder(10f, 38f, 18f, 20f, 9f, 16, "Y", Color(0xFFFEF08A)) // Halo shade
            objects.add(BlenderSceneObject("int_media", "TV Media Wall & Chandelier", "Lighting", verts, faces, brassGold))
        }

        return "Luxury Apartment Interior" to objects
    }

    /**
     * 4. HIGH-POLY SCULPTED PORSCHE 911 GT3 RS (Curved Cross-Section Profile + Spokes + Aero)
     */
    fun createSculptedPorscheScene(): Pair<String, List<BlenderSceneObject>> {
        val objects = mutableListOf<BlenderSceneObject>()
        val paintRed = Color(0xFFDC2626)
        val carbonDark = Color(0xFF18181B)
        val glassBlue = Color(0xFF93C5FD).copy(alpha = 0.82f)
        val alloyGold = Color(0xFFFACC15)
        val tireRubber = Color(0xFF111827)

        // Sculpted Aerodynamic Body Profile (13 longitudinal cross-sections -> 200+ smooth quads!)
        MeshBuilder().apply {
            data class Slice(val z: Float, val halfW: Float, val bottomY: Float, val topY: Float, val roofW: Float)
            val profile = listOf(
                Slice(-156f, 46f, -26f, -8f, 36f),   // Front splitter tip
                Slice(-142f, 62f, -28f, 4f, 48f),    // Bumper nose
                Slice(-116f, 68f, -28f, 14f, 52f),   // Front fenders peak
                Slice(-84f, 67f, -28f, 17f, 51f),    // Hood mid
                Slice(-50f, 66f, -28f, 20f, 49f),    // Windshield cowl
                Slice(-16f, 68f, -28f, 48f, 42f),    // A-pillar rise
                Slice(18f, 68f, -28f, 50f, 42f),     // Roof crest
                Slice(58f, 70f, -28f, 44f, 44f),     // Fastback slope
                Slice(98f, 73f, -28f, 27f, 54f),     // Widebody rear haunches
                Slice(134f, 71f, -28f, 22f, 55f),    // Rear engine deck
                Slice(156f, 64f, -24f, 16f, 50f),    // Tail light bar
                Slice(164f, 56f, -26f, 6f, 44f)      // Rear diffuser
            )
            val rings = profile.map { s ->
                listOf(
                    v(-s.halfW, s.bottomY, s.z),
                    v(s.halfW, s.bottomY, s.z),
                    v(s.halfW, (s.bottomY + s.topY) * 0.45f, s.z),
                    v(s.roofW, s.topY, s.z),
                    v(-s.roofW, s.topY, s.z),
                    v(-s.halfW, (s.bottomY + s.topY) * 0.45f, s.z)
                )
            }
            for (i in 0 until rings.size - 1) {
                val r1 = rings[i]; val r2 = rings[i + 1]
                for (k in 0..5) {
                    val kn = (k + 1) % 6
                    val col = if (k == 3 && i in 4..8) carbonDark else paintRed
                    quad(r1[k], r1[kn], r2[kn], r2[k], col)
                }
            }
            // Close nose & tail caps
            val f0 = rings.first(); val b0 = rings.last()
            quad(f0[0], f0[1], f0[2], f0[5], carbonDark)
            quad(f0[5], f0[2], f0[3], f0[4], paintRed)
            quad(b0[1], b0[0], b0[5], b0[2], carbonDark)
            quad(b0[2], b0[5], b0[4], b0[3], carbonDark)

            // Front splitter & side skirts
            addBox(0f, -30f, -148f, 128f, 5f, 22f, carbonDark)
            addBox(-69f, -28f, 4f, 6f, 6f, 146f, carbonDark)
            addBox(69f, -28f, 4f, 6f, 6f, 146f, carbonDark)
            objects.add(BlenderSceneObject("gt3_body", "911 GT3 RS Widebody Shell", "Vehicle", verts, faces, paintRed))
        }

        // Cockpit Glass + Headlights + Tail Light Strip
        MeshBuilder().apply {
            addBox(0f, 34f, -30f, 84f, 16f, 38f, glassBlue)
            addBox(0f, 35f, 70f, 84f, 14f, 42f, glassBlue)
            // Twin Oval Headlights
            addSphere(-44f, 10f, -138f, 10f, 6f, 12f, 6, 10, Color(0xFFE0F2FE))
            addSphere(44f, 10f, -138f, 10f, 6f, 12f, 6, 10, Color(0xFFE0F2FE))
            // LED Rear Light Bar
            addBox(0f, 14f, 163f, 108f, 5f, 4f, Color(0xFFEF4444))
            objects.add(BlenderSceneObject("gt3_glass", "Cockpit Glass & LED Optics", "Glass", verts, faces, glassBlue))
        }

        // Swan-Neck Carbon GT3 Rear Wing
        MeshBuilder().apply {
            addBox(0f, 64f, 146f, 134f, 4.5f, 28f, carbonDark)
            addBox(-67f, 64f, 146f, 3f, 20f, 32f, paintRed) // Endplate L
            addBox(67f, 64f, 146f, 3f, 20f, 32f, paintRed)  // Endplate R
            addBox(-24f, 42f, 138f, 4.5f, 44f, 12f, carbonDark)
            addBox(24f, 42f, 138f, 4.5f, 44f, 12f, carbonDark)
            objects.add(BlenderSceneObject("gt3_wing", "Swan-Neck Carbon GT3 Wing", "Aero", verts, faces, carbonDark))
        }

        // 4× High-Segment Cylindrical Wheels + Gold Centerlock Rims + Brake Calipers
        MeshBuilder().apply {
            val wheels = listOf(
                Triple(-66f, -24f, -96f),
                Triple(66f, -24f, -96f),
                Triple(-70f, -24f, 98f),
                Triple(70f, -24f, 98f)
            )
            for ((wx, wy, wz) in wheels) {
                addCylinder(wx, wy, wz, 24f, 18f, 20, "X", tireRubber)
                val outSide = if (wx < 0f) wx - 3.5f else wx + 3.5f
                addCylinder(outSide, wy, wz, 15.5f, 14f, 16, "X", alloyGold)
                addCylinder(outSide, wy, wz, 6f, 16f, 10, "X", Color(0xFFEF4444)) // Brake hub
            }
            objects.add(BlenderSceneObject("gt3_wheels", "4× Forged Alloys & Tires", "Wheels", verts, faces, tireRubber))
        }

        return "Porsche 911 GT3 RS" to objects
    }

    /**
     * 5. BATTLE MECH SENTINEL (Multi-Part Sculpted Robot)
     */
    fun createBattleMechScene(): Pair<String, List<BlenderSceneObject>> {
        val objects = mutableListOf<BlenderSceneObject>()
        val armorBlue = Color(0xFF38BDF8)
        val titanium = Color(0xFF475569)
        val visorGlow = Color(0xFF22D3EE)

        MeshBuilder().apply {
            addBox(0f, 16f, 0f, 64f, 58f, 42f, armorBlue)
            addBox(0f, 22f, 22f, 34f, 22f, 8f, Color(0xFFFACC15))
            addCylinder(0f, 62f, 0f, 20f, 26f, 16, "Y", armorBlue)
            addBox(0f, 64f, 18f, 28f, 8f, 8f, visorGlow)
            objects.add(BlenderSceneObject("mech_torso", "Armored Chassis & Visor", "Core", verts, faces, armorBlue))
        }
        MeshBuilder().apply {
            for (side in listOf(-48f, 48f)) {
                addSphere(side, 32f, 0f, 16f, 16f, 16f, 8, 12, titanium)
                addCylinder(side, 2f, 0f, 11f, 44f, 12, "Y", armorBlue)
                addBox(side, -26f, 4f, 18f, 20f, 22f, titanium)
            }
            for (lx in listOf(-20f, 20f)) {
                addCylinder(lx, -34f, 0f, 13f, 48f, 12, "Y", titanium)
                addBox(lx, -62f, 8f, 22f, 12f, 34f, armorBlue)
            }
            objects.add(BlenderSceneObject("mech_limbs", "Articulated Arms & Legs", "Limbs", verts, faces, titanium))
        }
        return "Ultron Battle Mech" to objects
    }

    /**
     * 6. BLENDER / ARCHITECTURAL PRIMITIVE BUILDER (+ Add Mesh at 3D Cursor!)
     */
    fun createPrimitiveAtCursor(
        kind: String,
        cursorPos: Vec3,
        color: Color,
        index: Int
    ): BlenderSceneObject {
        val mb = MeshBuilder()
        val label: String
        val role: String
        when (kind) {
            "wall" -> {
                mb.addBox(0f, 0f, 0f, 90f, 52f, 8f, color)
                label = "Wall #$index"; role = "Floor"
            }
            "window" -> {
                mb.addBox(0f, 0f, 0f, 64f, 40f, 4f, Color(0xFF7DD3FC).copy(alpha = 0.78f))
                mb.addBox(0f, 21f, 0f, 68f, 4f, 7f, Color(0xFF334155))
                mb.addBox(0f, -21f, 0f, 68f, 4f, 7f, Color(0xFF334155))
                label = "Glass Window #$index"; role = "Glass"
            }
            "pillar" -> {
                mb.addCylinder(0f, 0f, 0f, 8f, 64f, 16, "Y", color)
                mb.addBox(0f, -32f, 0f, 22f, 6f, 22f, color)
                mb.addBox(0f, 32f, 0f, 22f, 6f, 22f, color)
                label = "Column Pillar #$index"; role = "Array"
            }
            "stairs" -> {
                for (s in 0..6) {
                    mb.addBox(0f, -24f + s * 8f, -24f + s * 9f, 44f, 8f, 12f, color)
                }
                label = "Staircase #$index"; role = "Floor"
            }
            "roof" -> {
                mb.addPitchedRoof(0f, -15f, 0f, 100f, 36f, 92f, color)
                label = "Pitched Roof #$index"; role = "Roof"
            }
            "sphere" -> {
                mb.addSphere(0f, 0f, 0f, 26f, 26f, 26f, 12, 18, color)
                label = "UV Sphere #$index"; role = "Mesh"
            }
            "cylinder" -> {
                mb.addCylinder(0f, 0f, 0f, 22f, 52f, 20, "Y", color)
                label = "Cylinder #$index"; role = "Mesh"
            }
            else -> {
                mb.addBox(0f, 0f, 0f, 42f, 42f, 42f, color)
                label = "Cube #$index"; role = "Mesh"
            }
        }
        return BlenderSceneObject(
            id = "added_${kind}_${System.nanoTime()}",
            name = label,
            roleTag = role,
            vertices = mb.verts,
            faces = mb.faces,
            baseColor = color,
            transform = BlenderTransform(posX = cursorPos.x, posY = cursorPos.y, posZ = cursorPos.z)
        )
    }
}
