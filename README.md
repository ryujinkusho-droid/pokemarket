# PokéMarket 1.1.1 (Pokémon e catálogo das vitrines)

Mercado físico de itens e Pokémon com moeda própria para Minecraft 1.21.1, NeoForge 21.1.235 ou mais novo.
Precisa estar no servidor e em cada jogador. O Cobblemon é opcional.

| Elemento | O que faz |
|---|---|
| Balcão de Vendas | Compra, venda, estoque, anúncios, carteira, livro-caixa e Minhas Vitrines |
| Comerciante | Atendente do balcão. Clicar nele abre a mesma tela |
| Vitrine | 2 blocos de altura. Em cima 1 Pokémon, embaixo 3 itens, girando; os visitantes clicam para ver a ficha e comprar |
| Quadro de Leilões | Mostra os 4 anúncios mais novos do mercado. Leilões entram na 1.3 |
| Caixa de Entregas | Clique para retirar o que não coube no inventário, no time ou no PC |
| Placa da Guilda | Mostra o brasão da loja: 24 imagens prontas ou um PNG seu |

## Comerciante
Use o Contrato de Comerciante em um balcão, com 2 blocos livres atrás dele. Agachado, o dono clica no comerciante
para dispensar e receber o contrato de volta. Se o balcão for quebrado, ele deixa o contrato no chão.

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

Produto esgotado ou cancelado sai sozinho. Agachado e de mão vazia, o dono vê a vitrine como cliente.
Cada jogador pode ter 10. Vitrine quebrada fica guardada com a configuração e continua contando; ela volta quando você
colocar outra, ou pode ser excluída na aba Vitrines.

## Brasão da loja
Cada Balcão cria uma loja, e o brasão pertence a ela. A placa usa a loja do balcão seu mais próximo, a até 32 blocos.
Troque a imagem e o nome da loja clicando na placa ou em Balcão > Anúncios > Brasão da loja. Se mudar o balcão de lugar, o brasão vai junto.
O PNG pode ter até 4 MB e 2048x2048. Ele é lido no computador do jogador, reduzido para 64x64 sem distorcer, e só as
cores vão para o servidor.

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

Configuração em `serverconfig/pokemarket-server.toml`, na pasta do mundo: saldo inicial (500), taxa de venda (5%),
máximo de anúncios (20), máximo de vitrines por jogador (`maxVitrinesPorJogador`, 10), tamanho do histórico (100), preço máximo e
permissão para enviar PNG.
Os dados ficam em `data/pokemarket.dat` e `data/pokemarket_imagens.dat`, na pasta do mundo.

## Compilar e testar
O GitHub Actions compila, publica o `.jar` em Artifacts e depois roda os testes dentro de um servidor do Minecraft.
Com Java 21 e Gradle 8.14 no PC: `gradle build` e `gradle runGameTestServer`.

## Organização
`config`, `registry`, `data` (o que é salvo), `economy`, `storage`, `itemmarket`, `pokemonmarket`, `transactions`, `network`,
`client` (telas), `shops` (comerciante e vitrines), `admin` e `teste`. O pacote `auction` chega na 1.3.
