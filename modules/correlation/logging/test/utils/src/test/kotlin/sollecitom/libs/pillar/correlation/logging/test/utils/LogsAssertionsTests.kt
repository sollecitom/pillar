package sollecitom.libs.pillar.correlation.logging.test.utils

import assertk.assertFailure
import assertk.assertThat
import org.json.JSONObject
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.junit.jupiter.api.TestInstance.Lifecycle.PER_CLASS
import sollecitom.libs.pillar.correlation.logging.utils.toLoggingContext
import sollecitom.libs.pillar.json.serialization.correlation.core.context.jsonSerde
import sollecitom.libs.swissknife.core.test.utils.testProvider
import sollecitom.libs.swissknife.core.utils.Generators
import sollecitom.libs.swissknife.correlation.core.domain.context.InvocationContext
import sollecitom.libs.swissknife.correlation.core.domain.context.forked
import sollecitom.libs.swissknife.correlation.core.test.utils.context.authenticated
import sollecitom.libs.swissknife.logger.core.LogEntry
import sollecitom.libs.swissknife.logger.core.LoggingContext
import sollecitom.libs.swissknife.logger.core.LoggingLevel
import sollecitom.libs.swissknife.logger.core.defaults.DefaultFormatToString
import sollecitom.libs.swissknife.logger.core.implementation.withEntries

@TestInstance(PER_CLASS)
class LogsAssertionsTests : Generators by Generators.testProvider {

    @Test
    fun `a JSON log line's invocation context is read`() {

        val context = InvocationContext.authenticated()

        assertThat(listOf(jsonLogLine(context))).haveContext(context)
    }

    @Test
    fun `a JSON log line with content after it holds no invocation context`() {

        val context = InvocationContext.authenticated()
        val logLine = jsonLogLine(context) + " and more"

        assertFailure { assertThat(listOf(logLine)).haveContext(context) }
    }

    @Test
    fun `a text log line's invocation context is read, with an error's stack trace after it`() {

        val context = InvocationContext.authenticated()
        val logLine = textLogLine(logEntry(context.toLoggingContext(), error = IllegalStateException("something failed")))

        assertThat(listOf(logLine)).haveContext(context)
    }

    @Test
    fun `a text log line with content after its logging context holds no invocation context`() {

        val context = InvocationContext.authenticated()
        val logLine = textLogLine(logEntry(context.toLoggingContext())) + " and more"

        assertFailure { assertThat(listOf(logLine)).haveContext(context) }
    }

    @Test
    fun `log entries logged within a forked invocation context pass`() {

        val context = InvocationContext.authenticated()
        val entries = listOf(logEntry(context.forked().toLoggingContext()))

        assertThat(entries).haveContextForkedFrom(context)
    }

    @Test
    fun `a log entry whose invocation context has content after it is refused`() {

        val context = InvocationContext.authenticated()
        val entries = listOf(logEntry(context.forked().toLoggingContext().withValue(INVOCATION_KEY) { "$it and more" }))

        assertFailure { assertThat(entries).haveContextForkedFrom(context) }
    }

    private fun jsonLogLine(context: InvocationContext<*>) = JSONObject().put("message", "something happened").put("context", JSONObject().put(INVOCATION_KEY, InvocationContext.jsonSerde.serialize(context))).toString()

    private fun textLogLine(entry: LogEntry) = DefaultFormatToString(entry)

    private fun logEntry(loggingContext: Map<String, String>, error: Throwable? = null) = LogEntry(loggerName = "a logger", message = "something happened", threadName = "a thread", timestamp = clock.now(), error = error, level = LoggingLevel.INFO, context = LoggingContext.withEntries(loggingContext))

    private fun Map<String, String>.withValue(key: String, change: (String) -> String) = this + (key to change(getValue(key)))

    private companion object {
        const val INVOCATION_KEY = "invocation"
    }
}
