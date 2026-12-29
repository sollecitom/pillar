package sollecitom.libs.pillar.json.serialization.web.api

import org.junit.jupiter.api.TestInstance
import org.junit.jupiter.api.TestInstance.Lifecycle.PER_CLASS
import sollecitom.libs.pillar.json.serialization.test.utils.AcmeJsonSerdeTestSpecification
import sollecitom.libs.pillar.web.api.domain.failure.acme.AcmeReason
import sollecitom.libs.pillar.web.api.test.utils.samples
import sollecitom.libs.swissknife.json.utils.serde.JsonSerde
import sollecitom.libs.swissknife.web.api.domain.failure.HttpFailure
import sollecitom.libs.swissknife.web.api.domain.failure.http.HttpReason
import sollecitom.libs.swissknife.web.api.test.utils.samples

/**
 * Every reason an Acme service answers with, swissknife's and Acme's, is written, read back, and valid against the catalogue's strict `HttpFailure.json`, so the wire and the published schema can't drift.
 * The serde itself reads leniently and carries no schema, so the strict one is handed to this test alone.
 */
@TestInstance(PER_CLASS)
class HttpFailureJsonSerializationTests : AcmeJsonSerdeTestSpecification<HttpFailure> {

    override val jsonSerde: JsonSerde.SchemaAware<HttpFailure> = object : JsonSerde.SchemaAware<HttpFailure>, JsonSerde<HttpFailure> by HttpFailure.acmeJsonSerde {
        override val schema get() = HttpFailure.acmeJsonSchema
    }

    override fun parameterizedArguments() = (HttpReason.samples + AcmeReason.samples).map { "${it.reason.value} $it" to it as HttpFailure }
}
