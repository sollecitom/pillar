package sollecitom.libs.pillar.web.api.utils.filters

import org.http4k.core.ContentType
import org.http4k.core.Filter
import org.http4k.core.Request
import org.http4k.core.Response
import org.http4k.core.Status
import org.http4k.filter.ServerFilters
import org.http4k.lens.LensFailure
import sollecitom.libs.swissknife.http4k.utils.contentType
import sollecitom.libs.swissknife.logger.core.loggable.Loggable

/**
 * Answers 400 to a request a lens refused, with the lens failures as a plain-text body, and logs the request's method and path, never its query.
 * The failures travel in the body, not in the reason phrase: http4k refuses a reason phrase with a line break, which would turn the 400 into a 500, and HTTP/2 carries no reason phrase at all.
 * A lens failure that means an unsupported content type is still answered 415, as http4k answers it.
 */
val ServerFilters.catchLensFailuresAsBadRequests: Filter get() = CatchLensFailure(LensFailureResponses::badRequest)

private object LensFailureResponses : Loggable() {

    fun badRequest(request: Request, failure: LensFailure): Response {

        val description = failure.failures.joinToString("; ")
        logger.info { "Validation failure while processing a request with method ${request.method} on path '${request.uri.path}'. The error was: '$description'" }
        return Response(Status.BAD_REQUEST).contentType(ContentType.TEXT_PLAIN).body(description)
    }
}
