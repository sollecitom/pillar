plugins {
    id("sollecitom.kotlin-shared-conventions")
    id("sollecitom.maven-publish-conventions")
}

dependencies {
    api(libs.swissknife.openapi.checking.checker)

    implementation(libs.swissknife.kotlin.extensions)
    implementation(libs.swissknife.json.utils)

    testImplementation(libs.swissknife.openapi.checking.test.utils)
    testImplementation(libs.swissknife.kotlin.extensions)
    testImplementation(libs.swissknife.resource.utils)

    testRuntimeOnly(libs.swissknife.logger.slf4j.adapter)
}