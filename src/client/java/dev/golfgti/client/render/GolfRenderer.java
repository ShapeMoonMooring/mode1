package dev.golfgti.client.render;

import dev.golfgti.GolfGti;
import net.minecraft.client.render.LightmapTextureManager;
import dev.golfgti.entity.GolfEntity;
import dev.golfgti.tuning.Tuning;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.client.render.LightmapTextureManager;
import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.WorldRenderer;
import net.minecraft.client.render.entity.EntityRenderer;
import net.minecraft.client.render.entity.EntityRendererFactory;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.RotationAxis;
import org.joml.Quaternionf;

import static dev.golfgti.client.render.CabinState.*;
import static dev.golfgti.client.render.CarPanels.*;

public class GolfRenderer extends EntityRenderer<GolfEntity> {
	private static final Identifier CRACKS = GolfGti.id("textures/entity/cracks.png");
	private static final Identifier DIRT = GolfGti.id("textures/entity/dirt.png");
	private static final Identifier BLOOD_SPATTER = GolfGti.id("textures/entity/blood_spatter.png");
	private static final Identifier BLOOD_SOAK = GolfGti.id("textures/entity/blood_soak.png");
	private static final Identifier SCRATCHES = GolfGti.id("textures/entity/scratches.png");
	static final Identifier WHITE = Identifier.ofVanilla("textures/misc/white.png");
	static final Identifier SHEEN = GolfGti.id("textures/entity/sheen.png");
	static final int FULL_BRIGHT = LightmapTextureManager.MAX_LIGHT_COORDINATE;
	static final int NO_OVERLAY = OverlayTexture.DEFAULT_UV;

	private static final float WINDOW_DROP = 0.56f;

	private static final Map<GolfEntity, CabinState> CABINS = new WeakHashMap<>();

	/** The cockpit state of a car that has been drawn, or null. */
	static CabinState cabin(GolfEntity car) {
		return CABINS.get(car);
	}

	private final CrashDeform deform = new CrashDeform();
	private final CarCustoms customs = new CarCustoms();
	private final CarLamps lamps = new CarLamps();
	private float wheelScale = 1f;

	/** Colour of burnt paint. */
	static final float SOOT = 0.09f;

	public GolfRenderer(EntityRendererFactory.Context context) {
		super(context);
		this.shadowRadius = 1.5f;
	}

	@Override
	public Identifier getTexture(GolfEntity entity) {
		CarMesh.select(entity);
		return CarMesh.texture();
	}

	/** The matrix for a part that has swung about a point on the body. */
	private static MatrixStack.Entry hinged(MatrixStack matrices, float[] pivot, float dx, float dy, float dz, Quaternionf rotation) {
		matrices.push();
		matrices.translate(pivot[0] + dx, pivot[1] + dy, pivot[2] + dz);
		matrices.multiply(rotation);
		matrices.translate(-pivot[0] - dx, -pivot[1] - dy, -pivot[2] - dz);
		MatrixStack.Entry entry = matrices.peek().copy();
		matrices.pop();
		return entry;
	}

	/**
	 * Moves from the car's interpolated position into the frame of its body shell: turned, rolled over, pitched and
	 * leaning on its springs. Returns how far the body has risen on them.
	 */
	public static float applyBodyFrame(GolfEntity car, float tickDelta, MatrixStack matrices) {
		double lift = Double.isNaN(car.visualY) ? 0 : MathHelper.lerp(tickDelta, car.prevVisualY, car.visualY) - MathHelper.lerp(tickDelta, car.prevY, car.getY());
		matrices.translate(0, lift, 0);
		matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(-MathHelper.lerpAngleDegrees(tickDelta, car.prevYaw, car.getYaw())));
		float roll = MathHelper.lerpAngleDegrees(tickDelta, car.prevRoll, car.getRoll());
		float tumble = MathHelper.lerpAngleDegrees(tickDelta, car.prevTumblePitch, car.getTumblePitch());
		if (roll != 0f || tumble != 0f) {
			// Rolled over, the car turns about its middle
			matrices.translate(0, car.spec.rollPivot + car.rollRise(roll, tumble), 0);
			matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(-tumble));
			matrices.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(roll));
			matrices.translate(0, -car.spec.rollPivot, 0);
		}
		// A corner sags onto its flat tyre, or right down onto the brake disc if the wheel is gone
		float sagRoll = 0f;
		float sagPitch = 0f;
		for (int i = 0; i < 4; i++) {
			float sag = car.isWheelLost(i) ? 1f : car.isTyreFlat(i) ? 0.4f : 0f;
			sagRoll += (i % 2 == 0 ? -2.5f : 2.5f) * sag;
			sagPitch += (i < 2 ? -1.5f : 1.5f) * sag;
		}
		float pitch = MathHelper.lerp(tickDelta, car.prevTerrainPitch, car.terrainPitch) + MathHelper.lerp(tickDelta, car.prevBodyPitch, car.bodyPitch) + sagPitch;
		float lean = MathHelper.lerp(tickDelta, car.prevTerrainRoll, car.terrainRoll) + MathHelper.lerp(tickDelta, car.prevBodyRoll, car.bodyRoll) + sagRoll;
		float heave = MathHelper.lerp(tickDelta, car.prevHeave, car.heave);
		matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(-pitch));
		matrices.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(lean));
		matrices.translate(0, heave, 0);
		return heave;
	}

	@Override
	public void render(GolfEntity car, float yaw, float tickDelta, MatrixStack matrices, VertexConsumerProvider vertexConsumers, int light) {
		CarMesh.select(car);
		CarMesh.setTear(car.getUuid().hashCode());
		TowRope.draw(car, tickDelta, matrices, vertexConsumers, light);
		TowRope.drawWinch(car, tickDelta, matrices, vertexConsumers, light);
		Identifier texture = CarMesh.texture();
		matrices.push();
		float heave = applyBodyFrame(car, tickDelta, matrices);
		// Lowered springs let the shell down over the wheels
		long mods = car.getMods();
		float drop = Tuning.rideDrop(car.spec, mods);
		matrices.translate(0f, -drop, 0f);
		boolean burnt = car.getChar() > 0.5f;
		MatrixStack.Entry body = matrices.peek();

		// Everything fixed to the shell is bent by crash damage; wheels and controls keep their shape
		CrashDeform crash = this.deform.set(car) ? this.deform : null;
		CarMesh.setDeform(crash);
		// Sections that have been torn off the shell are left out of everything fixed to it
		int torn = (car.isBroken(GolfEntity.P_FRONT_CLIP) ? CarMesh.SECTION_FRONT : 0) | (car.isBroken(GolfEntity.P_REAR_CLIP) ? CarMesh.SECTION_REAR : 0)
				| (car.isBroken(GolfEntity.P_ROOF) ? CarMesh.SECTION_ROOF : 0);
		CarMesh.setCut(torn);
		CarMesh.setRuptures(CarMesh.ruptures(car.getZoneDamage(GolfEntity.Z_FRONT_L), car.getZoneDamage(GolfEntity.Z_FRONT_R), car.getZoneDamage(GolfEntity.Z_REAR_L),
				car.getZoneDamage(GolfEntity.Z_REAR_R), car.getZoneDamage(GolfEntity.Z_SIDE_L), car.getZoneDamage(GolfEntity.Z_SIDE_R), car.getZoneDamage(GolfEntity.Z_ROOF)));

		// Panels are fixed, hanging loose on their hinges, or gone
		boolean[] attached = new boolean[PANELS.length];
		MatrixStack.Entry[] at = new MatrixStack.Entry[PANELS.length];
		for (int i = 0; i < PANELS.length; i++) {
			attached[i] = !car.isBroken(PANEL_BITS[i]);
			at[i] = body;
		}
		float[] flap = new float[6];
		for (int i = 0; i < 6; i++) {
			flap[i] = MathHelper.lerp(tickDelta, car.prevFlap[i], car.flap[i]);
		}
		CabinState cabin = CABINS.computeIfAbsent(car, key -> new CabinState());
		boardingDoors(cabin, car, tickDelta, flap);
		if (flap[0] > 0f) {
			at[0] = hinged(matrices, CarMesh.anchor("bonnet_hinge"), 0, 0, 0, RotationAxis.POSITIVE_X.rotationDegrees(-flap[0]));
		}
		if (flap[1] > 0f) {
			at[3] = hinged(matrices, CarMesh.anchor("door_l_hinge"), 0, 0, 0, RotationAxis.POSITIVE_Y.rotationDegrees(-flap[1]));
		}
		if (flap[2] > 0f) {
			at[4] = hinged(matrices, CarMesh.anchor("door_r_hinge"), 0, 0, 0, RotationAxis.POSITIVE_Y.rotationDegrees(flap[2]));
		}
		if (flap[3] > 0f) {
			at[5] = hinged(matrices, CarMesh.anchor("hatch_hinge"), 0, 0, 0, RotationAxis.POSITIVE_X.rotationDegrees(flap[3]));
		}
		if (flap[4] > 0f) {
			at[6] = hinged(matrices, CarMesh.anchor("door_rl_hinge"), 0, 0, 0, RotationAxis.POSITIVE_Y.rotationDegrees(-flap[4]));
		}
		if (flap[5] > 0f) {
			at[7] = hinged(matrices, CarMesh.anchor("door_rr_hinge"), 0, 0, 0, RotationAxis.POSITIVE_Y.rotationDegrees(flap[5]));
		}
		// The mirrors stay on the body when a bus's door swings open
		// Everything on a bike's fork (lamp, clocks, mirrors, fairing) turns with the bars
		MatrixStack.Entry fork = null;
		if (car.spec.bike && CarMesh.hasAnchor("steering")) {
			matrices.push();
			CabinParts.turnFork(matrices, car, tickDelta);
			fork = matrices.peek().copy();
			matrices.pop();
		}
		MatrixStack.Entry mirrorAtL = fork != null ? fork : at[3];
		MatrixStack.Entry mirrorAtR = fork != null ? fork : at[4];
		// A bumper that has lost one mounting hangs from the other and drags its far end along the road
		if (car.isLoose(GolfEntity.L_BUMPER_F)) {
			at[1] = hinged(matrices, CarMesh.anchor("bumper_front_center"), 0.85f, 0.05f, -0.1f, new Quaternionf().rotateZ(0.2f).rotateY(0.1f));
		}
		if (car.isLoose(GolfEntity.L_BUMPER_R)) {
			at[2] = hinged(matrices, CarMesh.anchor("bumper_rear_center"), -0.85f, 0.05f, 0.1f, new Quaternionf().rotateZ(-0.2f).rotateY(0.1f));
		}

		// What the customs workshop has fitted takes the place of the standard bumpers, or goes on beside the rest
		boolean frontGone = car.isBroken(GolfEntity.P_FRONT_CLIP);
		boolean rearGone = car.isBroken(GolfEntity.P_REAR_CLIP);
		int frontBumper = attached[1] && !frontGone ? Tuning.Slot.FRONT_BUMPER.of(mods) : 0;
		int rearBumper = attached[2] && !rearGone ? Tuning.Slot.REAR_BUMPER.of(mods) : 0;
		boolean[] stock = attached.clone();
		stock[1] &= frontBumper == 0 || CarMesh.customsAdditive();
		stock[2] &= rearBumper == 0 || CarMesh.customsAdditive();
		this.customs.fitted.clear();
		this.customs.fittedAt.clear();
		if (fork != null) {
			at[0] = fork;
			at[1] = fork;
		}
		if (mods != 0L) {
			this.customs.fit("mod_suspension_", Tuning.Slot.SUSPENSION.of(mods), body);
			this.customs.fit("mod_bumper_front_", frontBumper, at[1]);
			this.customs.fit("mod_bumper_rear_", rearBumper, at[2]);
			this.customs.fit("mod_skirts_", Tuning.Slot.SKIRTS.of(mods), body);
			// The cage of the reinforcement slot, where the workshop has one made for this car
			int cage = Tuning.Slot.ARMOUR.of(mods);
			this.customs.fit("mod_armour_", CarMesh.has("mod_armour_" + cage) ? cage : 0, body);
			if (CarMesh.customsBed()) {
				this.customs.fit("mod_spoiler_", rearGone ? 0 : Tuning.Slot.SPOILER.of(mods), body);
			} else {
				this.customs.fit("mod_spoiler_", attached[5] && !rearGone ? Tuning.Slot.SPOILER.of(mods) : 0, at[5]);
			}
			if (CarMesh.customsRoof()) {
				this.customs.fit("mod_bonnet_", Tuning.Slot.BONNET.of(mods), body);
			} else {
				this.customs.fit("mod_bonnet_", attached[0] && !frontGone ? Tuning.Slot.BONNET.of(mods) : 0, at[0]);
			}
		}

		// A dozer blade or tipper body moves about its pivot, and is too stout to bend
		advance(cabin, car, tickDelta);
		if (car.spec.passengerDoors && cabin.door > 0.001f && attached[4] && CarMesh.hasAnchor("door_r_hinge")) {
			// The door swings out from its front edge; flap[2] is the loose door's angle, which takes over if it is hanging
			at[4] = hinged(matrices, CarMesh.anchor("door_r_hinge"), 0, 0, 0, RotationAxis.POSITIVE_Y.rotationDegrees(Math.max(flap[2], 85f * smoothDoor(cabin.door))));
		}
		MatrixStack.Entry tool = null;
		if (CarMesh.has("tool")) {
			float raised = MathHelper.lerp(cabin.tool, CarMesh.anchor("tool_rest")[0], CarMesh.anchor("tool_active")[0]);
			tool = hinged(matrices, CarMesh.anchor("tool_pivot"), 0, 0, 0, RotationAxis.POSITIVE_X.rotationDegrees(-raised).rotateZ(cabin.bladeTilt * 0.09f));
		}
		this.customs.toolAt = tool;
		// A lorry's livery is a part of its own on the box or the tipper body; a blade's fittings move with the blade
		int partLivery = Tuning.Slot.LIVERY.of(mods);
		if (partLivery != 0 && CarMesh.has("mod_livery_" + partLivery)) {
			this.customs.fit("mod_livery_", partLivery, tool != null && CarMesh.customsToolLivery() ? tool : body);
		}
		if (tool != null && CarMesh.customsToolFront()) {
			for (int i = 0; i < this.customs.fitted.size(); i++) {
				if (this.customs.fitted.get(i).startsWith("mod_bumper_front_")) {
					this.customs.fittedAt.set(i, tool);
				}
			}
		}

		// Pop-up headlamps are in the nose, and go with it
		this.customs.pods = CarMesh.has("pod") && !car.isBroken(GolfEntity.P_FRONT_CLIP) ? hinged(matrices, CarMesh.anchor("pod_hinge"), 0, 0, 0,
				RotationAxis.POSITIVE_X.rotationDegrees(-CarMesh.anchor("pod_angle")[0] * cabin.pods)) : null;

		// Fire blackens the paint and dulls everything else
		float charred = car.getChar();
		float dull = 1f - 0.82f * charred;
		int color = car.getColor();
		float red = MathHelper.lerp(charred, (color >> 16 & 255) / 255f, SOOT);
		float green = MathHelper.lerp(charred, (color >> 8 & 255) / 255f, SOOT);
		float blue = MathHelper.lerp(charred, (color & 255) / 255f, SOOT);

		// Bodywork: tinted paint first, then the trim drawn over the very same faces
		VertexConsumer paint = vertexConsumers.getBuffer(RenderLayer.getEntityCutout(CarMesh.paint()));
		CarMeshDraw.draw("body_paint", body, paint, light, NO_OVERLAY, red, green, blue, 1f);
		for (int i = 0; i < PANELS.length; i++) {
			if (stock[i]) {
				CarMeshDraw.draw(PANELS[i] + "_paint", at[i], paint, light, NO_OVERLAY, red, green, blue, 1f);
			}
		}
		// Mirror housings in the body colour (the fleet's cars); they go with their doors
		boolean mirrorLeft = attached[3] && !car.isLoose(GolfEntity.L_MIRROR_L);
		boolean mirrorRight = attached[4] && !car.isLoose(GolfEntity.L_MIRROR_R);
		if (mirrorLeft) {
			CarMeshDraw.draw("mirror_l_paint", mirrorAtL, paint, light, NO_OVERLAY, red, green, blue, 1f);
		}
		if (mirrorRight) {
			CarMeshDraw.draw("mirror_r_paint", mirrorAtR, paint, light, NO_OVERLAY, red, green, blue, 1f);
		}
		drawTool("tool_paint", tool, crash, paint, light, red, green, blue);
		if (this.customs.pods != null) {
			CarMeshDraw.draw("pod_paint", this.customs.pods, paint, light, NO_OVERLAY, red, green, blue, 1f);
		}
		if (!this.customs.fitted.isEmpty()) {
			VertexConsumer fittedPaint = vertexConsumers.getBuffer(RenderLayer.getEntityCutoutNoCull(CarMesh.CUSTOMS_PAINT));
			for (int i = 0; i < this.customs.fitted.size(); i++) {
				CrashDeform bent = this.customs.unbend(this.customs.fittedAt.get(i));
				CarMeshDraw.draw(this.customs.fitted.get(i) + "_paint", this.customs.fittedAt.get(i), fittedPaint, light, NO_OVERLAY, red, green, blue, 1f);
				CarMesh.setDeform(bent);
			}
		}
		VertexConsumer trim = vertexConsumers.getBuffer(RenderLayer.getEntityCutout(texture));
		CarMeshDraw.draw("body_paint", body, trim, light, NO_OVERLAY, dull, dull, dull, 1f);
		for (int i = 0; i < PANELS.length; i++) {
			if (stock[i]) {
				CarMeshDraw.draw(PANELS[i] + "_paint", at[i], trim, light, NO_OVERLAY, dull, dull, dull, 1f);
			}
		}

		if (mirrorLeft) {
			CarMeshDraw.draw("mirror_l_paint", mirrorAtL, trim, light, NO_OVERLAY, dull, dull, dull, 1f);
		}
		if (mirrorRight) {
			CarMeshDraw.draw("mirror_r_paint", mirrorAtR, trim, light, NO_OVERLAY, dull, dull, dull, 1f);
		}
		drawTool("tool_paint", tool, crash, trim, light, dull, dull, dull);
		if (this.customs.pods != null) {
			CarMeshDraw.draw("pod_paint", this.customs.pods, trim, light, NO_OVERLAY, dull, dull, dull, 1f);
		}

		if (mods != 0L && charred < 0.3f) {
			this.customs.drawPaintwork(mods, body, at, stock, vertexConsumers, light, red, green, blue);
		}
		if (charred < 0.3f) {
			float angle = car.getWorld().getSkyAngleRadians(tickDelta);
			CarMeshDraw.sunX = -MathHelper.sin(angle);
			CarMeshDraw.sunY = MathHelper.cos(angle);
			CarMeshDraw.sunZ = 0f;
			CarMeshDraw.daylight = MathHelper.clamp(MathHelper.cos(angle) * 2f + 0.5f, 0f, 1f) * (1f - 0.6f * car.getWorld().getRainGradient(tickDelta));
			this.customs.drawSheen(mods, (1f - charred / 0.3f) * (1f - 0.85f * car.getDirt()), body, at, stock, vertexConsumers, light);
		}

		// Scraped paint and road dirt lie on top of the same faces again
		float scrapedRoof = car.getScrape(GolfEntity.SCRAPE_ROOF);
		float scrapedLeft = car.getScrape(GolfEntity.SCRAPE_LEFT);
		float scrapedRight = car.getScrape(GolfEntity.SCRAPE_RIGHT);
		if (Math.max(scrapedRoof, Math.max(scrapedLeft, scrapedRight)) > 0.02f) {
			VertexConsumer scratches = vertexConsumers.getBuffer(RenderLayer.getEntityTranslucentCull(SCRATCHES));
			CarMeshDraw.drawGrime("body_paint", body, scratches, light, NO_OVERLAY, CarMeshDraw.GRIME_SCRAPES, scrapedRoof, scrapedLeft, scrapedRight);
			for (int i = 0; i < PANELS.length; i++) {
				if (stock[i]) {
					CarMeshDraw.drawGrime(PANELS[i] + "_paint", at[i], scratches, light, NO_OVERLAY, CarMeshDraw.GRIME_SCRAPES, scrapedRoof, scrapedLeft, scrapedRight);
				}
			}
		}
		float dirt = car.getDirt() * (1f - charred);
		if (dirt > 0.02f) {
			VertexConsumer mud = vertexConsumers.getBuffer(RenderLayer.getEntityTranslucentCull(DIRT));
			CarMeshDraw.drawGrime("body_paint", body, mud, light, NO_OVERLAY, CarMeshDraw.GRIME_DIRT, dirt, 0f, 0f);
			for (int i = 0; i < PANELS.length; i++) {
				if (stock[i]) {
					CarMeshDraw.drawGrime(PANELS[i] + "_paint", at[i], mud, light, NO_OVERLAY, CarMeshDraw.GRIME_DIRT, dirt, 0f, 0f);
				}
			}
		}
		// Blood, where someone was hit: on the nose or the tail, and up over the bonnet and the windscreen
		float bloodNose = car.getBlood(GolfEntity.BLOOD_NOSE) * (1f - charred);
		float bloodTop = car.getBlood(GolfEntity.BLOOD_TOP) * (1f - charred);
		float bloodTail = car.getBlood(GolfEntity.BLOOD_TAIL) * (1f - charred);
		float bloodSill = car.getBlood(GolfEntity.BLOOD_SILLS) * (1f - charred);
		if (Math.max(Math.max(bloodNose, bloodSill), Math.max(bloodTop, bloodTail)) > 0.02f) {
			CarMeshDraw.sillBlood = bloodSill;
			CarMeshDraw.frontZ = (float) car.spec.nose;
			CarMeshDraw.rearZ = (float) car.spec.tail;
			// Spatter first, then the smear that only a heavy blow leaves
			for (int kind = CarMeshDraw.GRIME_BLOOD; kind <= CarMeshDraw.GRIME_GORE; kind++) {
				VertexConsumer stains = vertexConsumers.getBuffer(RenderLayer.getEntityTranslucentCull(kind == CarMeshDraw.GRIME_BLOOD ? BLOOD_SPATTER : BLOOD_SOAK));
				CarMeshDraw.drawGrime("body_paint", body, stains, light, NO_OVERLAY, kind, bloodNose, bloodTop, bloodTail);
				for (int i = 0; i < PANELS.length; i++) {
					if (stock[i]) {
						CarMeshDraw.drawGrime(PANELS[i] + "_paint", at[i], stains, light, NO_OVERLAY, kind, bloodNose, bloodTop, bloodTail);
					}
				}
			}
			CarMeshDraw.sillBlood = 0f;
		}

		VertexConsumer solid = vertexConsumers.getBuffer(RenderLayer.getEntityCutoutNoCull(texture));
		CarMeshDraw.draw("body", body, solid, light, NO_OVERLAY, dull, dull, dull, 1f);
		if (fork != null) {
			CarMeshDraw.draw("fork", fork, solid, light, NO_OVERLAY, dull, dull, dull, 1f);
		}
		for (int i = 0; i < PANELS.length; i++) {
			if (stock[i]) {
				CarMeshDraw.draw(PANELS[i], at[i], solid, light, NO_OVERLAY, dull, dull, dull, 1f);
			}
		}
		drawTool("tool", tool, crash, solid, light, dull, dull, dull);
		LoadHeap.draw(car, tool, vertexConsumers, light);
		if (this.customs.pods != null) {
			CarMeshDraw.draw("pod", this.customs.pods, solid, light, NO_OVERLAY, dull, dull, dull, 1f);
		}
		if (mirrorLeft) {
			CarMeshDraw.draw("mirror_l", mirrorAtL, solid, light, NO_OVERLAY, dull, dull, dull, 1f);
		}
		if (mirrorRight) {
			CarMeshDraw.draw("mirror_r", mirrorAtR, solid, light, NO_OVERLAY, dull, dull, dull, 1f);
		}
		int exhaust = rearGone ? 0 : Tuning.Slot.EXHAUST.of(mods);
		MatrixStack.Entry pipe = null;
		if (!car.isLoose(GolfEntity.L_EXHAUST_LOST)) {
			// Hanging, the silencer pivots down from its front mounting until the tailpipe is on the road
			pipe = car.isLoose(GolfEntity.L_EXHAUST_HANGING)
					? hinged(matrices, CarMesh.anchor("exhaust_mount"), 0, 0, 0, RotationAxis.POSITIVE_X.rotationDegrees(-13f)) : body;
			if (exhaust == 0) {
				CarMeshDraw.draw("exhaust", pipe, solid, light, NO_OVERLAY, dull, dull, dull, 1f);
			}
		}
		for (int seat = 0; seat < car.getPassengerList().size() && seat < 4; seat++) {
			if (car.isBelted(seat)) {
				CarMeshDraw.draw("belt_worn_" + seat, body, solid, light, NO_OVERLAY, dull, dull, dull, 1f);
			}
		}
		CarMesh.setDeform(null);
		CarMesh.setCut(0);
		// A lift kit comes with taller tyres: half of the lift is theirs
		this.wheelScale = drop < 0f ? 1f - 0.5f * drop / CarMesh.anchor("wheel_radius")[0] : 1f;
		CarWheels.drawWheels(car, tickDelta, matrices, solid, light, dull, heave - drop, mods, false, this.wheelScale);
		CabinParts.drawCabinParts(cabin, car, tickDelta, matrices, solid, light);
		// The workshop's parts have an atlas of their own, and so come after everything on the car's
		boolean alloys = Tuning.Slot.WHEELS.of(mods) != 0;
		VertexConsumer custom = alloys || !this.customs.fitted.isEmpty() || exhaust != 0 && pipe != null
				? vertexConsumers.getBuffer(RenderLayer.getEntityCutoutNoCull(CarMesh.CUSTOMS)) : null;
		if (alloys) {
			CarWheels.drawWheels(car, tickDelta, matrices, custom, light, dull, heave - drop, mods, true, this.wheelScale);
		}
		CarMesh.setDeform(crash);
		CarMesh.setCut(torn);
		if (custom != null) {
			for (int i = 0; i < this.customs.fitted.size(); i++) {
				CrashDeform bent = this.customs.unbend(this.customs.fittedAt.get(i));
				CarMeshDraw.draw(this.customs.fitted.get(i), this.customs.fittedAt.get(i), custom, light, NO_OVERLAY, dull, dull, dull, 1f);
				CarMesh.setDeform(bent);
			}
			if (exhaust != 0 && pipe != null) {
				CarMeshDraw.draw("mod_exhaust_" + exhaust, pipe, custom, light, NO_OVERLAY, dull, dull, dull, 1f);
			}
		}
		if (car.getBlood(GolfEntity.BLOOD_WHEELS) > 0f && charred < 0.6f) {
			// Tyres that have rolled through blood are red with it
			CarMesh.setDeform(null);
			CarMesh.setCut(0);
			CarWheels.drawTyreBlood(car, tickDelta, matrices, vertexConsumers.getBuffer(RenderLayer.getEntityTranslucentCull(BLOOD_SOAK)), light, heave - drop, mods, this.wheelScale);
			CarMesh.setDeform(crash);
			CarMesh.setCut(torn);
		}

		// Glass cracks first; crushed far enough, or in a fire, the pane is gone altogether
		float nose = Math.max(car.getZoneDamage(GolfEntity.Z_FRONT_L), car.getZoneDamage(GolfEntity.Z_FRONT_R));
		float tail = Math.max(car.getZoneDamage(GolfEntity.Z_REAR_L), car.getZoneDamage(GolfEntity.Z_REAR_R));
		float top = car.getZoneDamage(GolfEntity.Z_ROOF);
		int present = (burnt || nose > 0.9f || top > 0.5f ? 0 : CarMesh.PANE_FRONT) | (burnt || tail > 0.9f || top > 0.5f ? 0 : CarMesh.PANE_REAR)
				| (burnt || car.getZoneDamage(GolfEntity.Z_SIDE_L) > 0.8f || top > 0.4f ? 0 : CarMesh.PANE_LEFT)
				| (burnt || car.getZoneDamage(GolfEntity.Z_SIDE_R) > 0.8f || top > 0.4f ? 0 : CarMesh.PANE_RIGHT);
		if (car.isBroken(GolfEntity.P_ROOF)) {
			present &= ~CarMesh.PANE_FRONT;
		}
		if (car.spec.bike) {
			// No glass, so no windscreen to rain on or tint
			present = 0;
		}
		int cracked = present & ((car.isBroken(GolfEntity.P_WINDSCREEN) ? CarMesh.PANE_FRONT : 0) | (car.isBroken(GolfEntity.P_REAR_GLASS) ? CarMesh.PANE_REAR : 0)
				| (car.isBroken(GolfEntity.P_GLASS_L) ? CarMesh.PANE_LEFT : 0) | (car.isBroken(GolfEntity.P_GLASS_R) ? CarMesh.PANE_RIGHT : 0));
		// Wound down, a door glass sinks into its door
		MatrixStack.Entry[] glassAt = at.clone();
		boolean[] glazed = attached.clone();
		for (int side = 0; side < 2; side++) {
			float down = side == 0 ? cabin.windowL : cabin.windowR;
			if (down > 0.97f) {
				glazed[3 + side] = false;
			} else if (down > 0.01f) {
				glassAt[3 + side] = at[3 + side].copy();
				glassAt[3 + side].getPositionMatrix().translate(0f, -WINDOW_DROP * down, 0f);
			}
		}
		// Rain gathers on the windscreen, and the wipers clear it
		WindscreenRain.advance(cabin.rain, car, tickDelta, (present & CarMesh.PANE_FRONT) != 0);
		if (WindscreenRain.isBloody(cabin.rain)) {
			WindscreenRain.drawBlood(cabin.rain, body, vertexConsumers.getBuffer(RenderLayer.getEntityTranslucent(WindscreenRain.BLOOD)), light, 1f - 0.8f * charred);
		}
		if (WindscreenRain.isWet(cabin.rain)) {
			WindscreenRain.draw(cabin.rain, body, vertexConsumers.getBuffer(RenderLayer.getEntityTranslucent(WindscreenRain.TEXTURE)), light);
		}
		if (present != 0) {
			drawGlass(body, glassAt, vertexConsumers.getBuffer(RenderLayer.getEntityNoOutline(texture)), light, glazed, present, false, 1f, 1f);
		}
		if (cracked != 0) {
			drawGlass(body, glassAt, vertexConsumers.getBuffer(RenderLayer.getEntityNoOutline(CRACKS)), light, glazed, cracked, true, 1f, 1f);
		}
		float tint = Tuning.tint(mods);
		if (tint > 0f && present != 0) {
			// Film on the windows; the windscreen gets a lighter one, for the driver's sake
			VertexConsumer film = vertexConsumers.getBuffer(RenderLayer.getEntityTranslucent(WHITE));
			drawGlass(body, glassAt, film, light, glazed, present & CarMesh.PANE_FRONT, false, 0.02f, tint * 0.4f);
			drawGlass(body, glassAt, film, light, glazed, present & ~CarMesh.PANE_FRONT, false, 0.02f, tint);
		}
		if (present != 0 && charred < 0.3f) {
			// The panes mirror the sky more strongly than the paint does
			CarMeshDraw.glassSheen = 1.25f * (1f - charred / 0.3f);
			drawGlass(body, glassAt, vertexConsumers.getBuffer(RenderLayer.getEntityTranslucent(SHEEN)), light, glazed, present, false, 1f, 1f);
			if (CarMeshDraw.daylight > 0.05f) {
				CarMeshDraw.glassGlint = true;
				drawGlass(body, glassAt, vertexConsumers.getBuffer(RenderLayer.getEntityTranslucent(WHITE)), light, glazed, present, false, 1f, 1f);
				CarMeshDraw.glassGlint = false;
			}
			CarMeshDraw.glassSheen = 0f;
		}
		if (present != 0 && Math.max(bloodTop, bloodTail) > 0.02f) {
			// The windows that are left take blood as the paint does; the windscreen has its own, which the wipers clear
			CarMeshDraw.skipPanes = ~present & 15 | (WindscreenRain.available() ? CarMesh.PANE_FRONT : 0);
			for (int kind = CarMeshDraw.GRIME_BLOOD; kind <= CarMeshDraw.GRIME_GORE; kind++) {
				VertexConsumer stains = vertexConsumers.getBuffer(RenderLayer.getEntityTranslucent(kind == CarMeshDraw.GRIME_BLOOD ? BLOOD_SPATTER : BLOOD_SOAK));
				CarMeshDraw.drawGrime("glass", body, stains, light, NO_OVERLAY, kind, 0f, bloodTop, bloodTail);
				for (int i = 0; i < PANELS.length; i++) {
					if (glazed[i]) {
						CarMeshDraw.drawGrime(PANELS[i] + "_glass", glassAt[i], stains, light, NO_OVERLAY, kind, 0f, bloodTop, bloodTail);
					}
				}
			}
			CarMeshDraw.skipPanes = 0;
		}

		if (!burnt) {
			this.lamps.drawLamps(car, body, vertexConsumers.getBuffer(RenderLayer.getEyes(texture)), light, this.customs.pods, fork);
			this.customs.drawGlows(car, mods, frontBumper, body, at[1], vertexConsumers, drop - heave);
		}
		// The mirrors come last: each live one has a texture, and so a buffer, of its own
		if (attached[3] && !car.isLoose(GolfEntity.L_MIRROR_L)) {
			drawMirror(car, 0, body, mirrorAtL, vertexConsumers, light, dull);
		}
		if (attached[4] && !car.isLoose(GolfEntity.L_MIRROR_R)) {
			drawMirror(car, 1, body, mirrorAtR, vertexConsumers, light, dull);
		}
		if (!car.isBroken(GolfEntity.P_ROOF)) {
			drawMirror(car, 2, body, body, vertexConsumers, light, dull);
		}
		CarMesh.setDeform(null);
		CarMesh.setCut(0);
		matrices.pop();
		super.render(car, yaw, tickDelta, matrices, vertexConsumers, light);
		if (this.dispatcher.shouldRenderHitboxes() && !car.isInvisible()) {
			// With hitboxes shown (F3+B), the outline the vehicle really collides with, beside the square hitbox
			matrices.push();
			matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(-MathHelper.lerpAngleDegrees(tickDelta, car.prevYaw, car.getYaw())));
			VertexConsumer lines = vertexConsumers.getBuffer(RenderLayer.getLines());
			for (double[] slice : car.spec.outline) {
				WorldRenderer.drawBox(matrices, lines, -slice[2], 0.15, slice[0], slice[2], slice[3], slice[1], 1f, 0.55f, 0.1f, 1f);
			}
			matrices.pop();
		}
	}

	private static void drawTool(String part, MatrixStack.Entry at, CrashDeform crash, VertexConsumer consumer, int light, float r, float g, float b) {
		if (at != null) {
			CarMesh.setDeform(null);
			CarMeshDraw.draw(part, at, consumer, light, NO_OVERLAY, r, g, b, 1f);
			CarMesh.setDeform(crash);
		}
	}

	private final float[] mirrorCorners = new float[12];
	private final float[] mirrorUvs = new float[8];

	/** A mirror shows the world behind to whoever sits in the car; from elsewhere it is a glint of sky and road. */
	private void drawMirror(GolfEntity car, int mirror, MatrixStack.Entry body, MatrixStack.Entry at, VertexConsumerProvider vertexConsumers, int light, float dull) {
		float[] corners = this.mirrorCorners;
		float[] uvs = this.mirrorUvs;
		if (!CarMesh.corners(MirrorRenderer.PARTS[mirror], corners, uvs)) {
			return;
		}
		boolean silvered = car.getChar() < 0.5f;
		if (silvered) {
			MirrorRenderer.noteDrawn(car, mirror, body.getPositionMatrix(), at.getPositionMatrix(), corners);
		}
		VertexConsumer consumer;
		int shade;
		if (silvered && MirrorRenderer.isLive(car, mirror)) {
			consumer = vertexConsumers.getBuffer(RenderLayer.getText(MirrorRenderer.texture(mirror)));
			uvs = MirrorRenderer.uvs(mirror);
			light = LightmapTextureManager.MAX_LIGHT_COORDINATE;
			// Not quite all the light comes back off the glass
			shade = 0xFFE6EBEE;
		} else {
			consumer = vertexConsumers.getBuffer(RenderLayer.getText(CarMesh.texture()));
			int level = (int) (255 * dull * (0.35f + 0.65f * LightmapTextureManager.getSkyLightCoordinates(light) / 15f));
			shade = 0xFF000000 | level << 16 | level << 8 | level;
			light = LightmapTextureManager.MAX_LIGHT_COORDINATE;
		}
		for (int v = 0; v < 4; v++) {
			consumer.vertex(at.getPositionMatrix(), corners[v * 3], corners[v * 3 + 1], corners[v * 3 + 2]).color(shade).texture(uvs[v * 2], uvs[v * 2 + 1]).light(light);
		}
	}


	private static void drawGlass(MatrixStack.Entry body, MatrixStack.Entry[] at, VertexConsumer consumer, int light, boolean[] attached, int panes, boolean cracks,
			float shade, float alpha) {
		if (panes == 0) {
			return;
		}
		CarMeshDraw.drawGlass("glass", body, consumer, light, NO_OVERLAY, shade, alpha, panes, cracks);
		for (int i = 0; i < PANELS.length; i++) {
			if (attached[i]) {
				CarMeshDraw.drawGlass(PANELS[i] + "_glass", at[i], consumer, light, NO_OVERLAY, shade, alpha, panes, cracks);
			}
		}
	}

}
