package net.alek.succorstadiums.screen.mobarenagui.ui;

import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.input.InputWithModifiers;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.network.chat.Component;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;

import org.jspecify.annotations.Nullable;
import org.jspecify.annotations.NonNull;

import java.util.function.Consumer;
import java.util.function.Supplier;

import net.alek.succorstadiums.config.Theme;

/**
 * A flat, theme-colored button that replaces vanilla's gray stone button in the arena GUI.
 * <p>
 * It extends AbstractButton, so Minecraft still handles clicking, the click sound,
 * keyboard activation (Enter/Space when focused) and narration for us; we only change
 * how it is drawn, in {@link #extractContents}.
 */
public class FlatButton extends AbstractButton {

    /** How the button looks: its colors, outline and layout. */
    public enum Style {
        /** Ordinary secondary action. */
        NORMAL,
        /** The main action on the screen, filled with the theme's accent color. */
        PRIMARY,
        /** Filled green, e.g. Start Arena. */
        SUCCESS,
        /** Filled red, e.g. Stop Arena or confirming a delete. */
        DANGER,
        /** Outlined, with a red icon/label: a destructive action that is not the main one. */
        DANGER_OUTLINE,
        /** No fill until hovered: small icon buttons inside rows. */
        GHOST,
        /** Dashed outline: Paste. */
        DASHED,
        /** A tab that is not selected. */
        TAB,
        /** The selected tab. */
        TAB_SELECTED,
        /** A full-width row with left-aligned icon and title, e.g. a collapsible section header. */
        ROW
    }

    private final Style style;
    /** Drawn before the label, or null for none. */
    private final @Nullable Icon icon;
    /** What happens on click; it's given the input so it can check Shift / Ctrl. */
    private final Consumer<InputWithModifiers> onPress;
    /** Gray text at the right end of a ROW button, or null (see rightText). */
    private @Nullable Supplier<String> rightText;

    /** A button whose action wants the input, for example to do something else when Shift is held. */
    public FlatButton(int x, int y, int width, int height, String label, @Nullable Icon icon,
                      Style style, Consumer<InputWithModifiers> onPress) {
        super(x, y, width, height, Component.literal(label));
        this.style = style;
        this.icon = icon;
        this.onPress = onPress;
    }

    /** Convenience for buttons that don't care which modifier keys were held. */
    public static FlatButton of(int x, int y, int width, int height, String label, @Nullable Icon icon,
                                Style style, Runnable onPress) {
        return new FlatButton(x, y, width, height, label, icon, style, input -> onPress.run());
    }

    /** Width a button needs to fit its icon and label with comfortable padding. */
    public static int fitWidth(Font font, String label, @Nullable Icon icon) {
        // 6 px padding on each side, then the icon, a 4 px gap if there's both, and the text
        int w = 12;
        if (icon != null) w += icon.width;
        if (icon != null && !label.isEmpty()) w += 4;
        w += font.width(label);
        return w;
    }

    /** Set by tooltip(). Without one, a label shortened with "…" shows the full label on hover instead. */
    private boolean hasTooltip = false;

    /** Adds a hover tooltip and returns this, so it can be chained after construction. */
    public FlatButton tooltip(String text) {
        setTooltip(Tooltip.create(Component.literal(text)));
        hasTooltip = true;
        return this;
    }

    /** Gray text at the right end of a ROW button; read every frame, so it can change while typing. */
    public FlatButton rightText(Supplier<String> text) {
        this.rightText = text;
        return this;
    }

    /** Called by AbstractButton on a click, or Enter / Space while focused. */
    @Override
    public void onPress(@NonNull InputWithModifiers input) {
        onPress.accept(input);
    }

    /**
     * Draws the button every frame. First the style picks three colors (fill, border, content =
     * icon and text; 0 means "don't draw"), lighter when hovered and faded when disabled, then the
     * box, icon and label are drawn with them.
     */
    @Override
    protected void extractContents(@NonNull GuiGraphicsExtractor graphics) {
        Theme t = ArenaUi.theme();
        Font font = Minecraft.getInstance().font;
        // "Hot" = hovered or selected with Tab; a disabled button never lights up
        boolean hot = isHighlighted() && active;
        int x = getX(), y = getY(), w = getWidth(), h = getHeight();

        int fill, border, content;
        switch (style) {
            // Filled buttons: one base color, lightened 18% toward white when hot
            case PRIMARY, SUCCESS, DANGER -> {
                int base = switch (style) {
                    case SUCCESS -> t.success.getRGB();
                    case DANGER -> t.danger.getRGB();
                    default -> t.accent.getRGB();
                };
                fill = hot ? ArenaUi.mix(base, ArenaUi.WHITE, 0.18f) : base;
                border = fill;
                content = ArenaUi.onColor(base); // black or white, whichever reads better on the fill
            }
            case DANGER_OUTLINE -> {
                fill = hot ? ArenaUi.tint(t, t.danger.getRGB()) : t.panel.getRGB();
                border = hot ? t.danger.getRGB() : t.border.getRGB();
                content = t.danger.getRGB();
            }
            case GHOST -> {
                fill = hot ? ArenaUi.hover(t, t.panel.getRGB()) : 0;
                border = hot ? t.border.getRGB() : 0;
                content = hot ? t.text.getRGB() : t.subtext.getRGB();
            }
            case DASHED -> {
                fill = hot ? ArenaUi.hover(t, t.panel.getRGB()) : 0;
                border = t.border.getRGB();
                content = hot ? t.text.getRGB() : t.subtext.getRGB();
            }
            case TAB -> {
                fill = hot ? ArenaUi.hover(t, t.panel.getRGB()) : 0;
                border = 0;
                content = hot ? t.text.getRGB() : t.subtext.getRGB();
            }
            case TAB_SELECTED -> {
                fill = ArenaUi.mix(t.panel.getRGB(), t.border.getRGB(), 0.5f);
                border = 0;
                content = t.header.getRGB();
            }
            case ROW -> {
                int base = ArenaUi.mix(t.panel.getRGB(), t.bg.getRGB(), 0.5f);
                fill = hot ? ArenaUi.hover(t, base) : base;
                border = hot ? t.border.getRGB() : ArenaUi.divider(t);
                content = t.header.getRGB();
            }
            // NORMAL: a little lighter than the panel so it stands out as a button
            default -> {
                int base = ArenaUi.mix(t.panel.getRGB(), t.border.getRGB(), 0.35f);
                fill = hot ? ArenaUi.hover(t, base) : base;
                border = hot ? t.subtext.getRGB() : t.border.getRGB();
                content = t.text.getRGB();
            }
        }

        // Grayed out when disabled: blend everything toward the panel color
        if (!active) {
            int panel = t.panel.getRGB();
            if (fill != 0) fill = ArenaUi.mix(fill, panel, 0.55f);
            if (border != 0) border = ArenaUi.mix(border, panel, 0.55f);
            content = ArenaUi.mix(content, panel, 0.55f);
        }

        // The box: fill, then the outline over its edge; a selected tab gets a 2 px accent line along the bottom
        if (fill != 0) graphics.fill(x, y, x + w, y + h, fill);
        if (style == Style.DASHED) ArenaUi.dashedOutline(graphics, x, y, w, h, border);
        else if (border != 0) graphics.outline(x, y, w, h, border);
        if (style == Style.TAB_SELECTED) graphics.fill(x, y + h - 2, x + w, y + h, t.accent.getRGB());

        String label = getMessage().getString();

        // ROW: icon and label on the left, optional gray text on the right
        if (style == Style.ROW) {
            // cx walks right as each piece is drawn
            int cx = x + 6;
            if (icon != null) {
                icon.draw(graphics, cx, y + (h - icon.height) / 2, t.subtext.getRGB());
                cx += icon.width + 6;
            }
            // Measure the right text first, so the title is cut short before it runs into it
            String right = rightText != null ? rightText.get() : "";
            int rightW = right.isEmpty() ? 0 : font.width(right) + 12;
            String shown = ArenaUi.truncate(font, label, x + w - rightW - cx - 4);
            // Text is 8 px tall, so (h - 8) / 2 centers it up and down
            graphics.text(font, shown, cx, y + (h - 8) / 2, content, false);
            fullLabelTooltip(graphics, label, shown);
            if (!right.isEmpty()) {
                graphics.text(font, right, x + w - 6 - font.width(right), y + (h - 8) / 2, t.subtext.getRGB(), false);
            }
            return;
        }

        // Icon and label, centered together; the label is shortened if the button is too narrow
        int iconW = icon != null ? icon.width : 0;
        int gap = icon != null && !label.isEmpty() ? 4 : 0;
        String full = label;
        label = ArenaUi.truncate(font, label, w - 8 - iconW - gap);
        fullLabelTooltip(graphics, full, label);
        // Measure icon + gap + text together, then start half the leftover space in from the left
        int contentW = iconW + gap + font.width(label);
        int cx = x + (w - contentW) / 2;
        if (icon != null) {
            icon.draw(graphics, cx, y + (h - icon.height) / 2, content);
            cx += iconW + gap;
        }
        if (!label.isEmpty()) {
            graphics.text(font, label, cx, y + (h - 8) / 2, content, false);
        }
    }

    /** Hovering a button whose label had to be shortened (and that has no tooltip of its own) shows all of it. */
    private void fullLabelTooltip(GuiGraphicsExtractor graphics, String full, String shown) {
        if (!hasTooltip && !full.equals(shown) && isHovered()) {
            graphics.setTooltipForNextFrame(Minecraft.getInstance().font, Component.literal(full), graphics.mouseX(), graphics.mouseY());
        }
    }

    /** What the narrator (screen reader) says for this button: vanilla's usual "label, button". */
    @Override
    protected void updateWidgetNarration(@NonNull NarrationElementOutput output) {
        defaultButtonNarrationText(output);
    }
}
