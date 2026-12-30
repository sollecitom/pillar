package sollecitom.libs.pillar.web.api.utils.api

import io.micrometer.core.instrument.MeterRegistry
import sollecitom.libs.swissknife.configuration.domain.Environment
import sollecitom.libs.swissknife.core.domain.lifecycle.ProcessHalter
import org.http4k.core.Request
import sollecitom.libs.swissknife.core.domain.networking.Port
import sollecitom.libs.swissknife.core.utils.Generators
import sollecitom.libs.swissknife.logger.core.loggable.Loggable
import sollecitom.libs.swissknife.web.api.domain.endpoint.Endpoint
import sollecitom.libs.swissknife.web.api.utils.api.HttpApiDefinition
import sollecitom.libs.swissknife.web.api.utils.api.HttpDrivingAdapter

/** HTTP driving adapter that hosts a set of [Endpoint]s with standard filters, metrics, and correlation context propagation; a fatal failure while serving a request goes to [halter], the process's one halter. */
class EndpointHttpDrivingAdapter internal constructor(private val endpoints: Set<Endpoint>, private val configuration: HttpDrivingAdapter.Configuration, private val meterRegistry: MeterRegistry, private val halter: ProcessHalter, private val generators: Generators, httpApiDefinition: HttpApiDefinition) : HttpDrivingAdapter, Generators by generators, HttpApiDefinition by httpApiDefinition {

    internal constructor(endpoints: Set<Endpoint>, environment: Environment, meterRegistry: MeterRegistry, halter: ProcessHalter, generators: Generators, httpApiDefinition: HttpApiDefinition) : this(endpoints, HttpDrivingAdapter.Configuration.from(environment), meterRegistry, halter, generators, httpApiDefinition)

    private val api = mainHttpApi()
    override val port: Port get() = api.port

    override fun invoke(request: Request) = api(request)

    override suspend fun start() {

        api.start()
        logger.info { "Started on port ${api.port.value}" }
    }

    override suspend fun stop() {

        api.stop()
    }

    private fun mainHttpApi() = mainHttpApi(endpoints = endpoints, configuration = configuration, meterRegistry = meterRegistry, halter = halter)

    companion object : Loggable()
}

/** Creates an [EndpointHttpDrivingAdapter] from environment configuration with context parameters for data generation and API definition, handing a fatal failure while serving a request to [halter], the process's one halter. */
context(generator: Generators, definition: HttpApiDefinition)
fun EndpointHttpDrivingAdapter.Companion.create(endpoints: Set<Endpoint>, environment: Environment, meterRegistry: MeterRegistry, halter: ProcessHalter) = EndpointHttpDrivingAdapter(endpoints, environment, meterRegistry, halter, generator, definition)

/** Creates an [EndpointHttpDrivingAdapter] from explicit configuration with context parameters for data generation and API definition, handing a fatal failure while serving a request to [halter]; a test passes a recording halter. */
context(generator: Generators, definition: HttpApiDefinition)
fun EndpointHttpDrivingAdapter.Companion.create(endpoints: Set<Endpoint>, configuration: HttpDrivingAdapter.Configuration, meterRegistry: MeterRegistry, halter: ProcessHalter) = EndpointHttpDrivingAdapter(endpoints, configuration, meterRegistry, halter, generator, definition)
