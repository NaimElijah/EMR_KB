package dsp.knowledgebase.core;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.charset.StandardCharsets;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class CorpusRowParserTest {

    private static final Trigram CUP = new Trigram("black", "coffee", "cup");

    private final CorpusRowParser parser = new CorpusRowParser(new TrigramFilter(StopWords.load()));

    private Optional<CorpusRow> parse(String row) throws MalformedRowException {
        byte[] bytes = row.getBytes(StandardCharsets.UTF_8);
        return parser.parse(bytes, bytes.length);
    }

    @Test
    void GivenRowFromEvenYear_WhenParse_ThenCountedInEvenPart() throws MalformedRowException {
        assertEquals(
                Optional.of(new CorpusRow(CUP, CorpusPart.EVEN_YEARS, 7)),
                parse("black coffee cup\t1998\t7\t5\t3"));
    }

    @Test
    void GivenRowFromOddYear_WhenParse_ThenCountedInOddPart() throws MalformedRowException {
        assertEquals(
                Optional.of(new CorpusRow(CUP, CorpusPart.ODD_YEARS, 7)),
                parse("black coffee cup\t1999\t7\t5\t3"));
    }

    @Test
    void GivenSameNgramOnTwoRows_WhenParse_ThenEachRowKeepsItsOwnYearAndCount()
            throws MalformedRowException {
        parse("black coffee cup\t1998\t7\t5\t3");

        assertEquals(
                Optional.of(new CorpusRow(CUP, CorpusPart.ODD_YEARS, 2)),
                parse("black coffee cup\t1999\t2\t2\t1"));
    }

    @Test
    void GivenNgramThatStartsWithThePreviousOne_WhenParse_ThenReadAsItsOwnTrigram()
            throws MalformedRowException {
        parse("black coffee cup\t1998\t7\t5\t3");

        assertEquals(
                Optional.of(new Trigram("black", "coffee", "cups")),
                parse("black coffee cups\t1998\t1\t1\t1").map(CorpusRow::trigram));
        assertEquals(
                Optional.of(CUP), parse("black coffee cup\t1998\t1\t1\t1").map(CorpusRow::trigram));
    }

    @Test
    void GivenDroppedNgramBetweenKeptOnes_WhenParse_ThenOnlyThatRowIsEmpty()
            throws MalformedRowException {
        assertTrue(parse("black coffee cup\t1998\t7\t5\t3").isPresent());
        assertTrue(parse("black coffee .\t1998\t7\t5\t3").isEmpty());
        assertTrue(parse("black coffee .\t1999\t7\t5\t3").isEmpty());
        assertTrue(parse("black coffee cup\t1999\t7\t5\t3").isPresent());
    }

    @Test
    void GivenBufferLongerThanTheRow_WhenParse_ThenBytesAfterTheLengthIgnored()
            throws MalformedRowException {
        byte[] reusedBuffer =
                "black coffee cup\t1998\t7\t5\t3456\t9".getBytes(StandardCharsets.UTF_8);

        assertEquals(
                Optional.of(new CorpusRow(CUP, CorpusPart.EVEN_YEARS, 7)),
                parser.parse(reusedBuffer, "black coffee cup\t1998\t7\t5\t3".length()));
    }

    @ParameterizedTest
    @ValueSource(
            strings = {
                "",
                "black coffee cup",
                "black coffee cup\t1998",
                "black coffee cup\t1998\t7\t5",
                "black coffee cup\t1998\t7\t5\t3\t1",
                "black coffee cup\tyear\t7\t5\t3",
                "black coffee cup\t1998\tmany\t5\t3",
                "black coffee cup\t1998\t\t5\t3",
                "black coffee cup\t1998\t0\t5\t3",
                "black coffee cup\t1998\t-7\t5\t3"
            })
    void GivenRowThatBreaksTheFormat_WhenParse_ThenMalformedRowException(String row) {
        assertThrows(MalformedRowException.class, () -> parse(row));
    }
}
