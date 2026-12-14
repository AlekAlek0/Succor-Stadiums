package net.alek.succorstadiums.screen.mobarenagui.ui;

import net.minecraft.client.gui.GuiGraphicsExtractor;

/**
 * Small pixel-art icons for the arena GUI, drawn with plain fills instead of a texture.
 * Each row of the pattern is one pixel row: '#' is drawn, anything else is left empty.
 * That keeps them crisp at every GUI scale and lets them take any theme color.
 * <p>
 * Each constant below is one icon; the strings in brackets are passed to the constructor.
 * To add an icon, add a constant with its pixel pattern.
 */
public enum Icon {

    PLUS(
            "..#..",
            "..#..",
            "#####",
            "..#..",
            "..#.."),

    PLAY(
            "#....",
            "###..",
            "#####",
            "###..",
            "#...."),

    STOP(
            "#####",
            "#####",
            "#####",
            "#####",
            "#####"),

    EYE(
            "..###..",
            ".#...#.",
            "#..#..#",
            "#.###.#",
            "#..#..#",
            ".#...#.",
            "..###.."),

    PENCIL(
            ".....#.",
            "....###",
            "...###.",
            "..###..",
            ".###...",
            "##.....",
            "##....."),

    TRASH(
            "..###..",
            "#######",
            ".#####.",
            ".#.#.#.",
            ".#.#.#.",
            ".#.#.#.",
            ".#####."),

    COPY(
            "####...",
            "#..#...",
            "#.#####",
            "#.#...#",
            "###...#",
            "..#...#",
            "..#####"),

    SEARCH(
            ".###...",
            "#...#..",
            "#...#..",
            "#...#..",
            ".###...",
            "....##.",
            ".....##"),

    CHEVRON_DOWN(
            "#...#",
            ".#.#.",
            "..#.."),

    CHEVRON_RIGHT(
            "#..",
            ".#.",
            "..#",
            ".#.",
            "#.."),

    CHEVRON_LEFT(
            "..#",
            ".#.",
            "#..",
            ".#.",
            "..#"),

    MINUS(
            "#####"),

    GIFT(
            ".#.#.",
            "..#..",
            "#####",
            "#.#.#",
            "#.#.#",
            "#####"),

    BOX(
            "#######",
            "#.....#",
            "#.....#",
            "#.....#",
            "#.....#",
            "#.....#",
            "#######"),

    BOX_CHECKED(
            "#######",
            "#.....#",
            "#....##",
            "##..#.#",
            "#.##..#",
            "#..#..#",
            "#######"),

    GRIP(
            "#.#",
            "...",
            "#.#",
            "...",
            "#.#",
            "...",
            "#.#"),

    CHECK(
            "......#",
            ".....##",
            "#...##.",
            "##.##..",
            ".###...",
            "..#...."),

    CROSS(
            "#...#",
            ".#.#.",
            "..#..",
            ".#.#.",
            "#...#"),

    ARROW_UP(
            "..#..",
            ".###.",
            "#.#.#",
            "..#..",
            "..#..",
            "..#.."),

    ARROW_DOWN(
            "..#..",
            "..#..",
            "..#..",
            "#.#.#",
            ".###.",
            "..#.."),

    /** Clipboard, for Paste. */
    PASTE(
            ".###.",
            "##.##",
            "#...#",
            "#.#.#",
            "#...#",
            "#.#.#",
            "#####"),

    /** Scissors, for Cut. */
    CUT(
            "#...#",
            ".#.#.",
            "..#..",
            ".#.#.",
            "##.##",
            "##.##");

    /** The pixel pattern, one string per row. */
    private final String[] rows;
    /** Size in GUI pixels: the longest row, and the number of rows. */
    public final int width;
    public final int height;

    /** Runs once per icon when the enum loads. "String..." takes any number of rows. */
    Icon(String... rows) {
        this.rows = rows;
        this.height = rows.length;
        // Width is the longest row, in case a pattern has rows of different lengths
        int w = 0;
        for (String r : rows) w = Math.max(w, r.length());
        this.width = w;
    }

    /** Draws the icon with its top-left corner at (x, y). */
    public void draw(GuiGraphicsExtractor g, int x, int y, int color) {
        for (int row = 0; row < rows.length; row++) {
            String line = rows[row];
            int runStart = -1; // column where the current run of '#' began; -1 = not in a run
            /* Merge neighbouring pixels into one fill per run, so a full row is one draw call.
               The loop goes one past the end (<=) and counts that as "off", so a run that
               reaches the last column still gets drawn. */
            for (int col = 0; col <= line.length(); col++) {
                boolean on = col < line.length() && line.charAt(col) == '#';
                if (on && runStart < 0) runStart = col; // a run starts
                // A run ends: fill from its start up to (not including) this column, 1 px tall
                if (!on && runStart >= 0) {
                    g.fill(x + runStart, y + row, x + col, y + row + 1, color);
                    runStart = -1;
                }
            }
        }
    }

    /** Draws the icon centered inside the given box. */
    public void drawCentered(GuiGraphicsExtractor g, int boxX, int boxY, int boxW, int boxH, int color) {
        draw(g, boxX + (boxW - width) / 2, boxY + (boxH - height) / 2, color);
    }
}
