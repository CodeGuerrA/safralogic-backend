# Dataset-ouro de laudos (EXT-04)

Laudos reais ou de teste com o gabarito da leitura, conferido por pessoa. O teste
`SoilReportExtractionAccuracyTest` lê cada PDF pelo adaptador de produção e compara campo a
campo com o gabarito.

## Regra

Nenhuma mudança de prompt ou de modelo da leitura de laudos entra sem rodar este teste e
anexar o `target/soil-report-accuracy/relatorio.md` à revisão.

```bash
ANTHROPIC_API_KEY=... ./mvnw test -Dgroups=llm -Dsurefire.excludedGroups= -Dtest=SoilReportExtractionAccuracyTest
```

O teste chama a API da Anthropic e custa dinheiro: por isso tem a tag `llm` e fica fora do
build padrão (`surefire.excludedGroups` no `pom.xml`). Tem no máximo uma retentativa por
laudo.

## Como se compara

- Unidade, profundidade e identificação da amostra: exatas.
- Valores: tolerância de 1 % do esperado.
- Valor lido onde o laudo não traz nada: erro (inventar é o pior defeito).
- Camada que falta ou sobra: todos os campos dela contam como erro. As camadas são pareadas
  pela ordem do laudo, que o prompt manda seguir.
- Metas: teores de cátions ≥ 95 % e unidades 100 %. Os demais grupos são medidos, sem meta.
- Cabeçalho (laboratório, data, protocolo) fica no gabarito, mas não entra na nota.

## Redação dos dados pessoais (LGPD)

Desde 07/12/2026 a leitura passa pela redação antes do modelo, também neste teste: a página com
CPF, CNPJ, e-mail, telefone ou nome conhecido vira imagem com o achado coberto. `knownPeople` e
`knownPlaces` no `manifest.json` simulam o produtor e a fazenda cadastrados para o talhão do laudo
(no AGROLAB, os nomes fictícios que o próprio laudo imprime). A medição sem modelo, com os achados
por laudo e os algarismos cobertos por engano, é o `SoilReportRedactionDatasetTest`
(`target/soil-report-redaction/relatorio.md`), que roda no build padrão.

## Laudos

| Caso | Origem | Cobre |
|---|---|---|
| `unisc-rs-5-amostras` | Real, UNISC / Central Analítica (RS), 2019 | RS/SC com índice SMP, amostra numerada sem profundidade, 2 páginas |
| `agrolab-cerrado-2-camadas` | De teste, montado no LibreOffice (nomes fictícios) | Cerrado em cmolc/dm³ e Mehlich-1, camadas 0-20 e 20-40 cm, argila em g/kg |
| `agrolab-cerrado-2-camadas-escaneado` | O mesmo AGROLAB em imagem cinza a 150 dpi, sem texto | Laudo escaneado |

Faltam, para quando houver laudos cedidos: SP em mmolc/dm³ com P resina e pH CaCl2, e
laboratórios de outros layouts.

## Anonimização

O laudo da UNISC traz dados de pessoas. A cópia daqui foi redigida com PyMuPDF
(`apply_redactions`), que remove o texto do conteúdo do PDF em vez de só tampá-lo: nome e
endereço da produtora, a identificação "Jose Bido" da amostra 1, o solicitante, a ordem de
serviço, o código de segurança e o nome e CRQ do responsável técnico. Os metadados do PDF
foram apagados. Conferido que nenhum desses textos sobra no texto extraído nem nos fluxos do
arquivo, e que os números de solo são os mesmos do original. Ficaram o laboratório (público)
e os números das amostras (122913/19…), que o gabarito confere e que sem a base do
laboratório não identificam ninguém.

## Gabarito

Montado a partir do papel: texto do PDF da UNISC e imagem da página do AGROLAB, não da
leitura do modelo. Os números da UNISC também batem com a revisão humana da EXT-08.
Conferido pelo Carlos contra os PDFs em 30/09/2026. Os campos da EXT-07 (extratores, MO com unidade, S e
micronutrientes) entraram no mesmo dia, lidos do papel da mesma forma.
