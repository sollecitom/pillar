package sollecitom.libs.pillar.web.api.test.utils

import sollecitom.libs.pillar.web.api.domain.failure.acme.AcmeReason
import sollecitom.libs.pillar.web.api.domain.failure.acme.InvalidInvocationContext
import sollecitom.libs.pillar.web.api.domain.failure.acme.authenticatedAccessRequired
import sollecitom.libs.pillar.web.api.domain.failure.acme.customerRequired
import sollecitom.libs.pillar.web.api.domain.failure.acme.invalidInvocationContext
import sollecitom.libs.pillar.web.api.domain.failure.acme.unauthenticatedAccessRequired
import sollecitom.libs.swissknife.web.api.domain.failure.HttpFailure

/**
 * One sample of every reason Acme's conventions declare, and of every form of its facts, which the JSON serialization tests check against the catalogue's `HttpFailure.json`; this module's tests fail when a reason has no sample.
 * Each is a failure of its reason's code too.
 */
val AcmeReason.Companion.samples: Set<AcmeReason>
    get() = setOf(
        HttpFailure.Refused.invalidInvocationContext(source = InvalidInvocationContext.Source.Header(name = "x-acme-invocation-context", maximumOccurrences = 1, encoding = InvalidInvocationContext.Source.Header.Encoding.Base64Url, contentSchema = "/json/schemas/acme/common/correlation/context/InvocationContext.json")),
        HttpFailure.Refused.invalidInvocationContext(source = InvalidInvocationContext.Source.Gateway),
        HttpFailure.Refused.authenticatedAccessRequired,
        HttpFailure.Refused.unauthenticatedAccessRequired,
        HttpFailure.Refused.customerRequired,
    )
