plugins {
    id("sollecitom.kotlin-shared-conventions")
    id("sollecitom.maven-publish-conventions")
}

dependencies {
    api(projects.webApiDomain)
    api(libs.swissknife.web.api.json.serialization)

    implementation(libs.acme.schema.catalogue.json.common)

    testImplementation(projects.jsonSerializationTestUtils)
    testImplementation(projects.webApiTestUtils)
    testImplementation(libs.swissknife.web.api.test.utils)
    testImplementation(libs.swissknife.test.utils)
    testImplementation(libs.swissknife.kotlin.failure.policy)
}
