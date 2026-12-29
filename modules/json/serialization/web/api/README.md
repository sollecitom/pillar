# JSON Serialization Web API

`HttpFailure.acmeJsonSerde` writes and reads the failures an Acme service answers with as `application/problem+json` bodies: swissknife's transport reasons (`HttpReason.jsonCodecs`) and Acme's own (`AcmeReason.jsonCodecs`), through swissknife's `HttpFailureJsonSerde`. It reads leniently and validates against no schema, so a client keeps a code, reason or fact it doesn't know.

`HttpFailure.acmeJsonSchema` is the catalogue's `HttpFailure.json`, closed to exactly the failures an Acme service sends. It checks what a service sends: this module's tests write, read back and validate one sample of every reason, swissknife's and Acme's, against it, and the web API test utilities' `isFailure` assertions check every answer against it. Clients never validate against it.

Acme's reasons follow swissknife's recipe for a part declaring reasons of its own (web-api-json-serialization's README): the sealed `AcmeReason`, its codecs, this serde, `AcmeReason.samples`, and the catalogue's union schema.
