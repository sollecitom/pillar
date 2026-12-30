package sollecitom.libs.pillar.messaging.test.utils.event.processing

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.asFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.selects.select
import sollecitom.libs.pillar.messaging.domain.event.processing.EventHandler
import sollecitom.libs.pillar.messaging.implementation.event.processing.withMessages
import sollecitom.libs.swissknife.configuration.domain.Environment
import sollecitom.libs.swissknife.core.utils.Generators
import sollecitom.libs.swissknife.ddd.domain.Event
import sollecitom.libs.swissknife.ddd.domain.EventProcessor
import sollecitom.libs.swissknife.messaging.test.utils.message.ReceivedMessageSpy
import sollecitom.libs.swissknife.messaging.test.utils.message.waitUntilAllAcked
import kotlin.time.Duration.Companion.milliseconds

/**
 * Processes these spies with an event processor and waits until every one is acknowledged. Fails with the processor's fatal failure if it halts, and with what failed at the
 * first retry of any message, rather than waiting for a message that may never be processed.
 */
context(generator: Generators)
suspend fun <EVENT : Event> List<ReceivedMessageSpy<out EVENT>>.processAndWaitUntilAllAcked(handler: EventHandler<EVENT>, environment: Environment = Environment.EMPTY) = coroutineScope {

    val halted = CompletableDeferred<Throwable>()
    val processor = EventProcessor.withMessages(asFlow(), handler, environment = environment, onFatalFailure = halted::complete)
    processor.start()
    val allAcked = async { waitUntilAllAcked() }
    val retried = async { firstRetry() }
    try {
        select { allAcked.onAwait {}; halted.onAwait { throw it }; retried.onAwait { throw it } }
    } finally {
        allAcked.cancel()
        retried.cancel()
        processor.stop()
    }
}

private suspend fun List<ReceivedMessageSpy<*>>.firstRetry(): AssertionError = coroutineScope {
    while (isActive) {
        firstNotNullOfOrNull { spy -> spy.processingFailures.firstOrNull()?.let { AssertionError("The processor retried message ${spy.id.stringRepresentation}", it) } }?.let { return@coroutineScope it }
        delay(RETRY_POLLING_PERIOD)
    }
    error("Stopped watching for retries")
}

private val RETRY_POLLING_PERIOD = 20.milliseconds
