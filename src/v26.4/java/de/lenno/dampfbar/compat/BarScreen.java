package de.lenno.dampfbar.compat;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/** Screen base: hands the frame to {@link #draw} with the mouse position (26.4 no longer passes it in). */
public abstract class BarScreen extends Screen {

    protected BarScreen(Component title) {
        super(title);
    }

    protected abstract void draw(Gfx g, int mouseX, int mouseY, float delta);

    @Override
    public void extractBackground(GuiGraphicsExtractor g) {
        // Nothing: the world stays fully visible behind the bar.
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g) {
        super.extractRenderState(g);
        Minecraft mc = Minecraft.getInstance();
        var w = mc.getWindow();
        int mx = (int) mc.mouseHandler.getScaledXPos(w);
        int my = (int) mc.mouseHandler.getScaledYPos(w);
        draw(new Gfx(g), mx, my, mc.getDeltaTracker().getGameTimeDeltaPartialTick(false));
    }
}
