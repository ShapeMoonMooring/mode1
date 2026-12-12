package dev.golfgti.village;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Stream;
import javax.imageio.ImageIO;
import org.junit.jupiter.api.Test;

class CitizenSkinsTest {
	private static final Path SKINS = Path.of("src/main/resources/assets/golfgti/textures/entity/citizen");
	private static final List<String> ADULTS = List.of("man_0", "man_1", "man_2", "man_3", "woman_0", "woman_1", "woman_2", "woman_3", "elder_man_0", "elder_man_1", "elder_woman_0", "elder_woman_1");
	private static final List<String> CHILDREN = List.of("boy_0", "boy_1", "girl_0", "girl_1");

	private static BufferedImage read(String name) throws IOException {
		return ImageIO.read(new File(SKINS.toFile(), name + ".png"));
	}

	@Test
	void clothedSheetsHaveTwoPixelsToTheUnitAndMensBareOnesFour() throws IOException {
		for (String name : ADULTS) {
			for (String skin : new String[] {name, name + "_bare"}) {
				BufferedImage image = read(skin);
				int fine = skin.endsWith("_bare") && !skin.contains("woman") ? 256 : 128;
				assertEquals(fine, image.getWidth(), skin);
				assertEquals(fine, image.getHeight(), skin);
			}
		}
		for (String name : CHILDREN) {
			assertEquals(128, read(name).getWidth(), name);
		}
	}

	@Test
	void aChildHasNoSkinWithNothingOn() throws IOException {
		try (Stream<Path> files = Files.list(SKINS)) {
			files.map(path -> path.getFileName().toString()).filter(name -> name.startsWith("boy_") || name.startsWith("girl_"))
					.forEach(name -> assertFalse(name.contains("bare"), name + " is a child's"));
		}
		for (String name : CHILDREN) {
			assertFalse(Files.exists(SKINS.resolve(name + "_bare.png")), name);
		}
	}

	@Test
	void theHatOfTheSheetStaysBare() throws IOException {
		// The place of the model's hat layer, which no villager wears: nothing is painted there
		for (String name : ADULTS) {
			BufferedImage image = read(name);
			for (int y = 0; y < 32; y += 3) {
				for (int x = 64; x < 128; x += 3) {
					assertEquals(0, image.getRGB(x, y) >>> 24, name + " at " + x + "," + y);
				}
			}
		}
		assertTrue(read("man_0").getRGB(20, 20) >>> 24 == 255);
	}
}
