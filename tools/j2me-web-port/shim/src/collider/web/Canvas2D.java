package collider.web;

import org.teavm.jso.JSBody;

/**
 * Puente de dibujo: superficies canvas 2D gestionadas por el glue JS (C4DJ).
 * Todas las operaciones son "stateless": reciben clip absoluto y color, de
 * modo que no hay estado compartido Java-JS que se pueda desincronizar.
 */
public final class Canvas2D {

    private Canvas2D() {
    }

    // ---- superficies ----

    @JSBody(params = {"w", "h"}, script = "return C4DJ.createSurface(w|0, h|0);")
    public static native int createSurface(int w, int h);

    @JSBody(params = "id", script = "C4DJ.freeSurface(id|0);")
    public static native void freeSurface(int id);

    @JSBody(params = "id", script = "C4DJ.disposeSurface(id|0);")
    public static native void disposeSurface(int id);

    /** Referencia JS fuerte al canvas (se guarda en un campo Java para que el GC lo conserve). */
    @JSBody(params = {"id"}, script = "return C4DJ.getSurface(id|0);")
    public static native org.teavm.jso.JSObject surfaceHandle(int id);

    /** Superficie nueva inicializada con pixels ARGB (imágenes inmutables). */
    @JSBody(params = {"w", "h", "argb"}, script = "return C4DJ.surfaceFromPixels(w|0, h|0, argb);")
    public static native int surfaceFromPixels(int w, int h, int[] argb);

    @JSBody(params = "id", script = "C4DJ.markScreen(id|0);")
    public static native void markScreen(int id);

    // ---- primitivas ----
    // (cx,cy,cw,ch) = clip absoluto del canvas; rgb = 0xRRGGBB; x,y ya trasladados.

    @JSBody(params = {"id", "cx", "cy", "cw", "ch", "rgb", "x", "y", "w", "h"},
            script = "C4DJ.fillRect(id|0,cx|0,cy|0,cw|0,ch|0,rgb|0,x|0,y|0,w|0,h|0);")
    public static native void fillRect(int id, int cx, int cy, int cw, int ch, int rgb,
                                int x, int y, int w, int h);

    @JSBody(params = {"id", "cx", "cy", "cw", "ch", "rgb", "dotted", "x", "y", "w", "h"},
            script = "C4DJ.drawRect(id|0,cx|0,cy|0,cw|0,ch|0,rgb|0,!!dotted,x|0,y|0,w|0,h|0);")
    public static native void drawRect(int id, int cx, int cy, int cw, int ch, int rgb, boolean dotted,
                                int x, int y, int w, int h);

    @JSBody(params = {"id", "cx", "cy", "cw", "ch", "rgb", "dotted", "x1", "y1", "x2", "y2"},
            script = "C4DJ.drawLine(id|0,cx|0,cy|0,cw|0,ch|0,rgb|0,!!dotted,x1|0,y1|0,x2|0,y2|0);")
    public static native void drawLine(int id, int cx, int cy, int cw, int ch, int rgb, boolean dotted,
                                int x1, int y1, int x2, int y2);

    @JSBody(params = {"id", "cx", "cy", "cw", "ch", "rgb", "dotted",
                      "x", "y", "w", "h", "aw", "ah"},
            script = "C4DJ.drawRoundRect(id|0,cx|0,cy|0,cw|0,ch|0,rgb|0,!!dotted,"
                    + "x|0,y|0,w|0,h|0,aw|0,ah|0);")
    public static native void drawRoundRect(int id, int cx, int cy, int cw, int ch, int rgb, boolean dotted,
                                     int x, int y, int w, int h, int aw, int ah);

    @JSBody(params = {"id", "cx", "cy", "cw", "ch", "rgb",
                      "x", "y", "w", "h", "aw", "ah"},
            script = "C4DJ.fillRoundRect(id|0,cx|0,cy|0,cw|0,ch|0,rgb|0,x|0,y|0,w|0,h|0,aw|0,ah|0);")
    public static native void fillRoundRect(int id, int cx, int cy, int cw, int ch, int rgb,
                                     int x, int y, int w, int h, int aw, int ah);

    @JSBody(params = {"id", "cx", "cy", "cw", "ch", "rgb", "dotted",
                      "x", "y", "w", "h", "a0", "a1"},
            script = "C4DJ.drawArc(id|0,cx|0,cy|0,cw|0,ch|0,rgb|0,!!dotted,"
                    + "x|0,y|0,w|0,h|0,a0|0,a1|0);")
    public static native void drawArc(int id, int cx, int cy, int cw, int ch, int rgb, boolean dotted,
                               int x, int y, int w, int h, int a0, int a1);

    @JSBody(params = {"id", "cx", "cy", "cw", "ch", "rgb", "x", "y", "w", "h", "a0", "a1"},
            script = "C4DJ.fillArc(id|0,cx|0,cy|0,cw|0,ch|0,rgb|0,x|0,y|0,w|0,h|0,a0|0,a1|0);")
    public static native void fillArc(int id, int cx, int cy, int cw, int ch, int rgb,
                               int x, int y, int w, int h, int a0, int a1);

    @JSBody(params = {"id", "cx", "cy", "cw", "ch", "rgb", "x1", "y1", "x2", "y2", "x3", "y3"},
            script = "C4DJ.fillTriangle(id|0,cx|0,cy|0,cw|0,ch|0,rgb|0,"
                    + "x1|0,y1|0,x2|0,y2|0,x3|0,y3|0);")
    public static native void fillTriangle(int id, int cx, int cy, int cw, int ch, int rgb,
                                    int x1, int y1, int x2, int y2, int x3, int y3);

    /** baseline: 0=baseline, 1=top, 2=bottom, 3=middle */
    @JSBody(params = {"id", "cx", "cy", "cw", "ch", "rgb", "fontCss", "s", "x", "y", "baseline"},
            script = "C4DJ.drawString(id|0,cx|0,cy|0,cw|0,ch|0,rgb|0,fontCss,s,x|0,y|0,baseline|0);")
    public static native void drawString(int id, int cx, int cy, int cw, int ch, int rgb, String fontCss,
                                  String s, int x, int y, int baseline);

    @JSBody(params = {"id", "cx", "cy", "cw", "ch", "srcId", "dx", "dy"},
            script = "C4DJ.drawImage(id|0,cx|0,cy|0,cw|0,ch|0,srcId|0,dx|0,dy|0);")
    public static native void drawImage(int id, int cx, int cy, int cw, int ch, int srcId, int dx, int dy);

    /** drawRegion directo (sin crear un Image temporal por sprite). */
    @JSBody(params = {"id", "cx", "cy", "cw", "ch", "srcId", "sx", "sy", "sw", "sh",
                      "transform", "dx", "dy"},
            script = "C4DJ.drawRegion(id|0,cx|0,cy|0,cw|0,ch|0,srcId|0,sx|0,sy|0,sw|0,sh|0,transform|0,dx|0,dy|0);")
    public static native void drawRegion(int id, int cx, int cy, int cw, int ch, int srcId,
                                         int sx, int sy, int sw, int sh, int transform, int dx, int dy);

    @JSBody(params = {"id", "cx", "cy", "cw", "ch", "argb", "offset", "scanlength",
                      "x", "y", "w", "h", "processAlpha"},
            script = "C4DJ.drawRGB(id|0,cx|0,cy|0,cw|0,ch|0,argb,offset|0,scanlength|0,"
                    + "x|0,y|0,w|0,h|0,!!processAlpha);")
    public static native void drawRGB(int id, int cx, int cy, int cw, int ch, int[] argb, int offset,
                               int scanlength, int x, int y, int w, int h, boolean processAlpha);

    /** copyArea ignora la traslación (semántica MIDP). */
    @JSBody(params = {"id", "sx", "sy", "w", "h", "dx", "dy"},
            script = "C4DJ.copyArea(id|0,sx|0,sy|0,w|0,h|0,dx|0,dy|0);")
    public static native void copyArea(int id, int sx, int sy, int w, int h, int dx, int dy);

    // ---- métricas ----

    @JSBody(params = {"css", "s"}, script = "return C4DJ.measureText(css, s);")
    public static native double measureText(String css, String s);

    @JSBody(params = "css", script = "return C4DJ.fontAscent(css);")
    public static native double fontAscent(String css);

    @JSBody(params = "css", script = "return C4DJ.fontDescent(css);")
    public static native double fontDescent(String css);

    // ---- audio WAV ----

    @JSBody(params = {"name", "b64"}, script = "C4DJ.wavLoad(name, b64);")
    public static native void wavLoad(String name, String b64);

    @JSBody(params = {"name", "loopCount"},
            script = "C4DJ.wavPlay(name, loopCount|0);")
    public static native void wavPlay(String name, int loopCount);

    @JSBody(params = "name", script = "C4DJ.wavStop(name);")
    public static native void wavStop(String name);

    // ---- RMS ----

    @JSBody(params = "name", script = "return C4DJ.rmsLoad(name);")
    public static native String rmsLoad(String name);

    @JSBody(params = {"name", "b64"}, script = "C4DJ.rmsSave(name, b64);")
    public static native void rmsSave(String name, String b64);

    @JSBody(params = "name", script = "C4DJ.rmsDelete(name);")
    public static native void rmsDelete(String name);

    @JSBody(params = {}, script = "return C4DJ.rmsList();")
    public static native String rmsList();

    // ---- varios ----

    @JSBody(params = "s", script = "console.log('[port] ' + s);")
    public static native void log(String s);

    @JSBody(params = "s", script = "console.error('[port-error] ' + s);")
    public static native void error(String s);

    @JSBody(params = {}, script = "C4DJ.gameExit();")
    public static native void gameExit();
}
