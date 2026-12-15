package dsp.knowledgebase.core;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * The words whose trigrams are left out of the knowledge base.
 *
 * <p>The list is the one provided with the assignment, adjusted as described in the notes on the
 * implementation in the README.
 */
public final class StopWords {

    private static final String LIST_RESOURCE = "/stop-words.txt";

    private final Set<String> words;

    private StopWords(Set<String> words) {
        this.words = words;
    }

    /**
     * Reads the list that is packed into the jar.
     *
     * @throws IllegalStateException if the jar was built without the list
     */
    public static StopWords load() {
        try (InputStream list = StopWords.class.getResourceAsStream(LIST_RESOURCE)) {
            if (list == null) {
                throw new IllegalStateException(LIST_RESOURCE + " is missing from the jar");
            }
            BufferedReader reader =
                    new BufferedReader(new InputStreamReader(list, StandardCharsets.UTF_8));
            return new StopWords(reader.lines().collect(Collectors.toUnmodifiableSet()));
        } catch (IOException e) {
            throw new UncheckedIOException("Could not read " + LIST_RESOURCE, e);
        }
    }

    /** Whether {@code lowerCaseWord} is a stop word. */
    public boolean contains(String lowerCaseWord) {
        return words.contains(lowerCaseWord);
    }
}
