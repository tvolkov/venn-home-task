# Velocity limits

Accepts or declines attempts to load funds into customer accounts. Each customer can load at most
$5,000 per day, $20,000 per week and 3 times per day.

## Run

Any JDK from 17 to 27 can start Gradle; JDK 25 is downloaded automatically if it is missing.

    ./gradlew build      # compile and run all tests
    ./gradlew bootRun    # read input.txt, write output.txt

Other files: `./gradlew bootRun --args="--velocity.files.input=in.txt --velocity.files.output=out.txt"`.

With Docker:

    docker build -t venn-home-task .
    docker run --rm --user "$(id -u):$(id -g)" -v "$PWD:/data" venn-home-task

Limits and file paths are set in `src/main/resources/application.yml`.

## How it works

For each line: parse and validate, skip known load IDs, sum up the customer's accepted loads for the
day and week, apply the limits, store the attempt, write the response.

- `limit` - the rules: UTC day and week, limits, decline reasons. No database or file code.
- `load` - one transaction per attempt: duplicate check, decision, storage.
- `file` - reads the input, writes the output.

Usage is calculated from history, without counters. A customer has at most 21 accepted loads per
week (3 per day), so one indexed query reads a handful of rows, and there is no second copy of the
data that could get out of sync.

Declined attempts are stored with a reason. They are needed to detect repeated load IDs and to
answer why was a load attempt declined.

## Storage

In-memory H2. Flyway creates the schema from `src/main/resources/db/migration` then hibernate validates it 
The table `load_attempt` keeps every attempt with its decision.
`UNIQUE (customer_id, load_id)` allows one attempt per load ID, and the index on
`(customer_id, accepted, attempted_at)` serves the usage query.

## Logging

| Level | Message |
|---|---|
| INFO | `Processing started` and `Processing finished: lines= accepted= declined= duplicates= invalid=` |
| INFO | `Load declined: customer= load= reason=` |
| INFO | `Duplicate ignored: customer= load=` |
| WARN | `Line N skipped: <reason>` |
| DEBUG | `Load accepted: customer= load=` |

The database is in memory, so after a run the log is the only record of why a load was declined.
Accepted loads are logged with `./gradlew bootRun --args="--logging.level.ca.venn.velocity=DEBUG"`.
Logs contain IDs but no amounts or raw input lines.

## Tests

`./gradlew build` runs all tests.

- `VelocityWindowTest`, `VelocityLimitPolicyTest`: UTC days and weeks, limits and their order. Plain
  unit tests without Spring.
- `LoadLineParserTest`: valid and malformed lines.
- `LoadServiceTest`: limits, boundaries and repeated load IDs against H2.
- `LoadFileProcessorTest`: invalid lines, duplicates, database and file errors.
- `VelocityLimitsApplicationTest`: the whole application on the provided input, compared with the
  provided output.

## Assumptions

- Only accepted loads count towards the limits, including the 3-loads-per-day limit.
- Limits are inclusive: exactly $5,000.00 per day and $20,000.00 per week are accepted.
- Repeated load IDs are detected per customer: the same ID from another customer is a separate load.
  Repeats are ignored even if the first attempt was declined or the payload differs.
- Days and weeks are calculated in UTC; weeks start on Monday.
- Malformed lines (including zero or out-of-range amounts) are logged with their line number and
  skipped, with no response.
- If several limits are exceeded, the first one is recorded, in this order: daily amount, weekly
  amount, daily count.
- Database and I/O errors, including input that is not UTF-8, stop the run with a non-zero exit code.
  The output file may then be incomplete.
- Output lines end with LF. The provided files use CRLF, so the test compares them line by line.
- The input file has no currency field, so all its amounts are treated as one currency.

## Limitations

Input is processed sequentially, which is enough for one file. `LoadService` is not safe for
concurrent calls for the same customer: the limit check and the insert are separate steps. The next
section describes how to change that.

## Scaling: REST API and parallel processing

This is a design for the next step. It is not implemented here.

### REST endpoint
Add `spring-boot-starter-webmvc` and a controller. Depending on the requirements it may becomes a second entry point 
next to the file reader (or it can replace it) and calls the same `LoadService`:

```java
@PostMapping("/loads")
ResponseEntity<LoadResponse> load(@RequestBody LoadPayload payload) {
    return loadService.process(validator.toRequest(payload))
            .map(decision -> ResponseEntity.ok(LoadResponse.of(decision)))
            .orElseGet(() -> ResponseEntity.noContent().build());
}
```
| Case | Response |
|---|---|
| Accepted or declined | `200` with the same JSON as in the output file. A decline is a normal result, not an error |
| Repeated load ID | `204` without a body, because the task asks for no response |
| Invalid payload | `400` with the reason |
| No database connection or lock in time | `503`. Nothing was stored, so the client can retry with the same load ID |

Other changes:

- Move the JSON records and field validation from `file` to a shared package, so that both entry
  points accept the same input.
- `main` exits when the file is processed. A service has to keep running, so `System.exit` is removed
  and the file reader runs only in a `file` profile with `spring.main.web-application-type: none`.
- The file is trusted, a client is not: it could send another date to avoid a limit. The server should
  set `time` itself or reject values far from the current time.
- Requests may arrive out of order. The limits still hold, because usage is the sum of all accepted
  loads in the UTC day and week. Order only affects which loads are accepted.
- The currency format support could be improved before productionizing this code - simply relying on the `$` currency 
character inside a `"load_amount"` field is error prone and may be difficult to validate. I'd create a separate field in 
the request body, e.g. `"currency"` which would take and ISO currency code. But apparently ths logic around limits
should be revisited with this change since exact limits depend on the load currency. Another alternative is an 
integer in minor units, for example `"load_amount": 586258` for $5,862.58. It has no decimal point at all, but the 
client has to know how many decimals each currency has.


### Virtual threads

```yaml
spring:
  threads:
    virtual:
      enabled: true
  jpa:
    open-in-view: false
  datasource:
    hikari:
      maximum-pool-size: 10
      connection-timeout: 2000
```

Each request runs on its own virtual thread, and the code stays simple and blocking. This fits the
application, because a request spends most of its time waiting for the database.

`open-in-view: false` returns the connection when the transaction ends, not when the response is sent.

### Correct limits under parallel load

Two parallel loads of $3,000 for one customer can both read a usage of $0 and both be accepted.
Virtual threads, `@Transactional` and the unique constraint do not prevent this. Loads of one customer
have to be processed one at a time, so each transaction first locks a row for that customer:

```sql
CREATE TABLE customer (
    customer_id VARCHAR(64) PRIMARY KEY
);
```

```java
public interface CustomerRepository extends Repository<Customer, String> {

    @Modifying
    @Query(value = "insert into customer (customer_id) values (:customerId) on conflict do nothing",
            nativeQuery = true)
    void createIfAbsent(String customerId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select c from Customer c where c.customerId = :customerId")
    Customer lock(String customerId);
}
```

```java
@Transactional
public Optional<LoadDecision> process(LoadRequest request) {
    customers.createIfAbsent(request.customerId());
    customers.lock(request.customerId());
    // duplicate check, usage, decision and insert stay the same
}
```

- The lock comes before the duplicate check. With `READ COMMITTED` isolation, the following queries
  see everything the previous transaction committed.
- Different customers do not block each other. However, a waiting request holds a connection, so the
  database needs a short lock timeout. Otherwise one busy customer can use up the whole pool.
- In-memory H2 belongs to one application instance. Several instances need a shared database such as
  PostgreSQL, where the same row lock works across all of them. H2 supports `on conflict` only with
  `MODE=PostgreSQL`.

Alternatives:

- A lock in Java memory is simpler, but works for one instance only.
- `SERIALIZABLE` isolation needs no extra table, but failed transactions have to be retried.
- A message queue partitioned by `customer_id` handles higher volumes, but the client no longer gets
  the decision in the same request.

### Parallel file processing

For a file, the lock is not enough, because it does not keep the order. Loads of one customer must be
processed in file order, and responses must be written in input order. Each load therefore waits for
the previous load of the same customer, while different customers run in parallel:

```java
Map<String, CompletableFuture<Optional<LoadDecision>>> last = new HashMap<>();
List<CompletableFuture<Optional<LoadDecision>>> results = new ArrayList<>();

for (LoadRequest request : batch) {
    var previous = last.getOrDefault(request.customerId(), CompletableFuture.completedFuture(null));
    var result = previous.thenApplyAsync(ignored -> loadService.process(request), virtualThreads);
    last.put(request.customerId(), result);
    results.add(result);
}
for (var result : results) {
    write(result.join());
}
```

`virtualThreads` is `Executors.newVirtualThreadPerTaskExecutor()`. Reading in batches, for example
1,000 lines, limits memory use. The connection timeout should be longer than in the service, because
here a timeout stops the run.

### Tests to add

- Many parallel loads for one customer, repeated for many customers: accepted loads never exceed the
  limits. The test must fail when the lock is removed.
- The same load ID sent in parallel: one decision, no errors.
- Parallel file processing produces the same output as the provided sample.