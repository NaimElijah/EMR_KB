package dsp.knowledgebase.core;

import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.Optional;

/** Decides which n-grams of the corpus belong in the knowledge base. */
public final class TrigramFilter {

    private static final int SPACES_IN_A_TRIGRAM = 2;

    private final StopWords stopWords;

    /** A filter that drops every trigram with one of {@code stopWords}. */
    public TrigramFilter(StopWords stopWords) {
        this.stopWords = stopWords;
    }

    /**
     * Keeps an n-gram that has exactly three tokens, all made of English letters and none a stop
     * word. Upper and lower case count as the same word.
     *
     * @param ngram UTF-8 text in the first {@code length} bytes; later bytes are ignored, because
     *     Hadoop reuses its buffers without clearing them
     * @return the trigram in lower case, or empty if the n-gram is dropped
     */
    public Optional<Trigram> keep(byte[] ngram, int length) {
        if (!isThreeWordsOfLetters(ngram, length)) {
            return Optional.empty();
        }
        String[] words =
                new String(ngram, 0, length, StandardCharsets.US_ASCII)
                        .toLowerCase(Locale.ROOT)
                        .split(" ");
        for (String word : words) {
            if (stopWords.contains(word)) {
                return Optional.empty();
            }
        }
        return Optional.of(new Trigram(words[0], words[1], words[2]));
    }

    /** Works on the raw bytes, so the many n-grams it rejects never become strings. */
    private static boolean isThreeWordsOfLetters(byte[] ngram, int length) {
        int spaces = 0;
        boolean insideWord = false;
        for (int i = 0; i < length; i++) {
            if (isEnglishLetter(ngram[i])) {
                insideWord = true;
            } else if (ngram[i] == ' ' && insideWord) {
                spaces++;
                insideWord = false;
            } else {
                return false;
            }
        }
        return insideWord && spaces == SPACES_IN_A_TRIGRAM;
    }

    private static boolean isEnglishLetter(byte character) {
        return (character >= 'a' && character <= 'z') || (character >= 'A' && character <= 'Z');
    }
}
