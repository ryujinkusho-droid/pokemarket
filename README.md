# PokéMarket 1.0.0 (Fundação)

Mercado físico de itens com moeda própria para Minecraft 1.21.1, NeoForge 21.1.235 ou mais novo.
Precisa estar no servidor e em cada jogador. Esta versão não depende do Cobblemon.

## O que já funciona no código
| Bloco | O que faz |
|---|---|
| Balcão de Atendimento | Abre o mercado: comprar, vender, anúncios, carteira e livro-caixa |
| Estoque | Guarda o que você quer vender (54 espaços por jogador) |
| Caixa de Entregas | Clique para retirar o que não coube no inventário |
| Livro-caixa | Abre o balcão direto no histórico |
| Vitrine de Pokémon | Só o bloco. Entra em uso na 1.1 |
| Quadro de Leilões | Só o bloco. Entra em uso na 1.3 |

O estoque pertence ao jogador, não ao bloco: qualquer bloco Estoque abre o seu, quebrar o bloco não perde nada
e a venda continua com o dono offline.

## Como vender
1. Coloque os itens no bloco Estoque.
2. No Balcão, aba Vender: escolha o item, a quantidade e o preço por unidade, e clique em Anunciar.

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
`client` (telas), `admin` e `teste`. Os pacotes `pokemonmarket`, `shops` e `auction` chegam com suas versões.
