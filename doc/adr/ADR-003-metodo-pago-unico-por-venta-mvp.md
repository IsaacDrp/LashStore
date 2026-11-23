# ADR-003: Liquidación con Método de Pago Único por Venta en el MVP

| Metadato | Valor |
| :--- | :--- |
| **ID de Decisión** | `ADR-003` |
| **Fecha** | 2026-11-06 |
| **Estado** | **Aprobado** |
| **Decisor** | Isaac Abraham De Ramón Pérez (Product Owner / Tech Lead) |
| **Documentos Afectados** | `definicion_proyecto.md`, `SRS_Product_Blueprint_LSSPVI.md`, `IADRP_DDL.sql` |
| **IDs Relacionados** | `BR-14`, `RF-14`, `RF-15`, `KPI-03`, `KPI-06` |

---

## 1. Contexto y Problema

En la operación minorista ocasionalmente un cliente solicita pagar una parte de su cuenta en efectivo y el resto con tarjeta o transferencia bancaria (pago mixto). Se evaluó si el MVP debe soportar múltiples formas de pago para un mismo registro de `venta` o mantener la relación directa `venta.id_metodo_pago -> metodo_pago`.

---

## 2. Opciones Consideradas

### Opción A (Seleccionada): Un método de pago único por registro de `venta` en el MVP (`venta.id_metodo_pago`)
* **Descripción:** Cada transacción liquidada en `venta` se asocia a un único `id_metodo_pago` (`EFECTIVO`, `TRANSFERENCIA`, `TARJETA_DEBITO` o `TARJETA_CREDITO`) y, cuando `metodo_pago.requiere_referencia_bancaria = TRUE`, exige un único folio en `venta.referencia_pago`.
* **Ventajas:**
  * Simplifica la interfaz de cobro rápido en POS (`KPI-06 < 45 s`), la captura de referencia bancaria (`BR-14`) y la fórmula de cálculo de `monto_final_efectivo_esperado` en el arqueo ciego (`RF-15`).
  * Simplifica la trazabilidad de reembolsos en `devolucion_venta`.
  * En caso excepcional de que una clienta desee pagar con dos medios distintos en mostrador, la operación puede resolverse operativamente dividiendo los artículos en dos tickets separados.
* **Desventajas:**
  * No permite liquidar un único artículo indivisible combinando dos medios de pago en el mismo ticket durante el MVP.

### Opción B: Soportar pagos mixtos en el MVP mediante una tabla `venta_pago` (1:N)
* **Ventajas:** Permite dividir cualquier total entre $N$ métodos de pago.
* **Desventajas:** Requiere eliminar `id_metodo_pago`, `referencia_pago`, `monto_recibido` y `cambio_devuelto` de `venta` para trasladarlos a una nueva entidad `venta_pago`, incrementando la complejidad de conciliación bancaria y arqueo ciego.

---

## 3. Decisión

Se adopta la **Opción A**: conservar un único método de pago por `venta` en el MVP y programar el soporte de pagos mixtos (`venta_pago`) para la Fase Post-MVP (Release 2.0+).

---

## 4. Consecuencias

* La tabla `venta` conserva intactas sus columnas `id_metodo_pago`, `referencia_pago`, `monto_recibido` y `cambio_devuelto`.
* El cálculo de efectivo esperado en `caja_sesion` se mantiene determinista:
  `monto_final_efectivo_esperado = monto_inicial_efectivo + total_ventas_efectivo - total_reembolsos_efectivo`.
