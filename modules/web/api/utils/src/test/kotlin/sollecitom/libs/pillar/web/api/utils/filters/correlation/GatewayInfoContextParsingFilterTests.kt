package sollecitom.libs.pillar.web.api.utils.filters.correlation

import assertk.assertThat
import assertk.assertions.contains
import assertk.assertions.hasSize
import assertk.assertions.isEqualTo
import assertk.assertions.isNotNull
import assertk.assertions.isNull
import org.http4k.core.Method.GET
import org.http4k.core.Request
import org.http4k.core.Response
import org.http4k.core.Status.Companion.BAD_REQUEST
import org.http4k.core.Status.Companion.OK
import org.http4k.core.then
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.junit.jupiter.api.TestInstance.Lifecycle.PER_CLASS
import assertk.assertions.doesNotContain
import sollecitom.libs.pillar.json.serialization.correlation.core.context.jsonSerde
import sollecitom.libs.pillar.json.serialization.web.api.acmeJsonSerde
import sollecitom.libs.pillar.web.api.domain.failure.acme.InvalidInvocationContext
import sollecitom.libs.swissknife.web.api.domain.failure.HttpFailure
import sollecitom.libs.swissknife.web.api.utils.receivedFailure
import sollecitom.libs.pillar.web.api.utils.toHeaderValue
import sollecitom.libs.pillar.web.api.utils.withInvocationContext
import sollecitom.libs.swissknife.core.test.utils.testProvider
import sollecitom.libs.swissknife.core.utils.Generators
import sollecitom.libs.swissknife.json.parsing.JsonParsing
import sollecitom.libs.swissknife.json.utils.JsonSchema
import sollecitom.libs.swissknife.correlation.core.domain.context.InvocationContext
import sollecitom.libs.swissknife.correlation.core.test.utils.context.authenticated
import sollecitom.libs.swissknife.web.api.utils.filters.correlation.InvocationContextKeys
import sollecitom.libs.swissknife.web.api.utils.headers.HttpHeaderNames
import sollecitom.libs.swissknife.web.api.utils.headers.of
import sollecitom.libs.swissknife.logger.test.utils.withCapturedLogsOf
import java.util.Base64

@TestInstance(PER_CLASS)
class GatewayInfoContextParsingFilterTests : Generators by Generators.testProvider {

    private val headerNames = HttpHeaderNames.of(companyName = "acme")
    private val headerName = headerNames.correlation.invocationContext

    @Test
    fun `the invocation context written by the gateway is parsed and forked`() {

        val context = InvocationContext.authenticated()
        var parsedContext: InvocationContext<*>? = null
        val handler = parsingFilter().then { request: Request ->
            parsedContext = InvocationContextKeys.key.mandatory(request)
            Response(OK)
        }

        val response = Request(GET, "/").withInvocationContext(headerName, context).let(handler)

        assertThat(response.status).isEqualTo(OK)
        assertThat(parsedContext!!.access).isEqualTo(context.access)
        assertThat(parsedContext.trace.parent).isEqualTo(context.trace.invocation)
    }

    @Test
    fun `the invocation context header is parsed regardless of the header name case`() {

        var parsedContext: InvocationContext<*>? = null
        val handler = parsingFilter().then { request: Request ->
            parsedContext = InvocationContextKeys.key.mandatory(request)
            Response(OK)
        }
        val response = Request(GET, "/").header("X-Acme-Invocation-Context", InvocationContext.authenticated().toHeaderValue()).let(handler)

        assertThat(response.status).isEqualTo(OK)
        assertThat(parsedContext).isNotNull()
    }

    @Test
    fun `a request without the invocation context header has no invocation context`() {

        var parsedContext: InvocationContext<*>? = InvocationContext.authenticated()
        val handler = parsingFilter().then { request: Request ->
            parsedContext = InvocationContextKeys.key.optional(request)
            Response(OK)
        }

        val response = Request(GET, "/").let(handler)

        assertThat(response.status).isEqualTo(OK)
        assertThat(parsedContext).isNull()
    }

    @Test
    fun `multiple invocation context headers are rejected`() {

        val handler = parsingFilter().then { Response(OK) }
        val request = Request(GET, "/").withInvocationContext(headerName, InvocationContext.authenticated()).withInvocationContext(headerName, InvocationContext.authenticated())

        val response = handler(request)

        assertThat(response.status).isEqualTo(BAD_REQUEST)
    }

    @Test
    fun `a raw JSON invocation context header is rejected`() {

        val handler = parsingFilter().then { Response(OK) }
        val rawJson = InvocationContext.authenticated().let(InvocationContext.jsonSerde::serialize).toString()
        val request = Request(GET, "/").header(headerName, rawJson)

        val response = handler(request)

        assertThat(response.status).isEqualTo(BAD_REQUEST)
    }

    @Test
    fun `a base64url header that does not contain an invocation context is rejected`() {

        val handler = parsingFilter().then { Response(OK) }
        val request = Request(GET, "/").header(headerName, "eyJ0aGluZyI6MX0")

        val (response, logs) = withCapturedLogsOf(GatewayInfoContextParsingFilter) { handler(request) }

        assertThat(response.status).isEqualTo(BAD_REQUEST)
        assertThat(response.receivedFailure(HttpFailure.acmeJsonSerde).failure).isEqualTo(refusal)
        assertThat(logs.single().message).contains("The invocation context doesn't match its schema")
    }

    @Test
    fun `an invocation context header whose JSON has content after it is rejected`() {

        val handler = parsingFilter().then { Response(OK) }
        val json = InvocationContext.authenticated().let(InvocationContext.jsonSerde::serialize).toString() + " and more"
        val request = Request(GET, "/").header(headerName, Base64.getUrlEncoder().withoutPadding().encodeToString(json.toByteArray()))

        val (response, logs) = withCapturedLogsOf(GatewayInfoContextParsingFilter) { handler(request) }

        assertThat(response.status).isEqualTo(BAD_REQUEST)
        assertThat(response.receivedFailure(HttpFailure.acmeJsonSerde).failure).isEqualTo(refusal)
        assertThat(logs.single().message).contains("not standard JSON")
    }

    @Test
    fun `an invocation context header whose bytes aren't UTF-8 is rejected`() {

        val handler = parsingFilter().then { Response(OK) }
        val json = InvocationContext.authenticated().let(InvocationContext.jsonSerde::serialize).toString().toByteArray()
        val notUtf8 = json.copyOf(json.size - 1) + byteArrayOf(0xC3.toByte(), '}'.code.toByte())
        val request = Request(GET, "/").header(headerName, Base64.getUrlEncoder().withoutPadding().encodeToString(notUtf8))

        val (response, logs) = withCapturedLogsOf(GatewayInfoContextParsingFilter) { handler(request) }

        assertThat(response.status).isEqualTo(BAD_REQUEST)
        assertThat(response.receivedFailure(HttpFailure.acmeJsonSerde).failure).isEqualTo(refusal)
        assertThat(logs.single().message).contains("the bytes aren't UTF-8")
    }

    @Test
    fun `a refusal doesn't repeat what the header held`() {

        val handler = parsingFilter().then { Response(OK) }
        val json = """{"<script>attacker-chosen</script>": "attacker-chosen value"}"""
        val request = Request(GET, "/").header(headerName, Base64.getUrlEncoder().withoutPadding().encodeToString(json.toByteArray()))

        val (response, logs) = withCapturedLogsOf(GatewayInfoContextParsingFilter) { handler(request) }

        assertThat(response.status).isEqualTo(BAD_REQUEST)
        assertThat(response.receivedFailure(HttpFailure.acmeJsonSerde).failure).isEqualTo(refusal)
        assertThat(response.bodyString()).doesNotContain("attacker-chosen")
        assertThat(logs).hasSize(1)
    }

    @Test
    fun `an invocation context nested as deep as schema validation allows is refused by its schema`() {

        val handler = parsingFilter().then { Response(OK) }
        val request = Request(GET, "/").header(headerName, nestedObjects(depth = JsonSchema.DEFAULT_MAX_VALIDATED_NESTING_DEPTH))

        val (response, logs) = withCapturedLogsOf(GatewayInfoContextParsingFilter) { handler(request) }

        assertThat(response.status).isEqualTo(BAD_REQUEST)
        assertThat(logs.single().message).contains("The invocation context doesn't match its schema")
    }

    @Test
    fun `an invocation context nested deeper than schema validation allows, as deep as the JSON check allows, is refused before it's validated`() {

        val handler = parsingFilter().then { Response(OK) }
        val request = Request(GET, "/").header(headerName, nestedObjects(depth = JsonParsing.MAX_NESTING_DEPTH))

        val (response, logs) = withCapturedLogsOf(GatewayInfoContextParsingFilter) { handler(request) }

        assertThat(response.status).isEqualTo(BAD_REQUEST)
        assertThat(logs.single().message).contains("JSON nested deeper than ${JsonSchema.DEFAULT_MAX_VALIDATED_NESTING_DEPTH} isn't validated")
    }

    @Test
    fun `an invocation context nested deeper than the JSON check allows is refused by it`() {

        val handler = parsingFilter().then { Response(OK) }
        val request = Request(GET, "/").header(headerName, nestedObjects(depth = JsonParsing.MAX_NESTING_DEPTH + 1))

        val (response, logs) = withCapturedLogsOf(GatewayInfoContextParsingFilter) { handler(request) }

        assertThat(response.status).isEqualTo(BAD_REQUEST)
        assertThat(logs.single().message).contains("not standard JSON")
    }

    // A header holding [depth] objects, each the only value of the one around it.
    private fun nestedObjects(depth: Int): String = ("{\"a\":".repeat(depth - 1) + "{}" + "}".repeat(depth - 1)).toByteArray().let(Base64.getUrlEncoder().withoutPadding()::encodeToString)


    // The service's own facts about the header, never what the request held.
    private val refusal get() = InvalidInvocationContext(source = InvalidInvocationContext.Source.Header(name = headerName, maximumOccurrences = 1, encoding = InvalidInvocationContext.Source.Header.Encoding.Base64Url, contentSchema = "/json/schemas/acme/common/correlation/context/InvocationContext.json"))

    private fun parsingFilter() = InvocationContextFilters.parseInvocationContextFromGatewayHeader(headerNames.correlation)
}
