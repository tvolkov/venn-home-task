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

## Limitations

Input is processed sequentially. The limit check and the insert are separate steps, so concurrent
calls for the same customer could exceed a limit. A concurrent version would lock a per-customer row
before the check. The unique constraint on customer and load ID already prevents duplicates.
