package dsp.knowledgebase.core;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.nio.charset.StandardCharsets;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class TrigramFilterTest {

    private final TrigramFilter filter = new TrigramFilter(StopWords.load());

    private Optional<Trigram> keep(String ngram) {
        byte[] bytes = ngram.getBytes(StandardCharsets.UTF_8);
        return filter.keep(bytes, bytes.length);
    }

    @Test
    void GivenThreeWords_WhenKeep_ThenTrigram() {
        assertEquals(Optional.of(new Trigram("black", "coffee", "cup")), keep("black coffee cup"));
    }

    @Test
    void GivenUpperCaseLetters_WhenKeep_ThenLowerCased() {
        assertEquals(
                Optional.of(new Trigram("united", "states", "government")),
                keep("United STATES Government"));
    }

    @ParameterizedTest
    @ValueSource(
            strings = {
                "the black coffee",
                "black the coffee",
                "black coffee the",
                "THE black coffee"
            })
    void GivenStopWordInAnyPosition_WhenKeep_ThenDropped(String ngram) {
        assertEquals(Optional.empty(), keep(ngram));
    }

    @ParameterizedTest
    @ValueSource(
            strings = {
                "black coffee .",
                "chapter 12 begins",
                "driver's side door",
                "café noir cup",
                "well-known coffee cup",
                "\"black coffee cup",
                "black\u00a0coffee warm cup"
            })
    void GivenTokenWithAnythingButEnglishLetters_WhenKeep_ThenDropped(String ngram) {
        assertEquals(Optional.empty(), keep(ngram));
    }

    @ParameterizedTest
    @ValueSource(
            strings = {
                "",
                " ",
                "coffee",
                "black coffee",
                "black coffee ",
                " black coffee",
                "black  coffee",
                "black coffee cup ",
                "black coffee cup holder"
            })
    void GivenAnythingButExactlyThreeTokens_WhenKeep_ThenDropped(String ngram) {
        assertEquals(Optional.empty(), keep(ngram));
    }

    @Test
    void GivenBufferLongerThanTheNgram_WhenKeep_ThenBytesAfterTheLengthIgnored() {
        byte[] reusedBuffer = "black coffee cup1999 the".getBytes(StandardCharsets.UTF_8);

        assertEquals(
                Optional.of(new Trigram("black", "coffee", "cup")),
                filter.keep(reusedBuffer, "black coffee cup".length()));
    }

    @Test
    void GivenTrigram_WhenWordPairAndToString_ThenWordsJoinedBySpaces() {
        Trigram trigram = new Trigram("black", "coffee", "cup");

        assertEquals("black coffee", trigram.wordPair());
        assertEquals("black coffee cup", trigram.toString());
    }
}
