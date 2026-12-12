package dev.golfgti.client;

import dev.golfgti.combat.Melee;
import dev.golfgti.combat.WeaponItem;
import dev.golfgti.net.StrikePayload;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.render.RenderTickCounter;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.projectile.ProjectileUtil;
import net.minecraft.item.ItemStack;
import net.minecraft.util.Hand;
import net.minecraft.util.hit.EntityHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.RotationAxis;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;

/**
 * The hand's side of {@link Melee}. While the attack button is held with a weapon, the weapon lies along the line
 * of sight and goes where the view is turned: whoever it passes through while the view turns fast enough is cut,
 * the faster the harder, where it met them. A short press without a turn is a thrust at whoever is looked at;
 * with the weapon held up by the use button the thrust comes at once.
 */
public final class Swordplay {
	/** A press no longer than this many ticks, in which the view turned less than {@link #STILL} degrees, is a thrust. */
	private static final int QUICK = 6;
	private static final float STILL = 12f;

	private static boolean held;
	private static boolean clicked;
	private static int heldTicks;
	private static float swept;
	private static boolean spent;
	private static float lastTurn;
	private static Vec3d lastLook;
	private static float lastYaw;
	private static float lastPitch;
	/** How hard the swing in hand would land, 0 to 1.5, for the mark under the crosshair. */
	private static float power;
	/** For how the weapon is held in view: how far it is brought up (0 to 1) and how fast the view turns, smoothed; each with what it was a tick ago. */
	private static float raised;
	private static float prevRaised;
	private static float leanTurn;
	private static float prevLeanTurn;
	private static float leanDrop;
	private static float prevLeanDrop;

	private Swordplay() {
	}

	/**
	 * What the main hand strikes as: the weapon in it, or the bare hand as fists. The fists take the attack button only where it
	 * is not for something else: not at a block (that is mining, and stays the game's own, unless a swing is already going), not at a
	 * thing that is not a creature, not on a mount or a vehicle or with something in use.
	 */
	private static WeaponItem.Kind weapon(ClientPlayerEntity player) {
		if (player == null || player.isSpectator()) {
			return null;
		}
		ItemStack stack = player.getMainHandStack();
		if (stack.getItem() instanceof WeaponItem weapon) {
			return weapon.kind;
		}
		if (!stack.isEmpty() || player.hasVehicle() || player.isUsingItem()) {
			return null;
		}
		return held || fistsTarget(MinecraftClient.getInstance().crosshairTarget) ? WeaponItem.Kind.FISTS : null;
	}

	/** Whether what the view is on leaves the bare hand free to fight: nothing, or a creature. */
	private static boolean fistsTarget(HitResult target) {
		if (target == null || target.getType() == HitResult.Type.MISS) {
			return true;
		}
		return target instanceof EntityHitResult hit && hit.getEntity() instanceof LivingEntity;
	}

	/** With a weapon in hand the attack button swings it, and is not the game's own click-to-hit or digging. */
	public static boolean claimsAttack(ClientPlayerEntity player, int clicks) {
		if (weapon(player) == null) {
			return false;
		}
		clicked |= clicks > 0;
		return true;
	}

	public static void tick(MinecraftClient client) {
		ClientPlayerEntity player = client.player;
		WeaponItem.Kind weapon = weapon(player);
		prevRaised = raised;
		prevLeanTurn = leanTurn;
		prevLeanDrop = leanDrop;
		if (weapon == null || client.currentScreen != null || !player.isAlive()) {
			held = false;
			power = 0f;
			raised = leanTurn = leanDrop = 0f;
			return;
		}
		boolean pressed = client.options.attackKey.isPressed();
		if (clicked && !pressed && !held) {
			// Pressed and let go again within the tick
			thrust(player, weapon, player.getRotationVec(1f));
		}
		clicked = false;
		Vec3d look = player.getRotationVec(1f);
		float yaw = player.getYaw();
		float pitch = player.getPitch();
		raised += ((pressed ? 1f : 0f) - raised) * 0.35f;
		leanTurn += ((pressed && held ? MathHelper.wrapDegrees(yaw - lastYaw) : 0f) - leanTurn) * 0.5f;
		leanDrop += ((pressed && held ? pitch - lastPitch : 0f) - leanDrop) * 0.5f;
		if (pressed && !held) {
			heldTicks = 0;
			swept = 0f;
			spent = false;
			lastTurn = 0f;
			if (player.isUsingItem()) {
				thrust(player, weapon, look);
				spent = true;
			}
		} else if (pressed) {
			heldTicks++;
			float turned = (float) Math.toDegrees(Math.acos(MathHelper.clamp(look.dotProduct(lastLook), -1.0, 1.0)));
			swept += turned;
			float speed = turned * 0.6f + lastTurn * 0.4f;
			lastTurn = turned;
			power = Math.max(power * 0.8f, turned < Melee.MIN_CUT ? 0f : Melee.swing(weapon.reach, speed));
			if (!spent && turned >= Melee.MIN_CUT) {
				// The weapon has passed through everything between where it pointed and where it points now
				for (int step = 1; step <= 5 && !spent; step++) {
					Vec3d through = lastLook.lerp(look, step / 5.0).normalize();
					EntityHitResult hit = find(player, through, weapon.reach);
					if (hit != null) {
						send(player, hit, false, speed, MathHelper.wrapDegrees(yaw - lastYaw), pitch - lastPitch);
						spent = true;
					}
				}
				if (!player.handSwinging) {
					player.swingHand(Hand.MAIN_HAND);
				}
			}
		} else {
			if (held && !spent && heldTicks <= QUICK && swept < STILL) {
				thrust(player, weapon, look);
			}
			power *= 0.7f;
		}
		held = pressed;
		lastLook = look;
		lastYaw = yaw;
		lastPitch = pitch;
	}

	private static void thrust(ClientPlayerEntity player, WeaponItem.Kind weapon, Vec3d look) {
		player.swingHand(Hand.MAIN_HAND);
		EntityHitResult hit = find(player, look, weapon.reach);
		if (hit != null) {
			send(player, hit, true, 0f, 0f, 0f);
		}
	}

	/** Whoever the weapon meets first along this line, if nothing solid is in the way. */
	private static EntityHitResult find(ClientPlayerEntity player, Vec3d along, double reach) {
		Vec3d eye = player.getCameraPosVec(1f);
		Vec3d end = eye.add(along.multiply(reach));
		HitResult block = player.getWorld().raycast(new RaycastContext(eye, end, RaycastContext.ShapeType.COLLIDER, RaycastContext.FluidHandling.NONE, player));
		double within = block.getType() == HitResult.Type.MISS ? reach * reach : block.getPos().squaredDistanceTo(eye);
		return ProjectileUtil.raycast(player, eye, end, player.getBoundingBox().stretch(along.multiply(reach)).expand(1.0),
				entity -> entity instanceof LivingEntity && entity.isAlive() && !entity.isSpectator() && entity.canHit(), within);
	}

	private static void send(ClientPlayerEntity player, EntityHitResult hit, boolean thrust, float speed, float turn, float drop) {
		Entity target = hit.getEntity();
		Vec3d at = hit.getPos();
		float height = (float) MathHelper.clamp((at.y - target.getY()) / Math.max(0.1, target.getHeight()), 0.0, 1.0);
		double yaw = Math.toRadians(player.getYaw());
		// How far to the attacker's right of the target's middle the weapon came in
		double across = (at.x - target.getX()) * -Math.cos(yaw) + (at.z - target.getZ()) * -Math.sin(yaw);
		float side = (float) MathHelper.clamp(across / Math.max(0.1, target.getWidth() * 0.5), -1.0, 1.0);
		ClientPlayNetworking.send(new StrikePayload(target.getId(), thrust, speed, height, side, turn, drop));
		// The game's own mark by the crosshair shows when the weapon is ready again
		player.resetLastAttackedTicks();
	}

	/**
	 * How the weapon is held in the first-person view: brought up towards the middle while the attack button is
	 * held, trailing a little behind the turn of the view and leaning into it, so that the swing is seen.
	 */
	public static void pose(MatrixStack matrices, float tickDelta) {
		float up = MathHelper.lerp(tickDelta, prevRaised, raised);
		if (up < 0.01f) {
			return;
		}
		float turn = MathHelper.clamp(MathHelper.lerp(tickDelta, prevLeanTurn, leanTurn), -25f, 25f);
		float drop = MathHelper.clamp(MathHelper.lerp(tickDelta, prevLeanDrop, leanDrop), -25f, 25f);
		matrices.translate(-0.16f * up - turn * 0.012f, 0.1f * up + drop * 0.01f, -0.06f * up);
		matrices.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(turn * 2.4f));
		matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(-18f * up + drop * 1.5f));
	}

	/** A mark under the crosshair for the swing in hand: the longer, the harder it would land. */
	public static void render(DrawContext context, RenderTickCounter tickCounter) {
		MinecraftClient client = MinecraftClient.getInstance();
		if (!held || power <= 0.01f || client.options.hudHidden || weapon(client.player) == null) {
			return;
		}
		int x = context.getScaledWindowWidth() / 2;
		int y = context.getScaledWindowHeight() / 2 + 9;
		int half = Math.round(4 + 10 * Math.min(1.5f, power));
		int colour = power >= 1f ? 0xE0E04030 : power >= 0.7f ? 0xE0E0C040 : 0xC0E0E0E0;
		context.fill(x - half, y, x + half, y + 2, colour);
	}
}
