package com.safralogic.backend.modules.ai.application.worker.core;

import java.util.List;
import java.util.stream.Collectors;

/**
 * O catálogo do que o chat não faz: cada ação que só se faz no portal, com a tela e o caminho. A apresentação do
 * assistente fecha com ele e o {@link OutOfScope} o usa para responder, com a tela certa, o pedido que nenhuma
 * ferramenta cobre: uma fonte só, em vez de uma lista na ajuda e outra na recusa.
 *
 * <p>
 * Os caminhos são as rotas do portal ({@code safralogic-frontend/src/App.tsx}); o nome do botão é o que está escrito
 * na tela. Ação que o assistente passar a fazer sai daqui e entra na ajuda do especialista.
 */
public final class NotDoneHere {

    /**
     * @param action o que a pessoa quer fazer, como ela diria
     * @param screen a tela e o botão onde se faz
     * @param path   a rota do portal, começando por "/"
     */
    public record Item(String action, String screen, String path) {

        public Item {
            action = requireText(action, "ação");
            screen = requireText(screen, "tela");
            path = requireText(path, "caminho");
            if (!path.startsWith("/")) {
                throw new IllegalArgumentException("O caminho '" + path + "' precisa começar por /");
            }
        }

        private static String requireText(String value, String field) {
            if (value == null || value.isBlank()) {
                throw new IllegalArgumentException("O item do catálogo precisa do campo " + field);
            }
            return value;
        }
    }

    private static final List<Item> ITEMS = List.of(
            new Item("Excluir um produtor",
                    "ficha do produtor, botão Excluir produtor", "/produtores"),
            new Item("Excluir uma fazenda",
                    "ficha da fazenda, botão Excluir fazenda", "/fazendas"),
            new Item("Excluir ou restaurar um talhão",
                    "ficha do talhão, botões Excluir talhão e Desfazer", "/talhoes"),
            new Item("Excluir um insumo do estoque",
                    "ficha do insumo, botão Excluir insumo", "/estoque"),
            new Item("Editar, reabrir ou excluir uma operação",
                    "Agendamento, no detalhe da operação (Editar operação, Reabrir operação, Excluir operação)",
                    "/dashboard"),
            new Item("Iniciar a safra e lançar a colheita",
                    "ficha do talhão, aba Safras (Iniciar safra, Lançar colheita)", "/talhoes"),
            new Item("Finalizar a visita técnica e anexar fotos",
                    "ficha do talhão, aba Visitas (Finalizar visita)", "/talhoes"),
            new Item("Salvar o laudo no talhão e revisar a leitura",
                    "ficha do talhão, aba Laudos e cálculo (Enviar laudo, Revisar leitura do laudo)", "/talhoes"),
            new Item("Guardar o histórico dos cálculos e baixar o PDF",
                    "Calculadora do talhão, em Histórico de cálculos", "/talhoes"),
            new Item("Marcar a localização da fazenda ou o ponto do talhão no mapa",
                    "ficha da fazenda (Marcar a localização da fazenda) e ficha do talhão, aba Vigor "
                            + "(Marcar ponto no mapa)",
                    "/fazendas"),
            new Item("Cadastrar insumo, registrar entrada ou ajuste de estoque",
                    "Estoque (Cadastrar insumo) e ficha do insumo (Registrar entrada, Registrar ajuste)", "/estoque"),
            new Item("Gerar o relatório em PDF e enviar por e-mail",
                    "Documentação e relatórios (Gerar relatório, Enviar e-mail)", "/relatorios"),
            new Item("Cadastrar item na biblioteca agrícola",
                    "Biblioteca agrícola, botão Cadastrar item", "/biblioteca"),
            new Item("Marcar os alertas como lidos",
                    "Alertas, botão Marcar todos como lidos", "/alertas"),
            new Item("Ver o vigor da lavoura (NDVI) do talhão",
                    "ficha do talhão, aba Vigor", "/talhoes"),
            new Item("Mudar os dados da conta, como o e-mail",
                    "Perfil", "/perfil"));

    private NotDoneHere() {
    }

    public static List<Item> items() {
        return ITEMS;
    }

    /** Uma linha por item, pronta para o texto do assistente: "- **ação:** tela (`/caminho`)". */
    public static String asList() {
        return ITEMS.stream()
                .map(item -> "- **" + item.action() + ":** " + item.screen() + " (`" + item.path() + "`)")
                .collect(Collectors.joining("\n"));
    }
}
