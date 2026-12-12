package dev.golfgti.client.render;

import java.util.Map;
import java.util.WeakHashMap;

import dev.golfgti.client.GearLever;
import dev.golfgti.entity.GolfEntity;
import dev.golfgti.tuning.Tuning;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.model.ModelPart;
import net.minecraft.client.render.entity.model.BipedEntityModel;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.math.MathHelper;
import org.joml.Vector3f;

/**
 * Poses the figures of players aboard a vehicle: they climb in and settle, the driver holds the wheel (or the
 * handlebars, or a dozer's levers), reaches for the gear lever and the handbrake and works the pedals; passengers sit
 * with their hands in their laps. Hands and feet are aimed at the controls of the vehicle's own mesh, so every
 * vehicle is covered by what it is fitted with. Runs on the render thread.
 */
public final class RiderPose {
	private static final float SCALE = 0.85f;
	/** Height of a seat cushion above the point its occupant is attached to. */
	private static final float CUSHION = 0.13f;
	/** A pixel of the player model in blocks, and the model height of the soles. */
	private static final float PIXEL = 0.0625f * 0.9375f;
	private static final float SOLES = 24.016f;
	/** Shoulder to palm and hip to sole, in model pixels. */
	private static final float ARM = 9.5f;
	private static final float LEG = 12f;
	/** How long a gear change keeps the hand on the lever and the foot on the clutch, in ticks. */
	private static final float SHIFT_TICKS = 10f;
	private static final float PARK_TICKS = 12f;
	/** As far as the hands go round with the steering wheel before they let it slide through, in degrees. */
	private static final float HAND_TURN = 60f;
	private static final float EYE_SET_BACK = 0.2f;

	/** How a figure is fitted into a seat: cushion height, where it meets the seat, its size and its squash. */
	public record Figure(float cushion, float contact, float size, float squash) {
	}

	/** What a mesh has for hands and feet, in the frames of the parts' own pivots. */
	private static final class Controls {
		boolean wheel;
		float rim;
		float[] gripLeft;
		float[] gripRight;
		boolean lever;
		float[] parkGrip;
		float[] throttle;
		float[] brake;
		float[] clutch;
	}

	private static final class State {
		GolfEntity car;
		float time;
		int gear;
		boolean parked;
		float shifted = -1000f;
		float pulled = -1000f;
		float onLever;
		float onPark;
	}

	private static final Map<CarMesh.Model, Controls> CONTROLS = new WeakHashMap<>();
	private static final Map<LivingEntity, State> STATES = new WeakHashMap<>();
	private static final Vector3f TARGET = new Vector3f();
	private static final Vector3f OTHER = new Vector3f();

	// The seat being posed
	private static float seatX;
	private static float seatZ;
	private static float floorY;
	private static float unit;
	private static float rise;
	private static float contactPixels;

	private RiderPose() {
	}

	public static Figure figure(GolfEntity car, Entity entity, int index) {
		float cushion = (float) car.seat(index)[1] + CUSHION;
		// Where the figure meets the seat; monsters claim to sit lower than their legs allow
		float contact = (float) entity.getVehicleAttachmentPos(car).y;
		if (contact > 0.65f && contact < 0.75f) {
			contact = 0.6f;
		}
		if (!(entity instanceof LivingEntity)) {
			return new Figure(cushion, contact, 1f, 1f);
		}
		// Small enough to clear the headlining, and squashed under a roof that has come down
		float above = Math.max(0.2f, entity.getHeight() * 1.04f - contact);
		float size = Math.min(SCALE, (car.spec.headroom - cushion) / above);
		float squash = MathHelper.clamp(1f - GolfEntity.ROOF_CRUSH * car.getZoneDamage(GolfEntity.Z_ROOF) / (above * size), 0.4f, 1f);
		return new Figure(cushion, contact, size, squash);
	}

	/** Undoes what a pose here leaves on a model that the vanilla pose does not set. */
	public static void reset(BipedEntityModel<?> model) {
		model.head.pivotZ = 0f;
		model.body.pivotZ = 0f;
		model.rightArm.yScale = 1f;
		model.leftArm.yScale = 1f;
		model.rightLeg.yScale = 1f;
		model.leftLeg.yScale = 1f;
	}

	public static void apply(BipedEntityModel<?> model, LivingEntity entity, float progress) {
		if (!(entity instanceof PlayerEntity) || !(entity.getVehicle() instanceof GolfEntity car)) {
			return;
		}
		int index = car.getPassengerList().indexOf(entity);
		CarMesh.Model mesh = CarMesh.model(car.spec.id);
		if (index < 0 || index >= car.spec.seats.length || mesh == null) {
			return;
		}
		float tickDelta = MathHelper.clamp(progress - entity.age, 0f, 1f);
		Controls controls = CONTROLS.computeIfAbsent(mesh, RiderPose::measure);
		Figure figure = figure(car, entity, index);
		double[] seat = car.seat(index);
		seatX = (float) seat[0];
		seatZ = (float) seat[2] - setBack(entity);
		// The mesh is let down on lowered springs; the figure is not
		floorY = figure.cushion() + Tuning.rideDrop(car.spec, car.getMods());
		unit = PIXEL * figure.size();
		rise = figure.size() * figure.squash();
		contactPixels = figure.contact() / PIXEL;

		boolean driver = index == 0;
		boolean bike = car.spec.bike;
		// Hands that are busy with something else are left to it
		boolean busy = entity.handSwingProgress > 0f || entity.isUsingItem();
		// From standing at the door to sitting: 0 to 1, ducking under the roof on the way
		float settled = MathHelper.clamp(car.boardedFor(entity, tickDelta) / GolfEntity.SETTLE_TICKS, 0f, 1f);
		float ease = settled * settled * (3f - 2f * settled);

		float lean = bike ? (driver ? 0.42f : 0.22f) : driver && controls.wheel ? 0.1f : 0f;
		lean(model, lean * ease + 0.3f * MathHelper.sin(MathHelper.PI * settled));

		// Seated, with the legs sloping down into the footwell rather than splayed as on a horse
		seat(model.rightLeg, bike ? -0.3f : -1.25f, 0.06f, bike ? 0.16f : 0f);
		seat(model.leftLeg, bike ? -0.3f : -1.25f, -0.06f, bike ? -0.16f : 0f);
		if (!busy) {
			// Hands in the lap, or about the rider in front
			seat(model.rightArm, bike ? -1.15f : -0.8f, bike ? 0.1f : -0.2f, 0f);
			seat(model.leftArm, bike ? -1.15f : -0.8f, bike ? -0.1f : 0.2f, 0f);
		}
		if (driver) {
			drive(model, entity, car, mesh, controls, progress, tickDelta, busy);
		}
		if (ease < 1f) {
			for (ModelPart limb : new ModelPart[] {model.rightLeg, model.leftLeg, model.rightArm, model.leftArm}) {
				if (busy && (limb == model.rightArm || limb == model.leftArm)) {
					continue;
				}
				limb.pitch *= ease;
				limb.yaw *= ease;
				limb.roll *= ease;
				limb.yScale = MathHelper.lerp(ease, 1f, limb.yScale);
			}
		}
		model.hat.copyTransform(model.head);
		if (seenFromWithin(entity)) {
			// The eye is inside the head
			model.head.visible = false;
			model.hat.visible = false;
		}
	}

	/**
	 * Whether this is the player whose eyes the game looks out of, aboard a vehicle: their figure is drawn so that
	 * they see their hands and legs, but without its head. A door mirror shows them whole.
	 */
	/**
	 * How far back a figure that is looked out of sits, so that the eye is where its eyes are rather than in the
	 * middle of its head, and looking down shows the lap and the controls rather than the chest.
	 */
	public static float setBack(Entity entity) {
		return seenFromWithin(entity) ? EYE_SET_BACK : 0f;
	}

	public static boolean seenFromWithin(Entity entity) {
		MinecraftClient client = MinecraftClient.getInstance();
		return entity instanceof PlayerEntity && entity == client.getCameraEntity() && entity.getVehicle() instanceof GolfEntity
				&& client.options.getPerspective().isFirstPerson() && !MirrorRenderer.isRendering();
	}

	private static void drive(BipedEntityModel<?> model, LivingEntity entity, GolfEntity car, CarMesh.Model mesh, Controls controls, float now, float tickDelta,
			boolean busy) {
		CabinState cabin = GolfRenderer.cabin(car);
		State state = STATES.computeIfAbsent(entity, key -> new State());
		boolean parked = car.hasSwitch(GolfEntity.F_HANDBRAKE);
		if (state.car != car) {
			state.car = car;
			state.time = now;
			state.gear = car.getGear();
			state.parked = parked;
			state.onLever = 0f;
			state.onPark = 0f;
		}
		float dt = MathHelper.clamp(now - state.time, 0f, 4f);
		state.time = now;
		if (state.gear != car.getGear()) {
			state.gear = car.getGear();
			state.shifted = now;
		}
		if (state.parked != parked) {
			state.parked = parked;
			state.pulled = now;
		}
		float sinceShift = now - state.shifted;
		// The clutch goes down for a gear change, and for as long as the driver holds it down
		float declutch = Math.max(1f - car.clutch, sinceShift >= 0f && sinceShift < SHIFT_TICKS ? MathHelper.sin(MathHelper.PI * sinceShift / SHIFT_TICKS) : 0f);
		boolean shifting = controls.lever && (sinceShift >= 0f && sinceShift < SHIFT_TICKS + 2f || GearLever.isHeld(car) || 1f - car.clutch > 0.25f);
		// Seen from within, the shoulders are further from the controls
		float armReach = seenFromWithin(entity) ? 1.6f : 1.3f;
		boolean pulling = controls.parkGrip != null && now - state.pulled >= 0f && now - state.pulled < PARK_TICKS;
		state.onLever = CabinState.approach(state.onLever, shifting && !pulling ? 1f : 0f, 0.5f, dt);
		state.onPark = CabinState.approach(state.onPark, pulling ? 1f : 0f, 0.5f, dt);

		float throttle = cabin != null ? cabin.throttle : MathHelper.clamp(car.getThrottle(), 0f, 1f);
		float brake = cabin != null ? cabin.brake : car.hasDriveFlag(GolfEntity.D_BRAKE) ? 1f : 0f;
		float handbrake = cabin != null ? cabin.handbrake : parked ? 1f : 0f;

		// Feet: the right one goes between throttle and brake, the left one works the clutch or rests beside it
		if (controls.brake != null) {
			hinged(mesh, controls.brake, "pedal_brake_pivot", -CabinParts.BRAKE_PEDAL_TRAVEL * brake, TARGET);
			if (controls.throttle != null) {
				hinged(mesh, controls.throttle, "pedal_throttle_pivot", CabinParts.THROTTLE_PEDAL_TRAVEL * throttle, OTHER);
				TARGET.lerp(OTHER, 1f - brake);
			}
			reach(model.rightLeg, TARGET, LEG, 0.85f, 1.25f);
			if (controls.clutch != null) {
				hinged(mesh, controls.clutch, "pedal_clutch_pivot", -CabinParts.BRAKE_PEDAL_TRAVEL * 1.4f * declutch, TARGET);
				// Off the pedal, the foot is drawn back from it
				TARGET.z -= 0.07f * (1f - declutch);
			} else {
				// No clutch pedal: a footrest opposite the brake
				hinged(mesh, controls.brake, "pedal_brake_pivot", 0f, TARGET);
				TARGET.x = 2f * seatX - TARGET.x;
			}
			reach(model.leftLeg, TARGET, LEG, 0.85f, 1.25f);
		}

		// Hands
		float[] lever = anchor(mesh, "gear_pivot");
		boolean rightShifts = lever[0] <= seatX;
		ModelPart shiftArm = rightShifts ? model.rightArm : model.leftArm;
		ModelPart otherArm = rightShifts ? model.leftArm : model.rightArm;
		boolean haveShift = false;
		boolean haveOther = false;
		if (controls.wheel) {
			float[] column = anchor(mesh, "steering");
			float tilt = anchor(mesh, "steering_tilt")[0];
			float turn;
			float[] left;
			float[] right;
			if (controls.gripLeft != null) {
				// Handlebars turn with the fork, and the hands with them
				turn = -car.getWheelAngle(tickDelta);
				left = controls.gripLeft;
				right = controls.gripRight;
			} else {
				float wheel = -MathHelper.lerp(tickDelta, car.prevSteer, car.getSteer()) * 130f;
				turn = HAND_TURN * (float) Math.tanh(wheel / HAND_TURN);
				left = new float[] {0.94f * controls.rim, 0.34f * controls.rim, 0f};
				right = new float[] {-0.94f * controls.rim, 0.34f * controls.rim, 0f};
			}
			turned(rightShifts ? right : left, column, tilt, turn, TARGET);
			haveShift = true;
			turned(rightShifts ? left : right, column, tilt, turn, OTHER);
			haveOther = true;
		} else if (controls.parkGrip != null) {
			// Levers either side of the seat: one hand on each
			hinged(mesh, controls.parkGrip, "handbrake_pivot", -(CabinParts.HANDBRAKE_REST + CabinParts.HANDBRAKE_TRAVEL * handbrake), OTHER);
			haveOther = true;
		}
		if (controls.lever) {
			float length = anchor(mesh, "gear_len")[0];
			OTHER_KNOB.set(lever[0] + (cabin != null ? cabin.leverX : 0f), lever[1] + 0.95f * length, lever[2] + (cabin != null ? cabin.leverZ : 0f));
			if (!haveShift) {
				TARGET.set(OTHER_KNOB);
				haveShift = true;
			} else {
				TARGET.lerp(OTHER_KNOB, smooth(state.onLever));
			}
		}
		if (controls.wheel && controls.parkGrip != null && state.onPark > 0.001f) {
			hinged(mesh, controls.parkGrip, "handbrake_pivot", -(CabinParts.HANDBRAKE_REST + CabinParts.HANDBRAKE_TRAVEL * handbrake), OTHER_KNOB);
			TARGET.lerp(OTHER_KNOB, smooth(state.onPark));
		}
		if (haveShift && !busy) {
			reach(shiftArm, TARGET, ARM, 0.8f, armReach);
		}
		if (haveOther) {
			reach(otherArm, OTHER, ARM, 0.8f, armReach);
		}
	}

	private static final Vector3f OTHER_KNOB = new Vector3f();

	private static float smooth(float t) {
		return t * t * (3f - 2f * t);
	}

	private static float[] anchor(CarMesh.Model mesh, String name) {
		float[] value = mesh.anchors.get(name);
		return value != null ? value : new float[] {0, 0, 0};
	}

	private static void seat(ModelPart limb, float pitch, float yaw, float roll) {
		limb.pitch = pitch;
		limb.yaw = yaw;
		limb.roll = roll;
	}

	/** Leans the trunk forward about the hips, taking head and shoulders with it. */
	private static void lean(BipedEntityModel<?> model, float angle) {
		float sin = MathHelper.sin(angle);
		float cos = MathHelper.cos(angle);
		model.body.pitch = angle;
		model.body.pivotY = 12f - 12f * cos;
		model.body.pivotZ = -12f * sin;
		model.head.pivotY = model.body.pivotY;
		model.head.pivotZ = model.body.pivotZ;
		for (ModelPart arm : new ModelPart[] {model.rightArm, model.leftArm}) {
			arm.pivotY = 12f - 10f * cos;
			arm.pivotZ = -10f * sin;
		}
	}

	/** A point of a part hinged across the car, as the cockpit draws it, in the frame of the body. */
	private static void hinged(CarMesh.Model mesh, float[] local, String pivotName, float degrees, Vector3f out) {
		float[] pivot = anchor(mesh, pivotName);
		float angle = degrees * MathHelper.RADIANS_PER_DEGREE;
		float sin = MathHelper.sin(angle);
		float cos = MathHelper.cos(angle);
		out.set(pivot[0] + local[0], pivot[1] + local[1] * cos - local[2] * sin, pivot[2] + local[1] * sin + local[2] * cos);
	}

	/** A point of the steering wheel or handlebars, turned and tilted as they are drawn, in the frame of the body. */
	private static void turned(float[] local, float[] column, float tiltDegrees, float turnDegrees, Vector3f out) {
		float turn = turnDegrees * MathHelper.RADIANS_PER_DEGREE;
		float tilt = tiltDegrees * MathHelper.RADIANS_PER_DEGREE;
		float x = local[0] * MathHelper.cos(turn) - local[1] * MathHelper.sin(turn);
		float y = local[0] * MathHelper.sin(turn) + local[1] * MathHelper.cos(turn);
		out.set(column[0] + x, column[1] + y * MathHelper.cos(tilt) - local[2] * MathHelper.sin(tilt), column[2] + y * MathHelper.sin(tilt) + local[2] * MathHelper.cos(tilt));
	}

	/**
	 * Points a limb from its joint at a place in the body frame of the car, and lets it give a little so that hand
	 * or foot comes to rest there: the figure has neither elbows nor knees to do it with.
	 */
	private static void reach(ModelPart limb, Vector3f target, float length, float shortest, float longest) {
		float x = (target.x - seatX) / unit - limb.pivotX;
		float y = SOLES - ((target.y - floorY) / rise / PIXEL + contactPixels) - limb.pivotY;
		float z = -(target.z - seatZ) / unit - limb.pivotZ;
		float distance = MathHelper.sqrt(x * x + y * y + z * z);
		if (distance < 0.001f) {
			return;
		}
		// A limb hangs down its own y axis; pitch swings it forward and up, yaw then turns it about the upright
		limb.pitch = -(float) Math.acos(MathHelper.clamp(y / distance, -1f, 1f));
		limb.yaw = x * x + z * z > 0.0001f ? (float) MathHelper.atan2(-x, -z) : 0f;
		limb.roll = 0f;
		limb.yScale = MathHelper.clamp(distance / length, shortest, longest);
	}

	private static Controls measure(CarMesh.Model mesh) {
		Controls controls = new Controls();
		float[] steering = mesh.parts.get("steering");
		if (steering != null) {
			controls.wheel = true;
			float[] bounds = bounds(steering);
			controls.rim = 0.93f * Math.max(bounds[3], -bounds[0]);
			// Handlebars reach back from the steering head to their grips; a steering wheel is flat
			if (bounds[5] - bounds[2] > 0.3f) {
				controls.gripLeft = end(steering, 0, 1f, 0.1f);
				controls.gripRight = end(steering, 0, -1f, 0.1f);
			}
		}
		controls.lever = mesh.parts.containsKey("gear_lever");
		controls.parkGrip = mesh.parts.containsKey("handbrake") ? end(mesh.parts.get("handbrake"), 2, 1f, 0.2f) : null;
		controls.throttle = pad(mesh.parts.get("pedal_throttle"));
		controls.brake = pad(mesh.parts.get("pedal_brake"));
		controls.clutch = pad(mesh.parts.get("pedal_clutch"));
		return controls;
	}

	/** Where the foot goes on a pedal: the end away from its hinge, or the middle of a peg. */
	private static float[] pad(float[] part) {
		if (part == null) {
			return null;
		}
		float[] bounds = bounds(part);
		if (bounds[4] - bounds[1] < 0.1f) {
			return end(part, 1, 1f, 1f);
		}
		return end(part, 1, -bounds[1] > bounds[4] ? -1f : 1f, 0.25f);
	}

	private static float[] bounds(float[] part) {
		float[] bounds = {Float.MAX_VALUE, Float.MAX_VALUE, Float.MAX_VALUE, -Float.MAX_VALUE, -Float.MAX_VALUE, -Float.MAX_VALUE};
		for (int quad = 0; quad + CarMesh.QUAD_FLOATS <= part.length; quad += CarMesh.QUAD_FLOATS) {
			for (int corner = 0; corner < 4; corner++) {
				for (int axis = 0; axis < 3; axis++) {
					float value = part[quad + corner * 5 + axis];
					bounds[axis] = Math.min(bounds[axis], value);
					bounds[axis + 3] = Math.max(bounds[axis + 3], value);
				}
			}
		}
		return bounds;
	}

	/** The middle of the share of a part that lies furthest out along an axis. */
	private static float[] end(float[] part, int axis, float sign, float share) {
		float[] bounds = bounds(part);
		float extent = bounds[axis + 3] - bounds[axis];
		float edge = sign > 0f ? bounds[axis + 3] - extent * share : bounds[axis] + extent * share;
		float[] sum = new float[3];
		int count = 0;
		for (int quad = 0; quad + CarMesh.QUAD_FLOATS <= part.length; quad += CarMesh.QUAD_FLOATS) {
			for (int corner = 0; corner < 4; corner++) {
				int at = quad + corner * 5;
				if ((part[at + axis] - edge) * sign >= -0.0001f) {
					sum[0] += part[at];
					sum[1] += part[at + 1];
					sum[2] += part[at + 2];
					count++;
				}
			}
		}
		return count == 0 ? sum : new float[] {sum[0] / count, sum[1] / count, sum[2] / count};
	}
}
