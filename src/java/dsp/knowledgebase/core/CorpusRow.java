package dsp.knowledgebase.core;

/** How often a trigram occurs in one year, and the corpus part that year belongs to. */
public record CorpusRow(Trigram trigram, CorpusPart part, long occurrences) {}
