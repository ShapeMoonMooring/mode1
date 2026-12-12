package dev.golfgti.entity;

import dev.golfgti.GolfGti;
import dev.golfgti.block.HeadlightGlowBlock;
import dev.golfgti.net.CarActionPayload;
import dev.golfgti.tuning.Tuning;
import dev.golfgti.net.CarImpactPayload;
import dev.golfgti.net.CrashFxPayload;
import java.util.UUID;
import java.util.HashMap;
import dev.golfgti.net.CarStatePayload;
import java.util.HashSet;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;
import java.util.function.IntConsumer;
import net.fabricmc.fabric.api.networking.v1.PlayerLookup;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.block.FluidBlock;
import net.minecraft.block.PaneBlock;
import net.minecraft.block.PlantBlock;
import net.minecraft.block.TransparentBlock;
import net.minecraft.entity.Dismounting;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.NbtComponent;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityDimensions;
import net.minecraft.entity.EntityPose;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.ItemEntity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.MovementType;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.LightningEntity;
import net.minecraft.entity.projectile.ProjectileEntity;
import net.minecraft.entity.data.DataTracker;
import net.minecraft.entity.data.TrackedData;
import net.minecraft.entity.data.TrackedDataHandlerRegistry;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.inventory.SimpleInventory;
import net.minecraft.item.DyeItem;
import net.minecraft.item.MaceItem;
import net.minecraft.item.MiningToolItem;
import net.minecraft.item.SwordItem;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.nbt.NbtElement;
import net.minecraft.network.packet.s2c.play.BlockUpdateS2CPacket;
import net.minecraft.particle.BlockStateParticleEffect;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.registry.tag.BlockTags;
import net.minecraft.registry.tag.DamageTypeTags;
import net.minecraft.registry.tag.FluidTags;
import net.minecraft.screen.GenericContainerScreenHandler;
import net.minecraft.screen.ScreenHandlerType;
import net.minecraft.screen.SimpleNamedScreenHandlerFactory;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.BlockSoundGroup;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Formatting;
import net.minecraft.util.Hand;
import net.minecraft.util.ItemScatterer;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.GameRules;
import net.minecraft.world.RaycastContext;
import net.minecraft.world.World;
import net.minecraft.world.event.GameEvent;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector3f;

/**
 * Volkswagen Golf Mk2 GTI 8V. The drivetrain uses the real car's figures (1.8 l, 112 PS, 020 five-speed);
 * the body is scaled 1.2x so Minecraft players fit inside.
 *
 * <p>The driver's client simulates the car and reports drivetrain state with {@link CarStatePayload};
 * switches (ignition, lights, signals...) are owned by the server and changed through {@link CarActionPayload}.
 *
 * <p>Crashes are detected where the car is simulated, from the velocity a collision took away, and reported with
 * {@link CarImpactPayload}. The server turns them into crush damage per body zone, broken and torn-off parts,
 * engine wear, fire and, with fuel on board, an explosion. Hard hits also throw the car into a roll or a flip,
 * which is simulated alongside the driving physics.
 */
public class GolfEntity extends Entity implements dev.golfgti.tuning.Tunable {
	public static final int ENGINE_OFF = 0;
	public static final int ENGINE_CRANKING = 1;
	public static final int ENGINE_RUNNING = 2;

	public static final int LIGHTS_OFF = 0;
	public static final int LIGHTS_PARKING = 1;
	public static final int LIGHTS_LOW = 2;

	// Switch flags (server-owned)
	public static final int F_HIGH_BEAM = 1;
	public static final int F_LEFT = 2;
	public static final int F_RIGHT = 4;
	public static final int F_HAZARD = 8;
	public static final int F_HORN = 16;
	public static final int F_WIPERS = 32;
	public static final int F_HANDBRAKE = 64;
	public static final int F_AUTO_SHIFT = 128;
	public static final int F_MANUAL_CLUTCH = 256;
	public static final int F_WINDOW_L = 512;
	public static final int F_WINDOW_R = 1024;
	public static final int F_LOCKED = 2048;
	/** Blade lowered, or tipper body raised. */
	public static final int F_TOOL = 4096;
	/** The siren of a vehicle that has one; its lights are on whenever {@link #F_TOOL} is. */
	public static final int F_SIREN = 8192;

	// Parts that hang loose, or small ones that have dropped off (server-owned)
	public static final int L_BONNET = 1;
	public static final int L_DOOR_L = 1 << 1;
	public static final int L_DOOR_R = 1 << 2;
	public static final int L_HATCH = 1 << 3;
	public static final int L_BUMPER_F = 1 << 4;
	public static final int L_BUMPER_R = 1 << 5;
	public static final int L_MIRROR_L = 1 << 6;
	public static final int L_MIRROR_R = 1 << 7;
	public static final int L_EXHAUST_HANGING = 1 << 8;
	public static final int L_EXHAUST_LOST = 1 << 9;
	public static final int L_DOOR_RL = 1 << 10;
	public static final int L_DOOR_RR = 1 << 11;

	/** What the tyres are running on. */
	public enum Surface {
		ROAD(1.0, 1.0, false),
		DIRT(0.82, 1.6, true),
		GRAVEL(0.68, 2.5, true),
		SAND(0.55, 9.0, true),
		SNOW(0.38, 5.0, true),
		MUD(0.5, 4.0, true),
		SLICK(0.45, 1.0, false),
		ICE(0.15, 1.0, false);

		public final double grip;
		/** Rolling resistance relative to tarmac. */
		public final double drag;
		/** Loose surfaces throw dust and take no skid marks. */
		public final boolean loose;

		Surface(double grip, double drag, boolean loose) {
			this.grip = grip;
			this.drag = drag;
			this.loose = loose;
		}
	}

	/** Height of an occupant's eyes above the seat anchor, and of the point the car turns about when it rolls. */
	static final double HEAD_HEIGHT = 1.02;

	// Drive flags (driver-owned)
	public static final int D_BRAKE = 1;
	public static final int D_SKID = 2;
	public static final int D_WHEELSPIN = 4;

	// Crush zones: front and rear corners, and the two sides between the axles
	public static final int Z_FRONT_L = 0;
	public static final int Z_FRONT_R = 1;
	public static final int Z_REAR_L = 2;
	public static final int Z_REAR_R = 3;
	public static final int Z_SIDE_L = 4;
	public static final int Z_SIDE_R = 5;
	public static final int Z_ROOF = 6;
	public static final int ZONES = 7;

	// Broken parts (server-owned)
	public static final int P_HEAD_L = 1;
	public static final int P_HEAD_R = 1 << 1;
	public static final int P_TAIL_L = 1 << 2;
	public static final int P_TAIL_R = 1 << 3;
	public static final int P_WINDSCREEN = 1 << 4;
	public static final int P_REAR_GLASS = 1 << 5;
	public static final int P_GLASS_L = 1 << 6;
	public static final int P_GLASS_R = 1 << 7;
	public static final int P_RADIATOR = 1 << 8;
	public static final int P_FUEL_LEAK = 1 << 9;
	public static final int P_FIRE = 1 << 10;
	/** Flat tyres: this bit shifted by the wheel index (front left, front right, rear left, rear right). */
	public static final int P_TYRE = 1 << 11;
	static final int P_TYRES = P_TYRE * 15;
	// Panels and wheels torn off the car
	public static final int P_BONNET = 1 << 15;
	public static final int P_BUMPER_F = 1 << 16;
	public static final int P_BUMPER_R = 1 << 17;
	public static final int P_DOOR_L = 1 << 18;
	public static final int P_DOOR_R = 1 << 19;
	public static final int P_HATCH = 1 << 20;
	/** Lost wheels: this bit shifted by the wheel index. */
	public static final int P_WHEEL = 1 << 21;
	static final int P_WHEELS = P_WHEEL * 15;
	static final int P_PANELS = P_BONNET | P_BUMPER_F | P_BUMPER_R | P_DOOR_L | P_DOOR_R | P_HATCH;
	static final int P_GLASS = P_HEAD_L | P_HEAD_R | P_TAIL_L | P_TAIL_R | P_WINDSCREEN | P_REAR_GLASS | P_GLASS_L | P_GLASS_R;
	// The shell itself comes apart in three sections: ahead of the bulkhead, behind the doors, and the roof
	public static final int P_FRONT_CLIP = 1 << 25;
	public static final int P_REAR_CLIP = 1 << 26;
	public static final int P_ROOF = 1 << 27;
	public static final int P_SHELL = P_FRONT_CLIP | P_REAR_CLIP | P_ROOF;
	// The back doors of a four-door car; see rearDoors()
	public static final int P_DOOR_RL = 1 << 28;
	public static final int P_DOOR_RR = 1 << 29;
	static final int P_WITH_FRONT = P_BONNET | P_BUMPER_F | P_WHEEL | P_WHEEL << 1 | P_HEAD_L | P_HEAD_R | P_RADIATOR;
	static final int P_WITH_REAR = P_HATCH | P_BUMPER_R | P_WHEEL << 2 | P_WHEEL << 3 | P_TAIL_L | P_TAIL_R | P_REAR_GLASS;

	/** Above this speed (m/s) a block-high ledge is no longer climbed: it launches the car. */
	static final float VAULT_SPEED = 12f;

	/** Below this change of speed (m/s) a bump leaves no mark. */
	static final float MIN_IMPACT = 2.5f;
	/** Downward speed (blocks per tick) from which a landing hurts the car: a drop of about four blocks. */
	static final float MIN_LANDING = 0.75f;

	public static final int BLINK_PERIOD = 14;

	static final double DRIVELINE_EFFICIENCY = 0.9;
	static final double RPM_PER_RAD = 9.5493;
	static final double G = 9.81;

	// Scaled body geometry, kept in step with tools/gen_assets.py

	static final TrackedData<Integer> ENGINE = DataTracker.registerData(GolfEntity.class, TrackedDataHandlerRegistry.INTEGER);
	static final TrackedData<Integer> LIGHTS = DataTracker.registerData(GolfEntity.class, TrackedDataHandlerRegistry.INTEGER);
	static final TrackedData<Integer> FLAGS = DataTracker.registerData(GolfEntity.class, TrackedDataHandlerRegistry.INTEGER);
	static final TrackedData<Integer> COLOR = DataTracker.registerData(GolfEntity.class, TrackedDataHandlerRegistry.INTEGER);
	static final TrackedData<Float> FUEL = DataTracker.registerData(GolfEntity.class, TrackedDataHandlerRegistry.FLOAT);
	static final TrackedData<Float> ODOMETER = DataTracker.registerData(GolfEntity.class, TrackedDataHandlerRegistry.FLOAT);
	static final TrackedData<Integer> GEAR = DataTracker.registerData(GolfEntity.class, TrackedDataHandlerRegistry.INTEGER);
	/** Whether the world lets this car and its driver knock blocks down, which the driver's client cannot know itself. */
	static final TrackedData<Boolean> MAY_SMASH = DataTracker.registerData(GolfEntity.class, TrackedDataHandlerRegistry.BOOLEAN);
	static final TrackedData<Integer> DRIVE_FLAGS = DataTracker.registerData(GolfEntity.class, TrackedDataHandlerRegistry.INTEGER);
	static final TrackedData<Float> RPM = DataTracker.registerData(GolfEntity.class, TrackedDataHandlerRegistry.FLOAT);
	static final TrackedData<Float> SPEED = DataTracker.registerData(GolfEntity.class, TrackedDataHandlerRegistry.FLOAT);
	static final TrackedData<Float> STEER = DataTracker.registerData(GolfEntity.class, TrackedDataHandlerRegistry.FLOAT);
	static final TrackedData<Float> THROTTLE = DataTracker.registerData(GolfEntity.class, TrackedDataHandlerRegistry.FLOAT);
	/** Crush depth per zone, eight bits each. */
	static final TrackedData<Long> DAMAGE = DataTracker.registerData(GolfEntity.class, TrackedDataHandlerRegistry.LONG);
	static final TrackedData<Integer> PARTS = DataTracker.registerData(GolfEntity.class, TrackedDataHandlerRegistry.INTEGER);
	static final TrackedData<Float> ENGINE_HEALTH = DataTracker.registerData(GolfEntity.class, TrackedDataHandlerRegistry.FLOAT);
	static final TrackedData<Float> ROLL = DataTracker.registerData(GolfEntity.class, TrackedDataHandlerRegistry.FLOAT);
	static final TrackedData<Float> TUMBLE_PITCH = DataTracker.registerData(GolfEntity.class, TrackedDataHandlerRegistry.FLOAT);
	/** How burnt the car is, 0 to 1. */
	static final TrackedData<Float> CHAR = DataTracker.registerData(GolfEntity.class, TrackedDataHandlerRegistry.FLOAT);
	/** Bumped by the server each time somebody heaves an overturned car back onto its wheels. */
	static final TrackedData<Integer> RIGHT_SEQ = DataTracker.registerData(GolfEntity.class, TrackedDataHandlerRegistry.INTEGER);
	/** File name of the track the head unit is playing, or empty when it is stopped. */
	static final TrackedData<String> RADIO_TRACK = DataTracker.registerData(GolfEntity.class, TrackedDataHandlerRegistry.STRING);
	/** Bumped whenever a track is started, so that clients restart playback even for the same file. */
	/** The world time at which the playing track was, or would have been, at its beginning. */
	static final TrackedData<Integer> RADIO_START = DataTracker.registerData(GolfEntity.class, TrackedDataHandlerRegistry.INTEGER);
	static final TrackedData<Integer> RADIO_SEQ = DataTracker.registerData(GolfEntity.class, TrackedDataHandlerRegistry.INTEGER);
	static final TrackedData<Integer> RADIO_VOLUME = DataTracker.registerData(GolfEntity.class, TrackedDataHandlerRegistry.INTEGER);
	public static final int RADIO_MAX_VOLUME = 10;
	public static final int RADIO_NAME_LENGTH = 120;
	static final TrackedData<Integer> LOOSE = DataTracker.registerData(GolfEntity.class, TrackedDataHandlerRegistry.INTEGER);
	/** Coolant temperature: 0 cold, 0.5 normal, 1 boiling. */
	static final TrackedData<Float> TEMP = DataTracker.registerData(GolfEntity.class, TrackedDataHandlerRegistry.FLOAT);
	static final TrackedData<Float> PAD_WEAR = DataTracker.registerData(GolfEntity.class, TrackedDataHandlerRegistry.FLOAT);
	/** How much coolant is left: 1 full, 0 dry. */
	static final TrackedData<Float> COOLANT = DataTracker.registerData(GolfEntity.class, TrackedDataHandlerRegistry.FLOAT);
	static final TrackedData<Float> TYRE_WEAR = DataTracker.registerData(GolfEntity.class, TrackedDataHandlerRegistry.FLOAT);
	static final TrackedData<Float> DIRT = DataTracker.registerData(GolfEntity.class, TrackedDataHandlerRegistry.FLOAT);
	/** Scraped paint, eight bits each: roof, left side, right side. */
	static final TrackedData<Integer> SCRAPES = DataTracker.registerData(GolfEntity.class, TrackedDataHandlerRegistry.INTEGER);
	/** Blood on the bodywork, a byte each: on the nose, over bonnet and windscreen, on the tail, and on the wheels. */
	static final TrackedData<Integer> BLOOD = DataTracker.registerData(GolfEntity.class, TrackedDataHandlerRegistry.INTEGER);
	public static final int BLOOD_NOSE = 0;
	public static final int BLOOD_TOP = 1;
	public static final int BLOOD_TAIL = 2;
	public static final int BLOOD_WHEELS = 3;
	/** Low on the sides, the sills and the arches, where the wheels throw it; kept in the byte the wheels once had. */
	public static final int BLOOD_SILLS = 4;
	/** Blood on each tyre, a byte for each of the four wheels: what they have rolled through, and print on the road. */
	static final TrackedData<Integer> TYRE_BLOOD = DataTracker.registerData(GolfEntity.class, TrackedDataHandlerRegistry.INTEGER);
	/** Blood on the windscreen, a byte each: where the wipers reach, and round the edges where they do not. */
	static final TrackedData<Integer> SCREEN_BLOOD = DataTracker.registerData(GolfEntity.class, TrackedDataHandlerRegistry.INTEGER);
	/** Fastened seat belts, one bit per seat. */
	static final TrackedData<Integer> BELTS = DataTracker.registerData(GolfEntity.class, TrackedDataHandlerRegistry.INTEGER);
	/** What the customs workshop has fitted, packed as {@link Tuning} has it. */
	static final TrackedData<Long> MODS = DataTracker.registerData(GolfEntity.class, TrackedDataHandlerRegistry.LONG);
	/** Machinery state: see {@link Machinery}. */
	static final TrackedData<Integer> MACH = DataTracker.registerData(GolfEntity.class, TrackedDataHandlerRegistry.INTEGER);
	/** Mass of what a tipper or box body carries, in kilograms. */
	/** Entity id of the vehicle this one is towed by, 0 for none. */
	static final TrackedData<Integer> TOW_LEADER = DataTracker.registerData(GolfEntity.class, TrackedDataHandlerRegistry.INTEGER);
	/** Mass being pulled behind this vehicle, in kilograms. */
	static final TrackedData<Integer> TOWED_KG = DataTracker.registerData(GolfEntity.class, TrackedDataHandlerRegistry.INTEGER);
	/** Where the winch line is hooked on, and how high it may haul the vehicle: NaN while the line is on its drum. */
	static final TrackedData<org.joml.Vector3f> WINCH = DataTracker.registerData(GolfEntity.class, TrackedDataHandlerRegistry.VECTOR3F);
	/** The vehicle on the winch's hook: its id if the line drags it in, minus its id if it is this vehicle that is dragged, 0 for a block. */
	static final TrackedData<Integer> WINCH_TARGET = DataTracker.registerData(GolfEntity.class, TrackedDataHandlerRegistry.INTEGER);
	/** How far the vehicle has sunk into soft ground, 0 to 1 (see {@link Bog}). */
	static final TrackedData<Float> BOG = DataTracker.registerData(GolfEntity.class, TrackedDataHandlerRegistry.FLOAT);
	static final TrackedData<Float> WINCH_TOP = DataTracker.registerData(GolfEntity.class, TrackedDataHandlerRegistry.FLOAT);
	static final TrackedData<Integer> LOAD = DataTracker.registerData(GolfEntity.class, TrackedDataHandlerRegistry.INTEGER);
	/** One of whatever there is most of in the load, for drawing the heap. */
	static final TrackedData<ItemStack> LOAD_SHOWN = DataTracker.registerData(GolfEntity.class, TrackedDataHandlerRegistry.ITEM_STACK);
	public static final int SCRAPE_ROOF = 0;
	public static final int SCRAPE_LEFT = 1;
	public static final int SCRAPE_RIGHT = 2;

	/** Set by the client entrypoint; sends the locally simulated state to the server. */
	public static Consumer<GolfEntity> clientStateSender = car -> {
	};

	/** Set by the client entrypoint; reports a crash the local driver's simulation detected. */
	public static ImpactSender clientImpactSender = (forward, lateral, vertical, roof, struck) -> {
	};

	@FunctionalInterface
	public interface ImpactSender {
		void send(float forward, float lateral, float vertical, float roof, int struck);
	}

	/** Set by the client entrypoint; asks the server for an engine action the simulation calls for (stall, bump start). */
	public static IntConsumer clientActionSender = action -> {
	};

	/** Set by the client entrypoint; tells the server about a block the car has just ploughed through. */
	public static Consumer<BlockPos> clientSmashSender = pos -> {
	};

	/** Set by the client entrypoint; lays down a piece of skid mark under one wheel. */
	public static SkidSink clientSkid = (car, wheel, x, y, z) -> {
	};


	@FunctionalInterface
	public interface SkidSink {
		void mark(GolfEntity car, int wheel, double x, double y, double z);
	}

	/** Set by the client entrypoint; throws sparks from under a wreck that is sliding on its bodywork. */
	public static Consumer<GolfEntity> clientScrape = car -> {
	};

	// Driver inputs, written by the client key handler each tick
	public float inThrottle;
	public float inBrake;
	public float inSteer;
	/** Clutch pedal, 1 = pressed. Only used with the manual clutch switched on. */
	public float inClutch;

	// Drivetrain state; authoritative on the simulating side, mirrored from the tracker elsewhere
	int gear;
	float rpm;
	float speed;
	float steer;
	float throttle;
	int driveFlags;
	float brake;
	double shiftTimer;
	double autoShiftCooldown;
	int reverseHold;
	/** Yaw rate in degrees per tick left over from an off-centre impact. */
	float spin;
	int impactCooldown;
	/** Clutch engagement: 0 = pedal down, 1 = fully released. */
	public float clutch = 1f;
	/** Brake temperature on the simulating side; above 0.6 the brakes fade. */
	public float brakeHeat;
	int engineRequestCooldown;
	public Surface surface = Surface.ROAD;
	final Map<BlockPos, Integer> smashed = new HashMap<>();

	// Rollover state, simulated with the drivetrain. Roll is positive with the roof leaning to the right,
	// tumble pitch is positive nose-up; both in degrees.
	float roll;
	float tumblePitch;
	float rollVel;
	float pitchVel;
	boolean tumbling;
	boolean righting;
	int rightSeq;
	public float prevRoll;
	public float prevTumblePitch;

	// Server bookkeeping
	int crankTicks;
	float damageTaken;
	float recentSpeed;
	int impactGuard;
	int fireAge;
	// Exact values behind the coarsely synced trackers
	float tempExact;
	/** Set while a blow from a tool or a mob is applied, which shoves no other car about. */
	boolean vandal;
	float tyreWearExact;
	float padWearExact;
	float coolantExact = 1f;
	/** The player the car was first locked by; nobody else can have a key cut for it. */
	UUID owner;
	float dirtExact;
	/** How far the tyres have rolled since blood last wore off them. */
	float bloodRolled;
	/** Steps of a 255th that a block of road takes off the blood on a tyre. */
	static final float TYRE_BLOOD_WEAR = 2.55f;
	/** Ticks of fire after which the fuel tank goes up, or -1. */
	int fuse = -1;
	// Lap timing, kept by the server for as long as the car is loaded
	/** World time at which the car last crossed a timing line, or -1 if it is not on a lap. */
	long lapStart = -1;
	long sectorStart;
	int sectors;
	long bestLap = -1;
	int laps;
	/** The timing block the car was on a tick ago, so that each crossing counts once. */
	Block timedOn;
	boolean exploding;
	final Set<BlockPos> glow = new HashSet<>();
	/** Which vehicle of the fleet this is. Not yet set while the entity's own constructor runs. */
	public final VehicleSpec spec = VehicleSpec.of(getType());
	final SimpleInventory trunk = new SimpleInventory(this.spec.trunkRows * 9);
	public final Machinery machinery = new Machinery(this);

	// Interpolation for sides that do not simulate
	int lerpSteps;
	double lerpX;
	double lerpY;
	double lerpZ;
	double lerpYaw;
	double lerpPitch;
	float yawDelta;
	float lastYaw;

	// Client-side animation
	public float wheelRot;
	public float prevWheelRot;
	public float prevSteer;
	public float prevRpm;
	public float wiperPhase;
	public float prevWiperPhase;
	public float bodyPitch;
	public float prevBodyPitch;
	public float bodyRoll;
	public float prevBodyRoll;
	public double visualY = Double.NaN;
	/** Client only: fittings and paint shown instead of the real ones while the workshop's order sheet is open. */
	public boolean previewing;
	public long previewMods;
	public int previewColor = -1;
	float boost;
	float lastThrottle;
	int popTicks;
	float boostPeak;
	public double prevVisualY;
	public float terrainPitch;
	public float prevTerrainPitch;
	int blinkStart;
	// Suspension: how far each wheel sits above the plane of the four contact points, the body's dip on landing,
	// and the sideways tilt of the ground
	public final float[] wheelTravel = new float[4];
	public final float[] prevWheelTravel = new float[4];
	final boolean[] wheelContact = {true, true, true, true};
	final double[] wheelGround = new double[4];
	public float terrainRoll;
	public float prevTerrainRoll;
	public float heave;
	public float prevHeave;
	float heaveVel;
	boolean wasOnGround = true;
	float lastVy;
	/** Opening angle of the loose bonnet, left door, right door, tailgate and the two back doors, in degrees. */
	public final float[] flap = new float[6];
	/** Client: the age at which the tailgate was last lifted to put something in; far in the past when it never was. */
	public int bootOpenedAt = -1000;
	public final float[] prevFlap = new float[6];
	final float[] flapVel = new float[6];
	boolean wasSignalling;
	boolean blinkSoundLit;
	float animSpeed;

	public GolfEntity(EntityType<? extends GolfEntity> type, World world) {
		super(type, world);
		this.intersectionChecked = true;
	}

	@Override
	protected void initDataTracker(DataTracker.Builder builder) {
		builder.add(ENGINE, ENGINE_OFF);
		builder.add(LIGHTS, LIGHTS_OFF);
		builder.add(FLAGS, F_HANDBRAKE);
		builder.add(COLOR, VehicleSpec.of(getType()).color);
		builder.add(FUEL, Math.max(30f, VehicleSpec.of(getType()).tank * 0.4f));
		builder.add(ODOMETER, 0f);
		builder.add(WINCH, new org.joml.Vector3f());
		builder.add(WINCH_TOP, Float.NaN);
		builder.add(WINCH_TARGET, 0);
		builder.add(BOG, 0f);
		builder.add(GEAR, 0);
		builder.add(DRIVE_FLAGS, 0);
		builder.add(MAY_SMASH, true);
		builder.add(RPM, 0f);
		builder.add(SPEED, 0f);
		builder.add(STEER, 0f);
		builder.add(THROTTLE, 0f);
		builder.add(DAMAGE, 0L);
		builder.add(PARTS, 0);
		builder.add(ENGINE_HEALTH, 1f);
		builder.add(ROLL, 0f);
		builder.add(TUMBLE_PITCH, 0f);
		builder.add(CHAR, 0f);
		builder.add(RIGHT_SEQ, 0);
		builder.add(RADIO_TRACK, "");
		builder.add(RADIO_SEQ, 0);
		builder.add(RADIO_START, 0);
		builder.add(RADIO_VOLUME, 6);
		builder.add(LOOSE, 0);
		builder.add(TEMP, 0f);
		builder.add(TYRE_WEAR, 0f);
		builder.add(PAD_WEAR, 0f);
		builder.add(COOLANT, 1f);
		builder.add(DIRT, 0f);
		builder.add(SCRAPES, 0);
		builder.add(BLOOD, 0);
		builder.add(TYRE_BLOOD, 0);
		builder.add(SCREEN_BLOOD, 0);
		builder.add(BELTS, 0);
		builder.add(MODS, 0L);
		builder.add(MACH, 0);
		builder.add(LOAD, 0);
		builder.add(TOWED_KG, 0);
		builder.add(TOW_LEADER, 0);
		builder.add(LOAD_SHOWN, ItemStack.EMPTY);
	}

	// ------------------------------------------------------------------ machinery access

	public SimpleInventory cargo() {
		return this.trunk;
	}

	public int machineBits() {
		return this.dataTracker.get(MACH);
	}

	public void setMachineBits(int bits) {
		this.dataTracker.set(MACH, bits);
	}

	public int towLeaderId() {
		return this.dataTracker.get(TOW_LEADER);
	}

	public void setTowLeaderId(int id) {
		this.dataTracker.set(TOW_LEADER, id);
	}

	public int towedKg() {
		return this.dataTracker.get(TOWED_KG);
	}

	public void setTowedKg(int kg) {
		if (kg != towedKg()) {
			this.dataTracker.set(TOWED_KG, kg);
		}
	}

	public int loadKg() {
		return this.dataTracker.get(LOAD);
	}

	public ItemStack loadShown() {
		return this.dataTracker.get(LOAD_SHOWN);
	}

	public void setLoad(int kg, ItemStack shown) {
		if (kg != loadKg()) {
			this.dataTracker.set(LOAD, kg);
		}
		if (!ItemStack.areItemsAndComponentsEqual(shown, loadShown())) {
			this.dataTracker.set(LOAD_SHOWN, shown);
		}
	}

	public float yawDeltaDegrees() {
		return this.yawDelta;
	}

	public boolean isBladeFloat() {
		return this.spec.tool == VehicleSpec.TOOL_BLADE && (machineBits() & Machinery.BLADE_FLOAT) != 0;
	}

	public Vec3d bodyToWorld(double x, double y, double z) {
		return toWorld(x, y, z);
	}

	/** Mass with whatever it carries, which is what handling answers to. */
	public double effectiveMass() {
		return mass() + loadKg() + towedKg();
	}

	// ------------------------------------------------------------------ state access

	public int getEngineState() {
		return this.dataTracker.get(ENGINE);
	}

	public boolean isEngineRunning() {
		return getEngineState() == ENGINE_RUNNING;
	}

	public int getLights() {
		return this.dataTracker.get(LIGHTS);
	}

	public int getFlags() {
		return this.dataTracker.get(FLAGS);
	}

	/** How far the vehicle has sunk into soft ground, 0 to 1. Simulated with the drivetrain. */
	public float bog;

	public float getBog() {
		return this.bog;
	}

	public boolean isLowRange() {
		return this.spec.lowRange > 0 && (machineBits() & Machinery.LOW_RANGE) != 0;
	}

	public boolean isDescentControl() {
		return isLowRange() && (machineBits() & Machinery.DESCENT) != 0;
	}

	public boolean isAiredDown() {
		return this.spec.airdown && (machineBits() & Machinery.AIRED_DOWN) != 0;
	}

	public boolean hasWinch() {
		return this.winch.fitted();
	}

	public boolean isWinching() {
		return this.winch.attached();
	}

	/** Where the winch line leaves the bumper and where it is hooked on, in the world. */
	public Vec3d winchHook() {
		return this.winch.hook();
	}

	public Vec3d winchAnchor() {
		return this.winch.anchor();
	}

	/** How many differentials are locked: 0 none, 1 the centre, 2 the rear as well, 3 all three. The two equipment bits count them. */
	public int lockLevel() {
		return this.spec.locks ? (hasSwitch(F_TOOL) ? 1 : 0) + (hasSwitch(F_SIREN) ? 2 : 0) : 0;
	}

	public boolean hasSwitch(int flag) {
		return (getFlags() & flag) != 0;
	}

	void setSwitch(int flag, boolean on) {
		int flags = getFlags();
		this.dataTracker.set(FLAGS, on ? flags | flag : flags & ~flag);
	}

	public int getColor() {
		return this.previewing && this.previewColor >= 0 ? this.previewColor : this.dataTracker.get(COLOR);
	}

	/** The workshop's fittings; on the client, while its order sheet is open, the ones being tried on. */
	public long getMods() {
		return this.previewing ? this.previewMods : this.dataTracker.get(MODS);
	}

	/** What is really fitted, whatever is being tried on. */
	public long getFittedMods() {
		return this.dataTracker.get(MODS);
	}

	public int getFittedColor() {
		return this.dataTracker.get(COLOR);
	}

	public int mod(Tuning.Slot slot) {
		return slot.of(getMods());
	}

	public void fit(Tuning.Slot slot, int option) {
		this.dataTracker.set(MODS, slot.with(this.dataTracker.get(MODS), option));
	}

	@Override
	public Entity entity() {
		return this;
	}

	@Override
	public VehicleSpec tuningSpec() {
		return this.spec;
	}

	@Override
	public boolean isBurning() {
		return isBroken(P_FIRE);
	}

	@Override
	public String refusal(PlayerEntity player) {
		return dev.golfgti.block.CustomsWorkbenchBlock.refusal(this, player);
	}

	@Override
	public void tryOn(boolean on, long mods, int color) {
		this.previewing = on;
		this.previewMods = mods;
		this.previewColor = color;
	}

	@Override
	public long previewMods() {
		return this.previewMods;
	}

	@Override
	public void respray(int color) {
		this.dataTracker.set(COLOR, color & 0xFFFFFF);
		// A respray covers the scrapes
		this.dataTracker.set(SCRAPES, 0);
		this.dataTracker.set(BLOOD, 0);
		this.dataTracker.set(SCREEN_BLOOD, 0);
	}

	/** Boost the turbocharger is making, 0 to 1. */
	public float getBoost() {
		return this.boost;
	}

	public float getFuel() {
		return this.dataTracker.get(FUEL);
	}

	public float getOdometer() {
		return this.dataTracker.get(ODOMETER);
	}

	public int getGear() {
		return this.gear;
	}

	public float getRpm() {
		return this.rpm;
	}

	/** Signed forward speed in metres (blocks) per second. */
	public float getSpeed() {
		return this.speed;
	}

	public float getSteer() {
		return this.steer;
	}

	public float getThrottle() {
		return this.throttle;
	}

	public boolean hasDriveFlag(int flag) {
		return (this.driveFlags & flag) != 0;
	}

	/** Crush depth of a body zone, 0 (straight) to 1 (written off). */
	public float getZoneDamage(int zone) {
		return (this.dataTracker.get(DAMAGE) >>> (zone * 8) & 0xFF) / 255f;
	}

	float[] zones() {
		float[] zones = new float[ZONES];
		for (int i = 0; i < ZONES; i++) {
			zones[i] = getZoneDamage(i);
		}
		return zones;
	}

	void setZones(float[] zones) {
		long packed = 0;
		for (int i = 0; i < ZONES; i++) {
			packed |= (long) Math.round(MathHelper.clamp(zones[i], 0f, 1f) * 255f) << (i * 8);
		}
		this.dataTracker.set(DAMAGE, packed);
	}

	public float getRoll() {
		return this.roll;
	}

	public float getTumblePitch() {
		return this.tumblePitch;
	}

	/** Lying on its roof or side. */
	public boolean isOverturned() {
		return Math.abs(this.roll) > (this.spec.bike ? 60f : 100f);
	}

	public int getLoose() {
		return this.dataTracker.get(LOOSE);
	}

	public boolean isLoose(int part) {
		return (getLoose() & part) != 0;
	}

	public float getTemp() {
		return this.dataTracker.get(TEMP);
	}

	public float getCoolant() {
		return this.dataTracker.get(COOLANT);
	}

	public float getPadWear() {
		return this.dataTracker.get(PAD_WEAR);
	}

	/** Puts fuel in the tank. Returns false if it is full already. */
	public boolean addFuel(float litres) {
		if (getFuel() > this.spec.tank - 0.5f) {
			return false;
		}
		this.dataTracker.set(FUEL, Math.min(this.spec.tank, getFuel() + litres));
		return true;
	}

	public boolean isLocked() {
		return hasSwitch(F_LOCKED);
	}

	// ------------------------------------------------------------------ held for a scene

	/** The world time to which a scene on this vehicle holds it: the scene renews it every tick, so it lapses of itself, with nothing to leak. */
	private long sceneUntil = -1;

	/** Whether a scene is on this vehicle: it is held still, nobody may get in or work on it. */
	public boolean sceneHeld() {
		return this.sceneUntil >= 0 && this.sceneUntil >= getWorld().getTime();
	}

	public void holdForScene() {
		this.sceneUntil = getWorld().getTime() + 5;
	}

	public void releaseFromScene() {
		this.sceneUntil = -1;
	}

	/** Whether a scene may be on this vehicle for this player: it is whole, parked, empty, nobody's already, and theirs to use. */
	public boolean freeForScene(PlayerEntity player) {
		return !isRemoved() && isAlive() && !sceneHeld() && !isOverturned() && !machinery.isCarried() && getPassengerList().isEmpty() && Math.abs(this.speed) < 0.4f
				&& ownership.canAccess(player) && (this.owner == null || ownership.isOwner(player) || CarOwnership.isOperator(player));
	}

	/** How far its nose is before its middle, as it is now. */
	public double bodyNose() {
		return body.outlineNose();
	}

	// ------------------------------------------------------------------ ownership and keys

	/** The player's name when they took the vehicle, for messages; null while it is nobody's. */
	String ownerName;
	/** What a key must carry to turn this vehicle's lock. A vehicle's own id until somebody lays claim to it. */
	UUID keyId;
	int lockFlash;
	int lockSeen = -1;

	public boolean isOwned() {
		return this.owner != null;
	}

	public UUID getOwnerId() {
		return this.owner;
	}

	/** The owner's name as it was when they claimed the vehicle, or null if it has none. */
	public String getOwnerName() {
		return this.ownerName;
	}

	/** The id a key has to carry to work this vehicle's lock. */
	public UUID getKeyId() {
		return this.keyId != null ? this.keyId : getUuid();
	}

	public float getTyreWear() {
		return this.dataTracker.get(TYRE_WEAR);
	}

	public float getBlood(int where) {
		if (where == BLOOD_WHEELS) {
			return (getTyreBlood(0) + getTyreBlood(1) + getTyreBlood(2) + getTyreBlood(3)) / 4f;
		}
		return (this.dataTracker.get(BLOOD) >>> bloodShift(where) & 0xFF) / 255f;
	}

	/** Blood on the windscreen, 0 to 1: in the part the wipers sweep, or outside it. */
	public float getScreenBlood(boolean swept) {
		return (this.dataTracker.get(SCREEN_BLOOD) >>> (swept ? 0 : 8) & 0xFF) / 255f;
	}

	public void addScreenBlood(boolean swept, float amount) {
		int packed = this.dataTracker.get(SCREEN_BLOOD);
		int shift = swept ? 0 : 8;
		int level = MathHelper.clamp((packed >>> shift & 0xFF) + Math.round(amount * 255f), 0, 255);
		this.dataTracker.set(SCREEN_BLOOD, packed & ~(0xFF << shift) | level << shift);
	}

	/** Blood on the tyre of one wheel, 0 to 1. */
	public float getTyreBlood(int wheel) {
		return (this.dataTracker.get(TYRE_BLOOD) >>> (wheel * 8) & 0xFF) / 255f;
	}

	public void addTyreBlood(int wheel, float amount) {
		int packed = this.dataTracker.get(TYRE_BLOOD);
		int level = MathHelper.clamp((packed >>> (wheel * 8) & 0xFF) + Math.round(amount * 255f), 0, 255);
		this.dataTracker.set(TYRE_BLOOD, packed & ~(0xFF << (wheel * 8)) | level << (wheel * 8));
	}

	private double tickX;
	private double tickZ;
	private double stepX;
	private double stepZ;
	private boolean tickKnown;

	/**
	 * How far the car has moved in a tick. On the server a car that a player drives is moved between ticks, by the
	 * driver's packets, so that its previous position there is the one it already has; this is taken from tick to tick.
	 */
	public double stepX() {
		return this.stepX;
	}

	public double stepZ() {
		return this.stepZ;
	}

	/** Where a wheel is in the car's own frame: to the left of its middle line, and ahead of its middle. */
	public double wheelAcross(int wheel) {
		return wheel % 2 == 0 ? this.spec.track : -this.spec.track;
	}

	public double wheelAlong(int wheel) {
		return wheel < 2 ? this.spec.frontAxle : this.spec.rearAxle;
	}

	public void addBlood(int where, float amount) {
		if (where == BLOOD_WHEELS) {
			for (int wheel = 0; wheel < 4; wheel++) {
				addTyreBlood(wheel, amount);
			}
			return;
		}
		if (where == BLOOD_TOP && amount > 0f && !this.spec.bike) {
			// What comes up over the bonnet lands on the glass as well
			addScreenBlood(true, amount * 1.6f);
			addScreenBlood(false, amount * 1.6f);
		}
		int packed = this.dataTracker.get(BLOOD);
		int shift = bloodShift(where);
		int level = MathHelper.clamp((packed >>> shift & 0xFF) + Math.round(amount * 255f), 0, 255);
		this.dataTracker.set(BLOOD, packed & ~(0xFF << shift) | level << shift);
	}

	private static int bloodShift(int where) {
		return (where == BLOOD_SILLS ? 3 : where) * 8;
	}

	public float getDirt() {
		return this.dataTracker.get(DIRT);
	}

	/** How badly the paint is scraped on the roof or a side, 0 to 1. */
	public float getScrape(int where) {
		return (this.dataTracker.get(SCRAPES) >> (where * 8) & 0xFF) / 255f;
	}

	void addScrape(int where, int amount) {
		int packed = this.dataTracker.get(SCRAPES);
		int level = Math.min(255, (packed >> (where * 8) & 0xFF) + amount);
		this.dataTracker.set(SCRAPES, packed & ~(0xFF << (where * 8)) | level << (where * 8));
	}

	public boolean isBelted(int seat) {
		return (this.dataTracker.get(BELTS) >> seat & 1) != 0;
	}

	public boolean isBelted(Entity passenger) {
		int seat = getPassengerList().indexOf(passenger);
		return seat >= 0 && isBelted(seat);
	}

	/** Any occupant may fasten or undo their own belt. */
	public void toggleBelt(Entity passenger) {
		int seat = getPassengerList().indexOf(passenger);
		if (seat >= 0 && !this.spec.bike) {
			this.dataTracker.set(BELTS, this.dataTracker.get(BELTS) ^ 1 << seat);
			playSound(GolfGti.BELT, 0.7f, isBelted(seat) ? 1.0f : 0.8f);
		}
	}

	/** True when the driver works the clutch pedal himself. */
	public boolean isManualClutch() {
		return hasSwitch(F_MANUAL_CLUTCH) && !hasSwitch(F_AUTO_SHIFT);
	}

	/** Extra height of an overturned car, so that its lowest edge stays near the ground. */
	public float rollRise(float roll, float tumble) {
		float rise = (float) Math.max(0.18, this.spec.halfWidth - this.spec.rollPivot + 0.03) * Math.abs(MathHelper.sin(roll * MathHelper.RADIANS_PER_DEGREE))
				+ (float) (0.64 * Math.max(this.spec.nose, -this.spec.tail)) * Math.abs(MathHelper.sin(tumble * MathHelper.RADIANS_PER_DEGREE));
		// A flattened roof lets an overturned car sit lower
		return rise - getZoneDamage(Z_ROOF) * 0.42f * (1f - MathHelper.cos(roll * MathHelper.RADIANS_PER_DEGREE)) / 2f;
	}

	/** File name of the track the head unit is playing; empty when stopped. */
	public String getRadioTrack() {
		return this.dataTracker.get(RADIO_TRACK);
	}

	public int getRadioSeq() {
		return this.dataTracker.get(RADIO_SEQ);
	}

	public int getRadioVolume() {
		return this.dataTracker.get(RADIO_VOLUME);
	}

	/**
	 * Operates the head unit. The tracks themselves live on each player's computer; the server only passes the
	 * file name on, so it accepts nothing that could be read as a path.
	 */
	public void setRadio(String track, int volume, boolean restart) {
		setRadio(track, volume, restart, -1, null);
	}

	/** How many ticks into its track the head unit is. */
	public int getRadioPosition() {
		return (int) getWorld().getTime() - this.dataTracker.get(RADIO_START);
	}

	/** The player who chose the track that is playing, and so has the file. */
	public UUID getRadioOwner() {
		return this.radioOwner;
	}

	UUID radioOwner;

	/**
	 * @param position where to pick the track up, in ticks from its start; negative to leave that alone
	 * @param by the player at the controls, if any
	 */
	public void setRadio(String track, int volume, boolean restart, int position, UUID by) {
		// A track may sit in one folder, a playlist, and no deeper
		if (track.length() > RADIO_NAME_LENGTH || track.indexOf('/') != track.lastIndexOf('/') || track.startsWith("/") || track.endsWith("/")
				|| track.contains("\\") || track.contains("..") || track.chars().anyMatch(Character::isISOControl)) {
			return;
		}
		// A burnt-out car plays nothing
		if (getChar() > 0.5f) {
			track = "";
		}
		this.dataTracker.set(RADIO_VOLUME, MathHelper.clamp(volume, 0, RADIO_MAX_VOLUME));
		boolean seek = position >= 0 && !track.isEmpty();
		if (!track.equals(getRadioTrack()) || (restart || seek) && !track.isEmpty()) {
			if (!track.equals(getRadioTrack()) && by != null) {
				this.radioOwner = by;
			}
			this.dataTracker.set(RADIO_TRACK, track);
			this.dataTracker.set(RADIO_START, (int) getWorld().getTime() - Math.max(0, position));
			this.dataTracker.set(RADIO_SEQ, getRadioSeq() + 1);
			if (!seek) {
				playSound(GolfGti.SWITCH, 0.6f, 1.1f);
			}
		}
	}

	public float getChar() {
		return this.dataTracker.get(CHAR);
	}

	public boolean isWheelLost(int wheel) {
		return isBroken(P_WHEEL << wheel);
	}

	/** Average crush over all zones, 0 to 1. */
	public float getBodyDamage() {
		float sum = 0;
		for (float zone : zones()) {
			sum += zone;
		}
		return sum / ZONES;
	}

	public int getParts() {
		int parts = this.dataTracker.get(PARTS);
		// Tracks neither puncture nor come off
		return this.spec.tracked ? parts & ~(P_TYRES | P_WHEELS) : parts;
	}

	public boolean isBroken(int part) {
		return (getParts() & part) != 0;
	}

	public boolean isTyreFlat(int wheel) {
		return isBroken(P_TYRE << wheel);
	}

	/** 1 is a healthy engine; it loses power as this drops and stops for good at 0. */
	public float getEngineHealth() {
		return this.dataTracker.get(ENGINE_HEALTH);
	}

	public boolean isDamaged() {
		return this.dataTracker.get(DAMAGE) != 0L || getParts() != 0 || getEngineHealth() < 1f || getChar() > 0f;
	}

	public boolean isHighBeamOn() {
		return getLights() == LIGHTS_LOW && hasSwitch(F_HIGH_BEAM);
	}

	public boolean isSignalling(boolean left) {
		return this.lockFlash > 0 || hasSwitch(F_HAZARD) || hasSwitch(left ? F_LEFT : F_RIGHT);
	}

	/** True during the lit half of the indicator relay cycle. */
	public boolean isBlinkLit() {
		if (this.lockFlash > 0) {
			return this.lockFlash / 3 % 2 == 1;
		}
		// Keyed to the world clock, so every player sees every indicator and hazard flash in step
		return getWorld().getTime() % BLINK_PERIOD < BLINK_PERIOD / 2;
	}

	public boolean isReverseLightOn() {
		return this.gear < 0 && getEngineState() != ENGINE_OFF;
	}

	/** Front wheel angle in degrees, positive to the left. */
	public float getWheelAngle(float tickDelta) {
		float s = MathHelper.lerp(tickDelta, this.prevSteer, this.steer);
		return (float) Math.toDegrees(s * maxSteerAngle(Math.abs(this.speed), 1.0));
	}

	// ------------------------------------------------------------------ tick

	@Override
	public void tick() {
		double stepX = getX() - this.tickX;
		double stepZ = getZ() - this.tickZ;
		boolean known = this.tickKnown && stepX * stepX + stepZ * stepZ < 64;
		this.stepX = known ? stepX : 0;
		this.stepZ = known ? stepZ : 0;
		this.tickX = getX();
		this.tickZ = getZ();
		this.tickKnown = true;
		this.prevSteer = this.steer;
		this.prevRpm = this.rpm;
		this.prevRoll = this.roll;
		this.prevTumblePitch = this.tumblePitch;
		super.tick();

		if (isLogicalSideForUpdatingMovement() && !this.machinery.isCarried()) {
			this.lerpSteps = 0;
			updateTrackedPosition(getX(), getY(), getZ());
			if (getControllingPassenger() == null) {
				this.inThrottle = 0;
				this.inBrake = 0;
				this.inSteer = 0;
			}
			simulate();
			if (getWorld().isClient) {
				clientStateSender.accept(this);
			} else {
				pushTrackers();
			}
		} else {
			if (getWorld().isClient && this.age - this.seatedAge <= 2) {
				// On a trailer's deck, which sets this vehicle down itself
				this.lerpSteps = 0;
				seatedBefore();
			} else if (this.lerpSteps > 0) {
				lerpPosAndRotation(this.lerpSteps, this.lerpX, this.lerpY, this.lerpZ, this.lerpYaw, this.lerpPitch);
				this.lerpSteps--;
			}
			pullTrackers();
			setVelocity(Vec3d.ZERO);
		}

		this.yawDelta = MathHelper.wrapDegrees(getYaw() - this.lastYaw);
		this.lastYaw = getYaw();
		if (getWorld().isClient) {
			clientTick();
		} else {
			serverTick();
			busTick();
		}
		if (this.trailer != null && !this.trailer.followBehind(this)) {
			this.trailer = null;
		}
		keepClear();
		checkBlockCollision();
	}

	void pushTrackers() {
		this.dataTracker.set(GEAR, this.gear);
		this.dataTracker.set(DRIVE_FLAGS, this.driveFlags);
		this.dataTracker.set(RPM, this.rpm);
		this.dataTracker.set(SPEED, this.speed);
		this.dataTracker.set(STEER, this.steer);
		this.dataTracker.set(THROTTLE, this.throttle);
		this.dataTracker.set(ROLL, this.roll);
		this.dataTracker.set(BOG, Math.round(this.bog * 50f) / 50f);
		this.dataTracker.set(TUMBLE_PITCH, this.tumblePitch);
	}

	void pullTrackers() {
		this.gear = this.dataTracker.get(GEAR);
		this.driveFlags = this.dataTracker.get(DRIVE_FLAGS);
		this.rpm = this.dataTracker.get(RPM);
		this.speed = this.dataTracker.get(SPEED);
		this.steer = this.dataTracker.get(STEER);
		this.throttle = this.dataTracker.get(THROTTLE);
		this.roll = this.dataTracker.get(ROLL);
		this.bog = this.dataTracker.get(BOG);
		this.tumblePitch = this.dataTracker.get(TUMBLE_PITCH);
	}

	public void applyDriverState(CarStatePayload state) {
		// A clamp lets NaN through, and one NaN in the speed would end up in the car's position
		if (!Float.isFinite(state.rpm()) || !Float.isFinite(state.speed()) || !Float.isFinite(state.steer()) || !Float.isFinite(state.throttle())) {
			return;
		}
		this.gear = MathHelper.clamp(state.gear(), -1, this.spec.topGear);
		this.rpm = MathHelper.clamp(state.rpm(), 0f, 8000f);
		this.speed = MathHelper.clamp(state.speed(), -80f, 80f);
		this.steer = MathHelper.clamp(state.steer(), -1f, 1f);
		this.throttle = MathHelper.clamp(state.throttle(), 0f, 1f);
		this.driveFlags = state.flags() & 7;
		this.roll = Float.isFinite(state.roll()) ? MathHelper.wrapDegrees(state.roll()) : 0f;
		this.tumblePitch = Float.isFinite(state.pitch()) ? MathHelper.wrapDegrees(state.pitch()) : 0f;
		this.bog = Float.isFinite(state.bog()) ? MathHelper.clamp(state.bog(), 0f, 1f) : 0f;
		pushTrackers();
	}

	public static final int GATE_OPEN = 0;
	public static final int GATE_NEEDS_CLUTCH = 1;
	public static final int GATE_BAULKED = 2;

	/** @param crush whether a crawler ground it under, as it does anything that is not earth, rather than a car drove through it */
	record Smash(float minSpeed, double cost, float bump, boolean crush) {
		Smash(float minSpeed, double cost, float bump) {
			this(minSpeed, cost, bump, false);
		}
	}

	static final List<ScreenHandlerType<GenericContainerScreenHandler>> TRUNK_SCREENS = List.of(ScreenHandlerType.GENERIC_9X1, ScreenHandlerType.GENERIC_9X2,
			ScreenHandlerType.GENERIC_9X3, ScreenHandlerType.GENERIC_9X4, ScreenHandlerType.GENERIC_9X5, ScreenHandlerType.GENERIC_9X6);
	static final Smash SMASH_PLANT = new Smash(1f, 0.0, 0f);
	static final Smash SMASH_LEAVES = new Smash(3f, 0.03, 0f);
	static final Smash SMASH_PANE = new Smash(5f, 0.05, 0f);
	static final Smash SMASH_FENCE = new Smash(8f, 0.12, 3.2f);
	static final Smash SMASH_GLASS = new Smash(9f, 0.15, 4f);
	/** Signs, banners, lanterns, torches, flower pots, cones: whatever stands about and weighs nothing. */
	static final Smash SMASH_SIGN = new Smash(3f, 0.03, 0.8f);
	/** Barrels, composters, pumpkins, doors, awnings, scaffolding: the stuff of market stalls and yards. */
	static final Smash SMASH_CRATE = new Smash(7f, 0.1, 3f);
	/** Iron railings. */
	static final Smash SMASH_RAILING = new Smash(12f, 0.2, 5f);
	/** Earth before a lowered dozer blade. */
	static final Smash SMASH_EARTH = new Smash(0.25f, 0.06, 0f);

	/** Who stands on the vehicle, and where in the world they were when it last looked: they are carried along. */
	final Map<Entity, Vec3d> aboard = new java.util.WeakHashMap<>();
	/** Where on the vehicle (along, across) each of them last had a footing. */
	final Map<Entity, double[]> footing = new java.util.WeakHashMap<>();
	double carriedX;
	double carriedY;
	double carriedZ;
	float carriedYaw;
	boolean carriedKnown;
	/** The trailer on the hitch, which names itself here every tick and is drawn along once this vehicle has moved. */
	TrailerEntity trailer;
	/** Client: where a trailer last set this vehicle down on its deck, and where before that. */
	private Vec3d seatedAt = Vec3d.ZERO;
	private Vec3d seatedFrom = Vec3d.ZERO;
	private float seatedYaw;
	private float seatedYawFrom;
	private int seatedAge = -100;

	/** Whether a rider may still be seated. */
	public boolean hasFreeSeat() {
		return canAddPassenger(this);
	}

	/**
	 * Client: a trailer sets its load down every tick. Either of the two may be ticked first, so where the load was a
	 * tick ago is kept here and given back to the renderer after its own tick has overwritten it.
	 */
	public void seatOn(Vec3d at, float yaw) {
		boolean fresh = this.age - this.seatedAge > 2;
		this.seatedFrom = fresh ? at : this.seatedAt;
		this.seatedYawFrom = fresh ? yaw : this.seatedYaw;
		this.seatedAt = at;
		this.seatedYaw = yaw;
		this.seatedAge = this.age;
		this.lerpSteps = 0;
		setPosition(at);
		setYaw(yaw);
		seatedBefore();
	}

	private void seatedBefore() {
		this.prevX = this.seatedFrom.x;
		this.prevY = this.seatedFrom.y;
		this.prevZ = this.seatedFrom.z;
		this.lastRenderX = this.seatedFrom.x;
		this.lastRenderY = this.seatedFrom.y;
		this.lastRenderZ = this.seatedFrom.z;
		this.prevYaw = this.seatedYawFrom;
	}
	/** How far below a surface feet may be and still step up onto it. */
	static final double DECK_STEP = 0.5;

	@Override
	public float getStepHeight() {
		return isUpset() ? 0.3f : this.spec.step;
	}

	@Override
	protected MoveEffect getMoveEffect() {
		return MoveEffect.EVENTS;
	}

	// ------------------------------------------------------------------ server

	boolean atStop = true;

	void serverTick() {
		this.winch.serverTick();
		if (this.bog > 0.25f && this.age % 100 == 7 && Math.abs(this.speed) < 0.5f && this.throttle > 0.4f
				&& getControllingPassenger() instanceof net.minecraft.server.network.ServerPlayerEntity stuck) {
			stuck.sendMessage(net.minecraft.text.Text.translatable("golfgti.msg.bogged"), true);
		}
		if (this.age % 20 == 1) {
			boolean may = getWorld().getGameRules().getBoolean(GameRules.DO_MOB_GRIEFING)
					&& !(getControllingPassenger() instanceof PlayerEntity driver && !driver.canModifyBlocks());
			this.dataTracker.set(MAY_SMASH, may);
		}
		// Empty seats have no belt done up, so whoever gets in next starts unbelted. Checked here rather than on getting
		// in, as occupants saved with the car climb back in after its belts have been read
		int worn = this.dataTracker.get(BELTS) & (1 << getPassengerList().size()) - 1;
		if (worn != this.dataTracker.get(BELTS)) {
			this.dataTracker.set(BELTS, worn);
		}
		int engine = getEngineState();
		if (engine == ENGINE_CRANKING && --this.crankTicks <= 0) {
			// A damaged engine may need several attempts
			float health = getEngineHealth();
			boolean fires = getFuel() > 0 && getFluidHeight(FluidTags.WATER) < this.spec.ford && health > 0.05f && this.random.nextFloat() < 0.35f + health * 1.3f;
			this.dataTracker.set(ENGINE, fires ? ENGINE_RUNNING : ENGINE_OFF);
			if (fires && getControllingPassenger() == null) {
				this.rpm = (float) this.spec.rpm(1400);
			}
		} else if (engine == ENGINE_RUNNING) {
			double kw = torqueAt(this.rpm) * this.throttle * this.rpm / 9549.0;
			float fuel = getFuel() - (float) ((0.00028 * this.spec.fuelIdle + kw * 0.000105 * this.spec.fuelPower) / 20);
			this.dataTracker.set(FUEL, Math.max(0f, fuel));
			if (fuel <= 0 || getFluidHeight(FluidTags.WATER) > this.spec.ford) {
				this.dataTracker.set(ENGINE, ENGINE_OFF);
				playSound(SoundEvents.BLOCK_FIRE_EXTINGUISH, 0.6f, 0.7f);
			}
		}
		float absSpeed = Math.abs(this.speed);
		if (absSpeed > 0.05f) {
			this.dataTracker.set(ODOMETER, getOdometer() + absSpeed / 20000f);
		}
		if (getControllingPassenger() == null && hasSwitch(F_HORN)) {
			setSwitch(F_HORN, false);
		}
		// A patrol car left standing keeps its lights going, but not its siren
		if (this.spec.siren && getControllingPassenger() == null && hasSwitch(F_SIREN)) {
			setSwitch(F_SIREN, false);
		}

		this.recentSpeed = Math.max(absSpeed, this.recentSpeed * 0.9f);
		if (this.impactGuard > 0) {
			this.impactGuard--;
		}
		tickHitParts();
		tickWear(absSpeed);
		tickDamage();
		Traffic.tick(this);
		this.machinery.serverTick();

		if (absSpeed > 3f) {
			runOver(absSpeed);
		}
		tickTiming();
		if (this.age % 2 == 0) {
			updateGlow();
		}
		if (this.damageTaken > 0) {
			this.damageTaken -= 0.25f;
		}
	}

	// ------------------------------------------------------------------ crash damage

	/** Effect kinds of {@link CrashFxPayload}. */
	public static final int FX_METAL = 1;
	public static final int FX_GLASS = 2;
	public static final int FX_SPARKS = 4;
	public static final int FX_BLAST = 8;

	/** Keeps invisible light blocks where the headlights land so the road ahead is really lit. */
	void updateGlow() {
		if (getLights() != LIGHTS_LOW && this.glow.isEmpty()) {
			return;
		}
		Set<BlockPos> wanted = new HashSet<>();
		if (getLights() == LIGHTS_LOW && !isRemoved() && !(isBroken(P_HEAD_L) && isBroken(P_HEAD_R)) && !isBroken(P_FRONT_CLIP)) {
			World world = getWorld();
			double yaw = Math.toRadians(getYaw());
			double fx = -Math.sin(yaw);
			double fz = Math.cos(yaw);
			Vec3d origin = getPos().add(fx * 2.3, 0.9, fz * 2.3);
			double[] reach = isHighBeamOn() ? new double[] {4, 9, 15, 22} : new double[] {4, 9};
			for (double distance : reach) {
				Vec3d target = origin.add(fx * distance, 0, fz * distance);
				BlockHitResult hit = world.raycast(new RaycastContext(origin, target, RaycastContext.ShapeType.COLLIDER, RaycastContext.FluidHandling.NONE, this));
				boolean blocked = hit.getType() != HitResult.Type.MISS;
				Vec3d spot = blocked ? hit.getPos().subtract(fx * 0.6, 0, fz * 0.6) : target;
				BlockPos pos = BlockPos.ofFloored(spot);
				if (canGlowAt(pos)) {
					wanted.add(pos);
				} else if (canGlowAt(pos.up())) {
					wanted.add(pos.up());
				}
				if (blocked) {
					break;
				}
			}
		}
		for (BlockPos pos : this.glow) {
			if (!wanted.contains(pos) && getWorld().getBlockState(pos).isOf(GolfGti.HEADLIGHT_GLOW)) {
				getWorld().setBlockState(pos, Blocks.AIR.getDefaultState(), Block.NOTIFY_LISTENERS);
			}
		}
		HeadlightGlowBlock.release(getWorld(), this.glow);
		this.glow.clear();
		for (BlockPos pos : wanted) {
			if (getWorld().getBlockState(pos).isAir()) {
				getWorld().setBlockState(pos, GolfGti.HEADLIGHT_GLOW.getDefaultState(), Block.NOTIFY_LISTENERS);
			}
			this.glow.add(pos);
		}
		HeadlightGlowBlock.claim(getWorld(), this.glow);
	}

	boolean canGlowAt(BlockPos pos) {
		BlockState state = getWorld().getBlockState(pos);
		return state.isAir() || state.isOf(GolfGti.HEADLIGHT_GLOW);
	}

	@Override
	public void remove(RemovalReason reason) {
		if (!getWorld().isClient) {
			discardHitParts();
			if (reason.shouldDestroy()) {
				this.machinery.spillPile();
			}
			for (BlockPos pos : this.glow) {
				if (getWorld().getBlockState(pos).isOf(GolfGti.HEADLIGHT_GLOW)) {
					getWorld().setBlockState(pos, Blocks.AIR.getDefaultState(), Block.NOTIFY_LISTENERS);
				}
			}
			HeadlightGlowBlock.release(getWorld(), this.glow);
			this.glow.clear();
		}
		super.remove(reason);
	}

	@Override
	public boolean canHit() {
		return !isRemoved();
	}

	/** Wreckage in the road is run over and knocked aside, not crashed into. */
	@Override
	public boolean collidesWith(Entity other) {
		// Panels in the road are run over; half a car is an obstacle
		return !(other instanceof DebrisEntity debris && !debris.isShell()) && super.collidesWith(other);
	}

	@Override
	public boolean isCollidable() {
		return true;
	}

	@Override
	public boolean isPushable() {
		return false;
	}

	@Override
	public ItemStack getPickBlockStack() {
		return new ItemStack(this.spec.item());
	}

	@Override
	public Box getVisibilityBoundingBox() {
		double reach = Math.max(2.0, Math.max(this.spec.nose, -this.spec.tail) - this.spec.width / 2 + 1.0);
		return getBoundingBox().expand(reach, this.spec.height > 2f ? 1.4 : 0.6, reach);
	}

	// ------------------------------------------------------------------ torn body and hit cells

	int bodyKey = -1;
	List<double[]> bodyOutline;
	double bodyMass;
	HitParts.Cell[] bodyCells = new HitParts.Cell[0];
	final List<HitPartEntity> hitParts = new ArrayList<>();
	int hitPartsKey = -1;
	DamageSource lastBlast;

	// ------------------------------------------------------------------ passengers

	@Override
	protected boolean canAddPassenger(Entity passenger) {
		if (this.machinery.isCarried() || sceneHeld()) {
			return false;
		}
		return getPassengerList().size() < seatCount();
	}

	@Nullable
	@Override
	public LivingEntity getControllingPassenger() {
		return getFirstPassenger() instanceof PlayerEntity player ? player : null;
	}

	@Override
	protected void addPassenger(Entity passenger) {
		// Where they stood, relative to the car: they glide from there into the seat
		Vec3d from = passenger.getPos().subtract(getPos());
		this.boarding.put(passenger, new double[] {from.x, from.y, from.z, this.age, 0, 0, 0});
		super.addPassenger(passenger);
		// Sit down facing forwards, whichever way the player walked up to the door
		passenger.setYaw(getYaw());
		passenger.setHeadYaw(getYaw());
		// Measures how far off they are, so that the first frame already draws them there
		updatePassengerPosition(passenger);
		if (!getWorld().isClient) {
			playSound(GolfGti.DOOR, 0.8f, 1.0f);
		}
	}

	@Override
	protected void removePassenger(Entity passenger) {
		int seat = getPassengerList().indexOf(passenger);
		super.removePassenger(passenger);
		if (!getWorld().isClient && seat >= 0) {
			// The others move up a seat, and their belts with them
			int belts = this.dataTracker.get(BELTS);
			this.dataTracker.set(BELTS, belts & (1 << seat) - 1 | belts >> seat + 1 << seat);
		}
		if (!getWorld().isClient && !isRemoved()) {
			playSound(GolfGti.DOOR, 0.8f, 0.92f);
		}
	}

	/** How far a flattened roof presses the occupants down. */
	public static final float ROOF_CRUSH = 0.45f;

	/** The furthest a motorcycle leans over in a corner, in degrees. */
	public static final float BIKE_MAX_LEAN = 42f;
	/** A change of speed at which a motorcycle goes down and throws its riders, in m/s (about 25 km/h). */
	static final float BIKE_FALL = 7f;

	/** Where a seat is in the car: across, up and along. */
	public double[] seat(int index) {
		return this.spec.seats[MathHelper.clamp(index, 0, this.spec.seats.length - 1)];
	}

	@Override
	protected Vec3d getPassengerAttachmentPos(Entity passenger, EntityDimensions dimensions, float scaleFactor) {
		double[] seat = this.spec.seats[MathHelper.clamp(getPassengerList().indexOf(passenger), 0, this.spec.seats.length - 1)];
		// The occupants go up and down with a body that the workshop has lowered or lifted
		double lift = (Double.isNaN(this.visualY) ? 0 : this.visualY - getY()) - Tuning.rideDrop(this.spec, getMods());
		// Under a flattened roof the occupants are pressed down into their seats
		// Taller mobs ride lower than a player; meet them half way, between legs through the floor and a head through the roof
		double sit = Math.max(0.0, passenger.getVehicleAttachmentPos(this).y - 0.6) * 0.5;
		Vec3d at = new Vec3d(seat[0], seat[1] + sit + lift - ROOF_CRUSH * getZoneDamage(Z_ROOF), seat[2]);
		if (this.roll != 0f || this.tumblePitch != 0f) {
			// The head stays where it belongs inside the turned-over car; the renderer turns the body about it
			Vector3f head = new Vector3f((float) at.x, (float) (at.y + HEAD_HEIGHT - this.spec.rollPivot), (float) at.z)
					.rotateZ(this.roll * MathHelper.RADIANS_PER_DEGREE).rotateX(-this.tumblePitch * MathHelper.RADIANS_PER_DEGREE);
			at = new Vec3d(head.x, head.y + this.spec.rollPivot + rollRise(this.roll, this.tumblePitch) - HEAD_HEIGHT, head.z);
		}
		return at.rotateY((float) -Math.toRadians(getYaw()));
	}

	/** How long getting in takes, in ticks. */
	static final int BOARD_TICKS = 8;
	/** How long an occupant takes to settle at the controls after getting in, in ticks; the figure is posed by it. */
	public static final float SETTLE_TICKS = 14f;
	/** Per occupant who is getting in: where they stood, when they got in, and how far that is from the seat. */
	private final java.util.Map<Entity, double[]> boarding = new java.util.WeakHashMap<>();

	/** Ticks since an occupant got in, or a very long time once they have settled. */
	public float boardedFor(Entity passenger, float tickDelta) {
		double[] from = this.boarding.get(passenger);
		return from != null ? Math.max(0f, this.age + tickDelta - (float) from[3]) : Float.MAX_VALUE;
	}

	/** How far an occupant who is getting in still is from their seat, in the world's axes; null once seated. */
	@Nullable
	public Vec3d boardingOffset(Entity passenger, float tickDelta) {
		double[] from = this.boarding.get(passenger);
		float t = from != null ? (this.age + tickDelta - (float) from[3]) / BOARD_TICKS : 1f;
		if (t >= 1f || t < 0f) {
			return null;
		}
		double left = 1.0 - t * t * (3.0 - 2.0 * t);
		return new Vec3d(from[4] * left, from[5] * left, from[6] * left);
	}

	@Override
	protected void updatePassengerPosition(Entity passenger, PositionUpdater positionUpdater) {
		super.updatePassengerPosition(passenger, positionUpdater);
		double[] from = this.boarding.get(passenger);
		if (from != null) {
			float ticks = this.age - (float) from[3];
			float t = ticks / BOARD_TICKS;
			if (ticks >= SETTLE_TICKS || ticks < 0f) {
				this.boarding.remove(passenger);
			} else if (t < 1f) {
				// Ease in and out; a start further off than a door's reach would look like flying
				double left = 1.0 - t * t * (3.0 - 2.0 * t);
				Vec3d seat = passenger.getPos();
				Vec3d offset = getPos().add(from[0], from[1], from[2]).subtract(seat);
				if (offset.lengthSquared() <= 16.0) {
					from[4] = offset.x;
					from[5] = offset.y;
					from[6] = offset.z;
					positionUpdater.accept(passenger, seat.x + offset.x * left, seat.y + offset.y * left, seat.z + offset.z * left);
				}
			}
		}
		if (passenger.getType().isIn(net.minecraft.registry.tag.EntityTypeTags.CAN_TURN_IN_BOATS)) {
			return;
		}
		passenger.setYaw(passenger.getYaw() + this.yawDelta);
		passenger.setHeadYaw(passenger.getHeadYaw() + this.yawDelta);
		clampPassengerYaw(passenger);
	}

	void clampPassengerYaw(Entity passenger) {
		passenger.setBodyYaw(getYaw());
		float offset = MathHelper.wrapDegrees(passenger.getYaw() - getYaw());
		float clamped = MathHelper.clamp(offset, -130f, 130f);
		passenger.prevYaw += clamped - offset;
		passenger.setYaw(passenger.getYaw() + clamped - offset);
		passenger.setHeadYaw(passenger.getYaw());
	}

	@Override
	public void onPassengerLookAround(Entity passenger) {
		clampPassengerYaw(passenger);
	}

	@Override
	public Vec3d updatePassengerForDismount(LivingEntity passenger) {
		int index = Math.max(0, getPassengerList().indexOf(passenger));
		double[] seat = this.spec.seats[Math.min(index, this.spec.seats.length - 1)];
		double side = seat[0] >= 0 ? 1 : -1;
		// Step out of the nearest door, or the far one if that side is blocked
		for (double x : new double[] {side * this.spec.doorX, -side * this.spec.doorX}) {
			Vec3d spot = toWorld(x, 0, seat[2]);
			for (BlockPos pos : new BlockPos[] {BlockPos.ofFloored(spot), BlockPos.ofFloored(spot).down()}) {
				double height = getWorld().getDismountHeight(pos);
				if (!Dismounting.canDismountInBlock(height)) {
					continue;
				}
				Vec3d target = new Vec3d(spot.x, pos.getY() + height, spot.z);
				for (EntityPose pose : passenger.getPoses()) {
					Box box = passenger.getBoundingBox(pose);
					if (Dismounting.canPlaceEntityAt(getWorld(), passenger, box.offset(target))) {
						passenger.setPose(pose);
						return target;
					}
				}
			}
		}
		return super.updatePassengerForDismount(passenger);
	}

	// ------------------------------------------------------------------ interpolation

	@Override
	public void updateTrackedPositionAndAngles(double x, double y, double z, float yaw, float pitch, int interpolationSteps) {
		this.lerpX = x;
		this.lerpY = y;
		this.lerpZ = z;
		this.lerpYaw = yaw;
		this.lerpPitch = pitch;
		this.lerpSteps = Math.max(interpolationSteps, 3);
	}

	@Override
	public double getLerpTargetX() {
		return this.lerpSteps > 0 ? this.lerpX : getX();
	}

	@Override
	public double getLerpTargetY() {
		return this.lerpSteps > 0 ? this.lerpY : getY();
	}

	@Override
	public double getLerpTargetZ() {
		return this.lerpSteps > 0 ? this.lerpZ : getZ();
	}

	@Override
	public float getLerpTargetYaw() {
		return this.lerpSteps > 0 ? (float) this.lerpYaw : getYaw();
	}

	@Override
	public float getLerpTargetPitch() {
		return this.lerpSteps > 0 ? (float) this.lerpPitch : getPitch();
	}

	// ------------------------------------------------------------------ components

	final Gearbox gearbox = new Gearbox(this);
	final CarPhysics physics = new CarPhysics(this);
	final BlockSmash smash = new BlockSmash(this);
	final CarCollision collision = new CarCollision(this);
	final Winch winch = new Winch(this);
	final Rally rally = new Rally(this);
	final CrashDamage crash = new CrashDamage(this);
	final BodyWork bodywork = new BodyWork(this);
	final CarOwnership ownership = new CarOwnership(this);
	final CarClient client = new CarClient(this);
	final CarInteraction interaction = new CarInteraction(this);
	final CarSave save = new CarSave(this);
	final CarBody body = new CarBody(this);

	double torqueAt(double rpm) { return gearbox.torqueAt(rpm); }
	double maxSteerAngle(double absSpeed, double grip) { return gearbox.maxSteerAngle(absSpeed, grip); }
	public int gearGate(int target) { return gearbox.gearGate(target); }
	public boolean selectGear(int gear) { return gearbox.selectGear(gear); }
	public void handleEngineRequest(int action) { gearbox.handleEngineRequest(action); }
	void simulate() { physics.simulate(); }
	boolean isUpset() { return physics.isUpset(); }
	void busTick() { physics.busTick(); }
	void tickTiming() { physics.tickTiming(); }
	public boolean isBladeDown() { return smash.isBladeDown(); }
	public boolean crushes() { return smash.crushes(); }
	public void smashFromDriver(BlockPos pos, ServerPlayerEntity player) { smash.smashFromDriver(pos, player); }
	void keepClear() { collision.keepClear(); }
	public double outlineHit(Vec3d from, Vec3d to) { return collision.outlineHit(from, to); }
	void runOver(float absSpeed) { crash.runOver(absSpeed); }

	/** Client: something struck this car. Only the side that drives it gives way. */
	public void shoved(float dvx, float dvz, float turn) {
		if (isLogicalSideForUpdatingMovement() && Float.isFinite(dvx) && Float.isFinite(dvz) && Float.isFinite(turn)) {
			addVelocity(MathHelper.clamp(dvx, -60f, 60f) / 20.0, 0, MathHelper.clamp(dvz, -60f, 60f) / 20.0);
			this.spin = MathHelper.clamp(this.spin + turn, -14f, 14f);
		}
	}
	public void applyDriverImpact(CarImpactPayload impact) { crash.applyDriverImpact(impact); }
	List<Box> outlineBoxes() { return collision.outlineBoxes(); }
	void applyImpact(float forward, float lateral, float vertical, float roof, boolean solid) { crash.applyImpact(forward, lateral, vertical, roof, solid); }
	public int repairCost() { return bodywork.repairCost(); }
	public void workshopRepair() { bodywork.workshopRepair(); }
	void tickWear(float absSpeed) { bodywork.tickWear(absSpeed); }
	public boolean frontWheelsGo() { return bodywork.frontWheelsGo(); }
	public boolean rearWheelsGo() { return bodywork.rearWheelsGo(); }
	int seatCount() { return bodywork.seatCount(); }
	@Override
	public void onStruckByLightning(ServerWorld world, LightningEntity lightning) { bodywork.onStruckByLightning(world, lightning); }
	int rearDoors() { return bodywork.rearDoors(); }
	void tickDamage() { bodywork.tickDamage(); }
	void repair() { bodywork.repair(); }
	public void setOwner(ServerPlayerEntity player) { ownership.setOwner(player); }
	public void clearOwner() { ownership.clearOwner(); }
	public boolean isOwner(PlayerEntity player) { return ownership.isOwner(player); }
	public boolean hasKey(PlayerEntity player) { return ownership.hasKey(player); }
	public boolean canAccess(PlayerEntity player) { return ownership.canAccess(player); }
	public static ItemStack createKey(GolfEntity car) { return CarOwnership.createKey(car); }
	public void setLocked(boolean locked) { ownership.setLocked(locked); }
	void clientTick() { client.clientTick(); }
	void flap(int panel, boolean loose, float target) { client.flap(panel, loose, target); }
	Vec3d toWorld(double x, double y, double z) { return client.toWorld(x, y, z); }
	public void handleAction(int action, ServerPlayerEntity player) { interaction.handleAction(action, player); }
	@Override
	public ActionResult interact(PlayerEntity player, Hand hand) { return interaction.interact(player, hand); }
	@Override
	public boolean damage(DamageSource source, float amount) { return interaction.damage(source, amount); }
	@Override
	protected void writeCustomDataToNbt(NbtCompound nbt) { save.write(nbt); }
	@Override
	protected void readCustomDataFromNbt(NbtCompound nbt) { save.read(nbt); }
	public List<double[]> outline() { return body.outline(); }
	public double outlineNose() { return body.outlineNose(); }
	public double outlineTail() { return body.outlineTail(); }
	public double[] sliceAt(double along) { return body.sliceAt(along); }
	public double mass() { return body.mass(); }
	public HitParts.Cell[] hitCells() { return body.hitCells(); }
	void tickHitParts() { body.tickHitParts(); }
	void discardHitParts() { body.discardHitParts(); }
	public boolean damageThroughPart(DamageSource source, float amount) { return body.damageThroughPart(source, amount); }
}
