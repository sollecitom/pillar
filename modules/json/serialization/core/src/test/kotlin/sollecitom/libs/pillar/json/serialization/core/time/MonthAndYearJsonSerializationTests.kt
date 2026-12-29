package sollecitom.libs.pillar.json.serialization.core.time

import sollecitom.libs.swissknife.kotlin.failure.policy.catchingFailures
import assertk.assertThat
import kotlinx.datetime.Month
import kotlinx.datetime.YearMonth
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.junit.jupiter.api.TestInstance.Lifecycle.PER_CLASS
import sollecitom.libs.pillar.json.serialization.test.utils.AcmeJsonSerdeTestSpecification
import sollecitom.libs.swissknife.test.utils.assertions.failedThrowing

@TestInstance(PER_CLASS)
class MonthAndYearJsonSerializationTests : AcmeJsonSerdeTestSpecification<YearMonth> {

    override val jsonSerde get() = YearMonth.jsonSerde

    override fun parameterizedArguments() = listOf(
        "january" to YearMonth(year = 2024, month = Month.JANUARY),
        "december" to YearMonth(year = 1999, month = Month.DECEMBER),
        "far-future" to YearMonth(year = 2150, month = Month.JULY)
    )

    @Test
    fun `a year beyond the range of an Int is refused, not wrapped into range`() {

        val yearWrappingTo2024 = (1L shl 32) + 2024
        val json = jsonSerde.serialize(YearMonth(year = 2024, month = Month.JANUARY)).put("year", yearWrappingTo2024)

        val result = catchingFailures { jsonSerde.deserialize(json) }

        assertThat(result).failedThrowing<IllegalArgumentException>()
    }
}
