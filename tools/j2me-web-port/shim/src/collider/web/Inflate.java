package collider.web;

import java.io.IOException;

/**
 * Inflate (DEFLATE, RFC 1951) en Java puro, siguiendo el diseño de
 * "puff" de Mark Adler. Sin dependencias (el Inflater del classlib de
 * TeaVM resultó defectuoso). Uso single-thread.
 */
final class Inflate {

    private Inflate() {
    }

    private static final int MAXBITS = 15;

    private static final short[] LBASE = {
            3, 4, 5, 6, 7, 8, 9, 10, 11, 13, 15, 17, 19, 23, 27, 31,
            35, 43, 51, 59, 67, 83, 99, 115, 131, 163, 195, 227, 258, 0, 0};
    private static final short[] LEXT = {
            0, 0, 0, 0, 0, 0, 0, 0, 1, 1, 1, 1, 2, 2, 2, 2,
            3, 3, 3, 3, 4, 4, 4, 4, 5, 5, 5, 5, 0, 0, 0};
    private static final int[] DBASE = {
            1, 2, 3, 4, 5, 7, 9, 13, 17, 25, 33, 49, 65, 97, 129, 193,
            257, 385, 513, 769, 1025, 1537, 2049, 3073, 4097, 6145, 8193, 12289,
            16385, 24577, 0, 0};
    private static final short[] DEXT = {
            0, 0, 0, 0, 1, 1, 2, 2, 3, 3, 4, 4, 5, 5, 6, 6,
            7, 7, 8, 8, 9, 9, 10, 10, 11, 11, 12, 12, 13, 13, 0, 0};
    private static final int[] LCORDER = {
            16, 17, 18, 0, 8, 7, 9, 6, 10, 5, 11, 4, 12, 3, 13, 2, 14, 1, 15};

    // ---- estado de lectura ----
    private byte[] in;
    private int inLen;
    private int inPtr;
    private int bitBuf;
    private int bitCnt;

    // ---- tablas Huffman ----
    private final short[] litCount = new short[MAXBITS + 1];
    private final short[] litSymbol = new short[288];
    private final short[] distCount = new short[MAXBITS + 1];
    private final short[] distSymbol = new short[30];
    private final short[] clenCount = new short[MAXBITS + 1];
    private final short[] clenSymbol = new short[19];
    private final short[] lengths = new short[288 + 32];

    private int outPtr;

    /** Infla in[inPos..] en out (preasignado); devuelve los bytes escritos. */
    static int inflate(byte[] input, int inPos, byte[] out) throws IOException {
        Inflate inf = new Inflate();
        inf.in = input;
        inf.inLen = input.length;
        inf.inPtr = inPos;
        inf.outPtr = 0;
        return inf.run(out);
    }

    private int run(byte[] out) throws IOException {
        int last;
        do {
            int type = bits(3);
            last = type & 1;
            type >>>= 1;
            if (type == 0) {
                stored(out);
            } else if (type == 1) {
                fixedTables();
                codes(out);
            } else if (type == 2) {
                dynamicTables();
                codes(out);
            } else {
                throw new IOException("inflate: tipo de bloque invalido");
            }
        } while (last == 0);
        return outPtr;
    }

    private int bits(int need) throws IOException {
        int val = bitBuf;
        while (bitCnt < need) {
            if (inPtr >= inLen) throw new IOException("inflate: entrada agotada");
            val |= (in[inPtr++] & 0xFF) << bitCnt;
            bitCnt += 8;
        }
        bitBuf = val >>> need;
        bitCnt -= need;
        return val & ((1 << need) - 1);
    }

    private void stored(byte[] out) throws IOException {
        bitBuf = 0;
        bitCnt = 0;
        if (inPtr + 4 > inLen) throw new IOException("inflate: stored truncado");
        int len = (in[inPtr] & 0xFF) | ((in[inPtr + 1] & 0xFF) << 8);
        int nlen = (in[inPtr + 2] & 0xFF) | ((in[inPtr + 3] & 0xFF) << 8);
        if ((len ^ 0xFFFF) != nlen) throw new IOException("inflate: stored NLEN");
        inPtr += 4;
        if (inPtr + len > inLen || outPtr + len > out.length)
            throw new IOException("inflate: stored fuera de rango");
        System.arraycopy(in, inPtr, out, outPtr, len);
        inPtr += len;
        outPtr += len;
    }

    private int decode(short[] count, short[] symbol) throws IOException {
        int code = 0;
        int first = 0;
        int index = 0;
        for (int len = 1; len <= MAXBITS; len++) {
            code |= bits(1);
            int c = count[len];
            if (code - first < c) return symbol[index + (code - first)];
            index += c;
            first += c;
            first <<= 1;
            code <<= 1;
        }
        throw new IOException("inflate: codigo invalido");
    }

    /** Construye tabla de decodificacion a partir de lens[start..start+n). */
    private void buildRange(short[] lens, int start, int n, short[] count, short[] symbol)
            throws IOException {
        for (int i = 0; i <= MAXBITS; i++) count[i] = 0;
        for (int i = 0; i < n; i++) count[lens[start + i] & 0xFFFF]++;
        if (count[0] == n) return;
        int left = 1;
        for (int len = 1; len <= MAXBITS; len++) {
            left <<= 1;
            left -= count[len];
            if (left < 0) throw new IOException("inflate: huffman sobreasignado");
        }
        short[] offs = new short[MAXBITS + 1];
        int sum = 0;
        offs[1] = 0;
        for (int len = 1; len < MAXBITS; len++) offs[len + 1] = (short) (sum += count[len]);
        for (int i = 0; i < n; i++) {
            int l = lens[start + i] & 0xFFFF;
            if (l != 0) symbol[offs[l]++] = (short) i;
        }
    }

    private void fixedTables() throws IOException {
        short[] ll = new short[288];
        int i = 0;
        for (; i < 144; i++) ll[i] = 8;
        for (; i < 256; i++) ll[i] = 9;
        for (; i < 280; i++) ll[i] = 7;
        for (; i < 288; i++) ll[i] = 8;
        buildRange(ll, 0, 288, litCount, litSymbol);
        short[] dl = new short[30];
        for (i = 0; i < 30; i++) dl[i] = 5;
        buildRange(dl, 0, 30, distCount, distSymbol);
    }

    private void dynamicTables() throws IOException {
        int nlen = bits(5) + 257;
        int ndist = bits(5) + 1;
        int ncode = bits(4) + 4;
        if (nlen > 286 || ndist > 30) throw new IOException("inflate: demasiados simbolos");
        for (int i = 0; i < ncode; i++) lengths[LCORDER[i]] = (short) bits(3);
        for (int i = ncode; i < 19; i++) lengths[LCORDER[i]] = 0;
        buildRange(lengths, 0, 19, clenCount, clenSymbol);
        int i = 0;
        while (i < nlen + ndist) {
            int sym = decode(clenCount, clenSymbol);
            if (sym < 16) {
                lengths[i++] = (short) sym;
            } else {
                int len = 0;
                if (sym == 16) {
                    if (i == 0) throw new IOException("inflate: repeticion sin previo");
                    len = lengths[i - 1] & 0xFFFF;
                    sym = 3 + bits(2);
                } else if (sym == 17) {
                    sym = 3 + bits(3);
                } else {
                    sym = 11 + bits(7);
                }
                if (i + sym > nlen + ndist) throw new IOException("inflate: repeticion larga");
                while (sym-- > 0) lengths[i++] = (short) len;
            }
        }
        if (lengths[256] == 0) throw new IOException("inflate: sin codigo EOB");
        buildRange(lengths, 0, nlen, litCount, litSymbol);
        buildRange(lengths, nlen, ndist, distCount, distSymbol);
    }

    private void codes(byte[] out) throws IOException {
        int sym;
        while ((sym = decode(litCount, litSymbol)) != 256) {
            if (sym < 256) {
                if (outPtr >= out.length) throw new IOException("inflate: salida agotada");
                out[outPtr++] = (byte) sym;
            } else {
                sym -= 257;
                if (sym >= 29) throw new IOException("inflate: longitud invalida");
                int len = LBASE[sym] + bits(LEXT[sym]);
                int dsym = decode(distCount, distSymbol);
                if (dsym >= 30) throw new IOException("inflate: distancia invalida");
                int dist = DBASE[dsym] + bits(DEXT[dsym]);
                if (dist > outPtr) throw new IOException("inflate: distancia atras");
                if (outPtr + len > out.length) throw new IOException("inflate: salida agotada");
                while (len-- > 0) {
                    out[outPtr] = out[outPtr - dist];
                    outPtr++;
                }
            }
        }
    }
}
