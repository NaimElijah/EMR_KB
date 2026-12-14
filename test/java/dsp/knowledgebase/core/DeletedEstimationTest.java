package dsp.knowledgebase.core;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class DeletedEstimationTest {

    private static final double TOLERANCE = 1e-12;

    @Test
    void GivenExampleFromTheAssignment_WhenProbability_ThenFormulaResult() {
        // N = 12, N_1^0 = 3, N_1^1 = 3, T_1^01 = 4, T_1^10 = 2.
        assertEquals(6.0 / (12 * 6), DeletedEstimation.probability(3 + 3, 4 + 2, 12), TOLERANCE);
    }

    @Test
    void GivenTrigramsThatNeverAppearInTheOtherPart_WhenProbability_ThenZero() {
        assertEquals(0.0, DeletedEstimation.probability(5, 0, 100));
    }

    @Test
    void GivenCountsWhoseProductOverflowsLong_WhenProbability_ThenStillCorrect() {
        assertEquals(
                0.5,
                DeletedEstimation.probability(
                        4_000_000_000L, 8_000_000_000_000_000_000L, 4_000_000_000L),
                TOLERANCE);
    }

    @ParameterizedTest
    @CsvSource({"0, 0, 13", "-1, 5, 13", "3, -1, 13", "3, 1, 0"})
    void GivenUndefinedOrImpossibleInput_WhenProbability_ThenIllegalArgument(
            long trigrams, long occurrencesInOtherPart, long totalOccurrences) {
        assertThrows(
                IllegalArgumentException.class,
                () ->
                        DeletedEstimation.probability(
                                trigrams, occurrencesInOtherPart, totalOccurrences));
    }
}
