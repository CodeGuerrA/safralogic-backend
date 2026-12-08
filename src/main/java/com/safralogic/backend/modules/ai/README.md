# Módulo `ai` — assistente com confirmação

O assistente nunca grava por conta própria. As ferramentas que escrevem só **propõem**: guardam o comando
em `PendingActionService` e mostram o cartão de Confirmar. Quem grava é o clique, por
`POST /api/v1/ai/actions/{id}/confirm|cancel|undo` (o dono vem do token; ação alheia, vencida ou inexistente
responde 404). Cada pessoa tem uma ação esperando por vez, válida por 10 minutos
(`PendingAction.VALIDITY`, a fonte única do prazo).

Toda decisão tomada num cartão (confirmar, descartar, desfazer e o "Descartar" da tarefa em espera) deixa uma nota
`[Cartão] …` na memória do especialista dono, pela `ConversationNotes`; o texto sai de `CardDecisionNote`. A nota
nomeia o cartão e diz que vale só para ele, e nunca leva o CPF/CNPJ digitado nem o texto de um erro.

## Decisões e premissas

### 1. A guarda das ações fica na memória de uma réplica (S7)

`CaffeinePendingActionStore` guarda as ações no processo. Isso vale com **uma réplica** do backend.
Com mais de uma, o clique pode cair numa réplica que não conhece a ação e responder 404.
Antes de escalar para várias réplicas é preciso uma destas duas saídas:

- afinidade de sessão (sticky session) no balanceador, para o clique voltar à réplica que propôs; ou
- trocar o `PendingActionPort` por um armazenamento compartilhado (por exemplo, Redis com remoção atômica).

O porto já isola essa troca: nada fora de `infrastructure/store` muda.

### 2. O CPF/CNPJ não passa pelo modelo (S8, LGPD)

O modelo (Anthropic, fora do Brasil) nunca recebe nem devolve o documento do produtor:

- a ferramenta `createProducer` não tem `document` nem `documentType`; a ação pendente declara
  `requiredInput = DOCUMENT` (`InputActionCommand`), e o evento `pending_action` leva `"requiredInput": "DOCUMENT"`
  para o cartão mostrar o campo;
- a pessoa digita o CPF/CNPJ no cartão e ele vai no corpo do confirmar (`{"document": "..."}`); faltou ou é
  inválido: 400 `INVALID_DOCUMENT` ("Informe um CPF ou CNPJ válido.") e a ação **continua esperando**. O dígito
  verificador é o do módulo de produtor (`DocumentNumberCheck`, os mesmos `@CPF`/`@CNPJ` do cadastro pela tela);
- defesa em profundidade: o `DocumentMaskingAdvisor` troca CPF/CNPJ válidos da mensagem da pessoa por
  `[documento omitido]` antes do modelo e antes da memória da conversa (ordem menor que a do `SessionTurnAdvisor`);
  a exceção é o celular que também passa no dígito do CPF (~1% dos números): fica só com DDD em uso + 9, palavra de
  telefone ("WhatsApp", "celular", "telefone", "zap", "fone") no trecho sem dígitos logo antes e nenhum "CPF", "CNPJ"
  ou "documento" nesse trecho; na dúvida, cobre;
- o número digitado **não vai para log** nem para o resumo do cartão, e **não é persistido** em claro (o produtor
  guarda o hash HMAC).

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

### 6. A memória da conversa tem teto e vive na memória do processo

A conversa de cada pessoa fica na session memory do Spring AI (`ConversationSessionConfig`), em memória.

- **Os eventos podem sumir, por decisão.** A documentação da session memory garante que o log só recebe
  eventos. O `BoundedSessionRepository` quebra isso de propósito: ao chegar em 400 eventos (10 vezes a janela de
  40 eventos que volta ao prompt), saem os mais antigos e ficam cerca de 200, cortando num começo de turno do
  usuário, para nenhuma troca ficar sem a pergunta (um "sim" de confirmação continua com o histórico). A conversa
  mantém o id, a data de criação (a vida máxima de 8 horas não recomeça) e os metadados. Sem o teto, o log de
  quem não para de conversar cresceria sem limite. O mesmo repositório limita a 5.000 conversas (sai a menos
  usada) e, com o `IdleExpirationSessionRepository`, a conversa vence em 30 minutos sem uso e em 8 horas de vida,
  o que o Caffeine de antes já fazia.
- **O log guarda também a troca com as ferramentas.** O advisor remonta a partir dele o prompt de cada volta do
  laço de ferramentas; sem o pedido de ferramenta no log, o resultado ia sozinho e a Anthropic recusava com 400
  (27/11/2026). A janela é de 40 eventos e o `lastN` nunca corta um turno ao meio.
- **Premissa explícita (uma réplica):** a conversa vive na memória do processo. Reiniciar descarta tudo, e com mais
  de uma réplica cada uma tem a sua, então o assistente pode "esquecer" o que foi dito se o pedido cair em outra.
  É a mesma premissa da decisão 1 (e igual ao que o Caffeine fazia); a saída para várias réplicas é um
  `SessionRepository` compartilhado.
