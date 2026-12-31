package br.riyu.pokemarket.client;

import br.riyu.pokemarket.registry.BlocoMercado;
import br.riyu.pokemarket.shops.MostruarioBlockEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import java.util.List;
import java.util.Locale;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.phys.AABB;

/** Desenha os produtos e precos na vitrine e no quadro. Medidas em pixels do modelo (0 a 16), com a frente ao norte. */
class MostruarioRenderer implements BlockEntityRenderer<MostruarioBlockEntity> {
    private static final float P = 1 / 16F;
    /** Prateleira de cima e depois a de baixo, da esquerda para a direita de quem olha. */
    private static final float[][] VITRINE = {{12.5F, 23.2F}, {8, 23.2F}, {3.5F, 23.2F},
            {12.5F, 13.1F}, {8, 13.1F}, {3.5F, 13.1F}};
    private static final float[][] QUADRO = {{11.2F, 11.1F}, {4.8F, 11.1F}, {11.2F, 6.3F}, {4.8F, 6.3F}};

    private final Font fonte;

    MostruarioRenderer(BlockEntityRendererProvider.Context ctx) {
        fonte = ctx.getFont();
    }

    @Override
    public void render(MostruarioBlockEntity be, float parcial, PoseStack pose, MultiBufferSource buffer, int luz,
                       int overlay) {
        List<MostruarioBlockEntity.Exposto> lista = be.expostos();
        if (lista.isEmpty()) return;
        boolean quadro = be.quadro();
        float[][] lugares = quadro ? QUADRO : VITRINE;
        pose.pushPose();
        pose.translate(0.5, 0.5, 0.5);
        pose.mulPose(Axis.YP.rotationDegrees(180 - be.getBlockState().getValue(BlocoMercado.FACING).toYRot()));
        pose.translate(-0.5, -0.5, -0.5);
        for (int i = 0; i < lista.size() && i < lugares.length; i++) {
            MostruarioBlockEntity.Exposto e = lista.get(i);
            if (e.item().isEmpty()) continue;
            float px = lugares[i][0];
            float py = lugares[i][1];
            pose.pushPose();
            pose.translate(px * P, py * P, (quadro ? 6.3F : 5.5F) * P);
            float s = quadro ? 0.17F : 0.3F;
            pose.scale(s, s, quadro ? 0.02F : s);
            Minecraft.getInstance().getItemRenderer().renderStatic(e.item(), ItemDisplayContext.FIXED,
                    quadro ? luz : LightTexture.FULL_BRIGHT, overlay, pose, buffer, be.getLevel(), i);
            pose.popPose();
            if (e.preco() <= 0) continue;
            preco(pose, buffer, luz, String.format(Locale.GERMANY, "%,d", e.preco()), px,
                    quadro ? py - 1.7F : i < 3 ? 19.6F : 8.8F, quadro ? 6.55F : 0.2F, quadro ? 0xFF3A2412 : 0xFFFFD98A);
        }
        pose.popPose();
    }

    /** A vitrine passa do proprio bloco: sem isto, sumiria ao olhar so para a parte de cima. */
    @Override
    public AABB getRenderBoundingBox(MostruarioBlockEntity be) {
        return new AABB(be.getBlockPos()).expandTowards(0, 1, 0);
    }

    private void preco(PoseStack pose, MultiBufferSource buffer, int luz, String texto, float px, float py, float pz,
                       int cor) {
        pose.pushPose();
        pose.translate(px * P, py * P, pz * P);
        pose.mulPose(Axis.YP.rotationDegrees(180));
        // Precos longos encolhem para caber no espaco de 4 pixels.
        float s = Math.min(0.0085F, 0.24F / Math.max(1, fonte.width(texto)));
        pose.scale(s, -s, s);
        fonte.drawInBatch(texto, -fonte.width(texto) / 2F, 0, cor, false, pose.last().pose(), buffer,
                Font.DisplayMode.POLYGON_OFFSET, 0, luz);
        pose.popPose();
    }
}
