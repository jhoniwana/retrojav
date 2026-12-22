package javax.microedition.rms;

public interface RecordComparator {
    int compare(byte[] rec1, byte[] rec2);
    int EQUIVALENT = 0;
    int FOLLOWS = 1;
    int PRECEDES = -1;
}
