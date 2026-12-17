package sollecitom.libs.pillar.acme.business.domain

import sollecitom.libs.swissknife.core.domain.identity.StringId
import sollecitom.libs.swissknife.core.domain.text.Name
import sollecitom.libs.swissknife.correlation.core.domain.context.InvocationContext
import sollecitom.libs.swissknife.correlation.core.domain.context.localeOrNull
import sollecitom.libs.swissknife.correlation.core.domain.tenancy.Tenant
import sollecitom.libs.pillar.acme.locale.LocaleConventions
import java.util.Locale

/** Example tenant used for demos and testing. Scheduled for removal. */
// TODO remove
object Example : LocaleConventions {

    val serviceName = "example".let(::Name)
    val tenant = Tenant(id = StringId("example.com"))
    val roles get() = AcmeRoles

    override val defaultLocale: Locale = Locale.UK
}