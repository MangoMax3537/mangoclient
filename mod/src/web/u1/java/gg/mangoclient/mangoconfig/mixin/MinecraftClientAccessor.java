package gg.mangoclient.mangoconfig.mixin;

import com.mojang.authlib.minecraft.UserApiService;
import com.mojang.authlib.yggdrasil.ProfileResult;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.SocialInteractionsManager;
import net.minecraft.client.session.ProfileKeys;
import net.minecraft.client.session.Session;
import net.minecraft.util.ApiServices;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Mutable;
import org.spongepowered.asm.mixin.gen.Accessor;

import java.util.concurrent.CompletableFuture;

/** What the in-game account switcher replaces when it signs in as another account (see Compat.switchSession). 1.21.11. */
@Mixin(MinecraftClient.class)
public interface MinecraftClientAccessor {
	@Mutable
	@Accessor("session")
	void mangoconfig$setSession(Session session);

	@Mutable
	@Accessor("gameProfileFuture")
	void mangoconfig$setGameProfileFuture(CompletableFuture<ProfileResult> future);

	@Mutable
	@Accessor("userApiService")
	void mangoconfig$setUserApiService(UserApiService service);

	@Mutable
	@Accessor("userPropertiesFuture")
	void mangoconfig$setUserPropertiesFuture(CompletableFuture<UserApiService.UserProperties> future);

	@Mutable
	@Accessor("socialInteractionsManager")
	void mangoconfig$setSocialInteractionsManager(SocialInteractionsManager manager);

	@Mutable
	@Accessor("profileKeys")
	void mangoconfig$setProfileKeys(ProfileKeys keys);

	@Accessor("apiServices")
	ApiServices mangoconfig$apiServices();
}
