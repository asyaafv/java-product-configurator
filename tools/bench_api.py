"""Time POST /api/configurations/check on a running service, one request at a time.

    python tools/bench_api.py [requests]
"""

import http.client
import json
import statistics
import sys
import time

WARMUP = 3000
BODY = json.dumps({"product": "R200", "parts": {"CPU-16": 2, "MEM-64": 8, "SSD-8": 4, "NET-10": 1}})


def one_request(connection):
    start = time.perf_counter_ns()
    connection.request("POST", "/api/configurations/check", BODY, {"Content-Type": "application/json"})
    response = connection.getresponse()
    answer = response.read()
    elapsed = time.perf_counter_ns() - start
    if response.status != 200 or not json.loads(answer)["valid"]:
        raise SystemExit(f"Unexpected answer {response.status}: {answer[:200]}")
    return elapsed / 1e6


def main():
    count = int(sys.argv[1]) if len(sys.argv) > 1 else 5000
    connection = http.client.HTTPConnection("127.0.0.1", 8080, timeout=10)
    for _ in range(WARMUP):
        one_request(connection)
    times = [one_request(connection) for _ in range(count)]
    cuts = statistics.quantiles(times, n=100)
    print(f"{count} requests after {WARMUP} warm-up: "
          f"median {statistics.median(times):.2f} ms, p95 {cuts[94]:.2f} ms, p99 {cuts[98]:.2f} ms")


if __name__ == "__main__":
    main()
