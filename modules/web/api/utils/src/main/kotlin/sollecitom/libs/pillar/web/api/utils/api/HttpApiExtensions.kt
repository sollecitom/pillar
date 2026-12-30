package sollecitom.libs.pillar.web.api.utils.api

import io.micrometer.core.instrument.MeterRegistry
import sollecitom.libs.pillar.web.api.utils.filters.StandardHttpFilter
import sollecitom.libs.swissknife.core.domain.lifecycle.ProcessHalter
import sollecitom.libs.swissknife.core.utils.Generators
import sollecitom.libs.swissknife.web.api.domain.endpoint.Endpoint
import sollecitom.libs.swissknife.web.api.utils.api.HttpApiDefinition
import sollecitom.libs.swissknife.web.api.utils.api.HttpDrivingAdapter
import sollecitom.libs.swissknife.web.api.utils.api.mainHttpApi

/** Creates a main HTTP API with standard Acme filters (error handling, metrics, correlation context, gzip), listening and limiting request bodies as [configuration] says, and handing a fatal failure while serving a request to [halter], the process's one halter. */
context(definition: HttpApiDefinition, generator: Generators)
fun mainHttpApi(endpoints: Set<Endpoint>, configuration: HttpDrivingAdapter.Configuration, meterRegistry: MeterRegistry, halter: ProcessHalter) = mainHttpApi(endpoints, configuration.requestedPort, configuration.maximumRequestBodySize, halter, StandardHttpFilter.forRequests(meterRegistry, configuration), StandardHttpFilter.forResponses())
