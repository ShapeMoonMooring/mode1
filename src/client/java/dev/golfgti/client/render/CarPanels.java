package dev.golfgti.client.render;

import dev.golfgti.entity.GolfEntity;
import static dev.golfgti.client.render.CarPanels.*;
import static dev.golfgti.client.render.CabinState.*;

/** The panels a crash can tear off the shell, with the entity flag for each, shared by the car and its debris. */
final class CarPanels {
	static final String[] PANELS = {"bonnet", "bumper_front", "bumper_rear", "door_l", "door_r", "hatch", "door_rl", "door_rr"};
	static final int[] PANEL_BITS = {GolfEntity.P_BONNET, GolfEntity.P_BUMPER_F, GolfEntity.P_BUMPER_R, GolfEntity.P_DOOR_L, GolfEntity.P_DOOR_R, GolfEntity.P_HATCH, GolfEntity.P_DOOR_RL, GolfEntity.P_DOOR_RR};
	static final int BONNET = 0;
	static final int BUMPER_F = 1;
	static final int BUMPER_R = 2;
	static final int HATCH = 5;

	private CarPanels() {
	}
}
