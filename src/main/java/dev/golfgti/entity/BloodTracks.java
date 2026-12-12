package dev.golfgti.entity;

import dev.golfgti.net.BloodTrackPayload;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.registry.RegistryWrapper;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.MathHelper;
import net.minecraft.world.PersistentState;

/**
 * The tread that bloodied tyres print on the road. The server lays the prints and keeps them with the world, so that
 * everyone sees the same ones, also those who were not there or have been away; they last ten minutes, and rain
 * washes them off in a quarter of that.
 */
public final class BloodTracks extends PersistentState {
	/** A stretch of print under one wheel: its two ends, its height, how far along the tread it begins, how heavy it is and when it was laid. */
	public record Segment(float x0, float z0, float x1, float z1, float y, float along, float strength, long born) {
		public Segment aged(long ticks) {
			return new Segment(this.x0, this.z0, this.x1, this.z1, this.y, this.along, this.strength, this.born - ticks);
		}

		/** What it is printed in. Ruts are kept with the blood: their strength is counted upwards from twice their kind. */
		public int kind() {
			return (int) (this.strength / 2f);
		}

		/** How heavy it is, 0 to 1, whatever it is printed in. */
		public float weight() {
			return this.strength - 2f * kind();
		}
	}

	public static final int LIFETIME = 12000;
	/** Every second of rain ages the prints by as much as this many ticks more. */
	public static final int RAIN_AGEING = 60;
	private static final int LIMIT = 9000;
	/** What a wheel can leave its tread in besides blood. */
	public static final int MUD = 1;
	public static final int SNOW = 2;
	public static final int SAND = 3;
	/** A rut is laid in stretches of this many blocks, so that a long drive does not crowd everything else out. */
	static final double RUT_STRETCH = 0.75;
	private static final int PACKET = 400;
	private static final Type<BloodTracks> TYPE = new Type<>(BloodTracks::new, BloodTracks::read, null);

	/** Where a wheel last printed, so that the next stretch joins on to it. */
	private static final class Trail {
		final double[] x = new double[4];
		final double[] y = new double[4];
		final double[] z = new double[4];
		final long[] time = new long[4];
		final float[] along = new float[4];
	}

	private static final Map<GolfEntity, Trail> TRAILS = new WeakHashMap<>();
	private static final Map<GolfEntity, Trail> RUTS = new WeakHashMap<>();
	/** When each wheel of a car was last seen on soft ground, which is not when it last laid a stretch of rut. */
	private static final Map<GolfEntity, long[]> RUT_SEEN = new WeakHashMap<>();

	private final ArrayDeque<Segment> segments = new ArrayDeque<>();
	private final List<Segment> fresh = new ArrayList<>();

	private static BloodTracks of(ServerWorld world) {
		return world.getPersistentStateManager().getOrCreate(TYPE, "golfgti_blood_tracks");
	}

	/** Whether a stretch from where a wheel last was to where it is now is one unbroken piece of print. */
	static boolean joins(long ticks, double length, double rise) {
		return ticks <= 2 && length < 4 && Math.abs(rise) < 0.6;
	}

	/** A car on the ground with blood on its tyres has moved: each of them prints as much as it carries. */
	static void roll(GolfEntity car) {
		if (!(car.getWorld() instanceof ServerWorld world) || car.spec.tracked || car.isTouchingWater()) {
			return;
		}
		BloodTracks tracks = null;
		Trail trail = TRAILS.computeIfAbsent(car, key -> new Trail());
		long time = world.getTime();
		double yaw = Math.toRadians(car.getYaw());
		double fx = -Math.sin(yaw);
		double fz = Math.cos(yaw);
		for (int wheel = 0; wheel < 4; wheel++) {
			float blood = car.getTyreBlood(wheel);
			if (blood < 0.04f || car.isWheelLost(wheel)) {
				continue;
			}
			double lx = car.wheelAcross(wheel);
			double lz = car.wheelAlong(wheel);
			double x = car.getX() + fz * lx + fx * lz;
			double z = car.getZ() - fx * lx + fz * lz;
			double y = car.getY();
			double length = Math.hypot(x - trail.x[wheel], z - trail.z[wheel]);
			boolean joins = joins(time - trail.time[wheel], length, y - trail.y[wheel]);
			if (joins && length < 0.05) {
				continue;
			}
			if (joins) {
				if (tracks == null) {
					tracks = of(world);
				}
				tracks.add(new Segment((float) trail.x[wheel], (float) trail.z[wheel], (float) x, (float) z, (float) y, trail.along[wheel],
						MathHelper.clamp(blood * 1.3f, 0.05f, 1f), time));
				trail.along[wheel] = (trail.along[wheel] + (float) length) % 64f;
			} else {
				trail.along[wheel] = 0f;
			}
			trail.x[wheel] = x;
			trail.y[wheel] = y;
			trail.z[wheel] = z;
			trail.time[wheel] = time;
		}
	}

	/**
	 * A car has moved on soft ground: each wheel presses its tread into it, the deeper the heavier. {@code lift}
	 * is how far the wheels have sunk below the face of the ground, which is where the rut is seen.
	 */
	static void rut(GolfEntity car, int kind, float weight, double lift) {
		if (!(car.getWorld() instanceof ServerWorld world) || car.spec.tracked || car.isTouchingWater()) {
			return;
		}
		BloodTracks tracks = null;
		Trail trail = RUTS.computeIfAbsent(car, key -> new Trail());
		long[] seen = RUT_SEEN.computeIfAbsent(car, key -> new long[4]);
		long time = world.getTime();
		double yaw = Math.toRadians(car.getYaw());
		double fx = -Math.sin(yaw);
		double fz = Math.cos(yaw);
		for (int wheel = 0; wheel < 4; wheel++) {
			if (car.isWheelLost(wheel)) {
				continue;
			}
			double lx = car.wheelAcross(wheel);
			double lz = car.wheelAlong(wheel);
			double x = car.getX() + fz * lx + fx * lz;
			double z = car.getZ() - fx * lx + fz * lz;
			double y = car.getY() + lift;
			double length = Math.hypot(x - trail.x[wheel], z - trail.z[wheel]);
			boolean joins = joins(time - seen[wheel], length, y - trail.y[wheel]);
			seen[wheel] = time;
			if (joins && length < RUT_STRETCH) {
				continue;
			}
			if (joins) {
				if (tracks == null) {
					tracks = of(world);
				}
				tracks.add(new Segment((float) trail.x[wheel], (float) trail.z[wheel], (float) x, (float) z, (float) y, trail.along[wheel],
						2f * kind + MathHelper.clamp(weight, 0.05f, 1f), time));
				trail.along[wheel] = (trail.along[wheel] + (float) length) % 64f;
			} else {
				trail.along[wheel] = 0f;
			}
			trail.x[wheel] = x;
			trail.y[wheel] = y;
			trail.z[wheel] = z;
		}
	}

	private void add(Segment segment) {
		this.segments.addLast(segment);
		this.fresh.add(segment);
		if (this.segments.size() > LIMIT) {
			this.segments.removeFirst();
		}
		markDirty();
	}

	/** Once a tick for each world: the old prints go, rain hurries them, and the new ones are sent to whoever is there. */
	public static void tick(ServerWorld world) {
		BloodTracks tracks = of(world);
		long time = world.getTime();
		if (!tracks.segments.isEmpty()) {
			if (time % 20 == 0 && world.isRaining()) {
				List<Segment> aged = new ArrayList<>(tracks.segments.size());
				for (Segment segment : tracks.segments) {
					aged.add(segment.aged(RAIN_AGEING));
				}
				tracks.segments.clear();
				tracks.segments.addAll(aged);
				tracks.markDirty();
			}
			while (!tracks.segments.isEmpty() && time - tracks.segments.peekFirst().born > LIFETIME) {
				tracks.segments.removeFirst();
				tracks.markDirty();
			}
		}
		if (!tracks.fresh.isEmpty()) {
			BloodTrackPayload payload = new BloodTrackPayload(false, List.copyOf(tracks.fresh));
			tracks.fresh.clear();
			for (ServerPlayerEntity player : world.getPlayers()) {
				ServerPlayNetworking.send(player, payload);
			}
		}
	}

	/** Someone has come into a world: they are told what is on its roads. */
	public static void sendAll(ServerPlayerEntity player) {
		List<Segment> all = new ArrayList<>(of(player.getServerWorld()).segments);
		boolean reset = true;
		for (int from = 0; from < all.size() || reset; from += PACKET) {
			ServerPlayNetworking.send(player, new BloodTrackPayload(reset, List.copyOf(all.subList(Math.min(from, all.size()), Math.min(from + PACKET, all.size())))));
			reset = false;
		}
	}

	private static BloodTracks read(NbtCompound nbt, RegistryWrapper.WrapperLookup lookup) {
		BloodTracks out = new BloodTracks();
		int[] data = nbt.getIntArray("Prints");
		long[] born = nbt.getLongArray("Born");
		for (int i = 0; i < born.length && i * 7 + 6 < data.length; i++) {
			int at = i * 7;
			out.segments.addLast(new Segment(Float.intBitsToFloat(data[at]), Float.intBitsToFloat(data[at + 1]), Float.intBitsToFloat(data[at + 2]), Float.intBitsToFloat(data[at + 3]),
					Float.intBitsToFloat(data[at + 4]), Float.intBitsToFloat(data[at + 5]), Float.intBitsToFloat(data[at + 6]), born[i]));
		}
		return out;
	}

	@Override
	public NbtCompound writeNbt(NbtCompound nbt, RegistryWrapper.WrapperLookup lookup) {
		int[] data = new int[this.segments.size() * 7];
		long[] born = new long[this.segments.size()];
		int i = 0;
		for (Segment s : this.segments) {
			int at = i * 7;
			data[at] = Float.floatToIntBits(s.x0);
			data[at + 1] = Float.floatToIntBits(s.z0);
			data[at + 2] = Float.floatToIntBits(s.x1);
			data[at + 3] = Float.floatToIntBits(s.z1);
			data[at + 4] = Float.floatToIntBits(s.y);
			data[at + 5] = Float.floatToIntBits(s.along);
			data[at + 6] = Float.floatToIntBits(s.strength);
			born[i++] = s.born;
		}
		nbt.putIntArray("Prints", data);
		nbt.putLongArray("Born", born);
		return nbt;
	}
}
