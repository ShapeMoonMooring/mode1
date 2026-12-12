package dev.golfgti.client.render;

import dev.golfgti.client.config.GolfGtiConfig;
import net.fabricmc.fabric.api.client.particle.v1.FabricSpriteProvider;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleFactory;
import net.minecraft.client.particle.ParticleTextureSheet;
import net.minecraft.client.particle.SpriteBillboardParticle;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.particle.SimpleParticleType;

/** A drop of blood: thrown, it falls in an arc, and where it comes down it leaves a spot on the ground. */
public class BloodParticle extends SpriteBillboardParticle {
	private BloodParticle(ClientWorld world, double x, double y, double z, double vx, double vy, double vz, FabricSpriteProvider sprites) {
		super(world, x, y, z);
		this.velocityX = vx;
		// What is thrown out by a blow goes up before it comes down
		this.velocityY = vy + Math.sqrt(vx * vx + vz * vz) * 0.6;
		this.velocityZ = vz;
		this.collidesWithWorld = true;
		this.gravityStrength = 1f;
		this.velocityMultiplier = 0.98f;
		this.scale = 0.03f + this.random.nextFloat() * 0.045f;
		this.maxAge = 40 + this.random.nextInt(20);
		setSprite(sprites.getSprite(this.random));
	}

	@Override
	public void tick() {
		super.tick();
		if (this.onGround) {
			BloodSpots.add(this.world, this.x, this.y, this.z, this.scale * (2.2f + this.random.nextFloat() * 2.4f));
			markDead();
		}
	}

	@Override
	public ParticleTextureSheet getType() {
		return ParticleTextureSheet.PARTICLE_SHEET_TRANSLUCENT;
	}

	public record Factory(FabricSpriteProvider sprites) implements ParticleFactory<SimpleParticleType> {
		@Override
		public Particle createParticle(SimpleParticleType type, ClientWorld world, double x, double y, double z, double vx, double vy, double vz) {
			if (!GolfGtiConfig.get().particles.keep(world.random)) {
				return null;
			}
			return new BloodParticle(world, x, y, z, vx, vy, vz, this.sprites);
		}
	}
}
