# Visual identity / Identidade visual

**Status: proposal.** Nothing here is used by the mod yet. / **Status: proposta.** Nada aqui é usado pelo mod ainda.

[English](#english) · [Português](#português)

The full board, with every texture, icon and the interface mock-ups, is a design canvas with a PT | EN switch in the
top right corner. / O quadro completo, com todas as texturas, ícones e a interface, é um canvas com um seletor PT | EN
no canto superior direito: https://claude.ai/artifact/JVU7SFuvMBhR8xzU8NfuNV

---

## English

### The idea: "Arcanotech"

Steel engineering that channels magic to protect the village: the chassis comes from Mekanism, the core from
Ars Nouveau, and the Heart is what everything protects.

1. **Steel chassis.** Dark steel panels, a light top edge and a dark bottom edge, gold rivets, cyan energy lines.
2. **Arcane core.** The centre of every block is a violet crystal or vortex with gold runes. Steel holds the magic.
3. **The Heart.** Rose is kept for the Heart of the Village and for life: health, damage, warnings.

Rule for icons and items: **start from Minecraft's own sprite and add one small brand detail on top.** No icon is
drawn from scratch when a vanilla one exists.

### Palette

| Group | Colours | Used for |
| --- | --- | --- |
| Steel | `#12141C` `#1E2230` `#3A4152` `#5A6378` `#8A93A6` `#C8CFDC` | Frames, panels, interface background |
| Arcane | `#2A1650` `#4B2391` `#7B3FE4` `#A57BFF` `#E4D4FF` | Crystals, vortices, mana; the main brand colour |
| Energy | `#2BB5A8` `#3FE0D0` | Energy lines, charge, routes, anything powered |
| Rune (gold) | `#6B4A1A` `#B8862B` `#E3B341` `#FFE08A` | Rivets, runes, coins, rewards, levels |
| Heart | `#5A1026` `#8E1E3A` `#E2445C` `#FF8FA3` | Only the Heart, life and danger |

Board background: `#0E0C1A`.

### Type

- **Cinzel**: headings, logo, guide book cover, Modrinth and CurseForge banners.
- **Chakra Petch**: numbers and labels outside the game.
- **Inter**: body text in docs and pages. In game, text keeps the Minecraft font.

### Textures and items

| In the mod today | Proposal | Source |
| --- | --- | --- |
| Heart of the Village | Gold rune ring around a crystal heart | Original: [`textures/heart_core.png`](textures/heart_core.png) |
| Barracks Board | The village crest on oak planks | Original: [`textures/barracks_board.png`](textures/barracks_board.png) |
| Turret (Create) | Octagonal casing with an arcane eye | Original: [`textures/turret.png`](textures/turret.png) |
| Spawn Portal | A jagged crying-obsidian arch with a swirling void | Generated from vanilla |
| Commander's Baton | **Command Sceptre**: the stick in gold with an amethyst orb holding a small heart | Generated from vanilla |
| Path Marker | **Route Chalk**: chalk made from calcite with a cyan tip | Generated from vanilla |

![The three original textures](textures/preview.png)

The interface proposal (HUD and unit screen) uses vanilla hearts, arrows and the XP bar with a violet outline and
fletching, a 9-slice frame of polished blackstone bricks with gold and violet trim and amethyst corner gems, and
vanilla slots tinted violet.

### Generated pieces and Mojang's art

Pieces built on vanilla sprites are **not stored here**, because that would copy Mojang's textures into the
repository. The scripts in [`tools/`](tools) read the vanilla textures straight from your own Minecraft jar and write
the result to a folder you choose (pure Python 3, no packages needed):

```bash
JAR=~/.gradle/caches/neoformruntime/artifacts/minecraft_1.21.1_client.jar
python3 docs/visual-identity/tools/build_pieces.py "$JAR" build/visual-identity
python3 docs/visual-identity/tools/build_sprites.py "$JAR" build/visual-identity
```

- `build_pieces.py`: sceptre, chalk, portal, emblem, slot and the UI frame (`frame.png`, 36×36, 9-slice at 12 px).
- `build_sprites.py`: hearts, arrows, bow, sword, feather, chestplate, boots, zombie face, ingot, shard, XP bar.

When this goes into the mod, prefer to **reference** vanilla sprites (for example `minecraft:hud/heart/full`) and draw
only our details on top, rather than shipping recoloured copies.

---

## Português

### A ideia: "Arcanotecnia"

Engenharia de aço que canaliza magia para proteger a vila: o chassi vem do Mekanism, o núcleo vem do Ars Nouveau, e
o Coração é o que tudo protege.

1. **Chassi de aço.** Painéis de aço escuro, borda clara no topo e escura embaixo, rebites dourados, linhas de energia ciano.
2. **Núcleo arcano.** O miolo de cada bloco é um cristal ou vórtice violeta com runas douradas. O aço segura a magia.
3. **O Coração.** O rosa é reservado ao Coração da Vila e à vida: vida, dano, alertas.

Regra para ícones e itens: **partir do sprite original do Minecraft e colocar só um detalhe da marca por cima.**
Nenhum ícone é desenhado do zero quando já existe um no jogo.

### Paleta

| Grupo | Cores | Uso |
| --- | --- | --- |
| Aço | `#12141C` `#1E2230` `#3A4152` `#5A6378` `#8A93A6` `#C8CFDC` | Molduras, painéis, fundo da interface |
| Arcano | `#2A1650` `#4B2391` `#7B3FE4` `#A57BFF` `#E4D4FF` | Cristais, vórtices, mana; a cor principal da marca |
| Energia | `#2BB5A8` `#3FE0D0` | Linhas de energia, carga, rotas, o que está ligado |
| Runa (ouro) | `#6B4A1A` `#B8862B` `#E3B341` `#FFE08A` | Rebites, runas, moedas, recompensas, níveis |
| Coração | `#5A1026` `#8E1E3A` `#E2445C` `#FF8FA3` | Só o Coração, vida e perigo |

Fundo do quadro: `#0E0C1A`.

### Tipografia

- **Cinzel**: títulos, logo, capa do livro-guia, banners do Modrinth e do CurseForge.
- **Chakra Petch**: números e rótulos fora do jogo.
- **Inter**: texto de docs e páginas. Dentro do jogo o texto segue a fonte do Minecraft.

### Texturas e itens

| No mod hoje | Proposta | Origem |
| --- | --- | --- |
| Coração da Vila | Círculo de runas de ouro em volta de um coração de cristal | Original: [`textures/heart_core.png`](textures/heart_core.png) |
| Quadro do Quartel | O brasão da vila em tábuas de carvalho | Original: [`textures/barracks_board.png`](textures/barracks_board.png) |
| Torreta (Create) | Carcaça octogonal com um olho arcano | Original: [`textures/turret.png`](textures/turret.png) |
| Portal de Invasão | Arco irregular de obsidiana chorona com um vazio em espiral | Gerado do vanilla |
| Bastão de Comando | **Cetro de Comando**: o graveto em ouro com um orbe de ametista guardando um coração pequeno | Gerado do vanilla |
| Marcador de Rota | **Giz de Rota**: giz de calcário com a ponta em ciano | Gerado do vanilla |

A proposta de interface (HUD e tela da unidade) usa os corações, as flechas e a barra de XP do jogo com contorno e
penas violeta, uma moldura 9-slice de tijolos de pedra-negra polida com filetes de ouro e violeta e ametistas nos
cantos, e os slots do jogo tingidos de violeta.

### Peças geradas e a arte da Mojang

As peças feitas sobre sprites do jogo **não ficam salvas aqui**, porque isso copiaria texturas da Mojang para o
repositório. Os scripts em [`tools/`](tools) leem as texturas direto do seu jar do Minecraft e gravam o resultado
numa pasta à sua escolha (Python 3 puro, sem pacotes). Os comandos estão na seção em inglês acima.

Quando isso entrar no mod, o melhor é **referenciar** os sprites do jogo (por exemplo `minecraft:hud/heart/full`) e
desenhar só os nossos detalhes por cima, em vez de distribuir cópias recoloridas.
