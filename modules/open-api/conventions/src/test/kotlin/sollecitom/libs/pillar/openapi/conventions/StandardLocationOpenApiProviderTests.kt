package sollecitom.libs.pillar.openapi.conventions

import assertk.assertThat
import assertk.assertions.isEqualTo
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.junit.jupiter.api.TestInstance.Lifecycle.PER_CLASS
import sollecitom.libs.swissknife.openapi.provider.provider.OpenApiProvider

@TestInstance(PER_CLASS)
class StandardLocationOpenApiProviderTests {

    @Test
    fun `reading the definition a service ships at the standard location`() {

        val provider = OpenApiProvider.WithStandardLocation

        val definition = provider.openApi

        assertThat(definition.info.title).isEqualTo(TITLE_OF_THE_SHIPPED_DEFINITION)
    }

    private companion object {
        // The title in src/test/resources/api/api.yaml, standing in for a definition a service ships.
        const val TITLE_OF_THE_SHIPPED_DEFINITION = "Definition shipped at the standard location"
    }
}
