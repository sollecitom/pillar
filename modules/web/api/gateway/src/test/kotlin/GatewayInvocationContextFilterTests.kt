package sollecitom.libs.pillar.web.api.gateway

import assertk.assertThat
import assertk.assertions.contains
import assertk.assertions.doesNotContain
import assertk.assertions.isEqualTo
import org.http4k.core.Method.GET
import org.http4k.core.Request
import org.http4k.core.RequestSource
import org.http4k.core.Response
import org.http4k.core.Status.Companion.BAD_REQUEST
import org.http4k.core.Status.Companion.OK
import org.json.JSONObject
import sollecitom.libs.swissknife.jwt.domain.RSA
import sollecitom.libs.swissknife.jwt.domain.StringOrURI
import sollecitom.libs.swissknife.jwt.jose4j.issuer.newRSAJwtIssuer
import sollecitom.libs.swissknife.logger.test.utils.withCapturedLogsOf
import java.security.KeyPairGenerator
import kotlin.time.Duration.Companion.hours
import org.http4k.core.then
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.junit.jupiter.api.TestInstance.Lifecycle.PER_CLASS
import sollecitom.libs.swissknife.core.domain.identity.factory.invoke
import sollecitom.libs.swissknife.core.utils.Generators
import sollecitom.libs.swissknife.core.utils.from
import sollecitom.libs.swissknife.jwt.jose4j.processor.newJwtProcessorConfiguration
import sollecitom.libs.swissknife.web.api.utils.headers.HttpHeaderNames
import sollecitom.libs.swissknife.web.api.utils.headers.of

@TestInstance(PER_CLASS)
class GatewayInvocationContextFilterTests {

    private val generators = Generators.from()
    private val headerNames = HttpHeaderNames.of(companyName = "acme")

    @Test
    fun `receiving a request from an IPv6 client, whose address Jetty writes in brackets`() {

        val gateway = GatewayInvocationContextFilter(headerNames, GatewayInvocationContextFilter.defaultCacheExpiry, GatewayInvocationContextFilter.defaultCacheMaximumSize, newJwtProcessorConfiguration(), { error("this test sends no bearer token") }, generators, generators, generators).then { Response(OK) }
        val request = Request(GET, "/").source(RequestSource(address = "[::1]")).header(headerNames.gateway.externalInvocationId, generators.newId().stringValue).header(headerNames.gateway.externalActionId, generators.newId().stringValue)

        val response = gateway(request)

        assertThat(response.status).isEqualTo(OK)
    }

    @Test
    fun `receiving a request whose bearer token has expired`() {

        val issuer = newRSAJwtIssuer(KeyPairGenerator.getInstance("RSA").apply { initialize(3072) }.generateKeyPair(), RSA.Variant.RSA_256, StringOrURI("issuer"), "key")
        val subject = "a subject the log mustn't show"
        val issuedAt = generators.clock.now() - 2.hours
        val token = issuer.issueJwt(JSONObject().put("iss", issuer.id.value).put("sub", subject).put("aud", AUTHORITY).put("iat", issuedAt.epochSeconds).put("exp", (issuedAt + 1.hours).epochSeconds))
        val gateway = GatewayInvocationContextFilter(headerNames, GatewayInvocationContextFilter.defaultCacheExpiry, GatewayInvocationContextFilter.defaultCacheMaximumSize, newJwtProcessorConfiguration(), { issuer }, generators, generators, generators).then { Response(OK) }
        val request = Request(GET, "http://$AUTHORITY/").header("Authorization", "Bearer $token").header(headerNames.gateway.externalInvocationId, generators.newId().stringValue).header(headerNames.gateway.externalActionId, generators.newId().stringValue)

        val (response, logs) = withCapturedLogsOf(GatewayInvocationContextFilter) { gateway(request) }

        assertThat(response.status).isEqualTo(BAD_REQUEST)
        assertThat(logs.single().message).contains("jose4j error codes")
        assertThat(logs.single().message).doesNotContain(subject)
    }

    private companion object {
        const val AUTHORITY = "shop.example"
    }
}
