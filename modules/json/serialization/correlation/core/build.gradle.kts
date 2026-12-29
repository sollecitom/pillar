plugins {
    id("sollecitom.kotlin-shared-conventions")
    id("sollecitom.maven-publish-conventions")
}

dependencies {
    api(libs.swissknife.correlation.core.domain)
    api(libs.swissknife.json.utils)
    api(projects.jsonSerializationCore)

    implementation(libs.swissknife.kotlin.extensions)
    implementation(projects.acmeLocale)
    implementation(libs.acme.schema.catalogue.json.common)

    testImplementation(projects.jsonSerializationTestUtils)
    testImplementation(libs.swissknife.correlation.core.test.utils)
    testImplementation(libs.swissknife.core.test.utils)
    testImplementation(libs.swissknife.test.utils)
    testImplementation(libs.swissknife.kotlin.failure.policy)
}