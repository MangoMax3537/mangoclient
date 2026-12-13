package gg.mangoclient.mangoconfig;

import com.mojang.blaze3d.vertex.PoseStack;
import gg.mangoclient.mangoconfig.compat.Compat;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.Items;

/** Wings and hats, for the command queue of 1.21.9 on: parts are queued, not drawn. */
public class CosmeticsFeature extends RenderLayer<AvatarRenderState, PlayerModel> {
	public CosmeticsFeature(RenderLayerParent<AvatarRenderState, PlayerModel> context) {
		super(context);
	}

	@Override
	public void submit(PoseStack matrices, SubmitNodeCollector queue, int light, AvatarRenderState state,
					   float limbAngle, float limbDistance) {
		if (state.isInvisible) return;
		Minecraft mc = Minecraft.getInstance();
		Entity entity = mc.level == null ? null : mc.level.getEntity(state.id);
		if (!(entity instanceof AbstractClientPlayer player)) return;
		Cosmetics.Loadout look = Cosmetics.of(player.getUUID());
		if (look == null) return;
		PlayerModel model = getParentModel();
		CosmeticModels.Sink sink = (part, texture, l) ->
			queue.submitModelPart(part, matrices, Compat.cutout(texture), l, OverlayTexture.NO_OVERLAY, null);
		if (!look.wings().isEmpty() && !player.getItemBySlot(EquipmentSlot.CHEST).is(Items.ELYTRA)) {
			matrices.pushPose();
			Compat.transform(model.body, matrices);
			CosmeticModels.wings(matrices, look.wings(), state.id, CosmeticModels.pose(player), light, sink);
			matrices.popPose();
		}
		if (!look.hat().isEmpty()) {
			matrices.pushPose();
			Compat.transform(model.head, matrices);
			CosmeticModels.hat(matrices, look.hat(), state.id, light, sink);
			matrices.popPose();
		}
	}
}
