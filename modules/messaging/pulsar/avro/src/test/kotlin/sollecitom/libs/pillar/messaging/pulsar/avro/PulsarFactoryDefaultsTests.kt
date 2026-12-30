package sollecitom.libs.pillar.messaging.pulsar.avro

import assertk.assertThat
import assertk.assertions.isEqualTo
import assertk.assertions.isTrue
import kotlinx.coroutines.withTimeout
import org.junit.jupiter.api.AfterAll
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.junit.jupiter.api.TestInstance.Lifecycle.PER_CLASS
import sollecitom.libs.pillar.messaging.avro.TopicAndSerde
import sollecitom.libs.swissknife.core.domain.identity.InstanceInfo
import sollecitom.libs.swissknife.core.domain.text.Name
import sollecitom.libs.swissknife.core.test.utils.testProvider
import sollecitom.libs.swissknife.core.utils.Generators
import sollecitom.libs.swissknife.kotlin.failure.policy.suspendCatchingFailures
import sollecitom.libs.swissknife.messaging.domain.topic.Topic
import sollecitom.libs.swissknife.pulsar.messaging.adapter.PulsarStreamConsumerOptions
import sollecitom.libs.swissknife.pulsar.test.utils.admin
import sollecitom.libs.swissknife.pulsar.test.utils.client
import sollecitom.libs.swissknife.pulsar.test.utils.ensureTopicExists
import sollecitom.libs.swissknife.pulsar.test.utils.newPulsarContainer
import sollecitom.libs.swissknife.readiness.domain.checkReadiness
import sollecitom.libs.swissknife.test.utils.execution.utils.test
import java.util.UUID
import kotlin.time.Duration.Companion.seconds

/* A factory called without a customizer gets pillar's defaults: consumers start a new subscription from the latest message, and producers take swissknife's, which don't chunk. */
@TestInstance(PER_CLASS)
class PulsarFactoryDefaultsTests : Generators by Generators.testProvider {

    private val pulsar = newPulsarContainer().apply { start() }
    private val admin = pulsar.admin()
    // A limit above the test broker's own (17 MiB), so a value the broker can't take as one entry passes the client's own check, and only chunking could send it.
    private val client = pulsar.client(settings = mapOf(MESSAGE_SIZE_LIMIT to "64MiB"))

    // The topic has one segment, so a message published before the subscription would be received first if the consumer started from the earliest message.
    @Test
    fun `subscribing with a consumer made without a customizer, between two messages`() = test(timeout = 60.seconds) {

        val topicAndSerde = newTopicAndSerde()
        val instance = newInstance()
        val producer = client.newMessageProducer(topicAndSerde, instance).apply { start() }
        producer.produce(topicAndSerde.toOutboundMessage(newPaint("written before the subscription")))
        val consumer = client.newMessageConsumer(topicAndSerde, instance, options = PulsarStreamConsumerOptions())
        consumer.start()
        val _ = consumer.checkReadiness(timeout = 30.seconds)
        producer.produce(topicAndSerde.toOutboundMessage(newPaint("written after the subscription")))

        val received = withTimeout(30.seconds) { consumer.receive() }
        consumer.stop()
        producer.stop()

        assertThat(received.value.colour).isEqualTo("written after the subscription")
    }

    @Test
    fun `a producer made without a customizer doesn't chunk, so a value the broker can't take as one entry is refused`() = test(timeout = 120.seconds) {

        val topicAndSerde = newTopicAndSerde()
        val producer = client.newMessageProducer(topicAndSerde, newInstance())
        producer.start()
        // Random letters compress to about three quarters of their size, so 30 MiB stays above the broker's 17 MiB once compressed.
        val tooLargeForOneEntry = newPaint(colour = CharArray(30 * MEBIBYTE) { LETTERS[random.nextInt(LETTERS.length)] }.concatToString())

        val attempt = suspendCatchingFailures { producer.produce(topicAndSerde.toOutboundMessage(tooLargeForOneEntry)) }
        producer.stop()

        assertThat(attempt.isFailure).isTrue()
    }

    private fun newTopicAndSerde() = TopicAndSerde(Topic.scalable(Name(newName()), Topic.Namespace(Name(newName()), Name(newName()))).also { admin.ensureTopicExists(it, isAllowAutoUpdateSchema = true) }, PaintSerde(this), PaintConverter)

    private fun newInstance() = InstanceInfo(nodeName = Name(newName()), groupName = Name(newName()))

    private fun newName() = UUID.randomUUID().toString()

    @AfterAll
    fun stopPulsar() {
        client.close()
        admin.close()
        pulsar.stop()
    }

    private companion object {
        const val MESSAGE_SIZE_LIMIT = "pulsar.message.size.limit"
        const val MEBIBYTE = 1024 * 1024
        const val LETTERS = "abcdefghijklmnopqrstuvwxyzABCDEFGHIJKLMNOPQRSTUVWXYZ"
    }
}
