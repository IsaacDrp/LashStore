# ADR-005: Alcance de Entrega del Diplomado (Fases 1 y 2 Completas en 12 Semanas con Walking Skeleton)

| Metadato | Valor |
| :--- | :--- |
| **ID de Decisión** | `ADR-005` |
| **Fecha** | 2026-11-06 |
| **Estado** | **Aprobado** |
| **Decisor** | Isaac Abraham De Ramón Pérez (Product Owner / Tech Lead) |
| **Documentos Afectados** | `definicion_proyecto.md`, `SRS_Product_Blueprint_LSSPVI.md` |
| **IDs Relacionados** | `RF-01` a `RF-22`, `RNF-01` a `RNF-10`, Sección 7 (Roadmap), |

---

## 1. Contexto y Problema

En `SRS_Product_Blueprint_LSSPVI_v1.0.md`, la Sección 7 dividía el sistema en "Fase 1 — MVP Core (Release 1.0)" y "Fase 2 — Evidencia Multimedia, Mermas Diferibles y Garantías (Release 1.5)", mientras que `definicion_proyecto_v2.0.md` presentaba los 6 módulos (`GLOBAL`, `INVENTARIO`, `PREVENTA_CARRITO`, `CAJA_POS`, `MERMAS`, `DEVOLUCIONES`) y las 24 tablas como parte integral del sistema a entregar en el Diplomado de Desarrollo de Sistemas con Tecnología Java (DGTIC-UNAM). Además, no existía una definición de *Walking Skeleton* ni una estimación temporal en semanas para mitigar el riesgo de integración tardía.

---

## 2. Opciones Consideradas

### Opción A: Acotar el entregable ejecutable del Diplomado solo a la Fase 1 Core (8 semanas) y dejar Fase 2 como visión documental
* **Ventajas:** Menor carga de codificación.
* **Desventajas:** Deja fuera de la demostración ejecutable dos diferenciadores clave del proyecto: el protocolo de mermas diferibles con `Garage`/`imgproxy` y las devoluciones con generación automática de merma.

### Opción B (Seleccionada): Entregar en el Diplomado las Fases 1 y 2 integradas (6 módulos y 24 tablas) mediante un plan iterativo de 12 semanas iniciado por un *Walking Skeleton*
* **Descripción:** Consolidar la totalidad de los requerimientos `RF-01` a `RF-22` y las 24 tablas del modelo de datos como el **Alcance Entregable del Diplomado (Release 1.0 Integral)**, estructurado en **6 iteraciones de 2 semanas (12 semanas en total)**. Las primeras 2 semanas construyen un **Walking Skeleton** funcional de extremo a extremo que valida la arquitectura completa en contenedores antes de expandir la funcionalidad módulo por módulo. Las capacidades externas complejas (Webhooks de Meta/WhatsApp, conciliación bancaria automática SPEI/CoDi, impresión térmica QR, CRM de clientes, pagos mixtos, compras a proveedores y facturación CFDI 4.0) conforman la **Visión de Evolución Post-MVP (Release 2.0+)**.
* **Ventajas:**
  * Alineación 100% entre la Definición del Sistema, el SRS, el DDL de 24 tablas y el software final evaluado en el diplomado.
  * El *Walking Skeleton* en las Semanas 1–2 elimina tempranamente el riesgo de integración entre `Spring Boot`, `MariaDB (SELECT FOR UPDATE)`, `Garage` e `imgproxy`.
* **Desventajas:**
  * Requiere apego estricto al plan de iteraciones quincenales.

### Opción C: Recortar la documentación y el DDL únicamente a un POS básico
* **Ventajas:** Desarrollo mínimo.
* **Desventajas:** Pérdida del valor arquitectónico y de negocio ya diseñado.

---

## 3. Decisión

Se adopta la **Opción B**, estableciendo el siguiente cronograma de ingeniería en la Sección 7 del SRS:
* **Iteración 0 — Walking Skeleton (Semanas 1–2):** Orquestación `docker-compose` (`MariaDB 11` + `Garage` + `imgproxy`), carga de `IADRP_DDL.sql` (24 tablas, vistas y *triggers*), base API REST con DTOs, consulta de catálogo con lote FEFO, cobro de 1 venta directa en sesión de caja abierta con `SELECT... FOR UPDATE` (`RNF-01`) y prueba de subida/lectura de 1 imagen en `Garage`/`imgproxy` (`RNF-03`). *(Sin capa de seguridad).*
* **Iteración 1 — Catálogo, Lotes FEFO y Gobierno Contextual (Semanas 3–4):** `RF-03`, `RF-04`, `RF-05`, `RF-06`, `RF-07`, `RF-08` y motor híbrido *Scheduler* + *Lazy Evaluation* (`RNF-02`).
* **Iteración 2 — Pre-venta Omnicanal y POS Split-Batch (Semanas 5–6):** `RF-09`, `RF-10`, `RF-11`, `RF-12`, `RF-13`, `RF-14` (incluyendo *override* de lote auditado y protección de precio en carrito vigente).
* **Iteración 3 — Arqueo Ciego y Mermas Diferibles con SLA Multimedia (Semanas 7–8):** `RF-15`, `RF-16`, `RF-17`, `RF-18` (incluyendo registro de doble responsable para `AJUSTE_FALTANTE` y regularización de mermas `INCUMPLIDA`).
* **Iteración 4 — Cancelaciones y Devoluciones en Ventana Móvil (Semanas 9–10):** `RF-19` (cancelaciones en mismo turno y devoluciones post-día dentro de `DIAS_MAX_DEVOLUCION` con generación automática de merma e inmutabilidad de cajas cerradas).
* **Iteración 5 — Reportes Ejecutivos, Capa de Seguridad Final, Pruebas de Concurrencia y Cierre (Semanas 11–12):** `RF-20`, `RF-21`, `RF-22`, verificación de respaldos (`RNF-09`), integración **al final de todo** de la capa de seguridad (`Spring Security 6`, login RBAC `RF-01`, elevación *in-situ* por PIN `RF-02` y *rate-limiting* `RNF-08`) y entrega final.

---

## 4. Consecuencias

* Se elimina la ambigüedad entre "Fases de descubrimiento" y "Fases del Roadmap".
* La totalidad de las 24 tablas del DDL tiene uso real dentro del entregable del diplomado.
