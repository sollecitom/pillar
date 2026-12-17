plugins {
    id("sollecitom.kotlin-test-support-conventions")
    id("sollecitom.maven-publish-conventions")
}

dependencies {
    api(libs.swissknife.test.containers.utils)
    api(libs.swissknife.core.test.utils)
    api(projects.webApiUtils)
    api(libs.swissknife.web.api.test.utils)

    implementation(projects.jsonSerializationWebApi)
}