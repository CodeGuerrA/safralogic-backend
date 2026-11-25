package com.safralogic.backend.modules.ai.infrastructure.agent.tools;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.function.Function;

import org.junit.jupiter.api.Test;

/**
 * Nenhum nome é único no banco: o rótulo de cada opção tem de ser único, nunca vazio, e o texto do botão tem de
 * levar a UM registro quando volta como mensagem.
 */
class NameRefsTest {

    record Item(Long id, String name, String farm, String area) {
    }

    private static final List<Function<Item, String>> DETAILS = List.of(
            item -> item.farm() == null ? "" : "fazenda " + item.farm(),
            item -> item.area() == null ? "" : "área " + item.area() + " ha");

    private static List<String> labels(List<Item> items) {
        return NameRefs.labelList(items, Item::name, Item::id, DETAILS);
    }

    private static NameRefs.Lookup<Item> find(String typed, List<Item> all) {
        return NameRefs.find(typed, needle -> all.stream()
                .filter(item -> item.name().toLowerCase().contains(needle.toLowerCase())).toList(),
                Item::name, Item::id, DETAILS);
    }

    @Test
    void uniqueNames_keepTheirPlainName() {
        assertThat(labels(List.of(new Item(1L, "Talhão 1", "A", "10"), new Item(2L, "Talhão 2", "A", "10"))))
                .containsExactly("Talhão 1", "Talhão 2");
    }

    @Test
    void sameName_isToldApartByTheFirstDetailThatDiffers() {
        assertThat(labels(List.of(new Item(1L, "Talhão 1", "Boa Vista", "10"),
                new Item(2L, "Talhão 1", "Esperança", "10")))).containsExactly("Talhão 1, fazenda Boa Vista",
                        "Talhão 1, fazenda Esperança");
    }

    @Test
    void sameNameAndSameFarm_isToldApartByTheNextDetail() {
        assertThat(labels(List.of(new Item(1L, "Talhão 1", "Boa Vista", "10"),
                new Item(2L, "Talhão 1", "Boa Vista", "12,5")))).containsExactly(
                        "Talhão 1, fazenda Boa Vista, área 10 ha", "Talhão 1, fazenda Boa Vista, área 12,5 ha");
    }

    @Test
    void identicalInEverything_fallsBackToThePosition_andEveryLabelIsUnique() {
        List<Item> twins = List.of(new Item(2L, "Talhão 1", "Boa Vista", "10"),
                new Item(1L, "Talhão 1", "Boa Vista", "10"), new Item(3L, "Talhão 1", null, null));

        List<String> labels = labels(twins);

        assertThat(labels).doesNotHaveDuplicates().allMatch(label -> !label.isBlank());
        // A posição segue o id, não a ordem da lista: o mesmo registro tem sempre o mesmo rótulo.
        assertThat(labels.get(1)).isEqualTo("Talhão 1, fazenda Boa Vista, área 10 ha, 1º da lista");
        assertThat(labels.get(0)).isEqualTo("Talhão 1, fazenda Boa Vista, área 10 ha, 2º da lista");
    }

    @Test
    void everyLabelShown_leadsBackToExactlyOneRecord() {
        List<Item> all = List.of(new Item(1L, "Talhão 1", "Boa Vista", "10"),
                new Item(2L, "Talhão 1", "Boa Vista", "10"), new Item(3L, "Talhão 1", "Esperança", "10"),
                new Item(4L, "Talhão 10", "Boa Vista", "10"));
        NameRefs.Lookup<Item> ambiguous = find("Talhão 1", all);
        assertThat(ambiguous.found()).isNull();

        for (Item candidate : ambiguous.candidates()) {
            String label = labels(ambiguous.candidates()).get(ambiguous.candidates().indexOf(candidate));
            assertThat(find(label, all).found()).as(label).isSameAs(candidate);
        }
    }

    @Test
    void aForgedLabel_reachesNothingOutsideTheOwnersRecords() {
        List<Item> owners = List.of(new Item(1L, "Talhão 1", "Boa Vista", "10"));

        NameRefs.Lookup<Item> forged = find("Talhão 1, fazenda Alheia", owners);

        assertThat(forged.found()).isNull();
        assertThat(forged.candidates()).isEmpty();
    }

    @Test
    void withoutPosition_rotuloComDesempate_tiraSoAPosicao() {
        assertThat(NameRefs.withoutPosition("Safra 2025, início 01/10/2025, 2º da lista")).isEqualTo("Safra 2025, início 01/10/2025");
        assertThat(NameRefs.withoutPosition("Safra 2025")).isEqualTo("Safra 2025");
    }
}
