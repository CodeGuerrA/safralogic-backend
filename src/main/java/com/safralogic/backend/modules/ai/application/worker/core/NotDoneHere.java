package com.safralogic.backend.modules.ai.application.worker.core;

import java.util.List;
import java.util.stream.Collectors;

/**
 * O catálogo do que o chat não faz: cada ação que só se faz no portal, com a tela onde se faz. A apresentação do
 * assistente fecha com ele e o {@link OutOfScope} o usa para responder, com a tela certa, o pedido que nenhuma
 * ferramenta cobre: uma fonte só, em vez de uma lista na ajuda e outra na recusa.
 *
 * <p>
 * A tela começa pelo menu, com o título que a tela do portal mostra ({@code safralogic-frontend}, prop
 * {@code titulo}), e o nome do botão é o que está escrito nela. A rota ("/estoque") não entra: o modelo a copiava, e
 * ela aparecia crua para a pessoa, em código cinza no portal e em texto solto no app (08/12/2026). Ação que o
 * assistente passar a fazer sai daqui e entra na ajuda do especialista.
 */
public final class NotDoneHere {

    /**
     * @param action o que a pessoa quer fazer, como ela diria
     * @param screen o menu, a tela e o botão onde se faz
     */
    public record Item(String action, String screen) {

        public Item {
            action = requireText(action, "ação");
            screen = requireText(screen, "tela");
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
                    "Produtores, na ficha do produtor (botão Excluir produtor)"),
            new Item("Excluir uma fazenda",
                    "Fazendas, na ficha da fazenda (botão Excluir fazenda)"),
            new Item("Excluir ou restaurar um talhão",
                    "Talhões, na ficha do talhão (botões Excluir talhão e Desfazer)"),
            new Item("Excluir um insumo do estoque",
                    "Estoque, na ficha do insumo (botão Excluir insumo)"),
            new Item("Editar, reabrir ou excluir uma operação",
                    "Agendamento, no detalhe da operação (Editar operação, Reabrir operação, Excluir operação)"),
            new Item("Anexar fotos à visita técnica",
                    "Talhões, na ficha do talhão, aba Visitas (Fotos da visita)"),
            new Item("Salvar o laudo no talhão e revisar a leitura",
                    "Talhões, na ficha do talhão, aba Laudos e cálculo (Enviar laudo, Revisar leitura do laudo)"),
            new Item("Guardar o histórico dos cálculos e baixar o PDF",
                    "Talhões, na Calculadora do talhão, em Histórico de cálculos"),
            new Item("Marcar a localização da fazenda ou o ponto do talhão no mapa",
                    "Fazendas, na ficha da fazenda (Marcar a localização da fazenda), e Talhões, na ficha do talhão, "
                            + "aba Vigor (Marcar ponto no mapa)"),
            new Item("Cadastrar um insumo novo no estoque",
                    "Estoque (botão Cadastrar insumo)"),
            new Item("Gerar o relatório em PDF e enviar por e-mail",
                    "Documentação e relatórios (Gerar relatório, Enviar e-mail)"),
            new Item("Cadastrar item na biblioteca agrícola",
                    "Biblioteca agrícola (botão Cadastrar item)"),
            new Item("Marcar os alertas como lidos",
                    "Alertas (botão Marcar todos como lidos)"),
            new Item("Ver o vigor da lavoura (NDVI) do talhão",
                    "Talhões, na ficha do talhão, aba Vigor"),
            new Item("Mudar os dados da conta, como o e-mail",
                    "Perfil"));

    private NotDoneHere() {
    }

    public static List<Item> items() {
        return ITEMS;
    }

    /** Uma linha por item, pronta para o texto do assistente: "- **ação:** menu, tela (botão)". */
    public static String asList() {
        return ITEMS.stream()
                .map(item -> "- **" + item.action() + ":** " + item.screen())
                .collect(Collectors.joining("\n"));
    }
}
