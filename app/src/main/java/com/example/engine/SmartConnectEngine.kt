package com.example.engine

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri

/**
 * Smart Connect Engine — bridges Goldy with Termux, Blender Desktop, VS Code, and Linux Terminal environments.
 * - Termux: Sends shell commands and Python scripts via Termux official broadcast intent (`com.termux.RUN_COMMAND`).
 * - Blender: Generates professional Python automation scripts (`bpy`) to import 3D scenes & models into desktop Blender.
 * - VS Code: Opens workspace code via URI scheme (`vscode://file/...`).
 */
object SmartConnectEngine {

    const val TERMUX_PACKAGE = "com.termux"
    const val TERMUX_RUN_COMMAND_ACTION = "com.termux.RUN_COMMAND"

    fun isTermuxInstalled(context: Context): Boolean {
        return runCatching {
            val pm = context.packageManager
            if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.TIRAMISU) {
                pm.getPackageInfo(TERMUX_PACKAGE, PackageManager.PackageInfoFlags.of(0))
            } else {
                @Suppress("DEPRECATION")
                pm.getPackageInfo(TERMUX_PACKAGE, 0)
            }
            true
        }.getOrDefault(false)
    }

    /**
     * Sends a command or python script to Termux via official `com.termux.RUN_COMMAND` intent.
     */
    fun sendCommandToTermux(context: Context, shellCommand: String): Boolean {
        return runCatching {
            val intent = Intent().apply {
                action = TERMUX_RUN_COMMAND_ACTION
                setClassName(TERMUX_PACKAGE, "com.termux.app.RunCommandService")
                putExtra("com.termux.RUN_COMMAND_PATH", "/data/data/com.termux/files/usr/bin/bash")
                putExtra("com.termux.RUN_COMMAND_ARGUMENTS", arrayOf("-c", shellCommand))
                putExtra("com.termux.RUN_COMMAND_WORKDIR", "/data/data/com.termux/files/home")
                putExtra("com.termux.RUN_COMMAND_BACKGROUND", false)
            }
            if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O) {
                context.startForegroundService(intent)
            } else {
                context.startService(intent)
            }
            true
        }.getOrDefault(false)
    }

    /**
     * Generates a Python `bpy` script to import Goldy 3D models into desktop Blender.
     */
    fun generateBlenderPythonScript(modelName: String, objContent: String): String {
        return """
# ==========================================================
# Goldy Smart Connect • Blender Python Automation Script
# Model: $modelName
# Run inside Blender Scripting tab or via CLI: blender --python import_goldy.py
# ==========================================================
import bpy
import os

print("--- Importing Goldy 3D Model: $modelName ---")

# Clear existing default cube if requested
# bpy.ops.object.select_all(action='SELECT')
# bpy.ops.object.delete()

# Create temp .obj file path
obj_data = '''$objContent'''
temp_path = os.path.expanduser("~/Documents/goldy_${modelName.lowercase().replace(Regex("[^a-z0-9_]"), "_")}.obj")

with open(temp_path, "w", encoding="utf-8") as f:
    f.write(obj_data)

# Import Wavefront .OBJ into Blender scene
bpy.ops.import_scene.obj(filepath=temp_path)

print("--- Success! Imported $modelName into Blender ---")
        """.trimIndent()
    }

    /**
     * Termux one-liner setup scripts for developers.
     */
    fun getTermuxSetupCommands(): List<Pair<String, String>> = listOf(
        "Update & Python 3" to "pkg update -y && pkg install python python-pip git -y",
        "Install Blender CLI" to "pkg install blender -y || echo 'Use proot-distro for Ubuntu/Blender desktop'",
        "Setup Node.js & Web" to "pkg install nodejs npm git -y",
        "Clone / Start Server" to "python3 -m http.server 8080"
    )
}
