package sollecitom.libs.pillar.web.api.domain.failure.acme

import org.http4k.core.Status
import sollecitom.libs.swissknife.web.api.domain.failure.HttpFailure
import sollecitom.libs.swissknife.web.api.domain.failure.ReasonName

/** The operation requires a customer to scope it to, but the invocation's access has none. */
data object CustomerRequired : HttpFailure.Refused, AcmeReason {

    override val reason = ReasonName("acme.customer-required")
    override val status = Status.FORBIDDEN
}

/** The [CustomerRequired] refusal. */
val HttpFailure.Refused.Companion.customerRequired: CustomerRequired get() = CustomerRequired
