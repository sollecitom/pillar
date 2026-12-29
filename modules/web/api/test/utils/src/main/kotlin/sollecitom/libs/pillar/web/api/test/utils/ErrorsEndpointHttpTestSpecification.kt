package sollecitom.libs.pillar.web.api.test.utils

import assertk.all
import assertk.assertThat
import assertk.assertions.each
import assertk.assertions.isEqualTo
import assertk.assertions.isNotEmpty
import assertk.assertions.prop
import org.http4k.core.Body
import org.http4k.core.ContentType
import org.http4k.core.Method
import org.http4k.core.Request
import org.http4k.core.Status
import org.json.JSONObject
import org.junit.jupiter.api.Test
import sollecitom.libs.pillar.web.api.utils.api.withInvocationContext
import sollecitom.libs.swissknife.correlation.core.domain.context.InvocationContext
import sollecitom.libs.swissknife.http4k.utils.body
import sollecitom.libs.swissknife.http4k.utils.contentLength
import sollecitom.libs.swissknife.http4k.utils.contentType
import sollecitom.libs.swissknife.openapi.validation.request.validator.ValidationReportError
import sollecitom.libs.pillar.web.api.domain.failure.acme.authenticatedAccessRequired
import sollecitom.libs.swissknife.web.api.domain.failure.HttpFailure
import sollecitom.libs.swissknife.web.api.domain.failure.http.InvalidRequest
import sollecitom.libs.swissknife.web.api.domain.failure.http.requestBodyTooLarge
import sollecitom.libs.swissknife.web.api.domain.failure.http.unsupportedMediaType
import sollecitom.libs.swissknife.web.api.test.utils.EndpointTestSpecification
import sollecitom.libs.swissknife.web.api.utils.api.DEFAULT_MAXIMUM_REQUEST_BODY_SIZE
import sollecitom.libs.swissknife.web.api.utils.api.HttpDrivingAdapter
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.nio.ByteBuffer
import java.util.zip.GZIPOutputStream

interface ErrorsEndpointHttpTestSpecification : EndpointTestSpecification {

    val invalidVersion: String get() = "!"
    val unsupportedContentType: ContentType get() = ContentType.Companion.TEXT_PLAIN
    fun validRequestPayload(): JSONObject
    fun apiWithValidResponse(): HttpDrivingAdapter
    fun validInvocationContext(): InvocationContext<*>
    fun invalidInvocationContext(): InvocationContext<*>

    /** The largest request body the adapter [apiWithValidResponse] returns reads, as its configuration sets it. */
    val maximumRequestBodySize: Long get() = DEFAULT_MAXIMUM_REQUEST_BODY_SIZE

    @Test
    fun `attempting to perform the invocation with invalid access`() {

        val api = apiWithValidResponse()
        val json = validRequestPayload()
        val invocationContext = invalidInvocationContext()
        val request = Request.Companion(Method.POST, path(path)).body(json).withInvocationContext(invocationContext)
        request.ensureCompliantWithOpenApi()

        val response = api(request)

        assertThat(response).compliesWithOpenApiForRequest(request)
        assertThat(response).isFailure(HttpFailure.Refused.authenticatedAccessRequired)
    }

    @Test
    fun `attempting to use an invalid content type`() {

        val api = apiWithValidResponse()
        val json = validRequestPayload()
        val invocationContext = validInvocationContext()
        val request = Request.Companion(Method.POST, path(path)).body(json).contentType(unsupportedContentType).contentLength(json.toString().length).withInvocationContext(invocationContext)
        request.ensureNonCompliantWithOpenApi(error = ValidationReportError.Request.ContentTypeNotAllowed)

        val response = api(request)

        assertThat(response).compliesWithOpenApiForRequest(request)
        assertThat(response).isFailure(HttpFailure.Refused.unsupportedMediaType)
    }

    @Test
    fun `attempting to send malformed JSON in the request body`() {

        val api = apiWithValidResponse()
        val invalidJson = "a{ \"b\": \"c\"}"
        val invocationContext = validInvocationContext()
        val request = Request.Companion(Method.POST, path(path)).body(invalidJson).contentType(ContentType.Companion.APPLICATION_JSON).contentLength(invalidJson.length).withInvocationContext(invocationContext)
        request.ensureNonCompliantWithOpenApi(error = ValidationReportError.Request.InvalidJson)

        val response = api(request)

        assertThat(response).compliesWithOpenApiForRequest(request)
        assertThat(response).isFailureOf<InvalidRequest>().prop(InvalidRequest::failures).all {
            isNotEmpty()
            each { failure -> failure.prop(InvalidRequest.Failure::location).isEqualTo("body") }
        }
    }

    @Test
    fun `attempting to send a request body over the size limit`() {

        val api = apiWithValidResponse()
        val json = validRequestPayload().paddedToMoreThan(maximumRequestBodySize)
        val request = Request.Companion(Method.POST, path(path)).body(json).contentType(ContentType.Companion.APPLICATION_JSON).contentLength(json.toByteArray().size).withInvocationContext(validInvocationContext())
        request.ensureCompliantWithOpenApi()

        val response = api(request)

        assertThat(response).compliesWithOpenApiForRequest(request)
        assertThat(response).isFailure(HttpFailure.Refused.requestBodyTooLarge(maximumSizeInBytes = maximumRequestBodySize))
    }

    @Test
    fun `attempting to send a request body over the size limit without declaring its length`() {

        val api = apiWithValidResponse()
        val json = validRequestPayload().paddedToMoreThan(maximumRequestBodySize).toByteArray()
        val request = Request.Companion(Method.POST, path(path)).body(Body(ByteArrayInputStream(json))).contentType(ContentType.Companion.APPLICATION_JSON).withInvocationContext(validInvocationContext())

        val response = api(request)

        assertThat(response).compliesWithOpenApiForRequest(request)
        assertThat(response).isFailure(HttpFailure.Refused.requestBodyTooLarge(maximumSizeInBytes = maximumRequestBodySize))
    }

    @Test
    fun `attempting to send a gzipped request body that decompresses to more than the size limit`() {

        val api = apiWithValidResponse()
        val gzippedJson = validRequestPayload().paddedToMoreThan(maximumRequestBodySize).toByteArray().gzipped()
        val request = Request.Companion(Method.POST, path(path)).body(Body(ByteBuffer.wrap(gzippedJson))).header("Content-Encoding", "gzip").contentType(ContentType.Companion.APPLICATION_JSON).contentLength(gzippedJson.size).withInvocationContext(validInvocationContext())

        val response = api(request)

        assertThat(response).compliesWithOpenApiForRequest(request)
        assertThat(response).isFailure(HttpFailure.Refused.requestBodyTooLarge(maximumSizeInBytes = maximumRequestBodySize))
    }

    @Test
    fun `attempting to submit an instruction with an invalid version`() {

        val api = apiWithValidResponse()
        val json = validRequestPayload()
        val invocationContext = validInvocationContext()
        val pathWithInvalidVersion = invalidVersion.let(::pathWithVersion).let(::path)
        val request = Request.Companion(Method.POST, pathWithInvalidVersion).body(json).withInvocationContext(invocationContext)
        request.ensureNonCompliantWithOpenApi(error = ValidationReportError.Request.UnknownPath)

        val response = api(request)

        assertThat(response).doesNotComplyWithOpenApiForRequest(request, ValidationReportError.Request.UnknownPath)
        assertThat(response.status).isEqualTo(Status.Companion.NOT_FOUND)
    }
}

// The JSON after enough whitespace to make it at least one byte longer than [size], so still standard JSON.
private fun JSONObject.paddedToMoreThan(size: Long): String = toString().let { json -> " ".repeat(Math.toIntExact(size + 1 - json.length).coerceAtLeast(1)) + json }

private fun ByteArray.gzipped(): ByteArray = ByteArrayOutputStream().also { output -> GZIPOutputStream(output).use { it.write(this) } }.toByteArray()
