# Small run on EMR: 1% of the corpus

Run on 2026-12-14 to test the jobs on a real cluster before reading the whole corpus.

- **Input:** 1.2 GB (deleted after the runs) in the corpus's own LZO format, copied from 100 random places of the corpus. It has 123,795,600 rows.
- **Cluster:** EMR 7.14.0, 1 primary and 3 worker nodes, all `m4.large`.
- **Duration and cost:** 24.7 minutes for all four versions, including 7 minutes of startup. About $0.21 at $0.13 per machine hour.

## Results

- The mappers read exactly 123,795,600 rows in each version: no row was lost or read twice.
- All four versions wrote identical output: 65,200 trigrams, in the right order.
- N = 12,359,236, with 50.6% of the occurrences in even years.
- 947 of 66,147 trigrams (1.4%) were left out because of 0/0. They hold 30% of all occurrences. A smaller corpus leaves out more trigrams, so the full run should be lower.
- No malformed rows.
- The largest stripe was `new york`, with 117 next words.

## Second run with the faster sort

After the full run we made the sort faster and the launcher safer. On the same day, the new code ran pairs and stripes on this sample again (20.5 minutes, 3 workers, about $0.18). Both outputs were identical to the first run. In the same cluster, the new code sorted the result of the full run again, also with identical output.

Later changes to the launcher (a later start of the count job's reducers, and stricter checks before starting) have been tested locally but not on a cluster.

## Count job

| Version | Local aggregation | Records to reducers | Map output bytes | Shuffled bytes (compressed) | Distinct keys | Step time |
|---|---|---|---|---|---|---|
| Pairs | on | 66,206 | 1,664,040 | 1,306,997 | 66,147 | 115 s |
| Pairs | off | 2,578,507 | 63,110,812 | 10,404,609 | 66,147 | 118 s |
| Stripes | on | 61,225 | 1,655,822 | 1,379,897 | 55,818 | 94 s |
| Stripes | off | 2,578,507 | 65,689,319 | 10,261,298 | 55,818 | 100 s |

## Join job

| Local aggregation | Records to reducers | Shuffled bytes (compressed) | Distinct keys |
|---|---|---|---|
| on, after pairs | 71,156 | 1,352,581 | 3,779 |
| on, after stripes | 71,168 | 1,356,035 | 3,779 |
| off, after pairs | 198,428 | 1,736,439 | 3,779 |
| off, after stripes | 198,428 | 1,729,420 | 3,779 |

The two rows with aggregation on differ slightly because pairs and stripes distribute the trigrams differently over the files of the count job, so each combiner sees a different mix.

The sort job sends one record per output trigram (65,200) in every version.

## What this predicts for the full corpus

The four count jobs used about 1,070 seconds of mapper time in total. The full corpus is 100 times larger. With 8 workers and one mapper per processor, the four full counts should take about 1 hour and 50 minutes. With startup and the join and sort jobs, all four versions should take 2 to 3 hours and cost $2.50 to $3.50 with 9 machines.

**What happened:** the four counts took 2 hours and 20 minutes, half an hour longer than expected. The whole run took 2 hours and 59 minutes and cost about $3.50 ([statistics](statistics.md)).
