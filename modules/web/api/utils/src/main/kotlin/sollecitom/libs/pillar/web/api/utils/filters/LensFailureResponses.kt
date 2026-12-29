package sollecitom.libs.pillar.web.api.utils.filters

import org.http4k.core.Filter
import org.http4k.core.HttpHandler
import org.http4k.core.Request
import org.http4k.core.RequestContext
import org.http4k.core.Response
import org.http4k.filter.ServerFilters
import org.http4k.lens.Failure
import org.http4k.lens.LensFailure
import sollecitom.libs.pillar.web.api.utils.acmeFailure
import sollecitom.libs.swissknife.kotlin.failure.policy.description
import sollecitom.libs.swissknife.logger.core.loggable.Loggable
import sollecitom.libs.swissknife.web.api.domain.failure.HttpFailure
import sollecitom.libs.swissknife.web.api.domain.failure.http.InvalidRequest
import sollecitom.libs.swissknife.web.api.domain.failure.http.invalidRequest
import sollecitom.libs.swissknife.web.api.domain.failure.http.unsupportedMediaType

/**
 * Answers a request a lens refused, and logs the request's method and path, never its query: 415 (`http.unsupported-media-type`) when a lens can't accept its content type, otherwise 400 (`http.invalid-request`) with each lens failure.
 * The failures name only the lenses' own metadata (location, name, expected type, and whether the part was missing or invalid); the cause, such as a schema failure repeating what the body held, is logged.
 * It replaces http4k's `CatchLensFailure`, which answers an unsupported content type with an empty 415 before its failure function runs. Like it, it lets a lens failure about a response, or about the request's context rather than the request, propagate: those are the server's own failures.
 */
val ServerFilters.catchLensFailuresAsBadRequests: Filter get() = LensFailureResponses

private object LensFailureResponses : Filter, Loggable() {

    // http4k's own CatchLensFailure still lets a failure about the deprecated RequestContext propagate, so this does too.
    @Suppress("DEPRECATION")
    override fun invoke(next: HttpHandler): HttpHandler = { request ->
        try {
            next(request)
        } catch (failure: LensFailure) {
            if (failure.target is Response || failure.target is RequestContext) throw failure
            refusal(request, failure)
        }
    }

    private fun refusal(request: Request, failure: LensFailure): Response {

        val description = failure.failures.joinToString("; ")
        logger.info { "Validation failure while processing a request with method ${request.method} on path '${request.uri.path}'. The error was: '$description', caused by: ${failure.cause?.description() ?: "no cause"}" }
        return when (failure.overall()) {
            Failure.Type.Unsupported -> Response.acmeFailure(HttpFailure.Refused.unsupportedMediaType)
            else -> Response.acmeFailure(HttpFailure.Refused.invalidRequest(failures = failure.failures.map { it.invalidRequestFailure() }))
        }
    }

    // An unsupported failure only travels with another one in a failure answered 415, so every failure here is missing or invalid.
    private fun Failure.invalidRequestFailure() = InvalidRequest.Failure(location = meta.location, name = meta.name, expected = meta.paramMeta.description, problem = if (type == Failure.Type.Missing) InvalidRequest.Failure.Problem.Missing else InvalidRequest.Failure.Problem.Invalid)
}
