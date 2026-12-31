package com.dianalite.mixin;

import com.dianalite.DianaConfig;
import com.dianalite.DianaSettingsScreen;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.BossHealthOverlay;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(BossHealthOverlay.class)
public class BossHealthOverlayMixin {
    @Inject(method = "extractRenderState", at = @At("HEAD"), cancellable = true)
    private void dianalite$pushBossBar(GuiGraphicsExtractor g, CallbackInfo ci) {
        if (DianaSettingsScreen.isMovingHud()) {
            ci.cancel();
            return;
        }
        if (DianaConfig.moveBossBar) {
            g.pose().pushMatrix();
            g.pose().translate((float) DianaConfig.bossBarOffsetX, (float) DianaConfig.bossBarOffsetY);
            g.pose().scale(DianaConfig.bossBarScale, DianaConfig.bossBarScale);
        }
    }

    @Inject(method = "extractRenderState", at = @At("RETURN"))
    private void dianalite$popBossBar(GuiGraphicsExtractor g, CallbackInfo ci) {
        if (!DianaSettingsScreen.isMovingHud() && DianaConfig.moveBossBar) {
            g.pose().popMatrix();
        }
    }
}
