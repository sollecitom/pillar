package sollecitom.libs.pillar.json.schema.rules.specs

import assertk.assertThat
import org.json.JSONObject
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import sollecitom.libs.swissknife.compliance.checker.domain.ComplianceRuleSet
import sollecitom.libs.swissknife.compliance.checker.domain.checkAgainstRules
import sollecitom.libs.swissknife.compliance.checker.test.utils.isCompliant
import sollecitom.libs.swissknife.compliance.checker.test.utils.isNotCompliantWithOnlyViolation
import sollecitom.libs.swissknife.json.utils.JsonSchema
import sollecitom.libs.swissknife.json.utils.asSchema
import sollecitom.libs.swissknife.json.utils.checker.rules.BoundedSchemaNestingRule

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
internal interface BoundedSchemaNestingTestSpecification {

    val rules: ComplianceRuleSet<JsonSchema>

    @Test
    fun `a schema referring to itself is refused`() {

        val schema = withProperty("next", """{"${'$'}ref": "#"}""")

        val result = schema.checkAgainstRules(rules)

        assertThat(result).isNotCompliantWithOnlyViolation<BoundedSchemaNestingRule.Cycle, JsonSchema> { }
    }

    @Test
    fun `a schema nesting values a few levels deep is accepted`() {

        val schema = withProperty("inner", """{"type": "object", "additionalProperties": false, "properties": {"name": {"type": "string"}}}""")

        val result = schema.checkAgainstRules(rules)

        assertThat(result).isCompliant()
    }

    private fun withProperty(name: String, property: String): JsonSchema = """
        {
            "${"$"}schema": "https://json-schema.org/draft/2020-12/schema",
            "type": "object",
            "additionalProperties": false,
            "properties": {
                "$name": $property
            }
        }
    """.trimIndent().let(::JSONObject).asSchema()
}
