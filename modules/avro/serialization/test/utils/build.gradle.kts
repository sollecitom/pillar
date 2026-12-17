plugins {
    id("sollecitom.kotlin-test-support-conventions")
    id("sollecitom.maven-publish-conventions")
}

dependencies {
    api(projects.avroSchemaRules)
    api(projects.avroSerializationCore)
    api(libs.swissknife.avro.serialization.test.utils)
}