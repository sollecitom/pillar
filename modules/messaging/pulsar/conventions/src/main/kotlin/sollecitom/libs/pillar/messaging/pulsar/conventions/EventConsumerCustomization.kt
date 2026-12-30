package sollecitom.libs.pillar.messaging.pulsar.conventions

import org.apache.pulsar.client.api.v5.StreamConsumerBuilder
import org.apache.pulsar.client.api.v5.config.SubscriptionInitialPosition
import sollecitom.libs.swissknife.pulsar.messaging.adapter.configuration.defaultConsumerCustomization

/**
 * The customisation a service's event consumers start from: swissknife's consumer defaults, except that a new subscription starts from the latest message, so a service
 * subscribing for the first time receives what's published from then on, not the topic's history. The consumer factories in `messaging-pulsar-avro` and
 * `messaging-pulsar-json` apply it when called without a customiser.
 */
fun <VALUE> StreamConsumerBuilder<VALUE>.eventConsumerCustomization(): StreamConsumerBuilder<VALUE> = defaultConsumerCustomization().subscriptionInitialPosition(SubscriptionInitialPosition.LATEST)
