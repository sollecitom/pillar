package sollecitom.libs.pillar.web.api.utils.filters

import assertk.assertThat
import assertk.assertions.isEqualTo
import assertk.assertions.isFalse
import io.micrometer.core.instrument.simple.SimpleMeterRegistry
import org.http4k.core.Body
import org.http4k.core.ContentType
import org.http4k.core.Method.GET
import org.http4k.core.Method.POST
import org.http4k.core.Request
import org.http4k.core.Response
import org.http4k.core.Status.Companion.BAD_REQUEST
import org.http4k.core.Status.Companion.INTERNAL_SERVER_ERROR
import org.http4k.core.Status.Companion.OK
import org.http4k.core.Status.Companion.REQUEST_ENTITY_TOO_LARGE
import org.http4k.core.Status.Companion.UNSUPPORTED_MEDIA_TYPE
import org.http4k.core.then
import org.http4k.lens.Invalid
import org.http4k.lens.LensFailure
import org.http4k.lens.Meta
import org.http4k.lens.Missing
import org.http4k.lens.ParamMeta
import org.http4k.lens.Unsupported
import sollecitom.libs.pillar.json.serialization.web.api.acmeJsonSerde
import sollecitom.libs.swissknife.web.api.domain.failure.HttpFailure
import sollecitom.libs.swissknife.web.api.domain.failure.http.InvalidRequest
import sollecitom.libs.swissknife.web.api.domain.failure.http.RequestBodyNotGzip
import sollecitom.libs.swissknife.web.api.domain.failure.http.RequestBodyTooLarge
import sollecitom.libs.swissknife.web.api.domain.failure.http.ServerFailed
import sollecitom.libs.swissknife.web.api.domain.failure.http.UnsupportedMediaType
import sollecitom.libs.swissknife.web.api.utils.APPLICATION_PROBLEM_JSON
import sollecitom.libs.swissknife.web.api.utils.receivedFailure
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.junit.jupiter.api.TestInstance.Lifecycle.PER_CLASS
import sollecitom.libs.swissknife.core.domain.networking.RequestedPort
import sollecitom.libs.swissknife.core.test.utils.testProvider
import sollecitom.libs.swissknife.core.utils.Generators
import sollecitom.libs.swissknife.web.api.utils.api.HttpApiDefinition
import sollecitom.libs.swissknife.web.api.utils.api.HttpDrivingAdapter
import sollecitom.libs.swissknife.web.api.utils.headers.HttpHeaderNames
import sollecitom.libs.swissknife.web.api.utils.headers.of
import java.io.ByteArrayOutputStream
import java.nio.ByteBuffer
import java.util.zip.GZIPOutputStream

@TestInstance(PER_CLASS)
class StandardHttpFilterTests : Generators by Generators.testProvider, HttpApiDefinition {

    override val headerNames = HttpHeaderNames.of(companyName = "acme")
    private val maximumRequestBodySize = 1024L

    @Test
    fun `a gzipped body that decompresses to more than the maximum request body size is refused with 413 before the handler reads it`() {

        var handlerCalled = false
        val handler = StandardHttpFilter.forRequests(SimpleMeterRegistry(), configuration()).then { request ->
            handlerCalled = true
            Response(OK).body(request.bodyString())
        }
        val body = ByteArray(maximumRequestBodySize.toInt() + 1)

        val response = handler(gzippedRequest(body))

        assertThat(response.status).isEqualTo(REQUEST_ENTITY_TOO_LARGE)
        assertThat(response.failure).isEqualTo(RequestBodyTooLarge(maximumSizeInBytes = maximumRequestBodySize, measured = RequestBodyTooLarge.Measured.Decompressed))
        assertThat(handlerCalled).isFalse()
    }

    @Test
    fun `a body marked as gzipped that isn't gzip is refused with 400 before the handler reads it`() {

        var handlerCalled = false
        val handler = StandardHttpFilter.forRequests(SimpleMeterRegistry(), configuration()).then { request ->
            handlerCalled = true
            Response(OK).body(request.bodyString())
        }
        val request = Request(POST, "/things").header("Content-Encoding", "gzip").body("not gzip")

        val response = handler(request)

        assertThat(response.status).isEqualTo(BAD_REQUEST)
        assertThat(response.failure).isEqualTo(RequestBodyNotGzip)
        assertThat(handlerCalled).isFalse()
    }

    @Test
    fun `a gzipped body of many empty members is refused with 400 before the handler reads it`() {

        var handlerCalled = false
        val handler = StandardHttpFilter.forRequests(SimpleMeterRegistry(), configuration()).then {
            handlerCalled = true
            Response(OK)
        }
        val emptyMember = ByteArray(0).gzipped()
        val manyEmptyMembers = ByteArray(emptyMember.size * 20_000) { index -> emptyMember[index % emptyMember.size] }

        val response = handler(Request(POST, "/things").header("Content-Encoding", "gzip").body(Body(ByteBuffer.wrap(manyEmptyMembers))))

        assertThat(response.status).isEqualTo(BAD_REQUEST)
        assertThat(response.failure).isEqualTo(RequestBodyNotGzip)
        assertThat(handlerCalled).isFalse()
    }

    @Test
    fun `a gzipped body with content after its member is refused with 400`() {

        var handlerCalled = false
        val handler = StandardHttpFilter.forRequests(SimpleMeterRegistry(), configuration()).then {
            handlerCalled = true
            Response(OK)
        }
        val withTrailingContent = "a body".toByteArray().gzipped() + "and more".toByteArray()

        val response = handler(Request(POST, "/things").header("Content-Encoding", "gzip").body(Body(ByteBuffer.wrap(withTrailingContent))))

        assertThat(response.status).isEqualTo(BAD_REQUEST)
        assertThat(response.failure).isEqualTo(RequestBodyNotGzip)
        assertThat(handlerCalled).isFalse()
    }

    @Test
    fun `a gzipped body whose checksum doesn't match its content is refused with 400`() {

        val handler = StandardHttpFilter.forRequests(SimpleMeterRegistry(), configuration()).then { Response(OK) }
        val gzipped = "a body".toByteArray().gzipped()
        val wrongChecksum = gzipped.copyOf().also { it[it.size - 8] = (it[it.size - 8] + 1).toByte() }

        val response = handler(Request(POST, "/things").header("Content-Encoding", "gzip").body(Body(ByteBuffer.wrap(wrongChecksum))))

        assertThat(response.status).isEqualTo(BAD_REQUEST)
    }

    @Test
    fun `a gzipped body that decompresses to the maximum request body size reaches the handler decompressed`() {

        var receivedBody: ByteArray? = null
        val handler = StandardHttpFilter.forRequests(SimpleMeterRegistry(), configuration()).then { request ->
            receivedBody = request.body.stream.readBytes()
            Response(OK)
        }
        val body = ByteArray(maximumRequestBodySize.toInt()) { index -> index.toByte() }

        val response = handler(gzippedRequest(body))

        assertThat(response.status).isEqualTo(OK)
        assertThat(receivedBody?.toList()).isEqualTo(body.toList())
    }

    @Test
    fun `a lens failure whose name has a line break is answered 400, with the lens metadata as the failure's facts`() {

        val failure = LensFailure(Invalid(Meta(required = true, location = "query", paramMeta = ParamMeta.StringParam, name = "first\nsecond", description = null, metadata = emptyMap())))
        val handler = StandardHttpFilter.forRequests(SimpleMeterRegistry(), configuration()).then { throw failure }

        val response = handler(Request(GET, "/things"))

        assertThat(response.status).isEqualTo(BAD_REQUEST)
        assertThat(response.header("Content-Type")).isEqualTo(ContentType.APPLICATION_PROBLEM_JSON.toHeaderValue())
        assertThat(response.failure).isEqualTo(InvalidRequest(failures = listOf(InvalidRequest.Failure(location = "query", name = "first\nsecond", expected = "string", problem = InvalidRequest.Failure.Problem.Invalid))))
    }

    @Test
    fun `a lens failure whose cause's message can't be read is answered 400`() {

        val failure = LensFailure(Invalid(Meta(required = true, location = "query", paramMeta = ParamMeta.StringParam, name = "count", description = null, metadata = emptyMap())), cause = UnreadableMessage())
        val handler = StandardHttpFilter.forRequests(SimpleMeterRegistry(), configuration()).then { throw failure }

        val response = handler(Request(GET, "/things"))

        assertThat(response.status).isEqualTo(BAD_REQUEST)
        assertThat(response.failure).isEqualTo(InvalidRequest(failures = listOf(InvalidRequest.Failure(location = "query", name = "count", expected = "string", problem = InvalidRequest.Failure.Problem.Invalid))))
    }

    @Test
    fun `a lens failure for a missing part names it as missing`() {

        val failure = LensFailure(Missing(Meta(required = true, location = "header", paramMeta = ParamMeta.StringParam, name = "x-request-id", description = null, metadata = emptyMap())))
        val handler = StandardHttpFilter.forRequests(SimpleMeterRegistry(), configuration()).then { throw failure }

        val response = handler(Request(GET, "/things"))

        assertThat(response.status).isEqualTo(BAD_REQUEST)
        assertThat(response.failure).isEqualTo(InvalidRequest(failures = listOf(InvalidRequest.Failure(location = "header", name = "x-request-id", expected = "string", problem = InvalidRequest.Failure.Problem.Missing))))
    }

    @Test
    fun `a lens failure for a content type no lens accepts is answered 415, with its failure as the body`() {

        val failure = LensFailure(Unsupported(Meta(required = true, location = "header", paramMeta = ParamMeta.StringParam, name = "Content-Type", description = null, metadata = emptyMap())), Invalid(Meta(required = true, location = "body", paramMeta = ParamMeta.ObjectParam, name = "body", description = null, metadata = emptyMap())))
        val handler = StandardHttpFilter.forRequests(SimpleMeterRegistry(), configuration()).then { throw failure }

        val response = handler(Request(POST, "/things").header("Content-Type", "text/plain").body("a body"))

        assertThat(response.status).isEqualTo(UNSUPPORTED_MEDIA_TYPE)
        assertThat(response.header("Content-Type")).isEqualTo(ContentType.APPLICATION_PROBLEM_JSON.toHeaderValue())
        assertThat(response.failure).isEqualTo(UnsupportedMediaType)
    }

    @Test
    fun `a lens failure about a response is the server's own failure, answered 500`() {

        val failure = LensFailure(Invalid(Meta(required = true, location = "body", paramMeta = ParamMeta.ObjectParam, name = "body", description = null, metadata = emptyMap())), target = Response(OK))
        val handler = StandardHttpFilter.forRequests(SimpleMeterRegistry(), configuration()).then { throw failure }

        val response = handler(Request(GET, "/things"))

        assertThat(response.status).isEqualTo(INTERNAL_SERVER_ERROR)
        assertThat(response.failure).isEqualTo(ServerFailed)
    }

    private class UnreadableMessage : RuntimeException() {

        override val message: String get() = error("can't read the message")
    }

    private fun configuration() = HttpDrivingAdapter.Configuration(requestedPort = RequestedPort.randomAvailable, maximumRequestBodySize = maximumRequestBodySize)

    private fun gzippedRequest(body: ByteArray) = Request(POST, "/things").header("Content-Encoding", "gzip").body(Body(ByteBuffer.wrap(body.gzipped())))

    private fun ByteArray.gzipped(): ByteArray = ByteArrayOutputStream().also { output -> GZIPOutputStream(output).use { it.write(this) } }.toByteArray()

    private val Response.failure: HttpFailure get() = receivedFailure(HttpFailure.acmeJsonSerde).failure
}
