package de.lenno.dampfbar.compat;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/** Screen base: hands the frame to {@link #draw} with the mouse position (this version passes it in). */
public abstract class BarScreen extends Screen {

    protected BarScreen(Component title) {
        super(title);
    }

    protected abstract void draw(Gfx g, int mouseX, int mouseY, float delta);

    @Override
    public void extractBackground(GuiGraphicsExtractor g, int mouseX, int mouseY, float delta) {
        // Nothing: the world stays fully visible behind the bar.
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float delta) {
        super.extractRenderState(g, mouseX, mouseY, delta);
        draw(new Gfx(g), mouseX, mouseY, delta);
    }
}
