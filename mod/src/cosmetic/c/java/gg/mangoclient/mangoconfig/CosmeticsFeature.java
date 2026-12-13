package gg.mangoclient.mangoconfig;

import gg.mangoclient.mangoconfig.compat.Compat;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.render.command.OrderedRenderCommandQueue;
import net.minecraft.client.render.entity.feature.FeatureRenderer;
import net.minecraft.client.render.entity.feature.FeatureRendererContext;
import net.minecraft.client.render.entity.model.PlayerEntityModel;
import net.minecraft.client.render.entity.state.PlayerEntityRenderState;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.item.Items;

/** Wings and hats, for the command queue of 1.21.9 on: parts are queued, not drawn. */
public class CosmeticsFeature extends FeatureRenderer<PlayerEntityRenderState, PlayerEntityModel> {
	public CosmeticsFeature(FeatureRendererContext<PlayerEntityRenderState, PlayerEntityModel> context) {
		super(context);
	}

	@Override
	public void render(MatrixStack matrices, OrderedRenderCommandQueue queue, int light, PlayerEntityRenderState state,
					   float limbAngle, float limbDistance) {
		if (state.invisible) return;
		MinecraftClient mc = MinecraftClient.getInstance();
		Entity entity = mc.world == null ? null : mc.world.getEntityById(state.id);
		if (!(entity instanceof AbstractClientPlayerEntity player)) return;
		Cosmetics.Loadout look = Cosmetics.of(player.getUuid());
		if (look == null) return;
		PlayerEntityModel model = getContextModel();
		CosmeticModels.Sink sink = (part, texture, l) ->
			queue.submitModelPart(part, matrices, Compat.cutout(texture), l, OverlayTexture.DEFAULT_UV, null);
		if (!look.wings().isEmpty() && !player.getEquippedStack(EquipmentSlot.CHEST).isOf(Items.ELYTRA)) {
			matrices.push();
			Compat.transform(model.body, matrices);
			CosmeticModels.wings(matrices, look.wings(), state.id, CosmeticModels.pose(player), light, sink);
			matrices.pop();
		}
		if (!look.hat().isEmpty()) {
			matrices.push();
			Compat.transform(model.head, matrices);
			CosmeticModels.hat(matrices, look.hat(), state.id, light, sink);
			matrices.pop();
		}
	}
}
