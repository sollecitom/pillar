package sollecitom.libs.pillar.messaging.implementation.event.processing

import sollecitom.libs.pillar.messaging.domain.event.processing.EventHandler
import sollecitom.libs.pillar.messaging.domain.event.processing.byType
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart.LAZY
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.launch
import sollecitom.libs.pillar.messaging.conventions.AcmeMessagePropertyNames
import sollecitom.libs.pillar.messaging.implementation.message.processWithForkedContext
import sollecitom.libs.swissknife.configuration.domain.Environment
import sollecitom.libs.swissknife.core.utils.Generators
import sollecitom.libs.swissknife.ddd.domain.Event
import sollecitom.libs.swissknife.ddd.domain.EventProcessor
import sollecitom.libs.swissknife.logger.core.loggable.Loggable
import sollecitom.libs.swissknife.messaging.domain.event.utils.eventType
import sollecitom.libs.swissknife.messaging.domain.message.ReceivedMessage
import sollecitom.libs.swissknife.messaging.domain.message.connector.MessageConnector
import sollecitom.libs.swissknife.messaging.domain.message.properties.MessagePropertyNames
import sollecitom.libs.swissknife.core.domain.text.OutsideText
import sollecitom.libs.swissknife.kotlin.failure.policy.description
import sollecitom.libs.swissknife.kotlin.failure.policy.suspendCatchingEverything
import sollecitom.libs.swissknife.kotlin.failure.policy.suspendCatchingFailures

private class MessagingEventProcessor<in EVENT : Event>(
    private val handler: EventHandler<EVENT>,
    private val retry: EventProcessingRetry,
    private val propertyNames: MessagePropertyNames,
    messages: Flow<ReceivedMessage<EVENT>>,
    scope: CoroutineScope,
    private val onFatalFailure: (Throwable) -> Unit,
    private val generators: Generators
) : EventProcessor, Generators by generators {

    init {
        require(handler.handledTypes.isNotEmpty()) { "An event processor must handle at least one event type" }
    }

    private val handledNames = handler.handledTypes.map { it.name }.toSet()

    // The last resort at the top of the processor's coroutine: whatever ends the flow of messages, other than the processor being stopped, halts it. A fatal failure halts it even
    // while it's being stopped, since one thrown then (an out-of-memory error out of a handler's cleanup) would otherwise vanish behind the stop's cancellation.
    val processing = scope.launch(start = LAZY) {
        suspendCatchingEverything { messages.collect { message -> message.consume() } }.onFailure(::halt)
    }

    // The failure is read through description(), which never throws, so a failure whose message can't be read still reaches onFatalFailure.
    private fun halt(failure: Throwable) {
        logger.error(error = failure) { "Halting the event processor: ${failure.description()}" }
        onFatalFailure(failure)
    }

    private suspend fun ReceivedMessage<EVENT>.consume() {
        retryingInPlace(Step.Processing) { process() }
        retryingInPlace(Step.Acknowledgement) { acknowledge() }
    }

    // A missing or unreadable event type, a version this service doesn't handle yet, or a value that can't be read is code not yet deployed, so it's retried in place like a
    // failing handler: the consumer only hands over messages it decoded, and skips those no environment could ever decode.
    private suspend fun ReceivedMessage<EVENT>.process() {
        val declared = with(propertyNames) { eventType() }
        if (declared.name !in handledNames) return
        check(declared in handler.handledTypes) { "Unsupported event type ${OutsideText.forLogs(declared.stringValue)}" }
        check(value.type == declared) { "Event type does not match its message header" }
        processWithForkedContext { handler(it) }
    }

    // The key and the type header come from the producer, so they're escaped and capped before they're logged.
    private val ReceivedMessage<EVENT>.loggedKey get() = key?.let(OutsideText::forLogs)
    private val ReceivedMessage<EVENT>.loggedEventType get() = properties[propertyNames.forEvents.type]?.let(OutsideText::forLogs)

    // Each attempt runs under the failure policy, so a fatal failure (running out of memory or stack, a class that can't link) is rethrown and reaches onFatalFailure from
    // every path, mapping the value, the handler and the acknowledgement alike; everything else is retried in place, and shows in the message's source while it is. Retrying
    // ends however it ends (success, a fatal failure, the processor stopping), and the source hears of it, so no stale retry is left showing.
    private suspend fun ReceivedMessage<EVENT>.retryingInPlace(step: Step, action: suspend () -> Unit) {

        var retryDelay = retry.initialDelay
        var failures = 0
        try {
            while (true) {
                val failure = suspendCatchingFailures { action() }.exceptionOrNull() ?: return
                failures++
                logger.error(error = failure) { "Failed to ${step.verb} message with ID ${id.stringRepresentation}, key $loggedKey, and event type $loggedEventType. Retrying it in $retryDelay" }
                when (step) {
                    Step.Processing -> processingFailed(failure, failures, retryDelay)
                    Step.Acknowledgement -> acknowledgementFailed(failure, failures, retryDelay)
                }
                delay(retryDelay)
                retryDelay = retry.delayAfter(retryDelay)
            }
        } finally {
            if (failures > 0) processingEnded()
        }
    }

    private enum class Step(val verb: String) {
        Processing("process"),
        Acknowledgement("acknowledge"),
    }

    override suspend fun start() {
        processing.start()
    }

    override suspend fun stop() = processing.cancelAndJoin()

    companion object : Loggable()
}

/**
 * Creates an [EventProcessor] that consumes events from a [MessageConnector], processing each with a forked invocation context.
 * A message whose processing or acknowledgement fails, including one whose event type is missing, unreadable or in a version this service doesn't handle yet, is retried in place, waiting the [eventProcessingRetryInitialDelay] [environment] sets and doubling each wait up to its [eventProcessingRetryMaximumDelay]; values out of range are refused here.
 * Each retry is logged, and shows in the message's source while it lasts (a Pulsar consumer's health detail), so an instance stuck on one message is visible in its log, and wherever the service shows that detail.
 * [onFatalFailure] runs when the processor can't go on: its message source failed, as a fatal failure out of a consumer's receive() does, or a fatal failure (running out of memory or stack, a class that can't link) came out of processing or acknowledging a message; a service typically halts the process there, waiting as long as its configuration allows for an orderly exit.
 */
context(generator: Generators)
fun <EVENT : Event> EventProcessor.Companion.withMessageConnector(
    connector: MessageConnector<EVENT>,
    handler: EventHandler<EVENT>,
    environment: Environment,
    onFatalFailure: (Throwable) -> Unit,
    propertyNames: MessagePropertyNames = AcmeMessagePropertyNames
): EventProcessor = withMessageConnector(CoroutineScope(SupervisorJob()), connector, handler, environment, onFatalFailure, propertyNames)

/** Creates an [EventProcessor] that consumes events from a [MessageConnector] within the given [scope], retrying as [environment] sets. [onFatalFailure] runs when the processor can't go on. */
context(generator: Generators)
fun <EVENT : Event> EventProcessor.Companion.withMessageConnector(
    scope: CoroutineScope,
    connector: MessageConnector<EVENT>,
    handler: EventHandler<EVENT>,
    environment: Environment,
    onFatalFailure: (Throwable) -> Unit,
    propertyNames: MessagePropertyNames = AcmeMessagePropertyNames
): EventProcessor = withMessages(connector.messages, handler, environment, onFatalFailure, propertyNames, scope)

/** Creates an [EventProcessor] from a raw message [Flow], useful when not using a [MessageConnector], retrying as [environment] sets. [onFatalFailure] runs when the processor can't go on. */
context(generator: Generators)
fun <EVENT : Event> EventProcessor.Companion.withMessages(
    messages: Flow<ReceivedMessage<EVENT>>,
    handler: EventHandler<EVENT>,
    environment: Environment,
    onFatalFailure: (Throwable) -> Unit,
    propertyNames: MessagePropertyNames = AcmeMessagePropertyNames,
    scope: CoroutineScope = CoroutineScope(SupervisorJob())
): EventProcessor = MessagingEventProcessor(handler = handler, retry = EventProcessingRetry.from(environment), propertyNames = propertyNames, messages = messages, scope = scope, onFatalFailure = onFatalFailure, generators = generator)

/** Creates an [EventProcessor] from a raw message [Flow], using the [CoroutineScope] from the context parameter, retrying as [environment] sets. [onFatalFailure] runs when the processor can't go on. */
context(generator: Generators, scope: CoroutineScope)
fun <EVENT : Event> EventProcessor.Companion.withMessages(
    messages: Flow<ReceivedMessage<EVENT>>,
    handler: EventHandler<EVENT>,
    environment: Environment,
    onFatalFailure: (Throwable) -> Unit,
    propertyNames: MessagePropertyNames = AcmeMessagePropertyNames
): EventProcessor = withMessages(messages, handler, environment, onFatalFailure, propertyNames, scope)
