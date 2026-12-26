package com.dianalite.mixin;

import com.dianalite.BurrowGuesser;
import com.dianalite.SafariHighlighter;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.protocol.game.ClientboundLevelParticlesPacket;
import net.minecraft.network.protocol.game.ClientboundSoundPacket;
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
    }

    @Inject(method = "handleSoundEvent", at = @At("TAIL"))
    private void dianalite$onSound(ClientboundSoundPacket packet, CallbackInfo ci) {
        String path = packet.getSound().unwrapKey().map(k -> k.identifier().getPath()).orElse("");
        if (path.contains("note_block.harp")) {
            BurrowGuesser.onHarpSound(packet.getX(), packet.getY(), packet.getZ(), packet.getVolume(), packet.getPitch());
        }
    }
}
