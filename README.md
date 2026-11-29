# Lash Store — Sistema de Punto de Venta e Inventario (LSSPVI)

Proyecto final del **Diplomado en Desarrollo de Sistemas con Tecnología Java** (DGTIC, UNAM).

Punto de venta e inventario para una tienda de insumos de extensiones de pestañas: catálogos,
lotes con caducidad, mermas con evidencia, turnos de caja, ventas y devoluciones.

**Stack:** Java 21 · Spring Boot 4.1.2 · Spring Data JPA · MariaDB 11 · Garage S3 · imgproxy

## Estructura

```text
app/               Todo el backend Spring Boot: API REST con DTOs, servicios, dominio JPA, repositorios y pruebas
webapp/            Reservado exclusivamente para la futura SPA Angular (puerto 7420 en bastion)
doc/               Definición, SRS, DDL (IADRP_DDL.sql), ADRs y guía de estilo
devops/            Configuración local de Garage (garage.local.toml) y scripts de apoyo
.gitea/workflows/  Pipeline CI/CD en Gitea Actions (ci.yaml)
```

> **Importante:** Todo el backend Spring Boot REST vive en `app/`. La carpeta `webapp/` queda reservada únicamente para la futura interfaz SPA Angular.

## Arranque local autónomo (`docker compose`)

El archivo `docker-compose.yml` levanta de forma autónoma `MariaDB 11.8`, `Garage v2.6.0`, `imgproxy v4.0.14` y el backend Spring Boot (`./app`) sin depender del homelab:

```bash
# 1. Copiar variables de entorno y completar contraseñas/tokens locales
cp .env.example .env

# 2. Levantar la infraestructura local (MariaDB inicializa doc/IADRP_DDL.sql automáticamente)
docker compose up -d --build

# 3. Inicializar el nodo local de Garage, crear bucket `lash-store-evidencias` y generar llave S3
./devops/scripts/init-local-garage.sh

# 4. Copiar GARAGE_ACCESS_KEY y GARAGE_SECRET_KEY impresos al .env y recrear backend/imgproxy
docker compose up -d
```

Puertos locales por defecto:

| Servicio | Puerto local | Descripción |
|---|---|---|
| `mariadb` | `3347` | MariaDB 11.8 (`America/Mexico_City`, `utf8mb4_unicode_ci`) |
| `garage` | `3910` | API S3 local de Garage v2 |
| `backend` | `7483` | API REST Spring Boot (`http://localhost:7483`) |
| `imgproxy` | `8493` | Procesamiento y firma de miniaturas WebP |

## Ejecutar `app` y pruebas manualmente

Las credenciales se leen de variables de entorno (`DB_HOST`, `DB_PORT`, `DB_NAME`, `DB_USER`, `DB_PASSWORD`, `S3_*`, `IMGPROXY_*`) o de `app/config/application.properties`, que no se versiona.

```bash
cd app
./mvnw spring-boot:run
./mvnw test   # pruebas de integración: requieren MariaDB (reinstalan doc/IADRP_DDL.sql en lash_store_test)
```

Si ejecutas `./mvnw test` contra el contenedor `mariadb` local de Docker Compose:

```bash
cd app
DB_HOST=localhost DB_PORT=3347 DB_USER=root DB_PASSWORD=<tu_db_root_password> ./mvnw test
```

## Despliegue en `bastion` (Portainer Git-Stack + CI/CD)

El despliegue productivo de laboratorio en `bastion` utiliza `docker-compose.deploy.yml` como Git-Stack en Portainer conectado a la red externa `synectura-net` y al clúster compartido de `Garage v2` (`http://garage:3900`).

1. **Variables de entorno:** Usar `.env.dev.example` como plantilla en el stack `lashstore-dev` de Portainer (incluye los comandos para crear el bucket `lash-store-evidencias` y su key en Garage, así como `openssl rand -hex 32` para `IMGPROXY_KEY` e `IMGPROXY_SALT`).
2. **Base de datos inicial:** Colocar `doc/IADRP_DDL.sql` en `/home/isaacdp/volumes/lashstore-dev/initdb/` antes del primer arranque para inicializar el esquema limpio.
3. **Puertos asignados en `bastion` (`Synectura-Manifest/bastion/lashstore-dev/firewall.yml`):**
   - `3347/tcp` → `lashstore-db-${ENVIRONMENT:-dev}` (MariaDB 11.8)
   - `7420/tcp` → Reservado para la futura SPA Angular (`webapp/`)
   - `7483/tcp` → `lashstore-back-${ENVIRONMENT:-dev}` (Backend Spring Boot)
   - `8493/tcp` → `lashstore-imgproxy-${ENVIRONMENT:-dev}` (imgproxy)
4. **Pipeline CI/CD (`.gitea/workflows/ci.yaml`):**
   - `test-backend`: ejecuta `./mvnw -B test` en `app/` contra un servicio efímero `mariadb:11.8`.
   - `build-push`: construye `./app` en `bastion` y publica `git.synectura.com/isaacdrp/lashstore-backend:{dev|sit|prod}` y `:sha-<commit>`.
   - `deploy`: dispara automáticamente el webhook de Portainer para `dev` / `sit` (el despliegue de `main`/prod queda excluido del disparo automático).

## Autor

Isaac Abraham De Ramón Pérez
