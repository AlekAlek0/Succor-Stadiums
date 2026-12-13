package net.alek.succorstadiums.screen.mobarenagui.ui;

import net.alek.succorstadiums.config.Theme;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

/**
 * A text box drawn in the arena GUI's theme instead of vanilla's black box.
 *
 * Vanilla's EditBox can draw without its border ({@code setBordered(false)}); it then only draws
 * the text. So the EditBox itself sits inside the "outer" box we paint, inset by a few pixels,
 * and we draw that outer box (fill, outline, optional item icon) right before the text.
 */
public class ThemedField extends EditBox {

    /** Name used to find this field again after the screen rebuilds its widgets (keeps focus). */
    public final String key;

    private final int outerX, outerY, outerW, outerH;
    private boolean error = false;
    private ItemStack icon = ItemStack.EMPTY;
    private String suffix = "";

    /**
     * @param x, y, w, h the outer box, as the player sees it
     * @param iconSpace  extra room on the left for an item icon (0 for none)
     */
    public ThemedField(Font font, String key, int x, int y, int w, int h, String hint, int iconSpace) {
        super(font, x + 4 + iconSpace, y + (h - 8) / 2, Math.max(4, w - 8 - iconSpace), 9, Component.literal(hint));
        this.key = key;
        this.outerX = x;
        this.outerY = y;
        this.outerW = w;
        this.outerH = h;
        setBordered(false);
        setMaxLength(64);
        setHint(Component.literal(hint).withStyle(ChatFormatting.DARK_GRAY));
        setTextColor(ArenaUi.theme().text.getRGB());
    }

    public ThemedField(Font font, String key, int x, int y, int w, int h, String hint) {
        this(font, key, x, y, w, h, hint, 0);
    }

    public int outerX() { return outerX; }
    public int outerY() { return outerY; }
    public int outerW() { return outerW; }
    public int outerH() { return outerH; }

    /** Red border, for a value that isn't valid. */
    public void setError(boolean error) { this.error = error; }

    /** Item drawn at the left of the box (needs iconSpace in the constructor). */
    public void setIcon(ItemStack icon) { this.icon = icon; }

    /** Grey text at the right end of the box, e.g. "sec". The typing area shrinks to make room for it. */
    public ThemedField suffix(String suffix) {
        this.suffix = suffix;
        int room = suffix.isEmpty() ? 0 : net.minecraft.client.Minecraft.getInstance().font.width(suffix) + 6;
        setWidth(Math.max(4, getWidth() - room));
        return this;
    }

    @Override
    public boolean isMouseOver(double mx, double my) {
        // The whole painted box is clickable, not only the text area inside it
        return isVisible() && mx >= outerX && mx < outerX + outerW && my >= outerY && my < outerY + outerH;
    }

    @Override
    public void extractWidgetRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float a) {
        Theme t = ArenaUi.theme();
        int border = error ? t.danger.getRGB()
                : isFocused() ? t.accent.getRGB()
                : isMouseOver(mouseX, mouseY) ? t.subtext.getRGB()
                : t.border.getRGB();
        ArenaUi.box(g, outerX, outerY, outerW, outerH, ArenaUi.field(t), border);
        if (!icon.isEmpty()) g.item(icon, outerX + 1, outerY + (outerH - 16) / 2);
        if (!suffix.isEmpty()) {
            Font font = net.minecraft.client.Minecraft.getInstance().font;
            g.text(font, suffix, outerX + outerW - 4 - font.width(suffix), outerY + (outerH - 8) / 2, t.subtext.getRGB(), false);
        }
        super.extractWidgetRenderState(g, mouseX, mouseY, a);
    }
}
