plugins {
    id("sollecitom.kotlin-shared-adapter-conventions")
    id("sollecitom.maven-publish-conventions")
}

dependencies {
    api(projects.messagingJson)
    api(libs.swissknife.pulsar.messaging.adapter)
    api(libs.swissknife.pulsar.utils)
    api(libs.swissknife.pulsar.json.utils)
    api(projects.messagingPulsarConventions)
    api(libs.swissknife.pulsar.json.serialization)

    // The no-broker contract test of what the Pulsar adapter reaches inside Pulsar's client.
    testImplementation(libs.swissknife.pulsar.test.utils)
    testImplementation(libs.swissknife.test.utils)
}
