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
    implementation(libs.swissknife.core.domain)
    implementation(projects.messagingConventions)
    implementation(projects.correlationLoggingUtils)
    testImplementation(libs.swissknife.ddd.test.utils)
    testImplementation(projects.messagingTestUtils)
    testImplementation(libs.swissknife.logging.standard.slf4j.configuration)
}
