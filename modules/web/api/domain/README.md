# Web API Domain

The reasons Acme's conventions add to swissknife's `HttpFailure`, each named `acme.<reason>` and implementing the sealed `AcmeReason`, so every one lives in its package and the web API test utilities prove each has a sample checked against the catalogue's `HttpFailure.json`:

1. `acme.invalid-invocation-context` (400): the invocation context is invalid. Its `source` says where it came from: a header, with the header's name and what it must hold (at most how many times, in which encoding, valid against which published schema), or the gateway, which refused the request's credentials or gateway headers. Every fact is the service's own, never what the request held. A source or header encoding a reader doesn't know reads as its `Unrecognised` case, kept by name, for reading only (the serde refuses to write it); since a received header source holds text the other party chose, its `toString` escapes control characters;
2. `acme.authenticated-access-required` and `acme.unauthenticated-access-required` (422): the operation requires an authenticated, or an unauthenticated, access;
3. `acme.customer-required` (403): the operation requires a customer to scope it to.

Each is made from its group's companion: `HttpFailure.Refused.customerRequired`. Each is a refusal, so applied nothing, which the web API test utilities check for every sample.
