package dsp.knowledgebase.records;

import java.io.IOException;
import org.apache.hadoop.io.DataInputBuffer;
import org.apache.hadoop.io.DataOutputBuffer;
import org.apache.hadoop.io.Writable;

/** Sends records through Hadoop's serialization the way the shuffle does. */
final class WritableCopies {

    private WritableCopies() {}

    /** Writes {@code source}, then reads it into {@code target}, which may hold an older record. */
    static <T extends Writable> T copyInto(T target, T source) throws IOException {
        DataOutputBuffer written = new DataOutputBuffer();
        source.write(written);
        DataInputBuffer toRead = new DataInputBuffer();
        toRead.reset(written.getData(), written.getLength());
        target.readFields(toRead);
        if (toRead.getPosition() != written.getLength()) {
            throw new IOException("readFields left unread bytes: the next record would be corrupt");
        }
        return target;
    }
}
