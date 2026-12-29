package dev.espiral.arsenal.system;

/*
 * Textos e opções de diálogo dos NPCs. Procure aqui para mudar falas
 * e confira NpcDialogueManager quando a opção também executa uma ação.
 */

import dev.espiral.arsenal.entity.OrderNpcKind;

import java.util.List;

public final class NpcDialogueData {
    private NpcDialogueData() {}

    public static List<String> sanatorioMission() {
        return List.of(
                "<Sr.Veríssimo>: Recebemos um alarme do C.R.I.S marcando esse antigo sanatório",
                "<Sr.Veríssimo>: Várias lendas urbanas apontam um enfraquecimento na membrana nessa área",
                "<Sr.Veríssimo>: Documentos estão apontando que existia um doutores que praticavam torturas nesse sanatório",
                "<Sr.Veríssimo>: Investigue o local, acabe com as ameaças e me traga o relatório",
                "<Sr.Veríssimo>: A ordem e a própria realidade estará em dívida com você");
    }

    public static List<String> carnicalMission() {
        return List.of(
                "<Sr.Veríssimo> Com o relatório da sua missão conseguimos localizar um novo local",
                "<Sr.Veríssimo> Aquela amálgama de lodo eram esposa e filha de Virgulino Batista",
                "<Sr.Veríssimo> Aparentemente elas tiveram um encontro com algo paranormal",
                "<Sr.Veríssimo> Virgulino as internaram no sanatório com intenção de tentar salvá-las",
                "<Sr.Veríssimo> O C.R.I.S fez a triangulação até a casa da família batista",
                "<Sr.Veríssimo> Investigue o local, acabe com as ameaças e me traga o relatório");
    }

    public static List<String> aracnasitaMission() {
        return List.of(
                "<Sr.Veríssimo> Obrigado pelo relatório, vamos utilizar esses documentos para descobrir sua próxima missão",
                "<Sr.Veríssimo> Mas agora você já tem outra missão, o C.R.I.S identificou um local estranho",
                "<Sr.Veríssimo> Uma árvore enorme repleta de aranhas",
                "<Sr.Veríssimo> Ela parece ter fugido de algum local, vá lá, investigue e acabe com as criaturas");
    }

    public static List<String> introduction(OrderNpcKind kind) {
        return switch (kind) {
            case AGATHA -> List.of(
                    "<Agatha> Fala ai? então você é o novo agente né?",
                    "<Agatha> Bem vindo, eu sou a Agatha",
                    "<Agatha> Vou deduzir que você sabe que existem criaturas aterrorizantes que vem pra nossa dimensão e explicar o básico",
                    "<Agatha> O paranormal não vem pra nossa realidade de maneira fácil, existe uma espécie de véu entre nossa realidade e o outro lado",
                    "<Agatha> Nos da ordem chamamos isso de membrana, basicamente, esse negocio é oq barra o outro lado de vir pra nossa realidade",
                    "<Agatha> A membrana é enfraquecida pelo medo, quanto mais medo, mais fino a membrana, e mais fácil fica do outro lado invadir a realidade",
                    "<Agatha> mas bem, aqui nessa sala você vai aprender a combater fogo contra fogo",
                    "<Agatha> eu sou a especialista nessas coisas do paranormal",
                    "<Agatha> qualquer duvida pode tá tirando comigo");
            case IVETE -> List.of(
                    "<Ivete> Bah guri",
                    "<Ivete> Tu é novo né, bem vindo a ordem, eu sou a Ivete, eu cuido daqui das armas e também lá no bar",
                    "<Ivete> Se precisar de armamento tático, leve ou pesado tem tudo aqui, só vir e comprar!",
                    "<Ivete> Se tiver qualquer duvida sobre as armas, modificações ou habilidades é só me perguntar");
            case AARON -> List.of("<[Player]> opa", "<Aaron> ...", "<[Player]> Bom dia?", "<Aaron> ...", "<[Player]> tá bom");
            case IVETE_BARISTA -> List.of();
            case VERISSIMO -> List.of(
                    "<Sr.Verissimo> Bem vindo a Ordo Realitas",
                    "<Sr.Verissimo> Espero que já tenha conversado com o pessoal",
                    "<Sr.Verissimo> Você agora é um agente, e nos da ordem precisamos de seu serviço",
                    "<Sr.Verissimo> Você não é obrigado a aceitar, sequer posso garantir minimamente sua segurança",
                    "<Sr.Verissimo> Se optar seguir esse caminho, a Ordo Realitas e a própria realidade estarão em divida com vocês");
            case MARCELA -> List.of(
                    "<Marcela> Bem vindo a Ordem da Realidade",
                    "<Marcela> Eu sou a marcela, prazer",
                    "<Marcela> Eu sou a responsável por remendar os agentes",
                    "<Marcela> Se precisar de kit médico, cicatrizantes ou bandagens é comigo",
                    "<Marcela> Cuidado onde vai");
            case SAMUEL -> List.of(
                    "<Samuel> opa como ocê tá",
                    "<Samuel> Aqui é a sala onde você consegue localizar as missões",
                    "<Samuel> A gente tem um software que faz uma triangulação de locais com a membrana irregular",
                    "<Samuel> É o C.R.I.S, Central de Reconhecimento de Irregularidades Sobrenaturais",
                    "<Samuel> Se precisar de alguma coisa é só conversar comigo");
        };
    }

    public static List<String> helpLabels(OrderNpcKind kind) {
        return switch (kind) {
            case AGATHA -> List.of("Como adquirir rituais?", "Como conjurar rituais?", "Como amaldiçoar minha arma?");
            case IVETE -> List.of("Como conseguir créditos?", "Como modificar armas?", "Como funcionam as habilidades?");
            case SAMUEL -> List.of("Como funciona a membrana?");
            case VERISSIMO -> List.of("Como adquirir e recuperar PE?", "O que fazer?");
            default -> List.of();
        };
    }

    public static List<String> help(OrderNpcKind kind, int option) {
        return switch (kind) {
            case AGATHA -> switch (option) {
                case 0 -> List.of("<Agatha> Você consegue rituais em baús de estruturas espalhadas pelo mundo",
                        "<Agatha> Também pode conseguir abrindo baús de recompensa com chaves que dropam de criaturas",
                        "<Agatha> Você pode adicionar esses rituais na bancada ritualística para descobrir o efeito do ritual",
                        "<Agatha> Além disso pode liberar as versões discentes e verdadeiras adicionando mais do mesmo ritual na bancada",
                        "<Agatha> 1 ritual para desbloquear o ritual padrão, 3 para desbloquear o discente e 6 para o verdadeiro");
                case 1 -> List.of("<Agatha> Rodeando a bancada ritualística de redstone você vai desenhar um símbolo",
                        "<Agatha> Com esse símbolo ativo você vai poder selecionar os rituais da sua biblioteca, desde que tenha acesso ao círculo do ritual",
                        "<Agatha> Os rituais selecionados aparecem na sua roda de rituais ao segurar ALT",
                        "<Agatha> Para conjurá-los você precisa de uma bolsa de componente do elemento do ritual");
                case 2 -> List.of("<Agatha> Dentro da bancada amaldiçoadora, coloque sua arma ou armadura, uma chapa de sucata amaldiçoada e um frasco elemental",
                        "<Agatha> A primeira maldição aumenta a categoria em 2 e as seguintes em 1, até o limite de categoria 4");
                default -> List.of();
            };
            case IVETE -> switch (option) {
                case 0 -> List.of("<Ivete> Você consegue créditos trocando relatórios de missão com o Veríssimo ou dentro de baús de recompensa",
                        "<Ivete> De ambas formas você precisa matar criaturas para conseguir o relatório ou a chave dos baús");
                case 1 -> List.of("<Ivete> Para melhorar as armas, use a bancada Modificadora",
                        "<Ivete> Por uma chapa de sucata e 10 níveis de XP você adiciona uma característica especial na sua arma",
                        "<Ivete> A arma não pode ultrapassar a categoria 4");
                case 2 -> List.of("<Ivete> Explorando você vai achar papéis de habilidades",
                        "<Ivete> Coloque esses papéis na bancada de treinamento para ver o que cada habilidade faz",
                        "<Ivete> Você libera slots matando um golem de ferro, 50 mobs hostis, 5 criaturas paranormais e voando com Elytra");
                default -> List.of();
            };
            case SAMUEL -> option == 0 ? List.of("<Samuel> A membrana separa a realidade do Outro Lado. O medo a enfraquece e uma névoa toma os locais afetados",
                    "<Samuel> Quanto mais névoa, mais abalada fica a membrana e mais fortes ficam as criaturas",
                    "<Samuel> Verde: sem influência paranormal. Amarelo: membrana afetada. Alaranjado: Regeneração",
                    "<Samuel> Laranja: Força. Vermelho: mais dano e Regeneração II") : List.of();
            case VERISSIMO -> switch (option) {
                case 0 -> List.of("<Sr.Verissimo> Ao completar conquistas do Minecraft você pode adquirir de 1 a 4 PE",
                        "<Sr.Verissimo> Um para conquistas fáceis, dois para normais e quatro para difíceis",
                        "<Sr.Verissimo> Dormir recupera 25% do PE; comer recupera em torno de 1 a 2 PE");
                case 1 -> List.of("<Sr.Verissimo> Samuel vende mapas que te guiam até estruturas com criaturas",
                        "<Sr.Verissimo> Explore, derrote as criaturas e encontre rituais, habilidades e equipamentos",
                        "<Sr.Verissimo> Matar criaturas aumenta sua exposição paranormal",
                        "<Sr.Verissimo> As criaturas renascem após duas horas. Uma chama de proteção no local impede isso");
                default -> List.of();
            };
            default -> List.of();
        };
    }

    public static List<String> smallTalk(OrderNpcKind kind) {
        return switch (kind) {
            case AGATHA -> List.of(
                    "<Agatha> O véio me deu outro sermão, só porque eu deixei um pouco de lodo espirrar na barra da calça dele. Ele falou algo de ficar doidão",
                    "<Agatha> A ordem tá tão vazia que eu tô conversando com estantes já",
                    "<Agatha> Bora transcender?", "<Agatha> CARALHO");
            case IVETE -> List.of("<Ivete> Bah guri",
                    "<Ivete> Tá com uma goteira lá em casa que, santo Deus, tá acabando com meu sono",
                    "<Ivete> Eu já trabalhei em outro bar antes, também era um sovaco seco",
                    "<Ivete> Não vai se machucar viu");
            case AARON -> List.of("<Aaron> ....", "<Aaron> ...", "<Aaron> ..", "<Aaron> .", "<Aaron> ");
            case IVETE_BARISTA -> List.of();
            case VERISSIMO -> List.of("<Sr.Verissimo> Olhos sempre abertos",
                    "<Sr.Verissimo> O outro lado não tá vivo, ele só rouba vidas",
                    "<Sr.Verissimo> Se esses monstros são capazes de sentir algo, é melhor que também sintam medo. Porque nós estaremos em seu caminho");
            case MARCELA -> List.of(
                    "<Marcela> Você de novo aqui? Se machucou?",
                    "<Marcela> Cicatriz nova?",
                    "<Marcela> Respira... Isso é mais normal do que deveria.");
            case SAMUEL -> List.of(
                    "<Samuel> Desci pra prata de novo, não consigo mais voltar pra dima",
                    "<Samuel> Aceita uma batatinha?",
                    "<Samuel> Calmo que tô amassando um no lol aqui",
                    "<Samuel> Saudades de AMASSAR o ce-Kaiser no LOL");
        };
    }
}
