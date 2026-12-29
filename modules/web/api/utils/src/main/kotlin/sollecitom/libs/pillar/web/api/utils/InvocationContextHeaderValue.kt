package sollecitom.libs.pillar.web.api.utils

import org.json.JSONObject
import sollecitom.libs.pillar.web.api.domain.failure.acme.InvalidInvocationContext
import sollecitom.libs.pillar.json.serialization.correlation.core.context.jsonSerde
import sollecitom.libs.swissknife.correlation.core.domain.access.Access
import sollecitom.libs.swissknife.correlation.core.domain.context.InvocationContext
import sollecitom.libs.swissknife.json.parsing.parse
import java.util.Base64

/** How an invocation context is encoded as a header value, used by [toHeaderValue] and [fromHeaderValue], and named by the refusal of a header that doesn't decode. */
val INVOCATION_CONTEXT_HEADER_ENCODING: InvalidInvocationContext.Source.Header.Encoding = InvalidInvocationContext.Source.Header.Encoding.Base64Url

/** Encodes this context as an HTTP header value: the [INVOCATION_CONTEXT_HEADER_ENCODING] of its UTF-8 JSON. */
fun InvocationContext<*>.toHeaderValue(): String = InvocationContext.jsonSerde.serialize(this).toString().toByteArray().let(INVOCATION_CONTEXT_HEADER_ENCODING.encoder::encodeToString)

/** Decodes a context from an HTTP header value produced by [toHeaderValue], rejecting bytes that aren't standard JSON in UTF-8 and JSON that doesn't match the context's schema. */
fun InvocationContext.Companion.fromHeaderValue(value: String): InvocationContext<Access> {

    val json = JSONObject.parse(INVOCATION_CONTEXT_HEADER_ENCODING.decoder.decode(value))
    InvocationContext.jsonSerde.schema.validate(json)?.let { failure -> throw IllegalArgumentException("The invocation context doesn't match its schema: ${failure.message}") }
    return InvocationContext.jsonSerde.deserialize(json)
}

private val InvalidInvocationContext.Source.Header.Encoding.encoder: Base64.Encoder
    get() = when (this) {
        InvalidInvocationContext.Source.Header.Encoding.Base64Url -> Base64.getUrlEncoder().withoutPadding()
        is InvalidInvocationContext.Source.Header.Encoding.Unrecognised -> throw IllegalArgumentException("Can't encode with an encoding this service doesn't know: $this")
    }

private val InvalidInvocationContext.Source.Header.Encoding.decoder: Base64.Decoder
    get() = when (this) {
        InvalidInvocationContext.Source.Header.Encoding.Base64Url -> Base64.getUrlDecoder()
        is InvalidInvocationContext.Source.Header.Encoding.Unrecognised -> throw IllegalArgumentException("Can't decode with an encoding this service doesn't know: $this")
    }
