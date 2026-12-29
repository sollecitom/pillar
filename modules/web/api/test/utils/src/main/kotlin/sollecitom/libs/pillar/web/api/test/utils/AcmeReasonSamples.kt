package sollecitom.libs.pillar.web.api.test.utils

import sollecitom.libs.pillar.web.api.domain.failure.acme.AcmeReason
import sollecitom.libs.pillar.web.api.domain.failure.acme.authenticatedAccessRequired
import sollecitom.libs.pillar.web.api.domain.failure.acme.customerRequired
import sollecitom.libs.pillar.web.api.domain.failure.acme.invalidInvocationContext
import sollecitom.libs.pillar.web.api.domain.failure.acme.unauthenticatedAccessRequired
import sollecitom.libs.swissknife.web.api.domain.failure.HttpFailure

/** One sample of every reason Acme's conventions declare, which the JSON serialization tests check against the catalogue's `HttpFailure.json`; this module's tests fail when a reason has no sample. */
val AcmeReason.Companion.samples: Set<AcmeReason>
    get() = setOf(
        HttpFailure.Refused.invalidInvocationContext,
        HttpFailure.Refused.authenticatedAccessRequired,
        HttpFailure.Refused.unauthenticatedAccessRequired,
        HttpFailure.Refused.customerRequired,
    )
