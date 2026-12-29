package sollecitom.libs.pillar.web.api.gateway

import sollecitom.libs.pillar.web.api.utils.filters.correlation.addInvocationContextToLoggingStack
import sollecitom.libs.pillar.web.api.utils.filters.correlation.parseInvocationContextFromGatewayHeader
import sollecitom.libs.swissknife.core.utils.Generators
import sollecitom.libs.swissknife.kotlin.extensions.time.toJavaClock
import sollecitom.libs.swissknife.jwt.domain.JwtParty
import sollecitom.libs.swissknife.jwt.domain.JwtProcessor
import sollecitom.libs.swissknife.logger.core.loggable.Loggable
import sollecitom.libs.swissknife.web.api.utils.api.HttpApiDefinition
import sollecitom.libs.swissknife.web.api.utils.filters.catchAndLogErrors
import sollecitom.libs.pillar.web.api.utils.filters.correlation.InvocationContextFilters
import io.micrometer.core.instrument.MeterRegistry
import org.http4k.core.*
import org.http4k.core.Status.Companion.BAD_REQUEST
import org.http4k.filter.DebuggingFilters
import org.http4k.filter.MicrometerMetrics
import org.http4k.filter.ServerFilters
import org.http4k.filter.ServerFilters.CatchLensFailure
import org.http4k.filter.inIntelliJOnly
import org.http4k.lens.LensFailure

/** HTTP filter chain for API gateway services. Unlike [StandardHttpFilter], this parses JWT bearer tokens directly from requests to build the invocation context. */
object GatewayHttpFilter : Loggable() {

    /** Builds the request filter chain for the gateway: error catching, metrics, JWT parsing, context forwarding, and logging. */
    context(definition: HttpApiDefinition, generator: Generators)
    fun forRequests(meterRegistry: MeterRegistry, jwtProcessorConfiguration: JwtProcessor.Configuration, issuerForDomain: (String) -> JwtParty): Filter =
        forRequests(meterRegistry, jwtProcessorConfiguration, issuerForDomain, audienceForDomain = { it })

    /** Resolve issuer and audience from trusted configuration. Reject unknown authorities in the resolver. */
    context(definition: HttpApiDefinition, generator: Generators)
    fun forRequests(
        meterRegistry: MeterRegistry,
        jwtProcessorConfiguration: JwtProcessor.Configuration,
        issuerForDomain: (String) -> JwtParty,
        audienceForDomain: (String) -> String
    ): Filter = ServerFilters.catchAndLogErrors
        .then(
            CatchLensFailure { request: Request, lensFailure: LensFailure ->
                val errorDescription = lensFailure.failures.joinToString("; ")
                logger.info { "Validation failure while processing a request with method ${request.method} on path '${request.uri}'. The error was: '$errorDescription'" }
                Response(BAD_REQUEST.description(errorDescription))
            }
        )
        .then(ServerFilters.MicrometerMetrics.RequestTimer(meterRegistry = meterRegistry, clock = generator.clock.toJavaClock()))
        .then(DebuggingFilters.PrintRequestAndResponse().inIntelliJOnly())
        .then(GatewayInvocationContextFilter(
            definition.headerNames, GatewayInvocationContextFilter.defaultCacheExpiry, GatewayInvocationContextFilter.defaultCacheMaximumSize,
            jwtProcessorConfiguration, issuerForDomain, generator, generator, generator, audienceForDomain
        ))
        .then(InvocationContextFilters.parseInvocationContextFromGatewayHeader())
        .then(InvocationContextFilters.addInvocationContextToLoggingStack())

    fun forResponses(): Filter = Filter.NoOp
}