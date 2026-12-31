# PokéMarket 1.0.1 (Guilda medieval)

Mercado físico de itens com moeda própria para Minecraft 1.21.1, NeoForge 21.1.235 ou mais novo.
Precisa estar no servidor e em cada jogador. Esta versão não depende do Cobblemon.

| Elemento | O que faz |
|---|---|
| Balcão de Vendas | Compra, venda, estoque, anúncios, carteira e livro-caixa |
| Comerciante | Atendente do balcão. Clicar nele abre a mesma tela |
| Vitrine | Mostra os 3 anúncios mais novos de quem a colocou. Clicar abre só a loja dessa pessoa |
| Quadro de Leilões | Mostra os 4 anúncios mais novos do mercado. Leilões entram na 1.3 |
| Caixa de Entregas | Clique para retirar o que não coube no inventário |
| Placa da Guilda | Decoração. Clique para trocar o emblema |

## Comerciante
Use o Contrato de Comerciante em um balcão, com 2 blocos livres atrás dele. Agachado, o dono clica no comerciante
para dispensar e receber o contrato de volta. Se o balcão for quebrado, ele deixa o contrato no chão.

## Como vender
1. No balcão, aba Vender, clique em Abrir estoque e guarde os itens.
2. Abra o balcão de novo, escolha o item, a quantidade e o preço por unidade, e clique em Anunciar.

## Vindo da 1.0.0
Os blocos Estoque e Livro-caixa viraram parte do balcão: em mundos antigos, eles aparecem como balcões.
Saldos, estoques, anúncios e histórico continuam. Vitrines e quadros antigos precisam ser colocados de novo.

## Administração (operador)
    /pokemarket saldo <jogador>
    /pokemarket adicionar <jogador> <valor>
    /pokemarket remover <jogador> <valor>

Configuração em `serverconfig/pokemarket-server.toml`, na pasta do mundo: saldo inicial (500), taxa de venda (5%),
máximo de anúncios (20), tamanho do histórico (100) e preço máximo.
Os dados ficam em `data/pokemarket.dat`, na pasta do mundo.

## Compilar e testar
O GitHub Actions compila, publica o `.jar` em Artifacts e depois roda os testes dentro de um servidor do Minecraft.
Com Java 21 e Gradle 8.14 no PC: `gradle build` e `gradle runGameTestServer`.

## Organização
`config`, `registry`, `data` (o que é salvo), `economy`, `storage`, `itemmarket`, `transactions`, `network`,
`client` (telas), `shops` (comerciante e vitrines), `admin` e `teste`. Os pacotes `pokemonmarket` e `auction` chegam com suas versões.
