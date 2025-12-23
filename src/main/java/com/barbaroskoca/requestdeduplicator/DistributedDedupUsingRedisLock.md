# Distributed Deduplicator Using Redis Lock

In a distributed environment (multiple JVM instances), the in memory cache 
only provides deduplication on a single instance. Redis is required to handle this b/w the clusters.

In Redis atomic SET command will provide an exclusive lock.


`SET {idempotency_key} {instance_id} NX EX {ttl_seconds}`
- {idempotency_key}: unique request id to identify the lock.
- NX (Not exists): Ensures atomicity for the lock
- EX {ttl_seconds}: The lock will automatically expire to prevent a permanent denial of service.