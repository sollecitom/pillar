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

/**
 * How long an event processor waits before retrying a message whose processing or acknowledgement failed for the first time, `1s` unless set; each later wait doubles, up to the [eventProcessingRetryMaximumDelay].
 * From `1ms` to `Int.MAX_VALUE` milliseconds, so a failing message never retries in a busy loop nor waits for ever.
 */
val EnvironmentKey.eventProcessingRetryInitialDelay: Key<Duration> get() = initialDelayKey

/**
 * The longest an event processor waits between retries of a failing message, `1m` unless set or the initial delay if that's longer, bounding how long a message that starts succeeding waits for its next attempt.
 * From the [eventProcessingRetryInitialDelay] to `Int.MAX_VALUE` milliseconds.
 * The key reads only the raw setting, null when unset: the event processor derives the effective maximum from it and the initial delay.
 */
val EnvironmentKey.eventProcessingRetryMaximumDelay: Key<Duration?> get() = maximumDelayKey

/**
 * How an event processor retries in place a message whose processing or acknowledgement failed: waiting [initialDelay] first, then doubling each wait up to [maximumDelay].
 * A service's consumers retry a decode that must be retried the same way, so one setting governs every retry in place. Equal when both delays are.
 */
class EventProcessingRetry private constructor(val initialDelay: Duration, val maximumDelay: Duration) {

    internal fun delayAfter(delay: Duration) = (delay * 2).coerceAtMost(maximumDelay)

    override fun equals(other: Any?) = this === other || other is EventProcessingRetry && initialDelay == other.initialDelay && maximumDelay == other.maximumDelay

    override fun hashCode() = 31 * initialDelay.hashCode() + maximumDelay.hashCode()

    override fun toString() = "EventProcessingRetry(initialDelay=$initialDelay, maximumDelay=$maximumDelay)"

    companion object {

        /** How long an event processor waits before its first retry of a failing message, unless [eventProcessingRetryInitialDelay] is set. */
        val defaultInitialDelay: Duration = 1.seconds

        /** The maximum delay unless set, raised to the initial delay when that's longer, so setting only a long initial delay is never refused. */
        val defaultMaximumDelay: Duration = 1.minutes

        /** The retry [environment] sets, refusing values out of range and keys under `event.processing.retry` that name none of its settings. */
        fun from(environment: Environment): EventProcessingRetry {

            val problems = ConfigurationProblems()
            val initialDelay = problems.within(initialDelayKey, environment, accepted = durationsInWholeMilliseconds)
            val maximumDelay = when {
                maximumDelayKey.isSetIn(environment) -> problems.within(maximumDelayWhenSet, environment, accepted = durationsInWholeMilliseconds)?.also { maximum ->
                    if (initialDelay != null && maximum < initialDelay) problems.add(OutOfRange(setting = maximumDelayKey.name, value = maximum.toString(), accepts = "at least '${initialDelayKey.name}', $initialDelay"))
                }
                else -> initialDelay?.coerceAtLeast(defaultMaximumDelay)
            }
            problems.addUnknownKeys(environment, root = ROOT, settings = setOf(initialDelayKey, maximumDelayKey), unknownKeys = UnknownKeys.Refuse)
            problems.reportAndRefuseIfAny()
            return EventProcessingRetry(initialDelay = initialDelay!!, maximumDelay = maximumDelay!!)
        }
    }
}

private const val ROOT = "event.processing.retry"

private val initialDelayKey = EnvironmentKey.duration().defaulted("$ROOT.initial.delay", EventProcessingRetry.defaultInitialDelay)
private val maximumDelayKey = EnvironmentKey.duration().optional("$ROOT.maximum.delay")
private val maximumDelayWhenSet = EnvironmentKey.duration().required(maximumDelayKey.name)
