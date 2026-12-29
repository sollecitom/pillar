package sollecitom.libs.pillar.json.serialization.correlation.core.toggles

import sollecitom.libs.swissknife.kotlin.failure.policy.catchingFailures
import assertk.assertThat
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.junit.jupiter.api.TestInstance.Lifecycle.PER_CLASS
import sollecitom.libs.swissknife.core.test.utils.testProvider
import sollecitom.libs.swissknife.core.utils.Generators
import sollecitom.libs.swissknife.correlation.core.domain.toggles.DecimalToggleValue
import sollecitom.libs.swissknife.correlation.core.domain.toggles.IntegerToggleValue
import sollecitom.libs.swissknife.correlation.core.domain.toggles.ToggleValue
import sollecitom.libs.swissknife.correlation.core.test.utils.toggles.decimal
import sollecitom.libs.swissknife.correlation.core.test.utils.toggles.integer
import sollecitom.libs.swissknife.test.utils.assertions.failedThrowing
import java.math.BigDecimal
import java.math.BigInteger

@TestInstance(PER_CLASS)
class ToggleValueNumberJsonSerializationTests : Generators by Generators.testProvider {

    @Test
    fun `an integer toggle value beyond the range of a Long is refused, not wrapped into range`() {

        val valueWrappingTo10 = BigInteger.TWO.pow(64) + BigInteger.TEN
        val json = IntegerToggleValue.jsonSerde.serialize(ToggleValue.integer(value = 10)).put("value", valueWrappingTo10)

        val result = catchingFailures { IntegerToggleValue.jsonSerde.deserialize(json) }

        assertThat(result).failedThrowing<IllegalArgumentException>()
    }

    @Test
    fun `an integer toggle value with a fraction is refused, not truncated`() {

        val json = IntegerToggleValue.jsonSerde.serialize(ToggleValue.integer(value = 10)).put("value", BigDecimal("10.5"))

        val result = catchingFailures { IntegerToggleValue.jsonSerde.deserialize(json) }

        assertThat(result).failedThrowing<IllegalArgumentException>()
    }

    @Test
    fun `a decimal toggle value beyond the range of a double is refused, not read as infinity`() {

        val json = DecimalToggleValue.jsonSerde.serialize(ToggleValue.decimal(value = 1.5)).put("value", BigDecimal("1e400"))

        val result = catchingFailures { DecimalToggleValue.jsonSerde.deserialize(json) }

        assertThat(result).failedThrowing<IllegalStateException>()
    }
}
