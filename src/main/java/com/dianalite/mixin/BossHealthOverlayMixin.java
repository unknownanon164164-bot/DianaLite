package com.dianalite.mixin;

import com.dianalite.DianaConfig;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.BossHealthOverlay;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(BossHealthOverlay.class)
public class BossHealthOverlayMixin {
    @Inject(method = "extractRenderState", at = @At("HEAD"))
    private void dianalite$pushBossBar(GuiGraphicsExtractor g, CallbackInfo ci) {
        if (DianaConfig.moveBossBar) {
            g.pose().pushMatrix();
            g.pose().translate((float) DianaConfig.bossBarOffsetX, (float) DianaConfig.bossBarOffsetY);
        }
    }

    @Inject(method = "extractRenderState", at = @At("RETURN"))
    private void dianalite$popBossBar(GuiGraphicsExtractor g, CallbackInfo ci) {
        if (DianaConfig.moveBossBar) {
            g.pose().popMatrix();
        }
    }
}
