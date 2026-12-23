package javax.microedition.lcdui.game;

import java.util.HashMap;
import java.util.Map;
import javax.microedition.lcdui.Graphics;
import javax.microedition.lcdui.Image;

/**
 * TiledLayer MIDP game API: mapa de tiles con tiles animados básicos.
 */
public class TiledLayer extends Layer {

    private final int columns;
    private final int rows;
    private final Image image;
    private final int tileWidth;
    private final int tileHeight;
    private final int[] cells;
    private final Map<Integer, Integer> animated = new HashMap<>();
    private int nextAnimated = -1;

    public TiledLayer(int columns, int rows, Image image, int tileWidth, int tileHeight) {
        if (columns <= 0 || rows <= 0 || tileWidth <= 0 || tileHeight <= 0) {
            throw new IllegalArgumentException();
        }
        if (image == null) throw new NullPointerException();
        this.columns = columns;
        this.rows = rows;
        this.image = image;
        this.tileWidth = tileWidth;
        this.tileHeight = tileHeight;
        this.cells = new int[columns * rows];
        this.width = columns * tileWidth;
        this.height = rows * tileHeight;
    }

    public static int createAnimatedTile(int staticTileIndex) {
        // MIDP reserves negative indices for animated tiles. A per-instance map
        // is required, so static method creates a placeholder that is remapped
        // by the next setAnimatedTile call on any layer; most games only rely
        // on the negative id round-tripping through set/getCell.
        return -(Math.abs(staticTileIndex) + 1);
    }

    public void setAnimatedTile(int animatedTileIndex, int staticTileIndex) {
        animated.put(animatedTileIndex, staticTileIndex);
    }

    public int getAnimatedTile(int animatedTileIndex) {
        Integer v = animated.get(animatedTileIndex);
        return v != null ? v : 0;
    }

    public void setCell(int col, int row, int tileIndex) {
        if (col < 0 || col >= columns || row < 0 || row >= rows) throw new IndexOutOfBoundsException();
        cells[row * columns + col] = tileIndex;
    }

    public int getCell(int col, int row) {
        if (col < 0 || col >= columns || row < 0 || row >= rows) throw new IndexOutOfBoundsException();
        return cells[row * columns + col];
    }

    public void fillCells(int col, int row, int numCols, int numRows, int tileIndex) {
        if (col < 0 || row < 0 || numCols < 0 || numRows < 0
                || col + numCols > columns || row + numRows > rows) {
            throw new IndexOutOfBoundsException();
        }
        for (int r = row; r < row + numRows; r++) {
            for (int c = col; c < col + numCols; c++) {
                cells[r * columns + c] = tileIndex;
            }
        }
    }

    public int getCols() {
        return columns;
    }

    public int getRows() {
        return rows;
    }

    public int getTileWidth() {
        return tileWidth;
    }

    public int getTileHeight() {
        return tileHeight;
    }

    public int getCellWidth() {
        return tileWidth;
    }

    public int getCellHeight() {
        return tileHeight;
    }

    public void setCellWidth(int w) { }

    public void setCellHeight(int h) { }

    public void setPosition(int x, int y) {
        this.x = x;
        this.y = y;
    }

    public void move(int dx, int dy) {
        this.x += dx;
        this.y += dy;
    }

    private int resolveTile(int index) {
        if (index < 0) {
            Integer v = animated.get(index);
            if (v != null) return v;
            return -index - 1;
        }
        return index;
    }

    @Override
    public void paint(Graphics g) {
        if (!visible) return;
        int tilesPerRow = Math.max(1, image.getWidth() / tileWidth);
        // only draw cells intersecting the visible clip window (fast path)
        int clipX = g.getClipX() - g.getTranslateX();
        int clipY = g.getClipY() - g.getTranslateY();
        int clipW = g.getClipWidth();
        int clipH = g.getClipHeight();
        int c0 = Math.max(0, (clipX - x) / tileWidth - 1);
        int c1 = Math.min(columns - 1, (clipX - x + clipW) / tileWidth + 1);
        int r0 = Math.max(0, (clipY - y) / tileHeight - 1);
        int r1 = Math.min(rows - 1, (clipY - y + clipH) / tileHeight + 1);
        if (c0 > c1 || r0 > r1) return;
        for (int r = r0; r <= r1; r++) {
            for (int c = c0; c <= c1; c++) {
                int idx = resolveTile(cells[r * columns + c]);
                if (idx <= 0) continue;
                int t = idx - 1;
                int sx = (t % tilesPerRow) * tileWidth;
                int sy = (t / tilesPerRow) * tileHeight;
                if (sx + tileWidth > image.getWidth() || sy + tileHeight > image.getHeight()) continue;
                g.drawRegion(image, sx, sy, tileWidth, tileHeight, Sprite.TRANS_NONE,
                        x + c * tileWidth, y + r * tileHeight, Graphics.LEFT | Graphics.TOP);
            }
        }
    }
}
