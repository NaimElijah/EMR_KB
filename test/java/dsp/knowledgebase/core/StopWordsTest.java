package dsp.knowledgebase.core;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Set;
import java.util.TreeSet;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class StopWordsTest {

    private static final Path PROVIDED_LIST = Path.of("docs", "eng-stopwords.txt");

    /** Both sets are those listed in the notes on the implementation in the README. */
    private static final Set<String> ADDED_WORDS =
            Set.of(
                    "s", "t", "d", "ll", "ve", "m", "didn", "doesn", "isn", "wasn", "aren", "weren",
                    "couldn", "wouldn", "shouldn", "hadn", "haven", "hasn", "did", "does", "doing",
                    "having", "shall", "just", "thou", "thee", "thy", "thine", "hath", "ye");

    private static final Set<String> REMOVED_WORDS =
            Set.of(
                    "bill",
                    "computer",
                    "cry",
                    "describe",
                    "detail",
                    "fire",
                    "interest",
                    "mill",
                    "serious",
                    "sincere",
                    "system",
                    "thick",
                    "thin");

    @Test
    void GivenPackagedList_WhenCompared_ThenProvidedListWithOurDocumentedChanges()
            throws IOException {
        Set<String> expected = words(Files.readString(PROVIDED_LIST));
        expected.addAll(ADDED_WORDS);
        expected.removeAll(REMOVED_WORDS);

        Set<String> packaged;
        try (InputStream list = StopWords.class.getResourceAsStream("/stop-words.txt")) {
            packaged = words(new String(list.readAllBytes(), StandardCharsets.UTF_8));
        }
        StopWords stopWords = StopWords.load();

        assertEquals(expected, packaged);
        assertEquals(Set.of(), without(stopWords, packaged));
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "coffee", "system"})
    void GivenWordThatIsNotInTheList_WhenContains_ThenFalse(String word) {
        assertFalse(StopWords.load().contains(word));
    }

    private static Set<String> without(StopWords stopWords, Set<String> words) {
        Set<String> missing = new TreeSet<>(words);
        missing.removeIf(stopWords::contains);
        return missing;
    }

    private static Set<String> words(String lines) {
        return new TreeSet<>(lines.lines().map(String::strip).filter(w -> !w.isEmpty()).toList());
    }
}
