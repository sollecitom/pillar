plugins {
    id("sollecitom.kotlin-shared-domain-conventions")
    id("sollecitom.maven-publish-conventions")
}

dependencies {
    api(libs.swissknife.core.domain)
    api(projects.acmeLocale)
    api(libs.swissknife.correlation.core.domain)

    testImplementation(libs.swissknife.test.utils)
}