package sollecitom.libs.pillar.web.api.utils.endpoint

import assertk.assertThat
import assertk.assertions.isEqualTo
import org.http4k.core.Method.GET
import org.http4k.core.Request
import org.http4k.core.Response
import org.http4k.core.Status
import org.http4k.core.Status.Companion.OK
import org.http4k.core.with
import org.http4k.routing.bind
import org.http4k.routing.routes
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.junit.jupiter.api.TestInstance.Lifecycle.PER_CLASS
import sollecitom.libs.pillar.json.serialization.web.api.acmeJsonSerde
import sollecitom.libs.pillar.web.api.domain.failure.acme.AuthenticatedAccessRequired
import sollecitom.libs.pillar.web.api.domain.failure.acme.UnauthenticatedAccessRequired
import sollecitom.libs.swissknife.core.test.utils.testProvider
import sollecitom.libs.swissknife.core.utils.Generators
import sollecitom.libs.swissknife.correlation.core.domain.context.InvocationContext
import sollecitom.libs.swissknife.correlation.core.test.utils.context.authenticated
import sollecitom.libs.swissknife.correlation.core.test.utils.context.unauthenticated
import sollecitom.libs.swissknife.web.api.domain.failure.HttpFailure
import sollecitom.libs.swissknife.web.api.utils.receivedFailure
import sollecitom.libs.swissknife.web.api.utils.filters.correlation.InvocationContextKeys

@TestInstance(PER_CLASS)
class AccessRoutingTests : Generators by Generators.testProvider {

    private val handler = routes(
        "/authenticated" bind GET toAuthenticated { Response(OK) },
        "/unauthenticated" bind GET toUnauthenticated { Response(OK) },
    )

    @Test
    fun `an unauthenticated invocation of an operation requiring an authenticated access is refused`() {

        val response = handler(InvocationContext.unauthenticated().asRequest("/authenticated"))

        assertThat(response.status).isEqualTo(Status.UNPROCESSABLE_ENTITY)
        assertThat(response.receivedFailure(HttpFailure.acmeJsonSerde).failure).isEqualTo(AuthenticatedAccessRequired)
    }

    @Test
    fun `an authenticated invocation of an operation requiring an unauthenticated access is refused`() {

        val response = handler(InvocationContext.authenticated().asRequest("/unauthenticated"))

        assertThat(response.status).isEqualTo(Status.UNPROCESSABLE_ENTITY)
        assertThat(response.receivedFailure(HttpFailure.acmeJsonSerde).failure).isEqualTo(UnauthenticatedAccessRequired)
    }

    private fun InvocationContext<*>.asRequest(path: String) = Request(GET, path).with(InvocationContextKeys.key.mandatory of this, InvocationContextKeys.key.optional of this)
}
