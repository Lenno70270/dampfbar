package de.lenno.dampfbar.compat;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.resources.Identifier;
import net.minecraft.util.FormattedCharSequence;
import org.joml.Matrix3x2fStack;

/** The bits of the GUI drawing calls we use, under one name for every game version. */
public final class Gfx {

    public final GuiGraphicsExtractor raw;

    public Gfx(GuiGraphicsExtractor raw) {
        this.raw = raw;
    }

    public void fill(int x0, int y0, int x1, int y1, int argb) {
        raw.fill(x0, y0, x1, y1, argb);
    }

    public void text(Font font, FormattedCharSequence s, int x, int y, int color, boolean shadow) {
        raw.text(font, s, x, y, color, shadow);
    }

    public void text(Font font, String s, int x, int y, int color, boolean shadow) {
        raw.text(font, s, x, y, color, shadow);
    }

    public Matrix3x2fStack pose() {
        return raw.pose();
    }

    public int guiWidth() {
        return raw.guiWidth();
    }

    public int guiHeight() {
        return raw.guiHeight();
    }

    public void icon(Identifier id, int x, int y, int size, int argb) {
        raw.blit(net.minecraft.client.renderer.RenderPipelines.GUI_TEXTURED, id, x, y, 0F, 0F, size, size, size, size, argb);
    }
}
