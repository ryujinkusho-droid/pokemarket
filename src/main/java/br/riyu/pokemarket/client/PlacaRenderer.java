package br.riyu.pokemarket.client;

import br.riyu.pokemarket.registry.PlacaGuilda;
import br.riyu.pokemarket.shops.PlacaBlockEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;

/** Desenha o brasao dentro da moldura da placa. */
class PlacaRenderer implements BlockEntityRenderer<PlacaBlockEntity> {
    private static final float ESQUERDA = 13.5F / 16;
    private static final float DIREITA = 2.5F / 16;
    private static final float BAIXO = 1.5F / 16;
    private static final float CIMA = 12.5F / 16;
    private static final float Z = 14.4F / 16;

    PlacaRenderer(BlockEntityRendererProvider.Context ctx) {}

    @Override
    public void render(PlacaBlockEntity be, float parcial, PoseStack pose, MultiBufferSource buffer, int luz,
                       int overlay) {
        ImagensCliente.Recorte r = ImagensCliente.de(be.brasao());
        if (r == null) return;
        float u0 = (float) r.u() / r.larguraTotal();
        float u1 = (float) (r.u() + r.lado()) / r.larguraTotal();
        float v0 = (float) r.v() / r.alturaTotal();
        float v1 = (float) (r.v() + r.lado()) / r.alturaTotal();
        pose.pushPose();
        pose.translate(0.5, 0.5, 0.5);
        pose.mulPose(Axis.YP.rotationDegrees(180 - be.getBlockState().getValue(PlacaGuilda.FACING).toYRot()));
        pose.translate(-0.5, -0.5, -0.5);
        VertexConsumer c = buffer.getBuffer(RenderType.entityTranslucent(r.textura()));
        PoseStack.Pose p = pose.last();
        ponto(c, p, ESQUERDA, BAIXO, u0, v1, luz);
        ponto(c, p, ESQUERDA, CIMA, u0, v0, luz);
        ponto(c, p, DIREITA, CIMA, u1, v0, luz);
        ponto(c, p, DIREITA, BAIXO, u1, v1, luz);
        pose.popPose();
    }

    private static void ponto(VertexConsumer c, PoseStack.Pose p, float x, float y, float u, float v, int luz) {
        c.addVertex(p, x, y, Z).setColor(0xFFFFFFFF).setUv(u, v).setOverlay(OverlayTexture.NO_OVERLAY).setLight(luz)
                .setNormal(p, 0, 0, -1);
    }
}
