package com.dianalite.mixin;

import com.dianalite.MobTracker;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Entity.class)
public class EntityGlowMixin {
    @Inject(method = "isCurrentlyGlowing", at = @At("HEAD"), cancellable = true)
    private void dianalite$isGlowing(CallbackInfoReturnable<Boolean> cir) {
        if (MobTracker.shouldGlow((Entity) (Object) this)) cir.setReturnValue(true);
    }

    @Inject(method = "getTeamColor", at = @At("HEAD"), cancellable = true)
    private void dianalite$teamColor(CallbackInfoReturnable<Integer> cir) {
        int col = MobTracker.getGlowColor((Entity) (Object) this);
        if (col != -1) cir.setReturnValue(col);
    }
}
