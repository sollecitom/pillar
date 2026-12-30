plugins {
    id("sollecitom.kotlin-shared-adapter-conventions")
    id("sollecitom.maven-publish-conventions")
}

dependencies {
    api(projects.messagingAvro)
    api(libs.swissknife.pulsar.messaging.adapter)
    api(libs.swissknife.pulsar.utils)
    api(libs.swissknife.pulsar.avro.utils)
    api(projects.messagingPulsarConventions)

    // The no-broker contract test of what the Pulsar adapter reaches inside Pulsar's client.
    testImplementation(libs.swissknife.pulsar.test.utils)
    testImplementation(libs.swissknife.test.utils)
    // The decode-retry cases through the event processor, against a broker.
    testImplementation(projects.messagingImplementation)
    testImplementation(projects.messagingConventions)
    testImplementation(libs.swissknife.ddd.test.utils)
    testImplementation(libs.swissknife.core.test.utils)
    testImplementation(libs.swissknife.correlation.core.test.utils)
}
