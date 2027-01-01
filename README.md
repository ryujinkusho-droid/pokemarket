# PokéMarket 1.6.0 (Gráfico de IVs e EVs)

Mercado físico de itens e Pokémon com moeda própria para Minecraft 1.21.1, NeoForge 21.1.235 ou mais novo.
Precisa estar no servidor e em cada jogador. O Cobblemon é opcional.

| Elemento | O que faz |
|---|---|
| Balcão de Vendas | Compra, venda, estoque, anúncios, vitrines, equipe, livro-caixa e carteira |
| Comerciante | Atendente do balcão. Clicar nele abre a mesma tela |
| Vitrine | 2 blocos de altura. Em cima 1 Pokémon, embaixo 3 itens, girando; os visitantes clicam para ver a ficha e comprar |
| Quadro de Leilões | 2x2 blocos. Mostra os 6 leilões que acabam primeiro, com lance e tempo. Clique para dar lance, criar e ver o histórico |
| Caixa de Entregas | Clique para retirar o que não coube no inventário, no time ou no PC |
| Placa da Guilda | Mostra o brasão da loja: 24 imagens prontas ou um PNG seu |

## Comerciante
Use o Contrato de Comerciante em um balcão, com 2 blocos livres atrás dele. Agachado, o dono clica no comerciante
para dispensar e receber o contrato de volta. Se o balcão for quebrado, ele deixa o contrato no chão.

## Dono, loja e jogador
- **Loja:** criada pelo jogador na aba Lojas. Tem nome único, categoria, brasão, estoque, anúncios, livro-caixa, vitrines e equipe próprios.
- **Dono:** quem criou a loja. Pode ter 3 lojas (configurável); o limite de 10 vitrines soma todas. O dinheiro das vendas vai
  para a carteira dele.
- **Jogador:** em loja dos outros, só vê o Mercado e a própria Carteira.

Na aba Gestão, o dono abre ou fecha a loja, escolhe se o nome dele aparece, e adiciona funcionários. Cada permissão
(Vitrines, Estoque, Preços, Anúncios, Relatórios, Equipe) vale só naquela loja. Quem tem Equipe só pode dar o que ele
mesmo tem. Nome, brasão e venda de Pokémon são só do dono. Só o dono quebra o balcão e contrata o Comerciante.

Se o balcão for quebrado, a loja fica guardada com tudo. Se for a única sem balcão, ela volta no próximo que o dono
colocar; se houver mais de uma, ele escolhe em Lojas > Ver > Usar neste balcão.

## Minhas Lojas (aba Lojas)
- **Criar:** nome de 3 a 32 letras, sem repetir no servidor, categoria e brasão. Pede confirmação. Coloque um balcão e
  clique nele, ou crie em qualquer outro e ligue ao seu balcão depois.
- **Ver:** situação, números da loja e atalhos para administrar cada parte dela, mesmo de longe.
- **Transferir:** o outro jogador precisa aceitar na aba Lojas dele. Vão junto estoque, itens anunciados, vitrines,
  equipe e histórico. Os Pokémon anunciados voltam para o antigo dono.
- **Excluir:** é preciso digitar o nome da loja. Ela para de vender na hora e é excluída em 24 horas (tempo real, conta
  com o servidor desligado). Até lá dá para cancelar. No fim, itens e Pokémon vão para a Caixa de Entregas do dono, as
  vitrines ficam vazias, as guardadas somem, a equipe perde o acesso e o Comerciante deixa o contrato no chão.
  O histórico de vendas fica guardado para os admins.

## Como vender
1. No balcão, aba Vender, clique em Abrir estoque e guarde os itens.
2. Abra o balcão de novo, escolha o item, a quantidade e o preço por unidade, e clique em Anunciar.

## Como vender Pokémon (com o Cobblemon)
Na aba Vender, seu time aparece antes dos itens. Escolha o Pokémon, o preço e clique em Anunciar.
Ele sai do time e fica guardado no mercado até vender ou você cancelar. Quem compra recebe no time ou, se estiver
cheio, no PC. O mercado recusa Pokémon em batalha, em troca, intransferível ou o último do time.

## Vitrine
A vitrine é só um catálogo: não guarda item nem estoque, e só mostra anúncios ativos da mesma loja.
A prateleira de cima é para 1 Pokémon e a de baixo para 3 itens.
1. Coloque a vitrine a até 32 blocos do seu balcão e anuncie os produtos no balcão.
2. Clique nela, ou vá em Balcão > Vitrines > Configurar, e clique nos anúncios que quer mostrar.
3. O visitante clica para ver a ficha. O botão Comprar leva à compra do mercado, que confere tudo no servidor.

Quem tem mais de uma loja troca a loja da vitrine no botão com o nome dela.
Produto esgotado ou cancelado sai sozinho. Agachado e de mão vazia, o dono vê a vitrine como cliente.
Cada jogador pode ter 10. Vitrine quebrada fica guardada com a configuração e continua contando; ela volta quando você
colocar outra, ou pode ser excluída na aba Vitrines.

## Leilões
Abrem só no Quadro de Leilões, e o mercado só no balcão. O quadro ocupa 2x2 blocos: o bloco clicado é o canto de baixo à
esquerda. Quadros antigos, de 1 bloco, crescem sozinhos se houver lugar; se não houver, caem como item.
- **Criar:** aba Criar, com um item do estoque da loja ou um Pokémon seu, lance inicial, 1, 6, 12 ou 24 horas e compra
  imediata opcional. O produto sai do estoque ou do time até o fim. Exige loja própria ou permissão de Anúncios.
  Quem tem mais de uma escolhe em Trocar loja.
- **Lance:** o valor sai da carteira na hora e volta inteiro se alguém cobrir. Cada lance precisa passar o anterior em
  5%, arredondado para cima. Lance no último minuto soma 1 minuto.
- **Fim:** acontece sozinho, mesmo com todos offline; o tempo também conta com o servidor desligado. O vencedor retira na
  Caixa de Entregas e o dono da loja recebe o valor menos a taxa de 5%. Sem lances, o produto volta e não há taxa.
- **Cancelar:** só enquanto ninguém deu lance.
- Loja com leilão ativo não pode ser transferida, e com lances não pode ser excluída.

## Gráfico de IVs, EVs e atributos
Na ficha de um Pokémon (vitrine, compra e leilão), os botões Dados, IVs, EVs e Atributos trocam o texto por um gráfico de
hexágono. Nos IVs a borda vale 31, nos EVs 252, e nos atributos o maior valor do próprio Pokémon. Na compra, ele aparece
ao lado do preço, se a janela tiver largura.

## Filtros
Valem no mercado e nos leilões, todos juntos: nível, tipos, preço e raridade. Shiny, tipos, lendário, mítico,
ultracriatura e paradoxo vêm do Cobblemon. "Raro" é o que tem uma das categorias de `pokemonRaroCategorias` ou taxa de
captura até `pokemonRaroCaptura`.

## Brasão da loja
O brasão pertence à loja. A placa usa a loja do balcão seu mais próximo, a até 32 blocos.
Troque a imagem e o nome da loja clicando na placa ou em Balcão > Gestão > Nome e brasão. Se mudar o balcão de lugar, o brasão vai junto.
O PNG pode ter até 4 MB e 2048x2048. Ele é lido no computador do jogador, reduzido para 64x64 sem distorcer, e só as
cores vão para o servidor.

## Vindo da 1.2
Faça uma cópia do mundo antes. As lojas continuam. Se duas tiverem o mesmo nome, a segunda ganha um número no final.

## Vindo da 1.1
Faça uma cópia do mundo antes. O estoque, as vendas e os totais eram do jogador e passam para a primeira loja dele. Quem
não tem loja recebe tudo ao colocar um balcão.

## Vindo da 1.0.2
Faça uma cópia do mundo antes. Os produtos que estavam expostos nas vitrines precisam ser escolhidos de novo, porque
agora só entra o que está anunciado. Servidor e jogadores precisam usar a mesma versão.

## Vindo da 1.0.0 ou da 1.0.1
Os blocos Estoque e Livro-caixa viraram parte do balcão: em mundos antigos, eles aparecem como balcões.
Saldos, estoques, anúncios e histórico continuam. Balcões, vitrines, quadros e placas antigos precisam ser
quebrados e colocados de novo para ganhar loja, dono e brasão.

## Administração (operador)
    /pokemarket saldo <jogador>
    /pokemarket adicionar <jogador> <valor>
    /pokemarket remover <jogador> <valor>
    /pokemarket removerbrasao <jogador>
    /pokemarket leilao listar
    /pokemarket leilao cancelar <código>       cancela mesmo com lances e devolve o dinheiro
    /pokemarket loja listar <jogador>          mostra as lojas ativas e as excluídas
    /pokemarket loja excluir <nome>            exclui respeitando o prazo
    /pokemarket loja cancelarexclusao <nome>
    /pokemarket loja encerrar <nome>           exclui na hora e devolve tudo ao dono

Configuração em `serverconfig/pokemarket-server.toml`, na pasta do mundo: saldo inicial (500), taxa de venda (5%),
máximo de anúncios (20), máximo de vitrines por jogador (`maxVitrinesPorJogador`, 10), lojas por jogador (`maxLojasPorJogador`, 3), custo
para criar (`custoCriarLoja`, 0), prazo de exclusão (`horasParaExcluirLoja`, 24), `jogadoresCriamLojas`,
`permitirTransferirLoja`, opções dos leilões (começam com `leilao`) e do filtro Raro, tamanho do histórico (100), preço máximo e
permissão para enviar PNG.
Os dados ficam em `data/pokemarket.dat` e `data/pokemarket_imagens.dat`, na pasta do mundo.

## Compilar e testar
O GitHub Actions compila, publica o `.jar` em Artifacts e depois roda os testes dentro de um servidor do Minecraft.
Com Java 21 e Gradle 8.14 no PC: `gradle build` e `gradle runGameTestServer`.

## Organização
`config`, `registry`, `data` (o que é salvo), `economy`, `storage`, `itemmarket`, `pokemonmarket`, `auction`, `transactions`, `network`,
`client` (telas), `shops` (comerciante e vitrines), `admin` e `teste`.
