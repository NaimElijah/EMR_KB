"""Computes the expected results of the corpus sample, without using any of the project's Java code.

Run it again when src/resources/stop-words.txt changes, from the project folder:

    python test/tools/compute_expected_results.py
"""

import collections
import gzip
import pathlib
import re

PROJECT = pathlib.Path(__file__).resolve().parents[2]
RESOURCES = PROJECT / "test" / "resources"
STOP_WORDS = set((PROJECT / "src" / "resources" / "stop-words.txt").read_text("utf-8").split())
ENGLISH_WORD = re.compile(r"[A-Za-z]+")


def kept_trigram(ngram):
    words = ngram.split(" ")
    if len(words) != 3 or not all(map(ENGLISH_WORD.fullmatch, words)):
        return None
    trigram = tuple(word.lower() for word in words)
    return None if STOP_WORDS.intersection(trigram) else trigram


def count_by_part():
    counts = collections.defaultdict(lambda: [0, 0])
    with gzip.open(RESOURCES / "corpus-sample.tsv.gz", "rt", encoding="utf-8", errors="replace") as rows:
        for row in rows:
            ngram, year, occurrences = row.split("\t")[:3]
            trigram = kept_trigram(ngram)
            if trigram:
                counts[trigram][int(year) % 2] += int(occurrences)
    return counts


def probabilities(counts):
    total = sum(map(sum, counts.values()))
    trigrams = collections.Counter()  # N_r^0 + N_r^1, by r
    in_other_part = collections.Counter()  # T_r^01 + T_r^10, by r
    for even, odd in counts.values():
        for here, there in ((even, odd), (odd, even)):
            if here:
                trigrams[here] += 1
                in_other_part[here] += there
    result = []
    for trigram, parts in counts.items():
        r = sum(parts)
        if trigrams[r]:  # Otherwise the probability is 0/0 and the trigram is left out.
            result.append((trigram, in_other_part[r] / trigrams[r] / total))
    return sorted(result, key=lambda item: (item[0][:2], -item[1], item[0][2]))


def write(name, lines):
    (RESOURCES / name).write_text("".join(line + "\n" for line in lines), "utf-8", newline="\n")


if __name__ == "__main__":
    trigram_counts = count_by_part()
    write(
        "corpus-sample-expected-counts.tsv",
        (f"{' '.join(t)}\t{trigram_counts[t][0]}\t{trigram_counts[t][1]}" for t in sorted(trigram_counts)),
    )
    write(
        "corpus-sample-expected-output.tsv",
        (f"{' '.join(t)}\t{p!r}" for t, p in probabilities(trigram_counts)),
    )
