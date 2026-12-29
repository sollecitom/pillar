package sollecitom.libs.pillar.web.api.domain.failure.acme

import org.http4k.core.Status
import sollecitom.libs.swissknife.web.api.domain.failure.HttpFailure
import sollecitom.libs.swissknife.web.api.domain.failure.ReasonName

/** The operation requires an authenticated access, but the invocation's access is unauthenticated. */
data object AuthenticatedAccessRequired : HttpFailure.Refused, AcmeReason {

    override val reason = ReasonName("acme.authenticated-access-required")
    override val status = Status.UNPROCESSABLE_ENTITY
}

/** The [AuthenticatedAccessRequired] refusal. */
val HttpFailure.Refused.Companion.authenticatedAccessRequired: AuthenticatedAccessRequired get() = AuthenticatedAccessRequired
