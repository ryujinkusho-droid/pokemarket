package br.riyu.pokemarket.client;

import br.riyu.pokemarket.registry.BlocoMercado;
import br.riyu.pokemarket.shops.MostruarioBlockEntity;
import br.riyu.pokemarket.shops.Vitrine;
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
    /** O Pokemon em cima e os 3 itens embaixo, da esquerda para a direita de quem olha. */
    private static final float[][] VITRINE = {{8, 20.1F}, {12.5F, 12.4F}, {8, 12.4F}, {3.5F, 12.4F}};
    /** Uma volta a cada 9 segundos. */
    private static final int VOLTA = 180;
    private static final float TAMANHO_POKEMON = 0.6F;
    /** O Cobblemon achata a profundidade do Pokemon em forma de item; isto devolve o volume para ele girar. */
    private static final float PROFUNDIDADE = 4.6F;
    /** Um por pergaminho, a partir do bloco da base: o quadro se estende para os x negativos. */
    private static final float[][] QUADRO = {{8, 23}, {0, 23}, {-8, 23}, {8, 12.2F}, {0, 12.2F}, {-8, 12.2F}};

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
        float angulo = quadro || be.getLevel() == null ? 0
                : (be.getLevel().getGameTime() % VOLTA + parcial) * 360 / VOLTA;
        for (int i = 0; i < lista.size() && i < lugares.length; i++) {
            MostruarioBlockEntity.Exposto e = lista.get(i);
            if (e.item().isEmpty()) continue;
            boolean pokemon = !quadro && i == Vitrine.LUGAR_POKEMON;
            float px = lugares[i][0];
            float py = lugares[i][1];
            pose.pushPose();
            pose.translate(px * P, py * P, (quadro ? 6.3F : pokemon ? 6 : 5.5F) * P);
            if (!quadro) pose.mulPose(Axis.YP.rotationDegrees(angulo));
            if (pokemon) {
                // Os pes ficam 0.25 abaixo do centro do item; sobe para apoiar na prateleira.
                pose.translate(0, 0.25F * TAMANHO_POKEMON, 0);
                pose.scale(TAMANHO_POKEMON, TAMANHO_POKEMON, TAMANHO_POKEMON * PROFUNDIDADE);
            } else {
                float s = quadro ? 0.31F : 0.28F;
                pose.scale(s, s, quadro ? 0.02F : s);
            }
            Minecraft.getInstance().getItemRenderer().renderStatic(e.item(), pokemon ? ItemDisplayContext.GROUND
                            : ItemDisplayContext.FIXED,
                    quadro ? luz : LightTexture.FULL_BRIGHT, overlay, pose, buffer, be.getLevel(), i);
            pose.popPose();
            if (e.preco() <= 0) continue;
            preco(pose, buffer, luz, String.format(Locale.GERMANY, "%,d", e.preco()), px,
                    quadro ? py - 2.9F : pokemon ? 19.6F : 8.8F, quadro ? 6.55F : 0.2F, quadro ? 0xFF3A2412 : 0xFFFFD98A,
                    pokemon ? 0.7F : quadro ? 0.42F : 0.24F, quadro ? 0.011F : 0.0085F);
            if (e.fim() > 0) {
                preco(pose, buffer, luz, Tempo.curto(e.fim() - System.currentTimeMillis()), px, py - 4.6F, 6.55F,
                        0xFF7A2318, 0.42F, 0.009F);
            }
        }
        pose.popPose();
    }

    /** Os dois passam do proprio bloco: sem isto, sumiriam ao olhar so para as outras partes. */
    @Override
    public AABB getRenderBoundingBox(MostruarioBlockEntity be) {
        AABB area = new AABB(be.getBlockPos()).expandTowards(0, 1, 0);
        return be.quadro() ? area.inflate(1, 0, 1) : area;
    }

    private void preco(PoseStack pose, MultiBufferSource buffer, int luz, String texto, float px, float py, float pz,
                       int cor, float largura, float tamanho) {
        pose.pushPose();
        pose.translate(px * P, py * P, pz * P);
        pose.mulPose(Axis.YP.rotationDegrees(180));
        // Precos longos encolhem para caber na largura, em blocos.
        float s = Math.min(tamanho, largura / Math.max(1, fonte.width(texto)));
        pose.scale(s, -s, s);
        fonte.drawInBatch(texto, -fonte.width(texto) / 2F, 0, cor, false, pose.last().pose(), buffer,
                Font.DisplayMode.POLYGON_OFFSET, 0, luz);
        pose.popPose();
    }
}
