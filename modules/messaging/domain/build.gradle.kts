plugins {
    id("sollecitom.kotlin-shared-domain-conventions")
    id("sollecitom.maven-publish-conventions")
}

dependencies {
    api(libs.swissknife.correlation.core.domain)
    api(libs.swissknife.ddd.domain)
    api(libs.swissknife.messaging.domain)
}