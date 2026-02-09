#  BACKEND CODING STUDY PLAN

# **Timeline: 7 Dec 2025 → 25 Jan 2026**

(8 weekends / 16 focused days)

---

# ✅ WEEKEND 1 — FOUNDATIONAL SYSTEMS THINKING

## **Day 1 — Saturday (Optional Prep Day)**

*(Only if you want to start on the Saturday before December 7)*

- [X]  Review Java Collections
  - [X] Read Book - Head First Java - 3rd edition
  - [X] Read Book - Effective Java - 3rd Edition
- [X]  Review generics + immutability
- [X]  Prepare project folder + modules

---

## **Day 2 — Sunday, 7 Dec 2025 — In-Memory Cache (TTL + Eviction)**

### Major Goals

- Build a TTL cache
- Understand eviction + cleanup strategy

### Checklist

- [X]  Implement `InMemoryCache<K, V>`
- [X]  Store value + expiry timestamp
- [X]  Implement `put`, `get`, `remove`
- [X]  Add TTL expiration logic
- [X]  Background cleaner thread using `ScheduledExecutorService`
- [X]  Add hit/miss metrics
- [X]  Add LRU eviction (optional)
- [X]  Write unit tests (expiry & concurrency)

---

# ✅ WEEKEND 2 — DATA PROCESSING & QUERY PIPELINES

## **Day 3 — Saturday, 13 Dec 2025 — Simple Query Engine**

### Goals

Filtering, sorting, pagination.

### Checklist

- [X]  Define sample domain model (`User`, `Order`, etc.)
- [X]  Implement `filter(Predicate)`
- [X]  Implement `sort(Comparator)`
- [X]  Implement `paginate(page, size)`
- [X]  Build fluent DSL
- [X]  Add basic benchmarks for sorting/querying

---

## **Day 4 — Sunday, 14 Dec 2025 — Indexing + Optimisation**

### Checklist

- [X]  Add optional index structures (e.g., Map-based index)
- [X]  Compare indexed vs non-indexed performance
- [X]  Add simple query planner heuristics
- [X]  Document complexity (O(N), O(log N))
- [X]  Add tests for indexing correctness

---

# ✅ WEEKEND 3 — CONCURRENCY FOUNDATIONS

## **Day 5 — Saturday, 20 Dec 2025 — Java Concurrency Deep Dive**

### Checklist

- [X]  Practice `ReentrantLock`, `ReadWriteLock`
- [X]  Explore race conditions intentionally
- [X]  Fix using synchronisation & atomics
- [X]  Build simple thread-safe counters
- [X]  Write stress tests (100+ threads)

---

## **Day 6 — Sunday, 21 Dec 2025 — Job Scheduler**

### Checklist

- [X]  Implement scheduling queue (min-heap or priority queue)
- [X]  Worker thread pulls next task
- [X]  Implement `scheduleAtFixedRate`
- [X]  Implement `scheduleWithFixedDelay`
- [X]  Add safe shutdown handling
- [X]  Add drift prevention logic
- [X]  Add backpressure rules (optional)

---

# ✅ WEEKEND 4 — CONCURRENCY PART 2

## **Day 7 — Saturday, 27 Dec 2025 — Request Deduplicator**

### Checklist

- [X]  Use `ConcurrentHashMap<Key, CompletableFuture<V>>`
- [X]  Only one backend call per key at a time
- [X]  Handle failures 
- [X]  Handle timeout 
- [X]  Implement TTL invalidation
- [X]  Add load test (multiple concurrent requests same key)

---

## **Day 8 — Sunday, 28 Dec 2025 — Dedup Hardening**

### Checklist

- [X]  Add request batching
- [X]  Handle 1000+ simultaneous callers
- [X]  Add metrics (dedup hits, backend calls avoided)
- [X]  Document distributed dedup using Redis locks

---

# ✅ WEEKEND 5 — RESILIENCE ENGINEERING

## **Day 9 — Saturday, 3 Jan 2026 — Circuit Breaker**

### Checklist

- [X]  Implement state machine: Closed → Open → Half-Open
- [X]  Track sliding window of errors
- [X]  Implement threshold logic
- [X]  Add probes in half-open state
- [X]  Add atomic transitions

---

## **Day 10 — Sunday, 4 Jan 2026 — Hardening + Observability**

### Checklist

- [X]  Add fallback handling
- [X]  Implement retry strategy with jitter
- [X]  Add logs for state transitions
- [X]  Add metrics (open count, fail %, successes)
- [X]  Write unit tests for all transitions

---

# ✅ WEEKEND 6 — FEATURE FLAGS & STORAGE SYSTEM

## **Day 11 — Saturday, 10 Jan 2026 — Build Feature Flag System**

### Checklist

- [X]  Implement flag model
- [X]  Attribute-based targeting rules
- [X]  Percentage rollout (0–100%)
- [X]  Integrate your TTL cache from Weekend 1
- [X]  Pull updates periodically (polling model)

---

## **Day 12 — Sunday, 11 Jan 2026 — Multi-Env + Versioning**

### Checklist

- [X]  Add multi-env support (dev/staging/prod)
- [X]  Add push-based update model
- [X]  Add version history
- [X]  Add audit logs
- [X]  Add fallback / default flag behavior

---

# ✅ WEEKEND 7 — EVENT SYSTEMS

## **Day 13 — Saturday, 17 Jan 2026 — In-Memory Pub/Sub**

### Checklist

- [X]  Create topics & subscriber registry
- [X]  Asynchronous message delivery
- [ ]  Handle slow subscribers (buffer vs drop)
- [ ]  Add unsubscribe support
- [ ]  Write load test

---

## **Day 14 — Sunday, 18 Jan 2026 — Backpressure + Durability**

### Checklist

- [ ]  File-backed persistence (simple log)
- [ ]  Consumer offsets
- [ ]  Replay messages
- [ ]  Partition topics (optional Kafka-style)
- [ ]  Document design decisions

---

# ✅ WEEKEND 8 — ROUTING + FINAL SYSTEM INTEGRATION

## **Day 15 — Saturday, 24 Jan 2026 — Build Load Balancer**

### Checklist

- [ ]  Implement round-robin routing
- [ ]  Implement weighted routing
- [ ]  Health check pings
- [ ]  Failure detection
- [ ]  Sticky session implementation
- [ ]  Testing under random failure

---

## **Day 16 — Sunday, 25 Jan 2026 — System Integration + Final Review**

### Checklist

- [ ]  Integrate:
    - [ ]  Load balancer
    - [ ]  Circuit breaker
    - [ ]  Rate limiter
    - [ ]  Deduplicator
    - [ ]  Feature flags
- [ ]  Architecture diagram: component interactions
- [ ]  Document trade-offs & patterns learned
- [ ]  Run mock interview with your own components
- [ ]  Identify weak areas & create improvement plan