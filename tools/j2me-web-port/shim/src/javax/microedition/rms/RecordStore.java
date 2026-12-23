package javax.microedition.rms;

import collider.web.Canvas2D;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Base64;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * RecordStore MIDP persistido en localStorage del navegador (clave
 * "c4d.rms.<nombre>"). Formato binario idéntico al port de escritorio:
 * magic "C4DRMS01", nº registros, registros (id, len, bytes).
 */
public class RecordStore {

    private static final String MAGIC = "C4DRMS01";
    private static final Map<String, RecordStore> OPEN = new HashMap<>();
    private static final Object IO_LOCK = new Object();

    private final String name;
    private final List<Rec> records = new ArrayList<>();
    private int nextId = 1;
    private int openCount = 1;
    private boolean closed;

    private static final class Rec {
        int id;
        byte[] data;
    }

    private RecordStore(String name) {
        this.name = name;
        load();
    }

    // ---- apertura ----

    public static RecordStore openRecordStore(String recordStoreName, boolean createIfNecessary)
            throws RecordStoreException, RecordStoreNotFoundException {
        if (recordStoreName == null) throw new NullPointerException();
        synchronized (IO_LOCK) {
            RecordStore rs = OPEN.get(recordStoreName);
            if (rs != null && !rs.closed) {
                rs.openCount++;
                return rs;
            }
            String b64 = null;
            try {
                b64 = Canvas2D.rmsLoad(recordStoreName);
            } catch (Throwable ignore) {
            }
            if (b64 == null) {
                if (!createIfNecessary) throw new RecordStoreNotFoundException(recordStoreName);
                RecordStore fresh = new RecordStore(recordStoreName);
                fresh.save();
                OPEN.put(recordStoreName, fresh);
                return fresh;
            }
            RecordStore opened = new RecordStore(recordStoreName);
            if (opened.restore(b64)) {
                OPEN.put(recordStoreName, opened);
                return opened;
            }
            // datos corruptos: empezar de cero
            OPEN.put(recordStoreName, opened);
            return opened;
        }
    }

    public static RecordStore openRecordStore(String recordStoreName, boolean createIfNecessary,
                                              boolean writeable) throws RecordStoreException, RecordStoreNotFoundException {
        return openRecordStore(recordStoreName, createIfNecessary);
    }

    public static RecordStore openRecordStore(String recordStoreName, String vendorName,
                                              String suiteName) throws RecordStoreException, RecordStoreNotFoundException {
        return openRecordStore(recordStoreName, true);
    }

    // ---- operaciones ----

    public int addRecord(byte[] data, int offset, int numBytes) throws RecordStoreException {
        ensureOpen();
        if (data == null && numBytes > 0) throw new NullPointerException();
        if (numBytes < 0 || (data != null && offset + numBytes > data.length))
            throw new ArrayIndexOutOfBoundsException();
        synchronized (IO_LOCK) {
            Rec r = new Rec();
            r.id = nextId++;
            r.data = new byte[numBytes];
            if (data != null) System.arraycopy(data, offset, r.data, 0, numBytes);
            records.add(r);
            save();
            return r.id;
        }
    }

    public void setRecord(int recordId, byte[] newData, int offset, int numBytes)
            throws RecordStoreException, InvalidRecordIDException {
        ensureOpen();
        synchronized (IO_LOCK) {
            Rec r = findById(recordId);
            if (r == null) throw new InvalidRecordIDException("" + recordId);
            byte[] copy = new byte[numBytes];
            if (newData != null) System.arraycopy(newData, offset, copy, 0, numBytes);
            r.data = copy;
            save();
        }
    }

    public byte[] getRecord(int recordId) throws RecordStoreException, InvalidRecordIDException {
        ensureOpen();
        synchronized (IO_LOCK) {
            Rec r = findById(recordId);
            if (r == null) throw new InvalidRecordIDException("" + recordId);
            return r.data.clone();
        }
    }

    public int getRecord(int recordId, byte[] buffer, int offset)
            throws RecordStoreException, InvalidRecordIDException {
        ensureOpen();
        synchronized (IO_LOCK) {
            Rec r = findById(recordId);
            if (r == null) throw new InvalidRecordIDException("" + recordId);
            if (offset + r.data.length > buffer.length)
                throw new ArrayIndexOutOfBoundsException();
            System.arraycopy(r.data, 0, buffer, offset, r.data.length);
            return r.data.length;
        }
    }

    public void deleteRecord(int recordId) throws RecordStoreException, InvalidRecordIDException {
        ensureOpen();
        synchronized (IO_LOCK) {
            Rec r = findById(recordId);
            if (r == null) throw new InvalidRecordIDException("" + recordId);
            records.remove(r);
            save();
        }
    }

    public int getRecordSize(int recordId) throws RecordStoreException, InvalidRecordIDException {
        ensureOpen();
        synchronized (IO_LOCK) {
            Rec r = findById(recordId);
            if (r == null) throw new InvalidRecordIDException("" + recordId);
            return r.data.length;
        }
    }

    public int getNumRecords() throws RecordStoreException {
        ensureOpen();
        synchronized (IO_LOCK) {
            return records.size();
        }
    }

    public int getNextRecordID() throws RecordStoreException {
        ensureOpen();
        return nextId;
    }

    public int[] getRecordIDs() throws RecordStoreException {
        ensureOpen();
        synchronized (IO_LOCK) {
            int[] ids = new int[records.size()];
            for (int i = 0; i < records.size(); i++) ids[i] = records.get(i).id;
            return ids;
        }
    }

    public String getName() {
        return name;
    }

    public int getVersion() {
        return nextId;
    }

    public long getLastModified() {
        return System.currentTimeMillis();
    }

    public int getSize() {
        synchronized (IO_LOCK) {
            return serialize().length;
        }
    }

    public int getSizeAvailable() {
        return 64 * 1024;
    }

    public void closeRecordStore() throws RecordStoreException {
        synchronized (IO_LOCK) {
            openCount--;
            if (openCount <= 0) {
                closed = true;
                save();
                OPEN.remove(name);
            }
        }
    }

    public static String[] listRecordStores() {
        String joined = null;
        try {
            joined = Canvas2D.rmsList();
        } catch (Throwable ignore) {
        }
        if (joined == null || joined.isEmpty()) return null;
        List<String> names = new ArrayList<>();
        for (String n : joined.split(";")) {
            if (!n.isEmpty()) names.add(n);
        }
        return names.isEmpty() ? null : names.toArray(new String[0]);
    }

    public static void deleteRecordStore(String recordStoreName)
            throws RecordStoreException, RecordStoreNotFoundException {
        if (recordStoreName == null) throw new NullPointerException();
        synchronized (IO_LOCK) {
            if (OPEN.containsKey(recordStoreName))
                throw new RecordStoreException("almacén abierto: " + recordStoreName);
            try {
                Canvas2D.rmsDelete(recordStoreName);
            } catch (Throwable e) {
                throw new RecordStoreNotFoundException(recordStoreName);
            }
        }
    }

    public RecordEnumeration enumerateRecords(RecordFilter filter, RecordComparator comparator,
                                              boolean keepUpdated) {
        return new RecordEnumeration() {
            private final int[] ids;
            private int pos = -1;

            {
                List<Rec> copy = new ArrayList<>(records);
                if (comparator != null) {
                    copy.sort((a, b) -> comparator.compare(a.data, b.data));
                }
                List<Integer> filtered = new ArrayList<>();
                for (Rec r : copy) {
                    if (filter == null || filter.matches(r.data)) filtered.add(r.id);
                }
                ids = new int[filtered.size()];
                for (int i = 0; i < ids.length; i++) ids[i] = filtered.get(i);
            }

            public boolean hasNextElement() {
                return pos + 1 < ids.length;
            }

            public boolean hasPreviousElement() {
                return pos > 0;
            }

            public int numRecords() {
                return ids.length;
            }

            public byte[] nextRecord() throws InvalidRecordIDException {
                Rec r = findById(nextRecordId());
                return r == null ? null : r.data.clone();
            }

            public int nextRecordId() {
                if (!hasNextElement()) throw new IllegalStateException("fin");
                return ids[++pos];
            }

            public byte[] previousRecord() throws InvalidRecordIDException {
                Rec r = findById(previousRecordId());
                return r == null ? null : r.data.clone();
            }

            public int previousRecordId() {
                if (!hasPreviousElement()) throw new IllegalStateException("inicio");
                return ids[--pos];
            }

            public void reset() {
                pos = -1;
            }

            public void rebuild() {
            }

            public void keepUpdated(boolean b) {
            }

            public boolean isKeptUpdated() {
                return false;
            }

            public void destroy() {
            }
        };
    }

    public void addRecordListener(RecordListener l) {
    }

    public void removeRecordListener(RecordListener l) {
    }

    // ---- persistencia (localStorage vía base64) ----

    private Rec findById(int id) {
        for (Rec r : records) if (r.id == id) return r;
        return null;
    }

    private void ensureOpen() throws RecordStoreException {
        if (closed) throw new RecordStoreException("almacén cerrado");
    }

    private void load() {
        String b64 = null;
        try {
            b64 = Canvas2D.rmsLoad(name);
        } catch (Throwable ignore) {
        }
        if (b64 != null) restore(b64);
    }

    private boolean restore(String b64) {
        try {
            byte[] blob = Base64.getDecoder().decode(b64);
            DataInputStream in = new DataInputStream(new ByteArrayInputStream(blob));
            String magic = in.readUTF();
            if (!MAGIC.equals(magic)) return false;
            int n = in.readInt();
            for (int i = 0; i < n; i++) {
                Rec r = new Rec();
                r.id = in.readInt();
                int len = in.readInt();
                r.data = new byte[len];
                in.readFully(r.data);
                records.add(r);
                if (r.id >= nextId) nextId = r.id + 1;
            }
            return true;
        } catch (Exception e) {
            return false;
        }
    }

    private byte[] serialize() {
        try {
            ByteArrayOutputStream bos = new ByteArrayOutputStream();
            DataOutputStream out = new DataOutputStream(bos);
            out.writeUTF(MAGIC);
            out.writeInt(records.size());
            for (Rec r : records) {
                out.writeInt(r.id);
                out.writeInt(r.data.length);
                out.write(r.data);
            }
            out.flush();
            return bos.toByteArray();
        } catch (IOException e) {
            return new byte[0];
        }
    }

    private void save() {
        try {
            String b64 = Base64.getEncoder().encodeToString(serialize());
            Canvas2D.rmsSave(name, b64);
        } catch (Throwable e) {
            Canvas2D.error("RMS guardando " + name + ": " + e);
        }
    }
}
