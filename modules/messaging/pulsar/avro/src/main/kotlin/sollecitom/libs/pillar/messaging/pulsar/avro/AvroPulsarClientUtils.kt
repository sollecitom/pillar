package sollecitom.libs.pillar.messaging.pulsar.avro

import org.apache.pulsar.client.api.v5.ProducerBuilder
import org.apache.pulsar.client.api.v5.PulsarClient
import org.apache.pulsar.client.api.v5.StreamConsumerBuilder
import org.apache.pulsar.client.api.v5.schema.GenericRecord
import sollecitom.libs.pillar.messaging.avro.TopicAndSerde
import sollecitom.libs.swissknife.core.domain.identity.InstanceInfo
import sollecitom.libs.swissknife.ddd.domain.Event
import sollecitom.libs.swissknife.messaging.domain.message.producer.MessageProducer
import sollecitom.libs.swissknife.pulsar.avro.utils.newMessageConsumer
import sollecitom.libs.swissknife.pulsar.avro.utils.newMessageProducer
import sollecitom.libs.swissknife.pulsar.messaging.adapter.PulsarStreamConsumerOptions
import sollecitom.libs.swissknife.pulsar.messaging.adapter.ReadinessAwareMessageConsumer

/**
 * An ordered consumer of [topicAndSerde]'s events, named for [instanceInfo] and subscribed as its group: ordered per segment, at least once, and acknowledging a message
 * acknowledges every message received before it from the topic. [options] are usually `eventConsumerOptions(environment)` (`messaging-pulsar-conventions`). Add it to the
 * service's readiness checks: it fails readiness only for what no retry fixes.
 */
fun <EVENT : Event> PulsarClient.newMessageConsumer(topicAndSerde: TopicAndSerde<EVENT>, instanceInfo: InstanceInfo, options: PulsarStreamConsumerOptions = PulsarStreamConsumerOptions(), customize: StreamConsumerBuilder<GenericRecord>.() -> StreamConsumerBuilder<GenericRecord> = { this }): ReadinessAwareMessageConsumer<EVENT> = newMessageConsumer(topicAndSerde.serde, topicAndSerde.topic, instanceInfo, options, customize)

/** A producer of [topicAndSerde]'s events, named for [instanceInfo]. */
fun <EVENT : Event> PulsarClient.newMessageProducer(topicAndSerde: TopicAndSerde<EVENT>, instanceInfo: InstanceInfo, customize: ProducerBuilder<EVENT>.() -> ProducerBuilder<EVENT> = { this }): MessageProducer<EVENT> = newMessageProducer(topicAndSerde.serde, topicAndSerde.topic, instanceInfo, customize)
