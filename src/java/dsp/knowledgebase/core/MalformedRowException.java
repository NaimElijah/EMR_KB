package dsp.knowledgebase.core;

/** A corpus row does not have the documented columns, so its count cannot be trusted. */
public class MalformedRowException extends Exception {

    /** The message says what is wrong with the row. */
    public MalformedRowException(String message) {
        super(message);
    }

    /** The message says what is wrong with the row, and the cause which value could not be read. */
    public MalformedRowException(String message, Throwable cause) {
        super(message, cause);
    }
}
