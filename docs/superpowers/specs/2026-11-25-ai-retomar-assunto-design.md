# Retomar o assunto anterior no chat da IA

Data: 25/11/2026. Parte 1 de 3 do pedido do Carlos sobre o assistente (as outras duas: saída do chat organizada e detalhada; cálculos e outras funções manuais como ferramentas da IA). Cada parte tem desenho e plano próprios.

## Intenção

O técnico está no meio de uma tarefa com a IA (cadastrar um talhão, agendar uma operação, marcar uma visita), lembra de outra coisa e pergunta no meio. Hoje a tarefa pela metade se perde: o roteador troca o fluxo e, se a conversa passar de 20 mensagens, o que ele já tinha informado sai da memória. Carlos quer poder mudar de assunto **na mesma conversa** e voltar ao anterior, como num chat de IA moderno (ChatGPT, Claude desktop), sem repetir o que já disse.

## Como funciona hoje (fatos do código)

- `AiService.classifyAndRoute` lê o fluxo do usuário (`FlowStateService.getFlow`), o `RouterWorker` escolhe a rota e `answer()` grava o fluxo do especialista escolhido (`setFlow`), sobrescrevendo o anterior (`AiService.java`, linhas 81 a 121).
- Há um fluxo só por usuário: `FlowStateService` guarda `Cache<String, FlowState>` por userId, 30 min (`FlowStateService.java`).
- Os especialistas de ferramenta dividem a memória do userId (`Specialist.conversationId` padrão), numa janela de 20 mensagens (`AiConfig`, `maxMessages(20)`), em Caffeine por 30 min (`CaffeineChatMemoryRepository`).
- Os cadastros terminam o fluxo quando o cartão de Confirmar é montado (`clearFlow` em `FieldTools`, `FarmTools`, `ProducerTools`). As listagens não terminam o fluxo, então "fluxo ativo" sozinho não quer dizer "tarefa pela metade".
- O roteador recebe só "Current Flow" e a mensagem (`RouterWorker.classify`).

## Pesquisa (tríade)

- Spring AI, documentação de chat memory (Context7, `/spring-projects/spring-ai`): a memória é separada só pelo `conversationId`; o `JdbcChatMemoryRepository` descarta mensagens de ferramenta; `ChatMemory` só é depreciada a partir da 2.1. O projeto usa Spring AI 1.1.3 (`pom.xml`, linha 31). Saída estruturada com `.call().entity(Record.class)`.
- Mercado: o padrão "guardar o estado, atender o desvio, retomar" aparece no IBM watsonx Assistant (digressões com volta ao ponto) e no Kore.ai (tarefa em espera, retomada com confirmação). A Alexa avisa que, se o sistema não guardar o contexto, os dados já coletados somem na volta. O AI UX Playground pede estado interrompido visível e a escolha de retomar com a pessoa. Um estudo do ICLR 2026 (arXiv 2605.09268) mostra que o modelo muitas vezes não percebe a troca de assunto, então a tarefa não pode depender da memória do modelo.

## Metas

1. Ao mudar de assunto no meio de uma tarefa, a tarefa fica em espera com o que já foi informado.
2. Depois da resposta ao novo assunto, aparece um cartão: "Você estava cadastrando o talhão Boa Vista. Faltam: área e cultura." com **Retomar** e **Descartar**.
3. Retomar continua de onde parou e pede só o que falta, mesmo que o desvio tenha passado de 20 mensagens.
4. Escrever "volta para o talhão" também retoma, sem precisar clicar.

## Fora do escopo

- Várias conversas na barra lateral e histórico guardado no banco (Carlos escolheu a mesma conversa).
- Mais de uma tarefa em espera ao mesmo tempo.
- Migrar para a session memory do Spring AI 2.x. Carlos liberou a migração se ela for melhor (25/11/2026). Os fatos dizem que não é para agora: o Spring AI 2.x exige Spring Boot 4 e Spring Framework 7 (README do spring-ai, via Context7), e o projeto está no Boot 3.5.8 (`pom.xml`, linha 8). Seria subir o backend inteiro, todos os módulos. A session memory só entra no núcleo na 2.1, que ainda está em RC. A tarefa em espera fica atrás de uma porta própria, então a migração futura troca só o adaptador. A migração vira projeto separado quando a 2.1 sair em versão final.
- Retomar o cálculo que ainda não existe como ferramenta: entra quando a parte 3 criar essas ferramentas, pelo mesmo mecanismo.

## Antimetas (falha mesmo funcionando)

- Cartão de retomar depois de uma simples consulta ou listagem já respondida.
- Retomar e a IA pedir de novo o que a pessoa já tinha dito.
- A IA salvar algo sozinha ao retomar: continua valendo o cartão de Confirmar.
- Tarefa de um usuário aparecer para outro.

## Abordagens consideradas

1. **Uma tarefa em espera guardada pelo sistema (escolhida).** Na troca de assunto, o servidor guarda o retrato da tarefa (fluxo, o que já foi informado, o que falta) e oferece retomar. Funciona além das 20 mensagens e não depende do modelo perceber a troca. Custo: mexe no roteador, no `AiService` e no chat do front.
2. **Só instruir a IA a lembrar.** Barato, mas falha justamente no caso pedido: janela de 20 mensagens e o modelo que não percebe a troca (estudo acima).
3. **Pilha com várias tarefas em espera.** Confusa para quem usa e mais cara, sem caso real agora; o Kore.ai segura uma e retoma quando a outra termina.

Escolha: a 1, a recomendada pela tríade (Carlos, 25/11/2026: "siga o recomendado pela pesquisa da tríade sempre").

## Desenho

### Quando a tarefa vai para a espera

Na mensagem em que o roteador escolhe uma rota **diferente** da rota do fluxo ativo, e o fluxo ativo é de tarefa com coleta (`REGISTRATION_ACTIVE`, `FARM_ACTIVE`, `FIELD_ACTIVE`, `OPERATION_ACTIVE`, `VISIT_ACTIVE`, `SOIL_ANALYSIS_ACTIVE`), o servidor faz uma chamada curta ao modelo com saída estruturada. Ela lê as mensagens recentes da memória do usuário e devolve:

```
pending: boolean        // ficou algo pela metade?
title: String           // "cadastro do talhão Boa Vista"
collected: List<Item>   // rótulo e valor do que já foi informado
missing: List<String>   // rótulos do que falta: só os obrigatórios; opcional que a pessoa pulou não volta
```

Se `pending` for falso, nada fica em espera (resolve a antimeta da listagem). Se a chamada falhar ou demorar além do limite, nada fica em espera e o chat segue como hoje (falha segura). A chamada só acontece na troca de assunto, nunca em toda mensagem.

### Também na recusa, e o que não suspende

- **Recusa do especialista:** quando o especialista diz que o pedido não é dele, o `handOff` limpa o fluxo e classifica de novo (`AiService.java`, linhas 97 a 107). Esse é o caminho mais comum da troca de assunto, então o retrato é tirado **antes** desse `clearFlow`, pela mesma regra.
- **Anexo:** o anexo vai direto ao leitor sem tocar no fluxo (`AiService.java`, linhas 67 a 71). A tarefa continua ativa, e nada vai para a espera.
- **Cartão de Confirmar aberto:** se há proposta pendente do usuário (`PendingActionPort`), a coleta já terminou e o próprio cartão é o ponto de volta. Nada vai para a espera. O servidor confere isso, sem deixar a decisão para o modelo.

### Onde fica guardada

Em memória (Caffeine), por userId do JWT, uma tarefa por usuário, com a mesma validade de 30 min da memória do chat. Uma nova tarefa em espera substitui a anterior. Nenhum identificador vem do cliente.

### O cartão

No fim da resposta ao novo assunto, o servidor manda um evento do chat (prefixo `{"event":` de `ChatEvents`), por exemplo `{"event":"suspended_task","title":...,"missing":[...]}`. O front mostra o cartão com o título, o que já foi informado (rótulo e valor, um por linha), o que falta e os botões **Retomar** e **Descartar**, ambos com forma de botão e a mesma largura (antipadrões 26 e 27). O cartão é passageiro: não vai para o histórico do navegador (`localStorage`), porque pode trazer CPF ou CNPJ do cadastro de produtor (LGPD). O cartão continua aparecendo no fim das respostas seguintes enquanto a tarefa estiver em espera e some quando ela é retomada, descartada ou expira.

### Retomar e descartar

- **Retomar (botão):** o servidor restaura o fluxo da tarefa e chama o especialista dela com uma mensagem de sistema que traz o que já foi informado e o que falta. O especialista pede só o que falta, no formato de coleta que já usa. A tarefa sai da espera.
- **Retomar (texto):** o roteador passa a receber também "Suspended Task: <fluxo>"; se a mensagem pede para voltar a ela, ele escolhe a rota da tarefa e o servidor faz o mesmo que o botão.
- **Retomar com outra coleta pela metade:** a tarefa atual passa pelo mesmo retrato e vai para a espera no lugar da retomada (troca). Continua havendo uma só.
- **Pedido novo do mesmo tipo** ("cadastre outro talhão"): é tarefa nova. O roteador só retoma com um sinal próprio de retomada, separado das rotas; a tarefa em espera fica até expirar ou ser trocada.
- **Tarefa que já não existe** (expirou ou o servidor reiniciou): retomar responde "Essa tarefa expirou. Me diga de novo o que quer cadastrar." e o cartão some.
- **Descartar:** apaga a tarefa em espera; o chat responde com uma linha curta.
- Retomar nunca salva nada: o fim continua sendo o cartão de Confirmar de hoje.

### Peças (proposta; os nomes finais são do construtor)

- Aplicação: um serviço de tarefa em espera (suspender, ler, retomar, descartar), chamado pelo `AiService` na troca de rota.
- Portas: uma para tirar o retrato da tarefa (o adaptador usa o `ChatClient` do roteador ou um dedicado), outra para guardar.
- Infraestrutura: o adaptador do retrato e o armazenamento em Caffeine.
- API: a ação de retomar e a de descartar (um endpoint em `AiController` ou um campo no `ChatRequest`; o retomar precisa responder em stream, como o chat).
- Front (`src/features/assistente`, a partir do main do front): tipo do evento, cartão novo e as duas ações no `useAcoesAssistente`.
- Padrão avaliado: Memento (guardar o estado de uma tarefa para restaurar depois sem expor como o especialista a conduz). Os outros da lista do vault não têm variação concreta aqui.

## Restrições

- Backend em inglês técnico; front com nomes em português (exceção registrada na memória do projeto).
- Injeção por construtor, sem `@Autowired`.
- Leitura nova vai para uma fachada de consulta, não para as fachadas largas.
- Sem dado pessoal no log: o retrato pode ter CPF/CNPJ do cadastro de produtor, então ele não vai para o log (mesma regra do roteador, `AiService.java`, linha 85).
- Tela nova passa pelo protocolo de design global: referências, antes e depois em 1440 e 390, 9 larguras, piso AA.
- TDD: testes do serviço (suspender só com `pending`, substituir, expirar, falha segura), do roteador com tarefa em espera e do cartão no front.

## Deixado para o construtor

- O nome das classes, do evento e dos campos, dentro das regras acima.
- O limite de tempo da chamada do retrato.
- Se o retrato usa o mesmo `ChatClient` do roteador ou um novo.
- Quantas mensagens recentes entram no retrato.

## Decisões tomadas na checagem do construtor (25/11/2026)

Um revisor leu o desenho como quem vai construir. As respostas abaixo são decisões técnicas minhas, sustentadas pelo código e pela pesquisa; Carlos pode corrigir qualquer uma:

1. Retomar tem sinal próprio no roteador, separado das rotas; pedido novo do mesmo tipo é tarefa nova.
2. A espera também vale na recusa do especialista; anexo não suspende.
3. Retomar com outra coleta pela metade troca as duas.
4. Cartão de Confirmar aberto não é tarefa pela metade.
5. O cartão de retomar é passageiro, e retomar tarefa expirada responde com o que fazer.
6. "Faltam" lista só os obrigatórios.
7. O front parte do main.
