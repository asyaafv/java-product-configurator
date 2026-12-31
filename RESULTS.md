# Results

Measured 2026-12-30 on one desktop: Ryzen 7 9800X3D, Windows 11 Pro, OpenJDK 25.0.1. PostgreSQL 18 ran in Docker inside WSL2 on the same machine. The product data is fictional.

## Size

| What | Count | How it was counted |
|---|---|---|
| Parts | 12 | `python tools/spec_to_rules.py --check` |
| Rules | 16, of 4 kinds | same |
| Java tests | 47: 36 without a database, 11 with real HTTP and PostgreSQL | `mvnw verify` |
| Python tests | 19 | `python -m unittest discover tools` |

All passed.

## Time to check one configuration

The configuration is `examples/valid.json`: 15 items picked, with 4 more added by the rules. Each command was run three times.

**In memory, no web server or database** (`mvnw test -Dtest=EngineBenchmark`, 100,000 checks after 200,000 to warm up)

| Run | Median | p95 | p99 |
|---|---|---|---|
| 1 | 8.3 µs | 8.5 µs | 16.5 µs |
| 2 | 8.4 µs | 8.9 µs | 16.8 µs |
| 3 | 8.3 µs | 8.8 µs | 14.9 µs |

**Full HTTP request** (`python tools/bench_api.py`, 5,000 requests after 3,000 to warm up)

| Run | Median | p95 | p99 |
|---|---|---|---|
| 1 | 3.37 ms | 3.65 ms | 6.39 ms |
| 2 | 3.31 ms | 3.65 ms | 4.61 ms |
| 3 | 3.31 ms | 3.72 ms | 4.88 ms |

p95 means 95 out of 100 checks were at least this fast.

**What this shows:** almost none of the request time is the rules. The service reads the catalog from the database for every request, which is probably most of it, but that wasn't measured separately. Keeping the catalog in memory is the obvious next improvement.

**What it doesn't show:** one client sent one request at a time, on the same machine. This says nothing about many users at once, a real network, or a large catalog.

## Checked by hand

- A configuration saved through the API was identical after stopping and restarting the service.
- The first GitHub Actions run passed, with all 47 Java and 19 Python tests, in under a minute: [run 52901628927](https://github.com/asyaafv/java-product-configurator/actions/runs/52901628927).
