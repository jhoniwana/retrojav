package javax.microedition.rms;

public interface RecordEnumeration {
    int numRecords();
    byte[] nextRecord() throws RecordStoreException, InvalidRecordIDException;
    int nextRecordId();
    boolean hasNextElement();
    byte[] previousRecord() throws RecordStoreException, InvalidRecordIDException;
    int previousRecordId();
    boolean hasPreviousElement();
    void reset();
    void rebuild();
    void keepUpdated(boolean keepUpdated);
    boolean isKeptUpdated();
    void destroy();
}
