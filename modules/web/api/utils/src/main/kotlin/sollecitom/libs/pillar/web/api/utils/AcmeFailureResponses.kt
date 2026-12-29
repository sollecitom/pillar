package sollecitom.libs.pillar.web.api.utils

import org.http4k.core.Response
import sollecitom.libs.pillar.json.serialization.web.api.acmeJsonSerde
import sollecitom.libs.swissknife.web.api.domain.failure.HttpFailure
import sollecitom.libs.swissknife.web.api.utils.failure

/**
 * The response answering [failure], one of swissknife's transport reasons or Acme's own: its status, `application/problem+json`, and its code, reason, effect and facts as the body.
 * The body never holds what the request held, which can repeat what the client sent: a refusal logs that instead.
 */
fun <FAILURE> Response.Companion.acmeFailure(failure: FAILURE): Response where FAILURE : HttpFailure, FAILURE : HttpFailure.Declared = Response.failure(failure, HttpFailure.acmeJsonSerde)
