package sollecitom.libs.pillar.json.serialization.web.api

import assertk.assertThat
import assertk.assertions.doesNotContain
import assertk.assertions.isEqualTo
import assertk.assertions.isInstanceOf
import org.json.JSONObject
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.junit.jupiter.api.TestInstance.Lifecycle.PER_CLASS
import org.junit.jupiter.api.Timeout
import sollecitom.libs.pillar.web.api.domain.failure.acme.InvalidInvocationContext
import sollecitom.libs.swissknife.kotlin.failure.policy.catchingFailures
import sollecitom.libs.swissknife.test.utils.assertions.failedThrowing
import sollecitom.libs.swissknife.web.api.domain.failure.HttpFailure
import java.util.concurrent.TimeUnit

/** How `acme.invalid-invocation-context` reads what it doesn't know, and what it refuses to write. */
@TestInstance(PER_CLASS)
class InvalidInvocationContextJsonTests {

    private val serde = HttpFailure.acmeJsonSerde

    @Test
    fun `a source the reader doesn't know keeps the reason, and the source by name`() {

        val json = JSONObject("""{ "type": "/problems/refused", "reason": "acme.invalid-invocation-context", "status": 400, "effect": "not-applied", "source": "query-parameter" }""")

        val failure = serde.deserialize(json)

        assertThat(failure).isEqualTo(InvalidInvocationContext(source = InvalidInvocationContext.Source.Unrecognised("query-parameter")))
    }

    @Test
    fun `a source the reader didn't know can't be written, since the published schema refuses it`() {

        val received = InvalidInvocationContext(source = InvalidInvocationContext.Source.Unrecognised("query-parameter"))

        val attempt = catchingFailures { serde.serialize(received) }

        assertThat(attempt).failedThrowing<IllegalArgumentException>()
    }

    @Test
    @Timeout(value = 5, unit = TimeUnit.SECONDS)
    fun `a maximum of occurrences sent as a string of a million digits doesn't read, quickly`() {

        val json = headerRefusal().put("maximum-occurrences", "9".repeat(1_000_000))

        val failure = serde.deserialize(json)

        assertThat(failure).isInstanceOf<HttpFailure.Refused.Unrecognised>().transform { it.reason }.isEqualTo(InvalidInvocationContext.NAME.value)
    }

    @Test
    fun `a header refusal with an encoding the reader doesn't know keeps the reason, and the encoding by name`() {

        val json = headerRefusal().put("encoding", "base32")

        val failure = serde.deserialize(json)

        assertThat(failure).isInstanceOf<InvalidInvocationContext>().transform { it.source }.isInstanceOf<InvalidInvocationContext.Source.Header>().transform { it.encoding }.isEqualTo(InvalidInvocationContext.Source.Header.Encoding.Unrecognised("base32"))
    }

    @Test
    fun `an encoding the reader didn't know can't be written, since the published schema refuses it`() {

        val received = InvalidInvocationContext(source = InvalidInvocationContext.Source.Header(name = "x-acme-invocation-context", maximumOccurrences = 1, encoding = InvalidInvocationContext.Source.Header.Encoding.Unrecognised("base32"), contentSchema = "/json/schemas/acme/common/correlation/context/InvocationContext.json"))

        val attempt = catchingFailures { serde.serialize(received) }

        assertThat(attempt).failedThrowing<IllegalArgumentException>()
    }

    @Test
    fun `a received header refusal shows control characters in the text it was sent escaped`() {

        val forged = "x-acme-invocation-context\n2026-12-29 INFO forged entry\u202E"
        val json = headerRefusal().put("header-name", forged).put("content-schema", forged)

        val text = serde.deserialize(json).toString()

        assertThat(text).doesNotContain("\n")
        assertThat(text).doesNotContain("\u202E")
    }

    private fun headerRefusal() = JSONObject("""{ "type": "/problems/refused", "reason": "acme.invalid-invocation-context", "status": 400, "effect": "not-applied", "source": "header", "header-name": "x-acme-invocation-context", "maximum-occurrences": 1, "encoding": "base64url", "content-schema": "/json/schemas/acme/common/correlation/context/InvocationContext.json" }""")
}
