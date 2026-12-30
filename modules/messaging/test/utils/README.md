# Messaging Test Utils

Test utilities for event processing:

- `processAndWaitUntilAllAcked(handler, environment)` creates an event processor for a list of spy messages, starts it, and waits until every message is acknowledged. The `environment` defaults to an empty one, so the processor retries with its default delays; a test can pass shorter ones. If the processor hits a fatal failure (its message source failed), the call fails with that error instead of halting the process. A message the processor can't process yet (no event type, an unknown version, a value it can't read) is retried in place, so the call waits for it like for any failing handler.
- `asReceivedEventSpy()` turns an event into a received message spy carrying its event-type property.
