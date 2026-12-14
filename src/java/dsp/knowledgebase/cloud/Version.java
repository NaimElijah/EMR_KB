package dsp.knowledgebase.cloud;

import java.util.Arrays;
import java.util.stream.Collectors;

/** The four ways to run the pipeline that the statistics report compares. */
enum Version {
    PAIRS("pairs", "count-pairs", true),
    PAIRS_NO_AGGREGATION("pairs-no-aggregation", "count-pairs", false),
    STRIPES("stripes", "count-stripes", true),
    STRIPES_NO_AGGREGATION("stripes-no-aggregation", "count-stripes", false);

    /** Name on the command line, and the folder of its results. */
    final String label;

    final String countJob;
    final boolean localAggregation;

    Version(String label, String countJob, boolean localAggregation) {
        this.label = label;
        this.countJob = countJob;
        this.localAggregation = localAggregation;
    }

    /**
     * @throws IllegalArgumentException if no version has this label
     */
    static Version ofLabel(String label) {
        return Arrays.stream(values())
                .filter(version -> version.label.equals(label))
                .findFirst()
                .orElseThrow(
                        () ->
                                new IllegalArgumentException(
                                        "No version '" + label + "'. Use one of " + labels()));
    }

    static String labels() {
        return Arrays.stream(values()).map(v -> v.label).collect(Collectors.joining(", "));
    }
}
