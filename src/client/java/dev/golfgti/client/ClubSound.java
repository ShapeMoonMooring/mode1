package dev.golfgti.client;

import dev.golfgti.block.ClubSpeakerBlockEntity;
import dev.golfgti.village.Club;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.sound.MovingSoundInstance;
import net.minecraft.client.sound.SoundInstance;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.entity.Entity;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvent;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;

/**
 * The music of the Vanilla Unicorn, heard about its speakers. Two tracks run together, the music as it is in the
 * room and the same through a wall: which is heard, and how much of each, follows from whether anything stands
 * between the listener and the speaker. The murmur of the house is under the music where that is clear. The
 * time the music has run is kept, so that the dancers and the lights can keep to its beat.
 */
public final class ClubSound {
	/** Beyond this many blocks a speaker is not heard; within the nearer distance it is as loud as it gets. */
	private static final float RANGE = 44f;
	private static final float FULL = 5f;
	/** A wall between makes a speaker as quiet as one this many times further off. */
	private static final float WALL = 1.7f;
	/** Ticks of silence after the last speaker is out of earshot before the tracks are stopped. */
	private static final int LINGER = 100;
	/** What is heard starts a moment after it is asked for: the dancers are that much behind the clock. */
	private static final float LATENCY = 1.5f;

	private static Loop music;
	private static Loop muffled;
	private static Loop crowd;
	private static double played;
	private static long sampled;
	private static float muffle = 1f;
	private static float loud;
	private static int running;
	private static int silent;

	private ClubSound() {
	}

	public static void tick(MinecraftClient client) {
		ClientWorld world = client.world;
		Entity listener = client.getCameraEntity();
		if (world == null || listener == null) {
			ClubSpeakerBlockEntity.LOADED.clear();
			stop();
			return;
		}
		if (client.isPaused()) {
			// The sounds are held with the game, and the clock with them
			sampled = 0L;
			return;
		}
		ClubSpeakerBlockEntity.LOADED.removeIf(speaker -> speaker.isRemoved() || speaker.getWorld() != world);
		Vec3d ear = client.gameRenderer.getCamera().getPos();
		float best = 0f;
		boolean open = false;
		Vec3d from = null;
		for (ClubSpeakerBlockEntity speaker : ClubSpeakerBlockEntity.LOADED) {
			if (!speaker.on()) {
				continue;
			}
			Vec3d centre = speaker.getPos().toCenterPos();
			float distance = (float) centre.distanceTo(ear);
			if (distance > RANGE) {
				continue;
			}
			boolean clear = clear(world, listener, ear, centre, speaker.getPos());
			float level = level(clear ? distance : distance * WALL);
			if (level > best) {
				best = level;
				open = clear;
				from = centre;
			}
		}
		if (from == null) {
			if (music != null && ++silent > LINGER) {
				stop();
			}
			loud = 0f;
			quiet();
			return;
		}
		silent = 0;
		if (music == null || running > 40 && !client.getSoundManager().isPlaying(music)) {
			start(client);
		}
		running++;
		muffle += MathHelper.clamp((open ? 0f : 1f) - muffle, -0.1f, 0.1f);
		loud += (best - loud) * 0.3f;
		// Heard from a little overhead, so that standing beside a speaker does not put it all in one ear
		double across = Math.hypot(from.x - ear.x, from.z - ear.z);
		Vec3d at = from.add(0.0, 1.5 + 0.5 * across, 0.0);
		music.set(at, loud * (1f - muffle));
		muffled.set(at, loud * muffle);
		crowd.set(at, loud * (1f - muffle) * 0.45f);
		long now = System.nanoTime();
		if (sampled != 0L) {
			played += Math.min(4.0, (now - sampled) / 5.0e7);
		}
		sampled = now;
	}

	private static float level(float distance) {
		float far = MathHelper.clamp((distance - FULL) / (RANGE - FULL), 0f, 1f);
		return (1f - far) * (1f - far);
	}

	/** Whether the speaker is heard directly: a line to its middle or to just above it meets nothing. */
	private static boolean clear(ClientWorld world, Entity listener, Vec3d ear, Vec3d centre, BlockPos speaker) {
		for (double up = 0.0; up <= 1.0; up += 1.0) {
			var hit = world.raycast(new RaycastContext(ear, centre.add(0.0, up, 0.0), RaycastContext.ShapeType.COLLIDER, RaycastContext.FluidHandling.NONE, listener));
			if (hit.getType() == HitResult.Type.MISS || hit.getBlockPos().equals(speaker)) {
				return true;
			}
		}
		return false;
	}

	private static void start(MinecraftClient client) {
		stop();
		music = new Loop(Club.MUSIC, SoundCategory.RECORDS);
		muffled = new Loop(Club.MUSIC_MUFFLED, SoundCategory.RECORDS);
		crowd = new Loop(Club.CROWD, SoundCategory.AMBIENT);
		client.getSoundManager().play(music);
		client.getSoundManager().play(muffled);
		client.getSoundManager().play(crowd);
		played = 0.0;
		sampled = 0L;
		running = 0;
	}

	private static void quiet() {
		if (music != null) {
			music.set(null, 0f);
			muffled.set(null, 0f);
			crowd.set(null, 0f);
		}
	}

	public static void stop() {
		if (music != null) {
			music.end();
			muffled.end();
			crowd.end();
		}
		music = muffled = crowd = null;
		silent = 0;
	}

	/** Whether the club's music is being heard, however faintly. */
	public static boolean playing() {
		return music != null && loud > 0.001f;
	}

	/**
	 * The time whatever keeps to the music goes by, in ticks: how long the track has run while it is heard, and
	 * otherwise the time given, so that a club with no speaker still dances.
	 */
	public static float clock(float otherwise) {
		if (!playing()) {
			return otherwise;
		}
		double since = sampled == 0L ? 0.0 : Math.min(2.0, (System.nanoTime() - sampled) / 5.0e7);
		return (float) (played + since) - LATENCY;
	}

	/** How hard the beat has just struck, from 1 on it down towards 0 before the next; 0 with no music. */
	public static float pulse() {
		if (!playing()) {
			return 0f;
		}
		float within = MathHelper.floorMod(clock(0f), Club.BEAT) / Club.BEAT;
		return (float) Math.exp(-4.0 * within);
	}

	private static final class Loop extends MovingSoundInstance {
		Loop(SoundEvent event, SoundCategory category) {
			super(event, category, SoundInstance.createRandom());
			this.repeat = true;
			this.repeatDelay = 0;
			this.attenuationType = SoundInstance.AttenuationType.NONE;
			this.volume = 0f;
		}

		void set(Vec3d at, float volume) {
			if (at != null) {
				this.x = at.x;
				this.y = at.y;
				this.z = at.z;
			}
			this.volume = volume;
		}

		void end() {
			setDone();
		}

		@Override
		public void tick() {
		}

		@Override
		public boolean shouldAlwaysPlay() {
			// Silent is not over: the two tracks must stay in step while one of them is not heard
			return true;
		}
	}
}
