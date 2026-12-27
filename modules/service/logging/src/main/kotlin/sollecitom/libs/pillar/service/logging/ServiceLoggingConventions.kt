package sollecitom.libs.pillar.service.logging

import sollecitom.libs.pillar.service.conventions.LoggingConventions
import sollecitom.libs.swissknife.logger.core.loggable.Loggable
import sollecitom.libs.swissknife.service.domain.ServiceInfo
import sollecitom.libs.swissknife.service.domain.description

private const val SERVICE_STARTED_LOG_MESSAGE = "--Service started--"
private const val SERVICE_STOPPED_LOG_MESSAGE = "--Service stopped--"

/** Standard log message emitted when a service starts. */
context(loggingConventions: LoggingConventions)
val serviceStartedLogMessage: String
    get() = SERVICE_STARTED_LOG_MESSAGE

/** Standard log message emitted when a service stops. */
context(loggingConventions: LoggingConventions)
val serviceStoppedLogMessage: String
    get() = SERVICE_STOPPED_LOG_MESSAGE

/** Logs the standard service-started message at INFO level, naming the service and the instance that started. */
context(loggingConventions: LoggingConventions, service: ServiceInfo)
fun Loggable.logServiceStarted() = logger.info { "$serviceStartedLogMessage ${service.description}" }

/** Logs the standard service-stopped message at INFO level, naming the service and the instance that stopped. */
context(loggingConventions: LoggingConventions, service: ServiceInfo)
fun Loggable.logServiceStopped() = logger.info { "$serviceStoppedLogMessage ${service.description}" }
