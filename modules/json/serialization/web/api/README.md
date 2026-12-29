# JSON Serialization Web API

`HttpFailure.acmeJsonSerde` writes and reads the failures an Acme service answers with as `application/problem+json` bodies: swissknife's transport reasons (`HttpReason.jsonCodecs`) and Acme's own (`AcmeReason.jsonCodecs`), through swissknife's `HttpFailureJsonSerde`, with the catalogue's `HttpFailure.json` as its schema. Its tests write, read back and validate one sample of every reason, swissknife's and Acme's, against that schema, so the wire and the published schema can't drift.
