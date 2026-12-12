package dev.golfgti.client.mixin;

import dev.golfgti.client.config.GolfGtiConfig;
import dev.golfgti.client.render.MirrorRenderer;
import dev.golfgti.client.render.RollTransform;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import dev.golfgti.entity.GolfEntity;
import net.minecraft.client.render.Camera;
import net.minecraft.entity.Entity;
import net.minecraft.world.BlockView;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Pulls the third-person camera back far enough to see the whole car, and rolls the first-person view with it. */
@Mixin(Camera.class)
public abstract class CameraMixin {
	@Shadow
	private Entity focusedEntity;

	@Shadow
	@Final
	private Quaternionf rotation;

	@Shadow
	@Final
	private Vector3f horizontalPlane;

	@Shadow
	@Final
	private Vector3f verticalPlane;

	@Shadow
	@Final
	private Vector3f diagonalPlane;

	@Shadow
	private boolean thirdPerson;

	@Shadow
	private float yaw;

	@Shadow
	private float pitch;

	@Shadow
	protected abstract void setPos(Vec3d pos);

	@ModifyArg(method = "update", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/render/Camera;clipToSpace(F)F"))
	private float golfgti$pullBack(float distance) {
		// Far enough back to see the whole of it, lorries included
		return this.focusedEntity != null && this.focusedEntity.getVehicle() instanceof GolfEntity car
				? distance * (1.9f + 0.5f * (float) Math.max(0.0, car.spec.nose - car.spec.tail - 4.73)) * GolfGtiConfig.get().thirdPersonDistance / 100f : distance;
	}

	@Inject(method = "update", at = @At("TAIL"))
	private void golfgti$rollOver(BlockView area, Entity focused, boolean thirdPerson, boolean inverseView, float tickDelta, CallbackInfo ci) {
		if (MirrorRenderer.isRendering()) {
			// The eye behind the mirror glass; whoever is looking into it is part of the picture
			Quaternionf turned = MirrorRenderer.rotation();
			setPos(MirrorRenderer.eye());
			this.rotation.set(turned);
			this.horizontalPlane.set(0f, 0f, -1f).rotate(turned);
			this.verticalPlane.set(0f, 1f, 0f).rotate(turned);
			this.diagonalPlane.set(-1f, 0f, 0f).rotate(turned);
			this.yaw = MirrorRenderer.yaw();
			this.pitch = MirrorRenderer.pitch();
			this.thirdPerson = true;
			return;
		}
		if (thirdPerson && focused != null && dev.golfgti.village.Intimacy.pose(focused) != 0) {
			// The two are below the eye the camera turns about, kneeling and lying as they are: down to them
			setPos(((Camera) (Object) this).getPos().add(0, -0.7, 0));
			return;
		}
		if (thirdPerson || focused == null || !(focused.getVehicle() instanceof GolfEntity car)) {
			return;
		}
		Quaternionf tilt = RollTransform.of(car, tickDelta);
		if (tilt != null && GolfGtiConfig.get().cameraRoll) {
			// Seen from inside, the world turns over with the car
			this.rotation.premul(tilt);
			this.horizontalPlane.rotate(tilt);
			this.verticalPlane.rotate(tilt);
			this.diagonalPlane.rotate(tilt);
		}
		if (car.spec.bike && GolfGtiConfig.get().cameraRoll) {
			// A motorcycle leans into its corners, and its rider's head with it, about the line the tyres stand on
			float lean = MathHelper.lerp(tickDelta, car.prevTerrainRoll, car.terrainRoll) + MathHelper.lerp(tickDelta, car.prevBodyRoll, car.bodyRoll);
			if (Math.abs(lean) > 0.01f) {
				float yaw = MathHelper.lerpAngleDegrees(tickDelta, car.prevYaw, car.getYaw()) * MathHelper.RADIANS_PER_DEGREE;
				Quaternionf over = new Quaternionf().rotateY(-yaw).rotateZ(lean * MathHelper.RADIANS_PER_DEGREE).rotateY(yaw);
				this.rotation.premul(over);
				this.horizontalPlane.rotate(over);
				this.verticalPlane.rotate(over);
				this.diagonalPlane.rotate(over);
				Vec3d foot = car.getLerpedPos(tickDelta);
				Vec3d eye = ((Camera) (Object) this).getPos();
				Vector3f arm = new Vector3f((float) (eye.x - foot.x), (float) (eye.y - foot.y), (float) (eye.z - foot.z)).rotate(over);
				setPos(new Vec3d(foot.x + arm.x, foot.y + arm.y, foot.z + arm.z));
			}
		}
	}
}
