# Changelog

[English](#english) · [Português](#português)

---

## English

### Unreleased: `visual-identity` branch (on top of 0.4.0)

The branch gives the mod its own look, "Arcanotech" (violet arcane magic + gold + cyan, on dark stone), and
reworks how you play a few parts of it: paths are now automatic, units have a sheet like a horse's, and
there's an in-game guide book.

#### New

- **Path Lens** (replaces the Route Chalk). You no longer draw paths: monsters find their own way from each
  Spawn Portal to the Heart and walk around your walls. The path updates every 2 seconds, so a new wall bends
  it right away.
  - Hold the Lens to see each path on the ground: a violet trail with cyan sparks moving the way the monsters
    walk.
  - If the Heart is fully walled in, the trail stops at the wall and turns red up to the Heart: that's where
    they will break through.
  - Use the Lens (or click a Portal) to read how long each path is.
- **A real portal.** The Spawn Portal is now a small stone with a big swirling rift standing above it,
  turned toward the Heart: animated, glowing in the dark, with sparks and a low hum. A Portal that isn't
  open yet is the same size but dark and still; it lights up when its round comes.
- **Field Guide book.** A two-page book with a cover, clickable contents and 9 chapters (the Heart, the Portal,
  the path, the Barracks, training, posts, the unit sheet, armor, the rounds). Every chapter opens with an
  explanatory picture, some of them animated. Every player gets one on first join; `/td guide` gives another.
- **Unit sheet.** Right-click a unit with an empty hand to open its sheet: portrait, health, ammo, XP, stats
  (hover an icon for its name), its gear slots and your inventory, like a horse's screen.
  - Rename the unit right there (or with a name tag).
  - Armor slots: helmet, chestplate, leggings, boots. The unit wears what you give it and hands back what it
    wore before.
  - Hand slots: put a bow, sword, shield or brewing stand in a Recruit's hands near a Barracks Board to train
    it.
- **Units hold their weapons** like skeletons and zombies: bows raised when aiming, crossbows held up, swords
  forward, shields in the off hand. Unarmed villagers keep their crossed arms.
- **Round panel.** A small strip centered at the top of the screen. Line 1: the Heart's health. Line 2: the
  round, its phase, and the time left (Preparation) or the monsters left (Combat).

#### Changed

- New textures for the Heart, Spawn Portal, Barracks Board, Turret, Command Sceptre, Path Lens and the guide
  book, plus the panel's frame, seal and bars. All drawn from scratch by
  `docs/visual-identity/tools/build_mod_textures.py`, so no Mojang pixels are in the repository.
- The old boss bar for the Heart's health is gone; the round panel shows it.
- The Recruit hint now says to put the gear in its hands near a Barracks Board.
- Player docs (`docs/`) and the README are updated for all of the above, in English.

#### Removed

- Route Chalk and drawn lanes. Old saves still load; drawn waypoints are ignored, and Chalk items disappear.

#### For developers

- `docs/visual-identity/`: the visual identity proposal (palette, type, pieces), bilingual EN/PT.
- Game tests: the lane tests became `mobWalksRouteAroundWall` and `routeFollowsWalls`. All 49 tests pass.
- DevBridge (test source set, dev client only): drives the running client from a file so screens, models and
  effects can be screenshotted without a person at the keyboard.

---

## Português

### Não lançado: branch `visual-identity` (sobre a 0.4.0)

A branch dá ao mod um visual próprio, "Arcanotecnia" (magia arcana violeta + dourado + ciano, sobre pedra
escura), e muda como algumas partes funcionam: os caminhos agora são automáticos, as unidades têm uma ficha
igual à do cavalo, e tem um livro-guia dentro do jogo.

#### Novo

- **Lupa do Caminho** (substitui o Giz de Rota). Você não desenha mais caminhos: os monstros acham sozinhos o
  caminho de cada Portal de Invasão até o Coração e contornam suas paredes. O caminho é recalculado a cada 2
  segundos, então uma parede nova já desvia o caminho.
  - Segurando a Lupa você vê cada caminho no chão: uma trilha violeta com faíscas ciano andando no sentido
    dos monstros.
  - Se o Coração estiver todo cercado, a trilha para na parede e fica vermelha até o Coração: é ali que eles
    vão quebrar.
  - Use a Lupa (ou clique num Portal) para ver o tamanho de cada caminho.
- **Um portal de verdade.** O Portal de Invasão agora é uma pedrinha com um rasgo grande girando em cima,
  virado para o Coração: animado, brilhando no escuro, com faíscas e um zumbido baixo. Um Portal que ainda
  não abriu tem o mesmo tamanho, mas fica escuro e parado; ele acende quando chega a rodada dele.
- **Livro: Guia de Campo.** Um livro de duas páginas com capa, sumário clicável e 9 capítulos (o Coração, o
  Portal, o caminho, o Quartel, treino, postos, a ficha da unidade, armadura, as rodadas). Cada capítulo abre
  com uma imagem explicativa, algumas animadas. Todo jogador ganha um ao entrar pela primeira vez; `/td guide`
  dá outro.
- **Ficha da unidade.** Clique com a mão vazia numa unidade para abrir a ficha: retrato, vida, munição, XP,
  atributos (passe o mouse no ícone para ver o nome), os espaços de equipamento e o seu inventário, igual à
  tela do cavalo.
  - Renomeie a unidade ali mesmo (ou com uma etiqueta).
  - Espaços de armadura: capacete, peitoral, calças, botas. A unidade veste o que você der e devolve o que
    usava antes.
  - Espaços das mãos: ponha arco, espada, escudo ou suporte de poções nas mãos de um Recruta perto do Quartel
    para treiná-lo.
- **Unidades seguram as armas** como esqueletos e zumbis: arco levantado ao mirar, besta erguida, espada para
  frente, escudo na mão secundária. Aldeões desarmados continuam de braços cruzados.
- **Painel da rodada.** Uma faixa pequena centralizada no topo da tela. Linha 1: a vida do Coração. Linha 2:
  a rodada, a fase e o tempo restante (Preparação) ou os monstros restantes (Combate).

#### Mudou

- Texturas novas para o Coração, Portal de Invasão, Quadro do Quartel, Torreta, Cetro de Comando, Lupa do
  Caminho e o livro, além da moldura, selo e barras do painel. Todas desenhadas do zero pelo
  `docs/visual-identity/tools/build_mod_textures.py`, sem nenhum pixel da Mojang no repositório.
- A barra de chefe antiga com a vida do Coração saiu; o painel da rodada mostra a vida.
- A dica do Recruta agora diz para pôr o equipamento nas mãos dele perto do Quartel.
- Os docs do jogador (`docs/`) e o README foram atualizados com tudo isso, em inglês.

#### Removido

- Giz de Rota e caminhos desenhados. Mundos antigos continuam abrindo; os pontos desenhados são ignorados e o
  Giz some dos inventários.

#### Para desenvolvedores

- `docs/visual-identity/`: a proposta de identidade visual (paleta, tipografia, peças), em EN/PT.
- Testes de jogo: os testes de rota viraram `mobWalksRouteAroundWall` e `routeFollowsWalls`. Os 49 testes
  passam.
- DevBridge (no código de teste, só no cliente de desenvolvimento): controla o cliente aberto por um arquivo,
  para tirar prints de telas, modelos e efeitos sem ninguém no teclado.
