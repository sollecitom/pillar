plugins {
    id("sollecitom.kotlin-shared-conventions")
    id("sollecitom.maven-publish-conventions")
}

dependencies {
    api(libs.swissknife.openapi.provider)

    testImplementation(libs.swissknife.test.utils)
}
