package dev.golfgti.village;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.golfgti.entity.VehicleSpec;
import java.util.Set;
import org.junit.jupiter.api.Test;

/** Which of the vehicles of the fleet have a bonnet to lean on, as {@link CarScene} reads it from their outlines. */
class CarSceneTest {
	private static final Set<String> BONNETS = Set.of("golf_gti", "saloon", "estate", "coupe", "rally_car", "police_car");

	@Test
	void theCarsWithALowFlatBonnetAreCoveredAndTheRestAreNot() {
		int covered = 0;
		for (VehicleSpec spec : VehicleSpec.all()) {
			int level = CarScene.level(spec);
			if (BONNETS.contains(spec.id)) {
				assertTrue(level >= 0, spec.id + " has a bonnet to lean on");
				covered++;
			} else {
				assertEquals(-1, level, spec.id + " has none");
			}
		}
		assertEquals(BONNETS.size(), covered);
	}
}
