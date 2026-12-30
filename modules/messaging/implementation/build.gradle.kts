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
    implementation(libs.swissknife.kotlin.failure.policy)
    testImplementation(libs.swissknife.ddd.test.utils)
    testImplementation(libs.swissknife.logger.test.utils)
    testImplementation(projects.messagingTestUtils)
    testImplementation(libs.swissknife.logging.standard.slf4j.configuration)
}
