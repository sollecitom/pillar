package sollecitom.libs.pillar.web.api.gateway

import org.json.JSONObject
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import sollecitom.libs.swissknife.jwt.domain.RSA
import sollecitom.libs.swissknife.jwt.domain.StringOrURI
import sollecitom.libs.swissknife.jwt.jose4j.issuer.newRSAJwtIssuer
import sollecitom.libs.swissknife.jwt.jose4j.processor.newJwtProcessorConfiguration
import java.security.KeyPairGenerator
import kotlin.time.Clock
import kotlin.time.Duration.Companion.minutes

class GatewayTokenVerifierTests {
    private fun issuer(name: String) = newRSAJwtIssuer(
        KeyPairGenerator.getInstance("RSA").apply { initialize(3072) }.generateKeyPair(),
        RSA.Variant.RSA_256, StringOrURI(name), "key"
    )

    @Test
    fun `a cached signature does not authorise another domain audience or signing key`() {
        val now = Clock.System.now()
        val original = issuer("issuer-a")
        val other = issuer("issuer-b")
        var current = original
        var audience = "orders"
        val verifier = GatewayTokenVerifier(100, 10.minutes, newJwtProcessorConfiguration(),
            { if (it == "a") current else other }, { audience })
        val token = original.issueJwt(JSONObject()
            .put("iss", original.id.value).put("sub", "test").put("aud", audience)
            .put("iat", now.epochSeconds).put("exp", now.epochSeconds + 60))

        verifier.verify(token, "a", now)
        assertThrows<Exception> { verifier.verify(token, "b", now) }
        audience = "billing"
        assertThrows<IllegalArgumentException> { verifier.verify(token, "a", now) }
        audience = "orders"
        assertThrows<IllegalArgumentException> { verifier.verify(token, "a", now + 2.minutes) }
        current = issuer("issuer-a")
        assertThrows<Exception> { verifier.verify(token, "a", now) }
    }
}
