package dev.golfgti.entity;

import dev.golfgti.GolfGti;
import java.util.List;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.registry.tag.DamageTypeTags;
import static dev.golfgti.entity.GolfEntity.*;

/** Collision outline, mass and hit-part cells of the body, with torn-off pieces. */
final class CarBody {
	private final GolfEntity car;

	CarBody(GolfEntity car) {
		this.car = car;
	}

	void refreshBody() {
		int key = TornBody.sections(car.getDataTracker().get(PARTS));
		if (key != car.bodyKey || car.bodyOutline == null) {
			car.bodyKey = key;
			car.bodyOutline = TornBody.outline(car.spec, key);
			car.bodyMass = TornBody.mass(car.spec, key);
			car.bodyCells = HitParts.layout(car.bodyOutline);
		}
	}

	/** The outline of what is left of the vehicle: whole, or with the torn sections gone. */
	public List<double[]> outline() {
		refreshBody();
		return car.bodyOutline;
	}

	public double outlineNose() {
		List<double[]> outline = outline();
		return outline.get(outline.size() - 1)[1];
	}

	public double outlineTail() {
		return outline().get(0)[0];
	}

	/** The slice of the remaining outline at this distance along the vehicle; beyond its ends, the last one. */
	public double[] sliceAt(double along) {
		List<double[]> outline = outline();
		double tail = outlineTail();
		int index = (int) Math.floor((along - tail) / (outlineNose() - tail) * outline.size());
		return outline.get(Math.max(0, Math.min(outline.size() - 1, index)));
	}

	/** Mass in kilograms of what is left of the vehicle: torn sections took their share with them. */
	public double mass() {
		refreshBody();
		return car.bodyMass;
	}

	/** The cells that make up the vehicle's hit area, in its own frame. */
	public HitParts.Cell[] hitCells() {
		refreshBody();
		return car.bodyCells;
	}

	/** Server: keeps one hit cell entity per cell, made again whenever the shape of the vehicle changes. */
	void tickHitParts() {
		refreshBody();
		boolean intact = car.hitPartsKey == car.bodyKey && car.hitParts.size() == car.bodyCells.length;
		for (int i = 0; intact && i < car.hitParts.size(); i++) {
			intact = !car.hitParts.get(i).isRemoved();
		}
		if (intact) {
			return;
		}
		discardHitParts();
		car.hitPartsKey = car.bodyKey;
		for (int i = 0; i < car.bodyCells.length; i++) {
			HitPartEntity part = new HitPartEntity(GolfGti.HIT_PART, car.getWorld());
			part.attach(car, i);
			part.follow();
			car.getWorld().spawnEntity(part);
			car.hitParts.add(part);
		}
	}

	void discardHitParts() {
		for (HitPartEntity part : car.hitParts) {
			part.discard();
		}
		car.hitParts.clear();
	}

	/** A blow, shot or explosion on a hit cell lands on the vehicle; a blast that reaches several cells counts once. */
	public boolean damageThroughPart(DamageSource source, float amount) {
		if (source.isIn(DamageTypeTags.IS_EXPLOSION)) {
			if (car.lastBlast == source) {
				return true;
			}
			car.lastBlast = source;
		}
		return car.interaction.damage(source, amount);
	}
}
