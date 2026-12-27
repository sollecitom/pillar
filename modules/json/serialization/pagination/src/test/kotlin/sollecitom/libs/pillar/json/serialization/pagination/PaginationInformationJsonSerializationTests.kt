package sollecitom.libs.pillar.json.serialization.pagination

import sollecitom.libs.pillar.json.serialization.test.utils.AcmeJsonSerdeTestSpecification
import sollecitom.libs.swissknife.core.test.utils.testProvider
import sollecitom.libs.swissknife.core.utils.Generators
import sollecitom.libs.swissknife.pagination.domain.Pagination
import sollecitom.libs.swissknife.pagination.test.utils.create
import org.junit.jupiter.api.TestInstance
import org.junit.jupiter.api.TestInstance.Lifecycle.PER_CLASS

@TestInstance(PER_CLASS)
class PaginationInformationJsonSerializationTests : AcmeJsonSerdeTestSpecification<Pagination.Information>, Generators by Generators.testProvider {

    override val jsonSerde get() = Pagination.Information.jsonSerde

    override fun parameterizedArguments() = listOf(
        "random" to Pagination.Information.create(),
        "without-continuation-token" to Pagination.Information.create(continuationToken = null),
    )
}