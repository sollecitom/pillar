plugins {
    id("sollecitom.kotlin-shared-conventions")
    id("sollecitom.maven-publish-conventions")
}

dependencies {
    api(libs.swissknife.json.utils)

    implementation(libs.swissknife.kotlin.extensions)

    testImplementation(libs.swissknife.json.test.utils)
    testImplementation(libs.swissknife.kotlin.extensions)
    testImplementation(libs.swissknife.resource.utils)
    testImplementation(libs.swissknife.logging.standard.slf4j.configuration)
}