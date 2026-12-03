package com.upigo.app

import app.cash.turbine.test
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

class UpigoBootstrapSanityTest {

    @Test
    fun `coroutines and turbine test pipeline emits expected value`() = runTest {
        flowOf("UPIGo-Phase1-Ready").test {
            assertEquals("UPIGo-Phase1-Ready", awaitItem())
            awaitComplete()
        }
    }

    @Test
    fun `mockk stubbing and verification execute cleanly on JVM`() {
        val statusProvider = mockk<BootstrapStatusProvider>()
        every { statusProvider.phaseName() } returns "Fase 1"

        val result = statusProvider.phaseName()

        assertEquals("Fase 1", result)
        verify(exactly = 1) { statusProvider.phaseName() }
    }

    interface BootstrapStatusProvider {
        fun phaseName(): String
    }
}
