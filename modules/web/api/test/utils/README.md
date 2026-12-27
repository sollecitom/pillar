# Web API Test Utils

Test utilities for HTTP API endpoints. Provides `ErrorsEndpointHttpTestSpecification` (reusable tests for invalid access, bad content type, malformed JSON, invalid version), `ApiError` assertion helpers, and `LocalPodWithWebDrivingAdapter.testContainers(…)` for container-based integration tests with web driving adapters. A pod stops every container even when one fails to stop, then reports the failures together.
