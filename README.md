# Física do Vidro (Forge 1.20.1)

Só vidro e painéis de vidro são afetados.

## Regras
- Vidro precisa estar ligado a um apoio. Bloco apoiado embaixo não gasta vão (painel empilhado gasta 1); cada bloco de lado gasta 1; pendurado gasta 2.
- Vidro preso nas duas pontas (entre paredes, ou chão e teto) aguenta qualquer tamanho.
- Vão máximo sem isso: painel 3, bloco 4, vidro escurecido 6.
- Peso máximo (em vidros empilhados): painel 8, bloco 16, escurecido 32. Pilar solto em cima pesa 3 por bloco.
- Sem apoio: racha, cai e estilhaça, machucando quem estiver embaixo.
- Impacto se espalha pelo vidro conectado conforme a força: mão, ferramenta, corrida, flecha, queda.
  A moldura segura as rachaduras. Agachado ou com Toque Suave quebra só um bloco.
- Queda de 4+ blocos, projéteis rápidos e explosões quebram.
- Ficar em cima de vidro no limite do vão racha até quebrar (agachado não).
- Construções que já existem só são calculadas quando algo muda encostado nelas.

## Como gerar o .jar
**Pelo GitHub (sem instalar nada):** crie um repositório, envie todo o conteúdo desta pasta (inclusive `.github`),
abra a aba Actions, espere "Compilar mod" terminar e baixe `fisicavidro-jar`.

**No PC (com Java 17):** `gradlew build` (Windows) ou `./gradlew build`. O jar sai em `build/libs/`.

Coloque o jar na pasta `mods`. Ajustes em `config/fisicavidro-common.toml`.
Blocos de outros mods podem ser incluídos pelas tags em `data/fisicavidro/tags/blocks/`.
