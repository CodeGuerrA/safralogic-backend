-- Talhão: ponto no mapa (latitude e longitude, WGS 84), de onde o módulo ndvi lê o vigor da lavoura.
--
-- Por que existe: o satélite lê um pixel do Sentinel-2 (10 m) no ponto marcado. Sem ponto, o talhão
-- responde "marque o ponto no mapa" e nenhuma consulta sai.
--
-- O ddl-auto=update já cria estas colunas ao subir o backend. O script documenta a mudança e permite
-- aplicá-la antes, com o tempo de espera de bloqueio limitado. NÃO foi executado em nenhum banco.
--
-- Tipo: double precision guarda graus decimais com folga para ~1 cm (PostgreSQL 17, "8.1.3 Floating-Point
-- Types": https://www.postgresql.org/docs/17/datatype-numeric.html).
--
-- Bloqueio: ADD COLUMN anulável e sem DEFAULT não reescreve a tabela; os talhões existentes ficam com NULL,
-- que quer dizer "ponto não marcado" (PostgreSQL 17, ALTER TABLE, "Notes":
-- https://www.postgresql.org/docs/17/sql-altertable.html). O lock_timeout faz o comando desistir em vez de
-- enfileirar as leituras atrás de uma transação longa; se desistir, rode de novo.
--
-- Sem CHECK: a faixa (-90..90 e -180..180) e "as duas juntas" são invariantes de Field.updateLocation e do DTO.

SET lock_timeout = '3s';

ALTER TABLE fields ADD COLUMN IF NOT EXISTS latitude double precision;
ALTER TABLE fields ADD COLUMN IF NOT EXISTS longitude double precision;
