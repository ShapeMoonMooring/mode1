package dev.golfgti.client;

import dev.golfgti.net.PlayStatePayload;
import dev.golfgti.village.Play;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.network.ClientPlayerEntity;

/** The menu of a session of play: what the server last said of it. */
public final class PlayClient {
	static int[] state = new int[PlayStatePayload.LENGTH];

	private PlayClient() {
	}

	static void register() {
		ClientPlayNetworking.registerGlobalReceiver(PlayStatePayload.ID, (payload, context) -> state = payload.v());
	}

	/** Whether the player is in a session of play. */
	public static boolean active(ClientPlayerEntity player) {
		return player.getAttached(Play.WITH) != null;
	}
}
