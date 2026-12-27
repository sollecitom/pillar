package sollecitom.libs.pillar.messaging.implementation.event.processing

import sollecitom.libs.pillar.messaging.domain.event.processing.EventHandler
import sollecitom.libs.pillar.messaging.domain.event.processing.byType
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart.LAZY
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.launch
import sollecitom.libs.pillar.messaging.conventions.AcmeMessagePropertyNames
import sollecitom.libs.pillar.messaging.implementation.message.processWithForkedContext
import sollecitom.libs.swissknife.core.utils.Generators
import sollecitom.libs.swissknife.ddd.domain.Event
import sollecitom.libs.swissknife.ddd.domain.EventProcessor
import sollecitom.libs.swissknife.logger.core.loggable.Loggable
import sollecitom.libs.swissknife.messaging.domain.event.utils.eventType
import sollecitom.libs.swissknife.messaging.domain.message.ReceivedMessage
import sollecitom.libs.swissknife.messaging.domain.message.connector.MessageConnector
import sollecitom.libs.swissknife.messaging.domain.message.properties.MessagePropertyNames
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds

private class MessagingEventProcessor<in EVENT : Event>(
    private val handler: EventHandler<EVENT>,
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

    val processing = scope.launch(start = LAZY) {
        try {
            messages.collect { message -> message.consume() }
        } catch (error: Throwable) {
            currentCoroutineContext().ensureActive()
            logger.error(error = error) { "Halting the event processor: ${error.message}" }
            onFatalFailure(error)
        }
    }

    private suspend fun ReceivedMessage<EVENT>.consume() {
        val declared = decoding { with(propertyNames) { eventType() } }
        if (declared.name in handledNames) {
            // A version mismatch cannot recover by retrying the same bytes in this process.
            decoding {
                check(declared in handler.handledTypes) { "Unsupported event type ${declared.stringValue}" }
                check(value.type == declared) { "Event type does not match its message header" }
            }
            retryingInPlace { processWithForkedContext { handler(it) } }
        }
        retryingInPlace { acknowledge() }
    }

    private val ReceivedMessage<EVENT>.rawEventType get() = properties[propertyNames.forEvents.type]

    private fun <RESULT> ReceivedMessage<EVENT>.decoding(action: () -> RESULT): RESULT = try {
        action()
    } catch (error: Throwable) {
        throw UndecodableMessageException(messageId = id, key = key, eventType = rawEventType, cause = error)
    }

    private suspend fun ReceivedMessage<EVENT>.retryingInPlace(action: suspend () -> Unit) {

        var retryDelay = minimumRetryDelay
        while (true) {
            try {
                return action()
            } catch (error: Throwable) {
                currentCoroutineContext().ensureActive()
                logger.error(error = error) { "Failed to process message with ID ${id.stringRepresentation}, key $key, and event type $rawEventType. Retrying it in $retryDelay" }
                delay(retryDelay)
                retryDelay = (retryDelay * 2).coerceAtMost(maximumRetryDelay)
            }
        }
    }

    override suspend fun start() {
        processing.start()
    }

    override suspend fun stop() = processing.cancelAndJoin()

    companion object : Loggable() {
        private val minimumRetryDelay = 1.seconds
        private val maximumRetryDelay = 1.minutes
    }
}

/**
 * Creates an [EventProcessor] that consumes events from a [MessageConnector], processing each with a forked invocation context.
 * [onFatalFailure] runs when the processor can't go on; a service typically halts the process there, waiting as long as its configuration allows for an orderly exit.
 */
context(generator: Generators)
fun <EVENT : Event> EventProcessor.Companion.withMessageConnector(
    connector: MessageConnector<EVENT>,
    handler: EventHandler<EVENT>,
    onFatalFailure: (Throwable) -> Unit,
    propertyNames: MessagePropertyNames = AcmeMessagePropertyNames
): EventProcessor = withMessageConnector(CoroutineScope(SupervisorJob()), connector, handler, onFatalFailure, propertyNames)

/** Creates an [EventProcessor] that consumes events from a [MessageConnector] within the given [scope]. [onFatalFailure] runs when the processor can't go on. */
context(generator: Generators)
fun <EVENT : Event> EventProcessor.Companion.withMessageConnector(
    scope: CoroutineScope,
    connector: MessageConnector<EVENT>,
    handler: EventHandler<EVENT>,
    onFatalFailure: (Throwable) -> Unit,
    propertyNames: MessagePropertyNames = AcmeMessagePropertyNames
): EventProcessor = withMessages(connector.messages, handler, onFatalFailure, propertyNames, scope)

/** Creates an [EventProcessor] from a raw message [Flow], useful when not using a [MessageConnector]. [onFatalFailure] runs when the processor can't go on. */
context(generator: Generators)
fun <EVENT : Event> EventProcessor.Companion.withMessages(
    messages: Flow<ReceivedMessage<EVENT>>,
    handler: EventHandler<EVENT>,
    onFatalFailure: (Throwable) -> Unit,
    propertyNames: MessagePropertyNames = AcmeMessagePropertyNames,
    scope: CoroutineScope = CoroutineScope(SupervisorJob())
): EventProcessor = MessagingEventProcessor(handler = handler, propertyNames = propertyNames, messages = messages, scope = scope, onFatalFailure = onFatalFailure, generators = generator)

/** Creates an [EventProcessor] from a raw message [Flow], using the [CoroutineScope] from the context receiver. [onFatalFailure] runs when the processor can't go on. */
context(generator: Generators, scope: CoroutineScope)
fun <EVENT : Event> EventProcessor.Companion.withMessages(
    messages: Flow<ReceivedMessage<EVENT>>,
    handler: EventHandler<EVENT>,
    onFatalFailure: (Throwable) -> Unit,
    propertyNames: MessagePropertyNames = AcmeMessagePropertyNames
): EventProcessor = withMessages(messages, handler, onFatalFailure, propertyNames, scope)
