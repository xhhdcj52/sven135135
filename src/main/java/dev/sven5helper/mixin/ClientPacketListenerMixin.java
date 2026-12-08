package dev.sven5helper.mixin;

import dev.sven5helper.PossessedTracker;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.network.protocol.game.ClientboundLevelParticlesPacket;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ClientPacketListener.class)
public abstract class ClientPacketListenerMixin {

	@Inject(method = "handleParticleEvent", at = @At("HEAD"))
	private void sven5helper$onParticle(ClientboundLevelParticlesPacket packet, CallbackInfo ci) {
		// ClientboundLevelParticlesPacket became a record in 26.3, so the getters are now record accessors.
		PossessedTracker.onParticle(packet.particle(), packet.x(), packet.y(), packet.z());
	}
}
