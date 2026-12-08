package dev.sven5helper;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents;

public final class Sven5HelperClient implements ClientModInitializer {

	@Override
	public void onInitializeClient() {
		// Expire the mark when the possession particles stop or the wolf is gone.
		ClientTickEvents.END_CLIENT_TICK.register(client -> PossessedTracker.tick());

		// Gizmos must be submitted from this hook; it fires right before vanilla finalises its gizmo collection.
		LevelRenderEvents.BEFORE_GIZMOS.register(context -> PossessedTracker.renderTracer());

		PossessedTracker.LOGGER.info("Sven T5 Helper loaded (debug logging: {})", PossessedTracker.DEBUG);
	}
}
