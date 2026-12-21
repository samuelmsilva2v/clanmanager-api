#!/bin/sh
# Um backup por dia enquanto o app estiver ligado; guarda os 30 mais recentes.
cd /backups || exit 1
while true; do
  arquivo="clanmanager-$(date +%F).dump"
  if [ -s "$arquivo" ]; then
    sleep 3600
    continue
  fi
  # Banco vazio (recem-criado ou perdido) nao vira backup, para nao empurrar os bons para fora dos 30.
  if [ "$(psql -tAc 'select exists (select 1 from coleta where sucesso)' 2>/dev/null)" != "t" ]; then
    sleep 15
    continue
  fi
  if pg_dump -Fc -f "$arquivo.tmp" && mv "$arquivo.tmp" "$arquivo"; then
    echo "Backup criado: $arquivo"
    ls -1 clanmanager-????-??-??.dump | sort | head -n -30 | xargs -r rm --
  else
    echo "Falha no backup; nova tentativa em 1 minuto" >&2
    rm -f "$arquivo.tmp"
    sleep 60
  fi
done
