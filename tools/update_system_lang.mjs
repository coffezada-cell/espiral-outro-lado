import fs from "node:fs";
import path from "node:path";
import { fileURLToPath } from "node:url";

const scriptDirectory = path.dirname(fileURLToPath(import.meta.url));
const langDirectory = path.resolve(scriptDirectory, "../src/main/resources/assets/espiral_arsenal/lang");
const ptPath = path.join(langDirectory, "pt_br.json");
const current = JSON.parse(fs.readFileSync(ptPath, "utf8"));

const skills = {
  balistica_aplicada: ["Balística Aplicada", "+2 de dano em ataques à distância."],
  golpe_pesado: ["Golpe Pesado", "+2 de dano em ataques corpo a corpo."],
  ritual_potente: ["Ritual Potente", "+2 de dano e +1 coração na cura dos rituais."],
  golpe_opressor: ["Golpe Opressor", "Concede Aceleração I enquanto estiver selecionada."],
  artista_marcial: ["Artista Marcial", "Desarmado, causa 5 de dano e ataca a 1,9 de velocidade."],
  especialista_sangue: ["Especialista em Sangue", "Rituais de Sangue causam +3 de dano e custam -1 PE."],
  especialista_morte: ["Especialista em Morte", "Rituais de Morte causam +3 de dano e custam -1 PE."],
  especialista_energia: ["Especialista em Energia", "Rituais de Energia causam +3 de dano e custam -1 PE."],
  especialista_conhecimento: ["Especialista em Conhecimento", "Rituais de Conhecimento causam +3 de dano e custam -1 PE."],
  segurar_gatilho: ["Segurar Gatilho", "Aumenta a cadência das armas em 30%; o valor aparece no HUD."],
  ataque_rapido: ["Ataque Rápido", "+0,2 de velocidade de ataque."],
  armadura_pesada: ["Armadura Pesada", "Cada peça equipada concede +1 de armadura."],
  primeira_impressao: ["Primeira Impressão", "Concede Herói da Vila I enquanto estiver selecionada."],
  ferramenta_paranormal: ["Ferramenta Paranormal", "Habilidades de armas custam 2 PE a menos."],
  investigador_perspicaz: ["Investigador Perspicaz", "Concede Sorte III enquanto estiver selecionada."],
  esquivante: ["Esquivante", "Agachado e sem atacar, tem 10% de chance de ignorar o dano recebido."],
  bloqueador: ["Bloqueador", "Agachado e sem atacar, reduz em 30% o dano recebido."],
  contra_atacante: ["Contra-atacante", "Ao receber dano agachado e sem atacar, o próximo ataque ganha +25% de chance crítica e +1 no multiplicador crítico."]
  ,alta_velocidade: ["Alta Velocidade", "Concede Velocidade I enquanto estiver selecionada."]
  ,saber_oculto: ["Saber Oculto", "Concede +1 espaço de ritual enquanto estiver selecionada."]
  ,membro_da_ordem: ["Membro da Ordem", "Aumenta seu PE máximo em 5 enquanto estiver selecionada."]
  ,desgarrado: ["Desgarrado", "Concede Regeneração II por 2 segundos depois de comer qualquer alimento."]
  ,cartucheiro: ["Cartucheiro", "Espingardas recebem +2 de alcance, +1 de dano e um cone 50% maior."]
};
const rituals = {
  lanca_de_sangue_teste: ["Lança de Sangue", "Atinge um raio de 2,5 blocos, causando 6 de dano e recuperando 1 coração."],
  toque_da_morte_teste: ["Toque da Morte", "Atinge um raio de 2,5 blocos, causando 7 de dano e deixando os alvos com Decomposição por 1 segundo."],
  rajada_de_energia_teste: ["Rajada de Energia", "Explode em um raio de 3 blocos, causando entre 5-8 de dano de Energia"],
  eco_do_medo_teste: ["Eco do Medo", "Atinge e desacelera inimigos próximos."],
  amaldicoar_arma_sangue: ["Amaldiçoar Arma — Sangue", "Por 1 minuto, a arma na mão secundária causa +2 de dano de Sangue."],
  amaldicoar_arma_morte: ["Amaldiçoar Arma — Morte", "Por 1 minuto, a arma na mão secundária causa +2 de dano de Morte."],
  amaldicoar_arma_energia: ["Amaldiçoar Arma — Energia", "Por 1 minuto, a arma na mão secundária causa +2 de dano de Energia."],
  amaldicoar_arma_conhecimento: ["Amaldiçoar Arma — Conhecimento", "Por 1 minuto, a arma na mão secundária causa +2 de dano de Conhecimento."],
  visao_do_oculto: ["Visão do Oculto", "Revela com brilho todas as entidades dentro de uma área 16×16 por 10 segundos."],
  desfazer_sinapse: ["Desfazer Sinapse", "Causa 20 de dano de Conhecimento ao alvo na mira."],
  descarnar: ["Descarnar", "Causa 16 de dano de Sangue e faz o alvo sangrar por 3 segundos."],
  purgatorio: ["Purgatório", "Cria por 5 segundos uma área de 5×5, deixando os alvos Debilitados. Seres dentro da área sofrem 10 de dano por segundo, ou 20 se estiverem se movendo."],
  decadencia: ["Decadência", "Causa 18 de dano de Morte e aplica Lentidão e Náusea por 3 segundos."],
  cicatrizacao: ["Cicatrização", "Agachado: cura 4 corações. Na mira: cura outro alvo, mas causa 18 de dano de Morte a criaturas de Sangue."],
  deflagracao: ["Deflagração", "Consome de 1-4 PE, causando 7 de dano de energia por PE gasto"],
  onda_de_choque: ["Onda de Choque", "Causa 25 de dano de Energia em todos os alvos num raio de 4 blocos ao seu redor."],
  teletransporte_das_sombras: ["Teletransporte das Sombras", "Lhe teletransportar para um local a até 10 blocos de distância, concedendo Invisibilidade por 2 segundos"],
  salto_fantasma: ["Salto Fantasma", "Teleporta instantaneamente até 6 blocos, atravessa entidades e causa 4 de dano de Energia aos inimigos atravessados."],
  absorver_entropia: ["Consumir Manancial", "Recupera 2,5 corações e restaura aleatoriamente de 0 a 4 PE."],
  dilacerar: ["Dilacerar", "Atinge um raio de 2,5 blocos, causando 6 de dano e recuperando 1 coração."],
  odio_incontrolavel: ["Ódio Incontrolável", "Por 1 minuto, concede +4 de dano e +0,3 de velocidade. Sem acertar por 2 segundos, perde 1 PE e meio coração por segundo."],
  tentaculos_de_lodo: ["Tentáculos de Lodo", "Paralisa o alvo por 4 segundos e causa 3 de dano de Morte por segundo."],
  velocidade_mortal: ["Velocidade Mortal", "Por 20 segundos, distorce o tempo e concede Velocidade III e +0,4 de velocidade de ataque."],
  guiado_pelos_sussurros: ["Guiado pelos Sussurros", "Por 3 PE, marca por 20 segundos baús, barris e molduras numa área de 16×16×16."],
  zona_dos_sussurros: ["Zona dos Sussurros", "Por 30 segundos cria uma área 5×5; agachado dentro dela, sua chance crítica é duplicada."],
  vomitar_peste: ["Vomitar Peste", "Cria por 10 segundos uma área de raio 1,5 que enfraquece, desacelera e causa 3 de dano de Sangue por segundo."],
  forca_do_outro_lado: ["Força do Outro Lado", "Por 30 segundos, rituais direcionados não sofrem a chance natural de desvio."],
  desoladora: ["Desoladora", "Amaldiçoa a arma secundária por 30 segundos: +3 de Conhecimento e 30% de chance de Desolar por 9 segundos."],
  cineraria: ["Cineraria", "Por 30 segundos cobre uma área 14×14 de fumaça. Afetados causam +7 com rituais, gastam -1 PE e enxergam sob neblina."],
  apavorar: ["Apavorar", "Deixa o alvo Amedrontado por 5 segundos, impedindo-o de causar dano e fazendo criaturas fugirem."],
  tela_de_ruido: ["Tela de Ruído", "Por 10 segundos concede +7 de armadura e Regeneração II."],
  amaldicoar_tecnologia: ["Amaldiçoar Tecnologia", "Por 30 segundos: +1–3 de Energia e 2 modificações ou 1 maldição de Energia temporárias."],
  miasma_entropico: ["Miasma Entrópico", "Causa 30 de dano de Morte numa área 3,5×3,5 e deixa os alvos Debilitados por 4 segundos."],
  decadencia_maior: ["Decadência Maior", "Por 20 segundos: +3 de Morte e os ataques paralisam por 1 segundo."],
  arma_atroz: ["Arma Atroz", "Por 20 segundos: +2 de Sangue, +5% de crítico e +0,5 no multiplicador crítico."]
};
const elements = { sangue: "Sangue", morte: "Morte", energia: "Energia", conhecimento: "Conhecimento", medo: "Medo" };
const modifications = {
  perigoso: "Perigoso", balanceado: "Balanceado", preciso: "Preciso", letal: "Letal",
  lapidadora: "Lapidadora", ferrolho_automatico: "Ferrolho Automático", blindada: "Blindada",
  cargueira: "Cargueira", sortuda: "Sortuda", fornalha: "Fornalha"
};
const curses = {
  predadora: "Lancinante", devoradora: "Predadora", paralisadora: "Consumidora", vital: "Vampírica",
  volatil: "Volátil", energetica: "Energética", ritualistico: "Ritualístico", usurpador: "Usurpador",
  golpe_de_sorte: "Golpe de Sorte", chamuscante: "Chamuscante", sorrateira: "Sorrateira",
  sombria: "Sombria", atemporal: "Atemporal", erosiva: "Erosiva",
  sanguinaria: "Sanguinária", vitalidade: "Vitalidade"
};

const extra = {
  "itemGroup.espiral_arsenal.weapons": "Espiral: Armas e equipamentos",
  "itemGroup.espiral_arsenal.rituals": "Espiral: Rituais e componentes",
  "itemGroup.espiral_arsenal.skills": "Espiral: Habilidades",
  "itemGroup.espiral_arsenal.blocks": "Espiral: Blocos e decoração",
  "item.espiral_arsenal.anel_do_conhecimento": "Anel do Conhecimento",
  "item.espiral_arsenal.carne_de_zumbi_de_sangue": "Carne de Zumbi de Sangue",
  "item.espiral_arsenal.coracao_de_sangue": "Coração de Sangue",
  "item.espiral_arsenal.cranio_consumido": "Crânio consumido",
  "item.espiral_arsenal.frasco_de_lodo": "Frasco de Lodo",
  "item.espiral_arsenal.lampada_led": "lâmpada led",
  "item.espiral_arsenal.tomo_de_conhecimento": "Tomo de conhecimento",
  "item.espiral_arsenal.pergaminho_de_conhecimento": "Pergaminho de conhecimento",
  "item.espiral_arsenal.lsd": "LSD",
  "item.espiral_arsenal.olho_de_sangue": "Olho de Sangue",
  "item.espiral_arsenal.osso_com_lodo": "Osso com lodo",
  "item.espiral_arsenal.pilha_9v": "Pilha 9v",
  "tooltip.espiral_arsenal.ritual_component": "Componente de %s.",
  "tooltip.espiral_arsenal.ritual_component_repair": "Bolsa + componente do mesmo elemento: recupera %s de durabilidade.",
  "item.espiral_arsenal.bolsa_componentes_sangue": "Bolsa de Componentes de Sangue",
  "item.espiral_arsenal.bolsa_componentes_morte": "Bolsa de Componentes de Morte",
  "item.espiral_arsenal.bolsa_componentes_energia": "Bolsa de Componentes de Energia",
  "item.espiral_arsenal.bolsa_componentes_conhecimento": "Bolsa de Componentes de Conhecimento",
  "tooltip.espiral_arsenal.ritual_component_bag": "Vinculada aos rituais de %s.",
  "tooltip.espiral_arsenal.ritual_bag_durability": "Durabilidade: %s/%s.",
  "tooltip.espiral_arsenal.ritual_bag_usage": "Gasta 1 por conjuração. Com apenas 1 restante, não permite conjurar e não é consumida.",
  "message.espiral_arsenal.ritual_requires_component_bag": "Você precisa de uma %s com pelo menos 2 de durabilidade no inventário.",
  "tooltip.espiral_arsenal.ritual_linked_bag": "Bolsa vinculada: %s.",
  "tooltip.espiral_arsenal.ritual_no_components": "Rituais de Medo não utilizam bolsas nem componentes.",
  "item.espiral_arsenal.katana_xeno": "Katana",
  "item.espiral_arsenal.katana_andre": "Katana de Conhecimento",
  "item.espiral_arsenal.alabarda_andre": "Alabarda de Conhecimento",
  "item.espiral_arsenal.slot_bloqueado": "Espaço bloqueado",
  "block.espiral_arsenal.bancada_treinamento_teste": "Bancada de Treinamento",
  "block.espiral_arsenal.bancada_ritualistica_teste": "Bancada Ritualística",
  "key.espiral_arsenal.cycle_ritual": "Abrir seletor de ritual (segurar)",
  "key.espiral_arsenal.cast_ritual": "Conjurar ritual selecionado",
  "menu.espiral_arsenal.training": "Treinamento — habilidades",
  "menu.espiral_arsenal.ritualistic": "Ritualística — rituais",
  "message.espiral_arsenal.ritual_bench_inactive": "Esta bancada não foi ativada",
  "menu.espiral_arsenal.ritual_library": "Biblioteca",
  "menu.espiral_arsenal.active_rituals": "Rituais ativos",
  "menu.espiral_arsenal.active_count": "%s/%s ativos",
  "menu.espiral_arsenal.library_page": "%s/%s",
  "menu.espiral_arsenal.absorb_ritual_hint": "Coloque um papel aqui para absorver o ritual",
  "menu.espiral_arsenal.locked_slot_short": "Bloqueado",
  "menu.espiral_arsenal.ritual_effort": "PE: %s",
  "menu.espiral_arsenal.ritual_sort_0": "Organização: alfabética",
  "menu.espiral_arsenal.ritual_sort_1": "Organização: elemento",
  "menu.espiral_arsenal.ritual_sort_2": "Organização: custo de PE",
  "menu.espiral_arsenal.locked_slot": "Espaço ainda bloqueado",
  "hud.espiral_arsenal.ritual_selector": "Rituais preparados",
  "hud.espiral_arsenal.ritual_selector_help": "↑/↓ ou scroll seleciona • V conjura",
  "hud.espiral_arsenal.selected_ritual": "Ritual selecionado",
  "hud.espiral_arsenal.weapon_category": "Categoria %s",
  "hud.espiral_arsenal.weapon_element": "Dano: %s",
  "hud.espiral_arsenal.damage_normal": "Normal",
  "hud.espiral_arsenal.melee_stats": "Dano %s • Velocidade %s",
  "hud.espiral_arsenal.ranged_stats": "Dano %s • Alcance %s • Cadência %ss",
  "tooltip.espiral_arsenal.element": "Elemento: %s",
  "tooltip.espiral_arsenal.category": "Categoria: %s",
  "tooltip.espiral_arsenal.skill_paper": "Papel de habilidade — coloque na Bancada de Treinamento",
  "tooltip.espiral_arsenal.ritual_paper": "Papel de ritual — coloque na Bancada Ritualística",
  "tooltip.espiral_arsenal.ritual_element": "Elemento: %s",
  "tooltip.espiral_arsenal.ritual_cost": "Custo base: %s PE",
  "tooltip.espiral_arsenal.temporary_ritual_element": "Arma amaldiçoada temporariamente com %s (+%s de dano)",
  "tooltip.espiral_arsenal.elemental_flask": "Frasco elemental de %s",
  "effect.espiral_arsenal.paralyzed": "Paralisado",
  "effect.espiral_arsenal.purgatory_bound": "Preso no Purgatório",
  "message.espiral_arsenal.modification_cost": "Você precisa de 10 níveis de XP e 8 diamantes.",
  "message.espiral_arsenal.modification_applied": "Modificação aplicada: %s.",
  "message.espiral_arsenal.modification_removed": "Modificação removida: %s.",
  "message.espiral_arsenal.curse_cost": "Você precisa de 15 níveis, 1 barra de netherita e 1 frasco de %s.",
  "message.espiral_arsenal.curse_applied": "Maldição aplicada: %s.",
  "message.espiral_arsenal.curse_removed": "Maldição removida: %s.",
  "message.espiral_arsenal.system_kit": "Kit dos novos sistemas recebido. Use as duas bancadas provisórias.",
  "message.espiral_arsenal.skill_slot_unlocked": "Novo espaço de habilidade desbloqueado! Agora você possui %s.",
  "message.espiral_arsenal.ritual_slot_unlocked": "Novo espaço de ritual desbloqueado! Agora você possui %s.",
  "message.espiral_arsenal.class_chosen": "Classe escolhida: %s.",
  "message.espiral_arsenal.path_chosen": "Trilha escolhida: %s.",
  "message.espiral_arsenal.path_power_unlocked": "Progresso de trilha: marco %s de %s concluído.",
  "message.espiral_arsenal.multiclass_unlocked": "Multiclasse desbloqueada!",
  "message.espiral_arsenal.no_ritual_equipped": "Nenhum ritual está equipado na bancada.",
  "message.espiral_arsenal.ritual_selected": "Ritual selecionado: %s.",
  "message.espiral_arsenal.ritual_learned": "Ritual absorvido pela biblioteca: %s.",
  "message.espiral_arsenal.ritual_already_learned": "Você já possui o ritual %s; o papel não foi consumido.",
  "message.espiral_arsenal.ritual_already_active": "%s já está entre os rituais ativos.",
  "message.espiral_arsenal.ritual_active_limit": "Todos os seus %s espaços de ritual estão ocupados.",
  "message.espiral_arsenal.ritual_activated": "Ritual preparado: %s.",
  "message.espiral_arsenal.ritual_deactivated": "Ritual removido dos ativos: %s.",
  "message.espiral_arsenal.no_ritual_target": "Nenhum alvo válido para o ritual.",
  "message.espiral_arsenal.ritual_missed": "O ritual desviou do alvo!",
  "message.espiral_arsenal.ritual_requires_offhand_weapon": "Coloque uma arma na mão secundária.",
  "message.espiral_arsenal.weapon_element_cursed": "A arma secundária foi amaldiçoada com %s por 1 minuto.",
  "message.espiral_arsenal.entropy_absorbed": "Entropia absorvida: +%s PE.",
  "message.espiral_arsenal.gun_offhand_busy": "A arma de fogo não pode ser usada enquanto a mão secundária está ocupada.",
  "message.espiral_arsenal.colosso_no_effort": "Sem PE para sustentar o Colosso: ele caiu no chão.",
  "message.espiral_arsenal.effort_after_death": "Após morrer, seu PE atual voltou para metade: %s/%s.",
  "message.espiral_arsenal.vulnerability": "Vulnerabilidade a %s: dano dobrado!",
  "message.espiral_arsenal.dodged": "Esquiva!",
  "message.espiral_arsenal.critical": "Acerto crítico!",
  "message.espiral_arsenal.invalid_weapon": "Segure uma arma válida na mão principal.",
  "message.espiral_arsenal.item_already_has_upgrade": "A arma já possui esse efeito.",
  "message.espiral_arsenal.category_limit": "Essa aplicação ultrapassaria o limite da categoria 4.",
  "message.espiral_arsenal.class_locked": "Você já escolheu uma classe. Use o comando de redefinição apenas em testes.",
  "message.espiral_arsenal.path_requires_class": "Escolha uma classe antes de escolher a trilha."
};

extra["message.espiral_arsenal.advancement_effort_reconciled"] = "Conquistas sincronizadas: +%s PE máximo. Novo máximo: %s.";
extra["message.espiral_arsenal.alabarda_returned"] = "A alabarda voltou a ser a Katana de Conhecimento.";
extra["message.espiral_arsenal.alabarda_no_effort"] = "Seus PE acabaram; a alabarda voltou a ser katana.";

extra["tooltip.espiral_arsenal.colosso"] = "Um capacete de mergulho antigo que parece possuir quem o equipa. Concede 2,5 corações de vida, +2 de dano por ataque e aumenta a velocidade dos ataques das Manoplas. Consome 1 PE a cada 2 segundos.";
extra["tooltip.espiral_arsenal.alabarda_andre"] = "A forma verdadeira da Katana de Conhecimento. O botão direito causa um ataque perfurante. Empunhá-la consome 1 PE a cada 2 segundos. Ao apertar X, você a transforma em Katana de Conhecimento.";
extra["tooltip.espiral_arsenal.katana_xeno"] = "Uma espada japonesa de lâmina curva, tradicionalmente usada por samurais e nerds.";
extra["tooltip.espiral_arsenal.arcabuz"] = "\"Consolata\", um arcabuz passado entre gerações para combater o paranormal. Quanto maior o dano, mais o paranormal cobrará.";
extra["tooltip.espiral_arsenal.doze_alheia"] = "Uma tentativa do Outro Lado de criar uma espingarda. O resultado? Um canhão de laser. É uma ótima combinação com a Espingarda de Sangue.";
extra["tooltip.espiral_arsenal.doze_boris"] = "A espingarda de um guerreiro violento, capaz de absorver a vida dos seus inimigos.";
extra["tooltip.espiral_arsenal.doze_sangue"] = "Uma espingarda afundada no fluxo que banha o Outro Lado. Uma ótima combinação com a Espingarda Alheia.";

extra["modification.description.espiral_arsenal.cargueira"] = "Aumenta a capacidade do carregador de armas de fogo em 3 munições.";
extra["modification.description.espiral_arsenal.sortuda"] = "Adiciona Fortuna II, acumulando com o encantamento existente.";
extra["modification.description.espiral_arsenal.fornalha"] = "Drops com receita de fundição já saem assados.";
extra["curse.description.espiral_arsenal.devoradora"] = "Aumenta a chance crítica em 15%.";
extra["curse.description.espiral_arsenal.vital"] = "Todo acerto crítico recupera 3 de vida (1,5 coração).";
extra["curse.description.espiral_arsenal.predadora"] = "Adiciona 3 de dano de Sangue aos ataques.";
extra["curse.description.espiral_arsenal.sombria"] = "Concede invisibilidade ao agachar segurando a arma. Ao atacar agachado com ela, tem 50% de chance de consumir 1 PE.";
extra["curse.description.espiral_arsenal.vitalidade"] = "Concede +2 de vida máxima enquanto a arma estiver na mão principal ou secundária.";
extra["effect.espiral_arsenal.cineraria"] = "Cineraria";
extra["effect.espiral_arsenal.noise_screen"] = "Tela de Ruído";
extra["message.espiral_arsenal.whispers_marked"] = "Sussurros revelaram %s recipientes ou molduras.";

for (const [id, label] of Object.entries(elements)) {
  extra[`element.espiral_arsenal.${id}`] = label;
  extra[`item.espiral_arsenal.frasco_elemental_${id}`] = `Frasco Elemental de ${label}`;
}
for (const [id, label] of Object.entries(modifications)) extra[`modification.espiral_arsenal.${id}`] = label;
for (const [id, label] of Object.entries(curses)) extra[`curse.espiral_arsenal.${id}`] = label;
for (const [id, [label, description]] of Object.entries(skills)) {
  extra[`skill.espiral_arsenal.${id}`] = label;
  extra[`item.espiral_arsenal.habilidade_${id}`] = `Habilidade: ${label}`;
  extra[`skill.description.espiral_arsenal.${id}`] = description;
}
for (const [id, [label, description]] of Object.entries(rituals)) {
  extra[`ritual.espiral_arsenal.${id}`] = label;
  extra[`item.espiral_arsenal.ritual_${id}`] = label;
  extra[`ritual.description.espiral_arsenal.${id}`] = description;
}

for (const key of [
  "ritual.espiral_arsenal.invasao_de_conhecimento_teste",
  "item.espiral_arsenal.ritual_invasao_de_conhecimento_teste",
  "ritual.description.espiral_arsenal.invasao_de_conhecimento_teste"
]) delete current[key];

const output = { ...current, ...extra };
const serialized = `${JSON.stringify(output, null, 2)}\n`;
fs.writeFileSync(ptPath, serialized);
fs.writeFileSync(path.join(langDirectory, "en_us.json"), serialized);
