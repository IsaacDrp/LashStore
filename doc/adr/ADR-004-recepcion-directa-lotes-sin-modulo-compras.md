# ADR-004: Recepción Directa de Lotes sin Módulo de Proveedores ni Órdenes de Compra en el MVP

| Metadato | Valor |
| :--- | :--- |
| **ID de Decisión** | `ADR-004` |
| **Fecha** | 2026-11-06 |
| **Estado** | **Aprobado** |
| **Decisor** | Isaac Abraham De Ramón Pérez (Product Owner / Tech Lead) |
| **Documentos Afectados** | `definicion_proyecto.md`, `SRS_Product_Blueprint_LSSPVI.md`, `IADRP_DDL.sql` |
| **IDs Relacionados** | `BR-04`, `BR-09`, `RF-05`, `RF-06`, Proceso 1 |

---

## 1. Contexto y Problema

El Proceso 1 del sistema inicia con la recepción física de mercancía en el almacén de la tienda. Se analizó si el alcance del MVP requería incorporar entidades de aprovisionamiento previo (`proveedor`, `orden_compra`, `detalle_orden_compra`) o si basta con el registro directo de lotes (`lote_producto`) vinculado al producto y a su `marca` (la cual ya almacena `contacto` y `telefono`).

---

## 2. Opciones Consideradas

### Opción A (Seleccionada): Mantener la recepción directa por `lote_producto` y `marca` en el MVP; diferir Proveedores y Compras a Release 2.0
* **Descripción:** Al llegar mercancía física a la sucursal, el rol `ALMACEN` registra el lote directamente en `lote_producto` capturando `codigo_lote`, `stock_inicial`, `costo_compra_unitario` y `fecha_vencimiento`, incrementando atómicamente `producto.stock_total`. Los datos de contacto del fabricante/distribuidor se consultan en `marca` y el planeamiento de reabastecimiento se apoya en el Reporte de Existencias y en las alertas de `stock_minimo` (`RF-20`).
* **Ventajas:**
  * Ataca directamente el problema crítico de negocio (costeo histórico exacto por lote y control FEFO de caducidades) sin desviar el desarrollo hacia un módulo administrativo de cuentas por pagar o seguimiento de pedidos a proveedores.
  * Mantiene el modelo de datos en 24 tablas.
* **Desventajas:**
  * No gestiona cotizaciones a proveedores ni recepciones parciales contra órdenes de compra previas.

### Opción B: Agregar catálogo `proveedor` vinculado a `lote_producto`
* **Ventajas:** Distingue entre la marca comercial del insumo y el distribuidor que vendió el lote.
* **Desventajas:** Agrega una tabla y un CRUD adicional sin cubrir el flujo de compras.

### Opción C: Incluir módulo completo de Proveedores y Órdenes de Compra en el MVP
* **Ventajas:** Trazabilidad desde la solicitud de compra hasta la recepción en almacén.
* **Desventajas:** Excede el alcance del proyecto enfocado en POS e Inventario por Lotes.

---

## 3. Decisión

Se adopta la **Opción A**: el MVP gestiona la entrada de inventario mediante el alta transaccional de `lote_producto` asociada a `producto` y `marca`, difiriendo el módulo de Proveedores y Órdenes de Compra a la Fase Post-MVP (Release 2.0+).

---

## 4. Consecuencias

* El esquema se mantiene en **24 tablas** y el Proceso 1 conserva su flujo ágil de recepción directa en almacén.
