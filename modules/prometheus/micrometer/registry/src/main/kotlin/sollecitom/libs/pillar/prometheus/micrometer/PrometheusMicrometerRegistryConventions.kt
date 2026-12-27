package sollecitom.libs.pillar.prometheus.micrometer

import sollecitom.libs.pillar.service.conventions.MonitoringConventions
import io.micrometer.core.instrument.MeterRegistry
import io.micrometer.core.instrument.binder.MeterBinder
import io.micrometer.core.instrument.binder.jvm.*
import io.micrometer.core.instrument.binder.system.DiskSpaceMetrics
import io.micrometer.core.instrument.binder.system.FileDescriptorMetrics
import io.micrometer.core.instrument.binder.system.ProcessorMetrics
import io.micrometer.core.instrument.binder.system.UptimeMetrics
import io.micrometer.java21.instrument.binder.jdk.VirtualThreadMetrics
import io.micrometer.prometheusmetrics.PrometheusConfig
import io.micrometer.prometheusmetrics.PrometheusMeterRegistry
import io.micrometer.prometheusmetrics.PrometheusRenameFilter
import sollecitom.libs.swissknife.core.domain.lifecycle.logShutdown
import sollecitom.libs.swissknife.logger.core.JvmLoggerFactory
import java.io.File

context(monitoringConventions: MonitoringConventions)
fun prometheusMeterRegistry(meterBinders: List<MeterBinder> = standardMicrometerMeterBinders()): PrometheusMeterRegistry {

    val registry = object : PrometheusMeterRegistry(PrometheusConfig.DEFAULT) {
        override fun close() {
            try {
                super.close()
            } finally {
                meterBinders.filterIsInstance<AutoCloseable>().forEach(AutoCloseable::close)
            }
        }
    }
    registry.throwExceptionOnRegistrationFailure().config().meterFilter(PrometheusRenameFilter())
    meterBinders.forEach { it.bindTo(registry) }
    return registry
}

/**
 * Closes this registry, logging under the name of [MeterRegistry] that it's stopping, then that it stopped or failed to stop. A failure is logged and swallowed; cancellation is rethrown.
 * It logs under the interface's name because a registry's own class is often anonymous, as the one [prometheusMeterRegistry] makes is.
 */
suspend fun MeterRegistry.shutdown() = JvmLoggerFactory.logger(MeterRegistry::class.java.name).logShutdown { close() }

context(monitoringConventions: MonitoringConventions)
fun standardMicrometerMeterBinders(): List<MeterBinder> = listOf(
    JvmInfoMetrics(),
    JvmMemoryMetrics(),
    JvmGcMetrics(),
    JvmHeapPressureMetrics(),
    JvmCompilationMetrics(),
    JvmThreadMetrics(),
    VirtualThreadMetrics(),
    ClassLoaderMetrics(),
    DiskSpaceMetrics(File("/tmp/.")),
    FileDescriptorMetrics(),
    ProcessorMetrics(),
    UptimeMetrics(),
)
