package sollecitom.libs.pillar.acme.business.domain

import sollecitom.libs.swissknife.core.domain.identity.StringId
import sollecitom.libs.swissknife.core.domain.text.Name
import sollecitom.libs.swissknife.correlation.core.domain.context.InvocationContext
import sollecitom.libs.swissknife.correlation.core.domain.context.localeOrNull
import sollecitom.libs.swissknife.correlation.core.domain.tenancy.Tenant
import sollecitom.libs.pillar.acme.locale.LocaleConventions
import java.util.Locale

/** Acme tenant identity, locale and roles. */
object Acme : LocaleConventions {

    /** The default tenant representing the Acme company. */
    val tenant = Tenant(id = StringId("acme.com"))
    val roles get() = AcmeRoles

    override val defaultLocale: Locale = Locale.UK
}

/** Resolves the locale from the current invocation context, falling back to the company default. */
context(invocationContext: InvocationContext<*>)
val locale: Locale get() = invocationContext.localeOrNull ?: Acme.defaultLocale