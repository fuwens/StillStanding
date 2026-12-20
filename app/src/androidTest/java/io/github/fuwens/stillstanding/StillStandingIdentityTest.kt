package io.github.fuwens.stillstanding

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class StillStandingIdentityTest {
    @Test fun usesStillStandingPackageName() {
        val app = InstrumentationRegistry.getInstrumentation().targetContext
        assertEquals("io.github.fuwens.stillstanding", app.packageName)
        assertEquals("偏偏不倒", app.getString(R.string.app_name))
    }
}
