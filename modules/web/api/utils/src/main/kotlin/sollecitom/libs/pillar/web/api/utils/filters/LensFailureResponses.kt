package sollecitom.libs.pillar.web.api.utils.filters

import org.http4k.core.Filter
import org.http4k.core.Request
import org.http4k.core.Response
import org.http4k.core.Status
import org.http4k.filter.ServerFilters
import org.http4k.lens.LensFailure
import sollecitom.libs.swissknife.kotlin.failure.policy.description
import sollecitom.libs.swissknife.logger.core.loggable.Loggable

/**
 * Answers 400 to a request a lens refused, with the lens failures as a plain-text body, and logs the request's method and path, never its query.
 * The failures travel in the body, as every [plainTextRefusal] does, not in the reason phrase. They name only the lenses' own metadata (location, name, expected type); the cause, such as a schema failure repeating what the body held, is logged.
 * A lens failure that means an unsupported content type is still answered 415, as http4k answers it.
 */
val ServerFilters.catchLensFailuresAsBadRequests: Filter get() = CatchLensFailure(LensFailureResponses::badRequest)

private object LensFailureResponses : Loggable() {

    fun badRequest(request: Request, failure: LensFailure): Response {

        val description = failure.failures.joinToString("; ")
        logger.info { "Validation failure while processing a request with method ${request.method} on path '${request.uri.path}'. The error was: '$description', caused by: ${failure.cause?.description() ?: "no cause"}" }
        return Response.plainTextRefusal(Status.BAD_REQUEST, description)
    }
}
