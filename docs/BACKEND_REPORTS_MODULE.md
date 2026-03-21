# Backend — Módulo de Relatórios

## Contexto

O frontend gera PDFs **client-side** (jsPDF) e envia o arquivo como base64 para o backend armazenar. O backend precisa:
1. Receber o PDF em base64, salvar no MinIO, armazenar a referência.
2. Persistir os metadados do relatório.
3. Registrar o histórico de envios (canal, destinatário, status).

---

## Endpoints esperados pelo frontend

> Prefixo: `/api/v1`

### Relatórios

| Método | Rota                      | Descrição                                        |
|--------|---------------------------|--------------------------------------------------|
| GET    | `/reports`                | Lista todos os relatórios do usuário autenticado |
| GET    | `/reports/{id}`           | Busca relatório por ID                           |
| POST   | `/reports`                | Cria relatório (recebe metadados + base64 do PDF)|
| PUT    | `/reports/{id}`           | Atualiza metadados do relatório                  |
| DELETE | `/reports/{id}`           | Remove relatório (cascade: deleta envios)        |

### Histórico de Envios

| Método | Rota                                | Descrição                                |
|--------|-------------------------------------|------------------------------------------|
| GET    | `/report_sends`                     | Lista todos os envios do usuário         |
| GET    | `/reports/{reportId}/report_sends`  | Lista envios de um relatório específico  |
| POST   | `/reports/{reportId}/report_sends`  | Registra um envio realizado              |

---

## Payloads

### POST /reports — corpo da requisição

```json
{
  "type": "visit",
  "fieldId": 1,
  "propertyId": 1,
  "producerId": 1,
  "cycleId": 1,
  "periodStart": "2026-02-01",
  "periodEnd": "2026-02-15",
  "generatedBy": "Ricardo Silva",
  "createdAt": "2026-02-15T14:20:00.000Z",
  "fileName": "relatorio-visit-th-01-20260215.pdf",
  "fileData": "data:application/pdf;base64,JVBERi0xLjQ...",
  "summary": {
    "visits": 2,
    "operations": 1,
    "note": "Observação adicional do relatório"
  }
}
```

**`fileData`**: o frontend envia o PDF completo como Data URI (`data:application/pdf;base64,...`).
O backend deve extrair o base64, fazer upload no MinIO e armazenar o `objectKey` retornado.
Na resposta, `fileData` deve conter o base64 novamente (para download direto pelo frontend via `a.href = fileData`).

Opções de implementação para `fileData`:

- **Opção A (recomendada):** salvar no MinIO → guardar `objectKey` no banco → no GET, servir o binário via proxy (`/api/v1/reports/{id}/file`) ou gerar URL temporária.
- **Opção B (mais simples, menos escalável):** salvar base64 como TEXT/CLOB no banco → devolver exatamente como recebido. Funciona para volumes pequenos.

### POST /reports/{reportId}/report_sends — corpo da requisição

```json
{
  "reportType": "visit",
  "fieldId": 1,
  "propertyId": 1,
  "cycleId": 1,
  "recipient": "(66) 99999-1234",
  "channel": "whatsapp",
  "status": "enviado",
  "message": "Segue o relatório técnico.",
  "subject": "Relatório de Visita Técnica - TH-01",
  "sentBy": "Ricardo Silva",
  "sentAt": "2026-02-15T14:30:00.000Z"
}
```

---

## Entidade Report — campos

| Campo        | Tipo         | Observações                                      |
|--------------|--------------|--------------------------------------------------|
| id           | Long         | PK                                               |
| usuarioId    | String       | FK para o usuário autenticado (Keycloak subject) |
| type         | Enum/String  | `visit`, `management`, `full-season`             |
| fieldId      | Long         | FK talhão                                        |
| propertyId   | Long         | FK fazenda                                       |
| producerId   | Long         | FK produtor                                      |
| cycleId      | Long         | FK ciclo (nullable)                              |
| periodStart  | LocalDate    | Nullable                                         |
| periodEnd    | LocalDate    | Nullable                                         |
| generatedBy  | String       | Nome do agrônomo que gerou                       |
| createdAt    | Instant      | Data/hora de geração                             |
| fileName     | String       | Nome do arquivo PDF                              |
| fileObjectKey| String       | Chave do objeto no MinIO (uso interno)           |
| summaryVisits| Integer      | Contagem de visitas inclusas                     |
| summaryOps   | Integer      | Contagem de manejos inclusos                     |
| summaryNote  | String       | Observação adicional (nullable)                  |

> `summary` no JSON de entrada/saída é um objeto aninhado `{ visits, operations, note }`.
> No banco, mapeie como campos planos ou `@Embeddable`.

## Entidade ReportSend — campos

| Campo       | Tipo      | Observações                                      |
|-------------|-----------|--------------------------------------------------|
| id          | Long      | PK                                               |
| reportId    | Long      | FK para Report                                   |
| usuarioId   | String    | FK para o usuário autenticado                    |
| reportType  | String    | Cópia denormalizada do tipo do relatório         |
| fieldId     | Long      | Cópia denormalizada                              |
| propertyId  | Long      | Cópia denormalizada                              |
| cycleId     | Long      | Nullable                                         |
| recipient   | String    | Telefone ou e-mail do destinatário               |
| channel     | Enum      | `whatsapp`, `email`                              |
| status      | String    | `enviado`, `falha`                               |
| message     | String    | Corpo da mensagem enviada                        |
| subject     | String    | Assunto (usado no e-mail)                        |
| sentBy      | String    | Nome do agrônomo que enviou                      |
| sentAt      | Instant   | Data/hora do envio                               |

---

## Cascade

- `DELETE /reports/{id}` → deve deletar todos os `ReportSend` associados.
- `DELETE` de um talhão (já existe no backend) → deve deletar os `Report` do talhão e, em cascata, os `ReportSend`.

---

## Filtros — GET /reports

O frontend filtra client-side, mas para consistência e escala, implemente como query params opcionais:

| Param        | Tipo   | Descrição              |
|--------------|--------|------------------------|
| fieldId      | Long   | Filtra por talhão      |
| propertyId   | Long   | Filtra por fazenda     |
| cycleId      | Long   | Filtra por ciclo/safra |
| type         | String | Filtra por tipo        |

---

## Estrutura de pacotes sugerida

```
modules/report/
  api/
    controller/
      ReportController.java
    dto/
      request/
        CreateReportRequest.java    — inclui fileData como String
        CreateReportSendRequest.java
      response/
        ReportResponse.java         — inclui fileData ou URL
        ReportSendResponse.java
  application/
    facade/
      ReportModuleFacade.java
      ReportModuleFacadeImpl.java
    service/
      CreateReportService.java      — extrai base64, faz upload MinIO, persiste
      ListReportsService.java
      FindReportService.java
      DeleteReportService.java
      CreateReportSendService.java
      ListReportSendsService.java
  domain/
    dto/
      CreateReportDomainRequest.java
      CreateReportSendDomainRequest.java
    entity/
      Report.java
      ReportSend.java
    port/
      ReportFindPort.java
      ReportSavePort.java
      ReportDeletePort.java
      ReportSendSavePort.java
      ReportSendFindPort.java
    enums/
      ReportType.java               — VISIT, MANAGEMENT, FULL_SEASON
      SendChannel.java              — WHATSAPP, EMAIL
  infrastructure/
    adapter/
      ReportJpaAdapter.java
      ReportSendJpaAdapter.java
    repository/
      ReportRepository.java
      ReportSendRepository.java
```

---

## Observações importantes

### fileData — estratégia recomendada

O frontend usa `r.fileData` diretamente como `href` para download:
```js
var a = document.createElement('a');
a.href = r.fileData;       // precisa ser base64 data URI ou URL pública
a.download = r.fileName;
```

**Mais simples para começar:** no `POST /reports`, o backend salva o `fileData` (base64) no MinIO como arquivo binário e no `GET /reports` devolve o base64 novamente (lido do MinIO). Isso mantém compatibilidade total com o frontend sem nenhuma mudança no JS.

**Alternativamente:** devolva o objeto key e adapte o frontend para chamar `/api/v1/reports/{id}/file` — mas isso exige mudança no JS.

### IDs — String vs Long

O frontend mock usa IDs como string (`"1"`, `"v1"`). O backend usa `Long`. Garantir que a serialização JSON mapeie corretamente (`@JsonSerialize` ou config global).

### Segurança

Todos os endpoints devem filtrar por `usuarioId` do JWT — um usuário não deve ver relatórios de outro. O campo `usuarioId` não vem no payload, é extraído do `jwt.getSubject()` no controller.
