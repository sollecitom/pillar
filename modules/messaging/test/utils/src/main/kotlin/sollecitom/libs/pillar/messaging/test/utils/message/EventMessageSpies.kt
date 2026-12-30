package sollecitom.libs.pillar.messaging.test.utils.message

import sollecitom.libs.pillar.messaging.conventions.AcmeMessagePropertyNames
import sollecitom.libs.swissknife.core.utils.Generators
import sollecitom.libs.swissknife.ddd.domain.Event
import sollecitom.libs.swissknife.messaging.domain.message.ReceivedMessage
import sollecitom.libs.swissknife.messaging.domain.message.properties.MessagePropertyNames
import sollecitom.libs.swissknife.messaging.test.utils.message.inMemorySpy

context(generator: Generators)
fun <EVENT : Event> EVENT.asReceivedEventSpy(propertyNames: MessagePropertyNames = AcmeMessagePropertyNames, acknowledge: suspend (ReceivedMessage<EVENT>) -> Unit = {}) = ReceivedMessage.inMemorySpy(this, properties = mapOf(propertyNames.forEvents.type to type.stringValue), acknowledge = acknowledge)
