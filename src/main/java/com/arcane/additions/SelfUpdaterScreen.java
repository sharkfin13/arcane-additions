package com.arcane.additions;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.network.chat.Component;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** "A new version is available" screen, opened once over the title screen. */
@Mod.EventBusSubscriber(modid = ArcaneAdditions.MODID, value = Dist.CLIENT)
public final class SelfUpdaterScreen extends Screen {
    private enum Step {ASK, LOADING, DONE, FAILED}

    private static boolean shown = false;

    private final Screen parent;
    private final SelfUpdater.Release release;
    private volatile Step step = Step.ASK;
    private Step drawn;

    private SelfUpdaterScreen(Screen parent, SelfUpdater.Release release) {
        super(Component.literal("Arcane Additionsの更新"));
        this.parent = parent;
        this.release = release;
    }

    @SubscribeEvent
    public static void onTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END || shown) return;
        SelfUpdater.Release r = SelfUpdater.found;
        Minecraft mc = Minecraft.getInstance();
        if (r == null || !(mc.screen instanceof TitleScreen)) return;
        shown = true;
        mc.setScreen(new SelfUpdaterScreen(mc.screen, r));
    }

    @Override
    protected void init() {
        drawn = step;
        int x = width / 2 - 100;
        int y = height / 2 + 10;
        if (step == Step.ASK) {
            addRenderableWidget(Button.builder(Component.literal("更新する"), b -> download()).bounds(x, y, 200, 20).build());
            addRenderableWidget(Button.builder(Component.literal("あとで"), b -> onClose()).bounds(x, y + 24, 200, 20).build());
        } else if (step == Step.DONE) {
            addRenderableWidget(Button.builder(Component.literal("ゲームを閉じる"), b -> minecraft.stop()).bounds(x, y, 200, 20).build());
        } else if (step == Step.FAILED) {
            addRenderableWidget(Button.builder(Component.literal("戻る"), b -> onClose()).bounds(x, y, 200, 20).build());
        }
    }

    private void download() {
        step = Step.LOADING;
        Thread t = new Thread(() -> {
            try {
                SelfUpdater.install(release);
                step = Step.DONE;
            } catch (Throwable e) {
                step = Step.FAILED;
            }
        }, "ArcaneAdditions-download");
        t.setDaemon(true);
        t.start();
    }

    @Override
    public void tick() {
        if (drawn != step) rebuildWidgets();
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float delta) {
        renderBackground(g);
        super.render(g, mouseX, mouseY, delta);
        String message = switch (step) {
            case ASK -> "新しいバージョンがあります  " + SelfUpdater.current + " → " + release.version();
            case LOADING -> "ダウンロード中...";
            case DONE -> "できました。ゲームを閉じて、もう一度開いてください";
            case FAILED -> "更新できませんでした。今のバージョンのまま遊べます";
        };
        g.drawCenteredString(font, title, width / 2, height / 2 - 40, 0xFFE080);
        g.drawCenteredString(font, message, width / 2, height / 2 - 16, 0xFFFF80);
    }

    @Override
    public boolean shouldCloseOnEsc() {
        return step == Step.ASK || step == Step.FAILED;
    }

    @Override
    public void onClose() {
        minecraft.setScreen(parent);
    }
}
