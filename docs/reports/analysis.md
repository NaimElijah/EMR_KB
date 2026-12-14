# Analysis: 10 word pairs and their top 5 next words

From the full run over the whole corpus (12,368,376,963 rows): 5,688,265 trigrams of 2,043,878 word pairs. Another 334 word pairs were counted, but all their trigrams are 0/0.

- **Count (r)** is how often the trigram occurs in the whole corpus.
- The judgement names the more frequent next words that were **left out** because their probability is 0/0 (see [why the best word can be missing](#why-the-best-word-can-be-missing)).

## Pairs where the system decides well

### 1. ice cream

| Next word | Probability | Count |
|---|---|---|
| cones | 7.44e-06 | 8,446 |
| soda | 4.27e-06 | 4,495 |
| maker | 3.10e-06 | 3,581 |
| freezer | 2.86e-06 | 3,299 |
| mix | 2.51e-06 | 2,954 |

**Judgement: good.** All five are natural. The singular `cone` (14,550) and `parlor` (9,078) were left out.

### 2. heart disease

| Next word | Probability | Count |
|---|---|---|
| risk | 8.19e-06 | 10,038 |
| mortality | 3.01e-06 | 5,347 |
| prevention | 2.52e-06 | 2,786 |
| patients | 2.29e-06 | 2,667 |
| associated | 1.25e-06 | 1,428 |

**Judgement: very good.** Nothing was left out, and the list reads like the headings of a medical text.

### 3. space shuttle

| Next word | Probability | Count |
|---|---|---|
| challenger | 4.57e-06 | 5,406 |
| program | 2.70e-06 | 2,998 |
| columbia | 2.00e-06 | 2,244 |
| mission | 1.21e-06 | 1,437 |
| main | 1.12e-06 | 1,328 |

**Judgement: very good.** The system learned two shuttle names. `main` looks odd alone, but comes from "space shuttle main engine".

### 4. industrial revolution

| Next word | Probability | Count |
|---|---|---|
| began | 3.06e-06 | 3,492 |
| brought | 2.22e-06 | 2,547 |
| came | 1.36e-06 | 1,570 |
| created | 9.38e-07 | 1,095 |
| took | 8.57e-07 | 1,056 |

**Judgement: good.** The pair is usually the subject of a sentence, and all five are verbs that fit.

### 5. sherlock holmes

| Next word | Probability | Count |
|---|---|---|
| stories | 2.91e-06 | 3,290 |
| story | 9.95e-07 | 1,197 |
| series | 4.60e-07 | 546 |
| society | 3.09e-07 | 365 |
| journal | 2.92e-07 | 347 |

**Judgement: very good.** The books are about the character, so words about stories come first.

### 6. prime minister

| Next word | Probability | Count |
|---|---|---|
| churchill | 1.04e-05 | 13,027 |
| winston | 7.89e-06 | 8,279 |
| said | 5.08e-06 | 5,919 |
| margaret | 4.74e-06 | 5,207 |
| harold | 3.68e-06 | 4,328 |

**Judgement: good.** The predictions are names of prime ministers. `nehru` (6,281) was left out and should have been third.

## Partly reasonable

### 7. blood pressure

| Next word | Probability | Count |
|---|---|---|
| measurement | 9.54e-06 | 10,959 |
| monitoring | 9.32e-06 | 10,374 |
| changes | 7.55e-06 | 8,649 |
| measurements | 7.08e-06 | 8,195 |
| reading | 5.88e-06 | 6,483 |

**Judgement: reasonable, but not the best five.** All five fit, yet the three most frequent words were left out: `control` (18,362), `cuff` (16,975) and `readings` (12,136).

## Pairs where the system fails

### 8. new york

| Next word | Probability | Count |
|---|---|---|
| volunteers | 1.81e-05 | 20,023 |
| telephone | 1.41e-05 | 15,636 |
| bay | 1.29e-05 | 15,202 |
| theatre | 1.22e-05 | 13,501 |
| case | 1.21e-05 | 14,203 |

**Judgement: bad.** Every English speaker expects `city` (3,421,208), `times` (2,093,736) or `state` (880,862). All three were left out.

### 9. central nervous

| Next word | Probability | Count |
|---|---|---|
| tissue | 1.82e-06 | 2,077 |
| organs | 8.92e-07 | 1,091 |
| control | 8.71e-07 | 1,031 |
| mechanisms | 7.76e-07 | 906 |
| sytem | 6.26e-07 | 738 |

**Judgement: bad.** The only sensible answer is `system` (946,264), which was left out. The list even contains its misspelling `sytem`, because the misspelling is rare enough to get a probability.

### 10. world war

| Next word | Probability | Count |
|---|---|---|
| h | 6.36e-06 | 8,207 |
| il | 5.40e-06 | 6,105 |
| began | 4.85e-06 | 5,361 |
| veterans | 4.36e-06 | 4,952 |
| came | 3.20e-06 | 4,002 |

**Judgement: bad.** The right answer, `ii` (2,524,356), was left out. The first two predictions, `h` and `il`, are most likely "II" misread when the books were scanned.

## Why the best word can be missing

The probability of a trigram with count r is built from the trigrams that occur exactly r times in **one** of the two parts of the corpus. For small r there are many: 159,481 for r = 40. For a very large r there is usually none. The formula is then 0/0, and by the lecturer's instruction we leave such trigrams out.

| Count (r) | Trigrams | Left out |
|---|---|---|
| under 1,000 | 5,563,426 | 0% |
| 1,000 to 9,999 | 125,685 | 1.6% |
| 10,000 to 99,999 | 5,730 | 79.4% |
| 100,000 or more | 179 | 98.9% |

Only 6,755 of 5,695,020 trigrams (0.12%) are left out, but they hold 14.4% of all occurrences. The effect on predictions depends on how common the word pair is:

| Word pairs, by number of occurrences | Most frequent next word left out |
|---|---|
| All 2,044,212 counted pairs | 0.24% |
| The 10,000 most common pairs | 38% |
| The 1,000 most common pairs | 77% |
| The 100 most common pairs | 94% |

## Is the estimate itself reasonable?

Multiplying P by N gives the count that the method expects. It should be close to r, and for the counts that matter it is:

| Count (r) | Trigrams it is based on (N_r^0 + N_r^1) | Expected count (P · N) |
|---|---|---|
| 40 | 159,481 | 38.7 |
| 100 | 23,444 | 97.8 |
| 1,000 | 145 | 994 |
| 5,000 | 4 | 4,646 |
| 13,027 (`prime minister churchill`) | 1 | 12,079 |

- **Small counts:** the estimate is slightly below the count. This is the purpose of the method: it takes a little probability from what was seen.
- **Large counts:** the estimate rests on one or a few trigrams, so it is noisy and can swap neighbours. After `new york`, `theatre` (13,501) ranks above `case` (14,203) although it occurs less often.

## Conclusion

The system decides well for most word pairs, because few of them have a very frequent next word. It fails for the most common pairs, exactly where a user would notice. The cause is the method and not the implementation: we recomputed all 5,688,265 probabilities directly from the formula with a separate program, and none differed by more than the rounding of the last digit.

A practical system would fill the gap, for example by using the plain estimate r/N when no trigram occurs exactly r times. `new york city` would then come first. We did not do this, because the assignment defines the formula and the lecturer asked to ignore the 0/0 cases.
