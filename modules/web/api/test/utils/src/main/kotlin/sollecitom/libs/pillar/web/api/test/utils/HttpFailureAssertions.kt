package sollecitom.libs.pillar.web.api.test.utils

import assertk.Assert
import assertk.assertions.isEqualTo
import assertk.assertions.isNull
import org.http4k.core.Response
import org.json.JSONObject
import sollecitom.libs.pillar.json.serialization.web.api.acmeJsonSchema
import sollecitom.libs.pillar.json.serialization.web.api.acmeJsonSerde
import sollecitom.libs.swissknife.web.api.domain.failure.HttpFailure
import sollecitom.libs.swissknife.web.api.test.utils.isFailureOf as isFailureReadBy

/** Asserts the response answers [expected], one of the failures an Acme service sends: its status, `application/problem+json`, exactly that failure, a body `status` member equal to the response's, and a body valid against the catalogue's strict `HttpFailure.json`. */
fun Assert<Response>.isFailure(expected: HttpFailure.Declared) = isFailureOf<HttpFailure.Declared>().isEqualTo(expected)

/**
 * Asserts the response answers a failure of the declared reason [REASON], read by the Acme serde, and gives the failure for asserting its facts.
 * It's swissknife's assertion with the Acme serde, plus a check of the body against the catalogue's strict `HttpFailure.json`, which describes what an Acme service sends.
 */
inline fun <reified REASON : HttpFailure.Declared> Assert<Response>.isFailureOf(): Assert<REASON> {

    given { response -> assertThat(HttpFailure.acmeJsonSchema.validate(JSONObject(response.bodyString()))?.message).isNull() }
    return isFailureReadBy<REASON>(HttpFailure.acmeJsonSerde)
}
