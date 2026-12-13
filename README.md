# Lash Store — Sistema de Punto de Venta e Inventario (LSSPVI)

Proyecto del **Diplomado en Desarrollo de Sistemas con Tecnología Java (DGTIC, UNAM — Edición 20)**.

**Lash Store** es un sistema de punto de venta e inventario para una tienda especializada en insumos de extensiones de pestañas y cejas. Gestiona catálogos de categorías, marcas (proveedores) y productos —muchos de ellos perecederos como adhesivos, serums, removedores y pigmentos—, además de inventario por lotes con semáforo de caducidad (`NORMAL`, `PREVENTIVA`, `URGENCIA`, `RETIRO`), descuentos de liquidación, ventas y auditoría.

**Stack:** Java 21 · Spring Boot 4.1.2 · Spring Data JPA / JDBC · MariaDB 11.8 · React 19 + Vite · Nginx · Garage S3 · imgproxy · Docker

---

## Prueba el entorno en vivo (sin instalar nada)

El proyecto se encuentra **desplegado y disponible públicamente por HTTPS** para que puedas evaluarlo directamente sin necesidad de levantar base de datos ni compilar localmente:

| Recurso | URL |
|---|---|
| **Aplicación web (React SPA)** | https://lashstore-dev.synectura.com |
| **API REST base** | https://lashstore-dev.synectura.com/api |
| **Salud del servicio (Actuator)** | https://lashstore-dev.synectura.com/actuator/health |
| **Imágenes optimizadas (imgproxy)** | https://lashstore-dev.synectura.com/img/ |
| **Documento de entrega (PDF)** | [Entrega_Modulo8_LashStore.pdf](Entrega_Modulo8_LashStore.pdf) |

> Al abrir la aplicación web, ingresa al módulo **Inventario** en la barra superior: consume en vivo los endpoints REST de categorías, marcas, productos y lotes (verás el indicador `API en línea` en la parte superior). Es un entorno de desarrollo preparado para pruebas, así que puedes crear, editar y dar de baja registros con total libertad.

---

## Probar la API REST con Postman (colección nativa incluida)

La carpeta [`postman/`](postman/) contiene una colección nativa de **Postman v2.1** diseñada para ejecutar pruebas limpias y repetibles (petición por petición o con el *Collection Runner*):

1. Abre **Postman** → **Import** e importa:
   - `postman/LashStore_Modulo8.postman_collection.json`
   - `postman/LashStore_Dev.postman_environment.json`
2. Selecciona el entorno **`LashStore - Dev`** en la esquina superior derecha (`baseUrl = https://lashstore-dev.synectura.com`, también configurado por omisión en la colección).
3. Ejecuta las carpetas en orden (`00 - Salud` a `05 - Validación y Excepciones`):
   - Cada `POST` genera datos únicos (código de barras y lote con *timestamp*, y fecha de vencimiento dinámica a +10 días para activar `URGENCIA`).
   - Los scripts de *Tests* validan el código HTTP, encadenan el ID recién creado en `GET` / `PUT` / `PATCH` y limpian el registro al final con `DELETE` (baja lógica).

### Prueba rápida con `cURL`

```bash
# Verificar salud del backend y la base de datos
curl -s https://lashstore-dev.synectura.com/actuator/health

# Listar productos administrativos (incluye categoría y marca)
curl -s "https://lashstore-dev.synectura.com/api/productos/admin?soloActivos=true"

# Probar validación Bean Validation (400 Bad Request con detalle por campo)
curl -i -X POST https://lashstore-dev.synectura.com/api/productos \
  -H "Content-Type: application/json" \
  -d '{"codigoBarras":"","nombre":"","precioCompraUltimo":-1,"precioVentaSugerido":-5,"esPerecedero":true}'

# Probar recurso no encontrado (404 Not Found)
curl -i https://lashstore-dev.synectura.com/api/productos/99999/detalle
```

---

## Alcance de la API REST (Módulo 8)

- **CRUD completo en cuatro tablas** (con baja lógica y bitácora de auditoría):
  - `categoria` → `/api/categorias` (`POST`, `GET`, `GET /{id}`, `PUT /{id}`, `DELETE /{id}`)
  - `marca` → `/api/marcas` (`POST`, `GET`, `GET /{id}`, `PUT /{id}`, `DELETE /{id}`)
  - `producto` (**API principal**, relacionada N:1 con `categoria` y `marca`, y 1:N con `lote_producto`) → `/api/productos` (`POST`, `GET /admin`, `GET /{id}/detalle`, `PUT /{id}`, `DELETE /{id}`)
  - `lote_producto` → `/api/productos/{id}/lotes` (`POST`, `GET`) y `/api/lotes/{idLote}` (`GET`, `PATCH /descuento-urgencia`, `DELETE` atómico con ajuste de `stock_total`)
- **Validación de datos:** Jakarta Bean Validation (`@Valid` sobre `ProductoRequestDto`) + reglas de dominio (unicidad de código de barras, categoría/marca activas, coherencia de días de alerta).
- **Manejo centralizado de excepciones:** `ManejadorErroresGlobal` (`@RestControllerAdvice`) estandarizando respuestas `400`, `404`, `409` y `500` con `ErrorApiResponseDto`.

---

## Arquitectura e infraestructura desplegada

```text
Navegador / Postman / cURL
        │  HTTPS
        ▼
Cloudflare Edge (DNS CNAME + TLS + Zero Trust Tunnel + noindex)
        │
        ▼
Nodo bunker (Nginx Proxy Manager)
        │
        ▼
Nodo bastion — Stack Docker Compose en Portainer (lashstore-dev)
  ├── lashstore-web-dev      Nginx: / (React 19 SPA), /api/ (backend), /img/ (imgproxy)
  ├── lashstore-back-dev     Spring Boot 4.1.2 (Java 21, REST, JPA + JDBC Repositories)
  ├── lashstore-db-dev       MariaDB 11.8
  └── lashstore-imgproxy-dev Miniaturas WebP firmadas sobre Garage S3
```

El flujo de integración y despliegue continuo corre en **Gitea Actions** (`.gitea/workflows/ci.yaml`): ejecuta pruebas de backend y frontend, construye las imágenes Docker y dispara el redespliegue en **Portainer**.

---

## Estructura del repositorio

```text
app/               Backend Spring Boot 4.1.2 (controladores REST, DTOs, servicios, repositorios JPA/JDBC, excepciones y pruebas)
webapp/            Aplicación cliente React 19 + Vite y configuración de Nginx (/, /api/, /img/)
postman/           Colección nativa de Postman v2.1 y entornos (Dev y Local)
doc/               Documentación del proyecto, SRS, DDL (IADRP_DDL.sql), ADRs y entregable PDF
devops/            Configuración local de Garage S3 y scripts auxiliares
.gitea/workflows/  Pipeline CI/CD (pruebas, build de imágenes y despliegue continuo)
```

---

## Ejecución local opcional

Si deseas ejecutar las pruebas unitarias localmente (solo requiere **JDK 21**, incluye Maven Wrapper):

```bash
cd app
./mvnw test -Dtest="*UnitTest,ValidadorParametroConfiguracionTest,ImgproxyUrlSignerTest,ScriptDdlMariaDbTest"
```

Para levantar todo el stack en local con Docker Compose (`MariaDB`, `Garage S3`, `imgproxy`, `backend` y `webapp`):

```bash
cp .env.example .env
docker compose up -d --build
./devops/scripts/init-local-garage.sh
```

---

## Autor

**Isaac Abraham De Ramón Pérez**  
Diplomado en Desarrollo de Sistemas con Tecnología Java — DGTIC, UNAM
