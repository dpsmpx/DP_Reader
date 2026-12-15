package com.dpsmpx.dpreader

import android.app.Instrumentation
import android.content.Intent
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class DeviceSmokeTest {
    @Test fun launchesMainActivity() {
        val i: Instrumentation = InstrumentationRegistry.getInstrumentation()
        val intent = Intent(i.targetContext, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        val activity = i.startActivitySync(intent)
        try {
            i.waitForIdleSync()
            assertFalse(activity.isFinishing)
            assertNotNull(activity.window.decorView)
        } finally { i.runOnMainSync { activity.finish() } }
    }
}
