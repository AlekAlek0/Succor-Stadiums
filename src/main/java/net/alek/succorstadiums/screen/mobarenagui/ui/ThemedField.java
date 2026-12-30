package net.alek.succorstadiums.screen.mobarenagui.ui;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.ChatFormatting;

import org.jspecify.annotations.NonNull;

import net.alek.succorstadiums.config.Theme;

/**
 * A text box drawn in the arena GUI's theme instead of vanilla's black box.
 * <p>
 * Vanilla's EditBox can draw without its border ({@code setBordered(false)}); it then only draws
 * the text. So the EditBox itself sits inside the "outer" box we paint, inset by a few pixels,
 * and we draw that outer box (fill, outline, optional item icon) right before the text.
 */
public class ThemedField extends EditBox {

    /** Name used to find this field again after the screen rebuilds its widgets (keeps focus). */
    public final String key;

    /** The painted box around the text, as the player sees it (the EditBox itself is smaller). */
    private final int outerX, outerY, outerW, outerH;
    /** True draws a red border (see setError). */
    private boolean error = false;
    /** Item drawn at the left of the box, or EMPTY for none (see setIcon). */
    private ItemStack icon = ItemStack.EMPTY;
    /** Gray text at the right end of the box, or "" for none (see suffix). */
    private String suffix = "";

    /**
     * @param x, y, w, h the outer box, as the player sees it
     * @param iconSpace  extra room on the left for an item icon (0 for none)
     */
    public ThemedField(Font font, String key, int x, int y, int w, int h, String hint, int iconSpace) {
        /* The real EditBox sits inside the painted box: 4 px in from the left (plus the icon's room),
           centered up and down, and 8 px narrower so the text never touches the border.
           It's 9 px tall because that's one line of Minecraft's font. */
        super(font, x + 4 + iconSpace, y + (h - 8) / 2, Math.max(4, w - 8 - iconSpace), 9, Component.literal(hint));
        this.key = key;
        // Remember the painted box, since the EditBox's own x / y / width are the smaller inner area
        this.outerX = x;
        this.outerY = y;
        this.outerW = w;
        this.outerH = h;
        setBordered(false); // vanilla draws only the text; our box is drawn in extractWidgetRenderState
        setMaxLength(64);
        setHint(Component.literal(hint).withStyle(ChatFormatting.DARK_GRAY));
        setTextColor(ArenaUi.theme().text.getRGB());
    }

    /** A field with no room for an item icon. */
    public ThemedField(Font font, String key, int x, int y, int w, int h, String hint) {
        this(font, key, x, y, w, h, hint, 0);
    }

    // The painted box's position and size (used to place the suggestion list under it)
    public int outerX() { return outerX; }
    public int outerY() { return outerY; }
    public int outerW() { return outerW; }
    public int outerH() { return outerH; }

    /** Red border, for a value that isn't valid. */
    public void setError(boolean error) { this.error = error; }

    /** Item drawn at the left of the box (needs iconSpace in the constructor). */
    public void setIcon(ItemStack icon) { this.icon = icon; }

    /** Gray text at the right end of the box, e.g. "sec". The typing area shrinks to make room for it. */
    public ThemedField suffix(String suffix) {
        this.suffix = suffix;
        // The suffix's width plus a 6 px gap is taken off the typing area, so text stops before it
        int room = suffix.isEmpty() ? 0 : Minecraft.getInstance().font.width(suffix) + 6;
        setWidth(Math.max(4, getWidth() - room));
        return this;
    }

    /** The whole painted box is clickable, not only the text area inside it. */
    @Override
    public boolean isMouseOver(double mx, double my) {
        return isVisible() && mx >= outerX && mx < outerX + outerW && my >= outerY && my < outerY + outerH;
    }

    /**
     * Draws the field every frame: our box (border color shows error, focus or hover), the icon and
     * suffix, then vanilla's text and cursor on top through super.
     */
    @Override
    public void extractWidgetRenderState(@NonNull GuiGraphicsExtractor graphics) {
        Theme t = ArenaUi.theme();
        // Border color, first match wins: red for an error, accent while typing in it, lighter when hovered
        int border = error ? t.danger.getRGB()
                : isFocused() ? t.accent.getRGB()
                : isMouseOver(graphics.mouseX(), graphics.mouseY()) ? t.subtext.getRGB()
                : t.border.getRGB();
        ArenaUi.box(graphics, outerX, outerY, outerW, outerH, ArenaUi.field(t), border);
        // Items are drawn 16 × 16, so (outerH - 16) / 2 centers the icon up and down
        if (!icon.isEmpty()) graphics.item(icon, outerX + 1, outerY + (outerH - 16) / 2);
        // The suffix is right-aligned: start at the right edge minus 4 px padding minus its width
        if (!suffix.isEmpty()) {
            Font font = Minecraft.getInstance().font;
            graphics.text(font, suffix, outerX + outerW - 4 - font.width(suffix), outerY + (outerH - 8) / 2, t.subtext.getRGB(), false);
        }
        // Last, so vanilla's text, cursor and selection draw on top of our box
        super.extractWidgetRenderState(graphics);
    }
}
