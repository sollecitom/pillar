# Messaging Pulsar Conventions

How a service's Pulsar consumers behave where the service decides. `PulsarClientConfiguration.eventConsumerOptions(environment)` gives the options its consumers run with: a decode that must be retried waits as the event processor's retries do (`event.processing.retry.initial.delay` and `event.processing.retry.maximum.delay`), so one setting governs every retry in place, and a subscribe refused as busy warns after the client's consumer hand-over limit. Pass them to the consumer factories in `messaging-pulsar-avro` and `messaging-pulsar-json`.
