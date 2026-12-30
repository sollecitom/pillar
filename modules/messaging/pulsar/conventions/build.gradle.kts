plugins {
    id("sollecitom.kotlin-shared-adapter-conventions")
    id("sollecitom.maven-publish-conventions")
}

dependencies {
    api(libs.swissknife.pulsar.messaging.adapter)
    api(libs.swissknife.configuration.domain)
    implementation(projects.messagingImplementation)

    testImplementation(libs.swissknife.test.utils)
    testImplementation(libs.swissknife.core.test.utils)
}
