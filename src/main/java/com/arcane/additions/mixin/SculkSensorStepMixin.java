package com.arcane.additions.mixin;

import com.arcane.additions.spells.SoundlessVeilHandler;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.SculkSensorBlock;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Stepping right onto a sensor wakes it without any game event, so the silence has to be checked here as well. */
@Mixin(SculkSensorBlock.class)
public class SculkSensorStepMixin {
    @Inject(method = "stepOn", at = @At("HEAD"), cancellable = true)
    private void arcaneadditions$silentStep(Level level, BlockPos pos, BlockState state, Entity entity, CallbackInfo ci) {
        if (!level.isClientSide() && SoundlessVeilHandler.silenced(level, entity.position(), entity)) ci.cancel();
    }
}
