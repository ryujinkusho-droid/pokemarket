package br.riyu.pokemarket.shops;

import br.riyu.pokemarket.data.MercadoData;
import br.riyu.pokemarket.network.Sessoes;
import br.riyu.pokemarket.registry.BlocoMercado;
import br.riyu.pokemarket.registry.Funcao;
import br.riyu.pokemarket.registry.Registros;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/** Atendente do balcao. Nao guarda nada nem vende por conta propria: so abre a tela do balcao dele. */
public class Comerciante extends PathfinderMob {
    private BlockPos balcao;
    private Vec3 posto;
    private UUID dono;
    private UUID loja;

    public Comerciante(EntityType<? extends Comerciante> tipo, Level mundo) {
        super(tipo, mundo);
        setNoGravity(true);
        setPersistenceRequired();
    }

    public void assumirPosto(BlockPos balcao, BlockPos lugar, Direction frente, UUID dono) {
        this.balcao = balcao.immutable();
        this.posto = Vec3.atBottomCenterOf(lugar);
        this.dono = dono;
        moveTo(posto.x, posto.y, posto.z, frente.toYRot(), 0);
        setYBodyRot(frente.toYRot());
        setYHeadRot(frente.toYRot());
    }

    public BlockPos balcao() {
        return balcao;
    }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(1, new LookAtPlayerGoal(this, Player.class, 6.0F, 1.0F));
        goalSelector.addGoal(2, new RandomLookAroundGoal(this));
    }

    @Override
    public void tick() {
        super.tick();
        if (level().isClientSide || balcao == null) return;
        if (posto != null && position().distanceToSqr(posto) > 0.01) {
            setDeltaMovement(Vec3.ZERO);
            teleportTo(posto.x, posto.y, posto.z);
        }
        if (tickCount % 20 == 0 && level().isLoaded(balcao) && (!balcaoExiste() || lojaAcabou())) dispensar();
    }

    private boolean balcaoExiste() {
        return level().getBlockState(balcao).getBlock() instanceof BlocoMercado b && b.funcao == Funcao.BALCAO;
    }

    /** Acompanha a loja do balcao. Se ela foi excluida e nenhuma outra assumiu o balcao, o trabalho acabou. */
    private boolean lojaAcabou() {
        MercadoData dados = MercadoData.de(((ServerLevel) level()).getServer());
        Loja l = dados.lojaEm(level().dimension().location().toString(), balcao);
        if (l == null) return loja != null && dados.loja(loja) == null;
        loja = l.id();
        dono = l.dono();
        return false;
    }

    /** Vai embora e deixa o contrato, para poder contratar de novo. */
    private void dispensar() {
        spawnAtLocation(Registros.CONTRATO.get());
        discard();
    }

    @Override
    protected InteractionResult mobInteract(Player jogador, InteractionHand mao) {
        if (mao != InteractionHand.MAIN_HAND) return InteractionResult.PASS;
        if (jogador instanceof ServerPlayer sp && balcao != null) {
            if (sp.isSecondaryUseActive() && (sp.getUUID().equals(dono) || sp.hasPermissions(2))) {
                sp.displayClientMessage(Component.translatable("pokemarket.msg.dispensado"), true);
                dispensar();
            } else {
                swing(InteractionHand.MAIN_HAND, true);
                playSound(SoundEvents.VILLAGER_YES, 0.7F, 0.9F);
                Sessoes.atender(sp, balcao);
            }
        }
        return InteractionResult.sidedSuccess(level().isClientSide);
    }

    @Override
    public boolean isInvulnerableTo(DamageSource fonte) {
        return !fonte.is(DamageTypeTags.BYPASSES_INVULNERABILITY);
    }

    @Override
    public boolean isPushable() {
        return false;
    }

    @Override
    public boolean canBeLeashed() {
        return false;
    }

    @Override
    public boolean removeWhenFarAway(double distancia) {
        return false;
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        if (balcao != null) tag.putLong("Balcao", balcao.asLong());
        if (dono != null) tag.putUUID("Dono", dono);
        if (loja != null) tag.putUUID("Loja", loja);
        if (posto != null) {
            tag.putDouble("PostoX", posto.x);
            tag.putDouble("PostoY", posto.y);
            tag.putDouble("PostoZ", posto.z);
        }
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        balcao = tag.contains("Balcao") ? BlockPos.of(tag.getLong("Balcao")) : null;
        dono = tag.hasUUID("Dono") ? tag.getUUID("Dono") : null;
        loja = tag.hasUUID("Loja") ? tag.getUUID("Loja") : null;
        posto = tag.contains("PostoX")
                ? new Vec3(tag.getDouble("PostoX"), tag.getDouble("PostoY"), tag.getDouble("PostoZ")) : null;
    }
}
