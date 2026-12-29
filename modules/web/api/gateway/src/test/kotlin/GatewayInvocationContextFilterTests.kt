package sollecitom.libs.pillar.web.api.gateway

import assertk.assertThat
import assertk.assertions.isEqualTo
import org.http4k.core.Method.GET
import org.http4k.core.Request
import org.http4k.core.RequestSource
import org.http4k.core.Response
import org.http4k.core.Status.Companion.OK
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
}
