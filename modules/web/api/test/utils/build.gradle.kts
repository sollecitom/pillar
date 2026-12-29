plugins {
    id("sollecitom.kotlin-test-support-conventions")
    id("sollecitom.maven-publish-conventions")
}

dependencies {
    api(libs.swissknife.test.containers.utils)
    api(libs.swissknife.core.test.utils)
    api(projects.webApiUtils)
    api(projects.webApiDomain)
    api(libs.swissknife.web.api.test.utils)

    implementation(libs.swissknife.core.domain)
    implementation(projects.jsonSerializationWebApi)

    testImplementation(libs.swissknife.test.utils)
    testImplementation(libs.swissknife.kotlin.failure.policy)
}
