package sollecitom.libs.pillar.web.api.test.utils

import assertk.assertThat
import assertk.assertions.isEqualTo
import assertk.assertions.isNotEmpty
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.junit.jupiter.api.TestInstance.Lifecycle.PER_CLASS
import sollecitom.libs.pillar.web.api.domain.failure.acme.AcmeReason
import sollecitom.libs.swissknife.test.utils.types.sealedLeaves

@TestInstance(PER_CLASS)
class AcmeReasonSamplesTests {

    @Test
    fun `every reason Acme's conventions declare has a sample`() {

        val reasons = AcmeReason::class.java.sealedLeaves
        val sampled: Set<Class<*>> = AcmeReason.samples.map { it.javaClass }.toSet()

        assertThat(reasons).isNotEmpty()
        assertThat(sampled).isEqualTo(reasons)
    }
}
