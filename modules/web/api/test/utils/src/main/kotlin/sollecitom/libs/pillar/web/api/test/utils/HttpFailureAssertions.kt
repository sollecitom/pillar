package sollecitom.libs.pillar.web.api.test.utils

import assertk.Assert
import assertk.assertions.isEqualTo
import assertk.assertions.isInstanceOf
import org.http4k.core.ContentType
import org.http4k.core.Response
import org.json.JSONObject
import sollecitom.libs.pillar.json.serialization.web.api.acmeJsonSerde
import sollecitom.libs.swissknife.web.api.domain.failure.HttpFailure
import sollecitom.libs.swissknife.web.api.utils.APPLICATION_PROBLEM_JSON
import sollecitom.libs.swissknife.web.api.utils.receivedFailure

/** Asserts the response answers [expected]: its status, `application/problem+json`, a body with exactly that failure, and a body `status` member equal to the response's status. */
fun Assert<Response>.isFailure(expected: HttpFailure.Declared) = isFailureOf<HttpFailure.Declared>().isEqualTo(expected)

/**
 * Asserts the response answers a failure of the declared reason [REASON], as problem JSON, with a body `status` member equal to the response's status and the reason's own status, and gives the failure for asserting its facts.
 * An Acme service never answers a status its body contradicts, so a mismatch fails here, though a reader accepts one from an intermediary.
 */
inline fun <reified REASON : HttpFailure.Declared> Assert<Response>.isFailureOf(): Assert<REASON> = transform { response ->

    assertThat(response.header("Content-Type")).isEqualTo(ContentType.APPLICATION_PROBLEM_JSON.toHeaderValue())
    assertThat(JSONObject(response.bodyString()).opt(HttpFailure.CommonMembers.STATUS)).isEqualTo(response.status.code)
    val received = response.receivedFailure(HttpFailure.acmeJsonSerde)
    assertThat(received.failure).isInstanceOf<REASON>()
    val failure = received.failure as REASON
    assertThat(failure.status).isEqualTo(response.status)
    failure
}
