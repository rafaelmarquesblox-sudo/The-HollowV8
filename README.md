# The-HollowV8
Versão Base do Plugin de terror The Hollow feita Por GalloSigma
Plugin de terror psicológico para Minecraft 1.21.1 (Paper/Purpur) movido por uma IA interna de aprendizado por reforço (Q-Learning) que mapeia a base, baús, fornalhas e o perfil psicológico de cada jogador para deixar 14 vestígios sutis sem jumpscares.

# TheHollow v8.0 — Observação Silenciosa & IA Comportamental

**TheHollow** é um plugin de terror psicológico clássico para servidores **Minecraft 1.21.1 (Paper / Purpur)** focado em paranoia gradual, atmosfera e investigação — sem jumpscares baratos, sem raios falsos e sem destruir construções.

## Inteligência Artificial Interna (HollowBrain)
* **Aprendizado por Reforço (Q-Learning):** Monitora a reação real de cada jogador nos 15 segundos após cada ocorrência (olhar para trás, investigar o local, correr para a base ou comentar no chat) e ajusta individualmente quais vestígios funcionam melhor.
* **Perfil Psicológico Automático:** Classifica cada jogador como *Curioso*, *Cauteloso*, *Desconfiado* ou *Impassível*.
* **Mapa Mental Persistente:** Memoriza automaticamente a localização da base, baú principal, fornalha, camada média de mineração (`Y`) e rotas frequentes em arquivos individuais (`.yml`).

## Os 14 Vestígios no Mundo
* `footsteps` — Passos baixos atrás do jogador no som real do bloco; cessam se você olhar para trás.
* `torches` — Remove 1 ou 2 tochas fora do seu campo de visão.
* `door` — Abre ou fecha uma porta da base quando você está de costas.
* `mimic_mine` — Eco abafado de picareta batendo na pedra atrás da parede da caverna.
* `tunnel` — Escava uma galeria 2×2 em L com uma tocha de redstone no cruzamento.
* `animals` — Animais próximos param juntos e encaram o mesmo ponto da floresta.
* `trees` — Remove folhas de árvores a distância, deixando apenas os troncos.
* `sign_trace` — Deixa uma placa envelhecida fora de visão com anotações curtas e ambíguas.
* `crop_trample` — Deixa pegadas na plantação ou marca um bloco de trilha rumo à mata.
* `pyramid` — Constrói uma pequena pirâmide 3×3 de areia fora do campo de visão.
* `chest_swap` — Troca dois itens de lugar dentro do seu baú enquanto você está longe.
* `furnace_ash` — Acende brevemente uma fornalha da base usando 1 graveto.
* `window_peek` — Posiciona uma silhueta do lado de fora da janela da base à noite.
* `watcher` — Observador distante na neblina que some no instante em que você olha na direção dele.

## Comandos Administrativos (`/hollow` ou `/th`)
* `/hollow ai [jogador]` — Exibe o perfil psicológico, eficácia da IA e estratégias aprendidas.
* `/hollow map [jogador]` — Mostra a base, baú, fornalha e rotas memorizadas pela IA.
* `/hollow force <jogador> [1-10]` — Faz a IA escolher e executar um vestígio imediatamente.
* `/hollow event <jogador> <tipo>` — Dispara manualmente qualquer um dos 14 vestígios.
* `/hollow fakejoin <entrou|saiu|ciclo> [jogador|all]` — Envia a mensagem bugada de entrada/saída no chat.
* `/hollow book <1-6|all> [jogador]` — Entrega os 6 cadernos de anotações encontrados no mundo.
* `/hollow level <jogador> <0-10>` | `/hollow addtime <jogador> <min>` | `/hollow status [jogador]`
