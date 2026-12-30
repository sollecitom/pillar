package sollecitom.libs.pillar.messaging.implementation.event.processing

import sollecitom.libs.pillar.messaging.domain.event.processing.EventHandler
import sollecitom.libs.pillar.messaging.domain.event.processing.byType
import assertk.Assert
import assertk.assertThat
import assertk.all
import assertk.assertions.containsExactly
import assertk.assertions.each
import assertk.assertions.isEqualTo
import assertk.assertions.doesNotContain
import assertk.assertions.hasSize
import assertk.assertions.isNotEmpty
import assertk.assertions.isEmpty
import assertk.assertions.isFalse
import assertk.assertions.isInstanceOf
import assertk.assertions.isTrue
import assertk.assertions.isSameInstanceAs
import assertk.assertions.single
import assertk.assertions.support.expected
import assertk.assertions.support.show
import assertk.assertions.prop
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.asFlow
import java.util.concurrent.CompletionException
import java.util.concurrent.CopyOnWriteArrayList
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.TestCoroutineScheduler
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.junit.jupiter.api.TestInstance.Lifecycle.PER_CLASS
import sollecitom.libs.pillar.messaging.conventions.AcmeMessagePropertyNames
import sollecitom.libs.pillar.messaging.test.utils.event.processing.processAndWaitUntilAllAcked
import sollecitom.libs.pillar.messaging.test.utils.message.asReceivedEventSpy
import sollecitom.libs.swissknife.configuration.domain.ConfigurationProblem.OutOfRange
import sollecitom.libs.swissknife.configuration.domain.ConfigurationRefused
import sollecitom.libs.swissknife.configuration.domain.Environment
import sollecitom.libs.swissknife.configuration.domain.ConfigurationProblem.UnknownSetting
import sollecitom.libs.swissknife.configuration.domain.EnvironmentKey
import sollecitom.libs.swissknife.configuration.domain.durationsInWholeMilliseconds
import sollecitom.libs.swissknife.core.domain.identity.Id
import sollecitom.libs.swissknife.core.domain.identity.factory.invoke
import sollecitom.libs.swissknife.core.domain.text.Name
import sollecitom.libs.swissknife.core.domain.versioning.IntVersion
import sollecitom.libs.swissknife.core.test.utils.testProvider
import sollecitom.libs.swissknife.core.utils.Generators
import sollecitom.libs.swissknife.correlation.core.domain.context.InvocationContext
import sollecitom.libs.swissknife.correlation.core.test.utils.testWithInvocationContext
import sollecitom.libs.swissknife.ddd.domain.Event
import sollecitom.libs.swissknife.ddd.domain.EventProcessor
import sollecitom.libs.swissknife.ddd.domain.Happening
import sollecitom.libs.swissknife.ddd.test.utils.create
import sollecitom.libs.swissknife.messaging.domain.event.processing.EventProcessingResult
import sollecitom.libs.swissknife.messaging.domain.event.processing.ProcessEvent
import sollecitom.libs.swissknife.messaging.domain.message.ReceivedMessage
import sollecitom.libs.swissknife.kotlin.failure.policy.catchingFailures
import sollecitom.libs.swissknife.messaging.test.utils.message.*
import sollecitom.libs.swissknife.logger.test.utils.withCapturedLogs
import sollecitom.libs.swissknife.test.utils.assertions.failedThrowing
import kotlin.coroutines.cancellation.CancellationException
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant

@TestInstance(PER_CLASS)
class MessagingEventProcessorTests : Generators by Generators.Companion.testProvider {

    @Test
    fun `processing events by reacting to them at application level`() = testWithInvocationContext {

        val messages = listOf<ReceivedMessageSpy<Event>>(testEvent1().asReceivedEventSpy(), testEvent2().asReceivedEventSpy())

        messages.processAndWaitUntilAllAcked(handlingBothTypes { EventProcessingResult.Success })

        assertThat(messages).each { it.wasAcknowledgedSuccessfully() }
    }

    @Test
    fun `processing events by ignoring them at application level`() = testWithInvocationContext {

        val messages = listOf<ReceivedMessageSpy<Event>>(testEvent1().asReceivedEventSpy(), testEvent2().asReceivedEventSpy())

        messages.processAndWaitUntilAllAcked(handlingBothTypes { EventProcessingResult.NoOp })

        assertThat(messages).each { it.wasAcknowledgedSuccessfully() }
    }

    @Test
    fun `events are dispatched to the handler registered for their type`() = testWithInvocationContext {

        val event1 = testEvent1()
        val event2 = testEvent2()
        val messages = listOf<ReceivedMessageSpy<Event>>(event1.asReceivedEventSpy(), event2.asReceivedEventSpy())
        val processedByHandler1 = mutableListOf<Event>()
        val processedByHandler2 = mutableListOf<Event>()
        val handler = EventHandler.byType<Event>(mapOf(
            TestEvent1.TYPE to ProcessEvent { message -> processedByHandler1 += message.value; EventProcessingResult.Success },
            TestEvent2.TYPE to ProcessEvent { message -> processedByHandler2 += message.value; EventProcessingResult.Success }
        ))

        messages.processAndWaitUntilAllAcked(handler)

        assertThat(processedByHandler1).containsExactly(event1)
        assertThat(processedByHandler2).containsExactly(event2)
    }

    @Test
    fun `a message that fails to process is retried in place until it succeeds, before the next one is processed`() = runTest {

        val failing = testEvent1()
        val following = testEvent2()
        val messages = listOf<ReceivedMessageSpy<Event>>(failing.asReceivedEventSpy(), following.asReceivedEventSpy())
        val attempts = mutableListOf<Event>()
        val processor = EventProcessor.withMessages(messages.asFlow(), handlingBothTypes { message ->
            attempts += message.value
            if (message.value == failing && attempts.size <= 2) error("A temporary error occurred")
            EventProcessingResult.Success
        }, scope = backgroundScope, environment = Environment.EMPTY, onFatalFailure = failingTheTest)

        processor.start()
        messages.waitUntilAllAcked()

        assertThat(attempts).containsExactly(failing, failing, failing, following)
        assertThat(testScheduler.currentTime).isEqualTo(3.seconds.inWholeMilliseconds)
    }

    @Test
    fun `the delay between retries doubles up to a minute`() = runTest {

        val message = testEvent1().asReceivedEventSpy()
        var attempts = 0
        val processor = EventProcessor.withMessages(flowOf(message), handlingBothTypes {
            if (++attempts <= 8) error("A temporary error occurred")
            EventProcessingResult.Success
        }, scope = backgroundScope, environment = Environment.EMPTY, onFatalFailure = failingTheTest)

        processor.start()
        message.awaitSuccessfulAck()

        assertThat(testScheduler.currentTime).isEqualTo((1 + 2 + 4 + 8 + 16 + 32 + 60 + 60).seconds.inWholeMilliseconds)
    }

    @Test
    fun `retrying a failing message with configured retry delays`() = runTest {

        val environment = Environment.from(mapOf(EnvironmentKey.eventProcessingRetryInitialDelay to "100ms", EnvironmentKey.eventProcessingRetryMaximumDelay to "300ms"))
        val message = testEvent1().asReceivedEventSpy()
        var attempts = 0
        val processor = EventProcessor.withMessages(flowOf(message), handlingBothTypes {
            if (++attempts <= 5) error("A temporary error occurred")
            EventProcessingResult.Success
        }, scope = backgroundScope, environment = environment, onFatalFailure = failingTheTest)

        processor.start()
        message.awaitSuccessfulAck()

        assertThat(testScheduler.currentTime).isEqualTo((100 + 200 + 300 + 300 + 300).milliseconds.inWholeMilliseconds)
    }

    @Test
    fun `retrying a failing message with only a long initial retry delay set`() = runTest {

        val environment = Environment.from(mapOf(EnvironmentKey.eventProcessingRetryInitialDelay to "2m"))
        val message = testEvent1().asReceivedEventSpy()
        var attempts = 0
        val processor = EventProcessor.withMessages(flowOf(message), handlingBothTypes {
            if (++attempts <= 3) error("A temporary error occurred")
            EventProcessingResult.Success
        }, scope = backgroundScope, environment = environment, onFatalFailure = failingTheTest)

        processor.start()
        message.awaitSuccessfulAck()

        assertThat(testScheduler.currentTime).isEqualTo((2 + 2 + 2).minutes.inWholeMilliseconds)
    }

    @Test
    fun `attempting to create a processor with a misspelt retry setting`() {

        val environment = Environment.from("event.processing.retry.maximum.dely" to "1m")

        val result = catchingFailures { EventProcessor.withMessages(flowOf(), handlingBothTypes { EventProcessingResult.Success }, environment = environment, onFatalFailure = failingTheTest) }

        assertThat(result).failedThrowing<ConfigurationRefused>().prop(ConfigurationRefused::problems).containsExactly(UnknownSetting(key = "event-processing-retry-maximum-dely", root = "event.processing.retry"))
    }

    @Test
    fun `attempting to create a processor with retry delays out of range`() {

        val environment = Environment.from(mapOf(EnvironmentKey.eventProcessingRetryInitialDelay to "0s", EnvironmentKey.eventProcessingRetryMaximumDelay to "Infinity"))

        val result = catchingFailures { EventProcessor.withMessages(flowOf(), handlingBothTypes { EventProcessingResult.Success }, environment = environment, onFatalFailure = failingTheTest) }

        assertThat(result).failedThrowing<ConfigurationRefused>().prop(ConfigurationRefused::problems).containsExactly(
            OutOfRange(setting = EnvironmentKey.eventProcessingRetryInitialDelay.name, value = "0s", accepts = ACCEPTED_DELAYS),
            OutOfRange(setting = EnvironmentKey.eventProcessingRetryMaximumDelay.name, value = "Infinity", accepts = ACCEPTED_DELAYS)
        )
    }

    @Test
    fun `attempting to create a processor whose maximum retry delay is below its initial one`() {

        val environment = Environment.from(mapOf(EnvironmentKey.eventProcessingRetryInitialDelay to "2s", EnvironmentKey.eventProcessingRetryMaximumDelay to "1s"))

        val result = catchingFailures { EventProcessor.withMessages(flowOf(), handlingBothTypes { EventProcessingResult.Success }, environment = environment, onFatalFailure = failingTheTest) }

        assertThat(result).failedThrowing<ConfigurationRefused>().prop(ConfigurationRefused::problems).containsExactly(
            OutOfRange(setting = EnvironmentKey.eventProcessingRetryMaximumDelay.name, value = "1s", accepts = "at least '${EnvironmentKey.eventProcessingRetryInitialDelay.name}', 2s")
        )
    }

    @Test
    fun `stopping the processor stops retrying a failing message`() = runTest {

        val message = testEvent1().asReceivedEventSpy()
        var attempts = 0
        val processor = EventProcessor.withMessages(flowOf(message), handlingBothTypes {
            attempts++
            error("A bug")
        }, scope = backgroundScope, environment = Environment.EMPTY, onFatalFailure = failingTheTest)
        processor.start()
        delay(10.seconds)
        val attemptsBeforeStopping = attempts

        processor.stop()
        delay(10.minutes)

        assertThat(attempts).isEqualTo(attemptsBeforeStopping)
        assertThat(message.wasAcknowledgedSuccessfully).isFalse()
    }

    @Test
    fun `a message of an unhandled type is acknowledged without reading its value`() = runTest {

        val unreadable = testEvent2().asReceivedEventSpy().withValueReadableAfter(failedReads = Int.MAX_VALUE)
        val handled = testEvent1().asReceivedEventSpy()
        val processed = mutableListOf<Event>()
        val processor = EventProcessor.withMessages(flowOf<ReceivedMessage<Event>>(unreadable, handled), handling(TestEvent1.TYPE) { message ->
            processed += message.value
            EventProcessingResult.Success
        }, scope = backgroundScope, environment = Environment.EMPTY, onFatalFailure = failingTheTest)

        processor.start()
        handled.awaitSuccessfulAck()

        assertThat(unreadable.delegate).wasAcknowledgedSuccessfully()
        assertThat(unreadable.reads).isEqualTo(0)
        assertThat(processed).containsExactly(handled.value)
    }

    @Test
    fun `a message of a handled type whose value can't be read yet is retried in place until it can`() = runTest {

        val event = testEvent1()
        val unreadable = event.asReceivedEventSpy().withValueReadableAfter(failedReads = 2)
        val following = testEvent1().asReceivedEventSpy()
        val processed = mutableListOf<Event>()
        val processor = EventProcessor.withMessages(flowOf<ReceivedMessage<Event>>(unreadable, following), handling(TestEvent1.TYPE) { message ->
            processed += message.value
            EventProcessingResult.Success
        }, scope = backgroundScope, environment = Environment.EMPTY, onFatalFailure = failingTheTest)

        processor.start()
        following.awaitSuccessfulAck()

        assertThat(unreadable.delegate).wasAcknowledgedSuccessfully()
        assertThat(unreadable.delegate.processingFailures).hasSize(2)
        assertThat(processed).containsExactly(event, following.value)
        assertThat(testScheduler.currentTime).isEqualTo((1 + 2).seconds.inWholeMilliseconds)
    }

    @Test
    fun `a type header with a newline is quoted escaped in every logged line, so it can't forge one`() = runTest {

        val forged = ReceivedMessage.inMemorySpy<Event>(testEvent1(), properties = mapOf(AcmeMessagePropertyNames.forEvents.type to "forged\nERROR line"))
        val processor = EventProcessor.withMessages(flowOf<ReceivedMessage<Event>>(forged), handlingBothTypes { EventProcessingResult.Success }, scope = backgroundScope, environment = Environment.EMPTY, onFatalFailure = failingTheTest)

        val logs = withCapturedLogs(PROCESSOR_LOGGER) {
            processor.start()
            delay(10.seconds)
            processor.stop()
        }

        assertThat(logs.entries).isNotEmpty()
        assertThat(logs.entries.map { "${it.message} ${it.error?.message.orEmpty()}" }).each { it.doesNotContain("\n") }
        assertThat(forged.processingFailures).isNotEmpty()
    }

    @Test
    fun `a fatal failure reading a message's value halts the processor instead of retrying`() = runTest {

        val overflow = StackOverflowError("Reading a value nested too deep")
        val unreadable = testEvent1().asReceivedEventSpy().withValueFailing { overflow }
        val halted = CompletableDeferred<Throwable>()
        val processor = EventProcessor.withMessages(flowOf<ReceivedMessage<Event>>(unreadable), handling(TestEvent1.TYPE) { message ->
            message.value
            EventProcessingResult.Success
        }, scope = backgroundScope, environment = Environment.EMPTY, onFatalFailure = halted::complete)

        processor.start()
        val failure = halted.await()

        assertThat(failure).isSameInstanceAs(overflow)
        assertThat(unreadable.delegate.processingFailures).isEmpty()
        assertThat(unreadable.delegate).wasNotAcknowledgedSuccessfully()
    }

    @Test
    fun `a message without an event type is retried in place without halting or acknowledging it`() = runTest {

        val untyped = ReceivedMessage.inMemorySpy<Event>(testEvent1())

        val outcome = processingFor(5.seconds, untyped)

        assertThat(outcome).neverProcessedOrAcknowledged()
        assertThat(outcome.reports).containsExactly(
            SourceReport.ProcessingFailed(attempt = 1, retryingIn = 1.seconds, at = 0.seconds),
            SourceReport.ProcessingFailed(attempt = 2, retryingIn = 2.seconds, at = 1.seconds),
            SourceReport.ProcessingFailed(attempt = 3, retryingIn = 4.seconds, at = (1 + 2).seconds),
            SourceReport.ProcessingEnded(at = 5.seconds)
        )
    }

    @Test
    fun `a message with an unparseable event type is retried in place without halting or acknowledging it`() = runTest {

        val malformed = ReceivedMessage.inMemorySpy<Event>(testEvent1(), properties = mapOf(AcmeMessagePropertyNames.forEvents.type to "not an event type"))

        val outcome = processingFor(5.seconds, malformed)

        assertThat(outcome).neverProcessedOrAcknowledged()
        assertThat(outcome.reports).containsExactly(
            SourceReport.ProcessingFailed(attempt = 1, retryingIn = 1.seconds, at = 0.seconds),
            SourceReport.ProcessingFailed(attempt = 2, retryingIn = 2.seconds, at = 1.seconds),
            SourceReport.ProcessingFailed(attempt = 3, retryingIn = 4.seconds, at = (1 + 2).seconds),
            SourceReport.ProcessingEnded(at = 5.seconds)
        )
    }

    @Test
    fun `an unknown version of a handled event type is retried in place without halting or acknowledging it`() = runTest {

        val newerVersion = testEvent1(type = TestEvent1.TYPE.copy(version = 2.let(::IntVersion))).asReceivedEventSpy()

        val outcome = processingFor(5.seconds, newerVersion)

        assertThat(outcome).neverProcessedOrAcknowledged()
        assertThat(outcome.reports).containsExactly(
            SourceReport.ProcessingFailed(attempt = 1, retryingIn = 1.seconds, at = 0.seconds),
            SourceReport.ProcessingFailed(attempt = 2, retryingIn = 2.seconds, at = 1.seconds),
            SourceReport.ProcessingFailed(attempt = 3, retryingIn = 4.seconds, at = (1 + 2).seconds),
            SourceReport.ProcessingEnded(at = 5.seconds)
        )
    }

    @Test
    fun `an unknown version of a handled event type is retried in place until the handler handles it, before the next one is processed`() = runTest {

        val event = testEvent1(type = TestEvent1.TYPE.copy(version = 2.let(::IntVersion)))
        val newerVersion = event.asReceivedEventSpy().withSourceReportsRecorded(testScheduler)
        val following = testEvent1().asReceivedEventSpy()
        val processed = mutableListOf<Event>()
        val process: suspend (ReceivedMessage<Event>) -> EventProcessingResult = { message ->
            processed += message.value
            EventProcessingResult.Success
        }
        val handler = UpgradableEventHandler(handling(TestEvent1.TYPE, process = process))
        val processor = EventProcessor.withMessages(flowOf<ReceivedMessage<Event>>(newerVersion, following), handler, scope = backgroundScope, environment = Environment.EMPTY, onFatalFailure = failingTheTest)
        processor.start()
        delay(5.seconds)

        handler.upgradeTo(handling(TestEvent1.TYPE, event.type, process = process))
        following.awaitSuccessfulAck()

        assertThat(newerVersion.reports).containsExactly(
            SourceReport.ProcessingFailed(attempt = 1, retryingIn = 1.seconds, at = 0.seconds),
            SourceReport.ProcessingFailed(attempt = 2, retryingIn = 2.seconds, at = 1.seconds),
            SourceReport.ProcessingFailed(attempt = 3, retryingIn = 4.seconds, at = (1 + 2).seconds),
            SourceReport.ProcessingEnded(at = (1 + 2 + 4).seconds)
        )
        assertThat(newerVersion.delegate).wasAcknowledgedSuccessfully()
        assertThat(processed).containsExactly(event, following.value)
    }

    @Test
    fun `a value whose type differs from its message header is retried in place without halting or acknowledging it`() = runTest {

        val mislabelled = ReceivedMessage.inMemorySpy<Event>(testEvent2(), properties = mapOf(AcmeMessagePropertyNames.forEvents.type to TestEvent1.TYPE.stringValue))

        val outcome = processingFor(5.seconds, mislabelled)

        assertThat(outcome).neverProcessedOrAcknowledged()
        assertThat(outcome.reports).containsExactly(
            SourceReport.ProcessingFailed(attempt = 1, retryingIn = 1.seconds, at = 0.seconds),
            SourceReport.ProcessingFailed(attempt = 2, retryingIn = 2.seconds, at = 1.seconds),
            SourceReport.ProcessingFailed(attempt = 3, retryingIn = 4.seconds, at = (1 + 2).seconds),
            SourceReport.ProcessingEnded(at = 5.seconds)
        )
    }

    @Test
    fun `a fatal failure of the message source halts the processor`() = runTest {

        val sourceFailure = StackOverflowError("A fatal failure out of the consumer's receive()")
        val halted = CompletableDeferred<Throwable>()
        val processor = EventProcessor.withMessages(flow<ReceivedMessage<Event>> { throw sourceFailure }, handling(TestEvent1.TYPE) { EventProcessingResult.Success }, scope = backgroundScope, environment = Environment.EMPTY, onFatalFailure = halted::complete)

        processor.start()
        val failure = halted.await()

        assertThat(failure).isEqualTo(sourceFailure)
    }

    @Test
    fun `a failure of the message source halts the processor`() = runTest {

        val sourceFailure = IllegalStateException("The connection to the broker was lost")
        val halted = CompletableDeferred<Throwable>()
        val processor = EventProcessor.withMessages(flow<ReceivedMessage<Event>> { throw sourceFailure }, handling(TestEvent1.TYPE) { EventProcessingResult.Success }, scope = backgroundScope, environment = Environment.EMPTY, onFatalFailure = halted::complete)

        processor.start()
        val failure = halted.await()

        assertThat(failure).isEqualTo(sourceFailure)
    }

    @Test
    fun `a fatal failure out of a handler while the processor is being stopped still halts it`() = runTest {

        val outOfMemory = OutOfMemoryError("Out of memory while a handler cleans up")
        val handling = CompletableDeferred<Unit>()
        val halted = CompletableDeferred<Throwable>()
        val processor = EventProcessor.withMessages(flowOf<ReceivedMessage<Event>>(testEvent1().asReceivedEventSpy()), handling(TestEvent1.TYPE) {
            try {
                handling.complete(Unit)
                awaitCancellation()
            } finally {
                throw outOfMemory
            }
        }, scope = backgroundScope, environment = Environment.EMPTY, onFatalFailure = halted::complete)
        processor.start()
        handling.await()

        processor.stop()

        assertThat(halted.isCompleted).isTrue()
        assertThat(halted.getCompleted()).isTheOriginalOrARecoveredCopyOf(outOfMemory)
    }

    @Test
    fun `a fatal failure out of a handler halts the processor with it instead of retrying`() = runTest {

        val linkageFailure = NoClassDefFoundError("A class the handler needs can't be loaded")
        val message = testEvent1().asReceivedEventSpy()
        val halted = CompletableDeferred<Throwable>()
        val processor = EventProcessor.withMessages(flowOf<ReceivedMessage<Event>>(message), handling(TestEvent1.TYPE) { throw linkageFailure }, scope = backgroundScope, environment = Environment.EMPTY, onFatalFailure = halted::complete)

        processor.start()
        val failure = halted.await()

        assertThat(failure).isTheOriginalOrARecoveredCopyOf(linkageFailure)
        assertThat(message.processingFailures).isEmpty()
        assertThat(message).wasNotAcknowledgedSuccessfully()
    }

    @Test
    fun `a fatal failure carried in a JDK wrapper out of a handler while the processor is being stopped halts it with the fatal failure itself`() = runTest {

        val outOfMemory = OutOfMemoryError("Out of memory while a handler cleans up, carried by a future")
        val handling = CompletableDeferred<Unit>()
        val halted = CompletableDeferred<Throwable>()
        val processor = EventProcessor.withMessages(flowOf<ReceivedMessage<Event>>(testEvent1().asReceivedEventSpy()), handling(TestEvent1.TYPE) {
            try {
                handling.complete(Unit)
                awaitCancellation()
            } finally {
                throw CompletionException(outOfMemory)
            }
        }, scope = backgroundScope, environment = Environment.EMPTY, onFatalFailure = halted::complete)
        processor.start()
        handling.await()

        processor.stop()

        assertThat(halted.isCompleted).isTrue()
        assertThat(halted.getCompleted()).all {
            isSameInstanceAs(outOfMemory)
            prop("suppressed") { it.suppressed.toList() }.single().isInstanceOf<CompletionException>()
        }
    }

    @Test
    fun `a failure of the message source whose message can't be read still halts the processor`() = runTest {

        val sourceFailure = object : IllegalStateException() {
            override val message: String get() = throw IllegalStateException("The message can't be read")
        }
        val halted = CompletableDeferred<Throwable>()
        val processor = EventProcessor.withMessages(flow<ReceivedMessage<Event>> { throw sourceFailure }, handling(TestEvent1.TYPE) { EventProcessingResult.Success }, scope = backgroundScope, environment = Environment.EMPTY, onFatalFailure = halted::complete)

        processor.start()
        val failure = halted.await()

        assertThat(failure).isSameInstanceAs(sourceFailure)
    }

    @Test
    fun `a cancellation raised by the handler is retried in place like any other failure`() = runTest {

        val message = testEvent1().asReceivedEventSpy()
        var attempts = 0
        val processor = EventProcessor.withMessages(flowOf(message), handling(TestEvent1.TYPE) {
            if (++attempts == 1) throw CancellationException("A timeout inside the handler")
            EventProcessingResult.Success
        }, scope = backgroundScope, environment = Environment.EMPTY, onFatalFailure = failingTheTest)

        processor.start()
        message.awaitSuccessfulAck()

        assertThat(attempts).isEqualTo(2)
    }

    @Test
    fun `acknowledgement retry preserves the completed handler result`() = runTest {

        var acknowledgementAttempts = 0
        val message = testEvent1().asReceivedEventSpy { if (++acknowledgementAttempts == 1) error("The broker rejected the acknowledgement") }
        var processingAttempts = 0
        val processor = EventProcessor.withMessages(flowOf(message), handling(TestEvent1.TYPE) {
            processingAttempts++
            EventProcessingResult.Success
        }, scope = backgroundScope, environment = Environment.EMPTY, onFatalFailure = failingTheTest)

        processor.start()
        message.awaitSuccessfulAck()

        assertThat(processingAttempts).isEqualTo(1)
        assertThat(acknowledgementAttempts).isEqualTo(2)
    }

    @Test
    fun `a failure to acknowledge an unhandled message is retried`() = runTest {

        var acknowledgementAttempts = 0
        val message = testEvent2().asReceivedEventSpy { if (++acknowledgementAttempts == 1) error("The broker rejected the acknowledgement") }
        val processor = EventProcessor.withMessages(flowOf(message), handling(TestEvent1.TYPE) { EventProcessingResult.Success }, scope = backgroundScope, environment = Environment.EMPTY, onFatalFailure = failingTheTest)

        processor.start()
        message.awaitSuccessfulAck()

        assertThat(acknowledgementAttempts).isEqualTo(2)
    }

    @Test
    fun `a processor must handle at least one event type`() {

        val result = catchingFailures { EventProcessor.withMessages(flowOf(), handling { EventProcessingResult.Success }, environment = Environment.EMPTY, onFatalFailure = failingTheTest) }

        assertThat(result).failedThrowing<IllegalArgumentException>()
    }

    private companion object {
        const val PROCESSOR_LOGGER = "sollecitom.libs.pillar.messaging.implementation.event.processing.MessagingEventProcessor"
        val ACCEPTED_DELAYS = "at least ${durationsInWholeMilliseconds.start} and at most ${durationsInWholeMilliseconds.endInclusive}"
    }

    // kotlinx.coroutines' stack-trace recovery, on in tests (under -ea) and off in production, may hand on a copy of an error made across a coroutine boundary, of the original's own
    // class and with the original as its cause; a wrapper of another class carrying the original isn't such a copy.
    private fun Assert<Throwable>.isTheOriginalOrARecoveredCopyOf(original: Throwable) = given { actual ->
        if (actual === original || (actual.javaClass == original.javaClass && actual.cause === original)) return@given
        expected("the original ${show(original)}, or a copy of its class whose cause is it, but was ${show(actual)}")
    }

    private val failingTheTest: (Throwable) -> Unit = { error -> throw AssertionError("The processor halted unexpectedly", error) }

    private class CountingEventHandler<EVENT : Event>(private val delegate: EventHandler<EVENT>) : EventHandler<EVENT> by delegate {

        var invocations = 0
            private set

        context(invocationContext: InvocationContext<*>)
        override suspend fun invoke(event: ReceivedMessage<EVENT>): EventProcessingResult {
            invocations++
            return delegate(event)
        }
    }

    private class UpgradableEventHandler<EVENT : Event>(private var current: EventHandler<EVENT>) : EventHandler<EVENT> {

        override val handledTypes: Set<Happening.Type> get() = current.handledTypes

        fun upgradeTo(upgraded: EventHandler<EVENT>) {

            current = upgraded
        }

        context(invocationContext: InvocationContext<*>)
        override suspend fun invoke(event: ReceivedMessage<EVENT>) = current(event)
    }

    /** Runs a processor handling both test types over [message] and a valid one after it for [duration], then stops it and reports what happened. */
    private suspend fun TestScope.processingFor(duration: Duration, message: ReceivedMessageSpy<out Event>): ProcessingOutcome {

        val recorded = message.withSourceReportsRecorded(testScheduler)
        val following = testEvent1().asReceivedEventSpy()
        val handler = CountingEventHandler(handlingBothTypes { EventProcessingResult.Success })
        val halted = CompletableDeferred<Throwable>()
        val processor = EventProcessor.withMessages(flowOf<ReceivedMessage<Event>>(recorded, following), handler, scope = backgroundScope, environment = Environment.EMPTY, onFatalFailure = halted::complete)
        processor.start()
        delay(duration)
        processor.stop()
        return ProcessingOutcome(message = message, following = following, handlerInvocations = handler.invocations, halted = halted.isCompleted, reports = recorded.reports)
    }

    private data class ProcessingOutcome(val message: ReceivedMessageSpy<*>, val following: ReceivedMessageSpy<*>, val handlerInvocations: Int, val halted: Boolean, val reports: List<SourceReport>)

    private fun Assert<ProcessingOutcome>.neverProcessedOrAcknowledged() = all {
        prop(ProcessingOutcome::halted).isFalse()
        prop(ProcessingOutcome::handlerInvocations).isEqualTo(0)
        prop(ProcessingOutcome::message).wasNotAcknowledgedSuccessfully()
        prop(ProcessingOutcome::following).wasNotAcknowledgedSuccessfully()
    }

    /** A received message whose value fails to read [failedReads] times, as one this version of a service can't decode yet does, then reads as [delegate]'s. */
    private class ValueFailingSpy(val delegate: ReceivedMessageSpy<out Event>, private val failedReads: Int, private val failure: () -> Throwable) : ReceivedMessage<Event> by delegate {

        var reads = 0
            private set

        override val value: Event
            get() {
                reads++
                if (reads <= failedReads) throw failure()
                return delegate.value
            }
    }

    private fun ReceivedMessageSpy<out Event>.withValueReadableAfter(failedReads: Int) = ValueFailingSpy(delegate = this, failedReads = failedReads) { IllegalStateException("This version of the service can't read the value yet") }

    private fun ReceivedMessageSpy<out Event>.withValueFailing(failure: () -> Throwable) = ValueFailingSpy(delegate = this, failedReads = Int.MAX_VALUE, failure = failure)

    // What the message's source hears of its retries, as a Pulsar consumer's health detail shows them, and when, by the test's virtual time.
    private class SourceReportsSpy(val delegate: ReceivedMessageSpy<out Event>, private val scheduler: TestCoroutineScheduler) : ReceivedMessage<Event> by delegate {

        private val recorded = CopyOnWriteArrayList<SourceReport>()
        val reports: List<SourceReport> get() = recorded.toList()

        override fun processingFailed(failure: Throwable, attempt: Int, retryingIn: Duration) {

            recorded += SourceReport.ProcessingFailed(attempt = attempt, retryingIn = retryingIn, at = scheduler.currentTime.milliseconds)
            delegate.processingFailed(failure, attempt, retryingIn)
        }

        override fun processingEnded() {

            recorded += SourceReport.ProcessingEnded(at = scheduler.currentTime.milliseconds)
            delegate.processingEnded()
        }
    }

    private sealed interface SourceReport {

        data class ProcessingFailed(val attempt: Int, val retryingIn: Duration, val at: Duration) : SourceReport

        data class ProcessingEnded(val at: Duration) : SourceReport
    }

    private fun ReceivedMessageSpy<out Event>.withSourceReportsRecorded(scheduler: TestCoroutineScheduler) = SourceReportsSpy(delegate = this, scheduler = scheduler)

    private fun handlingBothTypes(process: suspend (ReceivedMessage<Event>) -> EventProcessingResult) = handling(TestEvent1.TYPE, TestEvent2.TYPE, process = process)

    private fun handling(vararg types: Happening.Type, process: suspend (ReceivedMessage<Event>) -> EventProcessingResult) = EventHandler.byType(types.associateWith { ProcessEvent<Event> { message -> process(message) } })

    private fun testEvent1(id: Id = newId(), timestamp: Instant = clock.now(), context: Event.Context = Event.Context.create(), type: Happening.Type = TestEvent1.TYPE) = TestEvent1(id, timestamp, context, type)

    private fun testEvent2(id: Id = newId(), timestamp: Instant = clock.now(), context: Event.Context = Event.Context.create()) = TestEvent2(id, timestamp, context)

    private class TestEvent1(override val id: Id, override val timestamp: Instant, override val context: Event.Context, override val type: Happening.Type) : Event {

        companion object {
            val TYPE: Happening.Type = Happening.Type(name = "test-event-1".let(::Name), version = 1.let(::IntVersion))
        }
    }

    private class TestEvent2(override val id: Id, override val timestamp: Instant, override val context: Event.Context) : Event {

        override val type: Happening.Type get() = TYPE

        companion object {
            val TYPE: Happening.Type = Happening.Type(name = "test-event-2".let(::Name), version = 1.let(::IntVersion))
        }
    }
}
