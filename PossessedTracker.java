package dev.sven5helper;

import net.minecraft.client.Minecraft;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gizmos.Gizmos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.function.LongSupplier;

/**
 * Tracks which Alpha Chief is currently possessed in the Sven Packmaster Tier V fight.
 *
 * Detection: the possessed chief emits "angry villager" particles (reported by alpha testers, not
 * documented by Hypixel). Run with -Dsven5.debug=true (or env SVEN5_DEBUG=true) to log every particle
 * that spawns next to a wolf, so the real particle can be confirmed in a live fight.
 *
 * All state is touched on the client main thread only.
 */
public final class PossessedTracker {

	public static final Logger LOGGER = LoggerFactory.getLogger("sven5helper");

	public static final boolean DEBUG = Boolean.getBoolean("sven5.debug")
		|| "true".equalsIgnoreCase(System.getenv("SVEN5_DEBUG"));

	/** A particle counts for a wolf if it spawns within this many blocks of it. */
	private static final double CHIEF_RADIUS = 2.5;
	/** Ignore particles further than this from the player. */
	private static final double MAX_PLAYER_DISTANCE = 64.0;
	/** Drop the mark if no possession particle was seen for this long. */
	private static final long STALE_MS = 1500;
	/** Name-tag text that identifies the boss itself ("Sven Packmaster", "Packmaster Soul"). */
	private static final String BOSS_NAME_MARKER = "packmaster";
	/** Registry ids of the entity types we match (26.3 moved the EntityType constants; the ids did not change). */
	private static final String WOLF_ID = "minecraft:wolf";
	private static final String ARMOR_STAND_ID = "minecraft:armor_stand";

	private static final int TRACER_COLOR = 0xFFFF3030;
	private static final float TRACER_WIDTH = 2.0F;

	/** Replaceable clock so the logic can be tested without waiting. */
	static LongSupplier clockMs = System::currentTimeMillis;

	private static Entity possessed;
	private static long lastSeenMs;
	private static final Map<String, Long> lastLogged = new HashMap<>();

	private PossessedTracker() {
	}

	/** Used by the glow mixin: true for the entity that should be outlined. */
	public static boolean isPossessed(Entity entity) {
		return entity == possessed;
	}

	/** Called from the packet mixin for every level-particles packet. */
	public static void onParticle(ParticleOptions particle, double x, double y, double z) {
		Minecraft mc = Minecraft.getInstance();
		// The packet handler first runs on the network thread; only act on the re-dispatched main-thread call.
		if (!mc.isSameThread() || mc.level == null || mc.player == null) {
			return;
		}
		if (mc.player.distanceToSqr(x, y, z) > MAX_PLAYER_DISTANCE * MAX_PLAYER_DISTANCE) {
			return;
		}

		boolean angry = particle.getType() == ParticleTypes.ANGRY_VILLAGER;
		if (!angry && !DEBUG) {
			return;
		}

		Entity chief = nearestChief(mc.level, x, y, z);
		if (DEBUG) {
			debugLog(particle, x, y, z, chief);
		}
		if (!angry || chief == null) {
			return;
		}

		possessed = chief;
		lastSeenMs = clockMs.getAsLong();
	}

	/** Client tick: clear the mark once it goes stale or the entity is gone. */
	public static void tick() {
		Entity current = possessed;
		if (current == null) {
			return;
		}
		if (current.isRemoved() || clockMs.getAsLong() - lastSeenMs > STALE_MS) {
			possessed = null;
		}
	}

	/** Draws the tracer line from in front of the camera to the possessed chief, through walls. */
	public static void renderTracer() {
		Entity target = possessed;
		Minecraft mc = Minecraft.getInstance();
		if (target == null || target.isRemoved() || mc.player == null) {
			return;
		}

		float partialTick = mc.getDeltaTracker().getGameTimeDeltaPartialTick(false);
		Vec3 eye = mc.player.getEyePosition(partialTick);
		// Start a little in front of and below the eye so the line is visible instead of collapsing to a dot.
		Vec3 start = eye.add(mc.player.getViewVector(partialTick).scale(0.8)).add(0.0, -0.2, 0.0);
		Vec3 end = target.getPosition(partialTick).add(0.0, target.getBbHeight() * 0.5, 0.0);

		Gizmos.line(start, end, TRACER_COLOR, TRACER_WIDTH).setAlwaysOnTop();
	}

	/** Nearest wolf to the particle that is not the boss itself. */
	private static Entity nearestChief(Level level, double x, double y, double z) {
		AABB box = new AABB(x - CHIEF_RADIUS, y - CHIEF_RADIUS, z - CHIEF_RADIUS,
			x + CHIEF_RADIUS, y + CHIEF_RADIUS, z + CHIEF_RADIUS);

		Entity best = null;
		double bestDistance = Double.MAX_VALUE;
		for (Entity entity : level.getEntitiesOfClass(Entity.class, box)) {
			if (!isType(entity, WOLF_ID) || entity.isRemoved()) {
				continue;
			}
			double distance = entity.distanceToSqr(x, y, z);
			if (distance >= bestDistance) {
				continue;
			}
			if (isBoss(level, entity)) {
				continue;
			}
			best = entity;
			bestDistance = distance;
		}
		return best;
	}

	/** The boss's own angry particles must not mark it; its name tag (an armor stand above it) says "Packmaster". */
	private static boolean isBoss(Level level, Entity wolf) {
		if (nameContains(wolf.getCustomName(), BOSS_NAME_MARKER)) {
			return true;
		}
		AABB box = wolf.getBoundingBox().inflate(0.6, 2.5, 0.6);
		for (Entity entity : level.getEntitiesOfClass(Entity.class, box)) {
			if (isType(entity, ARMOR_STAND_ID) && nameContains(entity.getCustomName(), BOSS_NAME_MARKER)) {
				return true;
			}
		}
		return false;
	}

	private static boolean isType(Entity entity, String id) {
		return id.equals(String.valueOf(BuiltInRegistries.ENTITY_TYPE.getKey(entity.getType())));
	}

	private static boolean nameContains(Component name, String needle) {
		return name != null && name.getString().toLowerCase(Locale.ROOT).contains(needle);
	}

	private static void debugLog(ParticleOptions particle, double x, double y, double z, Entity nearestWolf) {
		if (nearestWolf == null) {
			return;
		}
		String type = String.valueOf(BuiltInRegistries.PARTICLE_TYPE.getKey(particle.getType()));
		long now = clockMs.getAsLong();
		Long previous = lastLogged.get(type);
		if (previous != null && now - previous < 200) {
			return;
		}
		lastLogged.put(type, now);
		LOGGER.info("[debug] particle={} at ({}, {}, {}) nearestWolf={}m alreadyMarked={}",
			type,
			String.format(Locale.ROOT, "%.1f", x),
			String.format(Locale.ROOT, "%.1f", y),
			String.format(Locale.ROOT, "%.1f", z),
			String.format(Locale.ROOT, "%.1f", Math.sqrt(nearestWolf.distanceToSqr(x, y, z))),
			nearestWolf == possessed);
	}
}
