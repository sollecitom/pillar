package sollecitom.libs.pillar.web.api.gateway

import com.github.benmanes.caffeine.cache.Caffeine
import sollecitom.libs.swissknife.jwt.domain.JWT
import sollecitom.libs.swissknife.jwt.domain.JwtParty
import sollecitom.libs.swissknife.jwt.domain.JwtProcessor
import sollecitom.libs.swissknife.jwt.domain.isValidAtTime
import sollecitom.libs.swissknife.jwt.jose4j.processor.newJwtProcessor
import java.security.PublicKey
import kotlin.time.Duration
import kotlin.time.Instant
import kotlin.time.toJavaDuration

internal class GatewayTokenVerifier(
    maximumSize: Long,
    private val expiry: Duration,
    private val configuration: JwtProcessor.Configuration,
    private val issuerForDomain: (String) -> JwtParty,
    private val audienceForDomain: (String) -> String
) {

    private data class Key(val authority: String, val issuer: String, val publicKey: PublicKey, val audience: String, val token: String)

    // Stamped with the caller's time, so an entry expires on the caller's clock as well as on the system's, whichever comes first.
    private class Verified(val jwt: JWT, val at: Instant)

    private val verified = Caffeine.newBuilder().maximumSize(maximumSize).expireAfterWrite(expiry.toJavaDuration()).build<Key, Verified>()

    fun verify(token: String, authority: String, now: Instant): JWT {

        val issuer = issuerForDomain(authority)
        val audience = audienceForDomain(authority)
        require(audience.isNotBlank()) { "Missing audience for authority" }
        val key = Key(authority, issuer.id.value, issuer.publicKey, audience, token)
        verified.getIfPresent(key)?.takeIf { it.isUnexpiredAt(now) && it.jwt.isValidAtTime(now) }?.let { return it.jwt }
        val jwt = newJwtProcessor(issuer, configuration).readAndVerify(token, time = now)
        require(jwt.isValidAtTime(now) && jwt.audienceIds.any { it.value == audience }) { "Token is invalid for this audience or time" }
        verified.put(key, Verified(jwt, at = now))
        return jwt
    }

    private fun Verified.isUnexpiredAt(now: Instant) = now < at + expiry
}
