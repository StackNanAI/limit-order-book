# Limit Order Book & Matching Engine

A price-time priority limit order book and matching engine written in Java, built to model the core sequencing logic of an electronic exchange: order intake, matching, cancellation, and audit logging — with a concurrent, multithreaded pipeline sitting in front of a deliberately single-threaded, deterministic matching core.

## Why single-threaded matching?

Every real exchange — regardless of how parallel the rest of its infrastructure is — funnels the actual matching decision through **one authoritative sequencer**. Matching isn't a place where parallelism helps; it's a place where a single, undisputable sequence of trades is a *correctness requirement*, not an implementation choice. Two orders arriving "at the same time" from the outside world still need one deterministic answer for who traded with whom, at what price, in what order — otherwise the system can't produce an auditable trade record.

This project reflects that: **all concurrency lives around the matching core, never inside it.**

```
Producer threads (order intake)  →  BlockingQueue  →  single matching thread  →  BlockingQueue  →  async audit logger thread
   (parallel, unordered)              (imposes a               (sequential,           (decoupled from
                                        total order)              deterministic)          the hot path)
```

## Features

- Price-time priority matching (limit orders, partial fills, resting orders)
- Order cancellation with O(1) lookup via a secondary order-ID index
- Multithreaded order intake: multiple producer threads submit orders/cancels concurrently through a single queue, guaranteeing a strict processing order regardless of arrival timing
- Asynchronous, non-blocking audit logging (`NEW_ORDER` / `TRADE` / `CANCEL` events) via a producer-consumer pipeline, decoupled from the matching hot path
- A live order-flow simulator: continuously generates realistic orders with prices clustering (Gaussian) around a slowly drifting fair value, plus periodic cancellations
- Automated test suite (JUnit 5): correctness tests for matching, partial fills, price-time priority, and cancellation edge cases, plus a concurrency stress test verifying quantity-conservation invariants under 10,000 concurrently-submitted orders across 4 threads
- Latency/throughput benchmarking, separating burst-load queueing delay from steady-state per-order processing latency

## Architecture

| Component | Responsibility |
|---|---|
| `Order` | Immutable order identity/price/side; mutable remaining quantity |
| `OrderBook` | Core matching logic: `TreeMap`-per-side price levels, `LinkedList` FIFO queues per price, `HashMap` order-ID index for O(1) cancel |
| `MatchingEngine` | Wraps `OrderBook`; the single dedicated thread that drains an `EngineCommand` queue and is the *only* thread that ever touches the book |
| `EngineCommand` | Represents a queued `NEW_ORDER` or `CANCEL` request, carrying a submission timestamp for latency measurement |
| `EventLogger` | Background thread persisting an append-only audit log via a `BlockingQueue`, non-blocking with respect to the matching thread |
| `OrderGenerator` | Continuously produces randomized, realistic orders for live simulation and load testing |
| `LatencyRecorder` | Thread-safe collector of per-command processing latencies, used to compute p50/p99/p99.9 |

### Key design decisions

- **Prices as `long` cents, not `double` dollars** — floating point cannot represent decimal currency exactly (`0.1 + 0.2 ≠ 0.3` in binary), which is unacceptable for a system handling trade value. All prices are integer cents.
- **`TreeMap` + per-price `LinkedList`** — `TreeMap` keeps price levels sorted, giving O(log n) access to the best bid/ask; the `LinkedList` at each level preserves strict FIFO arrival order within a price, enforcing time priority.
- **Single-writer matching core** — rather than fine-grained locks on the book, exactly one thread ever mutates `OrderBook` state. This eliminates the entire class of bugs around lock contention, partial visibility, and lost updates *within the book itself*, and is also what real low-latency engines (e.g., LMAX Disruptor–style architectures) do, for the same reason.
- **Cancels flow through the same queue as new orders** — a cancel is just another `EngineCommand`, sequenced identically to new orders. This guarantees a cancel can never race ahead of, or fall behind, the order it targets.
- **Async audit logging** — trade/order events are pushed to a queue and written to disk on a separate thread. Disk I/O (milliseconds) is orders of magnitude slower than in-memory matching (microseconds); doing it inline would have made the whole system as slow as the disk.

## Correctness: what's tested and why

| Test | Verifies |
|---|---|
| Resting order with no counterpart | No phantom trades generated |
| Full match against a resting order | Basic crossing logic |
| Partial fill | Remainder correctly stays on the book |
| Double-cancel guard | An order can't be cancelled twice |
| Price-time priority | Orders at the same price are matched strictly in arrival order |
| Non-crossing order | An order that shouldn't match doesn't |
| **Concurrency stress test** | 10,000 orders submitted across 4 threads simultaneously; verifies (a) submitted quantity = traded + resting quantity, independently on both sides, (b) no negative quantities, (c) the book is never left in a crossed state (best bid ≥ best ask) |

The stress test is the most important one architecturally: it doesn't just check "did it crash," it checks quantitative invariants that would catch silent corruption (duplicated fills, lost quantity) that could otherwise pass unnoticed.

## Performance

Measured on a single developer machine (not a dedicated benchmarking environment — see *Limitations* below).

| Scenario | Result |
|---|---|
| Burst throughput (100,000 orders submitted immediately) | ~2.0–2.1M orders/sec drain rate |
| Burst p50 / p99 latency | ~21ms / ~27ms *(dominated by queueing delay under backlog, not algorithm cost)* |
| **Steady-state p50 latency** (paced submission, shallow queue) | **~590 μs** |
| **Steady-state p99 latency** | **~1,233 μs** |
| **Steady-state p99.9 latency** | **~1,251 μs** |

**Why two benchmarks?** Dumping 100,000 orders into the queue instantly measures *queueing delay under backlog* — realistic for a burst/news-event scenario, but not representative of per-order processing cost. The steady-state benchmark paces submissions so the queue stays shallow, isolating the actual cost of one order passing through the matching thread. Reporting only the burst number would have been misleading; both numbers together tell the real story.

## Honest limitations

This project prioritizes clarity and correctness over the last order of magnitude of performance. Specific tradeoffs made, and what would change in a production-grade rewrite:

- **Boxed collections**: `TreeMap<Long, LinkedList<Order>>` and `HashMap<Long, Order>` box primitives and allocate on the hot path. A production engine would use primitive-keyed structures (e.g. Agrona's `Long2ObjectHashMap`) to avoid boxing and reduce GC pressure.
- **`LinkedBlockingQueue`**: convenient and correct, but has internal locking overhead. A latency-obsessed rewrite would replace this with a lock-free ring buffer (e.g. LMAX Disruptor or a hand-rolled equivalent).
- **`LinkedList` removal is O(n) within a price level**: cancelling an order requires scanning its price level's list. A production engine would use an intrusive doubly-linked list so any order can be unlinked in O(1) given a direct reference.
- **No JIT warm-up isolation in benchmarks**: results include JVM warm-up effects rather than using a proper JMH harness with forked runs and warm-up iterations excluded.

These are known, deliberate simplifications — not oversights — made to keep the matching logic auditable and the project buildable in a reasonable timeframe, while leaving a clear, articulable path to the optimizations a production system would need.

## Running it

Requires Java 17+ and Maven.

```bash
mvn clean compile      # build
mvn test                # run correctness + concurrency stress tests
mvn exec:java -Dexec.mainClass="com.example.Main"   # run benchmarks + live simulation
```

Running `Main` will:
1. Run the burst and steady-state latency benchmarks, printing throughput and p50/p99/p99.9 latency
2. Run a 10-second live simulation with continuous randomized order flow, printing a book snapshot every second
3. Write a full audit trail of every order, trade, and cancel to `trade_log.txt`

## Project structure

```
src/main/java/com/example/
├── Order.java             # Order identity, price, side, mutable quantity
├── Trade.java             # A completed match between two orders
├── OrderBook.java          # Core price-time priority matching logic
├── MatchingEngine.java     # Single-threaded matching core fed by a command queue
├── EngineCommand.java      # NEW_ORDER / CANCEL command wrapper
├── EventLogger.java        # Async audit log writer
├── OrderEvent.java         # A loggable event (order/trade/cancel)
├── OrderGenerator.java     # Realistic randomized order flow generator
├── LatencyRecorder.java    # Thread-safe latency sample collector
└── Main.java               # Benchmarks + live simulation entry point

src/test/java/com/example/
├── OrderBookTest.java              # Correctness tests
└── MatchingEngineStressTest.java   # Concurrency invariant stress test
```