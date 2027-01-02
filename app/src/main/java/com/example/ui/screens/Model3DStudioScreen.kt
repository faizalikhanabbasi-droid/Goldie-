package com.example.ui.screens

import android.graphics.Bitmap
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Lightbulb
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.ViewInAr
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.components.StatusPill
import com.example.ui.theme.EmeraldReady
import com.example.ui.theme.GoldAccent
import com.example.ui.theme.PureBlack
import com.example.ui.theme.PureWhite
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.sin
import kotlin.math.sqrt

// ============================================================================
// 3D GEOMETRY DATA STRUCTURES
// ============================================================================
data class Vec3(val x: Float, val y: Float, val z: Float) {
    operator fun plus(o: Vec3) = Vec3(x + o.x, y + o.y, z + o.z)
    operator fun minus(o: Vec3) = Vec3(x - o.x, y - o.y, z - o.z)
    operator fun times(s: Float) = Vec3(x * s, y * s, z * s)

    fun cross(o: Vec3) = Vec3(
        y * o.z - z * o.y,
        z * o.x - x * o.z,
        x * o.y - y * o.x
    )

    fun dot(o: Vec3) = x * o.x + y * o.y + z * o.z

    fun normalize(): Vec3 {
        val len = sqrt(x * x + y * y + z * z)
        return if (len > 0.00001f) Vec3(x / len, y / len, z / len) else Vec3(0f, 1f, 0f)
    }
}

data class Face3D(
    val a: Int,
    val b: Int,
    val c: Int,
    val colorOverride: Color? = null
)

data class Model3DMesh(
    val id: String,
    val title: String,
    val subtitle: String,
    val category: String,
    val vertices: List<Vec3>,
    val faces: List<Face3D>,
    val baseColor: Color,
    val accentColor: Color
) {
    fun toObjFormat(): String {
        val sb = StringBuilder()
        sb.appendLine("# Wavefront OBJ exported from Goldy 3D Studio")
        sb.appendLine("# Model: $title ($category)")
        sb.appendLine("# Vertices: ${vertices.size}, Faces: ${faces.size}")
        sb.appendLine("o ${title.replace(" ", "_")}")
        for (v in vertices) {
            sb.appendLine("v ${"%.4f".format(v.x / 100f)} ${"%.4f".format(v.y / 100f)} ${"%.4f".format(v.z / 100f)}")
        }
        for (f in faces) {
            // OBJ indices are 1-based
            sb.appendLine("f ${f.a + 1} ${f.b + 1} ${f.c + 1}")
        }
        return sb.toString()
    }
}

enum class RenderStyle(val label: String) {
    METALLIC("Metallic Solid"),
    CYBER_HOLOGRAM("Cyber Neon"),
    CARBON_GOLD("Gold / Carbon"),
    STARFIELD("Vertices Cloud")
}

// ============================================================================
// 3D MODELS REPOSITORY
// ============================================================================
object Models3DRepository {

    /**
     * 1. PORSCHE 911 GT3 RS / SUPERCAR
     * Detailed aerodynamic sports car with front splitter, sloped hood, cabin cockpit,
     * rear GT3 wing spoiler, alloy wheel rims, and headlights.
     */
    fun createPorscheModel(): Model3DMesh {
        val v = mutableListOf<Vec3>()
        val f = mutableListOf<Face3D>()

        fun addVertex(x: Float, y: Float, z: Float): Int {
            v.add(Vec3(x, y, z))
            return v.size - 1
        }

        fun addQuad(a: Int, b: Int, c: Int, d: Int, color: Color? = null) {
            f.add(Face3D(a, b, c, color))
            f.add(Face3D(a, c, d, color))
        }

        val carRed = Color(0xFFD32F2F)
        val carBlack = Color(0xFF1E1E1E)
        val carGlass = Color(0xFF81D4FA)
        val goldRims = Color(0xFFFFD54F)

        // Front Splitter / Nose (-Z is front, +Y is up, +X is right)
        val n0 = addVertex(-70f, -20f, -180f) // Front bumper low L
        val n1 = addVertex(70f, -20f, -180f)  // Front bumper low R
        val n2 = addVertex(65f, 5f, -170f)   // Front bumper high R
        val n3 = addVertex(-65f, 5f, -170f)  // Front bumper high L
        addQuad(n0, n1, n2, n3, carBlack)

        // Front Hood (sloped)
        val h0 = addVertex(-60f, 20f, -100f) // Hood mid L
        val h1 = addVertex(60f, 20f, -100f)  // Hood mid R
        addQuad(n3, n2, h1, h0, carRed)

        val w0 = addVertex(-55f, 24f, -40f)  // Windshield base L
        val w1 = addVertex(55f, 24f, -40f)   // Windshield base R
        addQuad(h0, h1, w1, w0, carRed)

        // Windshield (glass tint)
        val r0 = addVertex(-45f, 65f, 20f)   // Roof front L
        val r1 = addVertex(45f, 65f, 20f)    // Roof front R
        addQuad(w0, w1, r1, r0, carGlass)

        // Roof Panel
        val r2 = addVertex(-45f, 62f, 80f)   // Roof rear L
        val r3 = addVertex(45f, 62f, 80f)    // Roof rear R
        addQuad(r0, r1, r3, r2, carBlack)

        // Rear Fastback Window (sloped glass)
        val d0 = addVertex(-52f, 32f, 130f)  // Decklid L
        val d1 = addVertex(52f, 32f, 130f)   // Decklid R
        addQuad(r2, r3, d1, d0, carGlass)

        // Rear Decklid & Bumper
        val b0 = addVertex(-60f, 22f, 180f)  // Rear bumper high L
        val b1 = addVertex(60f, 22f, 180f)   // Rear bumper high R
        addQuad(d0, d1, b1, b0, carRed)

        val b2 = addVertex(-65f, -20f, 190f) // Rear bumper low L
        val b3 = addVertex(65f, -20f, 190f)  // Rear bumper low R
        addQuad(b0, b1, b3, b2, carBlack)

        // Sides (Left & Right Cockpit & Fenders)
        val sl0 = addVertex(-75f, -10f, -70f) // Door low L
        val sl1 = addVertex(-75f, -10f, 70f)  // Door rear low L
        addQuad(n0, n3, w0, sl0, carRed)
        addQuad(sl0, w0, r0, sl1, carRed)
        addQuad(sl1, r0, r2, d0, carRed)
        addQuad(sl1, d0, b0, b2, carRed)

        val sr0 = addVertex(75f, -10f, -70f)  // Door low R
        val sr1 = addVertex(75f, -10f, 70f)   // Door rear low R
        addQuad(n2, n1, sr0, w1, carRed)
        addQuad(w1, sr0, sr1, r1, carRed)
        addQuad(r1, sr1, d1, r3, carRed)
        addQuad(sr1, d1, b1, b3, carRed)

        // GT3 REAR SPOILER WING
        val spL0 = addVertex(-60f, 75f, 160f)
        val spR0 = addVertex(60f, 75f, 160f)
        val spL1 = addVertex(-65f, 78f, 195f)
        val spR1 = addVertex(65f, 78f, 195f)
        addQuad(spL0, spR0, spR1, spL1, carBlack)

        // Wing Struts
        val stL0 = addVertex(-30f, 32f, 150f)
        val stL1 = addVertex(-30f, 75f, 175f)
        val stR0 = addVertex(30f, 32f, 150f)
        val stR1 = addVertex(30f, 75f, 175f)
        f.add(Face3D(stL0, stL1, spL0, carBlack))
        f.add(Face3D(stR0, stR1, spR0, carBlack))

        // 4 WHEEL HUBS (Front L/R, Rear L/R)
        fun addWheel(cx: Float, cy: Float, cz: Float, radius: Float) {
            val center = addVertex(cx, cy, cz)
            val segments = 8
            val circleIndices = mutableListOf<Int>()
            for (i in 0 until segments) {
                val angle = (i * 2 * Math.PI / segments).toFloat()
                val wy = cy + radius * sin(angle)
                val wz = cz + radius * cos(angle)
                circleIndices.add(addVertex(cx, wy, wz))
            }
            for (i in 0 until segments) {
                val next = (i + 1) % segments
                f.add(Face3D(center, circleIndices[i], circleIndices[next], goldRims))
            }
        }

        addWheel(-76f, -15f, -100f, 24f) // Front L
        addWheel(76f, -15f, -100f, 24f)  // Front R
        addWheel(-76f, -15f, 110f, 26f)  // Rear L
        addWheel(76f, -15f, 110f, 26f)   // Rear R

        // Underbody Chassis Plate
        addQuad(n0, n1, b3, b2, carBlack)

        return Model3DMesh(
            id = "porsche",
            title = "Porsche 911 GT3 RS",
            subtitle = "4.0L Naturally Aspirated Supercar",
            category = "Automotive",
            vertices = v,
            faces = f,
            baseColor = carRed,
            accentColor = goldRims
        )
    }

    /**
     * 2. SCI-FI BATTLE MECH / TITAN ROBOT
     * Humanoid mech with armored torso, glowing optical visor, shoulder cannons,
     * heavy hydraulics arms, and thruster leg plates.
     */
    fun createMechRobotModel(): Model3DMesh {
        val v = mutableListOf<Vec3>()
        val f = mutableListOf<Face3D>()

        fun addVertex(x: Float, y: Float, z: Float): Int {
            v.add(Vec3(x, y, z))
            return v.size - 1
        }

        fun addQuad(a: Int, b: Int, c: Int, d: Int, color: Color? = null) {
            f.add(Face3D(a, b, c, color))
            f.add(Face3D(a, c, d, color))
        }

        val armorBlue = Color(0xFF1E88E5)
        val darkMetal = Color(0xFF263238)
        val neonVisor = Color(0xFF00E5FF)
        val warningGold = Color(0xFFFFC107)

        // Head & Visor
        val h0 = addVertex(-25f, 120f, -20f)
        val h1 = addVertex(25f, 120f, -20f)
        val h2 = addVertex(20f, 150f, -15f)
        val h3 = addVertex(-20f, 150f, -15f)
        addQuad(h0, h1, h2, h3, neonVisor)

        val hb0 = addVertex(-30f, 115f, 20f)
        val hb1 = addVertex(30f, 115f, 20f)
        val hb2 = addVertex(25f, 155f, 20f)
        val hb3 = addVertex(-25f, 155f, 20f)
        addQuad(hb0, hb1, hb2, hb3, darkMetal)

        // Torso / Chestplate
        val c0 = addVertex(-60f, 60f, -40f)
        val c1 = addVertex(60f, 60f, -40f)
        val c2 = addVertex(50f, 115f, -30f)
        val c3 = addVertex(-50f, 115f, -30f)
        addQuad(c0, c1, c2, c3, armorBlue)

        // Core Reactor (center glowing diamond)
        val r0 = addVertex(0f, 95f, -38f)
        val rL = addVertex(-15f, 85f, -38f)
        val rR = addVertex(15f, 85f, -38f)
        val rB = addVertex(0f, 75f, -38f)
        f.add(Face3D(r0, rR, rB, neonVisor))
        f.add(Face3D(r0, rB, rL, neonVisor))

        // Back Torso / Power Thrusters
        val cb0 = addVertex(-55f, 60f, 40f)
        val cb1 = addVertex(55f, 60f, 40f)
        val cb2 = addVertex(45f, 115f, 40f)
        val cb3 = addVertex(-45f, 115f, 40f)
        addQuad(cb0, cb1, cb2, cb3, darkMetal)
        addQuad(c3, c2, cb2, cb3, warningGold) // Shoulder top

        // Shoulder Missile Pods
        addQuad(addVertex(-90f, 90f, -25f), addVertex(-60f, 90f, -25f), addVertex(-60f, 130f, 15f), addVertex(-90f, 130f, 15f), warningGold)
        addQuad(addVertex(60f, 90f, -25f), addVertex(90f, 90f, -25f), addVertex(90f, 130f, 15f), addVertex(60f, 130f, 15f), warningGold)

        // Arms (Forearm Cannons)
        addQuad(addVertex(-85f, 40f, -30f), addVertex(-70f, 40f, -30f), addVertex(-70f, 85f, -10f), addVertex(-85f, 85f, -10f), darkMetal)
        addQuad(addVertex(70f, 40f, -30f), addVertex(85f, 40f, -30f), addVertex(85f, 85f, -10f), addVertex(70f, 85f, -10f), darkMetal)

        // Waist & Pelvis
        val w0 = addVertex(-40f, 25f, -25f)
        val w1 = addVertex(40f, 25f, -25f)
        val w2 = addVertex(35f, 60f, -25f)
        val w3 = addVertex(-35f, 60f, -25f)
        addQuad(w0, w1, w2, w3, darkMetal)

        // Legs (Left & Right Thighs + Feet)
        // Left Leg
        val l0 = addVertex(-50f, -60f, -20f)
        val l1 = addVertex(-20f, -60f, -20f)
        val l2 = addVertex(-25f, 25f, -15f)
        val l3 = addVertex(-45f, 25f, -15f)
        addQuad(l0, l1, l2, l3, armorBlue)

        // Left Foot
        val lf0 = addVertex(-55f, -80f, -45f)
        val lf1 = addVertex(-15f, -80f, -45f)
        val lf2 = addVertex(-15f, -60f, 20f)
        val lf3 = addVertex(-55f, -60f, 20f)
        addQuad(lf0, lf1, lf2, lf3, darkMetal)

        // Right Leg
        val rl0 = addVertex(20f, -60f, -20f)
        val rl1 = addVertex(50f, -60f, -20f)
        val rl2 = addVertex(45f, 25f, -15f)
        val rl3 = addVertex(25f, 25f, -15f)
        addQuad(rl0, rl1, rl2, rl3, armorBlue)

        // Right Foot
        val rf0 = addVertex(15f, -80f, -45f)
        val rf1 = addVertex(55f, -80f, -45f)
        val rf2 = addVertex(55f, -60f, 20f)
        val rf3 = addVertex(15f, -60f, 20f)
        addQuad(rf0, rf1, rf2, rf3, darkMetal)

        return Model3DMesh(
            id = "robot",
            title = "Sci-Fi Battle Mech",
            subtitle = "Titan Class Articulated Walker",
            category = "Robotics & Sci-Fi",
            vertices = v,
            faces = f,
            baseColor = armorBlue,
            accentColor = neonVisor
        )
    }

    /**
     * 3. AUTONOMOUS FPV DRONE / QUADCOPTER
     * Carbon-fiber X-frame, 4 motor arms, spinning propellers, 4K camera gimbal.
     */
    fun createDroneModel(): Model3DMesh {
        val v = mutableListOf<Vec3>()
        val f = mutableListOf<Face3D>()

        fun addVertex(x: Float, y: Float, z: Float): Int {
            v.add(Vec3(x, y, z))
            return v.size - 1
        }

        fun addQuad(a: Int, b: Int, c: Int, d: Int, color: Color? = null) {
            f.add(Face3D(a, b, c, color))
            f.add(Face3D(a, c, d, color))
        }

        val carbon = Color(0xFF212121)
        val propCyan = Color(0xFF00E5FF)
        val goldAccent = Color(0xFFFFD54F)
        val cameraLens = Color(0xFFE040FB)

        // Central Avionics Pod
        val c0 = addVertex(-35f, -12f, -35f)
        val c1 = addVertex(35f, -12f, -35f)
        val c2 = addVertex(35f, 15f, -35f)
        val c3 = addVertex(-35f, 15f, -35f)
        addQuad(c0, c1, c2, c3, carbon)

        val cb0 = addVertex(-35f, -12f, 35f)
        val cb1 = addVertex(35f, -12f, 35f)
        val cb2 = addVertex(35f, 15f, 35f)
        val cb3 = addVertex(-35f, 15f, 35f)
        addQuad(cb0, cb1, cb2, cb3, carbon)
        addQuad(c3, c2, cb2, cb3, goldAccent) // Top hood

        // 4 Motor Arms (X-layout)
        fun addMotorArm(endX: Float, endZ: Float) {
            val a0 = addVertex(0f, 0f, 0f)
            val a1 = addVertex(endX, 5f, endZ)
            val a2 = addVertex(endX + (if (endX > 0) 15f else -15f), 12f, endZ)
            f.add(Face3D(a0, a1, a2, carbon))

            // Motor Pod
            val mp = addVertex(endX, 15f, endZ)
            // Propeller Blades (2-blade angled)
            val pr0 = addVertex(endX - 35f, 18f, endZ - 10f)
            val pr1 = addVertex(endX + 35f, 18f, endZ + 10f)
            f.add(Face3D(mp, pr0, pr1, propCyan))
        }

        addMotorArm(-100f, -100f) // Front Left
        addMotorArm(100f, -100f)  // Front Right
        addMotorArm(-100f, 100f)  // Rear Left
        addMotorArm(100f, 100f)   // Rear Right

        // Gimbal 4K Camera in front
        val cam0 = addVertex(-15f, -22f, -48f)
        val cam1 = addVertex(15f, -22f, -48f)
        val cam2 = addVertex(0f, -5f, -55f)
        f.add(Face3D(cam0, cam1, cam2, cameraLens))

        // Landing Skids
        addQuad(addVertex(-25f, -30f, -25f), addVertex(-25f, -30f, 25f), addVertex(-25f, -15f, 25f), addVertex(-25f, -15f, -25f), carbon)
        addQuad(addVertex(25f, -30f, -25f), addVertex(25f, -30f, 25f), addVertex(25f, -15f, 25f), addVertex(25f, -15f, -25f), carbon)

        return Model3DMesh(
            id = "drone",
            title = "Autonomous FPV Drone",
            subtitle = "Carbon-Fiber Quadcopter with 4K Gimbal",
            category = "Aeronautics",
            vertices = v,
            faces = f,
            baseColor = carbon,
            accentColor = propCyan
        )
    }

    /**
     * 4. LUXURY TITANIUM CHRONOGRAPH SMARTWATCH
     */
    fun createSmartwatchModel(): Model3DMesh {
        val v = mutableListOf<Vec3>()
        val f = mutableListOf<Face3D>()

        fun addVertex(x: Float, y: Float, z: Float): Int {
            v.add(Vec3(x, y, z))
            return v.size - 1
        }

        val titanium = Color(0xFF90A4AE)
        val gold = Color(0xFFFFD54F)
        val dialBlack = Color(0xFF101010)
        val handsRed = Color(0xFFFF1744)

        // Watch Dial (Cylinder face)
        val center = addVertex(0f, 0f, 15f)
        val segs = 16
        val ring = mutableListOf<Int>()
        for (i in 0 until segs) {
            val ang = (i * 2 * Math.PI / segs).toFloat()
            ring.add(addVertex(65f * cos(ang), 65f * sin(ang), 15f))
        }
        for (i in 0 until segs) {
            f.add(Face3D(center, ring[i], ring[(i + 1) % segs], dialBlack))
        }

        // Bezel Ring
        val outerRing = mutableListOf<Int>()
        for (i in 0 until segs) {
            val ang = (i * 2 * Math.PI / segs).toFloat()
            outerRing.add(addVertex(80f * cos(ang), 80f * sin(ang), 10f))
        }
        for (i in 0 until segs) {
            val next = (i + 1) % segs
            f.add(Face3D(ring[i], outerRing[i], outerRing[next], titanium))
            f.add(Face3D(ring[i], outerRing[next], ring[next], gold))
        }

        // Hands (Hour, Minute)
        val hTip = addVertex(0f, 35f, 17f)
        val mTip = addVertex(45f, 0f, 17f)
        f.add(Face3D(center, hTip, addVertex(-5f, 0f, 16f), handsRed))
        f.add(Face3D(center, mTip, addVertex(0f, -5f, 16f), PureWhite))

        // Crown button on right
        val cr0 = addVertex(88f, -10f, 10f)
        val cr1 = addVertex(88f, 10f, 10f)
        val cr2 = addVertex(80f, 0f, 10f)
        f.add(Face3D(cr0, cr1, cr2, gold))

        // Watch Straps (Top & Bottom Links)
        fun addStrap(yStart: Float, yEnd: Float) {
            val s0 = addVertex(-45f, yStart, 0f)
            val s1 = addVertex(45f, yStart, 0f)
            val s2 = addVertex(40f, yEnd, -10f)
            val s3 = addVertex(-40f, yEnd, -10f)
            f.add(Face3D(s0, s1, s2, titanium))
            f.add(Face3D(s0, s2, s3, dialBlack))
        }
        addStrap(75f, 150f)  // Top strap
        addStrap(-75f, -150f) // Bottom strap

        return Model3DMesh(
            id = "watch",
            title = "Titanium Chronograph",
            subtitle = "44mm Sapphire Ceramic Smartwatch",
            category = "Horology",
            vertices = v,
            faces = f,
            baseColor = titanium,
            accentColor = gold
        )
    }

    /**
     * 5. CYBERPUNK HOLOGRAPHIC TOWER
     */
    fun createHoloTowerModel(): Model3DMesh {
        val v = mutableListOf<Vec3>()
        val f = mutableListOf<Face3D>()

        fun addVertex(x: Float, y: Float, z: Float): Int {
            v.add(Vec3(x, y, z))
            return v.size - 1
        }

        fun addQuad(a: Int, b: Int, c: Int, d: Int, color: Color? = null) {
            f.add(Face3D(a, b, c, color))
            f.add(Face3D(a, c, d, color))
        }

        val glassCyan = Color(0xFF00E5FF)
        val neonMagenta = Color(0xFFFF007F)
        val darkSpire = Color(0xFF1A1A2E)

        // Tier 1 Base
        val b0 = addVertex(-70f, -120f, -70f)
        val b1 = addVertex(70f, -120f, -70f)
        val b2 = addVertex(70f, -40f, -70f)
        val b3 = addVertex(-70f, -40f, -70f)
        addQuad(b0, b1, b2, b3, darkSpire)

        // Tier 2 Mid Section (rotational cantilevers)
        val m0 = addVertex(-50f, -40f, -50f)
        val m1 = addVertex(50f, -40f, -50f)
        val m2 = addVertex(35f, 60f, -35f)
        val m3 = addVertex(-35f, 60f, -35f)
        addQuad(m0, m1, m2, m3, glassCyan)

        // Sky-bridge Balcony Rings
        val br0 = addVertex(-65f, 20f, -65f)
        val br1 = addVertex(65f, 20f, -65f)
        val br2 = addVertex(65f, 30f, -65f)
        val br3 = addVertex(-65f, 30f, -65f)
        addQuad(br0, br1, br2, br3, neonMagenta)

        // Tier 3 Spire & Antenna
        val t0 = addVertex(-25f, 60f, -25f)
        val t1 = addVertex(25f, 60f, -25f)
        val t2 = addVertex(0f, 160f, 0f) // Needle apex
        f.add(Face3D(t0, t1, t2, neonMagenta))

        return Model3DMesh(
            id = "tower",
            title = "Cyberpunk Neo-Tower",
            subtitle = "Futuristic Holographic Mega-Structure",
            category = "Architecture",
            vertices = v,
            faces = f,
            baseColor = darkSpire,
            accentColor = glassCyan
        )
    }

    /**
     * Procedural 3D Mesh Generator for custom user prompt
     */
    fun generateProceduralMesh(prompt: String): Model3DMesh {
        val clean = prompt.trim().lowercase()
        return when {
            clean.contains("mech") || clean.contains("robot") || clean.contains("bot") || clean.contains("iron") -> createMechRobotModel()
            clean.contains("drone") || clean.contains("uav") || clean.contains("plane") || clean.contains("flight") -> createDroneModel()
            clean.contains("watch") || clean.contains("clock") || clean.contains("ring") -> createSmartwatchModel()
            clean.contains("tower") || clean.contains("city") || clean.contains("building") -> createHoloTowerModel()
            else -> createPorscheModel()
        }
    }
}

// ============================================================================
// UNLIMITED COMPOSABLE 3D ATOM / PRIMITIVE BUILDER
// ============================================================================
enum class PrimitiveShape(val label: String) {
    ATOM("Atom Sphere"),
    CUBE("Cube"),
    PYRAMID("Pyramid"),
    CYLINDER("Cylinder"),
    CONE("Cone"),
    RING("Torus Ring"),
    GEM("Crystal Gem")
}

enum class AtomLayout(val label: String) {
    ORBIT_RING("Orbit Ring"),
    DOUBLE_HELIX("Helix"),
    CLUSTER("3D Cluster"),
    GRID("Grid Matrix"),
    TOWER("Stack Tower")
}

data class ScenePartSpec(
    val shape: PrimitiveShape,
    val center: Vec3,
    val size: Float,
    val color: Color
)

object Procedural3DBuilder {

    fun appendShape(
        verts: MutableList<Vec3>,
        faces: MutableList<Face3D>,
        shape: PrimitiveShape,
        center: Vec3,
        size: Float,
        color: Color
    ) {
        val base = verts.size
        fun addQuad(a: Int, b: Int, c: Int, d: Int) {
            faces.add(Face3D(a, b, c, color))
            faces.add(Face3D(a, c, d, color))
        }
        when (shape) {
            PrimitiveShape.CUBE -> {
                val h = size * 0.6f
                verts.addAll(
                    listOf(
                        center + Vec3(-h, -h, -h), center + Vec3(h, -h, -h),
                        center + Vec3(h, h, -h), center + Vec3(-h, h, -h),
                        center + Vec3(-h, -h, h), center + Vec3(h, -h, h),
                        center + Vec3(h, h, h), center + Vec3(-h, h, h)
                    )
                )
                addQuad(base + 0, base + 1, base + 2, base + 3)
                addQuad(base + 5, base + 4, base + 7, base + 6)
                addQuad(base + 4, base + 0, base + 3, base + 7)
                addQuad(base + 1, base + 5, base + 6, base + 2)
                addQuad(base + 3, base + 2, base + 6, base + 7)
                addQuad(base + 4, base + 5, base + 1, base + 0)
            }
            PrimitiveShape.PYRAMID -> {
                val h = size * 0.65f
                val apex = base + 4
                verts.addAll(
                    listOf(
                        center + Vec3(-h, -h, -h), center + Vec3(h, -h, -h),
                        center + Vec3(h, -h, h), center + Vec3(-h, -h, h),
                        center + Vec3(0f, h * 1.35f, 0f)
                    )
                )
                faces.add(Face3D(base + 0, base + 1, apex, color))
                faces.add(Face3D(base + 1, base + 2, apex, color))
                faces.add(Face3D(base + 2, base + 3, apex, color))
                faces.add(Face3D(base + 3, base + 0, apex, color))
                addQuad(base + 3, base + 2, base + 1, base + 0)
            }
            PrimitiveShape.GEM -> {
                val r = size * 0.58f
                val top = base + 4
                val bot = base + 5
                verts.addAll(
                    listOf(
                        center + Vec3(r, 0f, 0f), center + Vec3(0f, 0f, r),
                        center + Vec3(-r, 0f, 0f), center + Vec3(0f, 0f, -r),
                        center + Vec3(0f, r * 1.45f, 0f), center + Vec3(0f, -r * 1.45f, 0f)
                    )
                )
                for (i in 0 until 4) {
                    val n = (i + 1) % 4
                    faces.add(Face3D(base + i, base + n, top, color))
                    faces.add(Face3D(base + n, base + i, bot, color))
                }
            }
            PrimitiveShape.ATOM -> {
                // Lightweight UV-octa sphere (smooth, scales well for hundreds of atoms!)
                val segs = 6
                val rings = 4
                val r = size * 0.55f
                val topIdx = verts.size
                verts.add(center + Vec3(0f, r, 0f))
                for (ri in 1 until rings) {
                    val phi = (Math.PI * ri / rings).toFloat()
                    val y = cos(phi) * r
                    val ringR = sin(phi) * r
                    for (si in 0 until segs) {
                        val theta = (2.0 * Math.PI * si / segs).toFloat()
                        verts.add(center + Vec3(cos(theta) * ringR, y, sin(theta) * ringR))
                    }
                }
                val botIdx = verts.size
                verts.add(center + Vec3(0f, -r, 0f))
                for (si in 0 until segs) {
                    val n = (si + 1) % segs
                    faces.add(Face3D(topIdx, topIdx + 1 + n, topIdx + 1 + si, color))
                }
                for (ri in 0 until rings - 2) {
                    val rowA = topIdx + 1 + ri * segs
                    val rowB = rowA + segs
                    for (si in 0 until segs) {
                        val n = (si + 1) % segs
                        addQuad(rowA + si, rowA + n, rowB + n, rowB + si)
                    }
                }
                val lastRow = topIdx + 1 + (rings - 2) * segs
                for (si in 0 until segs) {
                    val n = (si + 1) % segs
                    faces.add(Face3D(lastRow + si, lastRow + n, botIdx, color))
                }
            }
            PrimitiveShape.CYLINDER -> {
                val segs = 8
                val r = size * 0.45f
                val h = size * 0.85f
                val topC = base
                val botC = base + 1
                verts.add(center + Vec3(0f, h, 0f))
                verts.add(center + Vec3(0f, -h, 0f))
                for (i in 0 until segs) {
                    val th = (2.0 * Math.PI * i / segs).toFloat()
                    verts.add(center + Vec3(cos(th) * r, h, sin(th) * r))
                    verts.add(center + Vec3(cos(th) * r, -h, sin(th) * r))
                }
                for (i in 0 until segs) {
                    val n = (i + 1) % segs
                    val t1 = base + 2 + i * 2
                    val b1 = t1 + 1
                    val t2 = base + 2 + n * 2
                    val b2 = t2 + 1
                    faces.add(Face3D(topC, t2, t1, color))
                    faces.add(Face3D(botC, b1, b2, color))
                    addQuad(t1, t2, b2, b1)
                }
            }
            PrimitiveShape.CONE -> {
                val segs = 8
                val r = size * 0.55f
                val h = size * 0.9f
                val apex = base
                val botC = base + 1
                verts.add(center + Vec3(0f, h, 0f))
                verts.add(center + Vec3(0f, -h * 0.6f, 0f))
                for (i in 0 until segs) {
                    val th = (2.0 * Math.PI * i / segs).toFloat()
                    verts.add(center + Vec3(cos(th) * r, -h * 0.6f, sin(th) * r))
                }
                for (i in 0 until segs) {
                    val n = (i + 1) % segs
                    val v1 = base + 2 + i
                    val v2 = base + 2 + n
                    faces.add(Face3D(apex, v2, v1, color))
                    faces.add(Face3D(botC, v1, v2, color))
                }
            }
            PrimitiveShape.RING -> {
                val major = size * 0.72f
                val minor = size * 0.2f
                val uSeg = 10
                val vSeg = 5
                for (u in 0 until uSeg) {
                    val tu = (2.0 * Math.PI * u / uSeg).toFloat()
                    val cu = cos(tu)
                    val su = sin(tu)
                    for (v in 0 until vSeg) {
                        val tv = (2.0 * Math.PI * v / vSeg).toFloat()
                        val r = major + minor * cos(tv)
                        verts.add(center + Vec3(r * cu, minor * sin(tv), r * su))
                    }
                }
                for (u in 0 until uSeg) {
                    val un = (u + 1) % uSeg
                    for (v in 0 until vSeg) {
                        val vn = (v + 1) % vSeg
                        val a = base + u * vSeg + v
                        val b = base + un * vSeg + v
                        val c = base + un * vSeg + vn
                        val d = base + u * vSeg + vn
                        addQuad(a, b, c, d)
                    }
                }
            }
        }
    }

    fun generateBatch(
        shape: PrimitiveShape,
        layout: AtomLayout,
        count: Int,
        existingCount: Int,
        color: Color
    ): List<ScenePartSpec> {
        val list = mutableListOf<ScenePartSpec>()
        val safeCount = count.coerceAtLeast(1)
        val scale = when {
            safeCount >= 40 -> 18f
            safeCount >= 15 -> 24f
            else -> 36f
        }
        val radius = 75f + (existingCount % 80) * 1.4f
        for (i in 0 until safeCount) {
            val idx = existingCount + i
            val pos = when (layout) {
                AtomLayout.ORBIT_RING -> {
                    val angle = (2.0 * Math.PI * i / safeCount).toFloat() + existingCount * 0.15f
                    Vec3(cos(angle) * radius, sin(angle * 2f) * 28f, sin(angle) * radius)
                }
                AtomLayout.DOUBLE_HELIX -> {
                    val strand = if (i % 2 == 0) 1f else -1f
                    val t = i * 0.55f + existingCount * 0.1f
                    Vec3(cos(t) * 68f * strand, (i - safeCount / 2f) * (scale * 0.85f), sin(t) * 68f * strand)
                }
                AtomLayout.CLUSTER -> {
                    val phi = Math.acos(1.0 - 2.0 * ((i + 0.5) / safeCount.coerceAtLeast(1))).toFloat()
                    val theta = (Math.PI * (1.0 + sqrt(5.0)) * idx).toFloat()
                    val r = 38f + (idx % 5) * 26f
                    Vec3(sin(phi) * cos(theta) * r, cos(phi) * r, sin(phi) * sin(theta) * r)
                }
                AtomLayout.GRID -> {
                    val side = kotlin.math.ceil(sqrt(safeCount.toDouble())).toInt().coerceAtLeast(1)
                    val gx = i % side
                    val gz = i / side
                    val step = scale * 1.65f
                    Vec3((gx - side / 2f) * step, ((existingCount / 10) % 4) * scale - 20f, (gz - side / 2f) * step)
                }
                AtomLayout.TOWER -> {
                    Vec3(0f, (i - safeCount / 2f) * (scale * 1.25f) + (existingCount % 5) * 6f, 0f)
                }
            }
            list.add(ScenePartSpec(shape = shape, center = pos, size = scale, color = color))
        }
        return list
    }

    fun buildCombinedMesh(
        basePreset: Model3DMesh?,
        parts: List<ScenePartSpec>,
        title: String
    ): Model3DMesh {
        val verts = mutableListOf<Vec3>()
        val faces = mutableListOf<Face3D>()
        if (basePreset != null) {
            verts.addAll(basePreset.vertices)
            faces.addAll(basePreset.faces)
        }
        parts.forEach { part ->
            appendShape(verts, faces, part.shape, part.center, part.size, part.color)
        }
        val subtitle = if (basePreset != null) {
            "${basePreset.title} + ${parts.size} custom 3D atoms/parts"
        } else {
            "Custom unlimited scene • ${parts.size} 3D atoms/parts (no code limit)"
        }
        return Model3DMesh(
            id = "custom_scene",
            title = title,
            subtitle = subtitle,
            category = "Unlimited Builder",
            vertices = verts,
            faces = faces,
            baseColor = basePreset?.baseColor ?: Color(0xFF38BDF8),
            accentColor = GoldAccent
        )
    }
}

// ============================================================================
// 3D MODEL STUDIO SCREEN COMPOSABLE
// ============================================================================
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun Model3DStudioScreen(
    initialModelId: String = "porsche",
    onBack: () -> Unit,
    onShowToast: (String) -> Unit,
    onShareObj: (modelName: String, objContent: String) -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onBack)

    var currentModelId by remember(initialModelId) { mutableStateOf(initialModelId) }
    var customPrompt by remember { mutableStateOf("") }
    var customParts by remember { mutableStateOf<List<ScenePartSpec>>(emptyList()) }
    var combineWithPreset by remember { mutableStateOf(true) }
    var selectedShape by remember { mutableStateOf(PrimitiveShape.ATOM) }
    var selectedLayout by remember { mutableStateOf(AtomLayout.ORBIT_RING) }
    var selectedColorIdx by remember { mutableStateOf(0) }
    val paletteColors = listOf(
        Color(0xFFFFD54F), Color(0xFF38BDF8), Color(0xFF34D399),
        Color(0xFFA78BFA), Color(0xFFFB7185), Color(0xFFFFFFFF)
    )

    val presetMesh = remember(currentModelId) {
        when (currentModelId) {
            "robot" -> Models3DRepository.createMechRobotModel()
            "drone" -> Models3DRepository.createDroneModel()
            "watch" -> Models3DRepository.createSmartwatchModel()
            "tower" -> Models3DRepository.createHoloTowerModel()
            else -> Models3DRepository.createPorscheModel()
        }
    }

    val currentMesh = remember(presetMesh, customParts, combineWithPreset) {
        if (customParts.isEmpty()) {
            presetMesh
        } else {
            Procedural3DBuilder.buildCombinedMesh(
                basePreset = if (combineWithPreset) presetMesh else null,
                parts = customParts,
                title = if (combineWithPreset) "${presetMesh.title} + ${customParts.size} Atoms" else "Custom Scene (${customParts.size} Atoms)"
            )
        }
    }

    // 3D Camera & Orientation State
    var rotX by remember { mutableFloatStateOf(20f) } // Pitch
    var rotY by remember { mutableFloatStateOf(-35f) } // Yaw
    var zoom by remember { mutableFloatStateOf(1.2f) }
    var isAutoSpin by remember { mutableStateOf(true) }
    var renderStyle by remember { mutableStateOf(RenderStyle.METALLIC) }
    var showWireframeOverlay by remember { mutableStateOf(true) }
    var lightAngle by remember { mutableFloatStateOf(45f) }

    // Auto-spin animation
    val infiniteTransition = rememberInfiniteTransition(label = "3DAutoSpin")
    val animatedYaw by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 16000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "yawAnimation"
    )

    val effectiveRotY = if (isAutoSpin) (rotY + animatedYaw) % 360f else rotY

    val modelOptions = listOf(
        "porsche" to "Porsche 911 GT3",
        "robot" to "Battle Mech",
        "drone" to "FPV Drone",
        "watch" to "Chronograph",
        "tower" to "Cyber Tower"
    )

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // TOP APP BAR
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = onBack,
                modifier = Modifier.testTag("model3d_back_button")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "Back",
                    tint = MaterialTheme.colorScheme.onBackground
                )
            }
            Spacer(Modifier.width(8.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "3D Model Studio",
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Text(
                    text = "Real-time 360° Mesh Engine & .OBJ Export",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            StatusPill(label = "3D GPU", accentColor = GoldAccent)
        }

        // MODEL SELECTOR CHIPS
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            modelOptions.forEach { (id, label) ->
                FilterChip(
                    selected = currentModelId == id,
                    onClick = {
                        currentModelId = id
                        onShowToast("Loaded: $label")
                    },
                    label = { Text(label, fontSize = 12.sp) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = GoldAccent,
                        selectedLabelColor = PureBlack
                    ),
                    modifier = Modifier.testTag("select_model_$id")
                )
            }
        }

        // INTERACTIVE 3D VIEWPORT CANVAS CARD
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = PureBlack,
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(1f)
                .clip(RoundedCornerShape(24.dp))
                .border(1.5.dp, GoldAccent.copy(alpha = 0.5f), RoundedCornerShape(24.dp))
                .testTag("3d_viewport_canvas")
        ) {
            Box(modifier = Modifier.fillMaxSize()) {
                // Interactive 3D Canvas
                Canvas(
                    modifier = Modifier
                        .fillMaxSize()
                        .pointerInput(Unit) {
                            detectTransformGestures { _, pan, gestureZoom, _ ->
                                isAutoSpin = false
                                rotY = (rotY + pan.x * 0.7f) % 360f
                                rotX = (rotX - pan.y * 0.7f).coerceIn(-85f, 85f)
                                zoom = (zoom * gestureZoom).coerceIn(0.5f, 3.0f)
                            }
                        }
                ) {
                    render3DMesh(
                        mesh = currentMesh,
                        rotX = rotX,
                        rotY = effectiveRotY,
                        zoom = zoom,
                        style = renderStyle,
                        showWireframe = showWireframeOverlay,
                        lightAngleDeg = lightAngle
                    )
                }

                // Viewport Overlay Badges
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp)
                        .align(Alignment.TopCenter),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.85f)
                    ) {
                        Text(
                            text = "${customParts.size} Atoms • ${currentMesh.vertices.size} Verts • ${currentMesh.faces.size} Polys",
                            fontSize = 11.sp,
                            color = PureWhite,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }

                    // Reset Angle Button
                    IconButton(
                        onClick = {
                            rotX = 20f
                            rotY = -35f
                            zoom = 1.2f
                            isAutoSpin = true
                            onShowToast("Reset 3D camera to front 3/4 view")
                        },
                        modifier = Modifier.testTag("reset_3d_camera_button")
                    ) {
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.85f), CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Default.Refresh, contentDescription = "Reset Camera", tint = GoldAccent, modifier = Modifier.size(18.dp))
                        }
                    }
                }

                // Interactive drag hint
                Text(
                    text = "Drag to rotate 360° | Pinch to zoom",
                    fontSize = 10.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f),
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(bottom = 10.dp)
                )
            }
        }

        // MODEL INFO CARD
        Surface(
            shape = RoundedCornerShape(18.dp),
            color = MaterialTheme.colorScheme.surface,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text(
                    text = currentMesh.title,
                    style = MaterialTheme.typography.titleMedium,
                    color = GoldAccent
                )
                Text(
                    text = currentMesh.subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        // VIEWPORT CONTROLS (Auto-spin, Shading Mode, Wireframe, Lighting)
        Surface(
            shape = RoundedCornerShape(18.dp),
            color = MaterialTheme.colorScheme.surface,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "3D Viewport Controls",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )

                // Auto-spin toggle & Wireframe toggle
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("360° Auto Orbit", fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurface)
                        Spacer(Modifier.width(8.dp))
                        Switch(
                            checked = isAutoSpin,
                            onCheckedChange = { isAutoSpin = it },
                            colors = SwitchDefaults.colors(checkedThumbColor = GoldAccent)
                        )
                    }

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Wireframe", fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurface)
                        Spacer(Modifier.width(8.dp))
                        Switch(
                            checked = showWireframeOverlay,
                            onCheckedChange = { showWireframeOverlay = it },
                            colors = SwitchDefaults.colors(checkedThumbColor = EmeraldReady)
                        )
                    }
                }

                // Shading style selector
                Text("Shading Shader Style", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    RenderStyle.values().forEach { style ->
                        FilterChip(
                            selected = renderStyle == style,
                            onClick = { renderStyle = style },
                            label = { Text(style.label, fontSize = 11.sp) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = EmeraldReady,
                                selectedLabelColor = PureBlack
                            )
                        )
                    }
                }

                // Studio Light Angle Slider
                Column {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("Studio Light Direction", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text("${lightAngle.toInt()}°", fontSize = 12.sp, color = GoldAccent)
                    }
                    Slider(
                        value = lightAngle,
                        onValueChange = { lightAngle = it },
                        valueRange = 0f..360f,
                        colors = SliderDefaults.colors(thumbColor = GoldAccent, activeTrackColor = GoldAccent)
                    )
                }

                // Zoom Slider
                Column {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("Camera Magnification", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text("${"%.1f".format(zoom)}x", fontSize = 12.sp, color = GoldAccent)
                    }
                    Slider(
                        value = zoom,
                        onValueChange = { zoom = it },
                        valueRange = 0.5f..2.8f,
                        colors = SliderDefaults.colors(thumbColor = GoldAccent, activeTrackColor = GoldAccent)
                    )
                }
            }
        }

        // UNLIMITED 3D ATOM / PART BUILDER (NO HARDCODED ITEM LIMIT)
        Surface(
            shape = RoundedCornerShape(18.dp),
            color = MaterialTheme.colorScheme.surface,
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, GoldAccent.copy(alpha = 0.4f), RoundedCornerShape(18.dp))
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Unlimited 3D Atom Builder",
                        style = MaterialTheme.typography.titleSmall,
                        color = GoldAccent
                    )
                    StatusPill(label = "${customParts.size} PARTS", accentColor = EmeraldReady)
                }
                Text(
                    text = "Add unlimited atoms, rings, cubes, crystals or meshes — combine with presets or build pure custom scenes. Only device RAM limits max scale.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                // Shape selector
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    PrimitiveShape.entries.forEach { sh ->
                        FilterChip(
                            selected = selectedShape == sh,
                            onClick = { selectedShape = sh },
                            label = { Text(sh.label, fontSize = 11.sp) }
                        )
                    }
                }

                // Layout selector
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    AtomLayout.entries.forEach { lay ->
                        FilterChip(
                            selected = selectedLayout == lay,
                            onClick = { selectedLayout = lay },
                            label = { Text(lay.label, fontSize = 11.sp) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = EmeraldReady,
                                selectedLabelColor = PureBlack
                            )
                        )
                    }
                }

                // Color swatch row
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Tint:", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    paletteColors.forEachIndexed { i, col ->
                        Surface(
                            onClick = { selectedColorIdx = i },
                            shape = CircleShape,
                            color = col,
                            modifier = Modifier
                                .size(28.dp)
                                .border(
                                    width = if (selectedColorIdx == i) 2.5.dp else 1.dp,
                                    color = if (selectedColorIdx == i) PureWhite else Color.Transparent,
                                    shape = CircleShape
                                )
                        ) {}
                    }
                }

                // Batch add buttons (unlimited stackable!)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf(1, 5, 10, 25).forEach { count ->
                        Button(
                            onClick = {
                                val batch = Procedural3DBuilder.generateBatch(
                                    shape = selectedShape,
                                    layout = selectedLayout,
                                    count = count,
                                    existingCount = customParts.size,
                                    color = paletteColors[selectedColorIdx]
                                )
                                customParts = customParts + batch
                                onShowToast("Added +$count ${selectedShape.label} (Total: ${customParts.size} parts)")
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = GoldAccent, contentColor = PureBlack),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.weight(1f).testTag("add_atoms_$count")
                        ) {
                            Text("+$count", fontSize = 12.sp)
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Attach to preset", fontSize = 12.sp)
                        Spacer(Modifier.width(6.dp))
                        Switch(
                            checked = combineWithPreset,
                            onCheckedChange = { combineWithPreset = it },
                            colors = SwitchDefaults.colors(checkedThumbColor = GoldAccent)
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = {
                                if (customParts.isNotEmpty()) {
                                    customParts = customParts.dropLast(1)
                                }
                            },
                            shape = RoundedCornerShape(10.dp)
                        ) { Text("Undo", fontSize = 11.sp) }
                        OutlinedButton(
                            onClick = {
                                customParts = emptyList()
                                onShowToast("Cleared custom 3D atoms")
                            },
                            shape = RoundedCornerShape(10.dp)
                        ) { Text("Clear", fontSize = 11.sp) }
                    }
                }
            }
        }

        // AI 3D MODEL GENERATOR PROMPT INPUT
        Surface(
            shape = RoundedCornerShape(18.dp),
            color = MaterialTheme.colorScheme.surface,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "AI 3D Prompt Synthesizer",
                    style = MaterialTheme.typography.titleSmall,
                    color = GoldAccent
                )
                OutlinedTextField(
                    value = customPrompt,
                    onValueChange = { customPrompt = it },
                    placeholder = { Text("e.g., 50 atom helix, 24 cube tower, Porsche, Battle Mech") },
                    shape = RoundedCornerShape(14.dp),
                    colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = GoldAccent),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("ai_3d_prompt_input")
                )
                Button(
                    onClick = {
                        if (customPrompt.isNotBlank()) {
                            val lower = customPrompt.lowercase()
                            val qtyMatch = Regex("""\b(\d{1,3})\b""").find(lower)
                            val qty = qtyMatch?.groupValues?.get(1)?.toIntOrNull()?.coerceIn(1, 150)
                            val shapeMatch = when {
                                lower.contains("atom") || lower.contains("sphere") || lower.contains("ball") -> PrimitiveShape.ATOM
                                lower.contains("cube") || lower.contains("box") -> PrimitiveShape.CUBE
                                lower.contains("pyramid") -> PrimitiveShape.PYRAMID
                                lower.contains("ring") || lower.contains("torus") || lower.contains("orbit") -> PrimitiveShape.RING
                                lower.contains("gem") || lower.contains("crystal") || lower.contains("diamond") -> PrimitiveShape.GEM
                                lower.contains("cone") -> PrimitiveShape.CONE
                                lower.contains("cylinder") || lower.contains("pillar") -> PrimitiveShape.CYLINDER
                                else -> null
                            }
                            if (qty != null && shapeMatch != null) {
                                val layout = when {
                                    lower.contains("helix") || lower.contains("dna") -> AtomLayout.DOUBLE_HELIX
                                    lower.contains("grid") || lower.contains("matrix") -> AtomLayout.GRID
                                    lower.contains("tower") || lower.contains("stack") -> AtomLayout.TOWER
                                    lower.contains("cluster") -> AtomLayout.CLUSTER
                                    else -> AtomLayout.ORBIT_RING
                                }
                                combineWithPreset = lower.contains("porsche") || lower.contains("robot") || lower.contains("drone") || lower.contains("watch")
                                customParts = Procedural3DBuilder.generateBatch(
                                    shape = shapeMatch,
                                    layout = layout,
                                    count = qty,
                                    existingCount = 0,
                                    color = paletteColors[selectedColorIdx]
                                )
                                onShowToast("Generated $qty ${shapeMatch.label} (${layout.label})!")
                            } else {
                                currentModelId = when {
                                    lower.contains("mech") || lower.contains("robot") || lower.contains("bot") -> "robot"
                                    lower.contains("drone") || lower.contains("quad") || lower.contains("uav") -> "drone"
                                    lower.contains("watch") || lower.contains("clock") -> "watch"
                                    lower.contains("tower") || lower.contains("city") -> "tower"
                                    else -> "porsche"
                                }
                                onShowToast("Synthesized 3D Mesh for: $customPrompt")
                            }
                        } else {
                            onShowToast("Please enter a 3D model prompt!")
                        }
                    },
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = GoldAccent, contentColor = PureBlack),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("generate_3d_model_button")
                ) {
                    Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Synthesize 3D Model")
                }
            }
        }

        // EXPORT 3D WAVEFRONT (.OBJ) FILE BUTTON
        Button(
            onClick = {
                val objText = currentMesh.toObjFormat()
                onShareObj(currentMesh.title, objText)
            },
            shape = RoundedCornerShape(14.dp),
            colors = ButtonDefaults.buttonColors(containerColor = PureWhite, contentColor = PureBlack),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("export_3d_obj_button")
        ) {
            Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text("Export 3D Model (.OBJ for Blender & Three.js)")
        }

        Spacer(Modifier.height(20.dp))
    }
}

// ============================================================================
// 3D CANVAS RENDER PIPELINE
// ============================================================================
private fun DrawScope.render3DMesh(
    mesh: Model3DMesh,
    rotX: Float,
    rotY: Float,
    zoom: Float,
    style: RenderStyle,
    showWireframe: Boolean,
    lightAngleDeg: Float
) {
    val cx = size.width / 2f
    val cy = size.height / 2f

    // Euler angles in radians
    val radX = Math.toRadians(rotX.toDouble()).toFloat()
    val radY = Math.toRadians(rotY.toDouble()).toFloat()
    val cosX = cos(radX)
    val sinX = sin(radX)
    val cosY = cos(radY)
    val sinY = sin(radY)

    val lightRad = Math.toRadians(lightAngleDeg.toDouble()).toFloat()
    val lightDir = Vec3(cos(lightRad) * 0.7f, 0.6f, sin(lightRad) * 0.7f).normalize()

    // 1. Transform Vertices
    val transformed = mesh.vertices.map { v ->
        // Yaw around Y
        val x1 = v.x * cosY - v.z * sinY
        val z1 = v.x * sinY + v.z * cosY
        // Pitch around X
        val y2 = v.y * cosX - z1 * sinX
        val z2 = v.y * sinX + z1 * cosX
        Vec3(x1, y2, z2)
    }

    // 2. Perspective Projection to Screen Space (sx, sy)
    val cameraDist = 800f
    val projected = transformed.map { tv ->
        val scale = (cameraDist / (cameraDist + tv.z + 300f)) * zoom
        val sx = cx + tv.x * scale
        val sy = cy - tv.y * scale
        Offset(sx, sy)
    }

    if (style == RenderStyle.STARFIELD) {
        // Draw glowing vertex points
        transformed.forEachIndexed { i, tv ->
            val pt = projected[i]
            val radius = ((tv.z + 200f) / 100f).coerceIn(2f, 8f) * zoom
            drawCircle(color = mesh.accentColor.copy(alpha = 0.85f), radius = radius, center = pt)
            drawCircle(color = PureWhite, radius = radius * 0.4f, center = pt)
        }
        return
    }

    // 3. Sort Faces by Average Depth Z (Painter's Algorithm: farthest drawn first)
    data class DepthFace(val face: Face3D, val avgZ: Float, val normal: Vec3)

    val sortedFaces = mesh.faces.map { f ->
        val vA = transformed[f.a]
        val vB = transformed[f.b]
        val vC = transformed[f.c]
        val avgZ = (vA.z + vB.z + vC.z) / 3f
        val ab = vB - vA
        val ac = vC - vA
        val normal = ab.cross(ac).normalize()
        DepthFace(f, avgZ, normal)
    }.sortedByDescending { it.avgZ }

    // 4. Render Faces (adaptive optimization for high-poly / multi-atom scenes)
    val isHighPoly = sortedFaces.size > 3500
    val path = Path()
    for (df in sortedFaces) {
        val f = df.face
        val pA = projected[f.a]
        val pB = projected[f.b]
        val pC = projected[f.c]

        // Directional Phong/Lambert Diffuse & Specular Shading
        val normal = df.normal
        val diffuse = max(0.18f, normal.dot(lightDir))
        val specGlint = if (isHighPoly) {
            0f
        } else {
            val reflect = (normal * (2f * normal.dot(lightDir))) - lightDir
            val specular = max(0f, reflect.dot(Vec3(0f, 0f, 1f)))
            (specular * specular * specular * specular).coerceIn(0f, 1f) * 0.45f
        }

        val faceBaseColor = f.colorOverride ?: when (style) {
            RenderStyle.METALLIC -> mesh.baseColor
            RenderStyle.CARBON_GOLD -> if (normal.y > 0.3f) GoldAccent else Color(0xFF1E1E1E)
            RenderStyle.CYBER_HOLOGRAM -> Color(0xFF00E5FF)
            RenderStyle.STARFIELD -> mesh.accentColor
        }

        val shadedColor = when (style) {
            RenderStyle.CYBER_HOLOGRAM -> faceBaseColor.copy(alpha = 0.35f)
            else -> {
                val r = (faceBaseColor.red * diffuse + specGlint).coerceIn(0f, 1f)
                val g = (faceBaseColor.green * diffuse + specGlint).coerceIn(0f, 1f)
                val b = (faceBaseColor.blue * diffuse + specGlint).coerceIn(0f, 1f)
                Color(r, g, b, 0.95f)
            }
        }

        path.reset()
        path.moveTo(pA.x, pA.y)
        path.lineTo(pB.x, pB.y)
        path.lineTo(pC.x, pC.y)
        path.close()

        // Draw Solid Face
        drawPath(path = path, color = shadedColor, style = Fill)

        // Draw Wireframe Mesh Line Overlay (skip on ultra high-poly unless explicitly hologram)
        if ((!isHighPoly && showWireframe) || style == RenderStyle.CYBER_HOLOGRAM) {
            val strokeColor = if (style == RenderStyle.CYBER_HOLOGRAM) {
                mesh.accentColor
            } else {
                PureWhite.copy(alpha = 0.28f)
            }
            drawPath(path = path, color = strokeColor, style = Stroke(width = 1.2f))
        }
    }
}
