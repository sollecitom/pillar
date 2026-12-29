package sollecitom.libs.pillar.avro.serialization.core.time

import sollecitom.libs.swissknife.kotlin.failure.policy.catchingFailures
import assertk.assertThat
import assertk.assertions.hasMessage
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.Month
import kotlinx.datetime.TimeZone
import kotlinx.datetime.YearMonth
import kotlinx.datetime.minus
import kotlinx.datetime.plus
import kotlinx.datetime.todayIn
import kotlinx.datetime.yearMonth
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.junit.jupiter.api.TestInstance.Lifecycle.PER_CLASS
import sollecitom.libs.pillar.avro.serialization.test.utils.AcmeAvroSerdeTestSpecification
import sollecitom.libs.pillar.avro.serialization.test.utils.serializeWithUnknownEnumSymbol
import sollecitom.libs.swissknife.core.test.utils.testProvider
import sollecitom.libs.swissknife.core.utils.Generators
import sollecitom.libs.swissknife.test.utils.assertions.failedThrowing

@TestInstance(PER_CLASS)
class MonthAndYearAvroSerdeTests : AcmeAvroSerdeTestSpecification<YearMonth>, Generators by Generators.testProvider {

    override val avroSerde = YearMonth.avroSerde

    override fun parameterizedArguments() = listOf(
        "now" to today().yearMonth,
        "3 years ago" to today().minus(3, DateTimeUnit.YEAR).yearMonth,
        "in 11 years" to today().plus(11, DateTimeUnit.YEAR).yearMonth,
        "5 months ago" to today().minus(5, DateTimeUnit.MONTH).yearMonth,
        "in 41 months" to today().plus(41, DateTimeUnit.MONTH).yearMonth,
    )

    private fun today() = clock.todayIn(TimeZone.UTC)

    @Test
    fun `an unknown month fails with a clear error`() {

        val record = avroSerde.serializeWithUnknownEnumSymbol(YearMonth(2026, Month.OCTOBER), fieldName = "month")
        val result = catchingFailures { avroSerde.deserialize(record) }

        assertThat(result).failedThrowing<IllegalStateException>().hasMessage("Field 'month' is 'UNKNOWN': the writer used a symbol this reader doesn't know")
    }
}
