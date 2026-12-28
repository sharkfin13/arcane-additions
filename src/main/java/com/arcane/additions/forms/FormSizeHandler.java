package com.arcane.additions.forms;

import com.arcane.additions.AddonAttributes;
import com.arcane.additions.ArcaneAdditions;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import virtuoel.pehkui.api.ScaleData;
import virtuoel.pehkui.api.ScaleType;
import virtuoel.pehkui.api.ScaleTypes;

/**
 * The size of the player, through Pehkui (which changes the hitbox, the eye height, the camera, the reach and the
 * model, and syncs it to the clients).
 * - The height trait (the size attribute) is the base scale: everything about the player grows or shrinks with it.
 * - The forms only change the hitbox and the eye height (the model of a form is drawn by the form renderer, which has
 *   the right size for the form already): the Golem is tall (as wide as a player: a wider box caught on walls and in
 *   narrow gaps), the Witch is small and narrow.
 * Only the server sets the scales; Pehkui moves the value to the target over a short time, which makes the change of
 * a form smooth.
 */
@Mod.EventBusSubscriber(modid = ArcaneAdditions.MODID)
public class FormSizeHandler {
    // a player is 0.6 wide, 1.8 tall, with the eyes at 1.62
    private static final float[] GOLEM = {1.0F, 2.5F / 1.8F, 2.1F / 1.62F};
    private static final float[] WITCH = {0.5F / 0.6F, 1.45F / 1.8F, 1.25F / 1.62F};
    private static final float[] NONE = {1F, 1F, 1F};

    /** The form of the player as the server knows it. */
    private static int formOf(Player p) {
        try {
            int form = FormState.current(p);
            return form == FormState.GOLEM || form == FormState.WITCH ? form : FormState.NONE;
        } catch (RuntimeException e) {
            return FormState.NONE; // the player is still being built
        }
    }

    private static void apply(ScaleType type, Player p, float want) {
        ScaleData data = type.getScaleData(p);
        if (Math.abs(data.getTargetScale() - want) > 0.001F) {
            data.setTargetScale(want);
        }
    }

    @SubscribeEvent
    public static void onTick(TickEvent.PlayerTickEvent e) {
        if (e.phase != TickEvent.Phase.END || e.player.level().isClientSide) return;
        Player p = e.player;
        int form = formOf(p);
        float[] f = form == FormState.GOLEM ? GOLEM : form == FormState.WITCH ? WITCH : NONE;
        apply(ScaleTypes.BASE, p, AddonAttributes.size(p) * com.arcane.additions.anime.Morph.scaleOf(p));
        apply(ScaleTypes.HITBOX_WIDTH, p, f[0]);
        apply(ScaleTypes.HITBOX_HEIGHT, p, f[1]);
        apply(ScaleTypes.EYE_HEIGHT, p, f[2]);
    }
}
