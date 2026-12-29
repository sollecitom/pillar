package sollecitom.libs.pillar.web.api.domain.failure.acme

import sollecitom.libs.swissknife.web.api.domain.failure.HttpFailure

/**
 * The reasons Acme's conventions declare, each named `acme.<reason>`.
 * Sealed, so every one lives in this package of this module, and the web API test utilities prove each one has a sample checked against the catalogue's `HttpFailure.json`.
 */
sealed interface AcmeReason : HttpFailure.Declared {

    companion object
}
