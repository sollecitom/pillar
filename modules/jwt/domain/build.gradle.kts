plugins {
    id("sollecitom.kotlin-shared-domain-conventions")
    id("sollecitom.maven-publish-conventions")
}

dependencies {
    api(libs.swissknife.core.domain)
    api(libs.swissknife.jwt.domain)
    api(libs.swissknife.json.utils)
    api(projects.acmeBusinessDomain)

    testImplementation(libs.swissknife.test.utils)
}