package com.espreitador;

import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.HumanoidMobRenderer;
import net.minecraft.resources.ResourceLocation;

public class EspreitadorRenderer extends HumanoidMobRenderer<EspreitadorEntity, HumanoidModel<EspreitadorEntity>> {

    private static final ResourceLocation TEXTURE =
            new ResourceLocation(Espreitador.MODID, "textures/entity/espreitador.png");

    public EspreitadorRenderer(EntityRendererProvider.Context context) {
        super(context, new HumanoidModel<EspreitadorEntity>(context.bakeLayer(ModelLayers.ZOMBIE)), 0.5F);
    }

    @Override
    public ResourceLocation getTextureLocation(EspreitadorEntity entity) {
        return TEXTURE;
    }
}
