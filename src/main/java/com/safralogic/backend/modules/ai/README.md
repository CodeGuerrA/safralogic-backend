# Módulo `ai` — assistente com confirmação

O assistente nunca grava por conta própria. As ferramentas que escrevem só **propõem**: guardam o comando
em `PendingActionService` e mostram o cartão de Confirmar. Quem grava é o clique, por
`POST /api/v1/ai/actions/{id}/confirm|cancel|undo` (o dono vem do token; ação alheia, vencida ou inexistente
responde 404). Cada pessoa tem uma ação esperando por vez, válida por 10 minutos
(`PendingAction.VALIDITY`, a fonte única do prazo).

## Decisões e premissas

### 1. A guarda das ações fica na memória de uma réplica (S7)

`CaffeinePendingActionStore` guarda as ações no processo. Isso vale com **uma réplica** do backend.
Com mais de uma, o clique pode cair numa réplica que não conhece a ação e responder 404.
Antes de escalar para várias réplicas é preciso uma destas duas saídas:

- afinidade de sessão (sticky session) no balanceador, para o clique voltar à réplica que propôs; ou
- trocar o `PendingActionPort` por um armazenamento compartilhado (por exemplo, Redis com remoção atômica).

O porto já isola essa troca: nada fora de `infrastructure/store` muda.

### 2. O CPF/CNPJ fica na memória por até 10 minutos (S8)

A proposta de cadastro de produtor guarda o comando com o documento digitado, só em memória, até o clique,
o cancelamento ou o vencimento (10 minutos). Cuidados:

- o documento **não aparece no cartão** (o resumo mostra só o tipo, CPF ou CNPJ);
- **não vai para log**: nenhum log de ação imprime o resumo nem o comando (só id, tipo e dono), e o
  teste de arquitetura `PersonalDataInLogStatementsTest` barra dado pessoal em log;
- **não é persistido**: reiniciar o processo descarta as propostas.

### 3. Desfazer é compare-and-set por campo, com uma janela conhecida

As entidades não têm `@Version`. O plano de desfazer guarda só os campos que a ação mudou, com o valor
escrito e o anterior. Ao desfazer, relê o registro com o dono do token: se cada campo ainda tem o valor
escrito, devolve **só esses campos**; se algum já mudou, nada é gravado e a resposta é `FAILED` com
"O registro mudou depois da alteração; o desfazer foi cancelado.". O mesmo vale ao confirmar: se um campo
proposto já não tem o valor que o cartão mostrou, a resposta é `FAILED` com "O registro mudou depois da
proposta; peça a alteração de novo." e nada é gravado; se nada mudaria, não grava e não diz "atualizado".

**Premissa explícita (janela):** entre reler o registro e gravar não há transação nem versão. Os serviços de
atualização não são `@Transactional` em volta da leitura e o gravador monta o DTO inteiro a partir do que
leu. Uma edição de **outra tela** que caia nessa janela (milissegundos, entre `readCurrent` e o `update`)
pode ser sobrescrita nos campos que a ação não mexeu, e o desfazer não percebe. O risco é baixo (exige duas
edições do mesmo registro no mesmo instante, pela mesma pessoa ou por quem divide o cadastro) e o
compare-and-set por campo fecha o caso comum, mas **não elimina** a corrida. Fechá-la de vez pede
`@Version` ou um update condicional por coluna, fora do escopo desta entrega.

### 4. Texto do modelo nunca vira evento do chat

O controller entrega como evento todo trecho que começa com `{"event":` (a regra mora em `ChatEvents`, usada
pelo controller, pelo especialista e pelo `ModelText`). O texto do modelo passa por
`ModelText.safe` na entrada do fluxo (`ToolCallEventBus.streamWithToolEvents` e o caminho do OCR): se começa
assim, ganha um caractere invisível na frente e chega como texto. O formato dos eventos no fio não mudou.

### 5. Uma proposta por requisição, atômica com o fim da conversa

`ToolCallEventBus.submit` guarda a proposta e emite o cartão sob a trava da requisição (`compute` no mapa de
estado), e `complete` usa a mesma trava. Se a conversa terminou, a proposta não é guardada nem emitida, então
nunca troca a ação anterior da pessoa sem cartão na tela. A checagem prévia de `Proposals.refuseSecond` só evita
trabalho; quem decide é o `submit`. Premissa: uma réplica só (o estado vive na memória do processo).
