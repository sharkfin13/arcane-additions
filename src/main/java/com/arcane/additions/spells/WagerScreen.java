package com.arcane.additions.spells;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/** The time screen of the Time Wager: a slider for the time limit, with the drop multiplier it gives. */
public class WagerScreen extends Screen {
    private int seconds = 60;

    protected WagerScreen() {
        super(Component.translatable("ui.arcane_additions.wager.title"));
    }

    public static void open() {
        Minecraft.getInstance().setScreen(new WagerScreen());
    }

    @Override
    protected void init() {
        int cx = this.width / 2, cy = this.height / 2;
        this.addRenderableWidget(new TimeSlider(cx - 100, cy - 10, 200, 20));
        this.addRenderableWidget(Button.builder(Component.translatable("ui.arcane_additions.wager.ok"), b -> {
            WagerNet.CHANNEL.sendToServer(new WagerNet.SetPacket(seconds));
            this.onClose();
        }).bounds(cx - 100, cy + 20, 98, 20).build());
        this.addRenderableWidget(Button.builder(Component.translatable("ui.arcane_additions.wager.cancel"), b -> this.onClose())
                .bounds(cx + 2, cy + 20, 98, 20).build());
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float partial) {
        this.renderBackground(g);
        int cx = this.width / 2, cy = this.height / 2;
        g.drawCenteredString(this.font, this.title, cx, cy - 60, 0xFFD966);
        g.drawCenteredString(this.font, Component.translatable("ui.arcane_additions.wager.hint"), cx, cy - 44, 0xB0B0B0);
        g.drawCenteredString(this.font, Component.translatable("ui.arcane_additions.wager.preview",
                seconds, WagerHandler.show(WagerHandler.multiplier(seconds))), cx, cy - 28, 0x7CFC9A);
        super.render(g, mx, my, partial);
    }

    private class TimeSlider extends AbstractSliderButton {
        TimeSlider(int x, int y, int w, int h) {
            super(x, y, w, h, Component.empty(), (seconds - WagerHandler.MIN_SECONDS) / (double) (WagerHandler.MAX_SECONDS - WagerHandler.MIN_SECONDS));
            this.updateMessage();
        }

        @Override
        protected void updateMessage() {
            this.setMessage(Component.translatable("ui.arcane_additions.wager.time", seconds));
        }

        @Override
        protected void applyValue() {
            int steps = (WagerHandler.MAX_SECONDS - WagerHandler.MIN_SECONDS) / 5;
            seconds = WagerHandler.MIN_SECONDS + (int) Math.round(this.value * steps) * 5;
            this.updateMessage();
        }
    }
}
