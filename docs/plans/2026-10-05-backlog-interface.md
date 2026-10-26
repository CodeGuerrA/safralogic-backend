# Backlog — Interface: barra lateral, responsividade e modais

> Cards prontos para o Trello, no formato do backlog de 17/09: **Por quê**, **Critérios de aceite** (checklist), **Âncoras no código**, **Tamanho** (P ≈ meio dia · M ≈ 1-2 dias · G ≈ 3-5 dias), **Depende de** e **Etiquetas**.
> Data: 2026-10-05. Código lido na `main` do frontend (`6573a51`).

## O que existe hoje

| Área | Estado observado |
|---|---|
| Barra lateral | `Sidebar.tsx`: 6 itens (Agendamento, Produtores, Fazendas, Talhões, Biblioteca Agrícola, Documentação e Relatórios), recolhe para 76 px e vira gaveta no celular. Recolhida, o nome do item só aparece no `title` do navegador (não aparece no foco pelo teclado). Configurações saiu do menu e fica no menu do usuário. O cabeçalho mostra "Módulo N" acima do título da tela. |
| Responsividade | Não há suíte Playwright no frontend; os testes são só Vitest (`npm test`). Nenhuma tela foi conferida nas 9 larguras. |
| Modais | 14 diálogos; 9 de cadastro e edição: `ProdutorFormDialog`, `FazendaFormDialog`, `LocalizacaoDialog`, `TalhaoFormDialog`, `OperacaoFormDialog`, `VisitaFormDialog`, `ItemBibliotecaFormDialog`, `UploadAnaliseSoloDialog`, `EnviarRelatorioDialog`. |

## Regras que valem para os três cards (colar na descrição do quadro)

- Toda mudança visual segue o protocolo de design: no mínimo 5 referências por tipo de tela, print de cada uma (1440 e 390 px), DNA extraído com `design-dna`, desenho com `impeccable`, `ui-ux-pro-max` e `frontend-design`.
- Antes de aplicar: fluxograma, antes e depois (1440 e 390 px) e quadro das referências numa mensagem só; aplica só depois do sim. Uma tela por vez.
- Nenhum dos 22 antipadrões de app amador; piso AA de acessibilidade (contraste 4,5:1, foco visível, rótulo em todo campo, teclado na ordem visual, cor nunca sozinha).
- Conferido na stack real com login, nunca no modo demo.

---

### UI-01 · Melhorar a barra lateral

**Por quê:** é o elemento que aparece em todas as telas. Hoje os itens têm o mesmo peso, sem grupo; recolhida, o agrônomo depende do `title` do navegador para saber o que é cada ícone; e o "Módulo N" no cabeçalho é numeração interna que não ajuda quem usa.

**Critérios de aceite**
- [ ] Pesquisa de no mínimo 5 barras laterais de sistemas de gestão agrícola e de SaaS operacional (inclusive brasileiros), com print e DNA de cada uma.
- [ ] Itens agrupados pela jornada do agrônomo (rotina, cadastro, técnico, documentos) ou justificativa registrada para manter a lista simples.
- [ ] Recolhida: o nome do item aparece num tooltip acessível também no foco pelo teclado, não só no `title`.
- [ ] Estado recolhido ou expandido lembrado entre sessões (`preferencias.ts`).
- [ ] Gaveta do celular: fecha com Esc, com toque fora e ao navegar; foco preso dentro enquanto aberta; alvos de toque com pelo menos 44 px.
- [ ] Decidir o "Módulo N" do cabeçalho (sai ou vira algo útil, como o caminho da tela).
- [ ] Antes e depois aprovados por Carlos.

**Âncoras:** `src/components/layout/Sidebar.tsx`, `AppShell.tsx`, `navegacao.ts`, `src/features/configuracoes/preferencias.ts`.
**Tamanho:** M · **Depende de:** — · **Etiquetas:** interface, navegação, acessibilidade

---

### UI-02 · Responsividade de todas as telas

**Por quê:** o agrônomo usa o sistema no campo, pelo celular, e no escritório, no notebook. Nenhuma tela foi conferida largura por largura, e não existe teste que impeça uma mudança de quebrar o layout.

**Critérios de aceite**
- [ ] Suíte Playwright criada no frontend (`npm run test:e2e`), com login por variável de ambiente (senha nunca no código).
- [ ] Teste por tela nas larguras 320, 375, 390, 430, 768, 1024, 1280, 1440 e 1920 px, conferindo: sem rolagem horizontal da página; nenhum elemento passando da borda; texto sem sobreposição nem corte; barra fixa sem cobrir conteúdo; alvos de toque com pelo menos 44 px abaixo de 1024 px.
- [ ] Telas cobertas: login, recuperar, redefinir e definir senha; agendamento (mês e semana); produtores, fazendas e talhões (lista e detalhe); calculadora; histórico de cálculos; revisão do laudo; biblioteca; relatórios; perfil; configurações.
- [ ] Relatório inicial largura por largura com as falhas encontradas, antes de corrigir.
- [ ] Correções aplicadas uma tela por vez, com antes e depois aprovado; a suíte toda verde no fim.
- [ ] Tabelas largas: decisão por tela (rolagem dentro da tabela, colunas que somem ou lista em cartões no celular).

**Âncoras:** `src/pages/*.tsx` (18 telas), `src/components/layout/AppShell.tsx`, `package.json` (script novo).
**Tamanho:** G · **Depende de:** UI-01 (a barra lateral muda a área útil de todas as telas) · **Etiquetas:** interface, responsividade, testes

---

### UI-03 · Modais de cadastro e edição mais intuitivos

**Por quê:** cadastro e edição são o trabalho do dia a dia: produtor, fazenda, talhão, operação, visita. Os 9 modais foram feitos em momentos diferentes e precisam ser conferidos juntos quanto a ordem dos campos, mensagens de erro, obrigatórios e comportamento no celular.

**Critérios de aceite**
- [ ] Inventário dos 9 modais: campos, obrigatórios, validação, botões e comportamento no celular, com print de cada um.
- [ ] Pesquisa de no mínimo 5 referências de formulário de cadastro em modal (sistemas agrícolas e SaaS), com print e DNA.
- [ ] Padrão único para todos: título que diz a ação ("Novo talhão", "Editar talhão"), campos na ordem em que o agrônomo tem a informação, obrigatórios marcados, ajuda curta só onde precisa.
- [ ] Erro embaixo do campo, ao sair do campo, com o que fazer para corrigir; no envio com erro, o foco vai para o primeiro campo inválido.
- [ ] Um botão principal que diz o que faz ("Salvar talhão"), carregando durante o envio, e confirmação ao fechar com alterações não salvas.
- [ ] Celular: modal vira tela cheia ou folha inferior, teclado certo por campo (`inputMode`), nada escondido atrás do teclado.
- [ ] Cada modal com antes e depois aprovado, um por vez.

**Âncoras:** `src/features/produtores/ProdutorFormDialog.tsx`, `src/features/fazendas/FazendaFormDialog.tsx`, `src/features/fazendas/LocalizacaoDialog.tsx`, `src/features/talhoes/TalhaoFormDialog.tsx`, `src/features/talhoes/UploadAnaliseSoloDialog.tsx`, `src/features/operacoes/OperacaoFormDialog.tsx`, `src/features/visitas/VisitaFormDialog.tsx`, `src/features/biblioteca/ItemBibliotecaFormDialog.tsx`, `src/features/relatorios/EnviarRelatorioDialog.tsx`, `src/components/ui/dialog.tsx`.
**Tamanho:** G · **Depende de:** UI-02 (a suíte de responsividade cobre os modais) · **Etiquetas:** interface, formulários, acessibilidade

---

### UI-04 · Redesenho completo: empresarial, intuitivo e moderno para usuário leigo

**Por quê:** o visual atual veio da tradução do sistema antigo em Bootstrap. Os tokens de `src/index.css` são as paletas padrão do Tailwind (emerald e slate, um raio único de 10 px), a "cara de kit" do antipadrão 13. O sistema também não tem identidade registrada (`PRODUCT.md` e `DESIGN.md` não existem). O público inclui produtor e técnico sem familiaridade com software: a tela precisa dizer o que fazer sem treinamento.

**Critérios de aceite**
- [ ] `PRODUCT.md` com o público (agrônomo, técnico, produtor leigo), o uso real (campo pelo celular, escritório pelo notebook) e o tom empresarial.
- [ ] Pesquisa de no mínimo 5 referências por tipo de tela (lista, ficha, formulário, documento e painel) em sistemas de gestão agrícola e ERPs empresariais, inclusive brasileiros, com print 1440 e 390 px e DNA de cada uma.
- [ ] Identidade nova pelo `genjutsu:paint`: `MASTER.md` com tokens de cor (neutros tingidos, cor da marca com função), tipografia, escala de espaçamento e raio por tipo de elemento; `DESIGN.md` registrado no fim.
- [ ] Para usuário leigo: uma ação principal por tela, rótulos com as palavras do agrônomo (sem jargão técnico do sistema), estados vazio, carregando e erro dizendo o próximo passo, e confirmação clara depois de salvar.
- [ ] Protótipo em rota separada (`.../prototipo`) até o aval de Carlos; aplicado depois tela por tela, com fluxograma, antes e depois e quadro das referências em cada uma.
- [ ] Nenhum dos 22 antipadrões; piso AA de acessibilidade; suíte de responsividade (UI-02) verde nas 9 larguras.

**Âncoras:** `src/index.css` (tokens), `src/components/ui/*` (componentes base), `src/components/layout/*` (casca), `src/pages/*.tsx`.
**Tamanho:** G (dividir por tela ao aplicar) · **Depende de:** — · **Etiquetas:** interface, design, identidade visual

> **Ordem sugerida:** o UI-04 define os tokens e componentes que os outros cards usam. Fazendo o UI-04 primeiro, a barra lateral (UI-01) e os modais (UI-03) já nascem no visual novo, sem retrabalho; a suíte do UI-02 pode começar em paralelo, porque testa layout e não aparência.
