package dev.golfgti.entity;

import dev.golfgti.GolfGti;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.block.BlockState;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.MarkerEntity;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.network.packet.s2c.play.SubtitleS2CPacket;
import net.minecraft.network.packet.s2c.play.TitleFadeS2CPacket;
import net.minecraft.network.packet.s2c.play.TitleS2CPacket;
import net.minecraft.registry.RegistryWrapper;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.math.Box;
import net.minecraft.world.PersistentState;

/**
 * A rally stage, run against the clock from a start to a finish that is somewhere else. The car stops on the
 * {@link GolfGti#STAGE_START start blocks}, is counted down and sent off; the clock stops when it crosses the
 * {@link GolfGti#STAGE_FINISH finish blocks} without having to stop. Sector markers on the way give splits, and
 * everybody's best time on each stage is kept with the world.
 *
 * <p>A stage built by one of the mod's commands also carries its pace notes, as markers in the road: each is read
 * out to the driver, as a co-driver would, when the car comes within a few seconds of it.
 */
final class Rally {
	/** Ticks from "ready" to "go": a second to settle, then three, two, one. */
	static final int COUNTDOWN = 80;
	/** Leaving before "go" costs ten seconds. */
	static final long JUMP_START = 200;
	/** Scoreboard tags of the markers a stage's command leaves in the road. */
	static final String STAGE_TAG = "golfgti_stage";
	static final String NOTE_TAG = "golfgti_note";
	/** Two notes this close together, in blocks, are read out as one: the first "into" the second. */
	static final double INTO = 45.0;

	private static final int IDLE = 0;
	private static final int COUNTING = 1;
	private static final int RUNNING = 2;

	private final GolfEntity car;
	private int phase = IDLE;
	private int count;
	private long start;
	private long split;
	private long penalty;
	private int sectors;
	private int lastNote;
	private String stage = "";

	Rally(GolfEntity car) {
		this.car = car;
	}

	void reset() {
		this.phase = IDLE;
	}

	boolean running() {
		return this.phase == RUNNING;
	}

	/** Once a tick on the server while somebody is driving. */
	void tick(ServerPlayerEntity driver, BlockState under, boolean sectorCrossed) {
		if (!(car.getWorld() instanceof ServerWorld world)) {
			return;
		}
		boolean onStart = under.isOf(GolfGti.STAGE_START);
		boolean still = Math.abs(car.speed) < 0.3f;
		long now = world.getTime();
		switch (this.phase) {
			case COUNTING -> {
				if (!onStart) {
					this.penalty = JUMP_START;
					go(driver, now);
					driver.sendMessage(Text.translatable("golfgti.msg.stage_jump").formatted(Formatting.RED), false);
					return;
				}
				this.count--;
				if (this.count == 0) {
					this.penalty = 0;
					go(driver, now);
					title(driver, Text.translatable("golfgti.msg.stage_go").formatted(Formatting.GREEN), Text.empty());
					car.playSound(SoundEvents.BLOCK_NOTE_BLOCK_PLING.value(), 1.0f, 2.0f);
				} else if (this.count <= 60 && this.count % 20 == 0) {
					title(driver, Text.literal(Integer.toString(this.count / 20)).formatted(Formatting.YELLOW), Text.empty());
					car.playSound(SoundEvents.BLOCK_NOTE_BLOCK_PLING.value(), 1.0f, 1.0f);
				}
			}
			case RUNNING -> {
				if (under.isOf(GolfGti.STAGE_FINISH)) {
					finish(driver, world, now);
				} else if (onStart && still && now - this.start > 100) {
					// Back on the line: the run is given up and another begins
					ready(driver, world);
				} else if (sectorCrossed) {
					this.sectors++;
					driver.sendMessage(Text.translatable("golfgti.msg.stage_split", this.sectors, CarPhysics.lapTime(now - this.split), CarPhysics.lapTime(now - this.start)), true);
					this.split = now;
				} else if (car.age % 4 == 0) {
					callNote(driver, world);
				}
			}
			default -> {
				if (onStart && still) {
					ready(driver, world);
				} else if (onStart && car.age % 40 == 0) {
					driver.sendMessage(Text.translatable("golfgti.msg.stage_stop"), true);
				}
			}
		}
	}

	private void ready(ServerPlayerEntity driver, ServerWorld world) {
		this.phase = COUNTING;
		this.count = COUNTDOWN;
		this.stage = stageAt(world);
		Times.Entry record = Times.of(world.getServer()).record(this.stage);
		Text name = stageName(this.stage);
		title(driver, name, record == null ? Text.translatable("golfgti.msg.stage_ready")
				: Text.translatable("golfgti.msg.stage_record", CarPhysics.lapTime(record.ticks), record.name));
	}

	private void go(ServerPlayerEntity driver, long now) {
		this.phase = RUNNING;
		this.start = now;
		this.split = now;
		this.sectors = 0;
		this.lastNote = -1;
	}

	private void finish(ServerPlayerEntity driver, ServerWorld world, long now) {
		this.phase = IDLE;
		long time = now - this.start + this.penalty;
		Times times = Times.of(world.getServer());
		Times.Entry record = times.record(this.stage);
		long before = times.best(this.stage, driver.getUuid());
		times.put(this.stage, driver.getUuid(), driver.getGameProfile().getName(), time);
		Text name = stageName(this.stage);
		String shown = CarPhysics.lapTime(time);
		if (record == null || time < record.ticks) {
			world.getServer().getPlayerManager().broadcast(Text.translatable("golfgti.msg.stage_new_record", driver.getDisplayName(), name, shown).formatted(Formatting.GOLD), false);
		} else if (before < 0 || time < before) {
			driver.sendMessage(Text.translatable("golfgti.msg.stage_best", name, shown, CarPhysics.lapTime(record.ticks), record.name).formatted(Formatting.GREEN), false);
		} else {
			driver.sendMessage(Text.translatable("golfgti.msg.stage_time", name, shown, CarPhysics.lapTime(before), CarPhysics.lapTime(record.ticks), record.name), false);
		}
		if (this.penalty > 0) {
			driver.sendMessage(Text.translatable("golfgti.msg.stage_penalty").formatted(Formatting.RED), false);
		}
		title(driver, Text.literal(shown).formatted(Formatting.GOLD), name);
		car.playSound(SoundEvents.BLOCK_NOTE_BLOCK_PLING.value(), 1.0f, 1.5f);
	}

	private static void title(ServerPlayerEntity driver, Text title, Text subtitle) {
		driver.networkHandler.sendPacket(new TitleFadeS2CPacket(0, 25, 8));
		driver.networkHandler.sendPacket(new SubtitleS2CPacket(subtitle));
		driver.networkHandler.sendPacket(new TitleS2CPacket(title));
	}

	static Text stageName(String stage) {
		return Text.translatableWithFallback("golfgti.stage." + stage, stage);
	}

	/** The name of the stage whose start this is: what its marker says, or where it is if it has none. */
	private String stageAt(ServerWorld world) {
		for (MarkerEntity marker : world.getEntitiesByType(EntityType.MARKER, Box.of(car.getPos(), 48, 24, 48), m -> m.getCommandTags().contains(STAGE_TAG))) {
			String name = tagValue(marker, "gs:");
			if (name != null) {
				return name;
			}
		}
		return car.getBlockX() + "," + car.getBlockZ();
	}

	private static String tagValue(MarkerEntity marker, String prefix) {
		for (String tag : marker.getCommandTags()) {
			if (tag.startsWith(prefix)) {
				return tag.substring(prefix.length());
			}
		}
		return null;
	}

	/** How far ahead a note is called, in blocks: about two and a half seconds at this speed, and never less than 28. */
	static double callDistance(double speed) {
		return Math.max(28.0, Math.abs(speed) * 2.6);
	}

	/**
	 * Reads out the next pace note once the car is near enough to it, and with it the one after if that follows
	 * closely ("right 4 into water"). Notes are numbered along the stage.
	 */
	private void callNote(ServerPlayerEntity driver, ServerWorld world) {
		double reach = callDistance(car.speed);
		double wide = reach * 1.6;
		Map<Integer, MarkerEntity> ahead = new HashMap<>();
		Map<Integer, String> codes = new HashMap<>();
		for (MarkerEntity marker : world.getEntitiesByType(EntityType.MARKER, Box.of(car.getPos(), 2 * wide, 24, 2 * wide), m -> m.getCommandTags().contains(NOTE_TAG))) {
			String value = tagValue(marker, "gn:");
			int colon = value == null ? -1 : value.indexOf(':');
			if (colon < 1) {
				continue;
			}
			try {
				int index = Integer.parseInt(value.substring(0, colon));
				ahead.put(index, marker);
				codes.put(index, value.substring(colon + 1));
			} catch (NumberFormatException e) {
				// Not one of ours
			}
		}
		// The road doubles back on itself in a hairpin: only the next note, or the one after a note that was missed
		int index = -1;
		for (int i = this.lastNote + 1; i <= this.lastNote + 2 && index < 0; i++) {
			if (ahead.containsKey(i) && ahead.get(i).squaredDistanceTo(car) < reach * reach) {
				index = i;
			}
		}
		if (index < 0) {
			return;
		}
		MarkerEntity next = ahead.get(index);
		int distance = (int) Math.round(Math.sqrt(next.squaredDistanceTo(car)) / 10.0) * 10;
		Text note = Text.translatable("golfgti.note." + codes.get(index));
		MarkerEntity after = ahead.get(index + 1);
		if (after != null && after.squaredDistanceTo(next) < INTO * INTO) {
			driver.sendMessage(Text.translatable("golfgti.msg.note_into", distance, note, Text.translatable("golfgti.note." + codes.get(index + 1))).formatted(Formatting.YELLOW), true);
			this.lastNote = index + 1;
		} else {
			driver.sendMessage(Text.translatable("golfgti.msg.note", distance, note).formatted(Formatting.YELLOW), true);
			this.lastNote = index;
		}
	}

	/** Everybody's best time on every stage, kept with the world. */
	static final class Times extends PersistentState {
		record Entry(String name, long ticks) {
		}

		private static final Type<Times> TYPE = new Type<>(Times::new, Times::read, null);
		private final Map<String, Map<UUID, Entry>> stages = new HashMap<>();

		static Times of(MinecraftServer server) {
			return server.getOverworld().getPersistentStateManager().getOrCreate(TYPE, "golfgti_rally");
		}

		long best(String stage, UUID player) {
			Entry entry = this.stages.getOrDefault(stage, Map.of()).get(player);
			return entry == null ? -1 : entry.ticks;
		}

		Entry record(String stage) {
			Entry best = null;
			for (Entry entry : this.stages.getOrDefault(stage, Map.of()).values()) {
				if (best == null || entry.ticks < best.ticks) {
					best = entry;
				}
			}
			return best;
		}

		/** Keeps the time if it is the player's best there. */
		void put(String stage, UUID player, String name, long ticks) {
			Map<UUID, Entry> times = this.stages.computeIfAbsent(stage, s -> new HashMap<>());
			Entry old = times.get(player);
			if (old == null || ticks < old.ticks) {
				times.put(player, new Entry(name, ticks));
				markDirty();
			}
		}

		private static Times read(NbtCompound nbt, RegistryWrapper.WrapperLookup lookup) {
			Times out = new Times();
			for (String stage : nbt.getKeys()) {
				NbtCompound players = nbt.getCompound(stage);
				Map<UUID, Entry> times = new HashMap<>();
				for (String id : players.getKeys()) {
					NbtCompound entry = players.getCompound(id);
					try {
						times.put(UUID.fromString(id), new Entry(entry.getString("Name"), entry.getLong("Ticks")));
					} catch (IllegalArgumentException e) {
						// Not a player's id: left out
					}
				}
				out.stages.put(stage, times);
			}
			return out;
		}

		@Override
		public NbtCompound writeNbt(NbtCompound nbt, RegistryWrapper.WrapperLookup lookup) {
			this.stages.forEach((stage, times) -> {
				NbtCompound players = new NbtCompound();
				times.forEach((id, entry) -> {
					NbtCompound one = new NbtCompound();
					one.putString("Name", entry.name);
					one.putLong("Ticks", entry.ticks);
					players.put(id.toString(), one);
				});
				nbt.put(stage, players);
			});
			return nbt;
		}
	}
}
