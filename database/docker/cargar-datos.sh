#!/bin/sh
# Contenedor de un solo uso: espera a que los microservicios creen sus tablas,
# instala los procedimientos almacenados y, si la base está vacía, carga la demo.
set -e

mysql_cmd() { mysql -h "${DB_HOST:-mysql}" -uroot -p"${MYSQL_ROOT_PASSWORD}" --default-character-set=utf8mb4 "$@"; }

for tabla in db_auth.users db_movies.movies db_showings.showings db_showings.programaciones db_snacks.snack_products db_sales.sales db_access.access_logs; do
  intentos=0
  until mysql_cmd -N -e "SELECT 1 FROM $tabla LIMIT 1" >/dev/null 2>&1; do
    intentos=$((intentos + 1))
    if [ "$intentos" -gt 120 ]; then echo "La tabla $tabla no apareció"; exit 1; fi
    sleep 2
  done
done

echo "Instalando procedimientos almacenados..."
for archivo in /procedimientos/*.sql; do
  tr -d '\r' < "$archivo" | mysql_cmd > /dev/null
done

usuarios=$(mysql_cmd -N -e "SELECT COUNT(*) FROM db_auth.users")
if [ "$usuarios" = "0" ]; then
  echo "Cargando datos de demostración..."
  tr -d '\r' < /demo/datos-demo.sql | mysql_cmd
  echo "Listo: usuarios, películas, funciones de los próximos 7 días y dulcería."
else
  echo "La base ya tiene datos; no se carga la demo."
fi
