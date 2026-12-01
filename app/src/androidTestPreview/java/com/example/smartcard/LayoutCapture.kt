package com.example.smartcard

import android.graphics.Bitmap
import androidx.test.core.app.ActivityScenario
import androidx.test.platform.app.InstrumentationRegistry
import java.io.File

/** Optional screenshots from the same exercised layouts; no inputs or credentials are exported. */
internal object LayoutCapture {
    fun capture(scenario: ActivityScenario<MainActivity>, name: String) {
        if (InstrumentationRegistry.getArguments().getString("capture_layouts") != "true") return
        InstrumentationRegistry.getInstrumentation().waitForIdleSync()
        lateinit var directory: File
        scenario.onActivity { directory = File(it.getExternalFilesDir(null), "layout-previews").apply { mkdirs() } }
        val image = InstrumentationRegistry.getInstrumentation().uiAutomation.takeScreenshot() ?: return
        File(directory, "$name.png").outputStream().use { image.compress(Bitmap.CompressFormat.PNG, 100, it) }
        image.recycle()
    }
}
