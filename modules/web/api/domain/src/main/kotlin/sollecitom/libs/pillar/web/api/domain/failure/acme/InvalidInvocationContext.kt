package sollecitom.libs.pillar.web.api.domain.failure.acme

import org.http4k.core.Status
import sollecitom.libs.swissknife.web.api.domain.failure.HttpFailure
import sollecitom.libs.swissknife.web.api.domain.failure.ReasonName

/** The invocation context is invalid, as read from the [source] it came from. Every fact is the service's own, never what the request held. */
data class InvalidInvocationContext(val source: Source) : HttpFailure.Refused, AcmeReason {

    override val reason get() = NAME
    override val status get() = Status.BAD_REQUEST

    /** Where the service took the invocation context from. */
    sealed interface Source {

        /** The header named [name], which must appear at most [maximumOccurrences] times, as the [encoding] (`base64url`) of a JSON object valid against the published schema at [contentSchema]. */
        data class Header(val name: String, val maximumOccurrences: Int, val encoding: String, val contentSchema: String) : Source {

            init {
                require(name.isNotBlank()) { "A header name can't be blank" }
                require(maximumOccurrences > 0) { "A header must be allowed at least once, but was allowed $maximumOccurrences times" }
            }
        }

        /** The gateway, which builds it from the request's credentials and gateway headers, and refused them. */
        data object Gateway : Source
    }

    companion object {
        val NAME = ReasonName("acme.invalid-invocation-context")
    }
}

/** Makes an [InvalidInvocationContext]. */
fun HttpFailure.Refused.Companion.invalidInvocationContext(source: InvalidInvocationContext.Source): InvalidInvocationContext = InvalidInvocationContext(source)
