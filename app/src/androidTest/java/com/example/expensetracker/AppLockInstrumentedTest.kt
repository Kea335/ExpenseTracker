package com.example.expensetracker

import android.content.Context
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.example.expensetracker.data.security.AppLock
import com.example.expensetracker.data.security.PinCheck
import com.example.expensetracker.data.security.RelockAfter
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/** Runs on a device because AppLock stores its data in SharedPreferences (Base64 is Android-only). */
@RunWith(AndroidJUnit4::class)
class AppLockInstrumentedTest {

    private val context: Context = InstrumentationRegistry.getInstrumentation().targetContext

    private fun clear() = context.getSharedPreferences("zenith_security", Context.MODE_PRIVATE).edit().clear().commit()

    @Before fun setUp() { clear() }

    @After fun tearDown() { clear() }

    @Test
    fun noPinMeansUnlocked() {
        val lock = AppLock(context)
        assertFalse(lock.state.value.enabled)
        assertFalse(lock.state.value.locked)
    }

    @Test
    fun pinSurvivesRestartAndIsNotStoredInPlainText() = runBlocking {
        AppLock(context).setPin("2580")
        val stored = context.getSharedPreferences("zenith_security", Context.MODE_PRIVATE).all.values.joinToString()
        assertFalse(stored.contains("2580"))

        val restarted = AppLock(context) // a new process starts locked
        assertTrue(restarted.state.value.locked)
        assertTrue(restarted.unlockWithPin("1111") is PinCheck.Wrong)
        assertTrue(restarted.state.value.locked)
        assertEquals(PinCheck.Correct, restarted.unlockWithPin("2580"))
        assertFalse(restarted.state.value.locked)
    }

    @Test
    fun relocksOnlyAfterTheChosenTime() = runBlocking {
        val lock = AppLock(context)
        lock.setPin("2580")
        lock.setRelockAfter(RelockAfter.ONE_MINUTE)

        lock.onAppBackgrounded(now = 1_000)
        lock.onAppForegrounded(now = 30_000)
        assertFalse("30 s away must not lock", lock.state.value.locked)

        lock.onAppBackgrounded(now = 100_000)
        lock.onAppForegrounded(now = 161_000)
        assertTrue("61 s away must lock", lock.state.value.locked)

        lock.unlockWithBiometric()
        lock.setRelockAfter(RelockAfter.IMMEDIATELY)
        lock.onAppBackgrounded(now = 200_000)
        lock.onAppForegrounded(now = 200_000)
        assertTrue(lock.state.value.locked)
    }

    @Test
    fun fiveWrongPinsLockOutEvenTheRightPin() = runBlocking {
        val lock = AppLock(context)
        lock.setPin("2580")
        val left = (1..4).map { (lock.checkPin("0000") as PinCheck.Wrong).attemptsLeft }
        assertEquals(listOf(4, 3, 2, 1), left)

        val fifth = lock.checkPin("0000")
        assertTrue(fifth is PinCheck.LockedOut)
        val waitMs = (fifth as PinCheck.LockedOut).untilMillis - System.currentTimeMillis()
        assertTrue("first lockout is about 30 s, was $waitMs", waitMs in 25_000..30_000)

        assertTrue("the right PIN is refused during a lockout", lock.checkPin("2580") is PinCheck.LockedOut)
        assertTrue("restarting the app does not reset it", AppLock(context).checkPin("2580") is PinCheck.LockedOut)
    }

    @Test
    fun theRightPinResetsTheFailureCount() = runBlocking {
        val lock = AppLock(context)
        lock.setPin("2580")
        repeat(3) { lock.checkPin("0000") }
        assertEquals(PinCheck.Correct, lock.checkPin("2580"))
        assertEquals(PinCheck.Wrong(attemptsLeft = 4), lock.checkPin("0000"))
    }

    @Test
    fun disablingForgetsThePin() = runBlocking {
        val lock = AppLock(context)
        lock.setPin("2580")
        lock.setBiometricEnabled(true)
        lock.disable()
        assertFalse(lock.state.value.enabled)
        assertFalse(lock.state.value.biometricEnabled)
        assertFalse(AppLock(context).state.value.locked)
    }
}
