package sollecitom.libs.pillar.json.serialization.web.api

import sollecitom.libs.pillar.web.api.domain.failure.acme.AcmeReason
import sollecitom.libs.pillar.web.api.domain.failure.acme.AuthenticatedAccessRequired
import sollecitom.libs.pillar.web.api.domain.failure.acme.CustomerRequired
import sollecitom.libs.pillar.web.api.domain.failure.acme.InvalidInvocationContext
import sollecitom.libs.pillar.web.api.domain.failure.acme.UnauthenticatedAccessRequired
import sollecitom.libs.swissknife.json.utils.jsonSchemaAt
import sollecitom.libs.swissknife.json.utils.serde.JsonSerde
import sollecitom.libs.swissknife.web.api.domain.failure.HttpFailure
import sollecitom.libs.swissknife.web.api.domain.failure.http.HttpReason
import sollecitom.libs.swissknife.web.api.json.serialization.HttpFailureJsonSerde
import sollecitom.libs.swissknife.web.api.json.serialization.HttpReasonJsonCodec
import sollecitom.libs.swissknife.web.api.json.serialization.jsonCodecs
import sollecitom.libs.swissknife.web.api.json.serialization.withoutFacts

/** The codecs of the reasons Acme's conventions declare. */
val AcmeReason.Companion.jsonCodecs: Set<HttpReasonJsonCodec<*>>
    get() = setOf(
        HttpReasonJsonCodec.withoutFacts(InvalidInvocationContext),
        HttpReasonJsonCodec.withoutFacts(AuthenticatedAccessRequired),
        HttpReasonJsonCodec.withoutFacts(UnauthenticatedAccessRequired),
        HttpReasonJsonCodec.withoutFacts(CustomerRequired),
    )

/**
 * The serde of the failures an Acme service answers with, swissknife's transport reasons and Acme's own, as `application/problem+json` bodies.
 * Its schema is the catalogue's `HttpFailure.json`, which describes each of those reasons exactly.
 */
val HttpFailure.Companion.acmeJsonSerde: JsonSerde.SchemaAware<HttpFailure> get() = AcmeHttpFailureJsonSerde

private object AcmeHttpFailureJsonSerde : JsonSerde.SchemaAware<HttpFailure>, JsonSerde<HttpFailure> by HttpFailureJsonSerde(HttpReason.jsonCodecs + AcmeReason.jsonCodecs) {

    private const val SCHEMA_LOCATION = "json/schemas/acme/common/web/api/HttpFailure.json"
    override val schema by lazy { jsonSchemaAt(SCHEMA_LOCATION) }
}
