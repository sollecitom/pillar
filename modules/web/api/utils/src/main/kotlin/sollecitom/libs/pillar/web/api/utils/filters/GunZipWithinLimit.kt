package sollecitom.libs.pillar.web.api.utils.filters

import org.http4k.core.Body
import org.http4k.core.Filter
import org.http4k.core.HttpHandler
import org.http4k.core.Request
import org.http4k.core.Response
import sollecitom.libs.pillar.web.api.utils.acmeFailure
import sollecitom.libs.swissknife.web.api.domain.failure.HttpFailure
import sollecitom.libs.swissknife.web.api.domain.failure.http.RequestBodyTooLarge
import sollecitom.libs.swissknife.web.api.domain.failure.http.requestBodyNotGzip
import sollecitom.libs.swissknife.web.api.domain.failure.http.requestBodyTooLarge
import java.io.ByteArrayOutputStream
import java.nio.ByteBuffer
import java.util.zip.CRC32
import java.util.zip.DataFormatException
import java.util.zip.Inflater

/**
 * Decompresses a gzipped request body whole before the handler runs, answering 413 (`http.request-body-too-large`) when it decompresses to more than [maximumSize] bytes and 400 (`http.request-body-not-gzip`) when it isn't one well-formed gzip member, like swissknife's own request body refusals.
 * One member means one header, its deflate stream and a trailer whose checksum and length match, with nothing after it: no HTTP client sends several members, and the JDK's `GZIPInputStream` reads each further member one stack frame deeper, so thousands of empty ones overflow a virtual thread's stack.
 * http4k's `GunZip` decompresses as the body is read, so the same failures would surface inside a body lens, which answers any failure with 400, or escape the lenses as a 500.
 * A body that isn't marked as gzipped, or is empty, reaches the handler as it came.
 */
internal class GunZipWithinLimit(private val maximumSize: Long) : Filter {

    override fun invoke(next: HttpHandler): HttpHandler = { request ->

        if (!request.isGzipped() || request.body.length == 0L) {
            next(request)
        } else {
            when (val decompression = request.body.stream.use { it.readBytes() }.gunzipped()) {
                is Decompression.WithinLimit -> next(request.body(decompression.body))
                Decompression.OverLimit -> Response.acmeFailure(HttpFailure.Refused.requestBodyTooLarge(maximumSizeInBytes = maximumSize, measured = RequestBodyTooLarge.Measured.Decompressed))
                Decompression.NotOneGzipMember -> Response.acmeFailure(HttpFailure.Refused.requestBodyNotGzip)
            }
        }
    }

    private fun Request.isGzipped() = header("Content-Encoding")?.contains("gzip") == true

    private fun ByteArray.gunzipped(): Decompression {

        val deflateStart = gzipHeaderEnd() ?: return Decompression.NotOneGzipMember
        val inflater = Inflater(true)
        try {
            inflater.setInput(this, deflateStart, size - deflateStart)
            val decompressed = ByteArrayOutputStream()
            val buffer = ByteArray(8192)
            while (!inflater.finished()) {
                val count = inflater.inflate(buffer)
                if (count == 0 && (inflater.needsInput() || inflater.needsDictionary())) return Decompression.NotOneGzipMember
                decompressed.write(buffer, 0, count)
                if (decompressed.size() > maximumSize) return Decompression.OverLimit
            }
            // Exactly the trailer may follow the deflate stream: a shorter tail is truncated, a longer one is another member or garbage.
            if (inflater.remaining != TRAILER_SIZE) return Decompression.NotOneGzipMember
            val bytes = decompressed.toByteArray()
            val trailerStart = size - TRAILER_SIZE
            val checksum = CRC32().apply { update(bytes) }.value
            if (littleEndianInt(trailerStart) != checksum || littleEndianInt(trailerStart + 4) != bytes.size.toLong()) return Decompression.NotOneGzipMember
            return Decompression.WithinLimit(Body(ByteBuffer.wrap(bytes)))
        } catch (_: DataFormatException) {
            return Decompression.NotOneGzipMember
        } finally {
            inflater.end()
        }
    }

    // RFC 1952's member header: ten fixed bytes, then the optional fields its flags announce. Null when it isn't one.
    private fun ByteArray.gzipHeaderEnd(): Int? {

        if (size < FIXED_HEADER_SIZE || this[0] != 0x1f.toByte() || this[1] != 0x8b.toByte() || this[2] != DEFLATE) return null
        val flags = unsigned(3)
        if (flags and RESERVED_FLAGS != 0) return null
        var position = FIXED_HEADER_SIZE
        if (flags and FEXTRA != 0) {
            if (position + 2 > size) return null
            position += 2 + (unsigned(position) or (unsigned(position + 1) shl 8))
        }
        if (flags and FNAME != 0) position = endOfZeroTerminatedField(position) ?: return null
        if (flags and FCOMMENT != 0) position = endOfZeroTerminatedField(position) ?: return null
        if (flags and FHCRC != 0) {
            if (position + 2 > size) return null
            val headerChecksum = CRC32().apply { update(this@gzipHeaderEnd, 0, position) }.value and 0xffff
            if (headerChecksum != (unsigned(position) or (unsigned(position + 1) shl 8)).toLong()) return null
            position += 2
        }
        return position.takeIf { it <= size }
    }

    private fun ByteArray.endOfZeroTerminatedField(start: Int): Int? = (start until size).firstOrNull { this[it] == 0.toByte() }?.plus(1)

    private fun ByteArray.unsigned(index: Int) = this[index].toInt() and 0xff

    private fun ByteArray.littleEndianInt(start: Int): Long = (0 until 4).fold(0L) { value, offset -> value or (unsigned(start + offset).toLong() shl (8 * offset)) }

    private sealed interface Decompression {

        class WithinLimit(val body: Body) : Decompression
        data object OverLimit : Decompression
        data object NotOneGzipMember : Decompression
    }

    private companion object {
        const val FIXED_HEADER_SIZE = 10
        const val TRAILER_SIZE = 8
        const val DEFLATE: Byte = 8
        const val FHCRC = 0x02
        const val FEXTRA = 0x04
        const val FNAME = 0x08
        const val FCOMMENT = 0x10
        const val RESERVED_FLAGS = 0xe0
    }
}
