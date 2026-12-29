# Web API Domain

The reasons Acme's conventions add to swissknife's `HttpFailure`, each named `acme.<reason>` and implementing the sealed `AcmeReason`, so every one lives in its package and the web API test utilities prove each has a sample checked against the catalogue's `HttpFailure.json`:

1. `acme.invalid-invocation-context` (400): the invocation context the request carries, or the gateway builds it from, is missing parts, repeated or invalid;
2. `acme.authenticated-access-required` and `acme.unauthenticated-access-required` (422): the operation requires an authenticated, or an unauthenticated, access;
3. `acme.customer-required` (403): the operation requires a customer to scope it to.

Each is made from its group's companion: `HttpFailure.Refused.customerRequired`.
