plugins {
    id("sollecitom.kotlin-shared-conventions")
    id("sollecitom.maven-publish-conventions")
}

dependencies {
    api(libs.swissknife.messaging.domain)
    api(libs.swissknife.ddd.domain)
    api(libs.swissknife.avro.serialization.utils)
}