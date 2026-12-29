package sollecitom.libs.pillar.correlation.logging.test.utils

import assertk.Assert
import assertk.assertions.isEqualTo
import assertk.assertions.isNotEmpty
import assertk.assertions.isNotNull
import org.json.JSONObject
import sollecitom.libs.pillar.json.serialization.correlation.core.context.jsonSerde
import sollecitom.libs.swissknife.correlation.core.domain.context.InvocationContext
import sollecitom.libs.swissknife.correlation.core.test.utils.context.wasForkedFrom
import sollecitom.libs.swissknife.json.parsing.JsonParsing
import sollecitom.libs.swissknife.json.parsing.attemptToParse
import sollecitom.libs.swissknife.json.parsing.parse
import sollecitom.libs.swissknife.json.utils.getJSONObjectOrNull
import sollecitom.libs.swissknife.logger.core.LogEntry

/** Asserts that there are log lines, unless [allowEmpty], and that each was logged within an invocation context forked from [invocationContext]. Each line is read as the JSON or the text formatter writes it, and its context must be standard JSON. */
fun Assert<List<String>>.haveContextForkedFrom(invocationContext: InvocationContext<*>, allowEmpty: Boolean = false) = given { logs ->

    if (!allowEmpty) {
        assertThat(logs).isNotEmpty()
    }
    logs.forEach { logLine ->
        val context = invocationContextIn(logLine)
        assertThat(context).isNotNull().wasForkedFrom(invocationContext)
    }
}

/** Asserts that there are log lines, unless [allowEmpty], and that each was logged within [invocationContext] itself. Each line is read as [haveContextForkedFrom] reads it. */
fun Assert<List<String>>.haveContext(invocationContext: InvocationContext<*>, allowEmpty: Boolean = false) = given { logs ->

    if (!allowEmpty) {
        assertThat(logs).isNotEmpty()
    }
    logs.forEach { logLine ->
        val context = invocationContextIn(logLine)
        assertThat(context).isNotNull().isEqualTo(invocationContext)
    }
}

/** Asserts that there are entries, and that each was logged within an invocation context forked from [invocationContext], which its logging context holds as standard JSON. */
fun Assert<List<LogEntry>>.haveContextForkedFrom(invocationContext: InvocationContext<*>) = given { entries ->

    assertThat(entries).isNotEmpty()
    entries.forEach { entry ->
        assertThat(entry.invocationContext()).isNotNull().wasForkedFrom(invocationContext)
    }
}

private fun LogEntry.invocationContext() = context.asMap()[INVOCATION_CONTEXT_KEY]?.let { JSONObject.parse(it) }?.let(InvocationContext.jsonSerde::deserialize)

// A JSON line holds the logging context as an object; any other line is read as the text formatter writes it.
private fun invocationContextIn(logLine: String): InvocationContext<*>? = when (val line = JSONObject.attemptToParse(logLine)) {
    is JsonParsing.Parsed -> line.value.getJSONObjectOrNull(JSON_CONTEXT_FIELD)?.invocationContext()
    is JsonParsing.Malformed -> logLine.textFormatContext()?.let { JSONObject.parse(it) }?.invocationContext()
}

private fun JSONObject.invocationContext() = getJSONObjectOrNull(INVOCATION_CONTEXT_KEY)?.let(InvocationContext.jsonSerde::deserialize)

// The text formatter ends a line's first part with the logging context as JSON after this delimiter; an error's stack trace follows on the next lines.
private fun String.textFormatContext(): String? = takeIf { TEXT_CONTEXT_DELIMITER in it }?.substringAfterLast(TEXT_CONTEXT_DELIMITER)?.substringBefore('\n')

// The key the invocation context is logged under, as swissknife's correlation logging utilities name it in `InvocationContext.toLoggingContext`.
private const val INVOCATION_CONTEXT_KEY = "invocation"
private const val JSON_CONTEXT_FIELD = "context"
private const val TEXT_CONTEXT_DELIMITER = " - context: "
