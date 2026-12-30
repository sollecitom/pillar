package sollecitom.libs.pillar.messaging.pulsar.avro

import org.apache.avro.Schema
import org.apache.avro.SchemaBuilder
import org.apache.avro.generic.GenericData
import org.apache.avro.generic.GenericRecord
import sollecitom.libs.pillar.messaging.conventions.AcmeMessagePropertyNames
import sollecitom.libs.swissknife.avro.serialization.utils.AvroSerde
import sollecitom.libs.swissknife.core.domain.identity.Id
import sollecitom.libs.swissknife.core.domain.identity.factory.invoke
import sollecitom.libs.swissknife.core.domain.text.Name
import sollecitom.libs.swissknife.core.domain.versioning.IntVersion
import sollecitom.libs.swissknife.core.utils.Generators
import sollecitom.libs.swissknife.ddd.domain.Event
import sollecitom.libs.swissknife.ddd.domain.Happening
import sollecitom.libs.swissknife.ddd.test.utils.create
import sollecitom.libs.swissknife.messaging.domain.event.converter.EventMessageConverterTemplate
import kotlin.time.Instant

/* An event with one field, for the module's broker tests: enough to see which event arrived. */
internal class Paint(override val id: Id, override val timestamp: Instant, override val context: Event.Context, val colour: String) : Event {

    override val type: Happening.Type get() = TYPE

    companion object {
        val TYPE = Happening.Type(name = Name("paint"), version = IntVersion(1))
    }
}

internal fun Generators.newPaint(colour: String) = Paint(id = newId(), timestamp = clock.now(), context = Event.Context.create(), colour = colour)

/* Writes the colour only, and reads it back into a new event. */
internal class PaintSerde(private val generators: Generators) : AvroSerde<Paint> {

    override val schema: Schema = SchemaBuilder.record("Paint").namespace("sollecitom.pillar.test").fields().requiredString("colour").endRecord()

    override fun serialize(value: Paint): GenericRecord = GenericData.Record(schema).apply { put("colour", value.colour) }

    override fun deserialize(value: GenericRecord): Paint = generators.newPaint(colour = value.get("colour").toString())
}

internal object PaintConverter : EventMessageConverterTemplate<Paint>(AcmeMessagePropertyNames) {
    override fun key(event: Paint) = event.colour
}
