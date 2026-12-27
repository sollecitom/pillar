package sollecitom.libs.pillar.service.logging

import assertk.assertThat
import assertk.assertions.contains
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.junit.jupiter.api.TestInstance.Lifecycle.PER_CLASS
import sollecitom.libs.pillar.service.conventions.LoggingConventions
import sollecitom.libs.swissknife.core.domain.text.Name
import sollecitom.libs.swissknife.core.test.utils.testProvider
import sollecitom.libs.swissknife.core.test.utils.text.random
import sollecitom.libs.swissknife.core.utils.Generators
import sollecitom.libs.swissknife.logger.core.loggable.Loggable
import sollecitom.libs.swissknife.logger.test.utils.withCapturedLogsOf
import sollecitom.libs.swissknife.service.domain.ServiceInfo
import sollecitom.libs.swissknife.service.domain.withName

@TestInstance(PER_CLASS)
class ServiceLoggingConventionsTests : LoggingConventions, Generators by Generators.testProvider {

    @Test
    fun `logging that a service instance started`() {

        val service = ExampleService(identity = ServiceInfo.withName(Name.random()))

        val (_, logs) = withCapturedLogsOf(ExampleService) { service.start() }

        val line = assertThat(logs.single().message)
        line.contains(serviceStartedLogMessage)
        line.contains(service.name.value)
        line.contains(service.instanceId.stringValue)
    }

    @Test
    fun `logging that a service instance stopped`() {

        val service = ExampleService(identity = ServiceInfo.withName(Name.random()))

        val (_, logs) = withCapturedLogsOf(ExampleService) { service.stop() }

        val line = assertThat(logs.single().message)
        line.contains(serviceStoppedLogMessage)
        line.contains(service.name.value)
        line.contains(service.instanceId.stringValue)
    }

    // Shaped as a service is: its identity by delegation, its conventions, and its own logger.
    private class ExampleService(identity: ServiceInfo) : ServiceInfo by identity, LoggingConventions {

        fun start() = logServiceStarted()

        fun stop() = logServiceStopped()

        companion object : Loggable()
    }
}
