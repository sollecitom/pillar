plugins {
    id("sollecitom.kotlin-test-support-conventions")
    id("sollecitom.maven-publish-conventions")
}

dependencies {
    implementation(projects.messagingImplementation)
    implementation(projects.messagingConventions)
    api(projects.messagingDomain)
    api(libs.swissknife.messaging.test.utils)
}