package dsp.knowledgebase.records;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;

import dsp.knowledgebase.core.CorpusPart;
import java.io.IOException;
import org.junit.jupiter.api.Test;

class PartCountsTest {

    @Test
    void GivenOccurrencesInBothParts_WhenAdd_ThenCountedSeparately() {
        PartCounts counts = new PartCounts();

        counts.add(CorpusPart.EVEN_YEARS, 3);
        counts.add(CorpusPart.ODD_YEARS, 5);
        counts.add(CorpusPart.EVEN_YEARS, 1);

        assertEquals(4, counts.inEvenYears());
        assertEquals(5, counts.inOddYears());
        assertEquals(9, counts.total());
    }

    @Test
    void GivenOtherCounts_WhenAddAll_ThenPartsSummed() {
        PartCounts counts = new PartCounts(1, 2);

        counts.addAll(new PartCounts(10, 20));

        assertEquals(new PartCounts(11, 22), counts);
    }

    @Test
    void GivenReusedObject_WhenReadFields_ThenOldCountsReplaced() throws IOException {
        PartCounts large = new PartCounts(5_000_000_000L, 0);

        assertEquals(large, WritableCopies.copyInto(new PartCounts(7, 8), large));
    }

    @Test
    void GivenPartsSwapped_WhenEquals_ThenDifferent() {
        assertNotEquals(new PartCounts(1, 2), new PartCounts(2, 1));
    }
}
