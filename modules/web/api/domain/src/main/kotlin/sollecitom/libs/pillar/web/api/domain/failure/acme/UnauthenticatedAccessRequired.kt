package sollecitom.libs.pillar.web.api.domain.failure.acme

import org.http4k.core.Status
import sollecitom.libs.swissknife.web.api.domain.failure.HttpFailure
import sollecitom.libs.swissknife.web.api.domain.failure.ReasonName

/** The operation requires an unauthenticated access, but the invocation's access is authenticated. */
data object UnauthenticatedAccessRequired : HttpFailure.Refused, AcmeReason {

    override val reason = ReasonName("acme.unauthenticated-access-required")
    override val status = Status.UNPROCESSABLE_ENTITY
}

/** The [UnauthenticatedAccessRequired] refusal. */
val HttpFailure.Refused.Companion.unauthenticatedAccessRequired: UnauthenticatedAccessRequired get() = UnauthenticatedAccessRequired
