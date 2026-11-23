# ADR-006: Definición del Stack Tecnológico (Spring Boot 4.1.2, Java 21, JPA + JDBC Híbrido, MariaDB 11, MinIO e imgproxy)

| Metadato | Valor |
| :--- | :--- |
| **ID de Decisión** | `ADR-006` |
| **Fecha** | 2026-11-06 |
| **Estado** | **Aprobado — enmendado parcialmente por ADR-007** |
| **Decisor** | Isaac Abraham De Ramón Pérez (Product Owner / Tech Lead) |
| **Documentos Afectados** | `definicion_proyecto.md`, `SRS_Product_Blueprint_LSSPVI.md`, `IADRP_DDL.sql` |
| **IDs Relacionados** | `RNF-01` a `RNF-10`, Sección 6 (Arquitectura del Sistema) |

---

## 1. Contexto y Problema

En la versión base del SRS (Sección 6.1), el diagrama de componentes mencionaba de forma genérica `"Arquitectura en Capas Java"`, `"JDBC / JPA / DAO"` y `"Blob / Object Storage + imgproxy"`, sin precisar la versión de Java, el framework empresarial, la estrategia de acceso a datos para soportar el bloqueo pesimista `SELECT... FOR UPDATE` (`RNF-01`), ni la implementación concreta del almacenamiento de objetos (`RNF-03`).

---

## 2. Opciones Consideradas

### Opción A: Spring Boot 4.1.2 + JPA/JDBC + MinIO, difiriendo `imgproxy` a una etapa posterior
* **Ventajas:** Un contenedor menos en el entorno de desarrollo inicial.
* **Desventajas:** Deja incompleta la validación de `RNF-03`, `RF-17` y `RF-21` (conversión automática a WebP y URLs firmadas desde `url_imgproxy`).

### Opción B (Seleccionada): Stack empresarial completo desde el MVP con Spring Boot 4.1.2 (Java 21 LTS), Persistencia Híbrida (Spring Data JPA + JDBC/Pessimistic Locking) y Orquestación Docker (`MariaDB 11` + `MinIO` + `imgproxy`)
* **Descripción:**
  * **Lenguaje y Runtime:** `Java 21 LTS` con huso horario forzado a `America/Mexico_City` (`RNF-06`).
  * **Framework Backend y Seguridad:** `Spring Boot 4.1.2`, `Spring Security 6` (autenticación basada en sesión HTTP, `BCryptPasswordEncoder` con factor de costo `12` para `password_hash` y `pin_supervisor_hash`, y filtro de *rate-limiting* para autorizaciones *in-situ* `RNF-08`), `Spring Scheduling` (`@Scheduled`) para el motor híbrido de reglas temporales (`RNF-02`).
  * **Capa de Presentación:** `Spring MVC` + `Thymeleaf` + `Bootstrap 5` (interfaz responsiva para PC de caja y tabletas de asesores en piso).
  * **Capa de Persistencia Híbrida:**
    * `Spring Data JPA / Hibernate` para operaciones CRUD de catálogos, configuración y consultas paginadas.
    * Consultas con bloqueo pesimista explícito (`@Lock(LockModeType.PESSIMISTIC_WRITE)` / `JdbcClient` / `NamedParameterJdbcTemplate` ejecutando `SELECT... FROM lote_producto WHERE... ORDER BY fecha_vencimiento ASC, id_lote_producto ASC FOR UPDATE`) dentro de métodos anotados con `@Transactional(isolation = Isolation.READ_COMMITTED)` para la liquidación POS (*Split-Batch FEFO*), altas de lote, mermas y devoluciones (`RNF-01`).
  * **Base de Datos Relacional:** `MariaDB 11.x` (motor `InnoDB`, `utf8mb4_unicode_ci`, zona horaria `America/Mexico_City`).
  * **Almacenamiento Multimedia y Procesamiento de Imágenes:** `MinIO` (servidor de almacenamiento de objetos compatible con AWS S3 API, consumido mediante `AWS SDK for Java v2` / `MinIO Java Client`) + contenedor oficial `darthsim/imgproxy` conectado al bucket `lash-store-evidencias` para servir miniaturas y visores en formato `WebP` con firma HMAC (`RNF-03`, `RNF-05`).
  * **Infraestructura Reproducible:** Archivo `docker-compose.yml` que levanta de forma declarativa `mariadb`, `minio` (con inicialización automática del bucket) e `imgproxy`.

### Opción C: Jakarta EE 10 + Servlets/JSP + JDBC manual puro
* **Ventajas:** Bajo acoplamiento a abstracciones ORM.
* **Desventajas:** Alto volumen de código repetitivo (*boilerplate*) en mapeo de las 24 tablas, manejo manual de transacciones, seguridad y tareas programadas (`Scheduler`).

---

## 3. Decisión

Se adopta la **Opción B**, documentando explícitamente cada componente tecnológico en `definicion_proyecto.md` y en las Secciones 5.2 y 6.1 de `SRS_Product_Blueprint_LSSPVI.md`.

---

## 4. Consecuencias

* La arquitectura técnica queda completamente determinada y alineada con el estándar del Diplomado DGTIC-UNAM.
* El uso de `docker-compose` garantiza que el entorno local de desarrollo y evaluación levante `MariaDB`, `MinIO` e `imgproxy` en segundos con un solo comando.
