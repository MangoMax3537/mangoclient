package gg.mangoclient.mangoconfig.mixin;

import gg.mangoclient.mangoconfig.Pvp;
import gg.mangoclient.mangoconfig.Visuals;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleEngine;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleType;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * No Explosions: crystal, TNT and wind charge particles never spawn.
 *
 * Every explosion the client hears about becomes a particle through this one
 * method, so cancelling here catches them all - and returning null is a value
 * vanilla already hands back when a particle is out of range, so every caller
 * copes with it.
 *
 * Particles (Visuals) hooks in at the same places: effects it hides never
 * spawn, every finished particle passes one more method on its way into the
 * world where it can be thinned out, and crit and sharpness bursts can be
 * started more than once.
 */
@Mixin(ParticleEngine.class)
public class ParticleManagerMixin {
	@Inject(
		method = "createParticle(Lnet/minecraft/core/particles/ParticleOptions;DDDDDD)Lnet/minecraft/client/particle/Particle;",
		at = @At("HEAD"), cancellable = true)
	private void mangoconfig$noExplosions(ParticleOptions parameters, double x, double y, double z,
			double velocityX, double velocityY, double velocityZ, CallbackInfoReturnable<Particle> cir) {
		if (Visuals.dropEffect(parameters)) {
			cir.setReturnValue(null);
			return;
		}
		if (!Pvp.noExplosions.value) return;
		ParticleType<?> type = parameters.getType();
		if (type == ParticleTypes.EXPLOSION
			|| type == ParticleTypes.EXPLOSION_EMITTER
			|| type == ParticleTypes.GUST
			|| type == ParticleTypes.SMALL_GUST
			|| type == ParticleTypes.GUST_EMITTER_LARGE
			|| type == ParticleTypes.GUST_EMITTER_SMALL) {
			cir.setReturnValue(null);
		}
	}

	@Unique
	private boolean mangoconfig$repeating;

	@Inject(method = "add(Lnet/minecraft/client/particle/Particle;)V", at = @At("HEAD"), cancellable = true)
	private void mangoconfig$thinOut(Particle particle, CallbackInfo ci) {
		if (Visuals.dropParticle(particle)) ci.cancel();
	}

	@Inject(method = "createTrackingEmitter(Lnet/minecraft/world/entity/Entity;Lnet/minecraft/core/particles/ParticleOptions;)V",
		at = @At("HEAD"))
	private void mangoconfig$moreHitParticles(Entity entity, ParticleOptions effect, CallbackInfo ci) {
		if (mangoconfig$repeating) return;
		int extra = Visuals.extraHitBursts(effect);
		if (extra <= 0) return;
		mangoconfig$repeating = true;
		try {
			for (int i = 0; i < extra; i++) ((ParticleEngine) (Object) this).createTrackingEmitter(entity, effect);
		} finally {
			mangoconfig$repeating = false;
		}
	}
}
