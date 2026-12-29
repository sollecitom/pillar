package sollecitom.libs.pillar.json.serialization.web.api

import org.junit.jupiter.api.TestInstance
import org.junit.jupiter.api.TestInstance.Lifecycle.PER_CLASS
import sollecitom.libs.pillar.json.serialization.test.utils.AcmeJsonSerdeTestSpecification
import sollecitom.libs.pillar.web.api.domain.failure.acme.AcmeReason
import sollecitom.libs.pillar.web.api.test.utils.samples
import sollecitom.libs.swissknife.web.api.domain.failure.HttpFailure
import sollecitom.libs.swissknife.web.api.domain.failure.http.HttpReason
import sollecitom.libs.swissknife.web.api.test.utils.samples

/** Every reason an Acme service answers with, swissknife's and Acme's, is written, read back, and valid against the catalogue's `HttpFailure.json`, so the wire and the published schema can't drift. */
@TestInstance(PER_CLASS)
class HttpFailureJsonSerializationTests : AcmeJsonSerdeTestSpecification<HttpFailure> {

    override val jsonSerde get() = HttpFailure.acmeJsonSerde

    override fun parameterizedArguments() = (HttpReason.samples + AcmeReason.samples).map { it.reason.value to it }
}
