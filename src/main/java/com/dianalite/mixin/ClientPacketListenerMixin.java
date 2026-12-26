package com.dianalite.mixin;

import com.dianalite.SafariHighlighter;
import com.dianalite.burrows.SboBurrowManager;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.protocol.game.ClientboundLevelParticlesPacket;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ClientPacketListener.class)
public class ClientPacketListenerMixin {
    @Inject(method = "handleParticleEvent", at = @At("TAIL"))
    private void dianalite$onParticle(ClientboundLevelParticlesPacket packet, CallbackInfo ci) {
        var type = packet.getParticle().getType();
        if (type == ParticleTypes.END_ROD
                || type == ParticleTypes.FIREWORK
                || type == ParticleTypes.HAPPY_VILLAGER
                || type == ParticleTypes.WAX_ON
                || type == ParticleTypes.ELECTRIC_SPARK) {
            SafariHighlighter.onSparkleParticle(packet.getX(), packet.getY(), packet.getZ());
        }
        SboBurrowManager.onParticlePacket(packet);
    }
}
