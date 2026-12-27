package sollecitom.libs.pillar.messaging.test.utils.event.processing

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.asFlow
import kotlinx.coroutines.selects.select
import sollecitom.libs.pillar.messaging.domain.event.processing.EventHandler
import sollecitom.libs.pillar.messaging.implementation.event.processing.withMessages
import sollecitom.libs.swissknife.configuration.domain.Environment
import sollecitom.libs.swissknife.core.utils.Generators
import sollecitom.libs.swissknife.ddd.domain.Event
import sollecitom.libs.swissknife.ddd.domain.EventProcessor
import sollecitom.libs.swissknife.messaging.test.utils.message.ReceivedMessageSpy
import sollecitom.libs.swissknife.messaging.test.utils.message.waitUntilAllAcked

context(generator: Generators)
suspend fun <EVENT : Event> List<ReceivedMessageSpy<out EVENT>>.processAndWaitUntilAllAcked(handler: EventHandler<EVENT>, environment: Environment = Environment.EMPTY) = coroutineScope {

    val halted = CompletableDeferred<Throwable>()
    val processor = EventProcessor.withMessages(asFlow(), handler, environment = environment, onFatalFailure = halted::complete)
    processor.start()
    val allAcked = async { waitUntilAllAcked() }
    try {
        select { allAcked.onAwait {}; halted.onAwait { throw it } }
    } finally {
        allAcked.cancel()
        processor.stop()
    }
}
