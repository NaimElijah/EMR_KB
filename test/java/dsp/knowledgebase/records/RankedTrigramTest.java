package dsp.knowledgebase.records;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.io.IOException;
import java.util.List;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

class RankedTrigramTest {

    @Test
    void GivenMixedTrigrams_WhenSorted_ThenPairAscendingProbabilityDescendingNextWordAscending() {
        List<RankedTrigram> sorted =
                Stream.of(
                                new RankedTrigram("green tea", 0.1, "cup"),
                                new RankedTrigram("green tea", 0.2, "leaves"),
                                new RankedTrigram("black coffee", 0.1, "table"),
                                new RankedTrigram("black coffee", 0.1, "cup"))
                        .sorted()
                        .toList();

        assertEquals(
                List.of(
                        new RankedTrigram("black coffee", 0.1, "cup"),
                        new RankedTrigram("black coffee", 0.1, "table"),
                        new RankedTrigram("green tea", 0.2, "leaves"),
                        new RankedTrigram("green tea", 0.1, "cup")),
                sorted);
    }

    @Test
    void GivenFirstWordThatStartsAnotherFirstWord_WhenSorted_ThenShorterWordFirst() {
        RankedTrigram newYork = new RankedTrigram("new york", 0.1, "harbor");
        RankedTrigram newark = new RankedTrigram("newark airport", 0.9, "express");

        assertEquals(List.of(newYork, newark), Stream.of(newark, newYork).sorted().toList());
    }

    @Test
    void GivenReusedObject_WhenReadFields_ThenAllFieldsReplaced() throws IOException {
        RankedTrigram source = new RankedTrigram("black coffee", 1.0 / 13, "cup");

        assertEquals(
                source,
                WritableCopies.copyInto(new RankedTrigram("green tea", 0.5, "leaves"), source));
    }

    @Test
    void GivenTrigram_WhenToString_ThenWordsSeparatedBySpaces() {
        assertEquals("black coffee cup", new RankedTrigram("black coffee", 0.1, "cup").trigram());
    }
}
