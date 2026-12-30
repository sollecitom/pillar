plugins {
    id("sollecitom.kotlin-shared-adapter-conventions")
    id("sollecitom.maven-publish-conventions")
}

dependencies {
    api(projects.messagingDomain)
    api(libs.swissknife.core.utils)
    api(libs.swissknife.messaging.domain)
    api(libs.swissknife.ddd.domain)
    api(libs.swissknife.logger.core)
    implementation(projects.messagingConventions)
    implementation(projects.correlationLoggingUtils)
    api(libs.swissknife.configuration.domain)
    testImplementation(libs.swissknife.ddd.test.utils)
    testImplementation(libs.swissknife.kotlin.failure.policy)
    testImplementation(projects.messagingTestUtils)
    testImplementation(libs.swissknife.logging.standard.slf4j.configuration)
}
