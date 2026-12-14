package dsp.knowledgebase.records;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.util.List;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

/** The key and the values of the join job. */
class JoinRecordsTest {

    @Test
    void GivenKeysOfTwoCounts_WhenSorted_ThenSumsComeBeforeTrigramsOfTheSameCount() {
        List<JoinKey> sorted =
                Stream.of(
                                JoinKey.forTrigrams(10),
                                JoinKey.forTrigrams(2),
                                JoinKey.forSums(10),
                                JoinKey.forSums(2))
                        .sorted()
                        .toList();

        assertEquals(
                List.of(
                        JoinKey.forSums(2),
                        JoinKey.forTrigrams(2),
                        JoinKey.forSums(10),
                        JoinKey.forTrigrams(10)),
                sorted);
    }

    @Test
    void GivenReusedKey_WhenReadFields_ThenBothFieldsReplaced() throws IOException {
        JoinKey large = JoinKey.forSums(5_000_000_000L);

        JoinKey copy = WritableCopies.copyInto(JoinKey.forTrigrams(1), large);

        assertEquals(large, copy);
        assertEquals(5_000_000_000L, copy.occurrences());
    }

    @Test
    void GivenSumsFromTwoMappers_WhenAdd_ThenBothFieldsSummed() {
        CountSums sums = new CountSums(1, 4);

        sums.add(new CountSums(2, 10));

        assertEquals(new CountSums(3, 14), sums);
    }

    @Test
    void GivenValueWithSums_WhenReadIntoValueThatHeldATrigram_ThenHoldsTheSums()
            throws IOException {
        JoinValue value = JoinValue.of("black coffee cup");

        WritableCopies.copyInto(value, JoinValue.of(new CountSums(3, 14)));

        assertFalse(value.isTrigram());
        assertEquals(new CountSums(3, 14), value.sums());
    }

    @Test
    void GivenValueWithTrigram_WhenReadIntoValueThatHeldSums_ThenHoldsTheTrigram()
            throws IOException {
        JoinValue value = JoinValue.of(new CountSums(3, 14));

        WritableCopies.copyInto(value, JoinValue.of("black coffee cup"));

        assertTrue(value.isTrigram());
        assertEquals("black coffee cup", value.trigram());
    }
}
