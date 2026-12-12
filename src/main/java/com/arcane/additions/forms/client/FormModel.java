package com.arcane.additions.forms.client;

import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.world.entity.player.Player;

/**
 * A humanoid model with a body of its own. The seven standard parts (head, hat, body, arms, legs) are posed by the
 * vanilla animation; everything else hangs on them as children and moves along. Vanilla moves the parts around
 * (arm x, leg y, ...), so their home positions are put back after the animation.
 */
public class FormModel extends HumanoidModel<Player> {
    private final ModelPart[] parts;
    private final float[][] home;

    public FormModel(ModelPart root) {
        super(root, RenderType::entityCutoutNoCull);
        this.parts = new ModelPart[]{head, body, rightArm, leftArm, rightLeg, leftLeg};
        this.home = new float[parts.length][3];
        for (int i = 0; i < parts.length; i++) {
            home[i][0] = parts[i].x;
            home[i][1] = parts[i].y;
            home[i][2] = parts[i].z;
        }
    }

    public void pose(Player p, float limbSwing, float limbAmount, float age, float netHeadYaw, float headPitch, float partial) {
        this.crouching = false;
        this.young = false;
        this.riding = false;
        this.attackTime = p.getAttackAnim(partial);
        this.prepareMobModel(p, limbSwing, limbAmount, partial);
        this.setupAnim(p, limbSwing, limbAmount, age, netHeadYaw, headPitch);
        for (int i = 0; i < parts.length; i++) {
            parts[i].x = home[i][0];
            parts[i].y = home[i][1];
            parts[i].z = home[i][2];
        }
        this.hat.copyFrom(this.head);
    }
}
