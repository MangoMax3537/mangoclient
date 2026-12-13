package gg.mangoclient.mangoconfig.mixin;

import java.util.List;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.multiplayer.ServerList;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Keeps MangoClient partner servers in the vanilla multiplayer list while
 * leaving every player-created entry and all normal list behaviour untouched. */
@Mixin(ServerList.class)
public abstract class ServerListMixin {
	@Unique private static final String MANGO_PARTNER_NAME = "§6★ §rVincentVanilla";
	@Unique private static final String MANGO_PARTNER_ADDRESS = "vincentvanilla.net";

	@Shadow @Final private List<ServerData> serverList;
	@Shadow public abstract ServerData get(int index);
	@Shadow public abstract void save();

	private static String mangoconfig$normalAddress(String address) {
		if (address == null) return "";
		String value = address.trim().toLowerCase(java.util.Locale.ROOT);
		if (value.endsWith(".")) value = value.substring(0, value.length() - 1);
		if (value.endsWith(":25565")) value = value.substring(0, value.length() - 6);
		return value;
	}

	private static boolean mangoconfig$isPartner(ServerData server) {
		return server != null && MANGO_PARTNER_ADDRESS.equals(mangoconfig$normalAddress(server.ip));
	}

	/** Return whether the persisted list needs another save. */
	private boolean mangoconfig$pinPartner() {
		boolean changed = serverList.isEmpty() || !mangoconfig$isPartner(serverList.get(0));
		ServerData partner = null;
		int matches = 0;
		for (ServerData candidate : serverList) {
			if (!mangoconfig$isPartner(candidate)) continue;
			matches++;
			if (partner == null) partner = candidate;
		}
		serverList.removeIf(ServerListMixin::mangoconfig$isPartner);
		if (partner == null) {
			partner = new ServerData(MANGO_PARTNER_NAME, MANGO_PARTNER_ADDRESS, ServerData.Type.OTHER);
		}
		changed |= matches != 1
			|| !MANGO_PARTNER_NAME.equals(partner.name)
			|| !MANGO_PARTNER_ADDRESS.equals(partner.ip);
		partner.name = MANGO_PARTNER_NAME;
		partner.ip = MANGO_PARTNER_ADDRESS;
		serverList.add(0, partner);
		return changed;
	}

	@Inject(method = "load", at = @At("RETURN"))
	private void mangoconfig$pinAfterLoad(CallbackInfo ci) {
		if (mangoconfig$pinPartner()) save();
	}

	@Inject(method = "save", at = @At("HEAD"))
	private void mangoconfig$pinBeforeSave(CallbackInfo ci) {
		mangoconfig$pinPartner();
	}

	@Inject(method = "swap", at = @At("HEAD"), cancellable = true)
	private void mangoconfig$keepPartnerFirst(int first, int second, CallbackInfo ci) {
		if (mangoconfig$isPartner(get(first)) || mangoconfig$isPartner(get(second))) ci.cancel();
	}

	@Inject(method = "remove", at = @At("HEAD"), cancellable = true)
	private void mangoconfig$keepPartnerPresent(ServerData server, CallbackInfo ci) {
		if (mangoconfig$isPartner(server)) ci.cancel();
	}

	@Inject(method = "replace", at = @At("HEAD"), cancellable = true)
	private void mangoconfig$keepPartnerFixed(int index, ServerData replacement, CallbackInfo ci) {
		if (mangoconfig$isPartner(get(index))) ci.cancel();
	}
}
