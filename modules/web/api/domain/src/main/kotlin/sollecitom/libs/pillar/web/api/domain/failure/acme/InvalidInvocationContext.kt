package sollecitom.libs.pillar.web.api.domain.failure.acme

import org.http4k.core.Status
import sollecitom.libs.swissknife.web.api.domain.failure.HttpFailure
import sollecitom.libs.swissknife.web.api.domain.failure.ReasonName

/** The invocation context the request carries, or the gateway builds from it, is missing parts, repeated or invalid. */
data object InvalidInvocationContext : HttpFailure.Refused, AcmeReason {

    override val reason = ReasonName("acme.invalid-invocation-context")
    override val status = Status.BAD_REQUEST
}

/** The [InvalidInvocationContext] refusal. */
val HttpFailure.Refused.Companion.invalidInvocationContext: InvalidInvocationContext get() = InvalidInvocationContext
