package com.utilityx.module;

import com.utilityx.UtilityXClient;
import com.utilityx.config.UtilityXConfig;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;

import java.util.List;

/**
 * Smooth aim assist and optional aimbot.
 *
 * <p>The module picks the target closest to the crosshair from every living entity
 * (players, mobs and animals alike) that is inside the configured range and inside
 * the configured field of view, and can actually be seen. It then turns the view
 * towards that target's eyes.</p>
 *
 * <p>In aim assist mode the rotation is an exponential ease towards the target, so
 * the camera never snaps: the strength setting sets how fast the view closes the
 * remaining angle, and the eased step is computed from the real frame time, which
 * makes the motion identical at 30, 60 or 240 FPS. In aimbot mode the full angle is
 * applied every frame, which locks the view onto the target regardless of the
 * strength setting; range and FOV are still respected.</p>
 *
 * <p>Nothing is sent to the server: the module only turns the player's own view, so
 * movement, mining and attacks stay normal client input.</p>
 */
public final class AimAssistModule {
	/** Slowest easing rate in "closing the whole angle per second" units (strength 1). */
	private static final double MIN_EASE_RATE = 1.2D;
	/** Easing rate at strength 100. */
	private static final double MAX_EASE_RATE = 17.2D;
	/** Frame time used for the first frame after a pause, and its allowed range. */
	private static final double NOMINAL_FRAME_TIME = 1.0D / 144.0D;
	private static final double MIN_FRAME_TIME = 0.001D;
	private static final double MAX_FRAME_TIME = 0.05D;
	/** Horizontal offset applied to the aim point, in blocks (below the eyes). */
	private static final double AIM_POINT_DROP = 0.05D;

	private long lastFrameNanos;

	/** Forgets the frame timer; the next frame uses the nominal frame time. */
	public void reset() {
		this.lastFrameNanos = 0L;
	}

	/** Called once per rendered frame, before the game tick, by the frame mixin. */
	public void frame(MinecraftClient client) {
		UtilityXConfig config = UtilityXClient.config();
		ClientPlayerEntity player = client.player;
		if (!config.aimAssistEnabled
				|| player == null
				|| client.world == null
				|| client.currentScreen != null
				|| client.getOverlay() != null
				|| !client.isWindowFocused()
				|| !player.isAlive()
				|| player.isSpectator()) {
			reset();
			return;
		}

		LivingEntity target = findTarget(client, player, config);
		if (target == null) {
			this.lastFrameNanos = 0L;
			return;
		}

		Vec3d delta = target.getEyePos().subtract(player.getEyePos()).add(0.0D, -AIM_POINT_DROP, 0.0D);
		double distance = delta.length();
		if (distance < 1.0E-4D) {
			return;
		}

		float targetYaw = (float) (Math.toDegrees(Math.atan2(delta.z, delta.x)) - 90.0D);
		float targetPitch = (float) -Math.toDegrees(Math.atan2(delta.y, Math.hypot(delta.x, delta.z)));

		float yawDelta = MathHelper.wrapDegrees(targetYaw - player.getYaw());
		float pitchDelta = targetPitch - player.getPitch();

		float fraction;
		if (config.aimbotMode) {
			fraction = 1.0F;
			this.lastFrameNanos = 0L;
		} else {
			fraction = (float) easeFraction(config.aimAssistStrength);
		}

		float newYaw = player.getYaw() + yawDelta * fraction;
		float newPitch = MathHelper.clamp(player.getPitch() + pitchDelta * fraction, -90.0F, 90.0F);
		player.setYaw(newYaw);
		player.setPitch(newPitch);
		// The camera interpolates between the last two tick values; writing those too
		// keeps per-frame easing smooth instead of stepping at 20 ticks per second.
		player.lastYaw = newYaw;
		player.lastPitch = newPitch;
	}

	/**
	 * Part of the remaining angle to close this frame. Exponential easing is used so
	 * the view slows down as it nears the target and can never overshoot, and the
	 * result depends on the actual frame time so the motion is frame rate independent.
	 */
	private double easeFraction(int strength) {
		long now = System.nanoTime();
		double frameTime = this.lastFrameNanos == 0L
				? NOMINAL_FRAME_TIME
				: (now - this.lastFrameNanos) / 1.0E9D;
		this.lastFrameNanos = now;
		frameTime = MathHelper.clamp(frameTime, MIN_FRAME_TIME, MAX_FRAME_TIME);

		double strengthFraction = UtilityXConfig.clamp(strength, UtilityXConfig.MIN_AIM_STRENGTH,
				UtilityXConfig.MAX_AIM_STRENGTH) / (double) UtilityXConfig.MAX_AIM_STRENGTH;
		double rate = MIN_EASE_RATE + strengthFraction * (MAX_EASE_RATE - MIN_EASE_RATE);
		return 1.0D - Math.exp(-rate * frameTime);
	}

	/**
	 * The living entity closest to the crosshair that is inside range, inside the FOV
	 * cone and visible. Everything alive counts: players, hostile and passive mobs.
	 */
	private LivingEntity findTarget(MinecraftClient client, ClientPlayerEntity player, UtilityXConfig config) {
		double range = config.aimAssistRange;
		Box searchBox = player.getBoundingBox().expand(range);
		List<LivingEntity> candidates = client.world.getEntitiesByClass(LivingEntity.class, searchBox,
				entity -> entity != player && entity.isAlive() && !entity.isRemoved() && !entity.isSpectator());

		Vec3d eye = player.getEyePos();
		Vec3d look = player.getRotationVec(1.0F);
		double maxAngle = config.aimAssistFov / 2.0D;
		double rangeSquared = range * range;

		LivingEntity best = null;
		double bestAngle = Double.MAX_VALUE;
		double bestDistance = Double.MAX_VALUE;

		for (LivingEntity candidate : candidates) {
			double distance = candidate.squaredDistanceTo(player);
			if (distance > rangeSquared || distance < 1.0E-4D || !player.canSee(candidate)) {
				continue;
			}
			Vec3d toTarget = candidate.getEyePos().subtract(eye).add(0.0D, -AIM_POINT_DROP, 0.0D);
			double length = toTarget.length();
			if (length < 1.0E-4D) {
				continue;
			}
			double cosine = look.dotProduct(toTarget) / length;
			double angle = Math.toDegrees(Math.acos(MathHelper.clamp(cosine, -1.0D, 1.0D)));
			if (angle > maxAngle) {
				continue;
			}
			// Closest to the crosshair wins; an exact tie goes to the nearer entity.
			if (angle < bestAngle - 1.0E-6D
					|| (Math.abs(angle - bestAngle) <= 1.0E-6D && distance < bestDistance)) {
				best = candidate;
				bestAngle = angle;
				bestDistance = distance;
			}
		}
		return best;
	}
}
