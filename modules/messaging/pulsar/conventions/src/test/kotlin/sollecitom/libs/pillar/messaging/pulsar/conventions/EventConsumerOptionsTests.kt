package sollecitom.libs.pillar.messaging.pulsar.conventions

import assertk.assertThat
import assertk.assertions.isEqualTo
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.junit.jupiter.api.TestInstance.Lifecycle.PER_CLASS
import sollecitom.libs.pillar.messaging.implementation.event.processing.eventProcessingRetryInitialDelay
import sollecitom.libs.pillar.messaging.implementation.event.processing.eventProcessingRetryMaximumDelay
import sollecitom.libs.swissknife.configuration.domain.Environment
import sollecitom.libs.swissknife.configuration.domain.EnvironmentKey
import sollecitom.libs.swissknife.pulsar.domain.PulsarClientConfiguration
import sollecitom.libs.swissknife.pulsar.messaging.adapter.DecodeRetry
import sollecitom.libs.swissknife.pulsar.messaging.adapter.PulsarStreamConsumerOptions
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds

@TestInstance(PER_CLASS)
class EventConsumerOptionsTests {

    private val configuration = PulsarClientConfiguration(root = "pulsar")

    @Test
    fun `decode retries wait as the event processor's retries do, and busy subscribes warn after the client's hand-over limit`() {

        val environment = Environment.from(
            configuration.brokerUrl.name to "pulsar://localhost:6650",
            configuration.consumerHandOverLimit.name to "3m",
            EnvironmentKey.eventProcessingRetryInitialDelay.name to "2s",
            EnvironmentKey.eventProcessingRetryMaximumDelay.name to "30s",
        )

        val options = configuration.eventConsumerOptions(environment)

        assertThat(options).isEqualTo(PulsarStreamConsumerOptions(decodeRetry = DecodeRetry(initialDelay = 2.seconds, maximumDelay = 30.seconds), consumerHandOverLimit = 3.minutes))
    }

    @Test
    fun `unset, each takes its setting's default`() {

        val options = configuration.eventConsumerOptions(Environment.from(configuration.brokerUrl.name to "pulsar://localhost:6650"))

        assertThat(options).isEqualTo(PulsarStreamConsumerOptions(decodeRetry = DecodeRetry(initialDelay = 1.seconds, maximumDelay = 1.minutes), consumerHandOverLimit = PulsarClientConfiguration.defaultConsumerHandOverLimit))
    }
}
