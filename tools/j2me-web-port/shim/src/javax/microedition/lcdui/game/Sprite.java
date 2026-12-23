package javax.microedition.lcdui.game;

import javax.microedition.lcdui.Graphics;
import javax.microedition.lcdui.Image;

/**
 * Sprite MIDP game API: frames, transformaciones, referencia y colisiones
 * (colisión por caja; suficiente para la mayoría de juegos).
 */
public class Sprite extends Layer {

    public static final int TRANS_NONE = 0;
    public static final int TRANS_ROT90 = 5;
    public static final int TRANS_ROT180 = 3;
    public static final int TRANS_ROT270 = 6;
    public static final int TRANS_MIRROR = 2;
    public static final int TRANS_MIRROR_ROT90 = 7;
    public static final int TRANS_MIRROR_ROT180 = 1;
    public static final int TRANS_MIRROR_ROT270 = 4;

    private Image image;
    private int frameWidth;
    private int frameHeight;
    private int rawFrames;
    private int[] frames;      // sequence -> raw frame index
    private int framePos;
    private int transform = TRANS_NONE;
    private int refX, refY;
    private boolean hasRef;

    public Sprite(Image image) {
        this(image, image != null ? image.getWidth() : 1, image != null ? image.getHeight() : 1);
    }

    public Sprite(Image image, int frameWidth, int frameHeight) {
        if (image == null) throw new NullPointerException();
        if (frameWidth <= 0 || frameHeight <= 0) throw new IllegalArgumentException();
        this.image = image;
        this.frameWidth = frameWidth;
        this.frameHeight = frameHeight;
        this.rawFrames = Math.max(1, (image.getWidth() / frameWidth) * (image.getHeight() / frameHeight));
        this.frames = new int[rawFrames];
        for (int i = 0; i < rawFrames; i++) frames[i] = i;
        this.width = frameWidth;
        this.height = frameHeight;
        this.refX = 0;
        this.refY = 0;
    }

    public Sprite(Sprite s) {
        this.image = s.image;
        this.frameWidth = s.frameWidth;
        this.frameHeight = s.frameHeight;
        this.rawFrames = s.rawFrames;
        this.frames = s.frames.clone();
        this.framePos = s.framePos;
        this.transform = s.transform;
        this.refX = s.refX;
        this.refY = s.refY;
        this.hasRef = s.hasRef;
        this.x = s.x;
        this.y = s.y;
        this.visible = s.visible;
        updateSize();
    }

    public void setFrame(int sequenceIndex) {
        if (sequenceIndex < 0 || sequenceIndex >= frames.length) throw new IndexOutOfBoundsException();
        framePos = sequenceIndex;
    }

    public int getFrame() {
        return framePos;
    }

    public int getRawFrameCount() {
        return rawFrames;
    }

    public int getFrameSequenceLength() {
        return frames.length;
    }

    public void setFrameSequence(int[] sequence) {
        if (sequence == null) {
            frames = new int[rawFrames];
            for (int i = 0; i < rawFrames; i++) frames[i] = i;
            framePos = 0;
            return;
        }
        if (sequence.length == 0) throw new IllegalArgumentException();
        for (int v : sequence) {
            if (v < 0 || v >= rawFrames) throw new ArrayIndexOutOfBoundsException();
        }
        frames = sequence.clone();
        framePos = 0;
    }

    public void nextFrame() {
        framePos = (framePos + 1) % frames.length;
    }

    public void prevFrame() {
        framePos = (framePos - 1 + frames.length) % frames.length;
    }

    public void setTransform(int transform) {
        if (transform != TRANS_NONE && transform != TRANS_ROT90 && transform != TRANS_ROT180
                && transform != TRANS_ROT270 && transform != TRANS_MIRROR
                && transform != TRANS_MIRROR_ROT90 && transform != TRANS_MIRROR_ROT180
                && transform != TRANS_MIRROR_ROT270) {
            throw new IllegalArgumentException();
        }
        this.transform = transform;
        updateSize();
    }

    public int getTransform() {
        return transform;
    }

    public void defineReferencePixel(int x, int y) {
        refX = x;
        refY = y;
        hasRef = true;
    }

    public void setRefPixelPosition(int x, int y) {
        this.x = x - refX;
        this.y = y - refY;
    }

    public int getRefPixelX() {
        return x + refX;
    }

    public int getRefPixelY() {
        return y + refY;
    }

    public void setPosition(int x, int y) {
        this.x = x;
        this.y = y;
    }

    private void updateSize() {
        boolean rot = (transform == TRANS_ROT90 || transform == TRANS_ROT270
                || transform == TRANS_MIRROR_ROT90 || transform == TRANS_MIRROR_ROT270);
        this.width = rot ? frameHeight : frameWidth;
        this.height = rot ? frameWidth : frameHeight;
    }

    @Override
    public void paint(Graphics g) {
        if (!visible || image == null) return;
        int raw = frames[framePos];
        int cols = Math.max(1, image.getWidth() / frameWidth);
        int fx = (raw % cols) * frameWidth;
        int fy = (raw / cols) * frameHeight;
        g.drawRegion(image, fx, fy, frameWidth, frameHeight, transform, x, y,
                Graphics.LEFT | Graphics.TOP);
    }

    public boolean collidesWith(Sprite s, boolean pixelLevel) {
        if (s == null) return false;
        return x < s.x + s.width && x + width > s.x && y < s.y + s.height && y + height > s.y;
    }

    public boolean collidesWith(TiledLayer t, boolean pixelLevel) {
        if (t == null) return false;
        return x < t.x + t.width && x + width > t.x && y < t.y + t.height && y + height > t.y;
    }

    public boolean collidesWith(Image img, int px, int py, boolean pixelLevel) {
        if (img == null) return false;
        return x < px + img.getWidth() && x + width > px && y < py + img.getHeight() && y + height > py;
    }
}
