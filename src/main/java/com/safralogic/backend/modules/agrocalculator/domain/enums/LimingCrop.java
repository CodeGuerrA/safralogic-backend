package com.safralogic.backend.modules.agrocalculator.domain.enums;

import java.math.BigDecimal;

import lombok.Getter;

/**
 * Quadro 8.1 da 5ª Aproximação (CFSEMG, 1999, cap. 8, p. 48-50), transcrito na
 * íntegra: para cada cultura, a saturação por Al máxima tolerada (mt, %), o
 * Ca+Mg exigido (X, cmolc/dm3) do método do Al e do Ca+Mg, a saturação por bases
 * esperada (Ve, %) do método da saturação por bases e, quando o manual traz, o
 * limite de calcário por aplicação e a observação.
 *
 * Os valores preenchem a calculadora, mas o agrônomo pode alterá-los: o próprio
 * manual diz que faltam calibrações para os solos do Estado (p. 45).
 */
@Getter
public enum LimingCrop {

    // Cereais
    UPLAND_RICE("Arroz sequeiro", "Cereais", 25, "2.0", 50, "3", null),
    IRRIGATED_RICE("Arroz irrigado", "Cereais", 25, "2.0", 50, "4", null),
    CORN_SORGHUM("Milho e sorgo", "Cereais", 15, "2.0", 50, "6", null),
    WHEAT("Trigo (sequeiro ou irrigado)", "Cereais", 15, "2.0", 50, "4", null),
    // Leguminosas
    BEAN_SOYBEAN_GREEN_MANURE("Feijão, soja e adubos verdes", "Leguminosas", 20, "2.0", 50, null, null),
    OTHER_LEGUMES("Outras leguminosas", "Leguminosas", 20, "2.0", 50, null, null),
    // Oleaginosas
    PEANUT("Amendoim", "Oleaginosas", 5, "3.0", 70, null, null),
    CASTOR_BEAN("Mamona", "Oleaginosas", 10, "2.5", 60, null, null),
    // Plantas fibrosas
    COTTON("Algodão", "Plantas fibrosas", 10, "2.5", 60, null, "Utilizar calcário contendo magnésio"),
    SUNN_HEMP("Crotalária-juncea", "Plantas fibrosas", 5, "3.0", 70, null, null),
    NEW_ZEALAND_FLAX("Fórmio", "Plantas fibrosas", 15, "2.0", 50, null, null),
    RAMIE("Rami", "Plantas fibrosas", 5, "3.5", 70, null, null),
    SISAL("Sisal", "Plantas fibrosas", 5, "3.0", 70, null, "Exigente em magnésio"),
    // Plantas industriais
    COFFEE("Café", "Plantas industriais", 25, "3.5", 60, null, null),
    SUGARCANE("Cana-de-açúcar", "Plantas industriais", 30, "3.5", 60, "10", null),
    TEA("Chá", "Plantas industriais", 25, "1.5", 40, null, null),
    // Raízes e tubérculos
    POTATO_SWEET_POTATO("Batata e batata-doce", "Raízes e tubérculos", 15, "2.0", 60, null, "Exigentes em magnésio"),
    CASSAVA("Mandioca", "Raízes e tubérculos", 30, "1.0", 40, "2", null),
    YAM("Cará e inhame", "Raízes e tubérculos", 10, "2.5", 60, null, "Exigentes em magnésio"),
    // Plantas tropicais
    COCOA("Cacau", "Plantas tropicais", 15, "2.0", 50, null, null),
    RUBBER_TREE("Seringueira", "Plantas tropicais", 25, "1.0", 50, "2", "Usar calcário dolomítico"),
    BLACK_PEPPER("Pimenta-do-reino", "Plantas tropicais", 5, "3.0", 70, null, null),
    // Hortaliças
    CHAYOTE_MELON("Chuchu e melão", "Hortaliças", 5, "3.5", 80, null, "Exigentes em magnésio"),
    CUCURBITS_LEAFY("Abóbora, moranga, pepino, melancia, alface, almeirão e acelga", "Hortaliças", 5, "3.0", 70,
            null, "Exigentes em magnésio"),
    CHICORY_ESCAROLE("Chicória e escarola", "Hortaliças", 5, "3.0", 70, null, null),
    SWEET_CORN("Milho verde", "Hortaliças", 10, "2.5", 60, null, null),
    TOMATO_PEPPERS("Tomate, pimentão, pimenta, berinjela e jiló", "Hortaliças", 5, "3.0", 70, null,
            "Para tomate utilizar relação Ca/Mg = 1"),
    ROOT_VEGETABLES("Beterraba, cenoura, mandioquinha, nabo e rabanete", "Hortaliças", 5, "3.0", 65, null,
            "Exigentes em magnésio"),
    BRASSICAS("Repolho, couve-flor, brócolos e couve", "Hortaliças", 5, "3.0", 70, null, "Exigentes em magnésio"),
    GARLIC_ONION("Alho e cebola", "Hortaliças", 5, "3.0", 70, null, null),
    OKRA_PEA_SNAP_BEAN_STRAWBERRY("Quiabo, ervilha, feijão de vagem e morango", "Hortaliças", 5, "3.0", 70, null,
            "Exigentes em magnésio"),
    // Fruteiras de clima tropical
    PINEAPPLE("Abacaxizeiro", "Fruteiras de clima tropical", 15, "2.0", 50, null, null),
    BANANA("Banana", "Fruteiras de clima tropical", 10, "3.0", 70, null, "Utilizar calcário dolomítico"),
    CITRUS("Citros", "Fruteiras de clima tropical", 5, "3.0", 70, null, null),
    PAPAYA("Mamoeiro", "Fruteiras de clima tropical", 5, "3.5", 80, null, null),
    AVOCADO_MANGO("Abacateiro e mangueira", "Fruteiras de clima tropical", 10, "2.5", 60, null, null),
    PASSION_FRUIT_GUAVA("Maracujazeiro e goiabeira", "Fruteiras de clima tropical", 5, "3.0", 70, null, null),
    // Fruteiras de clima temperado
    TEMPERATE_FRUITS("Ameixa, nêspera, pêssego, nectarina, figo, maçã, marmelo, pêra, caqui, macadâmia e pecã",
            "Fruteiras de clima temperado", 5, "3.0", 70, null, null),
    GRAPE("Videira", "Fruteiras de clima temperado", 5, "3.5", 80, null, null),
    // Plantas aromáticas e, ou, medicinais
    TOBACCO("Fumo", "Plantas aromáticas e medicinais", 15, "2.0", 50, null,
            "Teor de magnésio mínimo de 0,5 cmolc/dm³"),
    AROMATIC_GRASSES("Gramíneas aromáticas (capim-limão, citronela e palmarosa)", "Plantas aromáticas e medicinais",
            25, "1.5", 40, null, null),
    MINT("Menta", "Plantas aromáticas e medicinais", 10, "2.5", 60, null, null),
    PYRETHRUM("Piretro", "Plantas aromáticas e medicinais", 10, "2.5", 60, null, null),
    VETIVER("Vetiver", "Plantas aromáticas e medicinais", 10, "2.5", 60, null, null),
    CHAMOMILE("Camomila", "Plantas aromáticas e medicinais", 5, "3.0", 70, null, null),
    MEDICINAL_EUCALYPTUS("Eucalipto (aromático e medicinal)", "Plantas aromáticas e medicinais", 30, "1.5", 40,
            null, null),
    FENNEL("Funcho", "Plantas aromáticas e medicinais", 15, "2.0", 50, null, null),
    // Plantas ornamentais
    HERBACEOUS_ORNAMENTALS("Ornamentais herbáceas", "Plantas ornamentais", 10, "2.5", 60, null, null),
    SHRUB_ORNAMENTALS("Ornamentais arbustivas", "Plantas ornamentais", 10, "2.0", 60, null, null),
    TREE_ORNAMENTALS("Ornamentais arbóreas", "Plantas ornamentais", 15, "2.0", 50, null, null),
    AZALEA("Azálea", "Plantas ornamentais", 20, "2.0", 50, "2", null),
    CARNATION("Cravo", "Plantas ornamentais", 5, "3.0", 70, null, null),
    GLADIOLUS("Gladíolos", "Plantas ornamentais", 5, "3.0", 70, null, null),
    ROSE("Roseira", "Plantas ornamentais", 5, "3.0", 70, null, null),
    CHRYSANTHEMUM("Crisântemo", "Plantas ornamentais", 5, "3.0", 70, null, null),
    LAWNS("Gramados", "Plantas ornamentais", 5, "3.0", 70, null, null),
    // Plantios florestais
    EUCALYPTUS_PLANTATION("Plantios de eucalipto", "Plantios florestais", 45, "1.0", 30, null, null),
    // Pastagens
    PASTURE_LEUCAENA_ALFALFA("Leucena, soja-perene, alfafa e siratro", "Pastagens: leguminosas", 15, "2.5", 60,
            null, Notes.PASTURE),
    PASTURE_KUDZU_STYLOSANTHES("Kudzu, calopogônio, estilosantes, guandu, centrosema, arachis (amendoim "
            + "forrageiro) e galáxia", "Pastagens: leguminosas", 25, "1", 40, null, Notes.PASTURE),
    PASTURE_ELEPHANT_GRASS("Capim-elefante (Cameron, Napier, Pennisetum híbrido), coast-cross, tiftons, colonião, "
            + "vencedor, centenário, tobiatã, quicuio, pangola e transvala", "Pastagens: gramíneas", 20, "2", 50,
            null, Notes.PASTURE),
    PASTURE_PANICUM_MARANDU("Green-panic, tanzânia, mombaça, braquiarão ou marandu, estrelas e jaraguá",
            "Pastagens: gramíneas", 25, "1.5", 45, null, Notes.PASTURE),
    PASTURE_BRACHIARIA_DECUMBENS("Braquiária IPEAN, braquiária australiana, quicuio-da-amazônia, andropogon, "
            + "gordura e grama-batatais", "Pastagens: gramíneas", 30, "1", 40, null, Notes.PASTURE);

    /** Classe aninhada: o texto é usado por várias constantes e é inicializado antes delas. */
    private static final class Notes {
        static final String PASTURE = "Para o estabelecimento de pastagens, prever o cálculo da calagem para "
                + "incorporação na camada de 0 a 20 cm. Para pastagens já formadas, o cálculo da QC deverá ser "
                + "feito prevendo-se a incorporação natural na camada de 0 a 5 cm.";
    }

    private final String label;
    private final String group;
    /** mt: saturação por Al3+ máxima tolerada, %. */
    private final int maxAluminumSaturation;
    /** X: Ca+Mg exigido, cmolc/dm3. */
    private final BigDecimal requiredCalciumMagnesium;
    /** Ve: saturação por bases esperada, %. */
    private final int targetBaseSaturation;
    /** "Não utilizar mais de N t/ha de calcário por aplicação"; nulo quando o manual não limita. */
    private final BigDecimal maxDosePerApplicationTons;
    private final String note;

    LimingCrop(String label, String group, int maxAluminumSaturation, String requiredCalciumMagnesium,
            int targetBaseSaturation, String maxDosePerApplicationTons, String note) {
        this.label = label;
        this.group = group;
        this.maxAluminumSaturation = maxAluminumSaturation;
        this.requiredCalciumMagnesium = new BigDecimal(requiredCalciumMagnesium);
        this.targetBaseSaturation = targetBaseSaturation;
        this.maxDosePerApplicationTons = maxDosePerApplicationTons == null ? null
                : new BigDecimal(maxDosePerApplicationTons);
        this.note = note;
    }
}
