package com.velocidadevoo;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraftforge.client.gui.widget.ForgeSlider;

public final class TelaVelocidade extends Screen {
    TelaVelocidade() {
        super(Component.translatable("velocidadevoo.titulo"));
    }

    @Override
    protected void init() {
        int x = width / 2 - 100;
        int y = height / 2 - 20;
        ForgeSlider barra = new ForgeSlider(x, y, 200, 20,
                Component.translatable("velocidadevoo.barra"), Component.literal("%"),
                0, 300, Cliente.PORCENTAGEM.get(), true) {
            @Override
            protected void applyValue() {
                Cliente.PORCENTAGEM.set(getValueInt());
            }
        };
        addRenderableWidget(barra);
        addRenderableWidget(Button.builder(Component.translatable("velocidadevoo.padrao"), b -> {
            barra.setValue(100);
            Cliente.PORCENTAGEM.set(100);
        }).bounds(x, y + 26, 200, 20).build());
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float parcial) {
        renderBackground(g);
        g.drawCenteredString(font, title, width / 2, height / 2 - 40, 0xFFFFFF);
        super.render(g, mouseX, mouseY, parcial);
    }

    @Override
    public boolean keyPressed(int tecla, int scan, int mods) {
        if (Cliente.TECLA.matches(tecla, scan)) {
            onClose();
            return true;
        }
        return super.keyPressed(tecla, scan, mods);
    }

    @Override
    public void removed() {
        Cliente.CONFIG.save();
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
