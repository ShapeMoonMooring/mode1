package dev.golfgti.client.render;

import dev.golfgti.client.config.GolfGtiConfig;
import net.fabricmc.fabric.api.client.particle.v1.FabricSpriteProvider;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleFactory;
import net.minecraft.client.particle.ParticleTextureSheet;
import net.minecraft.client.particle.SpriteBillboardParticle;
import net.minecraft.client.particle.SpriteProvider;
import net.minecraft.client.render.Camera;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.particle.SimpleParticleType;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;

/** A white-hot spark that glows, is stretched along its flight and cools from white to orange to dull red. Also used for embers. */
public class SparkParticle extends SpriteBillboardParticle {
	private static SpriteProvider sprites;

	private final boolean ember;
	private boolean bounced;

	private SparkParticle(ClientWorld world, double x, double y, double z, double vx, double vy, double vz, float size, int life, boolean ember) {
		super(world, x, y, z);
		this.ember = ember;
		this.velocityX = vx;
		this.velocityY = vy;
		this.velocityZ = vz;
		this.scale = size;
		this.maxAge = life;
		this.gravityStrength = ember ? 0.12f : 0.7f;
		this.velocityMultiplier = ember ? 0.95f : 0.98f;
		this.collidesWithWorld = true;
		setSprite(sprites.getSprite(0, 1));
		tint();
	}

	/** Throws one spark. Does nothing until the particle textures have been loaded. */
	public static void spawn(ClientWorld world, double x, double y, double z, double vx, double vy, double vz, float size, int life, boolean ember) {
		if (sprites != null && GolfGtiConfig.get().debris.keep(world.random)) {
			MinecraftClient.getInstance().particleManager.addParticle(new SparkParticle(world, x, y, z, vx, vy, vz, size, life, ember));
		}
	}

	private void tint() {
		float t = (float) this.age / this.maxAge;
		// white-hot, then orange, then a dull red as it dies
		this.red = 1f - 0.35f * t * t;
		this.green = MathHelper.clamp(1.05f - 0.85f * t, 0.12f, 1f);
		this.blue = MathHelper.clamp(0.9f - 1.6f * t, 0.05f, 1f);
		this.alpha = MathHelper.clamp((1f - t) * 2.2f, 0f, 1f);
		if (this.ember) {
			this.alpha *= 0.65f + 0.35f * this.random.nextFloat();
		}
	}

	@Override
	public void tick() {
		double falling = this.velocityY;
		super.tick();
		if (this.dead) {
			return;
		}
		if (this.onGround) {
			if (!this.bounced && falling < -0.05) {
				this.velocityY = -falling * 0.4;
				this.velocityX *= 0.7;
				this.velocityZ *= 0.7;
				this.onGround = false;
				this.bounced = true;
			} else {
				this.velocityX *= 0.6;
				this.velocityZ *= 0.6;
			}
		}
		tint();
	}

	@Override
	public void buildGeometry(VertexConsumer consumer, Camera camera, float tickDelta) {
		Vec3d cam = camera.getPos();
		float px = (float) (MathHelper.lerp(tickDelta, this.prevPosX, this.x) - cam.x);
		float py = (float) (MathHelper.lerp(tickDelta, this.prevPosY, this.y) - cam.y);
		float pz = (float) (MathHelper.lerp(tickDelta, this.prevPosZ, this.z) - cam.z);
		double speed = Math.sqrt(this.velocityX * this.velocityX + this.velocityY * this.velocityY + this.velocityZ * this.velocityZ);
		float dx;
		float dy;
		float dz;
		if (speed > 1.0e-4) {
			dx = (float) (this.velocityX / speed);
			dy = (float) (this.velocityY / speed);
			dz = (float) (this.velocityZ / speed);
		} else {
			dx = 1f;
			dy = 0f;
			dz = 0f;
		}
		// Sideways axis: the flight direction crossed with the line of sight keeps the strip facing the camera
		float sx = dy * pz - dz * py;
		float sy = dz * px - dx * pz;
		float sz = dx * py - dy * px;
		float sl = (float) Math.sqrt(sx * sx + sy * sy + sz * sz);
		if (sl < 1.0e-5f) {
			return;
		}
		float width = this.scale * 2.2f / sl;
		sx *= width;
		sy *= width;
		sz *= width;
		float length = this.scale * 3f + (float) Math.min(speed, 1.5) * 0.4f;
		float tx = dx * length;
		float ty = dy * length;
		float tz = dz * length;
		float hx = dx * length * 0.22f;
		float hy = dy * length * 0.22f;
		float hz = dz * length * 0.22f;
		float u0 = getMinU();
		float u1 = getMaxU();
		float v0 = getMinV();
		float v1 = getMaxV();
		int light = 0xF000F0;
		int r = (int) (this.red * 255f);
		int g = (int) (this.green * 255f);
		int b = (int) (this.blue * 255f);
		int a = (int) (this.alpha * 255f);
		consumer.vertex(px - tx - sx, py - ty - sy, pz - tz - sz).texture(u0, v1).color(r, g, b, a).light(light);
		consumer.vertex(px + hx - sx, py + hy - sy, pz + hz - sz).texture(u1, v1).color(r, g, b, a).light(light);
		consumer.vertex(px + hx + sx, py + hy + sy, pz + hz + sz).texture(u1, v0).color(r, g, b, a).light(light);
		consumer.vertex(px - tx + sx, py - ty + sy, pz - tz + sz).texture(u0, v0).color(r, g, b, a).light(light);
	}

	@Override
	protected int getBrightness(float tint) {
		return 0xF000F0;
	}

	@Override
	public ParticleTextureSheet getType() {
		return FxSheet.ADDITIVE;
	}

	public record Factory(FabricSpriteProvider provider) implements ParticleFactory<SimpleParticleType> {
		public Factory {
			sprites = provider;
		}

		@Override
		public Particle createParticle(SimpleParticleType type, ClientWorld world, double x, double y, double z, double vx, double vy, double vz) {
			if (!GolfGtiConfig.get().debris.keep(world.random)) {
				return null;
			}
			return new SparkParticle(world, x, y, z, vx, vy, vz, 0.02f + world.random.nextFloat() * 0.02f, 8 + world.random.nextInt(14), false);
		}
	}
}
