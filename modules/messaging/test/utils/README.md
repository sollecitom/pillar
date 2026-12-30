# Messaging Test Utils

Test utilities for event processing:

- `processAndWaitUntilAllAcked(handler, environment)` creates an event processor for a list of spy messages, starts it, and waits until every message is acknowledged. The `environment` defaults to an empty one, so the processor retries with its default delays; a test can pass shorter ones. If the processor hits a fatal failure, the call fails with that error instead of halting the process, and if it retries a message (a failing handler, no event type, an unknown version, a value it can't read), the call fails at the first retry with what failed, instead of waiting for a message that may never be processed.
- `asReceivedEventSpy()` turns an event into a received message spy carrying its event-type property.
