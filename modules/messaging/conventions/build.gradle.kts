plugins {
    id("sollecitom.kotlin-shared-conventions")
    id("sollecitom.maven-publish-conventions")
}

dependencies {
    api(libs.swissknife.messaging.domain)

    testImplementation(libs.swissknife.test.utils)
}