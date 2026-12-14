package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.data.TargetRepository
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

    @Test
    fun `app name and preset target drawables resolve cleanly`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        assertEquals("Coin Auto Farm", context.getString(R.string.app_name))

        val presets = TargetRepository.defaultPresets()
        assertEquals(4, presets.size)
        presets.forEach { preset ->
            val resId = context.resources.getIdentifier(
                preset.drawableName,
                "drawable",
                context.packageName
            )
            assert(resId != 0) { "Missing drawable for ${preset.name}" }
            assertNotNull(context.getDrawable(resId))
        }
    }
}
