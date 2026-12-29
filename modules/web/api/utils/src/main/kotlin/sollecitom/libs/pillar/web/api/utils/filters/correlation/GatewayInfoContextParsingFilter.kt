package sollecitom.libs.pillar.web.api.utils.filters.correlation

import sollecitom.libs.pillar.web.api.utils.INVOCATION_CONTEXT_HEADER_ENCODING
import sollecitom.libs.pillar.web.api.utils.fromHeaderValue
import sollecitom.libs.swissknife.core.utils.Generators
import sollecitom.libs.swissknife.kotlin.failure.policy.catchingFailures
import sollecitom.libs.swissknife.kotlin.failure.policy.description
import sollecitom.libs.swissknife.logger.core.loggable.Loggable
import sollecitom.libs.swissknife.correlation.core.domain.access.Access
import sollecitom.libs.swissknife.correlation.core.domain.context.InvocationContext
import sollecitom.libs.swissknife.correlation.core.domain.context.forked
import sollecitom.libs.swissknife.web.api.utils.api.HttpApiDefinition
import sollecitom.libs.swissknife.web.api.utils.headers.HttpHeaderNames
import org.http4k.core.*
import sollecitom.libs.pillar.web.api.domain.failure.acme.InvalidInvocationContext
import sollecitom.libs.pillar.web.api.domain.failure.acme.invalidInvocationContext
import sollecitom.libs.pillar.web.api.utils.acmeFailure
import sollecitom.libs.swissknife.web.api.domain.failure.HttpFailure
import sollecitom.libs.swissknife.web.api.utils.filters.correlation.InvocationContextKeys

/** Creates a filter that parses the invocation context from a gateway-forwarded header and forks it for the current invocation. */
context(generator: Generators)
fun InvocationContextFilters.parseInvocationContextFromGatewayHeader(headerNames: HttpHeaderNames.Correlation): Filter = GatewayInfoContextParsingFilter(InvocationContextKeys.key, headerNames, generator)

/** Creates a filter that parses the invocation context from a gateway-forwarded header, using the API definition's header names. */
context(definition: HttpApiDefinition, generator: Generators)
fun InvocationContextFilters.parseInvocationContextFromGatewayHeader(): Filter = parseInvocationContextFromGatewayHeader(definition.headerNames.correlation)

internal class GatewayInfoContextParsingFilter(private val key: InvocationContextKeys.Key, private val headerNames: HttpHeaderNames.Correlation, generators: Generators) : Filter, Generators by generators {

    override fun invoke(next: HttpHandler) = { request: Request ->

        catchingFailures { invocationContext(request, headerNames)?.forked() }.fold(onSuccess = { context -> request.with(context).let(next) }, onFailure = { cause -> refusal(request, cause) })
    }

    private fun Request.with(context: InvocationContext<*>?): Request = when (context) {
        null -> with(key.optional of null)
        else -> with(key.mandatory of context, key.optional of context)
    }

    // The cause can repeat what the header held, such as a key or value the schema refused, so it goes to the log and the client gets the reason and the header's requirements, all the service's own.
    private fun refusal(request: Request, cause: Throwable): Response {

        logger.info { "Refused the invocation context of a request with method ${request.method} on path '${request.uri.path}': ${cause.description()}" }
        return Response.acmeFailure(HttpFailure.Refused.invalidInvocationContext(source = InvalidInvocationContext.Source.Header(name = headerNames.invocationContext, maximumOccurrences = MAXIMUM_OCCURRENCES, encoding = INVOCATION_CONTEXT_HEADER_ENCODING, contentSchema = INVOCATION_CONTEXT_SCHEMA)))
    }

    private fun invocationContext(request: Request, headerNames: HttpHeaderNames.Correlation): InvocationContext<Access>? {

        val rawValue = request.rawInvocationContextValue(headerNames) ?: return null
        return catchingFailures { InvocationContext.fromHeaderValue(rawValue) }.getOrElse { cause -> error("Invalid value for header ${headerNames.invocationContext}, which must be the $INVOCATION_CONTEXT_HEADER_ENCODING encoding of an invocation context JSON object. ${cause.description()}") }
    }

    private fun Request.rawInvocationContextValue(headerNames: HttpHeaderNames.Correlation): String? {

        val invocationContextValues = headerValues(headerNames.invocationContext)
        check(invocationContextValues.size <= MAXIMUM_OCCURRENCES) { "Too many values for header ${headerNames.invocationContext}. At most $MAXIMUM_OCCURRENCES allowed." }
        return invocationContextValues.singleOrNull().takeUnless { it.isNullOrBlank() }
    }

    companion object : Loggable() {
        // How many times the header may appear, enforced by the parsing and named by the refusal, so the two can't drift.
        private const val MAXIMUM_OCCURRENCES = 1

        // The catalogue's schema for the header's content, so a client knows what it must hold.
        private const val INVOCATION_CONTEXT_SCHEMA = "/json/schemas/acme/common/correlation/context/InvocationContext.json"
    }
}
