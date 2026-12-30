package sollecitom.libs.pillar.messaging.pulsar.avro

import assertk.assertThat
import assertk.assertions.any
import assertk.assertions.contains
import assertk.assertions.containsExactly
import assertk.assertions.isFalse
import eu.rekawek.toxiproxy.model.ToxicDirection
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.delay
import kotlinx.coroutines.withTimeout
import org.apache.avro.Schema
import org.apache.avro.SchemaBuilder
import org.apache.avro.generic.GenericData
import org.apache.avro.generic.GenericRecord
import org.apache.pulsar.client.api.v5.PulsarClient
import org.apache.pulsar.client.api.v5.config.SubscriptionInitialPosition
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.junit.jupiter.api.TestInstance.Lifecycle.PER_CLASS
import sollecitom.libs.pillar.messaging.avro.TopicAndSerde
import sollecitom.libs.pillar.messaging.conventions.AcmeMessagePropertyNames
import sollecitom.libs.pillar.messaging.domain.event.processing.EventHandler
import sollecitom.libs.pillar.messaging.domain.event.processing.byType
import sollecitom.libs.pillar.messaging.implementation.event.processing.withMessages
import sollecitom.libs.swissknife.avro.serialization.utils.AvroSerde
import sollecitom.libs.swissknife.configuration.domain.Environment
import sollecitom.libs.swissknife.core.domain.identity.Id
import sollecitom.libs.swissknife.core.domain.identity.InstanceInfo
import sollecitom.libs.swissknife.core.domain.identity.factory.invoke
import sollecitom.libs.swissknife.core.domain.text.Name
import sollecitom.libs.swissknife.core.domain.versioning.IntVersion
import sollecitom.libs.swissknife.core.test.utils.testProvider
import sollecitom.libs.swissknife.core.utils.Generators
import sollecitom.libs.swissknife.ddd.domain.Event
import sollecitom.libs.swissknife.ddd.domain.EventProcessor
import sollecitom.libs.swissknife.ddd.domain.Happening
import sollecitom.libs.swissknife.ddd.test.utils.create
import sollecitom.libs.swissknife.messaging.domain.event.converter.EventMessageConverterTemplate
import sollecitom.libs.swissknife.messaging.domain.event.processing.EventProcessingResult
import sollecitom.libs.swissknife.messaging.domain.event.processing.ProcessEvent
import sollecitom.libs.swissknife.messaging.domain.message.consumer.messages
import sollecitom.libs.swissknife.messaging.domain.topic.Topic
import sollecitom.libs.swissknife.pulsar.messaging.adapter.DecodeRetry
import sollecitom.libs.swissknife.pulsar.messaging.adapter.PulsarStreamConsumerOptions
import sollecitom.libs.swissknife.pulsar.test.utils.ProxiedPulsar
import sollecitom.libs.swissknife.pulsar.test.utils.admin
import sollecitom.libs.swissknife.pulsar.test.utils.client
import sollecitom.libs.swissknife.pulsar.test.utils.dispatching
import sollecitom.libs.swissknife.pulsar.test.utils.ensureTopicExists
import sollecitom.libs.swissknife.pulsar.test.utils.newPulsarContainer
import sollecitom.libs.swissknife.pulsar.utils.newClient
import sollecitom.libs.swissknife.pulsar.domain.PulsarClientConfiguration
import sollecitom.libs.swissknife.test.utils.execution.utils.test
import org.apache.pulsar.client.admin.PulsarAdmin
import java.util.Collections
import java.util.UUID
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant

/*
 * A writer schema that can't be fetched now is retried in place, through the event processor as a service runs it: the event is processed once the broker is back, and nothing
 * reaches onFatalFailure. The schema is fetched when the first message is decoded, so the broker is disrupted after that message reached the consumer and before it's decoded.
 * Each case has its own broker, since it disrupts it.
 */
@TestInstance(PER_CLASS)
class PulsarEventProcessorDecodeRetryTests : Generators by Generators.testProvider {

    @Test
    fun `a broker paused during the first schema fetch delays the event until it's back, without halting the processor`() = test(timeout = 240.seconds) {

        val pulsar = newPulsarContainer().apply { start() }
        try {
            pulsar.client(settings = mapOf(OPERATION_TIMEOUT to "2s")).use { client ->
                pulsar.admin().use { admin ->
                    processingThroughDisruption(client, admin, disrupt = { pulsar.dockerClient.pauseContainerCmd(pulsar.containerId).exec() }, restore = { pulsar.dockerClient.unpauseContainerCmd(pulsar.containerId).exec() })
                }
            }
        } finally {
            pulsar.stop()
        }
    }

    @Test
    fun `a connection dropped during the first schema fetch delays the event until it can reconnect, without halting the processor`() = test(timeout = 240.seconds) {

        ProxiedPulsar.start().use { proxied ->
            val configuration = PulsarClientConfiguration(root = "pulsar")
            configuration.newClient(Environment.from(configuration.brokerUrl.name to proxied.brokerUrl, configuration.messageSizeLimit.name to "16MiB", OPERATION_TIMEOUT to "2s")).use { client ->
                proxied.pulsar.admin().use { admin ->
                    processingThroughDisruption(client, admin, disrupt = { proxied.proxy.toxics().resetPeer(RESET, ToxicDirection.DOWNSTREAM, 0) }, restore = { proxied.proxy.toxics().get(RESET).remove() })
                }
            }
        }
    }

    private suspend fun processingThroughDisruption(client: PulsarClient, admin: PulsarAdmin, disrupt: () -> Unit, restore: () -> Unit) {

        val topic = Topic.scalable(Name(newName()), Topic.Namespace(Name(newName()), Name(newName()))).also { admin.ensureTopicExists(it, isAllowAutoUpdateSchema = true) }
        val topicAndSerde = TopicAndSerde(topic, PaintSerde(this), PaintConverter)
        val instance = InstanceInfo(nodeName = Name(newName()), groupName = Name(newName()))
        val consumer = client.newMessageConsumer(topicAndSerde, instance, options = PulsarStreamConsumerOptions(decodeRetry = DecodeRetry(initialDelay = 200.milliseconds, maximumDelay = 1.seconds))) { subscriptionInitialPosition(SubscriptionInitialPosition.EARLIEST) }
        consumer.start()
        val event = paint("red")
        admin.dispatching(topic, instance.groupName) { client.newMessageProducer(topicAndSerde, instance).also { producer -> producer.produce(topicAndSerde.toOutboundMessage(event)); producer.stop() } }
        val processed = Collections.synchronizedList(mutableListOf<String>())
        val halted = CompletableDeferred<Throwable>()
        val processor = EventProcessor.withMessages(consumer.messages, EventHandler.byType(mapOf(Paint.TYPE to ProcessEvent<Paint> { message -> processed += message.value.colour; EventProcessingResult.Success })), environment = Environment.EMPTY, onFatalFailure = halted::complete)

        disrupt()
        processor.start()
        val healthWhileDisrupted = withTimeout(60.seconds) {
            while (consumer.healthDetail.none { it.contains("retrying the decode") }) delay(100.milliseconds)
            consumer.healthDetail
        }
        val processedWhileDisrupted = processed.toList()
        restore()
        withTimeout(120.seconds) { while (processed.isEmpty()) delay(200) }
        processor.stop()
        consumer.stop()

        assertThat(healthWhileDisrupted).any { it.contains("retrying the decode") }
        assertThat(processedWhileDisrupted).containsExactly()
        assertThat(processed.toList()).containsExactly("red")
        assertThat(halted.isCompleted).isFalse()
    }

    private fun paint(colour: String) = Paint(id = newId(), timestamp = clock.now(), context = Event.Context.create(), colour = colour)

    private fun newName() = UUID.randomUUID().toString()

    private class Paint(override val id: Id, override val timestamp: Instant, override val context: Event.Context, val colour: String) : Event {

        override val type: Happening.Type get() = TYPE

        companion object {
            val TYPE = Happening.Type(name = Name("paint"), version = IntVersion(1))
        }
    }

    /* Writes the colour only, and reads it back into a new event: enough to see which event was processed. */
    private class PaintSerde(private val generators: Generators) : AvroSerde<Paint> {

        override val schema: Schema = SchemaBuilder.record("Paint").namespace("sollecitom.pillar.test").fields().requiredString("colour").endRecord()

        override fun serialize(value: Paint): GenericRecord = GenericData.Record(schema).apply { put("colour", value.colour) }

        override fun deserialize(value: GenericRecord): Paint = with(generators) { Paint(id = newId(), timestamp = clock.now(), context = Event.Context.create(), colour = value.get("colour").toString()) }
    }

    private object PaintConverter : EventMessageConverterTemplate<Paint>(AcmeMessagePropertyNames) {
        override fun key(event: Paint) = event.colour
    }

    private companion object {
        const val OPERATION_TIMEOUT = "pulsar.operation.timeout"
        const val RESET = "reset"
    }
}
