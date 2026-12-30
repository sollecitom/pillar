package sollecitom.libs.pillar.messaging.pulsar.conventions

import sollecitom.libs.pillar.messaging.implementation.event.processing.EventProcessingRetry
import sollecitom.libs.swissknife.configuration.domain.Environment
import sollecitom.libs.swissknife.pulsar.domain.PulsarClientConfiguration
import sollecitom.libs.swissknife.pulsar.messaging.adapter.DecodeRetry
import sollecitom.libs.swissknife.pulsar.messaging.adapter.PulsarStreamConsumerOptions
import sollecitom.libs.swissknife.pulsar.messaging.adapter.consumerOptions

/**
 * The options a service's Pulsar consumers run with, from [environment]: a decode that must be retried waits as the event processor's retries do, and a subscribe refused as
 * busy warns after the consumer hand-over limit of the client this configuration describes. Refuses, naming every problem, the settings either reads refuses.
 */
fun PulsarClientConfiguration.eventConsumerOptions(environment: Environment): PulsarStreamConsumerOptions {

    val retry = EventProcessingRetry.from(environment)
    return settings(environment).consumerOptions(decodeRetry = DecodeRetry(initialDelay = retry.initialDelay, maximumDelay = retry.maximumDelay))
}
