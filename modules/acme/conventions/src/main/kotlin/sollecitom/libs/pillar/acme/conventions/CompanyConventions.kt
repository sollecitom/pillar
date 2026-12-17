package sollecitom.libs.pillar.acme.conventions

import sollecitom.libs.pillar.acme.business.domain.Acme
import sollecitom.libs.pillar.acme.business.domain.Example
import sollecitom.libs.pillar.acme.locale.LocaleConventions
import sollecitom.libs.pillar.http.api.conventions.HttpApiConventions
import sollecitom.libs.pillar.http.api.conventions.companyWide
import sollecitom.libs.pillar.messaging.conventions.AcmeMessagePropertyNames
import sollecitom.libs.pillar.messaging.conventions.MessagingConventions
import sollecitom.libs.pillar.service.conventions.ContainerBasedTestConventions
import sollecitom.libs.pillar.service.conventions.LoggingConventions
import sollecitom.libs.pillar.service.conventions.MonitoringConventions
import sollecitom.libs.swissknife.web.api.utils.api.HttpApiDefinition

/** Aggregates all company-wide convention interfaces. Implement this to adopt the full set of Acme conventions. */
interface CompanyConventions : MonitoringConventions, LoggingConventions, ContainerBasedTestConventions, MessagingConventions, LocaleConventions, HttpApiConventions

object AcmeConventions : CompanyConventions, LocaleConventions by Acme,
    MessagingConventions by AcmeMessagePropertyNames, HttpApiConventions by HttpApiDefinition.companyWide

object ExampleConventions : CompanyConventions, LocaleConventions by Example,
    MessagingConventions by AcmeMessagePropertyNames, HttpApiConventions by HttpApiDefinition.companyWide
