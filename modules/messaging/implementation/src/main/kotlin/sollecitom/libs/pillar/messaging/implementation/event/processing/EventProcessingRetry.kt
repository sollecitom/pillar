package sollecitom.libs.pillar.messaging.implementation.event.processing

import sollecitom.libs.swissknife.configuration.domain.ConfigurationProblem.OutOfRange
import sollecitom.libs.swissknife.configuration.domain.ConfigurationProblems
import sollecitom.libs.swissknife.configuration.domain.Environment
import sollecitom.libs.swissknife.configuration.domain.EnvironmentKey
import sollecitom.libs.swissknife.configuration.domain.Key
import sollecitom.libs.swissknife.configuration.domain.UnknownKeys
import sollecitom.libs.swissknife.configuration.domain.durationsInWholeMilliseconds
import kotlin.time.Duration
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds

/** How long an event processor waits before retrying a message that failed for the first time, unless configured otherwise. */
val defaultEventProcessingRetryInitialDelay: Duration = 1.seconds

/** The longest an event processor waits between retries of a failing message, unless configured otherwise. */
val defaultEventProcessingRetryMaximumDelay: Duration = 1.minutes

/**
 * How long an event processor waits before retrying a message that failed for the first time, such as `1s`; each later wait doubles, up to the [eventProcessingRetryMaximumDelay].
 * From `1ms` to `Int.MAX_VALUE` milliseconds, so a failing message never retries in a busy loop nor waits for ever.
 */
val EnvironmentKey.eventProcessingRetryInitialDelay: Key<Duration> get() = initialDelayKey

/**
 * The longest an event processor waits between retries of a failing message, such as `1m`, bounding how long a message that starts succeeding waits for its next attempt.
 * From the [eventProcessingRetryInitialDelay] to `Int.MAX_VALUE` milliseconds.
 */
val EnvironmentKey.eventProcessingRetryMaximumDelay: Key<Duration> get() = maximumDelayKey

internal data class RetryDelays(val initial: Duration, val maximum: Duration) {

    fun after(delay: Duration) = (delay * 2).coerceAtMost(maximum)

    companion object {

        /** The retry delays [environment] sets, refusing values out of range and reporting keys under the retry settings that name none of them. */
        fun from(environment: Environment): RetryDelays {

            val problems = ConfigurationProblems()
            val initial = problems.within(EnvironmentKey.eventProcessingRetryInitialDelay, environment, accepted = durationsInWholeMilliseconds)
            val maximum = problems.within(EnvironmentKey.eventProcessingRetryMaximumDelay, environment, accepted = durationsInWholeMilliseconds)
            if (initial != null && maximum != null && maximum < initial) {
                problems.add(OutOfRange(setting = maximumDelayKey.name, value = maximum.toString(), accepts = "at least '${initialDelayKey.name}', $initial"))
            }
            problems.addUnknownKeys(environment, root = ROOT, settings = setOf(initialDelayKey, maximumDelayKey), unknownKeys = UnknownKeys.Report)
            problems.reportAndRefuseIfAny()
            return RetryDelays(initial = initial!!, maximum = maximum!!)
        }
    }
}

private const val ROOT = "event.processing.retry"

// Declared after the defaults they read, which would otherwise still be unset.
private val initialDelayKey = EnvironmentKey.duration().defaulted("$ROOT.initial.delay", defaultEventProcessingRetryInitialDelay)
private val maximumDelayKey = EnvironmentKey.duration().defaulted("$ROOT.maximum.delay", defaultEventProcessingRetryMaximumDelay)
