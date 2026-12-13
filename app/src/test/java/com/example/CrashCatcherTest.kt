package com.example

import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class CrashCatcherTest {

    @Test
    fun saveCrash_persistsExceptionDetailsAndClearsProperly() {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        CrashCatcher.clearSavedCrash(context)
        assertNull(CrashCatcher.getSavedCrash(context))

        val testException = IllegalStateException("Test crash message for debug crash catcher")
        CrashCatcher.saveCrash(context, testException)

        val saved = CrashCatcher.getSavedCrash(context)
        assertNotNull(saved)
        assertEquals("java.lang.IllegalStateException", saved?.exceptionClass)
        assertEquals("Test crash message for debug crash catcher", saved?.message)
        assertNotNull(saved?.stackTrace)

        CrashCatcher.clearSavedCrash(context)
        assertNull(CrashCatcher.getSavedCrash(context))
    }
}
