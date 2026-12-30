package sollecitom.libs.pillar.messaging.pulsar.avro

import org.apache.pulsar.client.api.v5.ProducerBuilder
import org.apache.pulsar.client.api.v5.PulsarClient
import org.apache.pulsar.client.api.v5.StreamConsumerBuilder
import org.apache.pulsar.client.api.v5.schema.GenericRecord
import sollecitom.libs.pillar.messaging.avro.TopicAndSerde
import sollecitom.libs.pillar.messaging.pulsar.conventions.eventConsumerCustomization
import sollecitom.libs.swissknife.core.domain.identity.InstanceInfo
import sollecitom.libs.swissknife.ddd.domain.Event
import sollecitom.libs.swissknife.messaging.domain.message.producer.MessageProducer
import sollecitom.libs.swissknife.pulsar.avro.utils.newMessageConsumer
import sollecitom.libs.swissknife.pulsar.avro.utils.newMessageProducer
import sollecitom.libs.swissknife.pulsar.messaging.adapter.PulsarStreamConsumerOptions
import sollecitom.libs.swissknife.pulsar.messaging.adapter.ReadinessAwareMessageConsumer
import sollecitom.libs.swissknife.pulsar.messaging.adapter.configuration.defaultProducerCustomization

/**
 * An ordered consumer of [topicAndSerde]'s events, named for [instanceInfo] and subscribed as its group: ordered per segment, at least once, and acknowledging a message
 * acknowledges every message received before it from the topic. [options] are usually `eventConsumerOptions(environment)` (`messaging-pulsar-conventions`). Add it to the
 * service's readiness checks: it fails readiness only for what no retry fixes. Without [customize] it takes pillar's consumer defaults, [eventConsumerCustomization] (swissknife's,
 * with a new subscription starting from the latest message); a customizer replaces them, so start it from `eventConsumerCustomization()` to keep them.
 */
fun <EVENT : Event> PulsarClient.newMessageConsumer(topicAndSerde: TopicAndSerde<EVENT>, instanceInfo: InstanceInfo, options: PulsarStreamConsumerOptions, customize: StreamConsumerBuilder<GenericRecord>.() -> StreamConsumerBuilder<GenericRecord> = { eventConsumerCustomization() }): ReadinessAwareMessageConsumer<EVENT> = newMessageConsumer(topicAndSerde.serde, topicAndSerde.topic, instanceInfo, options, customize)

/** A producer of [topicAndSerde]'s events, named for [instanceInfo]. Without [customize] it takes swissknife's producer defaults (no batching, no chunking, ZLIB); a customizer replaces them, so start it from `defaultProducerCustomization()` to keep them. */
fun <EVENT : Event> PulsarClient.newMessageProducer(topicAndSerde: TopicAndSerde<EVENT>, instanceInfo: InstanceInfo, customize: ProducerBuilder<EVENT>.() -> ProducerBuilder<EVENT> = { defaultProducerCustomization() }): MessageProducer<EVENT> = newMessageProducer(topicAndSerde.serde, topicAndSerde.topic, instanceInfo, customize)
