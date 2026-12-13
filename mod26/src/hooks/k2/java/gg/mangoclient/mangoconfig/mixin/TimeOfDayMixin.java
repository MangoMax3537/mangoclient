package gg.mangoclient.mangoconfig.mixin;

import gg.mangoclient.mangoconfig.Visuals;
import net.minecraft.client.ClientClockManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Weather & Time: the hour the client draws. The client world's properties
 * are only ever read for showing the day - the sky, its light and the moon -
 * so this never reaches the server, which keeps its own clock and sends it
 * again every second.
 */
@Mixin(ClientClockManager.ClientClockInstance.class)
public class TimeOfDayMixin {
	@Inject(method = "totalTicks", at = @At("RETURN"), cancellable = true)
	private void mangoconfig$time(CallbackInfoReturnable<Long> cir) {
		long vanilla = cir.getReturnValueJ();
		long shown = Visuals.timeOfDay(vanilla);
		if (shown != vanilla) cir.setReturnValue(shown);
	}
}
