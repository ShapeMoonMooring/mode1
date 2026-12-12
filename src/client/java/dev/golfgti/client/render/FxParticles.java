package dev.golfgti.client.render;

import dev.golfgti.GolfGti;
import net.fabricmc.fabric.api.client.particle.v1.ParticleFactoryRegistry;

/** Registers the factory of every particle this mod adds. */
public final class FxParticles {
	private FxParticles() {
	}

	public static void register() {
		java.util.List<net.minecraft.client.particle.ParticleTextureSheet> sheets = new java.util.ArrayList<>(dev.golfgti.client.mixin.ParticleManagerAccessor.golfgti$getSheets());
		if (!sheets.contains(FxSheet.ADDITIVE)) {
			sheets.add(FxSheet.ADDITIVE);
			dev.golfgti.client.mixin.ParticleManagerAccessor.golfgti$setSheets(java.util.List.copyOf(sheets));
		}
		ParticleFactoryRegistry registry = ParticleFactoryRegistry.getInstance();
		registry.register(GolfGti.SHARD, ShardParticle.Factory::new);
		registry.register(GolfGti.GLASS, ShardParticle.GlassFactory::new);
		registry.register(GolfGti.SPARK, SparkParticle.Factory::new);
		registry.register(GolfGti.EXHAUST, sprites -> new SmokeParticle.Factory(sprites, SmokeParticle.EXHAUST));
		registry.register(GolfGti.TIRE_SMOKE, sprites -> new SmokeParticle.Factory(sprites, SmokeParticle.TIRE));
		registry.register(GolfGti.SMOKE_DARK, sprites -> new SmokeParticle.Factory(sprites, SmokeParticle.DARK));
		registry.register(GolfGti.STEAM, sprites -> new SmokeParticle.Factory(sprites, SmokeParticle.STEAM));
		registry.register(GolfGti.DUST, sprites -> new SmokeParticle.Factory(sprites, SmokeParticle.DUST));
		registry.register(GolfGti.MIST, sprites -> new SmokeParticle.Factory(sprites, SmokeParticle.MIST));
		registry.register(GolfGti.DROPLET, sprites -> new DropletParticle.Factory(sprites, DropletParticle.WATER));
		registry.register(GolfGti.BLOOD, BloodParticle.Factory::new);
		registry.register(GolfGti.MUD, sprites -> new DropletParticle.Factory(sprites, DropletParticle.CLOD));
		registry.register(GolfGti.STREAM, sprites -> new DropletParticle.Factory(sprites, DropletParticle.STREAM));
		registry.register(GolfGti.SPURT, sprites -> new DropletParticle.Factory(sprites, DropletParticle.SPURT));
		registry.register(GolfGti.FLAME, sprites -> new FlameParticle.Factory(sprites, FlameParticle.FLAME));
		registry.register(GolfGti.BACKFIRE, sprites -> new FlameParticle.Factory(sprites, FlameParticle.BACKFIRE));
		registry.register(GolfGti.FIREBALL, sprites -> new FlameParticle.Factory(sprites, FlameParticle.FIREBALL));
		registry.register(GolfGti.FLASH, sprites -> new FlameParticle.Factory(sprites, FlameParticle.FLASH));
		registry.register(GolfGti.WISP, sprites -> new SmokeParticle.Factory(sprites, SmokeParticle.WISP));
		registry.register(GolfGti.FIZZ, sprites -> new FlutterParticle.Factory(sprites, FlutterParticle.FIZZ));
		registry.register(GolfGti.FIBRE, sprites -> new FlutterParticle.Factory(sprites, FlutterParticle.FIBRE));
	}
}
