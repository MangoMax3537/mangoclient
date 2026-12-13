package gg.mangoclient.mangoconfig;

import gg.mangoclient.mangoconfig.compat.Compat;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.entity.feature.FeatureRenderer;
import net.minecraft.client.render.entity.feature.FeatureRendererContext;
import net.minecraft.client.render.entity.model.PlayerEntityModel;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.item.Items;

/** Wings and hats, for the renderer that still hands features the entity. */
public class CosmeticsFeature extends FeatureRenderer<AbstractClientPlayerEntity, PlayerEntityModel<AbstractClientPlayerEntity>> {
	public CosmeticsFeature(FeatureRendererContext<AbstractClientPlayerEntity, PlayerEntityModel<AbstractClientPlayerEntity>> context) {
		super(context);
	}

	@Override
	public void render(MatrixStack matrices, VertexConsumerProvider vertices, int light, AbstractClientPlayerEntity player,
					   float limbAngle, float limbDistance, float tickDelta, float animationProgress, float headYaw, float headPitch) {
		if (player.isInvisible()) return;
		Cosmetics.Loadout look = Cosmetics.of(player.getUuid());
		if (look == null) return;
		PlayerEntityModel<AbstractClientPlayerEntity> model = getContextModel();
		CosmeticModels.Sink sink = (part, texture, l) ->
			part.render(matrices, vertices.getBuffer(Compat.cutout(texture)), l, OverlayTexture.DEFAULT_UV);
		if (!look.wings().isEmpty() && !player.getEquippedStack(EquipmentSlot.CHEST).isOf(Items.ELYTRA)) {
			matrices.push();
			Compat.transform(model.body, matrices);
			CosmeticModels.wings(matrices, look.wings(), player.getId(), CosmeticModels.pose(player), light, sink);
			matrices.pop();
		}
		if (!look.hat().isEmpty()) {
			matrices.push();
			Compat.transform(model.head, matrices);
			CosmeticModels.hat(matrices, look.hat(), player.getId(), light, sink);
			matrices.pop();
		}
	}
}
