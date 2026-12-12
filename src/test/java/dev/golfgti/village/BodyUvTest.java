package dev.golfgti.village;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import javax.imageio.ImageIO;
import org.junit.jupiter.api.Test;

/**
 * Reads the cuboids out of the source of the two bodies' models and checks each one's UV rectangle against the sheets that
 * are painted for them, so a box moved in Java and not in tools/*.py (or the other way about) is found without a game.
 */
class BodyUvTest {
	private static final Path ASSETS = Path.of("src/main/resources/assets/golfgti/textures/entity");
	private static final Pattern BOX = Pattern.compile(
			"addChild\\(\"(\\w+)\",\\s*ModelPartBuilder\\.create\\(\\)\\.uv\\((\\d+),\\s*(\\d+)\\)(?:\\.mirrored\\(\\))?\\.cuboid\\(\\s*-?[\\d.]+f,\\s*-?[\\d.]+f,\\s*-?[\\d.]+f,\\s*([\\d.]+)f,\\s*([\\w.]+?)f?,\\s*([\\d.]+)f");
	private static final Set<String> CITIZEN_EXTRAS = Set.of("top", "side", "low", "lumbar", "belly", "delt", "pec_right", "pec_left");
	private static final Set<String> DANCER_EXTRAS = Set.of("top", "side", "low");
	/** The dancer's hair boxes take strands from anywhere on the foot of the sheet, by design. */
	private static final Set<String> DANCER_HAIR = Set.of("hair_fall", "lock_right", "lock_left", "ponytail", "knot", "bob", "tail_right", "tail_left", "curls", "braid");

	private record Box(String name, int u, int v, int w, int h, int d) {
		int width() {
			return 2 * (this.w + this.d);
		}

		int height() {
			return this.d + this.h;
		}

		boolean overlaps(Box o) {
			return this.u < o.u + o.width() && o.u < this.u + this.width() && this.v < o.v + o.height() && o.v < this.v + this.height();
		}
	}

	private static List<Box> boxes(String file) throws IOException {
		String source = Files.readString(Path.of("src/client/java/dev/golfgti/client/render/" + file));
		source = source.substring(source.indexOf("public static TexturedModelData data()"), source.indexOf("return TexturedModelData.of"));
		source = source.replace("FolkRig.WAIST", "8").replace("FolkRig.PELVIS_DEPTH", "4");
		List<Box> found = new ArrayList<>();
		Matcher m = BOX.matcher(source);
		while (m.find()) {
			if (DANCER_HAIR.contains(m.group(1))) {
				continue;
			}
			found.add(new Box(m.group(1), Integer.parseInt(m.group(2)), Integer.parseInt(m.group(3)), whole(m.group(4)), whole(m.group(5)), whole(m.group(6))));
		}
		return found;
	}

	/** A box that is given a UV is a whole number of units each way: a fraction would sample between pixels. */
	private static int whole(String text) {
		double v = Double.parseDouble(text);
		assertEquals(Math.rint(v), v, 0.0, "UV box size " + text);
		return (int) v;
	}

	private static BufferedImage read(String path) throws IOException {
		return ImageIO.read(new File(ASSETS.resolve(path).toString()));
	}

	private static int alpha(BufferedImage image, Box box) {
		int scale = image.getWidth() / 64;
		int x = (box.u + box.width() / 2) * scale, y = (box.v + box.height() / 2) * scale;
		return image.getRGB(x, y) >>> 24;
	}

	@Test
	void everyCitizenBoxLiesInTheSheetAndNoTwoOverlap() throws IOException {
		List<Box> all = boxes("CitizenModel.java");
		assertTrue(all.size() > 25, "found " + all.size());
		for (Box box : all) {
			assertTrue(box.u >= 0 && box.v >= 0 && box.u + box.width() <= 64 && box.v + box.height() <= 64, box.toString());
		}
		for (int i = 0; i < all.size(); i++) {
			for (int j = i + 1; j < all.size(); j++) {
				Box a = all.get(i), b = all.get(j);
				boolean same = a.u == b.u && a.v == b.v && a.w == b.w && a.h == b.h && a.d == b.d;
				assertTrue(same || !a.overlaps(b), a + " overlaps " + b);
			}
		}
	}

	@Test
	void theCitizenCurvesAreDrawnOnMensBareSheetsAndOnNoOther() throws IOException {
		BufferedImage bare = read("citizen/man_0_bare.png");
		BufferedImage woman = read("citizen/woman_2_bare.png");
		BufferedImage player = read("citizen/player_woman_3.png");
		BufferedImage clothed = read("citizen/man_0.png");
		int seen = 0;
		for (Box box : boxes("CitizenModel.java")) {
			if (CITIZEN_EXTRAS.contains(box.name())) {
				seen++;
				assertTrue(alpha(bare, box) > 0, box + " is painted on a bare sheet");
				assertEquals(0, alpha(woman, box), box + " is not on a woman's, who keeps her earlier body");
				assertEquals(0, alpha(player, box), box + " is not on a woman player's");
				assertEquals(0, alpha(clothed, box), box + " is not on a clothed sheet");
			}
		}
		assertTrue(seen >= 9, "found " + seen);
	}

	@Test
	void theDancersHaveNoCurvesOnAnySheet() throws IOException {
		BufferedImage nude = read("npc/dancer_red_nude.png");
		BufferedImage topless = read("npc/dancer_silver_topless.png");
		BufferedImage clothed = read("npc/dancer_red_sequins.png");
		List<Box> all = boxes("DancerModel.java");
		int seen = 0;
		for (Box box : all) {
			if (DANCER_EXTRAS.contains(box.name())) {
				seen++;
				assertEquals(0, alpha(nude, box) + alpha(topless, box), box + " is not painted on the bare sheets: the dancers are women");
				assertEquals(0, alpha(clothed, box), box + " is not on a clothed sheet");
			}
		}
		assertEquals(6, seen);
		List<Box> body = all;
		for (int i = 0; i < body.size(); i++) {
			for (int j = i + 1; j < body.size(); j++) {
				Box a = body.get(i), b = body.get(j);
				boolean same = a.u == b.u && a.v == b.v && a.w == b.w && a.h == b.h && a.d == b.d;
				assertTrue(same || !a.overlaps(b), a + " overlaps " + b);
			}
		}
	}

	@Test
	void theBareSheetsAreFinerThanTheClothedOnes() throws IOException {
		assertEquals(256, read("citizen/man_0_bare.png").getWidth());
		assertEquals(256, read("citizen/player_man_0.png").getWidth());
		assertEquals(128, read("npc/dancer_blonde_nude.png").getWidth());
		assertEquals(128, read("citizen/woman_0_bare.png").getWidth());
		assertEquals(128, read("citizen/player_woman_0.png").getWidth());
		assertEquals(128, read("citizen/man_0.png").getWidth());
		assertEquals(128, read("npc/dancer_blonde_bikini.png").getWidth());
	}
}
