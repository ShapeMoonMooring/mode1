package dev.golfgti.client.render;

import dev.golfgti.village.Body;
import dev.golfgti.village.BodyChoice;
import dev.golfgti.village.InteractionMotion;
import dev.golfgti.village.FolkPose;
import dev.golfgti.village.FolkRig;
import dev.golfgti.village.FolkActs;
import dev.golfgti.village.Intimacy;
import dev.golfgti.village.Kink;
import dev.golfgti.village.Taste;
import dev.golfgti.village.Pace;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.option.Perspective;
import net.minecraft.client.render.entity.model.BipedEntityModel;
import net.minecraft.client.render.entity.model.EntityModel;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.RotationAxis;

/**
 * How a player or a villager is drawn in each pose of {@link Intimacy}. A villager, and a player undressed for a
 * scene, whose body is a villager's, is posed on the joints of {@link FolkRig} as {@link FolkPose} has it; a player
 * in her own clothes, in a kiss, hand in hand or asleep, has what a body without joints can do. The dancers have
 * joints of their own and are posed in DancerModel.
 */
public final class LovePose {
	/** Entities the local player is kept from being pushed about by, while they are in a pose. */
	private static final Map<Entity, Boolean> GHOSTS = new WeakHashMap<>();
	private static Perspective before;
	/** How long one pose takes to pass into the next, in ticks. */
	private static final float BLEND = 14f;
	/** How far a player in her clothes leans to a kiss, in degrees, to meet a mouth of the jointed figures, and the turn of the arm of one holding a hand. */
	private static final float KISS_LEAN = 4.3f, HAND_ROLL = 0.14f;

	private static final Map<Entity, InteractionMotion.Blend> CLOTHED = new WeakHashMap<>();
	private static final Map<Entity, InteractionMotion.Blend> HELD = new WeakHashMap<>();

	private LovePose() {
	}

	/** The time both of a pair move to, so that they move together. */
	public static float time(Entity entity, float tickDelta) {
		return entity.getWorld().getTime() % 24000 + tickDelta;
	}

	/** One to and fro of the hips, -1 to 1: not quite the same each time, as no two are. */
	public static float beat(float time) {
		return Pace.beat(time);
	}

	/**
	 * How one in a pose is moving and held at a moment: the time it keeps, the stroke of its hips (quickening and deepening
	 * as the last act builds to its end), and, if it is the one the act brings to the end, how tensed and how shuddering.
	 */
	public record Moment(float time, float beat, float tension, float shudder) {
	}

	public static Moment moment(Entity entity, float tickDelta) {
		float time = time(entity, tickDelta);
		int code = entity.getAttachedOrElse(Intimacy.CLIMAX, 0);
		if (code == 0) {
			return new Moment(time, Pace.beat(time), 0f, 0f);
		}
		long now = entity.getWorld().getTime();
		int rise = Pace.rise(code);
		float tau = now - Pace.start(code, now) + tickDelta;
		boolean self = Pace.self(code);
		return new Moment(time, Pace.stroke(time, tau, rise), self ? Pace.tension(tau, rise) : 0f, self ? Pace.shudder(tau, rise) : 0f);
	}

	/** Whether this one is drawn on joints: a villager, or a player whose body is one's. */
	private static boolean jointed(LivingEntity entity, EntityModel<?> model) {
		return model instanceof CitizenModel || entity instanceof PlayerEntity && Intimacy.undressed(entity);
	}

	/** How big a body is drawn: a player as a man, a villager as CitizenRenderer has it. */
	public static float scaleOf(LivingEntity entity) {
		return Intimacy.size(entity);
	}

	static LivingEntity partner(LivingEntity entity) {
		int id = entity.getAttachedOrElse(Intimacy.PARTNER, -1);
		if (id == -1 || entity.isBaby()) return null;
		Entity other = entity.getWorld().getEntityById(id);
		return other instanceof LivingEntity actor && !actor.isBaby() && actor.isAlive()
				&& actor.getAttachedOrElse(Intimacy.PARTNER, -1) == entity.getId() ? actor : null;
	}

	static InteractionMotion.Sample sample(LivingEntity entity, float age) {
		return InteractionMotion.sample(entity.getUuid().hashCode() ^ entity.getAttachedOrElse(Intimacy.STYLE, 0), Intimacy.pose(entity), age);
	}

	static float gaze(LivingEntity entity, LivingEntity partner, float fallback) {
		if (partner == null) return fallback;
		double x = partner.getX() - entity.getX(), z = partner.getZ() - entity.getZ();
		if (x * x + z * z < 0.01) return fallback;
		float heading = Intimacy.heading(entity);
		if (Float.isNaN(heading)) heading = entity.bodyYaw;
		float angle = MathHelper.wrapDegrees((float) Math.toDegrees(Math.atan2(-x, z)) - heading);
		return Math.abs(angle) > 110f ? fallback : MathHelper.clamp(angle, -42f, 42f) * MathHelper.RADIANS_PER_DEGREE;
	}

	/**
	 * The joints of one in a pose, this size, at this moment: the pose it is in passing from the one it was in. Its own
	 * breath and beat are the pair's, so that the two keep time.
	 */
	public static float[] rig(LivingEntity entity, float scale, float animationProgress) {
		Moment moment = moment(entity, animationProgress - MathHelper.floor(animationProgress));
		float age = entity.age + (animationProgress - MathHelper.floor(animationProgress));
		int pose = Intimacy.pose(entity);
		float[] to = FolkActs.tensed(FolkPose.rig(pose, moment.beat(), scale), pose, moment.tension(), moment.shudder());
		int tied = entity.getAttachedOrElse(Intimacy.TIED, 0);
		int gear = entity.getAttachedOrElse(Kink.GEAR, 0);
		LivingEntity other = partner(entity);
		float peer = other == null ? scale : scaleOf(other);
		float width = entity instanceof PlayerEntity player ? BodyChoice.body(player, Intimacy.man(player)).trunk() : Body.of(entity).trunk();
		float yaw = gaze(entity, other, to[FolkRig.HEAD_Y]);
		InteractionMotion.animate(to, pose, sample(entity, age), width, yaw, (scale - peer) * 1.6f, tied == 0);
		if (tied == 0 && (pose == Intimacy.HAND_RIGHT || pose == Intimacy.HAND_LEFT)) {
			InteractionMotion.joinHands(to, pose - Intimacy.HAND_RIGHT, scale, peer, moment.beat());
		}
		if (tied >= 2 && !Intimacy.lying(pose)) {
			// On the cross the arms are out and up in an X; in the stocks they are held forward
			for (int side = 0; side < 2; side++) {
				float sign = side == 0 ? 1f : -1f;
				to[FolkRig.arm(side, FolkRig.PITCH)] = tied == 2 ? -2.7f : -1.4f;
				to[FolkRig.arm(side, FolkRig.BEND)] = -0.05f;
				to[FolkRig.arm(side, FolkRig.YAW)] = 0f;
				to[FolkRig.arm(side, FolkRig.ROLL)] = sign * (tied == 2 ? 0.7f : 0.12f);
			}
		}
		int rough = entity.getAttachedOrElse(Kink.ROUGH, 0);
		if (rough > 0) {
			// Hair pulled throws the head back, a slap turns it, a hand at the throat lifts the chin
			to[FolkRig.HEAD_P] = rough == Taste.HAIR + 1 ? -0.7f : rough == Taste.CHOKE + 1 ? -0.5f : to[FolkRig.HEAD_P];
			to[FolkRig.HEAD_Y] = rough == Taste.SLAP + 1 ? 0.8f : to[FolkRig.HEAD_Y];
		}
		if (Intimacy.tied(entity) && Intimacy.lying(pose)) {
			// Tied to the bed: the arms are stretched out over the head
			for (int side = 0; side < 2; side++) {
				to[FolkRig.arm(side, FolkRig.PITCH)] = -3.0f;
				to[FolkRig.arm(side, FolkRig.BEND)] = -0.05f;
				to[FolkRig.arm(side, FolkRig.YAW)] = 0f;
				to[FolkRig.arm(side, FolkRig.ROLL)] = (side == 0 ? 1f : -1f) * 0.15f;
			}
		}
		int state = pose | tied << 8 | gear << 12;
		return HELD.computeIfAbsent(entity, key -> new InteractionMotion.Blend()).apply(state, to, age, BLEND);
	}

	/** Called with the creature's own turn already applied. */
	public static void transform(LivingEntity entity, EntityModel<?> model, MatrixStack matrices, float bodyYaw, float tickDelta) {
		int pose = Intimacy.pose(entity);
		if (pose == 0) {
			HELD.remove(entity);
			CLOTHED.remove(entity);
		}
		if (pose == 0 || !(model instanceof BipedEntityModel<?>)) {
			return;
		}
		float heading = Intimacy.heading(entity);
		if (!Float.isNaN(heading)) {
			// A player looking about turns; its figure stays as the scene has it
			matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(bodyYaw - heading));
		}
		if (jointed(entity, model)) {
			float[] rig = rig(entity, scaleOf(entity), tickDelta);
			matrices.translate(0f, rig[FolkRig.LIFT_Y], rig[FolkRig.LIFT_Z]);
			if (rig[FolkRig.TILT] != 0f) {
				matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(rig[FolkRig.TILT]));
			}
			return;
		}
		switch (pose) {
			case Intimacy.KISS -> {
				// Bowed from the hips to where the others' mouths are
				matrices.translate(0f, 0.7f, 0f);
				matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(-KISS_LEAN));
				matrices.translate(0f, -0.7f, 0f);
			}
			case Intimacy.ASLEEP -> {
				// On its back, its hips where it stood
				matrices.translate(0f, 0.13f, -0.7f);
				matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(90f));
			}
			default -> {
			}
		}
	}

	/** Called once the model is posed: what a body without joints can do, and the head of one that has a body of its own. */
	public static void pose(BipedEntityModel<?> model, LivingEntity entity, float animationProgress) {
		int pose = Intimacy.pose(entity);
		if (pose == 0 || model instanceof CitizenModel) {
			return;
		}
		if (entity instanceof PlayerEntity && Intimacy.undressed(entity)) {
			float[] head = FolkRig.joint(rig(entity, scaleOf(entity), animationProgress), FolkRig.HEAD);
			model.head.pivotX = head[0];
			model.head.pivotY = head[1];
			model.head.pivotZ = head[2];
			model.head.pitch = head[3];
			model.head.yaw = head[4];
			model.head.roll = head[5];
			model.hat.copyTransform(model.head);
			return;
		}
		float beat = beat(time(entity, animationProgress - MathHelper.floor(animationProgress)));
		model.rightArm.yaw = 0f;
		model.leftArm.yaw = 0f;
		model.rightArm.roll = 0f;
		model.leftArm.roll = 0f;
		model.rightLeg.pitch = 0f;
		model.leftLeg.pitch = 0f;
		model.rightLeg.yaw = 0f;
		model.leftLeg.yaw = 0f;
		model.rightLeg.roll = 0f;
		model.leftLeg.roll = 0f;
		switch (pose) {
			case Intimacy.KISS -> {
				// Arms about each other, heads together
				model.rightArm.pitch = -1.25f;
				model.leftArm.pitch = -1.25f;
				model.rightArm.yaw = -0.45f;
				model.leftArm.yaw = 0.45f;
				model.head.pitch = 0.12f + 0.04f * beat;
				model.head.yaw = 0.22f;
			}
			case Intimacy.HAND_RIGHT -> {
				model.rightArm.pitch = -0.1f;
				model.rightArm.roll = HAND_ROLL;
				model.head.yaw = 0.35f;
			}
			case Intimacy.HAND_LEFT -> {
				model.leftArm.pitch = -0.1f;
				model.leftArm.roll = -HAND_ROLL;
				model.head.yaw = -0.35f;
			}
			case Intimacy.ASLEEP -> {
				model.rightArm.pitch = 0f;
				model.leftArm.pitch = 0f;
				model.head.pitch = 0f;
				model.head.yaw = 0.5f;
			}
			default -> {
			}
		}
		LivingEntity other = partner(entity);
		InteractionMotion.Sample motion = sample(entity, animationProgress);
		if (pose != Intimacy.ASLEEP) {
			model.head.yaw = MathHelper.lerp(0.55f - motion.glance() * 0.35f, model.head.yaw, gaze(entity, other, model.head.yaw));
			if (other != null) model.head.pitch += (scaleOf(entity) - scaleOf(other)) * 1.3f;
		}
		model.head.roll += motion.tilt();
		model.head.pitch -= motion.breath() * 0.014f;
		if (pose == Intimacy.HAND_LEFT || pose == Intimacy.HAND_RIGHT) {
			var arm = pose == Intimacy.HAND_RIGHT ? model.rightArm : model.leftArm;
			arm.pitch -= beat * 0.055f;
		}
		float[] target = {model.head.pitch, model.head.yaw, model.head.roll, model.rightArm.pitch, model.rightArm.yaw,
				model.rightArm.roll, model.leftArm.pitch, model.leftArm.yaw, model.leftArm.roll};
		float[] blended = CLOTHED.computeIfAbsent(entity, key -> new InteractionMotion.Blend()).apply(pose, target, animationProgress, BLEND);
		model.head.setAngles(blended[0], blended[1], blended[2]);
		model.rightArm.setAngles(blended[3], blended[4], blended[5]);
		model.leftArm.setAngles(blended[6], blended[7], blended[8]);
		model.hat.copyTransform(model.head);
	}

	/**
	 * Before the game has had the tick's keys: the use key, in a scene whose course is the player's to set, asks how
	 * to go on and is not passed on to whoever is under the crosshair.
	 */
	public static void early(MinecraftClient client) {
		if (client.player == null || client.currentScreen != null || !Intimacy.choosing(client.player)) {
			return;
		}
		boolean asked = false;
		while (client.options.useKey.wasPressed()) {
			asked = true;
		}
		if (asked) {
			client.setScreen(dev.golfgti.client.PlayClient.active(client.player) ? new dev.golfgti.client.PlayScreen() : new dev.golfgti.client.PositionScreen());
		}
	}

	/**
	 * Each tick: a player in a pose sees it from outside, and whoever is in one with it does not shove it about
	 * (the two often stand in the same place, and the game would push them apart).
	 */
	public static void tick(MinecraftClient client) {
		if (client.world == null || client.player == null) {
			GHOSTS.clear();
			before = null;
			return;
		}
		boolean posed = Intimacy.pose(client.player) != 0;
		if (posed && before == null) {
			before = client.options.getPerspective();
			if (before == Perspective.FIRST_PERSON) {
				client.options.setPerspective(Perspective.THIRD_PERSON_BACK);
			}
		} else if (!posed && before != null) {
			client.options.setPerspective(before);
			before = null;
		}
		GHOSTS.keySet().removeIf(entity -> {
			if (entity.isRemoved() || Intimacy.pose(entity) == 0) {
				entity.noClip = false;
				return true;
			}
			return false;
		});
		if (posed) {
			for (Entity entity : client.world.getOtherEntities(client.player, client.player.getBoundingBox().expand(3), each -> Intimacy.pose(each) != 0)) {
				entity.noClip = true;
				GHOSTS.put(entity, Boolean.TRUE);
			}
		}
	}
}
