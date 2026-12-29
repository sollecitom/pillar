package sollecitom.libs.pillar.web.api.utils.filters

import org.http4k.core.Body
import org.http4k.core.ContentType
import org.http4k.core.Filter
import org.http4k.core.HttpHandler
import org.http4k.core.Request
import org.http4k.core.Response
import org.http4k.core.Status
import sollecitom.libs.swissknife.http4k.utils.contentType
import java.io.IOException
import java.nio.ByteBuffer
import java.util.zip.GZIPInputStream

/**
 * Decompresses a gzipped request body whole before the handler runs, answering 413 when it decompresses to more than [maximumSize] bytes and 400 when it isn't gzip, in plain text like swissknife's own request body refusals.
 * http4k's `GunZip` decompresses as the body is read, so the same failures would surface inside a body lens, which answers any failure with 400, or, for a body that isn't gzip, escape the lenses as a 500.
 * A body that isn't marked as gzipped, or is empty, reaches the handler as it came.
 */
internal class GunZipWithinLimit(private val maximumSize: Long) : Filter {

    private val bytesToRead = Math.toIntExact(Math.addExact(maximumSize, 1))

    override fun invoke(next: HttpHandler): HttpHandler = { request ->

        if (!request.isGzipped() || request.body.length == 0L) {
            next(request)
        } else {
            when (val decompression = request.decompressedBody()) {
                is Decompression.WithinLimit -> next(request.body(decompression.body))
                Decompression.OverLimit -> plainTextRefusal(Status.REQUEST_ENTITY_TOO_LARGE, "the decompressed request body is over the limit of $maximumSize bytes")
                Decompression.NotGzip -> plainTextRefusal(Status.BAD_REQUEST, "the request body is marked as gzip but isn't")
            }
        }
    }

    private fun Request.isGzipped() = header("Content-Encoding")?.contains("gzip") == true

    private fun Request.decompressedBody(): Decompression {

        val bytes = try {
            GZIPInputStream(body.stream).use { stream -> stream.readNBytes(bytesToRead) }
        } catch (_: IOException) {
            return Decompression.NotGzip
        }
        return if (bytes.size > maximumSize) Decompression.OverLimit else Decompression.WithinLimit(Body(ByteBuffer.wrap(bytes)))
    }

    private fun plainTextRefusal(status: Status, reason: String) = Response(status).contentType(ContentType.TEXT_PLAIN).body(reason)

    private sealed interface Decompression {

        class WithinLimit(val body: Body) : Decompression
        data object OverLimit : Decompression
        data object NotGzip : Decompression
    }
}
