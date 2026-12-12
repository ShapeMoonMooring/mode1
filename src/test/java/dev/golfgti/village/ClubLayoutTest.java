package dev.golfgti.village;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.nbt.NbtElement;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.NbtList;
import net.minecraft.nbt.NbtSizeTracker;
import org.junit.jupiter.api.Test;

/**
 * The club's two templates as they are generated: the stairs lead down to rooms that are shut in (floor, walls, and the
 * club's own floor as their roof), with a hall, a restroom with two toilets and a glory stall, a stage, a passage and a bedroom
 * with a bed, and no way from the hall into the closet behind the window.
 */
class ClubLayoutTest {
	private static final String[] TYPES = {"plains", "desert", "savanna", "snowy", "taiga"};
	/** The cellar's own coordinates have y = 0 at the bottom of its four layers, the club's floor at y = 4. */
	private static final int DY = 4;

	private record Template(Map<Long, String> blocks, NbtList entities) {
		String at(int x, int y, int z) {
			return this.blocks.getOrDefault(key(x, y, z), "minecraft:air");
		}
	}

	private static long key(int x, int y, int z) {
		return ((long) (x + 64) << 40) | ((long) (y + 64) << 20) | (z + 64);
	}

	private static Template load(String type, String name) throws IOException {
		NbtCompound root = NbtIo.readCompressed(Path.of("src/main/resources/data/golfgti/structure/village/" + type + "/" + name + ".nbt"), NbtSizeTracker.ofUnlimitedBytes());
		NbtList palette = root.getList("palette", NbtElement.COMPOUND_TYPE);
		Map<Long, String> blocks = new HashMap<>();
		for (NbtElement element : root.getList("blocks", NbtElement.COMPOUND_TYPE)) {
			NbtCompound block = (NbtCompound) element;
			NbtList pos = block.getList("pos", NbtElement.INT_TYPE);
			blocks.put(key(pos.getInt(0), pos.getInt(1), pos.getInt(2)), palette.getCompound(block.getInt("state")).getString("Name"));
		}
		return new Template(blocks, root.getList("entities", NbtElement.COMPOUND_TYPE));
	}

	/** What one can stand in or walk through, closed doors included. */
	private static boolean open(String block) {
		return block.equals("minecraft:air") || block.endsWith("_carpet") || block.endsWith("_door") || block.endsWith("lantern") || block.endsWith("candle")
				|| block.endsWith("_stairs") || block.endsWith("_bed");
	}

	/** The cells reachable on foot from the foot of the stairs, over the cellar's own template only; the cells it leaves it through are collected. */
	private static Set<Long> flood(Template cellar, Set<String> leaks) {
		Set<Long> seen = new HashSet<>();
		ArrayDeque<int[]> queue = new ArrayDeque<>();
		queue.add(new int[] {11, 1, 10});
		seen.add(key(11, 1, 10));
		int[][] steps = {{1, 0, 0}, {-1, 0, 0}, {0, 0, 1}, {0, 0, -1}, {0, 1, 0}, {0, -1, 0}};
		while (!queue.isEmpty()) {
			int[] c = queue.poll();
			for (int[] s : steps) {
				int x = c[0] + s[0], y = c[1] + s[1], z = c[2] + s[2];
				if (x < 2 || x > 16 || z < 0 || z > 12 || y < 0 || y > 3) {
					leaks.add(x + "," + (y - DY) + "," + z);
					continue;
				}
				if (open(cellar.at(x, y, z)) && seen.add(key(x, y, z))) {
					queue.add(new int[] {x, y, z});
				}
			}
		}
		return seen;
	}

	@Test
	void everyClubHasItsVipAreaAndItsRoomsAreShutIn() throws IOException {
		for (String type : TYPES) {
			Template cellar = load(type, "vanilla_unicorn_vip");
			Template club = load(type, "vanilla_unicorn");
			Set<String> leaks = new HashSet<>();
			Set<Long> reach = flood(cellar, leaks);
			// The only way out is up the stairs, along z = 10, into the club (and the club's floor is solid elsewhere)
			for (String leak : leaks) {
				String[] p = leak.split(",");
				int x = Integer.parseInt(p[0]), y = Integer.parseInt(p[1]), z = Integer.parseInt(p[2]);
				assertEquals(0, y, type + " opens at " + leak);
				String above = club.at(x, 0, z);
				boolean stairwell = z == 10 && x >= 7 && x <= 10;
				assertTrue(stairwell || !open(above) && !above.equals("minecraft:gravel") && !above.equals("minecraft:sand") && !above.isEmpty(),
						type + ": the rooms open into " + above + " at " + leak);
			}
			assertTrue(leaks.stream().anyMatch(l -> l.endsWith(",10") && l.startsWith("7,") || l.startsWith("8,") && l.endsWith(",10")), type + ": the stairs lead nowhere");
			// What the rooms hold
			// What the rooms hold
			long toilets = cellar.blocks().values().stream().filter("golfgti:toilet"::equals).count();
			long windows = cellar.blocks().values().stream().filter("golfgti:stall_window"::equals).count();
			long holes = cellar.blocks().values().stream().filter("golfgti:stall_hole"::equals).count();
			long ledges = cellar.blocks().values().stream().filter("golfgti:stall_ledge"::equals).count();
			long beds = cellar.blocks().values().stream().filter(b -> b.endsWith("_bed")).count();
			assertEquals(2, toilets, type + ": the other cubicles keep theirs, the glory stall has none");
			assertEquals(0, windows, type + ": the 1.67.0 window is gone from new clubs");
			assertEquals(0, ledges, type + ": and its ledge");
			assertEquals(1, holes, type);
			assertEquals(4, beds, type + ": a double bed, two halves each");
			// The bedroom and the stall are reached on foot; the closet behind its wall is not
			assertTrue(reach.contains(key(13, 1, 9)), type + ": no way to the bedroom");
			assertTrue(reach.contains(key(13, 1, 5)), type + ": no way down the passage");
			assertTrue(reach.contains(key(7, 1, 2)), type + ": no way into the glory stall");
			assertTrue(reach.contains(key(8, 1, 1)), type + ": the glory stall is not two by two");
			assertTrue(reach.contains(key(5, 1, 5)), type + ": no way into the washroom");
			assertFalse(reach.contains(key(10, 1, 1)), type + ": the closet is open from the hall");
			assertFalse(reach.contains(key(11, 1, 1)), type + ": the closet is open from the hall");
			// The wall faces the stall (west) at hip height; no toilet in the stall; behind it a closed closet with a pillar at its end
			assertEquals("golfgti:stall_hole", cellar.at(9, 1, 1));
			for (int x = 7; x <= 8; x++) {
				for (int z = 1; z <= 2; z++) {
					assertTrue(!cellar.at(x, 1, z).equals("golfgti:toilet"), type + ": a toilet in the glory stall");
				}
			}
			assertEquals("minecraft:black_concrete", cellar.at(12, 1, 1));
			for (int x = 10; x <= 11; x++) {
				assertEquals("minecraft:black_concrete", cellar.at(x, 1, 0), type + ": the closet is not closed to the north");
				assertEquals("minecraft:black_concrete", cellar.at(x, 1, 2), type + ": the closet is not closed to the south");
			}
			// The podium, the pole above it and the dancer on it
			assertEquals("minecraft:purpur_block", cellar.at(14, 1, 2));
			assertEquals("golfgti:dance_pole", cellar.at(14, 2, 2));
			int dancers = 0, hosts = 0, glory = 0;
			for (NbtElement element : cellar.entities()) {
				NbtCompound nbt = ((NbtCompound) element).getCompound("nbt");
				String id = nbt.getString("id");
				dancers += id.equals("golfgti:dancer") ? 1 : 0;
				hosts += id.equals("golfgti:bartender") ? 1 : 0;
				glory += nbt.getBoolean("Glory") ? 1 : 0;
				// Everyone of the club is of the VIP area's, but the one at the hole, who is the stall's
				assertTrue(nbt.getBoolean("Vip") != nbt.getBoolean("Glory"), type + ": " + id);
			}
			assertEquals(2, dancers, type);
			assertEquals(1, glory, type + ": one dancer is kept at the hole");
			assertEquals(1, hosts, type);
			// The club's apron is stone brick over the west wing
			assertEquals("minecraft:stone_bricks", club.at(3, 0, 2));
			assertEquals("minecraft:stone_bricks", club.at(4, 0, 11));
		}
	}

	@Test
	void theBedroomHasTheCrossAndTheStocksAgainstTheEastWallWithRoomToStandBeforeThem() throws IOException {
		for (String type : TYPES) {
			Template cellar = load(type, "vanilla_unicorn_vip");
			Set<Long> reach = flood(cellar, new HashSet<>());
			assertEquals("golfgti:st_andrews_cross", cellar.at(15, 1, 8), type);
			assertEquals("golfgti:stocks", cellar.at(15, 1, 9), type);
			// Turned west, to the room; the wall is behind them and the player's place is two cells in
			assertTrue(cellar.at(16, 1, 8).endsWith("bricks"), type + ": the cross has no wall behind it");
			for (int x = 13; x <= 14; x++) {
				for (int z = 8; z <= 9; z++) {
					assertTrue(reach.contains(key(x, 1, z)), type + ": no room before the furniture at " + x + "," + z);
				}
			}
			// They do not shut the bedroom: its door cell and the bed are still reached
			assertTrue(reach.contains(key(13, 1, 8)), type);
			assertTrue(reach.contains(key(14, 1, 10)), type + ": the bed cannot be reached");
		}
	}

	@Test
	void theCellarOfAnElementIsFoundByWhatItSaysOfItself() {
		// A piece read back from the world's saved structure is a new element, never the pool's own: only its description is left to go by
		for (String type : TYPES) {
			assertEquals(net.minecraft.util.Identifier.of("golfgti", "village/" + type + "/vanilla_unicorn_vip"), Cellars.of("LegacySingle[Left[golfgti:village/" + type + "/vanilla_unicorn]]"), type);
			assertEquals(net.minecraft.util.Identifier.of("golfgti", "village/" + type + "/vanilla_unicorn_vip"), Cellars.of("Single[Left[golfgti:village/" + type + "/vanilla_unicorn]]"), type);
			assertNull(Cellars.of("LegacySingle[Left[golfgti:village/" + type + "/dealership]]"));
			assertNull(Cellars.of("LegacySingle[Left[golfgti:village/" + type + "/vanilla_unicorn_vip]]"));
		}
		assertNull(Cellars.of("Single[Left[minecraft:village/plains/houses/plains_small_house_1]]"));
	}
}
