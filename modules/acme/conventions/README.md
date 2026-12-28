# Acme Conventions

Marker interfaces for company-wide conventions, one per concern, and `Conventions`, which extends them all. Functions that depend on a convention take its interface as a Kotlin context parameter, so they're callable only where that convention is in scope.
