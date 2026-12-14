# ADR-008: Start clusters from a small Java launcher

**Status:** Accepted
**Date:** 2026-12-14

## Context
The three jobs run on EMR for up to four versions: pairs and stripes, each with and without local aggregation. The AWS Academy Learner Lab allows 9 running instances, ends a session after 4 hours, and has a fixed budget.

## Decision
`ClusterLauncher` uploads the jar and starts one cluster whose steps are count, join and sort for each requested version. The cluster shuts itself down after the last step, or as soon as a step fails. It uses AWS SDK for Java 2.57.0, the version of our previous project.

## Consequences
- A forgotten cluster cannot keep costing money.
- One cluster can run several versions, so we pay for starting machines once.
- Results and logs are on S3, so a failed join or sort can be repeated without counting again. The launcher has no option for that: it needs a cluster started by hand with only the missing steps.
- The launcher never repeats a failed request, because a repeated "start cluster" could start a second paid cluster.
- The launcher is in the same jar as the jobs, but the SDK is not packed into it. The cluster never uses the launcher.

## Alternatives considered
- **AWS CLI script or console:** no library needed, but the request could not be tested without starting a cluster, and the assignment shows a Java example.
- **All jobs in one step:** simpler, but a failure in the last job would mean reading the corpus again.
- **One cluster per version:** independent runs, but it pays for starting machines four times.

**Revisit if** the four versions together do not fit in one 4-hour lab session.
