# clanmanager-api

API local de gestão de clã: coleta os dados do jogo, guarda o histórico e faz backup. Roda só no seu computador,
sem login.

Este material não é oficial e não é endossado pela Supercell. Para mais informações, consulte a
[Política de Conteúdo de Fãs da Supercell](https://www.supercell.com/fan-content-policy).

## Como rodar

1. Copie `.env.example` para `.env` e preencha a chave da API e a tag do clã.
2. Na primeira vez, e depois de cada mudança no código ou no `.env`:

   ```
   docker compose up -d --build
   ```

3. No dia a dia, use ▶ e ⏹ no grupo `clanmanager` do Docker Desktop.

O app abre em `http://localhost:8090`. O compose também monta o `clanmanager-web`, que precisa estar na pasta ao lado.

## Coleta

Só acontece com o app ligado: ao iniciar, a cada 10 minutos com guerra ou raide e a cada hora sem.

- **Raides:** a API só lista os participantes da raide mais recente. Ligue o app entre segunda e sexta.
- **Jogos do Clã:** os pontos são a diferença do total do perfil. Ligue o app antes do início e depois do fim.
- **Erro de IP:** o IP da internet mudou. Crie outra chave no portal, atualize o `.env` e rode o passo 2.

## Backup

Um por dia na pasta `BACKUP_DIR` do `.env`, com os 30 mais recentes. Para ir ao Google Drive, instale o Google Drive
para computador, escolha uma pasta comum do Windows em "Meu computador" para sincronizar e aponte `BACKUP_DIR` para
ela. Não use a unidade virtual do Drive (`G:`): o Docker pode não enxergá-la.

Para restaurar (substitui os dados atuais):

```
docker compose stop api
docker compose exec backup pg_restore --clean --if-exists --no-owner -d clanmanager /backups/clanmanager-AAAA-MM-DD.dump
docker compose start api
```

## Testes

`mvn test`, com o Docker aberto (os testes sobem um Postgres próprio).
