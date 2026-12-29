package sollecitom.libs.pillar.web.api.gateway

import sollecitom.libs.swissknife.kotlin.failure.policy.catchingFailures
import assertk.assertThat
import assertk.assertions.isEqualTo
import assertk.assertions.isNotSameInstanceAs
import assertk.assertions.isSameInstanceAs
import org.jose4j.jwt.consumer.InvalidJwtException
import org.json.JSONObject
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.junit.jupiter.api.TestInstance.Lifecycle.PER_CLASS
import org.junit.jupiter.api.assertThrows
import sollecitom.libs.swissknife.jwt.domain.JwtIssuer
import sollecitom.libs.swissknife.jwt.domain.RSA
import sollecitom.libs.swissknife.jwt.domain.StringOrURI
import sollecitom.libs.swissknife.jwt.jose4j.issuer.newRSAJwtIssuer
import sollecitom.libs.swissknife.jwt.jose4j.processor.newJwtProcessorConfiguration
import sollecitom.libs.swissknife.kotlin.extensions.throwables.catchingFailures
import sollecitom.libs.swissknife.test.utils.assertions.failedThrowing
import java.security.KeyPairGenerator
import kotlin.time.Clock
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.nanoseconds
import kotlin.time.Instant

@TestInstance(PER_CLASS)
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
        assertThrows<InvalidJwtException> { verifier.verify(token, "a", now + 2.minutes) }
        current = issuer("issuer-a")
        assertThrows<Exception> { verifier.verify(token, "a", now) }
    }

    @Test
    fun `verifying a token again before the cache expiry`() {

        val now = Clock.System.now()
        val issuer = issuer("issuer-a")
        val verifier = GatewayTokenVerifier(100, 10.minutes, newJwtProcessorConfiguration(), { issuer }, { "orders" })
        val token = issuer.tokenFor(audience = "orders", issuedAt = now)
        val verified = verifier.verify(token, "a", now)

        val verifiedAgain = verifier.verify(token, "a", now + 10.minutes - 1.nanoseconds)

        assertThat(verifiedAgain).isSameInstanceAs(verified)
    }

    @Test
    fun `verifying a token again once the cache expiry has passed on the caller's clock`() {

        val now = Clock.System.now()
        val issuer = issuer("issuer-a")
        val verifier = GatewayTokenVerifier(100, 10.minutes, newJwtProcessorConfiguration(), { issuer }, { "orders" })
        val token = issuer.tokenFor(audience = "orders", issuedAt = now)
        val verified = verifier.verify(token, "a", now)

        val verifiedAgain = verifier.verify(token, "a", now + 10.minutes)

        assertThat(verifiedAgain).isNotSameInstanceAs(verified)
    }

    @Test
    fun `verifying a token on the caller's clock, before its expiry, while the system clock has passed it`() {

        val now = Clock.System.now() - 3.hours
        val issuer = issuer("issuer-a")
        val verifier = GatewayTokenVerifier(100, 10.minutes, newJwtProcessorConfiguration(), { issuer }, { "orders" })
        val token = issuer.tokenFor(audience = "orders", issuedAt = now)

        val verified = verifier.verify(token, "a", now)

        assertThat(verified.subject).isEqualTo("test")
    }

    @Test
    fun `attempting to create a verifier with a negative cache expiry`() {

        val issuer = issuer("issuer-a")

        val attempt = catchingFailures { GatewayTokenVerifier(100, (-1).minutes, newJwtProcessorConfiguration(), { issuer }, { "orders" }) }

        assertThat(attempt).failedThrowing<IllegalArgumentException>()
    }

    private fun JwtIssuer.tokenFor(audience: String, issuedAt: Instant) = issueJwt(JSONObject().put("iss", id.value).put("sub", "test").put("aud", audience).put("iat", issuedAt.epochSeconds).put("exp", (issuedAt + 1.hours).epochSeconds))
}
