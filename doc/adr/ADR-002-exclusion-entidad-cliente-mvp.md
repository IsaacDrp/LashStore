# ADR-002: Exclusión de Entidad `cliente` y Precios de Mayoreo en el Alcance del MVP

| Metadato | Valor |
| :--- | :--- |
| **ID de Decisión** | `ADR-002` |
| **Fecha** | 2026-11-06 |
| **Estado** | **Aprobado** |
| **Decisor** | Isaac Abraham De Ramón Pérez (Product Owner / Tech Lead) |
| **Documentos Afectados** | `definicion_proyecto.md`, `SRS_Product_Blueprint_LSSPVI.md`, `IADRP_DDL.sql` |
| **IDs Relacionados** | `KPI-06`, `BR-06`, `RF-10`, `RF-12`, Sección 7 (Roadmap) |

---

## 1. Contexto y Problema

Las clientas recurrentes de Lash Store son profesionales técnicas (*lashistas*) que compran en mostrador físico y a través de WhatsApp, Messenger y Facebook. Surgió la disyuntiva de si el MVP debía incorporar un catálogo normalizado de `cliente` (con historial de recompra y niveles de precios de mayoreo) o mantener el campo ligero `venta.cliente_referencia VARCHAR(100)` previsto en el modelo de 24 tablas.

---

## 2. Opciones Consideradas

### Opción A (Seleccionada): Mantener `venta.cliente_referencia` en el MVP y diferir la entidad `cliente` / CRM a la Fase Post-MVP (Release 2.0)
* **Descripción:** Identificar los carritos omnicanal y tickets de venta mediante `venta.cliente_referencia` (nombre, alias o teléfono de WhatsApp de la clienta) sin exigir el alta previa en un padrón de clientes ni gestionar múltiples listas de precios en el MVP.
* **Ventajas:**
  * Protege el objetivo `KPI-06` (`< 45 segundos` de tiempo de liquidación en caja) y la agilidad de armado de carritos en piso y redes sociales.
  * Evita colisiones de reglas de negocio entre descuentos por volumen/mayoreo y los descuentos de liquidación por `URGENCIA` (`BR-06`).
  * Conserva el alcance del esquema relacional en **24 tablas** enfocadas en el dolor principal del negocio: control por lote FEFO, prevención de mermas por caducidad y cuadre de caja.
* **Desventajas:**
  * No se cuenta con un expediente unificado de compras por clienta hasta la versión 2.0.

### Opción B: Incluir una tabla `cliente` ligera en el MVP con FK opcional en `venta`
* **Ventajas:** Permite agrupar compras de clientas registradas.
* **Desventajas:** Incrementa el número de tablas, requiere pantallas CRUD adicionales y validación de duplicados en pleno flujo de mostrador.

### Opción C: Módulo completo de CRM, Historial de Recompra y Listas de Precios por Nivel en el MVP
* **Ventajas:** Gestión comercial avanzada desde el primer lanzamiento.
* **Desventajas:** Desvía tiempo crítico de ingeniería respecto al motor transaccional FEFO y al protocolo multimedia de mermas.

---

## 3. Decisión

Se adopta la **Opción A**: el MVP opera con `venta.cliente_referencia` (obligatorio cuando el canal de venta tiene `requiere_logistica_entrega = TRUE`, es decir, `WHATSAPP`, `MESSENGER` o `FACEBOOK`, y opcional con valor por defecto `'Mostrador - Cliente General'` en `MOSTRADOR`). El módulo de Clientes y Precios de Mayoreo queda documentado explícitamente como evolución futura en la Sección 7 del SRS (Release 2.0+).

---

## 4. Consecuencias

* Se mantiene sin cambios el número de tablas de dominio (24 tablas).
* Se refuerza en `RF-10` que `cliente_referencia` es obligatorio para pedidos de redes sociales a fin de garantizar la identificación del carrito en Caja y su posterior entrega.
