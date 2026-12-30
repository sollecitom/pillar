package sollecitom.libs.pillar.json.schema.rules.specs

import assertk.assertThat
import assertk.assertions.isEqualTo
import sollecitom.libs.swissknife.compliance.checker.domain.ComplianceRuleSet
import sollecitom.libs.swissknife.compliance.checker.domain.checkAgainstRules
import sollecitom.libs.swissknife.compliance.checker.test.utils.isCompliant
import sollecitom.libs.swissknife.compliance.checker.test.utils.isNotCompliantWithOnlyViolation
import sollecitom.libs.swissknife.json.utils.JsonSchema
import sollecitom.libs.swissknife.json.utils.asSchema
import sollecitom.libs.swissknife.json.utils.checker.rules.BoundedRecursivePatternRule
import org.json.JSONObject
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
internal interface BoundedRecursivePatternsTestSpecification {

    val rules: ComplianceRuleSet<JsonSchema>

    @Test
    fun `a pattern repeating a group without bound needs a bounded maxLength`() {

        val propertyName = "host"
        val schema = withProperty(propertyName, """{"type": "string", "pattern": "^([a-z]+\\.)+[a-z]+${'$'}"}""")

        val result = schema.checkAgainstRules(rules)

        assertThat(result).isNotCompliantWithOnlyViolation<BoundedRecursivePatternRule.Violation, JsonSchema> { violation ->

            assertThat(violation.path).isEqualTo(listOf(propertyName))
        }
    }

    @Test
    fun `a pattern repeating a group without bound, with a maxLength within the maximum`() {

        val schema = withProperty("host", """{"type": "string", "maxLength": ${BoundedRecursivePatternRule.MAXIMUM_LENGTH}, "pattern": "^([a-z]+\\.)+[a-z]+${'$'}"}""")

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
