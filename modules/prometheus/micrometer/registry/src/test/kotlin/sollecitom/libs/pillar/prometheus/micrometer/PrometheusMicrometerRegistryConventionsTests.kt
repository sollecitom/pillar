package sollecitom.libs.pillar.prometheus.micrometer

import assertk.assertThat
import assertk.assertions.contains
import assertk.assertions.isEqualTo
import assertk.assertions.isSuccess
import assertk.assertions.isTrue
import io.micrometer.core.instrument.MeterRegistry
import io.micrometer.core.instrument.binder.MeterBinder
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.junit.jupiter.api.TestInstance.Lifecycle.PER_CLASS
import org.junit.jupiter.api.parallel.Execution
import org.junit.jupiter.api.parallel.ExecutionMode.SAME_THREAD
import sollecitom.libs.pillar.service.conventions.MonitoringConventions
import sollecitom.libs.swissknife.logger.core.JvmLoggerFactory
import sollecitom.libs.swissknife.logger.core.Log
import sollecitom.libs.swissknife.logger.core.LogEntry
import sollecitom.libs.swissknife.logger.core.LoggingLevel.ERROR
import java.util.concurrent.ConcurrentLinkedQueue

// One test at a time, because each reads the log lines every registry writes under the same name.
@Execution(SAME_THREAD)
@TestInstance(PER_CLASS)
class PrometheusMicrometerRegistryConventionsTests : MonitoringConventions {

    private val logs = ConcurrentLinkedQueue<LogEntry>()

    init {
        JvmLoggerFactory.configure {
            val previous = loggingFunction
            loggingFunction = Log { entry ->
                logs += entry
                previous(entry)
            }
        }
    }

    @BeforeEach
    fun forgetEarlierLogs() {

        logs.clear()
    }

    @Test
    fun `closing the registry closes the binders that hold resources`() {

        val binder = CloseableBinder()
        val registry = prometheusMeterRegistry(meterBinders = listOf(binder))

        registry.close()

        assertThat(binder.closed).isTrue()
    }

    @Test
    fun `shutting down the registry`() = runTest {

        val registry = prometheusMeterRegistry(meterBinders = emptyList())

        registry.shutdown()

        val messages = logs.ofMeterRegistries().map(LogEntry::message)
        assertThat(registry.isClosed).isTrue()
        assertThat(messages.first()).contains("Stopping")
        assertThat(messages.last()).contains("Stopped")
    }

    @Test
    fun `shutting down a registry that fails to close`() = runTest {

        val failure = IllegalStateException("Boom")
        val registry = prometheusMeterRegistry(meterBinders = listOf(FailingBinder(failure)))

        val attempt = runCatching { registry.shutdown() }

        val failureLog = logs.ofMeterRegistries().single { it.level == ERROR }
        assertThat(attempt).isSuccess()
        assertThat(failureLog.error).isEqualTo(failure)
        assertThat(failureLog.message).contains("Failed to stop")
    }

    private fun Collection<LogEntry>.ofMeterRegistries() = filter { it.loggerName == MeterRegistry::class.java.name }

    private class CloseableBinder : MeterBinder, AutoCloseable {

        var closed = false

        override fun bindTo(registry: MeterRegistry) {}

        override fun close() {
            closed = true
        }
    }

    private class FailingBinder(private val failure: Exception) : MeterBinder, AutoCloseable {

        override fun bindTo(registry: MeterRegistry) {}

        override fun close() = throw failure
    }
}
