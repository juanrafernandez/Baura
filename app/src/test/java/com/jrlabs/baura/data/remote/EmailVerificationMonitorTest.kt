package com.jrlabs.baura.data.remote

import com.google.common.truth.Truth.assertThat
import com.google.firebase.crashlytics.FirebaseCrashlytics
import io.mockk.every
import io.mockk.mockk
import io.mockk.mockkStatic
import io.mockk.unmockkStatic
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Before
import org.junit.Test

class EmailVerificationMonitorTest {

    private val dispatcher = StandardTestDispatcher()
    private var checks = 0
    private var result = true
    private var gate: CompletableDeferred<Unit>? = null
    private var fail = false

    private val monitor = EmailVerificationMonitor(
        check = {
            checks++
            gate?.await()
            if (fail) error("sin red")
            result
        },
        dispatcher = dispatcher
    )

    @Before
    fun stubCrashlytics() {
        mockkStatic(FirebaseCrashlytics::class)
        every { FirebaseCrashlytics.getInstance() } returns mockk(relaxed = true)
    }

    @After
    fun unstubCrashlytics() = unmockkStatic(FirebaseCrashlytics::class)

    @Test
    fun `the check runs without opening Settings and updates the notice`() = runTest(dispatcher) {
        // Arranque con sesión: email sin confirmar
        monitor.requestRefresh()
        advanceUntilIdle()
        assertThat(monitor.pending.value).isTrue()

        // El usuario confirma en el correo y vuelve a la app: la comprobación (que anota emailVerified) corre
        result = false
        monitor.requestRefresh()
        advanceUntilIdle()
        assertThat(monitor.pending.value).isFalse()
        assertThat(checks).isEqualTo(2)
    }

    @Test
    fun `launch and foreground arriving together run a single check`() = runTest(dispatcher) {
        gate = CompletableDeferred()
        monitor.requestRefresh()
        monitor.requestRefresh()
        advanceUntilIdle()
        gate!!.complete(Unit)
        advanceUntilIdle()

        assertThat(checks).isEqualTo(1)
        assertThat(monitor.pending.value).isTrue()
    }

    @Test
    fun `a failed check keeps the last state and does not block the next one`() = runTest(dispatcher) {
        monitor.requestRefresh()
        advanceUntilIdle()
        fail = true
        monitor.requestRefresh()
        advanceUntilIdle()
        assertThat(monitor.pending.value).isTrue()

        fail = false
        result = false
        monitor.requestRefresh()
        advanceUntilIdle()
        assertThat(monitor.pending.value).isFalse()
        assertThat(checks).isEqualTo(3)
    }

    @Test
    fun `logging out clears the notice of the previous user`() = runTest(dispatcher) {
        monitor.requestRefresh()
        advanceUntilIdle()
        monitor.reset()
        assertThat(monitor.pending.value).isFalse()
    }
}
