package sollecitom.libs.pillar.web.api.utils.filters

import io.micrometer.core.instrument.MeterRegistry
import org.http4k.core.Filter
import org.http4k.core.then
import org.http4k.filter.DebuggingFilters
import org.http4k.filter.MicrometerMetrics
import org.http4k.filter.ResponseFilters
import org.http4k.filter.ServerFilters
import org.http4k.filter.inIntelliJOnly
import sollecitom.libs.swissknife.core.utils.Generators
import sollecitom.libs.swissknife.kotlin.extensions.time.toJavaClock
import sollecitom.libs.swissknife.http4k.utils.AddContentLength
import sollecitom.libs.swissknife.web.api.utils.api.HttpApiDefinition
import sollecitom.libs.swissknife.web.api.utils.api.HttpDrivingAdapter
import sollecitom.libs.swissknife.web.api.utils.filters.catchAndLogErrors
import sollecitom.libs.pillar.web.api.utils.filters.correlation.InvocationContextFilters
import sollecitom.libs.pillar.web.api.utils.filters.correlation.addInvocationContextToLoggingStack
import sollecitom.libs.pillar.web.api.utils.filters.correlation.parseInvocationContextFromGatewayHeader

/** Standard HTTP filter chain for backend services behind a gateway. Includes error handling, metrics, decompression, correlation context parsing, and logging. */
object StandardHttpFilter {

    /**
     * Builds the request filter chain: error catching, lens validation, Micrometer metrics, gzip decompression, invocation context parsing, and logging context.
     * A gzipped body is decompressed whole before any handler reads it: one that decompresses to more than the [configuration]'s maximum request body size is answered 413 (`http.request-body-too-large`), as an uncompressed body that size is before this chain runs, and one that isn't gzip is answered 400 (`http.request-body-not-gzip`).
     * Every refusal is an `application/problem+json` failure: a lens failure 400 (`http.invalid-request`) or 415 (`http.unsupported-media-type`), an invalid invocation context 400 (`acme.invalid-invocation-context`), and a failure while handling 500 (`http.server-failed`).
     */
    context(definition: HttpApiDefinition, generator: Generators)
    fun forRequests(meterRegistry: MeterRegistry, configuration: HttpDrivingAdapter.Configuration): Filter = ServerFilters.catchAndLogErrors
        .then(ServerFilters.catchLensFailuresAsBadRequests)
        .then(ServerFilters.MicrometerMetrics.RequestTimer(meterRegistry = meterRegistry, clock = generator.clock.toJavaClock()))
        .then(GunZipWithinLimit(maximumSize = configuration.maximumRequestBodySize))
        .then(DebuggingFilters.PrintRequestAndResponse().inIntelliJOnly())
        .then(InvocationContextFilters.parseInvocationContextFromGatewayHeader())
        .then(InvocationContextFilters.addInvocationContextToLoggingStack())

    /** Builds the response filter chain: GZip compression and Content-Length header. */
    fun forResponses(): Filter = ResponseFilters.GZip().then(
        ResponseFilters.AddContentLength
    )
}