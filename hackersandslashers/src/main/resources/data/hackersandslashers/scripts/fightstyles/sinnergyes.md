# Sistema de Sinergias (Weapon Synergies)

> **Status:** Especificação Consolidada + Plano de Implementação Pronto para Revisão

---

## 1. Visão Geral e Objetivo

O **Sistema de Sinergias** substitui definitivamente o sistema antigo de `withOffhand` (combinação livre entre `mainhand` e `offhand`) por **pares curados de armas** declarados em HnScript — seguindo a filosofia de jogos como *Hytale*, *Minecraft Dungeons* e armas pareadas de *Elden Ring*.

### Objetivos Principais
- **Reduzir explosão combinatória ($N \times N$):** Evitar a necessidade de criar animações, combos e regras de granulação para todas as misturas possíveis de armas.
- **Preservar a Offhand Vanilla:** O slot de offhand volta a cumprir seu papel natural no Minecraft (escudos, tochas, comida, blocos, arcos/bestas, totens), enquanto o *dual wield* passa a ocupar **um único slot** no inventário.
- **Limpeza Arquitetural Definitiva:** Remover `withOffhand` de todo o projeto (Java, HnScript, scripts `.hns`, wiki e extensão VSCode), eliminar prefixos duplicados (`dual*`) e manter os `fightstyle`s atômicos e reutilizáveis.
- **Zero Regressão em Combate e Multiplayer:** Manter o sistema de combos, hitboxes, trails e sincronização em servidor dedicado totalmente intactos e desacoplados.

---

## 2. Sintaxe e Estrutura no HnScript

As sinergias são declaradas diretamente dentro do `combat_item`, apontando para um `fightstyle` próprio (atômico) e permitindo **sobrescrever qualquer propriedade** do `combat_item` enquanto o par estiver ativo (`attributes`, `abilities`, `handling`, `hitboxData`, `visualTransform`, etc.).

```hns
combat_item {
    setup {
        fightstyle = dagger
        weaponCategory = "MELEE"
        weaponStyle = "DAGGER"
        handedness = "ONE_HANDED"
        itemCategory = "WEAPON"
    }

    synergies {
        dagger {
            fightstyle = dual_daggers

            // Opcional: qualquer override de propriedade do combat_item
            // Ex.: atributos, abilities (sem prefixos dual*), handling, hitboxData
            attributes {
                "hackersandslashers:armor_penetration" = 2.0
            }
        }
    }
}
```

### Elegibilidade de Categorias (Opt-in Explícito)
- **Não** existe flag genérica para liberar todas as armas `ONE_HANDED` (evitando liberar `mace` ou `trident` indevidamente).
- Uma arma só pode ser pareada se participar de **pelo menos uma sinergia declarada** (seja no próprio bloco `synergies` ou como alvo recíproco de outro `combat_item`).
- Apenas `combat_item`s melee elegíveis via sinergia podem ser unidos; arcos, bestas, tridentes e itens sem sinergia declarada ficam automaticamente de fora.

### Extensibilidade Nativa *(Exemplo Futuro)*
- Uma combinação como **Rapieira + Adaga (Parrying Dagger)** nasce nativamente sem código extra: basta declarar `synergies { dagger { fightstyle = rapier_and_dagger, abilities = [ ..., parry { ... } ] } }` em `rapier.hns`, onde `stances.onDefense` e a ability `parry` utilizam a animação de aparar com a mão esquerda.

---

## 3. Bidirecionalidade, Prioridade de Mão e Troca de Postura (`F`)

A sinergia entre dois `combat_item`s **A** e **B** é **bidirecional** para permitir o pareamento, mas a resolução de propriedades segue regras determinísticas baseadas na **mão direita (arma principal)**:

1. **Prioridade da Mão Direita:** O sistema sempre busca primeiro `rightWeapon.synergies[leftWeapon]`.
2. **Fallback Recíproco (Bidirecionalidade):** Caso a arma da mão direita **não** declare uma sinergia para a arma da mão esquerda, o sistema herda automaticamente `leftWeapon.synergies[rightWeapon]`.
3. **Troca Dinâmica de Sinergia (Swap com `F`):**
   - Ao inverter as mãos com `F`, a antiga arma esquerda passa a ser a mão direita (principal).
   - Se a nova arma direita possuir seu próprio bloco de sinergia distinto para a parceira, as propriedades/moveset/atributos trocam dinamicamente para a sinergia dela (*stance switching* em combate).
   - Se a nova arma direita **não** tiver propriedades próprias definidas para aquela parceira, nada muda e o par continua usando as propriedades da sinergia da arma parceira.
4. **Validação e Tooling:**
   - Ter sinergia definida em ambos os lados **não é erro** (é o comportamento esperado para pares assimétricos com duas posturas).
   - Warnings/erros de validação ocorrem apenas para referências inexistentes (`combat_item` ou `fightstyle` inválido) ou blocos malformados.
   - O plugin do VSCode (`hnscript-vscode`) exibirá a relação bidirecional ao lado do objeto no arquivo `.hns` (e a wiki em `The Atlas` será atualizada removendo `withOffhand`).

---

## 4. Modelo de Dados (NeoForge 1.21.1)

Para evitar limitações e bugs críticos do stack vanilla (`count = 2` exige itens 100% idênticos e quebra durabilidade/encantamentos/bancadas), o pareamento **não** usa `ItemStack.count = 2`.

- **Stack único (`count = 1`):** O item no inventário continua com `maxStackSize = 1`, garantindo 100% de compatibilidade com vanilla, servidores dedicados e outros mods.
- **Armazenamento Imutável via `DataComponent`:** A arma da mão esquerda é armazenada integralmente dentro de um `DataComponentType<PairedWeaponData>` anexado ao `ItemStack` principal (mão direita), persistente (`Codec`) e sincronizado em rede (`StreamCodec`). Toda alteração na secundária (durabilidade, XP de bonding, etc.) grava uma nova instância imutável no componente para garantir sincronização correta em servidor dedicado.
- **Independência Total dos Itens:** Internamente, os dois `ItemStack`s permanecem distintos e íntegros — preservando individualmente:
  - Tipo e material da arma (ex.: Adaga de Diamante + Adaga de Ferro, ou armas de mods diferentes);
  - Durabilidade individual;
  - Encantamentos independentes;
  - Componentes do mod (`ATTACHED_RUNE`, `WEAPON_BONDING`, `SOUL_WEAPON_DATA`, `WEAPON_STATS`, nome customizado, etc.).

---

## 5. Apresentação Visual, HUD e Tooltips

### Ícone no Inventário e Hotbar
- **Visual de item duplo:** Em vez de exibir um número de quantidade (`2`), o slot renderiza **dinamicamente os modelos das duas armas** lado a lado com leve deslocamento diagonal (arma da mão esquerda ligeiramente atrás/acima-esquerda e arma da mão direita à frente/abaixo-direita), funcionando automaticamente para qualquer arma de qualquer mod.
- **Barras de Durabilidade:** Quando houver desgaste, o slot exibe **duas barrinhas de durabilidade empilhadas** (uma para cada mão).

### Renderização no Mundo (1ª e 3ª Pessoa + Multiplayer)
- Quando o par está na **mainhand**, a arma principal é renderizada na mão direita e a arma secundária (lida do `PairedWeaponData` sincronizado) é renderizada na **mão esquerda**, em 1ª e 3ª pessoa, inclusive para jogadores remotos em multiplayer.
- Qualquer item presente no slot da offhand vanilla é **ocultado visualmente** enquanto o par estiver selecionado na mainhand.
- Quando o par está guardado no **slot da offhand**, ele aparece normalmente na mão esquerda apenas de forma aparente/estética, sem uso em combate.

### Tooltip
- Exibe claramente os encantamentos, durabilidade e informações das duas armas pareadas (sem misturar como se fossem níveis somados).
- Indica as sinergias compatíveis para orientar o jogador.

---

## 6. Interações de Inventário, Hotbar e Bancadas

| Ação / Contexto | Comportamento Definido |
| :--- | :--- |
| **Parear no inventário** | Arrastar uma arma compatível e clicar sobre a outra no inventário une as duas em um par (via `DataComponent`), com feedback sonoro. |
| **Clique Direito em slot vazio** *(com par no cursor)* | Coloca **primeiro a arma da mão esquerda** no slot vazio, mantendo a arma principal (direita) no cursor. Um segundo clique coloca a principal. |
| **Clique Esquerdo em bancadas** *(Mesa de Encantamento, Bigorna, Rebolo, Forja)* | Coloca a **arma principal (direita)** no slot da bancada e mantém a **arma secundária (esquerda) no cursor** — impedindo encantamento duplo, perda de item ou duplicação. |
| **Shift-Click em bancadas** | Se o jogador tentar mover um par direto para uma bancada via Shift-Click, entra apenas a arma principal no slot (ou devolve a secundária ao inventário), nunca permitindo o par unido no slot de processamento. |
| **Tecla `Q` (Drop simples)** *(segurando o par)* | Dropa **apenas a arma da mão esquerda** primeiro (desfazendo o par). Pressionar `Q` novamente dropa a arma da mão direita. |
| **Tecla `Ctrl + Q` (Drop completo)** | Dropa o **par inteiro intacto** como um único item no chão (ao coletar de volta, continua pareado). |
| **Tecla `F` (Swap Hands)** *(segurando o par)* | **Inverte as mãos** dentro do próprio par (mão direita ↔ mão esquerda), reavaliando imediatamente a sinergia ativa conforme a nova mão direita. |
| **Arrastar manualmente para o slot da Offhand** | **Permitido:** o par fica guardado e aparente na offhand, porém **inativo para combate**. |

---

## 7. Regras de Combate, Dano, Encantamentos, Defesa e Offhand

### Supressão da Offhand Vanilla
- Enquanto o jogador segura uma arma pareada na **mainhand**, o item no slot da offhand vanilla é **completamente suprimido** (não renderiza e não executa interações/ataques/bloqueios), seguindo exatamente a mesma regra já aplicada a armas `TWO_HANDED`.
- Quando o jogador segura uma arma **`ONE_HANDED` solta** (sem par), itens da offhand (Escudo, Arco, Besta, Comida, Tocha, etc.) mantêm seu comportamento atual intacto.

### Defesa (`DefenseManager`) e `CombatHud`
- **Com Par de Sinergia na mainhand:** Como a offhand vanilla está suprimida, o `DefenseManager` trata a offhand como vazia → o `defense` (parry da sinergia) funciona normalmente e **aparece** no `CombatHud`.
- **Com arma `ONE_HANDED` solta + item utilizável na offhand:**
  - Se `ModKeybinds.DEFENSE` compartilha a mesma tecla do `Use` (RMB): prioridade para o item da offhand e o ícone de `defense` é **ocultado** no `CombatHud`.
  - Se o jogador rebindou `ModKeybinds.DEFENSE` para **outra tecla**: não há conflito com RMB → `defense` permanece funcional (exceto se já houver escudo ativo) e o ícone continua **visível** no `CombatHud`.

### Dano, Hitboxes e Encantamentos
- **Encantamentos NÃO são somados:** Cada arma aplica exclusivamente os **próprios encantamentos** no contato quando ela atinge o alvo.
- **Hits e Dano Individuais:** Cada arma possui hit individual, hitbox/trail (`BladeTracker`) e cálculo de dano próprio conforme o `usedHand` (`RIGHT` / `LEFT`).
- **Golpes Simultâneos (`BOTH`):** Cada hitbox aplica o dano e os efeitos da respectiva arma; se ambas atingirem o alvo, o dano soma naturalmente (preservando o comportamento atual).

### Durabilidade em Combate
- Cada golpe consome durabilidade da arma que executou o ataque (`usedHand`).
- Caso a **arma secundária quebre** durante o combate, ela quebra normalmente e o componente `PairedWeaponData` é removido automaticamente, retornando a arma principal ao seu moveset `ONE_HANDED`.

---

## 8. Relação com `WEAPON_TOOL`, `TOOL`, `UNARMED` e Escudo (`shield`)

- **`TOOL` (`pickaxe`, `shovel`, `hoe`):** Não declaram `synergies` (não pareáveis). Na offhand vanilla, são apenas suprimidas quando o jogador segura um par na mainhand.
- **`WEAPON_TOOL` (`axe`):** Compatível com futuras sinergias (ex.: *Dual Axes*). Como o `ItemStack` raiz do slot é a arma da mão direita, a mineração com LMB em blocos continua funcionando naturalmente.
- **`UNARMED` (`punches`):** Com a remoção de `withOffhand`, o combo alternado (Direita → Esquerda) fica direto no `moveset` principal de `fightstyles/punches.hns`; se a mão esquerda estiver ocupada com um item, o `ComboManager` força passos `UNARMED` para a mão direita automaticamente.
- **Escudo (`shield`):**
  - Continua sendo um **`combat_item`** (polimorfismo e DRY, sem duplicar loaders/caches/abilities).
  - Opera de forma independente na **offhand vanilla** via `canOffhandAttack = true`, mantendo seus combos, `parry` e `bash` com armas de uma mão (sendo suprimido apenas quando a mainhand segura um par ou arma `TWO_HANDED`).

---

## 9. Escopo da Fase 1 e Remoção de `withOffhand`

- **Remoção Completa de `withOffhand`:** Não será mantida compatibilidade legada. `withOffhand` e `FightStyleOverrideData` serão removidos do parser HnScript, do Java, de todos os `fightstyles/*.hns`, da documentação (`The Atlas`) e da extensão `hnscript-vscode`.
- **Escopo Inicial de Conteúdo (Fase 1):** Ativar sinergias inicialmente **apenas para Duplas Adagas (`dagger` + `dagger`)**, validando toda a infraestrutura genérica antes de expandir para outros pares no futuro.

---

## 10. Plano de Implementação

### Diretrizes Técnicas Obrigatórias
- **Arquitetura:** Estrito padrão **Manager** (lógica pura e estado), **Handler** (apenas interceptação de eventos NeoForge com `@SubscribeEvent` delegando para Managers) e **Helper** (utilitários genéricos e stateless). Sem duplicação de responsabilidades.
- **Qualidade de Código:** Java 21+, usar `switch` (inclusive pattern matching / switch expressions) em vez de cadeias aninhadas de `if/else`, **zero imports inline**, **sem comentários no topo de classes** e sem comentários excessivos (apenas comentários curtos em En-US quando estritamente necessários).
- **Separação Client / Server & Dedicated Server Safe:**
  - Nenhuma referência client-only (`Minecraft`, `GuiGraphics`, `LocalPlayer`, `ModKeybinds`, `ItemInHandRenderer`, etc.) fora de pacotes `client` / mixins client / classes isoladas com `Dist.CLIENT`.
  - Toda mutação de `ItemStack` e `PairedWeaponData` é **autoritativa no servidor** e usa cópias imutáveis regravadas via `ItemStack.set(...)` / `ItemStack.remove(...)` para disparar dirty-sync de `DataComponents` em servidores dedicados.

---

### Etapa 1 — DataComponent e Camada Core de Sinergias (`common`)

1. **`PairedWeaponData` (`common/data/PairedWeaponData.java`):**
   - `record PairedWeaponData(ItemStack secondary)` com `CODEC` (`ItemStack.STRICT_CODEC`) e `STREAM_CODEC` (`ItemStack.STREAM_CODEC`).
   - Implementar `equals`/`hashCode` usando `ItemStack.isSameItemSameComponents` + `ItemStack.hashItemAndComponents` (crítico para o `PatchedDataComponentMap` detectar mudanças e sincronizar corretamente em servidores dedicados!).
   - Método `secondaryCopy()` retornando `secondary.copy()` para impedir mutação acidental in-place.
2. **Registro em [ModDataComponents.java](file:///c:/Users/Daniel/Desktop/Reams%20of%20Mineterra/HnS%20Core/hackersandslashers/src/main/java/net/dndats/hackersandslashers/common/setup/ModDataComponents.java):**
   - Registrar `PAIRED_WEAPON` (`"paired_weapon"`) com `.persistent(PairedWeaponData.CODEC).networkSynchronized(PairedWeaponData.STREAM_CODEC)`.
3. **Modelo de Script de Sinergias (`scripting/script_classes/`):**
   - Criar `SynergyData` (ou subtipo que reutilize os mesmos campos/componentes sobrescrevíveis de `CombatItem`: `fightstyle`, `attributes`, `abilities`, `handling`, `hitboxData`, `visualTransform`, `tooltipData`, eventos/variáveis).
   - Adicionar `Map<String, SynergyData> synergies` em [CombatItem.java](file:///c:/Users/Daniel/Desktop/Reams%20of%20Mineterra/HnS%20Core/hackersandslashers/src/main/java/net/dndats/hackersandslashers/scripting/script_classes/CombatItem.java) (preservando no `mergeWith`).
4. **`SynergyHelper` (`utils/helper/SynergyHelper.java`) — Stateless & Common:**
   - `hasPairedWeapon(ItemStack stack)`
   - `getSecondaryWeapon(ItemStack mainHand)` (retorna `ItemStack.EMPTY` se ausente)
   - `getWeaponForHand(LivingEntity entity, boolean isLeftHand)` (retorna secundária pareada quando `isLeftHand` e mainhand tem par; senão `mainHand` ou `offHand` conforme a mão)
   - `canPair(ItemStack first, ItemStack second)` (valida `MELEE`, não-pareados previamente, e existência de sinergia direta ou recíproca)
   - `resolveSynergy(CombatItem rightStats, CombatItem leftStats)` (prioridade direita → fallback recíproco esquerda)
   - `applySynergyOverride(CombatItem base, SynergyData synergy)` (aplica override de `fightstyle`, `attributes`, `abilities`, `handling`, `hitboxData`, etc.)
   - `getCompatibleSynergyIds(CombatItem item)` (diretas + recíprocas, para tooltip)
5. **`SynergyManager` (`impl/manager/SynergyManager.java`) — Lógica Pura & Common:**
   - `pairWeapons(ItemStack primary, ItemStack secondary)` → retorna novo `ItemStack` pareado com `PAIRED_WEAPON`.
   - `unpair(ItemStack paired)` → retorna record `UnpairResult(ItemStack primary, ItemStack secondary)`.
   - `swapHands(ServerPlayer player)` → inverte `primary ↔ secondary` no slot selecionado (validando que não há ataque ativo/bloqueio).
   - `updateSecondaryWeapon(ItemStack mainHand, UnaryOperator<ItemStack> mutator)` → clona secundária, aplica mutação; se ficar vazia (quebrou), remove `PAIRED_WEAPON`, senão regrava `PairedWeaponData`.
   - `damageSecondaryWeapon(ServerLevel level, Player player, ItemStack mainHand, int amount)` → aplica `hurtAndBreak` na cópia, toca som de quebra e desfaz o par se quebrar.
   - `handleDrop(Player player, boolean dropAll)` → implementa a regra de `Q` (solta esquerda) vs `Ctrl + Q` (dropa par intacto).

---

### Etapa 2 — Remoção Total de `withOffhand` e Migração dos Scripts `.hns`

1. **Remoção no Java:**
   - Remover `FightStyleOverrideData.java`.
   - Remover `withOffhand` de [FightStyle.java](file:///c:/Users/Daniel/Desktop/Reams%20of%20Mineterra/HnS%20Core/hackersandslashers/src/main/java/net/dndats/hackersandslashers/scripting/script_classes/FightStyle.java), [CombatItem.java](file:///c:/Users/Daniel/Desktop/Reams%20of%20Mineterra/HnS%20Core/hackersandslashers/src/main/java/net/dndats/hackersandslashers/scripting/script_classes/CombatItem.java), [ItemHelper.java](file:///c:/Users/Daniel/Desktop/Reams%20of%20Mineterra/HnS%20Core/hackersandslashers/src/main/java/net/dndats/hackersandslashers/utils/helper/ItemHelper.java) e `MovesetData.copyWithSwappedHands()`.
   - Refatorar [FightStyleHelper.java](file:///c:/Users/Daniel/Desktop/Reams%20of%20Mineterra/HnS%20Core/hackersandslashers/src/main/java/net/dndats/hackersandslashers/utils/helper/FightStyleHelper.java) removendo `findOffhandPair`, `applyPairOverride`, `EMPTY_HAND_KEY` e substituindo `resolveEffectiveMainStats` / `isDualWielding` pela resolução via `SynergyHelper`.
   - Atualizar [DatapackValidatorHelper.java](file:///c:/Users/Daniel/Desktop/Reams%20of%20Mineterra/HnS%20Core/hackersandslashers/src/main/java/net/dndats/hackersandslashers/utils/helper/DatapackValidatorHelper.java) para validar `synergies` (chaves de `combat_item` existentes, `fightstyle` válido; sem warning para declarações bilaterais válidas).
2. **Scripts `.hns`:**
   - Criar `scripts/fightstyles/dual_daggers.hns` contendo o moveset/stances de duplas adagas.
   - Atualizar [scripts/combat_items/dagger.hns](file:///c:/Users/Daniel/Desktop/Reams%20of%20Mineterra/HnS%20Core/hackersandslashers/src/main/resources/data/hackersandslashers/scripts/combat_items/dagger.hns): adicionar bloco `synergies { dagger { fightstyle = dual_daggers, abilities = [ power_attack { ... } ] } }` (limpando a duplicação `dual*` na adaga onde aplicável).
   - Remover todos os blocos `withOffhand` de `fightstyles/`: `dagger.hns`, `axe.hns`, `sword.hns`, `katana.hns`, `knife.hns`, `chakram.hns`, `hoe.hns`, `pickaxe.hns`, `shovel.hns`, `punches.hns`.
   - Atualizar [scripts/fightstyles/punches.hns](file:///c:/Users/Daniel/Desktop/Reams%20of%20Mineterra/HnS%20Core/hackersandslashers/src/main/resources/data/hackersandslashers/scripts/fightstyles/punches.hns) colocando os 2 socos (Direita → Esquerda) diretamente em `moveset.onBasicAttack`.

---

### Etapa 3 — Inventário, Bancadas, Drop (`Q` / `Ctrl+Q`), Swap (`F`) e Atributos

1. **Rede (`common/network/`):**
   - Criar `C2S_PacketSwapPairedWeapons` e registrar no `NetworkHandler` (payload leve sem argumentos; servidor valida e chama `SynergyManager.swapHands(serverPlayer)`).
2. **Handler de Inventário (`handlers/SynergyInventoryHandler.java`):**
   - `@SubscribeEvent` em `ItemStackedOnOtherEvent` delegando para `SynergyManager`:
     - Usando `switch` no contexto de ação (`ClickAction.PRIMARY` / `ClickAction.SECONDARY` + estado do slot):
       - **Parear:** Arma compatível no cursor sobre arma compatível no slot → une e toca som metálico.
       - **Desparear com Clique Direito em slot vazio:** coloca a arma da mão esquerda no slot e mantém a principal no cursor.
       - **Bancadas com Clique Esquerdo:** detectar menu/slot restrito (`EnchantmentMenu`, `AnvilMenu`, `GrindstoneMenu`, `SmithingMenu`) → coloca a arma principal no slot e mantém a secundária no cursor.
   - Mixin fino em `AbstractContainerMenu` (para `quickMoveStack` / Shift-Click em bancadas): delega a `SynergyManager.handleQuickMoveInWorkstation(...)` para nunca mover um par unido para dentro de slots de processamento.
3. **Drop (`Q` vs `Ctrl + Q`):**
   - Mixin fino em `Player.drop(boolean dropAll)` (roda no servidor — funciona em singleplayer e dedicated server sem pacote extra!):
     - Delega para `SynergyManager.handleDrop(player, dropAll)`:
       - `dropAll == false` (`Q`): remove e dropa apenas a arma secundária, mantendo a principal na mão.
       - `dropAll == true` (`Ctrl + Q`): deixa o vanilla dropar o `ItemStack` pareado intacto.
4. **Swap (`F`):**
   - Em [ClientInputEventHandler.java](file:///c:/Users/Daniel/Desktop/Reams%20of%20Mineterra/HnS%20Core/hackersandslashers/src/main/java/net/dndats/hackersandslashers/client/events/ClientInputEventHandler.java): ao pressionar `keySwapOffhand` segurando item com `SynergyHelper.hasPairedWeapon(mainHand)` (e sem hitbox ativa), consome o clique e envia `C2S_PacketSwapPairedWeapons`.
5. **Atributos Dinâmicos de Sinergia (`handlers/SynergyAttributeHandler.java`):**
   - `@SubscribeEvent` em `ItemAttributeModifierEvent`: quando o `ItemStack` possuir `PAIRED_WEAPON` e a sinergia ativa definir `attributes`, injeta os modificadores no `EquipmentSlotGroup.MAINHAND` (sem duplicar lógica de parsing de atributos, reutilizando os helpers existentes).

---

### Etapa 4 — Combate, Dano, Encantamentos, Defesa e Supressão de Offhand

1. **Supressão da Offhand Vanilla ([PlayerAttackMixin.java](file:///c:/Users/Daniel/Desktop/Reams%20of%20Mineterra/HnS%20Core/hackersandslashers/src/main/java/net/dndats/hackersandslashers/mixin/combat/PlayerAttackMixin.java)):**
   - Em `hns$blockOffhandIfTwoHanded`: retornar `ItemStack.EMPTY` para `EquipmentSlot.OFFHAND` quando `ItemHelper.getHandedness(mainHand) == WeaponHandedness.TWO_HANDED || SynergyHelper.hasPairedWeapon(mainHand)`.
   - Isso suprime automaticamente renderização, uso, bloqueio e conflito de offhand tanto no client quanto no servidor.
2. **Desacoplamento de `getOffhandItem()` no Combate:**
   - Atualizar pontos que hoje leem `player.getOffhandItem()` para usar `SynergyHelper.getWeaponForHand(player, isLeftHand)` / `SynergyHelper.getEffectiveSecondaryWeapon(player)`:
     - [ComboManager.java](file:///c:/Users/Daniel/Desktop/Reams%20of%20Mineterra/HnS%20Core/hackersandslashers/src/main/java/net/dndats/hackersandslashers/impl/combat/mechanics/combo/ComboManager.java) (incluindo fallback `UNARMED` para mão direita quando a offhand não estiver vazia)
     - [C2S_PacketPerformAttack.java](file:///c:/Users/Daniel/Desktop/Reams%20of%20Mineterra/HnS%20Core/hackersandslashers/src/main/java/net/dndats/hackersandslashers/common/network/packets/C2S_PacketPerformAttack.java) e [C2S_PacketTriggerTrailImpact.java](file:///c:/Users/Daniel/Desktop/Reams%20of%20Mineterra/HnS%20Core/hackersandslashers/src/main/java/net/dndats/hackersandslashers/common/network/packets/C2S_PacketTriggerTrailImpact.java)
     - [DamageManager.java](file:///c:/Users/Daniel/Desktop/Reams%20of%20Mineterra/HnS%20Core/hackersandslashers/src/main/java/net/dndats/hackersandslashers/impl/manager/DamageManager.java) e `CombatEventContextBuilder.java`
     - `AbilityHelper.java`, `BladeTracker.java`, `ItemHelper.damageBlockWeapon` e `BondingManager` (usando `SynergyManager.updateSecondaryWeapon` / `damageSecondaryWeapon` ao desgastar ou evoluir a arma esquerda).
3. **`DefenseManager` e `CombatHudManager`:**
   - Como `PlayerAttackMixin` já retorna `ItemStack.EMPTY` para offhand quando pareado, `DefenseManager.canDefendWithOffhandItem` libera automaticamente o defense da sinergia.
   - Adicionar verificação de conflito de keybind no client (`DefenseKeybindHelper` ou helper dedicado client-only):
     - Se `ModKeybinds.DEFENSE` está na mesma tecla de `keyUse` e a offhand (não suprimida) possui item utilizável → `CombatHudManager` oculta o slot de defense.
     - Se `ModKeybinds.DEFENSE` estiver em outra tecla → `CombatHudManager` exibe o slot e `DefenseManager` permite defender (exceto quando há escudo ativo na offhand).

---

### Etapa 5 — Renderização Client-Only e Tooltips (`client` / `Dist.CLIENT`)

1. **Ícone Duplo e Barras de Durabilidade no Inventário:**
   - Criar `SynergyGuiRendererHelper` (`client/rendering/SynergyGuiRendererHelper.java`, `@OnlyIn(Dist.CLIENT)`).
   - Mixin fino em `GuiGraphics` (evitando recursão com guarda booleana `isRenderingPairedIcon`): quando `SynergyHelper.hasPairedWeapon(stack)`, renderiza o modelo da secundária escalado e deslocado para cima-esquerda (Z atrás) e o modelo da principal escalado e deslocado para baixo-direita (Z à frente).
   - Renderizar **duas barrinhas de durabilidade empilhadas** no slot (principal na linha inferior, secundária 2px acima) quando qualquer uma das duas armas estiver danificada, suprimindo a barra padrão única do vanilla para pares.
2. **Renderização 1ª Pessoa e 3ª Pessoa (Incluindo Remote Players):**
   - [ItemInHandRendererMixin.java](file:///c:/Users/Daniel/Desktop/Reams%20of%20Mineterra/HnS%20Core/hackersandslashers/src/main/java/net/dndats/hackersandslashers/mixin/combat/ItemInHandRendererMixin.java):
     - Em 1ª pessoa, quando a mainhand possui `PAIRED_WEAPON`, fornecer `SynergyHelper.getSecondaryWeapon(mainHand)` para o passe da mão esquerda.
     - Substituir a checagem por referência `stack == entity.getOffhandItem()` na captura do `BladeTracker` por checagem baseada em `isLeftHand` + `SynergyHelper.isActiveHandStack(entity, stack, isLeftHand)`.
   - [ItemInHandLayerMixin.java](file:///c:/Users/Daniel/Desktop/Reams%20of%20Mineterra/HnS%20Core/hackersandslashers/src/main/java/net/dndats/hackersandslashers/mixin/combat/ItemInHandLayerMixin.java):
     - Quando `arm == HumanoidArm.LEFT` e `entity.getMainHandItem()` tem `PAIRED_WEAPON` (e `stack.isEmpty()` por causa da supressão da offhand), injetar `SynergyHelper.getSecondaryWeapon(entity.getMainHandItem())` para renderizar automaticamente em 3ª pessoa (local e outros players no multiplayer!).
   - Atualizar `DynamicAnimationHandler`, `PlayerAnimator`, `WeaponInertiaModifier`, `TrailRenderingHelper`, `AfterimageManager`, `EnvelopmentRenderHelper` para consultar `SynergyHelper.getEffectiveSecondaryWeapon(entity)`.
3. **Tooltips (`client`):**
   - Exibir seção organizada para as duas armas (nome/material, encantamentos individuais e durabilidade individual) e, em armas ainda não pareadas que participem de sinergias, exibir lista resumida das sinergias compatíveis.

---

### Etapa 6 — Documentação (`The Atlas`) e Plugin VSCode (`hnscript-vscode`)

1. **The Atlas (`C:\Users\Daniel\Desktop\Reams of Mineterra\The Atlas\content\wiki\hnscript`):**
   - Remover referências a `withOffhand` em `weapons-and-styles.md` e páginas relacionadas.
   - Documentar a nova sintaxe `synergies { ... }` em `combat_item`, regras de bidirecionalidade, prioridade de mão direita, overrides suportados e exemplos práticos.
2. **Plugin VSCode (`C:\Users\Daniel\Desktop\Reams of Mineterra\hnscript-vscode`):**
   - Atualizar `hnscript-schema.json`, gramática (`syntaxes/`) e validação removendo `withOffhand` e adicionando `synergies` em `combat_item`.
   - Adicionar indicador visual de relação bidirecional (Inlay Hint / CodeLens) ao lado dos objetos `combat_item` que possuem sinergias diretas ou recíprocas.

---

### Etapa 7 — Verificação e Testes (Singleplayer + Dedicated Server)

1. **Build e Validação Estática:**
   - `./gradlew build` limpo (sem erros de compilação, sem referências client-only no server, sem warnings de `DatapackValidatorHelper`).
   - Checar zero ocorrências restantes de `withOffhand` ou `FightStyleOverrideData`.
2. **Testes Automatizados (Unidade):**
   - Serialização/deserialização e `equals`/`hashCode` de `PairedWeaponData`.
   - Resolução de sinergia direta vs recíproca (`SynergyHelper.resolveSynergy`) e `canPair`.
   - Mutação imutável e quebra automática na durabilidade zero (`SynergyManager`).
3. **Checklist Manual (Singleplayer + Servidor Dedicado com 2 Clients):**
   - Parear duas adagas de materiais/encantamentos diferentes (ex.: Diamante com *Sharpness* + Ferro com *Fire Aspect*) e verificar ícone duplo + 2 barrinhas empilhadas.
   - Verificar renderização 1ª pessoa, 3ª pessoa e visão de um segundo jogador no servidor dedicado.
   - Testar `F` (inversão de mãos sincronizada para ambos os clients), `Q` (drop esquerda depois direita), `Ctrl + Q` (drop do par intacto), clique direito em slot vazio e clique esquerdo / Shift-Click na Mesa de Encantamento, Bigorna, Rebolo e Forja.
   - Testar combate: dano, trails, encantamentos e durabilidade individuais por mão; quebra da adaga secundária retornando suavemente para `ONE_HANDED`.
   - Testar offhand suprimida (com Escudo/Tocha/Arco na offhand enquanto segura Duplas Adagas) + comportamento do `CombatHud` (com `DEFENSE` no RMB vs rebindado) + arrastar par para o slot da offhand (aparente e inativo).
   - Testar `punches` com mão esquerda vazia (Direita → Esquerda) e com item na esquerda (apenas Direita).
