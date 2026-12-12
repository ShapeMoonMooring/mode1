package dev.golfgti.client.radio;

import dev.golfgti.entity.GolfEntity;
import dev.golfgti.net.RadioPayload;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.ArrayDeque;
import java.util.Arrays;
import java.nio.file.Files;
import java.io.OutputStream;
import java.io.IOException;
import dev.golfgti.net.TrackRequestPayload;
import dev.golfgti.net.TrackChunkPayload;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import net.minecraft.entity.Entity;
import org.lwjgl.glfw.GLFW;

/**
 * Plays the head units of the cars around the player. Each car's server-side state names a track; if this
 * computer has a file of that name it is played, otherwise that car stays silent here.
 */
public final class RadioPlayer {
	private static final class Playing {
		RadioSound sound;
		String track;
		int seq;
		boolean heard;
		boolean advanced;
		boolean asked;
	}

	/** Whether the head unit picks the next track at random. */
	public static boolean shuffle;

	// A file on its way to the server for those who lack it, and files on their way here
	private static String uploading;
	private static byte[] upload;
	private static int uploaded;
	private static final Map<String, byte[][]> incoming = new HashMap<>();
	/** Tracks this client asked the server for and is still waiting on, with the tick it asked at. */
	private static final Map<String, Long> requested = new HashMap<>();
	/** The tracks this player chose from a head unit lately; the only ones they will upload unasked. */
	private static final java.util.LinkedHashSet<String> chosen = new java.util.LinkedHashSet<>();
	private static final int MAX_REQUESTED = 16;
	private static final long REQUEST_TICKS = 6000;
	private static final long MAX_BUFFERED = 32L << 20;
	private static final long MAX_SHARED = 256L << 20;
	private static long ticks;

	private static final Map<GolfEntity, Playing> playing = new WeakHashMap<>();
	private static KeyBinding openKey;

	private RadioPlayer() {
	}

	public static void register() {
		openKey = KeyBindingHelper.registerKeyBinding(new KeyBinding("key.golfgti.radio", InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_Z, "key.categories.golfgti"));
		TrackLibrary.rescan();
		ClientTickEvents.END_CLIENT_TICK.register(RadioPlayer::tick);
		ClientPlayNetworking.registerGlobalReceiver(TrackRequestPayload.ID, (payload, context) -> offer(payload.track()));
		ClientPlayNetworking.registerGlobalReceiver(TrackChunkPayload.ID, (payload, context) -> receive(payload));
		ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> reset());
	}

	/** Sends a head unit command for the car the player is sitting in. */
	public static void send(String track, int volume, boolean restart) {
		if (!track.isEmpty()) {
			chosen.remove(track);
			chosen.add(track);
			if (chosen.size() > 8) {
				chosen.remove(chosen.iterator().next());
			}
		}
		ClientPlayNetworking.send(new RadioPayload(track, volume, restart, -1));
	}

	/** Moves the playing track to a position in seconds. */
	public static void seek(GolfEntity car, float seconds) {
		ClientPlayNetworking.send(new RadioPayload(car.getRadioTrack(), car.getRadioVolume(), false, Math.max(0, Math.round(seconds * 20f))));
	}

	/** The server asks for a track this player chose, for somebody who does not have it. One file goes at a time. */
	private static void offer(String track) {
		if (!uploadable(track)) {
			return;
		}
		if (!wanted.contains(track) && wanted.size() < 8) {
			wanted.add(track);
		}
	}

	private static final ArrayDeque<String> wanted = new ArrayDeque<>();

	/** Only a track this player chose, or one that is playing in the car they sit in, is theirs to hand out. */
	private static boolean uploadable(String track) {
		if (chosen.contains(track)) {
			return true;
		}
		MinecraftClient client = MinecraftClient.getInstance();
		return client.player != null && client.player.getVehicle() instanceof GolfEntity car && car.getRadioTrack().equals(track);
	}

	private static void reset() {
		incoming.clear();
		requested.clear();
		chosen.clear();
		wanted.clear();
		playing.clear();
		uploading = null;
		upload = null;
	}

	private static void startUpload() {
		String track = wanted.poll();
		Path file = track == null ? null : TrackLibrary.find(track);
		try {
			if (file == null || Files.size(file) > (long) TrackChunkPayload.CHUNK * TrackChunkPayload.MAX_CHUNKS) {
				return;
			}
			upload = Files.readAllBytes(file);
			uploading = track;
			uploaded = 0;
		} catch (IOException e) {
			upload = null;
		}
	}

	private static void pump() {
		if (uploading == null) {
			startUpload();
		}
		if (uploading == null) {
			return;
		}
		int count = Math.max(1, (upload.length + TrackChunkPayload.CHUNK - 1) / TrackChunkPayload.CHUNK);
		for (int i = 0; i < 2 && uploaded < count; i++, uploaded++) {
			int from = uploaded * TrackChunkPayload.CHUNK;
			ClientPlayNetworking.send(new TrackChunkPayload(uploading, uploaded, count, Arrays.copyOfRange(upload, from, Math.min(upload.length, from + TrackChunkPayload.CHUNK))));
		}
		if (uploaded >= count) {
			uploading = null;
			upload = null;
		}
	}

	/** A piece of a track this client asked for; the last piece completes the file in the shared playlist. */
	private static void receive(TrackChunkPayload payload) {
		String track = payload.track();
		if (!requested.containsKey(track) || !TrackLibrary.isSafe(track) || payload.count() < 1 || payload.count() > TrackChunkPayload.MAX_CHUNKS
				|| payload.index() < 0 || payload.index() >= payload.count()) {
			return;
		}
		byte[][] pieces = incoming.get(track);
		if (pieces == null) {
			if (buffered() + (long) payload.count() * TrackChunkPayload.CHUNK > MAX_BUFFERED) {
				return;
			}
			pieces = new byte[payload.count()][];
			incoming.put(track, pieces);
		}
		if (pieces.length != payload.count()) {
			incoming.remove(track);
			requested.remove(track);
			return;
		}
		pieces[payload.index()] = payload.data();
		for (byte[] piece : pieces) {
			if (piece == null) {
				return;
			}
		}
		incoming.remove(track);
		requested.remove(track);
		try {
			store(track, pieces);
			// Cars that were silent for want of this file get another go
			playing.values().removeIf(state -> state.sound == null && state.track.equals(track));
		} catch (IOException e) {
			// Then that car stays silent here
		}
	}

	/** What the unfinished transfers can come to, counting each as if every piece were full. */
	private static long buffered() {
		long total = 0;
		for (byte[][] pieces : incoming.values()) {
			total += (long) pieces.length * TrackChunkPayload.CHUNK;
		}
		return total;
	}

	/** Writes a finished transfer beside its destination and moves it into place, never over a file that is there. */
	private static void store(String track, byte[][] pieces) throws IOException {
		long size = 0;
		for (byte[] piece : pieces) {
			size += piece.length;
		}
		Path folder = TrackLibrary.folder().resolve(TrackLibrary.SHARED);
		Files.createDirectories(folder);
		Path file = folder.resolve(TrackLibrary.fileName(track));
		if (Files.exists(file) || size > MAX_SHARED) {
			return;
		}
		makeRoom(folder, size);
		Path temp = Files.createTempFile(folder, "incoming", ".part");
		try {
			try (OutputStream out = Files.newOutputStream(temp)) {
				for (byte[] piece : pieces) {
					out.write(piece);
				}
			}
			Files.move(temp, file);
		} finally {
			Files.deleteIfExists(temp);
		}
		TrackLibrary.forget(file);
		TrackLibrary.rescan();
	}

	/** Deletes the oldest shared files until there is room for another of the given size. */
	private static void makeRoom(Path folder, long size) throws IOException {
		List<Path> files;
		try (java.util.stream.Stream<Path> stream = Files.list(folder)) {
			files = new ArrayList<>(stream.filter(Files::isRegularFile).toList());
		}
		files.sort(Comparator.comparingLong(file -> {
			try {
				return Files.getLastModifiedTime(file).toMillis();
			} catch (IOException e) {
				return 0L;
			}
		}));
		long total = size;
		for (Path file : files) {
			total += Files.size(file);
		}
		for (Path file : files) {
			if (total <= MAX_SHARED) {
				break;
			}
			total -= Files.size(file);
			Files.deleteIfExists(file);
			TrackLibrary.forget(file);
		}
	}

	private static void tick(MinecraftClient client) {
		if (client.world == null || client.player == null) {
			stopAll(client);
			return;
		}
		while (openKey.wasPressed()) {
			if (client.player.getVehicle() instanceof GolfEntity car && client.currentScreen == null) {
				client.setScreen(new HeadUnitScreen(car));
			}
		}
		ticks++;
		requested.values().removeIf(at -> ticks - at > REQUEST_TICKS);
		pump();
		if (client.isPaused()) {
			return;
		}

		for (Entity entity : client.world.getEntities()) {
			if (!(entity instanceof GolfEntity car)) {
				continue;
			}
			String track = car.getRadioTrack();
			Playing state = playing.get(car);
			boolean near = client.player.getVehicle() == car || client.player.distanceTo(car) < RadioSound.RANGE * 1.5f;
			if (track.isEmpty() || !near) {
				if (state != null) {
					stop(client, state);
					playing.remove(car);
				}
				continue;
			}
			if (state == null || !state.track.equals(track) || state.seq != car.getRadioSeq()) {
				if (state != null) {
					stop(client, state);
				}
				state = new Playing();
				state.track = track;
				state.seq = car.getRadioSeq();
				Path file = TrackLibrary.find(track);
				if (file != null) {
					state.sound = new RadioSound(car, file);
					client.getSoundManager().play(state.sound);
				} else if (!state.asked && ClientPlayNetworking.canSend(TrackRequestPayload.ID) && (requested.containsKey(track) || requested.size() < MAX_REQUESTED)) {
					state.asked = true;
					requested.put(track, ticks);
					ClientPlayNetworking.send(new TrackRequestPayload(car.getId(), track));
				}
				playing.put(car, state);
			} else if (state.sound != null) {
				boolean audible = client.getSoundManager().isPlaying(state.sound);
				state.heard |= audible;
				// When a track ends, the foremost occupant's head unit moves on to the next one
				if (state.heard && !audible && !state.advanced && car.getFirstPassenger() == client.player) {
					state.advanced = true;
					String next = TrackLibrary.neighbour(track, 1, shuffle);
					if (next != null) {
						send(next, car.getRadioVolume(), true);
					}
				}
			}
		}
		for (Iterator<Map.Entry<GolfEntity, Playing>> it = playing.entrySet().iterator(); it.hasNext();) {
			Map.Entry<GolfEntity, Playing> entry = it.next();
			if (entry.getKey().isRemoved() || entry.getKey().getWorld() != client.world) {
				stop(client, entry.getValue());
				it.remove();
			}
		}
	}

	private static void stop(MinecraftClient client, Playing state) {
		if (state.sound != null) {
			client.getSoundManager().stop(state.sound);
		}
	}

	private static void stopAll(MinecraftClient client) {
		for (Playing state : playing.values()) {
			stop(client, state);
		}
		playing.clear();
	}
}
