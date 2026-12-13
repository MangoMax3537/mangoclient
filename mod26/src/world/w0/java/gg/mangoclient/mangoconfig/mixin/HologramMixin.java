package gg.mangoclient.mangoconfig.mixin;

import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;

/** 26.2+: no immediate-mode buffers any more, so nothing is drawn into the world here. */
@Mixin(Minecraft.class)
public class HologramMixin {
}
