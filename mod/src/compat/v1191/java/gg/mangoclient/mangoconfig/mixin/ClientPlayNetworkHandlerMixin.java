package gg.mangoclient.mangoconfig.mixin;

import net.minecraft.client.network.ClientPlayNetworkHandler;
import org.spongepowered.asm.mixin.Mixin;

/** 1.20-1.20.1: play has no ping packet to read, so there is nothing to hook. */
@Mixin(ClientPlayNetworkHandler.class)
public class ClientPlayNetworkHandlerMixin {
}
