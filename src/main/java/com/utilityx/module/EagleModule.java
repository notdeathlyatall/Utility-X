package com.utilityx.module;

import com.utilityx.UtilityXClient;
import net.minecraft.block.BlockState;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;

/**
 * Edge protection. The module only *requests* sneaking: {@code KeyboardInputMixin}
 * adds the sneak flag to the player's input for the current tick. It never writes
 * the sneak key binding, so a manual sneak can never be released by the module and
 * the state clears itself as soon as the module stops requesting it.
 */
public final class EagleModule {
	/** Minimum horizontal speed (blocks/tick) before the travel direction is updated. */
	private static final double MIN_SPEED = 0.02D;
	/** How far ahead of the player the ground is checked. */
	private static final double LOOK_AHEAD = 0.35D;
	/** Ticks the edge must be gone before sneak is released (anti-flicker). */
	private static final int RELEASE_DELAY_TICKS = 2;

	private boolean active;
	private int releaseTicks;
	private boolean hasDirection;
	private double directionX;
	private double directionZ;

	public boolean isActive() {
		return this.active;
	}

	/** Drops all module state so no simulated sneak can survive a reset. */
	public void reset() {
		this.active = false;
		this.releaseTicks = 0;
		this.hasDirection = false;
		this.directionX = 0.0D;
		this.directionZ = 0.0D;
	}

	public void tick(MinecraftClient client) {
		if (!UtilityXClient.config().eagleEnabled) {
			reset();
			return;
		}
		if (client.player == null || client.world == null || client.currentScreen != null || !client.isWindowFocused()) {
			reset();
			return;
		}
		if (this.isEdgeDanger(client)) {
			this.active = true;
			this.releaseTicks = 0;
		} else if (this.active) {
			if (++this.releaseTicks >= RELEASE_DELAY_TICKS) {
				reset();
			}
		}
	}

	/**
	 * True when walking further in the current movement direction would leave the
	 * block the player is standing on.
	 */
	private boolean isEdgeDanger(MinecraftClient client) {
		ClientPlayerEntity player = client.player;
		ClientWorld world = client.world;
		if (player == null || world == null) {
			return false;
		}
		if (!player.isAlive() || player.isSpectator() || player.isSleeping()) {
			return false;
		}
		// The player is already holding sneak: never take over their input. The sneak key
		// binding is checked instead of isSneaking(), because isSneaking() also reports the
		// flag this module injected on the previous tick.
		if (client.options.sneakKey.isPressed()) {
			return false;
		}
		// Jumping and falling (airborne) - crouching would not help and would stall movement.
		if (!player.isOnGround()) {
			return false;
		}
		// Swimming, lava, ladder/vine climbing, gliding, riding, creative flight.
		if (player.isTouchingWater() || player.isSwimming() || player.isInLava()) {
			return false;
		}
		if (player.isClimbing() || player.isGliding() || player.hasVehicle()) {
			return false;
		}
		if (player.getAbilities().flying) {
			return false;
		}
		// Unrelated actions (eating, drinking, blocking, using an item).
		if (player.isUsingItem()) {
			return false;
		}

		// The direction the player is heading in is the one that has to be protected. When
		// the movement keys are released that direction is remembered, so stopping next to
		// an edge does not drop the crouch - the player stays covered until they walk away
		// from the edge or do something the module must not interfere with.
		Vec3d velocity = player.getVelocity();
		double speed = Math.hypot(velocity.x, velocity.z);
		if (speed >= MIN_SPEED) {
			this.directionX = velocity.x / speed;
			this.directionZ = velocity.z / speed;
			this.hasDirection = true;
		} else if (!this.hasDirection) {
			return false;
		}

		double dirX = this.directionX;
		double dirZ = this.directionZ;
		double checkX = player.getX() + dirX * LOOK_AHEAD;
		double checkZ = player.getZ() + dirZ * LOOK_AHEAD;

		// A block at foot level ahead means a wall, not an edge: no sneak needed.
		BlockPos wallPos = BlockPos.ofFloored(checkX, player.getY() + 0.1D, checkZ);
		if (!isPassable(world, wallPos)) {
			return false;
		}

		BlockPos supportPos = BlockPos.ofFloored(checkX, player.getY() - 0.1D, checkZ);
		// No support block ahead -> the player is about to walk off the edge.
		return isPassable(world, supportPos);
	}

	private static boolean isPassable(ClientWorld world, BlockPos pos) {
		BlockState state = world.getBlockState(pos);
		return state.getCollisionShape(world, pos).isEmpty();
	}
}
