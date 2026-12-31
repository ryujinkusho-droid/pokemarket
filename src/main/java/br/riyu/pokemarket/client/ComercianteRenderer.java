package br.riyu.pokemarket.client;

import br.riyu.pokemarket.PokeMarket;
import br.riyu.pokemarket.shops.Comerciante;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.HumanoidMobRenderer;
import net.minecraft.resources.ResourceLocation;

/** Corpo humano do Minecraft com a roupa de mercador. O balanco dos bracos e o aceno ja vem do modelo. */
class ComercianteRenderer extends HumanoidMobRenderer<Comerciante, PlayerModel<Comerciante>> {
    private static final ResourceLocation TEXTURA = PokeMarket.id("textures/entity/comerciante.png");

    ComercianteRenderer(EntityRendererProvider.Context ctx) {
        super(ctx, new PlayerModel<>(ctx.bakeLayer(ModelLayers.PLAYER), false), 0.5F);
    }

    @Override
    public ResourceLocation getTextureLocation(Comerciante comerciante) {
        return TEXTURA;
    }
}
