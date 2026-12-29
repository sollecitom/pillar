package sollecitom.libs.pillar.json.serialization.web.api

import org.json.JSONObject
import sollecitom.libs.pillar.web.api.domain.failure.acme.AcmeReason
import sollecitom.libs.pillar.web.api.domain.failure.acme.AuthenticatedAccessRequired
import sollecitom.libs.pillar.web.api.domain.failure.acme.CustomerRequired
import sollecitom.libs.pillar.web.api.domain.failure.acme.InvalidInvocationContext
import sollecitom.libs.pillar.web.api.domain.failure.acme.UnauthenticatedAccessRequired
import sollecitom.libs.swissknife.json.utils.JsonSchema
import sollecitom.libs.swissknife.json.utils.getRequiredInt
import sollecitom.libs.swissknife.json.utils.getRequiredString
import sollecitom.libs.swissknife.json.utils.jsonSchemaAt
import sollecitom.libs.swissknife.json.utils.serde.JsonSerde
import sollecitom.libs.swissknife.web.api.domain.failure.HttpFailure
import sollecitom.libs.swissknife.web.api.domain.failure.http.HttpReason
import sollecitom.libs.swissknife.web.api.json.serialization.HttpFailureJsonSerde
import sollecitom.libs.swissknife.web.api.json.serialization.HttpReasonJsonCodec
import sollecitom.libs.swissknife.web.api.json.serialization.jsonCodecs
import sollecitom.libs.swissknife.web.api.json.serialization.withoutFacts

/** The codecs of the reasons Acme's conventions declare. */
val AcmeReason.Companion.jsonCodecs: Set<HttpReasonJsonCodec<*>>
    get() = setOf(
        InvalidInvocationContextJsonCodec,
        HttpReasonJsonCodec.withoutFacts(AuthenticatedAccessRequired),
        HttpReasonJsonCodec.withoutFacts(UnauthenticatedAccessRequired),
        HttpReasonJsonCodec.withoutFacts(CustomerRequired),
    )

/**
 * The serde of the failures an Acme service answers with, swissknife's transport reasons and Acme's own, as `application/problem+json` bodies.
 * It reads leniently, validating against no schema, so a client keeps a code, reason or fact it doesn't know; [acmeJsonSchema] is for checking what a service sends.
 */
val HttpFailure.Companion.acmeJsonSerde: JsonSerde<HttpFailure> get() = acmeHttpFailureJsonSerde

/** The catalogue's `HttpFailure.json`, closed to exactly the failures an Acme service sends: its own tests check what it sends against it, and clients never validate against it. */
val HttpFailure.Companion.acmeJsonSchema: JsonSchema get() = acmeHttpFailureJsonSchema

private val acmeHttpFailureJsonSerde = HttpFailureJsonSerde(HttpReason.jsonCodecs + AcmeReason.jsonCodecs)

private val acmeHttpFailureJsonSchema by lazy { jsonSchemaAt("json/schemas/acme/common/web/api/HttpFailure.json") }

private object InvalidInvocationContextJsonCodec : HttpReasonJsonCodec<InvalidInvocationContext> {

    private const val SOURCE = "source"
    private const val HEADER = "header"
    private const val GATEWAY = "gateway"
    private const val HEADER_NAME = "header-name"
    private const val MAXIMUM_OCCURRENCES = "maximum-occurrences"
    private const val ENCODING = "encoding"
    private const val CONTENT_SCHEMA = "content-schema"

    override val type = InvalidInvocationContext::class.java
    override val name = InvalidInvocationContext.NAME

    override fun writeFacts(reason: InvalidInvocationContext, facts: JSONObject) {
        when (val source = reason.source) {
            is InvalidInvocationContext.Source.Header -> facts.put(SOURCE, HEADER).put(HEADER_NAME, source.name).put(MAXIMUM_OCCURRENCES, source.maximumOccurrences).put(ENCODING, source.encoding.wireName).put(CONTENT_SCHEMA, source.contentSchema)
            InvalidInvocationContext.Source.Gateway -> facts.put(SOURCE, GATEWAY)
            is InvalidInvocationContext.Source.Unrecognised -> throw IllegalArgumentException("A source the reader didn't know is kept for reading only, and never written: the published schema refuses it")
        }
    }

    // Only a JSON number for a count: parsing a long string of digits as a number takes time growing with its square.
    override fun readFacts(facts: JSONObject) = InvalidInvocationContext(
        source = when (val source = facts.getRequiredString(SOURCE)) {
            HEADER -> {
                require(facts.opt(MAXIMUM_OCCURRENCES) is Number) { "The maximum occurrences of a header must be a JSON number" }
                InvalidInvocationContext.Source.Header(name = facts.getRequiredString(HEADER_NAME), maximumOccurrences = facts.getRequiredInt(MAXIMUM_OCCURRENCES), encoding = facts.getRequiredString(ENCODING).let(::encodingNamed), contentSchema = facts.getRequiredString(CONTENT_SCHEMA))
            }
            GATEWAY -> InvalidInvocationContext.Source.Gateway
            // A source from a newer version keeps the reason readable.
            else -> InvalidInvocationContext.Source.Unrecognised(source)
        }
    )

    private val InvalidInvocationContext.Source.Header.Encoding.wireName: String
        get() = when (this) {
            InvalidInvocationContext.Source.Header.Encoding.Base64Url -> BASE64URL
            is InvalidInvocationContext.Source.Header.Encoding.Unrecognised -> throw IllegalArgumentException("An encoding the reader didn't know is kept for reading only, and never written: the published schema refuses it")
        }

    // An encoding from a newer version keeps the reason readable.
    private fun encodingNamed(name: String) = when (name) {
        BASE64URL -> InvalidInvocationContext.Source.Header.Encoding.Base64Url
        else -> InvalidInvocationContext.Source.Header.Encoding.Unrecognised(name)
    }

    private const val BASE64URL = "base64url"
}
