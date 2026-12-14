package dsp.knowledgebase.core;

/** Three consecutive words of the corpus, in lower case. */
public record Trigram(String firstWord, String secondWord, String thirdWord) {

    /** The first two words, separated by a space. */
    public String wordPair() {
        return firstWord + " " + secondWord;
    }

    /** The three words, separated by spaces. */
    @Override
    public String toString() {
        return wordPair() + " " + thirdWord;
    }
}
