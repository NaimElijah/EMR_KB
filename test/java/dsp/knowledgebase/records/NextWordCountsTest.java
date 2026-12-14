package dsp.knowledgebase.records;

import static org.junit.jupiter.api.Assertions.assertEquals;

import dsp.knowledgebase.core.CorpusPart;
import java.io.IOException;
import java.util.Map;
import org.junit.jupiter.api.Test;

class NextWordCountsTest {

    @Test
    void GivenSameWordTwice_WhenAdd_ThenOneEntryWithTheSum() {
        NextWordCounts stripe = new NextWordCounts();

        stripe.add("cup", CorpusPart.EVEN_YEARS, 1);
        stripe.add("cup", CorpusPart.ODD_YEARS, 2);
        stripe.add("table", CorpusPart.ODD_YEARS, 4);

        assertEquals(
                Map.of("cup", new PartCounts(1, 2), "table", new PartCounts(0, 4)), stripe.asMap());
    }

    @Test
    void GivenTwoStripes_WhenAddAll_ThenMergedWordByWord() {
        NextWordCounts sum = stripeOf("cup", 1);

        sum.addAll(stripeOf("cup", 10));
        sum.addAll(stripeOf("table", 5));

        assertEquals(
                Map.of("cup", new PartCounts(11, 0), "table", new PartCounts(5, 0)), sum.asMap());
    }

    @Test
    void GivenMergedStripeReusedForTheNextRecord_WhenAddAll_ThenEarlierSumUnchanged()
            throws IOException {
        // Hadoop reads every value of a reduce call into the same object.
        NextWordCounts reused = stripeOf("cup", 1);
        NextWordCounts sum = new NextWordCounts();

        sum.addAll(reused);
        WritableCopies.copyInto(reused, stripeOf("cup", 100));
        sum.addAll(reused);

        assertEquals(Map.of("cup", new PartCounts(101, 0)), sum.asMap());
    }

    @Test
    void GivenMergedStripeThatChangesLater_WhenAddAll_ThenSumDoesNotChangeWithIt() {
        NextWordCounts merged = stripeOf("cup", 1);
        NextWordCounts sum = new NextWordCounts();

        sum.addAll(merged);
        merged.add("cup", CorpusPart.EVEN_YEARS, 1000);

        assertEquals(Map.of("cup", new PartCounts(1, 0)), sum.asMap());
    }

    @Test
    void GivenReusedObject_WhenReadFields_ThenOldWordsGone() throws IOException {
        NextWordCounts old = stripeOf("cup", 1);

        WritableCopies.copyInto(old, stripeOf("table", 2));

        assertEquals(Map.of("table", new PartCounts(2, 0)), old.asMap());
    }

    @Test
    void GivenEmptyStripe_WhenReadFields_ThenEmpty() throws IOException {
        assertEquals(
                Map.of(),
                WritableCopies.copyInto(stripeOf("cup", 1), new NextWordCounts()).asMap());
    }

    private static NextWordCounts stripeOf(String word, long evenYearOccurrences) {
        NextWordCounts stripe = new NextWordCounts();
        stripe.add(word, CorpusPart.EVEN_YEARS, evenYearOccurrences);
        return stripe;
    }
}
