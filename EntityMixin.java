package dev.sven5helper.mixin;

import dev.sven5helper.PossessedTracker;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * On the client, vanilla decides whether to draw the glow outline from isCurrentlyGlowing() (which reads the
 * server-synced entity flag), so setting a local "glowing tag" has no effect. We override the result instead.
 * LivingEntity#isCurrentlyGlowing falls through to super on the client, so this reaches wolves too.
 */
@Mixin(Entity.class)
public abstract class EntityMixin {

	@Inject(method = "isCurrentlyGlowing", at = @At("HEAD"), cancellable = true)
	private void sven5helper$forceGlow(CallbackInfoReturnable<Boolean> cir) {
		if (PossessedTracker.isPossessed((Entity) (Object) this)) {
			cir.setReturnValue(true);
		}
	}

	/** The outline uses the team colour (white by default); make the possessed chief red. */
	@Inject(method = "getTeamColor", at = @At("HEAD"), cancellable = true)
	private void sven5helper$outlineColor(CallbackInfoReturnable<Integer> cir) {
		if (PossessedTracker.isPossessed((Entity) (Object) this)) {
			cir.setReturnValue(0xFF3030);
		}
	}
}
