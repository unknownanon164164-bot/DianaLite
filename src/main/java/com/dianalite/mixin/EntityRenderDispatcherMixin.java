package com.dianalite.mixin;

import com.dianalite.DianaConfig;
import com.dianalite.LootshareTracker;
import net.minecraft.client.player.RemotePlayer;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRenderDispatcher;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(EntityRenderDispatcher.class)
public class EntityRenderDispatcherMixin {
    @Inject(method = "shouldRender", at = @At("HEAD"), cancellable = true)
    private void dianalite$hidePlayersNearRareMobs(Entity entity, Frustum frustum, double camX, double camY, double camZ, float tickDelta, CallbackInfoReturnable<Boolean> cir) {
        if (!DianaConfig.hidePlayersNearRareMobs) return;
        if (entity instanceof RemotePlayer rp && rp.getUUID().version() == 4) {
            if (LootshareTracker.isNearRareMob(rp)) {
                cir.setReturnValue(false);
            }
        }
    }
}
