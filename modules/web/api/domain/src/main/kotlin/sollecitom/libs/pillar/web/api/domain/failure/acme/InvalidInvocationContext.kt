package sollecitom.libs.pillar.web.api.domain.failure.acme

import org.http4k.core.Status
import sollecitom.libs.swissknife.web.api.domain.failure.HttpFailure
import sollecitom.libs.swissknife.web.api.domain.failure.ReasonName
import sollecitom.libs.swissknife.web.api.domain.failure.withControlCharactersEscaped

/** The invocation context is invalid, as read from the [source] it came from. Every fact is the service's own, never what the request held. */
data class InvalidInvocationContext(val source: Source) : HttpFailure.Refused, AcmeReason {

    override val reason get() = NAME
    override val status get() = Status.BAD_REQUEST

    /** Where the service took the invocation context from. */
    sealed interface Source {

        /**
         * The header named [name], which must appear at most [maximumOccurrences] times, as the [encoding] of a JSON object valid against the published schema at [contentSchema].
         * A plain class, not a data class: a received failure holds text the other party chose, so [toString] shows its control characters escaped.
         */
        class Header(val name: String, val maximumOccurrences: Int, val encoding: Encoding, val contentSchema: String) : Source {

            init {
                require(name.isNotBlank()) { "A header name can't be blank" }
                require(maximumOccurrences > 0) { "A header must be allowed at least once, but was allowed $maximumOccurrences times" }
            }

            override fun equals(other: Any?) = other is Header && name == other.name && maximumOccurrences == other.maximumOccurrences && encoding == other.encoding && contentSchema == other.contentSchema
            override fun hashCode() = listOf(name, maximumOccurrences, encoding, contentSchema).hashCode()
            override fun toString() = "InvalidInvocationContext.Source.Header(name=${name.withControlCharactersEscaped()}, maximumOccurrences=$maximumOccurrences, encoding=$encoding, contentSchema=${contentSchema.withControlCharactersEscaped()})"

            /** How the header's value encodes the JSON object. */
            sealed interface Encoding {

                /** The URL-safe base64 alphabet of RFC 4648 §5, without padding. */
                data object Base64Url : Encoding

                /** An encoding this reader doesn't know, from a newer version, kept by its [name], so the failure keeps its reason. For reading only: the serde refuses to write it. */
                class Unrecognised(val name: String) : Encoding {

                    override fun equals(other: Any?) = other is Unrecognised && name == other.name
                    override fun hashCode() = name.hashCode()
                    override fun toString() = "InvalidInvocationContext.Source.Header.Encoding.Unrecognised(name=${name.withControlCharactersEscaped()})"
                }
            }
        }

        /** The gateway, which builds it from the request's credentials and gateway headers, and refused them. */
        data object Gateway : Source

        /** A source this reader doesn't know, from a newer version, kept by its [name], so the failure keeps its reason. For reading only: the serde refuses to write it. */
        class Unrecognised(val name: String) : Source {

            override fun equals(other: Any?) = other is Unrecognised && name == other.name
            override fun hashCode() = name.hashCode()
            override fun toString() = "InvalidInvocationContext.Source.Unrecognised(name=${name.withControlCharactersEscaped()})"
        }
    }

    companion object {
        val NAME = ReasonName("acme.invalid-invocation-context")
    }
}

/** Makes an [InvalidInvocationContext]. */
fun HttpFailure.Refused.Companion.invalidInvocationContext(source: InvalidInvocationContext.Source): InvalidInvocationContext = InvalidInvocationContext(source)
