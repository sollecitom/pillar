package sollecitom.libs.pillar.service.container_based.test

import sollecitom.libs.pillar.service.conventions.ContainerBasedTestConventions
import sollecitom.libs.pillar.service.conventions.LoggingConventions
import sollecitom.libs.pillar.service.logging.serviceStartedLogMessage
import org.testcontainers.containers.GenericContainer
import org.testcontainers.containers.wait.strategy.LogMessageWaitStrategy
import org.testcontainers.containers.wait.strategy.Wait

context(containerBasedTestConventions: ContainerBasedTestConventions, loggingConventions: LoggingConventions)
fun <CONTAINER : GenericContainer<CONTAINER>> CONTAINER.waitingForServiceStarted(): CONTAINER = waitingFor(waitForServiceStartedLogMessage())

context(containerBasedTestConventions: ContainerBasedTestConventions, loggingConventions: LoggingConventions)
private fun waitForServiceStartedLogMessage(): LogMessageWaitStrategy = Wait.forLogMessage(".*$serviceStartedLogMessage.*", 1)