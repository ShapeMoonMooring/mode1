package dev.golfgti.crime;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.nbt.NbtElement;
import net.minecraft.nbt.NbtList;
import net.minecraft.registry.RegistryWrapper;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.PersistentState;

/** What the crime systems keep with the world: standing in each district, the protection books, ransom cases. */
final class CrimeState extends PersistentState {
	private static final Type<CrimeState> TYPE = new Type<>(CrimeState::new, CrimeState::read, null);

	/** One shop in a player's protection book. */
	static final class Client {
		UUID shop;
		String kind = "";
		BlockPos pos = BlockPos.ORIGIN;
		int weekly;
		long nextDue;
		int pressure;
		boolean refused;
	}

	static final class Player {
		final Map<Long, Fear.Standing> standing = new HashMap<>();
		final List<Client> book = new ArrayList<>();
		int word;
	}

	/** A ransom case. */
	static final class Case {
		UUID id = UUID.randomUUID();
		UUID player;
		UUID victim;
		UUID family;
		BlockPos spot = BlockPos.ORIGIN;
		int demand;
		int offered;
		int stage;
		int decision;
		long answerAt;
		long meetAt;
		boolean told;
	}

	final Map<UUID, Player> players = new HashMap<>();
	final List<Case> cases = new ArrayList<>();
	/** The tick at which a displayed body was last seen in each district, and until when its people are resisting. */
	final Map<Long, Long> displayed = new HashMap<>();
	final Map<Long, Long> resisting = new HashMap<>();

	static CrimeState of(MinecraftServer server) {
		return server.getOverworld().getPersistentStateManager().getOrCreate(TYPE, "golfgti_crime");
	}

	Player player(UUID id) {
		return this.players.computeIfAbsent(id, key -> new Player());
	}

	private static CrimeState read(NbtCompound nbt, RegistryWrapper.WrapperLookup lookup) {
		CrimeState out = new CrimeState();
		NbtCompound players = nbt.getCompound("Players");
		for (String key : players.getKeys()) {
			UUID id = parse(key);
			if (id == null) {
				continue;
			}
			NbtCompound in = players.getCompound(key);
			Player player = out.player(id);
			player.word = in.getInt("Word");
			NbtCompound standing = in.getCompound("Standing");
			for (String district : standing.getKeys()) {
				try {
					NbtCompound s = standing.getCompound(district);
					player.standing.put(Long.parseLong(district), new Fear.Standing(s.getInt("S"), s.getLong("At"), s.contains("Mob") ? s.getLong("Mob") : Fear.Standing.NONE.mobbedAt()));
				} catch (NumberFormatException e) {
					// Not a district: left out
				}
			}
			NbtList book = in.getList("Book", NbtElement.COMPOUND_TYPE);
			for (int i = 0; i < book.size(); i++) {
				NbtCompound c = book.getCompound(i);
				if (!c.containsUuid("Shop")) {
					continue;
				}
				Client client = new Client();
				client.shop = c.getUuid("Shop");
				client.kind = c.getString("Kind");
				client.pos = BlockPos.fromLong(c.getLong("Pos"));
				client.weekly = c.getInt("Weekly");
				client.nextDue = c.getLong("Due");
				client.pressure = c.getInt("Pressure");
				client.refused = c.getBoolean("Refused");
				player.book.add(client);
			}
		}
		NbtList cases = nbt.getList("Cases", NbtElement.COMPOUND_TYPE);
		for (int i = 0; i < cases.size(); i++) {
			NbtCompound c = cases.getCompound(i);
			if (!c.containsUuid("Id") || !c.containsUuid("Player") || !c.containsUuid("Victim")) {
				continue;
			}
			Case k = new Case();
			k.id = c.getUuid("Id");
			k.player = c.getUuid("Player");
			k.victim = c.getUuid("Victim");
			if (c.containsUuid("Family")) {
				k.family = c.getUuid("Family");
			}
			k.spot = BlockPos.fromLong(c.getLong("Spot"));
			k.demand = c.getInt("Demand");
			k.offered = c.getInt("Offered");
			k.stage = c.getInt("Stage");
			k.decision = c.getInt("Decision");
			k.answerAt = c.getLong("AnswerAt");
			k.meetAt = c.getLong("MeetAt");
			k.told = c.getBoolean("Told");
			out.cases.add(k);
		}
		longs(nbt.getCompound("Displayed"), out.displayed);
		longs(nbt.getCompound("Resisting"), out.resisting);
		return out;
	}

	private static void longs(NbtCompound in, Map<Long, Long> into) {
		for (String key : in.getKeys()) {
			try {
				into.put(Long.parseLong(key), in.getLong(key));
			} catch (NumberFormatException e) {
				// Not a district: left out
			}
		}
	}

	private static UUID parse(String key) {
		try {
			return UUID.fromString(key);
		} catch (IllegalArgumentException e) {
			return null;
		}
	}

	@Override
	public NbtCompound writeNbt(NbtCompound nbt, RegistryWrapper.WrapperLookup lookup) {
		NbtCompound players = new NbtCompound();
		this.players.forEach((id, player) -> {
			NbtCompound out = new NbtCompound();
			out.putInt("Word", player.word);
			NbtCompound standing = new NbtCompound();
			player.standing.forEach((district, s) -> {
				NbtCompound one = new NbtCompound();
				one.putInt("S", s.score());
				one.putLong("At", s.at());
				one.putLong("Mob", s.mobbedAt());
				standing.put(Long.toString(district), one);
			});
			out.put("Standing", standing);
			NbtList book = new NbtList();
			for (Client client : player.book) {
				NbtCompound c = new NbtCompound();
				c.putUuid("Shop", client.shop);
				c.putString("Kind", client.kind);
				c.putLong("Pos", client.pos.asLong());
				c.putInt("Weekly", client.weekly);
				c.putLong("Due", client.nextDue);
				c.putInt("Pressure", client.pressure);
				c.putBoolean("Refused", client.refused);
				book.add(c);
			}
			out.put("Book", book);
			players.put(id.toString(), out);
		});
		nbt.put("Players", players);
		NbtList cases = new NbtList();
		for (Case k : this.cases) {
			NbtCompound c = new NbtCompound();
			c.putUuid("Id", k.id);
			c.putUuid("Player", k.player);
			c.putUuid("Victim", k.victim);
			if (k.family != null) {
				c.putUuid("Family", k.family);
			}
			c.putLong("Spot", k.spot.asLong());
			c.putInt("Demand", k.demand);
			c.putInt("Offered", k.offered);
			c.putInt("Stage", k.stage);
			c.putInt("Decision", k.decision);
			c.putLong("AnswerAt", k.answerAt);
			c.putLong("MeetAt", k.meetAt);
			c.putBoolean("Told", k.told);
			cases.add(c);
		}
		nbt.put("Cases", cases);
		NbtCompound displayed = new NbtCompound();
		this.displayed.forEach((district, tick) -> displayed.putLong(Long.toString(district), tick));
		nbt.put("Displayed", displayed);
		NbtCompound resisting = new NbtCompound();
		this.resisting.forEach((district, tick) -> resisting.putLong(Long.toString(district), tick));
		nbt.put("Resisting", resisting);
		return nbt;
	}
}
