package dev.golfgti;

import dev.golfgti.entity.GolfEntity;
import dev.golfgti.net.TrackChunkPayload;
import dev.golfgti.net.TrackRequestPayload;
import java.util.ArrayDeque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.entity.Entity;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;

/**
 * Passes track files from the player whose head unit is playing them to the players nearby who do not have them.
 * The server keeps the last few tracks in memory for a while, so that a file is uploaded once however many ask.
 */
public final class TrackRelay {
	private static final int KEPT = 3;
	private static final int KEEP_TICKS = 12000;
	private static final int CHUNKS_PER_TICK = 4;

	private static final class Transfer {
		UUID owner;
		byte[][] chunks;
		int received;
		long touched;
		final Set<UUID> waiting = new HashSet<>();
	}

	private record Key(UUID owner, String track) {
	}

	private record Outgoing(Key key, int index) {
	}

	private static final int MAX_QUEUED_TRACKS = 2;
	private static final Map<Key, Transfer> transfers = new HashMap<>();
	private static final Map<UUID, ArrayDeque<Outgoing>> queues = new HashMap<>();
	private static long now;

	private TrackRelay() {
	}

	/** Somebody near a car cannot hear its stereo for want of the file. */
	public static void request(ServerPlayerEntity player, TrackRequestPayload payload) {
		Entity entity = player.getWorld().getEntityById(payload.car());
		if (!(entity instanceof GolfEntity car) || !car.getRadioTrack().equals(payload.track()) || payload.track().isEmpty() || car.distanceTo(player) > 96) {
			return;
		}
		UUID owner = car.getRadioOwner();
		if (owner == null) {
			return;
		}
		Key key = new Key(owner, payload.track());
		Transfer transfer = transfers.get(key);
		if (transfer != null && transfer.chunks != null && transfer.received == transfer.chunks.length) {
			transfer.touched = now;
			enqueue(player.getUuid(), key, transfer.chunks.length);
			return;
		}
		ServerPlayerEntity uploader = player.getServer().getPlayerManager().getPlayer(owner);
		if (uploader == null || uploader == player) {
			return;
		}
		if (transfer == null) {
			if (transfers.size() >= KEPT) {
				// Make room: the one longest out of use goes
				transfers.entrySet().stream().min((a, b) -> Long.compare(a.getValue().touched, b.getValue().touched)).map(Map.Entry::getKey).ifPresent(transfers::remove);
			}
			transfer = new Transfer();
			transfer.owner = owner;
			transfers.put(key, transfer);
			ServerPlayNetworking.send(uploader, new TrackRequestPayload(car.getId(), payload.track()));
		}
		transfer.touched = now;
		transfer.waiting.add(player.getUuid());
	}

	/** A piece of a file arriving from the player who was asked for it. */
	public static void receive(ServerPlayerEntity player, TrackChunkPayload payload) {
		Key key = new Key(player.getUuid(), payload.track());
		Transfer transfer = transfers.get(key);
		if (transfer == null || !player.getUuid().equals(transfer.owner) || payload.count() < 1 || payload.count() > TrackChunkPayload.MAX_CHUNKS) {
			return;
		}
		if (transfer.chunks == null) {
			transfer.chunks = new byte[payload.count()][];
		}
		if (payload.count() != transfer.chunks.length || payload.index() != transfer.received) {
			return;
		}
		transfer.chunks[transfer.received++] = payload.data();
		transfer.touched = now;
		if (transfer.received == transfer.chunks.length) {
			for (UUID waiting : transfer.waiting) {
				enqueue(waiting, key, transfer.chunks.length);
			}
			transfer.waiting.clear();
		}
	}

	private static void enqueue(UUID player, Key track, int count) {
		ArrayDeque<Outgoing> queue = queues.computeIfAbsent(player, key -> new ArrayDeque<>());
		if (queue.stream().anyMatch(piece -> piece.key().equals(track)) || queue.stream().map(Outgoing::key).distinct().count() >= MAX_QUEUED_TRACKS) {
			return;
		}
		for (int i = 0; i < count; i++) {
			queue.add(new Outgoing(track, i));
		}
	}

	/** Forgets everything about a player who left. */
	public static void disconnect(UUID player) {
		queues.remove(player);
		// A half-sent upload can never finish, and would block a fresh request once its owner is back
		transfers.values().removeIf(transfer -> player.equals(transfer.owner) && (transfer.chunks == null || transfer.received < transfer.chunks.length));
		for (Transfer transfer : transfers.values()) {
			transfer.waiting.remove(player);
		}
	}

	public static void clear() {
		transfers.clear();
		queues.clear();
	}

	/** Sends a few pieces to everybody who is waiting, so that a large file does not swamp the connection. */
	public static void tick(MinecraftServer server) {
		now++;
		for (Iterator<Map.Entry<UUID, ArrayDeque<Outgoing>>> it = queues.entrySet().iterator(); it.hasNext();) {
			Map.Entry<UUID, ArrayDeque<Outgoing>> entry = it.next();
			ServerPlayerEntity player = server.getPlayerManager().getPlayer(entry.getKey());
			if (player == null || entry.getValue().isEmpty()) {
				it.remove();
				continue;
			}
			for (int i = 0; i < CHUNKS_PER_TICK && !entry.getValue().isEmpty(); i++) {
				Outgoing piece = entry.getValue().poll();
				Transfer transfer = transfers.get(piece.key());
				if (transfer != null && transfer.chunks != null && transfer.received == transfer.chunks.length) {
					ServerPlayNetworking.send(player, new TrackChunkPayload(piece.key().track(), piece.index(), transfer.chunks.length, transfer.chunks[piece.index()]));
				}
			}
		}
		if (now % 200 == 0) {
			transfers.values().removeIf(transfer -> now - transfer.touched > KEEP_TICKS);
		}
	}
}
