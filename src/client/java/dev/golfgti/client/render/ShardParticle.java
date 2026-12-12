package dev.golfgti.client.render;

import dev.golfgti.client.config.GolfGtiConfig;
import net.fabricmc.fabric.api.client.particle.v1.FabricSpriteProvider;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleFactory;
import net.minecraft.client.particle.ParticleTextureSheet;
import net.minecraft.client.particle.SpriteBillboardParticle;
import net.minecraft.client.particle.SpriteProvider;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.particle.SimpleParticleType;
import net.minecraft.util.math.MathHelper;

/** A piece of crash debris: a tumbling chip of painted metal or a glinting sliver of glass. Sparks are handed to {@link SparkParticle}. */
public class ShardParticle extends SpriteBillboardParticle {
	public static final int METAL = 0;
	public static final int GLASS = 1;
	public static final int SPARK = 2;

	private static SpriteProvider metalSprites;
	private static SpriteProvider glassSprites;

	private final int kind;
	private final float baseR;
	private final float baseG;
	private final float baseB;
	private final float glintPhase;
	private float spin;

	private ShardParticle(ClientWorld world, double x, double y, double z, double vx, double vy, double vz,
			int kind, float r, float g, float b, float size, int life) {
		super(world, x, y, z);
		this.kind = kind;
		this.velocityX = vx;
		this.velocityY = vy;
		this.velocityZ = vz;
		this.scale = size;
		this.maxAge = life;
		this.gravityStrength = 1.0f;
		this.velocityMultiplier = 0.98f;
		this.collidesWithWorld = true;
		this.alpha = kind == GLASS ? 0.8f : 1f;
		this.angle = this.random.nextFloat() * 6.2832f;
		this.prevAngle = this.angle;
		this.spin = (this.random.nextFloat() - 0.5f) * (kind == GLASS ? 1.6f : 1.2f);
		this.baseR = r;
		this.baseG = g;
		this.baseB = b;
		this.glintPhase = this.random.nextFloat() * 6.2832f;
		setColor(r, g, b);
		setSprite((kind == GLASS ? glassSprites : metalSprites).getSprite(this.random));
	}

	/** Throws one shard. Does nothing until the particle textures have been loaded. */
	public static void spawn(ClientWorld world, double x, double y, double z, double vx, double vy, double vz,
			int kind, float r, float g, float b, float size, int life) {
		if (kind == SPARK) {
			SparkParticle.spawn(world, x, y, z, vx, vy, vz, size, life, false);
			return;
		}
		if (metalSprites != null && glassSprites != null && GolfGtiConfig.get().debris.keep(world.random)) {
			MinecraftClient.getInstance().particleManager.addParticle(new ShardParticle(world, x, y, z, vx, vy, vz, kind, r, g, b, size, life));
		}
	}

	@Override
	public void tick() {
		double falling = this.velocityY;
		this.prevAngle = this.angle;
		super.tick();
		if (this.onGround) {
			if (falling < -0.15) {
				// Bounces once or twice before it lies still
				this.velocityY = -falling * 0.35;
				this.onGround = false;
				this.spin *= 0.6f;
			} else {
				this.spin = 0f;
			}
		}
		this.angle += this.spin;
		if (this.kind == GLASS) {
			// Each sliver catches the light as it turns
			float glint = Math.max(0f, MathHelper.sin(this.age * 0.8f + this.glintPhase));
			glint = glint * glint * glint * glint * glint * glint;
			setColor(Math.min(1f, this.baseR * 0.85f + glint * 0.6f), Math.min(1f, this.baseG * 0.85f + glint * 0.6f), Math.min(1f, this.baseB * 0.85f + glint * 0.6f));
			this.alpha = 0.7f + glint * 0.3f;
			if (this.age > this.maxAge - 12) {
				this.alpha *= (this.maxAge - this.age) / 12f;
			}
		}
	}

	@Override
	protected int getBrightness(float tint) {
		int base = super.getBrightness(tint);
		return this.kind == GLASS ? Math.max(base, 0x900090) : base;
	}

	@Override
	public ParticleTextureSheet getType() {
		return this.kind == METAL ? ParticleTextureSheet.PARTICLE_SHEET_OPAQUE : ParticleTextureSheet.PARTICLE_SHEET_TRANSLUCENT;
	}

	public record Factory(FabricSpriteProvider provider) implements ParticleFactory<SimpleParticleType> {
		public Factory {
			metalSprites = provider;
		}

		@Override
		public Particle createParticle(SimpleParticleType type, ClientWorld world, double x, double y, double z, double vx, double vy, double vz) {
			if (glassSprites == null) {
				return null;
			}
			return new ShardParticle(world, x, y, z, vx, vy, vz, METAL, 0.5f, 0.5f, 0.52f, 0.08f, 60);
		}
	}

	public record GlassFactory(FabricSpriteProvider provider) implements ParticleFactory<SimpleParticleType> {
		public GlassFactory {
			glassSprites = provider;
		}

		@Override
		public Particle createParticle(SimpleParticleType type, ClientWorld world, double x, double y, double z, double vx, double vy, double vz) {
			return new ShardParticle(world, x, y, z, vx, vy, vz, GLASS, 0.8f, 0.92f, 0.95f, 0.05f, 60);
		}
	}
}
