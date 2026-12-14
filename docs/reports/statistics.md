# Statistics

Key-value records sent from the mappers to the reducers in the full run, their size, and the number of different keys. Unless noted, all numbers are Hadoop's own counters from the logs of the cluster (`s3://emr-kb-9fa74d1c/full/logs/`). The bucket is private, so [full-run-counters.tsv](full-run-counters.tsv) has the counters of all 12 jobs.

- **Run:** 2026-12-14, the whole corpus (12,368,376,963 rows, 122 GB), once per version.
- **Cluster:** EMR 7.14.0, 1 primary and 8 worker nodes, all `m4.large`, 16 reducers.
- **Duration and cost:** 2 hours 59 minutes for all four versions, about $3.50 at $0.13 per machine hour.

All four versions wrote exactly the same list of 5,688,265 trigrams.

## Count job: pairs against stripes

This is the job in which the two versions differ.

| Version | Local aggregation | Records sent | Size before compression | Size sent (compressed) | Different keys | Time |
|---|---|---|---|---|---|---|
| Pairs | without | 238,855,277 | 5,808,887,665 B (5.8 GB) | 970,810,905 B (971 MB) | 5,695,020 | 35:46 |
| Pairs | **with** | **6,124,712** | 153,046,364 B (153 MB) | 129,720,572 B (130 MB) | 5,695,020 | 34:15 |
| Stripes | without | 238,855,277 | 6,047,742,942 B (6.0 GB) | 955,110,573 B (955 MB) | 2,044,212 | 35:22 |
| Stripes | **with** | **5,652,960** | 152,205,914 B (152 MB) | 137,150,107 B (137 MB) | 2,044,212 | 34:12 |

The key is the trigram in pairs and the word pair in stripes. Both write the same 5,695,020 trigrams.

## Join job

Shared by both versions. Local aggregation is a combiner here.

| After | Local aggregation | Records sent | Size before the combiner | Size sent (compressed) | Different keys | Time |
|---|---|---|---|---|---|---|
| Pairs | without | 17,083,814 | 209,582,369 B | 130,389,480 B | 26,536 | 1:38 |
| Pairs | **with** | **5,758,175** | 209,582,369 B | 102,898,435 B | 26,536 | 1:40 |
| Stripes | without | 17,083,814 | 209,582,369 B | 128,541,753 B | 26,536 | 1:26 |
| Stripes | **with** | **5,758,306** | 209,582,369 B | 101,008,633 B | 26,536 | 1:46 |

- The mappers always create 17,083,814 records: 5,695,020 trigrams and two records of sums for almost every one of them.
- With the combiner, almost only the trigrams remain.
- Pairs and stripes differ by 131 records, because they spread the trigrams differently over the files that the mappers of the join read.
- "Different keys" is our own counter. Hadoop's "Reduce input groups" shows 17,627, the number of different values of `r`, because one reduce call takes the sums and the trigrams of the same `r` together.

## Sort job

Shared by both versions. There is nothing to aggregate, because every key is different.

| Records sent | Size before compression | Size sent (compressed) | Different keys | Time |
|---|---|---|---|---|
| 5,688,265 | 174,435,783 B | 94,378,857 to 94,390,436 B | 5,688,265 | 6:06 to 6:24 |

More than 4 of those minutes went into choosing the alphabetical ranges, which the job did twice and from 10 files. The code now does it once, from 2 files. In a later check on the same data, choosing the ranges took 27 seconds and the output was the same.

## What the numbers show

### Local aggregation sends 39 times fewer records

The corpus has one row per trigram and year. The mapper adds up the rows of a trigram before sending it, so 238.9 million records become 6.1 million. Without it, 42 records on average would arrive for each trigram.

### Local aggregation saves only 3 to 4% of the time

The count takes about 35 minutes either way. Every version has to read and unpack the same 122 GB and then drops 98% of the rows. Sending about 840 MB less between the machines is a small part of that.

It does save other resources. Without it, the mappers sort 5.8 GB instead of 153 MB, and the peak memory of a reducer more than doubles (from 567 MB to 1,271 MB in pairs). If fewer rows were dropped, the difference in time would also grow.

### The count jobs left processor time unused

In every version, the count job used only 57 to 60% of the workers' processor time. The counters show a likely cause: the reducers of the pairs count ran for 10,510 seconds in total. The reducers of the sort job, which receive about as many records, needed 619 seconds, so most of the 10,510 must be waiting. By default, Hadoop starts reducers when 5% of the mappers have finished, and on an `m4.large` each one holds 3 GB, the memory of two mappers ([EMR defaults](https://docs.aws.amazon.com/emr/latest/ReleaseGuide/emr-hadoop-task-config.html)).

The launcher now starts the reducers of the count job after the last mapper (`mapreduce.job.reduce.slowstart.completedmaps=1.0`), so that more mappers can run at once. The numbers above are from before this change. We then ran pairs with local aggregation again, on the same corpus and the same kind of cluster (`s3://emr-kb-9fa74d1c/late-reducers/`):

| Count job, pairs with local aggregation | Time | Processor use | Mappers at once, on average | Total reducer time |
|---|---|---|---|---|
| Reducers start after 5% of the mappers | 34:15 | 57% | 19 | 10,510 s |
| Reducers start after the last mapper | **26:46** | 71% | 28 | 263 s |

The count took 22% less time, with the same number of records and exactly the same final output. This is a single run of one version, so we do not know the gain for the others.

### Stripes gains little over pairs here

Stripes has 2.8 times fewer keys, but with local aggregation it sends only 8% fewer records, and the compressed size is even 6% larger.

The reason is the order of the corpus. It consists of about 200 alphabetical files joined together, and the trigrams of one word pair are scattered over all of them. A mapper rarely sees two trigrams of the same pair in a row, so most stripes hold a single word. In running text, where Lin measured a large advantage for stripes, one pair meets many neighbours in every mapper.

Without local aggregation, both send one record per row. Stripes is then slightly larger before compression, because each value also carries the size of its table.

### The memory assumption of stripes holds

According to the log lines of the reducers, the largest table (`Hsum`) was that of `united states`, with 7,058 different next words, followed by `new york` with 6,874. At roughly 100 bytes each, that is under 1 MB.

## Other counters

| Counter | Value |
|---|---|
| N, occurrences of all kept trigrams | 1,160,637,002 |
| Occurrences in even years (part 0) | 587,664,846 (50.6%) |
| Occurrences in odd years (part 1) | 572,972,156 (49.4%) |
| Trigrams left out because of 0/0 | 6,755 (0.12%) |
| Their occurrences | 167,202,892 (14.4%) |
| Malformed rows | 0 (Hadoop does not print a counter that stays 0) |
