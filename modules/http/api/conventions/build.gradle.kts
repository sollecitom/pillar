plugins {
    id("sollecitom.kotlin-shared-http-adapter-conventions")
    id("sollecitom.maven-publish-conventions")
}

dependencies {
    api(libs.swissknife.web.api.utils)

    testImplementation(libs.swissknife.test.utils)
}