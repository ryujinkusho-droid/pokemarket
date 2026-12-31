package br.riyu.pokemarket.shops;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;

/**
 * Um estabelecimento. Nao e o jogador: tem id, nome, brasao, equipe, estoque e historico proprios (os dois ultimos
 * em MercadoData), e o dono pode ter varias. Sem balcao ("pos" null), a loja espera o dono ligar um.
 *
 * @param criadaEm    0 nas lojas de antes da 1.3
 * @param brasao      vazio, o id de uma imagem da biblioteca, ou "png:" seguido do codigo da imagem enviada
 * @param aberta      fechada, os produtos nao aparecem nem podem ser comprados
 * @param donoVisivel se os visitantes veem o nome do dono
 * @param equipe      permissoes de cada funcionario, como bits de Permissao
 * @param prazo       hora em que a exclusao se completa; 0 se ninguem pediu a exclusao
 * @param ofertaPara  jogador que pode aceitar ser o novo dono, ou null
 */
public record Loja(UUID id, UUID dono, String nome, Ramo ramo, long criadaEm, String dimensao, BlockPos pos,
                   String brasao, boolean aberta, boolean donoVisivel, Map<UUID, Integer> equipe, long prazo,
                   UUID ofertaPara) {
    public static final int MAX_NOME = 32;

    public Loja {
        equipe = Map.copyOf(equipe);
    }

    public static Loja nova(UUID dono, String nome, Ramo ramo, String brasao) {
        return new Loja(UUID.randomUUID(), dono, nome, ramo, System.currentTimeMillis(), "", null, brasao, true, true,
                Map.of(), 0, null);
    }

    public int permissoes(UUID jogador) {
        return jogador.equals(dono) ? Permissao.TODAS : equipe.getOrDefault(jogador, 0);
    }

    /** Durante o prazo de exclusao nada e vendido, anunciado ou alterado. */
    public boolean excluindo() {
        return prazo > 0;
    }

    public Loja em(String novaDimensao, BlockPos novaPos) {
        return new Loja(id, dono, nome, ramo, criadaEm, novaDimensao, novaPos, brasao, aberta, donoVisivel, equipe,
                prazo, ofertaPara);
    }

    public Loja comIdentidade(String novoNome, Ramo novoRamo, String novoBrasao) {
        return new Loja(id, dono, novoNome, novoRamo, criadaEm, dimensao, pos, novoBrasao, aberta, donoVisivel, equipe,
                prazo, ofertaPara);
    }

    public Loja comBrasao(String novo) {
        return comIdentidade(nome, ramo, novo);
    }

    public Loja comNome(String novo) {
        return comIdentidade(novo, ramo, brasao);
    }

    public Loja comRamo(Ramo novo) {
        return comIdentidade(nome, novo, brasao);
    }

    private Loja comVisual(boolean novaAberta, boolean novoVisivel) {
        return new Loja(id, dono, nome, ramo, criadaEm, dimensao, pos, brasao, novaAberta, novoVisivel, equipe, prazo,
                ofertaPara);
    }

    public Loja comAberta(boolean nova) {
        return comVisual(nova, donoVisivel);
    }

    public Loja comDonoVisivel(boolean novo) {
        return comVisual(aberta, novo);
    }

    private Loja comEquipe(Map<UUID, Integer> nova) {
        return new Loja(id, dono, nome, ramo, criadaEm, dimensao, pos, brasao, aberta, donoVisivel, nova, prazo,
                ofertaPara);
    }

    public Loja comFuncionario(UUID quem, int permissoes) {
        Map<UUID, Integer> nova = new HashMap<>(equipe);
        nova.put(quem, permissoes);
        return comEquipe(nova);
    }

    public Loja semFuncionario(UUID quem) {
        Map<UUID, Integer> nova = new HashMap<>(equipe);
        nova.remove(quem);
        return comEquipe(nova);
    }

    /** Pedir a exclusao tambem retira a oferta de transferencia. */
    public Loja comPrazo(long novo) {
        return new Loja(id, dono, nome, ramo, criadaEm, dimensao, pos, brasao, aberta, donoVisivel, equipe, novo, null);
    }

    public Loja comOferta(UUID para) {
        return new Loja(id, dono, nome, ramo, criadaEm, dimensao, pos, brasao, aberta, donoVisivel, equipe, prazo, para);
    }

    public Loja comDono(UUID novo) {
        return new Loja(id, novo, nome, ramo, criadaEm, dimensao, pos, brasao, aberta, donoVisivel, equipe, prazo, null)
                .semFuncionario(novo);
    }

    /** O que sobra depois da exclusao, so para consulta: sem lugar, equipe nem brasao. */
    public Loja encerrada(long quando) {
        return new Loja(id, dono, nome, ramo, criadaEm, "", null, "", false, donoVisivel, Map.of(), quando, null);
    }

    /** Tira codigos de cor e caracteres invisiveis. */
    public static String limparNome(String nome, int maximo) {
        String limpo = nome.replaceAll("[\\p{Cntrl}\u00a7]", "").trim();
        return limpo.length() > maximo ? limpo.substring(0, maximo).trim() : limpo;
    }

    public CompoundTag salvar() {
        CompoundTag t = new CompoundTag();
        t.putUUID("Id", id);
        t.putUUID("Dono", dono);
        t.putString("Nome", nome);
        t.putString("Ramo", ramo.name());
        t.putLong("CriadaEm", criadaEm);
        t.putLong("Prazo", prazo);
        if (ofertaPara != null) t.putUUID("OfertaPara", ofertaPara);
        t.putString("Dimensao", dimensao);
        if (pos != null) t.putLong("Pos", pos.asLong());
        t.putString("Brasao", brasao);
        t.putBoolean("Fechada", !aberta);
        t.putBoolean("DonoOculto", !donoVisivel);
        ListTag lista = new ListTag();
        equipe.forEach((quem, permissoes) -> {
            CompoundTag f = new CompoundTag();
            f.putUUID("Id", quem);
            f.putInt("Permissoes", permissoes);
            lista.add(f);
        });
        t.put("Equipe", lista);
        return t;
    }

    public static Loja carregar(CompoundTag t) {
        Map<UUID, Integer> equipe = new HashMap<>();
        ListTag lista = t.getList("Equipe", Tag.TAG_COMPOUND);
        for (int i = 0; i < lista.size(); i++) {
            CompoundTag f = lista.getCompound(i);
            equipe.put(f.getUUID("Id"), f.getInt("Permissoes") & Permissao.TODAS);
        }
        Ramo ramo = Ramo.GERAL;
        for (Ramo r : Ramo.values()) if (r.name().equals(t.getString("Ramo"))) ramo = r;
        return new Loja(t.getUUID("Id"), t.getUUID("Dono"), t.getString("Nome"), ramo, t.getLong("CriadaEm"),
                t.getString("Dimensao"), t.contains("Pos") ? BlockPos.of(t.getLong("Pos")) : null,
                t.getString("Brasao"), !t.getBoolean("Fechada"), !t.getBoolean("DonoOculto"), equipe,
                t.getLong("Prazo"), t.hasUUID("OfertaPara") ? t.getUUID("OfertaPara") : null);
    }
}
