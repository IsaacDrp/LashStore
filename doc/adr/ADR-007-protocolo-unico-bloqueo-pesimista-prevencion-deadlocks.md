# ADR-007: Protocolo Único de Bloqueo Pesimista por Clave Primaria y Ordenamiento FEFO/FIFO en Memoria (Enmienda Parcial a ADR-006)

| Metadato | Valor |
| :--- | :--- |
| **ID de Decisión** | `ADR-007` |
| **Fecha** | 2026-11-06 |
| **Estado** | **Aprobado** (Enmienda parcialmente a `ADR-006`) |
| **Decisor** | Isaac Abraham De Ramón Pérez (Product Owner / Tech Lead) |
| **Documentos Afectados** | `ADR-006`, `definicion_proyecto.md`, `SRS_Product_Blueprint_LSSPVI.md`, `IADRP_DDL.sql` |
| **IDs Relacionados** | `BR-04`, `BR-07`, `BR-08`, `BR-09`, `BR-10`, `RF-06`, `RF-09`, `RF-13`, `RF-16`, `RF-19`, `RNF-01` |

---

## 1. Contexto y Problema

En la revisión de consistencia entre `SRS_Product_Blueprint_LSSPVI_v2.0.md` y `ADR-006` se detectó un conflicto en el orden de adquisición de bloqueos pesimistas (`SELECT... FOR UPDATE`) sobre la tabla `lote_producto`:

1. **`RNF-01` (`SRS v2.0`):** Establecía bloquear primero `producto` (`ORDER BY id_producto ASC`) y después `lote_producto` en orden ascendente de identificador (`ORDER BY id_lote_producto ASC`).
2. **`ADR-006` (Sección 2, Opción B):** Ejemplificaba la consulta de liquidación POS bloqueando `lote_producto` en orden FEFO (`ORDER BY fecha_vencimiento ASC, id_lote_producto ASC FOR UPDATE`).

En `InnoDB`, cuando una transacción de liquidación POS (`RF-13`) adquiere bloqueos de fila (`X-locks`) recorriendo el índice de `fecha_vencimiento ASC` (por ejemplo, bloqueando primero el Lote que vence en 15 días y luego el Lote que vence en 45 días) y simultáneamente una transacción de registro de merma múltiple, ajuste de inventario o devolución adquiere bloqueos recorriendo la clave primaria `id_lote_producto ASC` (bloqueando primero el Lote y luego intentando bloquear el Lote ), se produce un ciclo de espera circular (**interbloqueo `AB-BA` / *deadlock***).

---

## 2. Opciones Consideradas

### Opción A: Bloquear siempre por `fecha_vencimiento ASC, id_lote_producto ASC`
* **Ventajas:** Devuelve los renglones ya ordenados por FEFO desde la consulta SQL.
* **Desventajas:**
  * Los productos no perecederos (`es_perecedero = FALSE`) tienen `fecha_vencimiento IS NULL` y se rotan por FIFO (`fecha_ingreso ASC`).
  * En `InnoDB`, un `SELECT... ORDER BY fecha_vencimiento ASC FOR UPDATE` bloquea entradas del índice secundario (`idx_lote_producto_fefo`) además del índice agrupado (*clustered index* `PRIMARY`), incrementando la superficie de bloqueo de rangos (*gap locks*) y el riesgo de *deadlock* frente a operaciones que acceden a `lote_producto` directamente por su clave primaria `id_lote_producto`.

### Opción B (Seleccionada): Jerarquía y orden canónico único por clave primaria (`id_producto ASC`, luego `id_lote_producto ASC`) y ordenamiento FEFO/FIFO en memoria en Java
* **Descripción:**
  Toda transacción que modifique existencias (liquidación POS `RF-13`, alta/ajuste de lote `RF-06`, registro de merma `RF-16` o devolución `RF-19`) debe adquirir los bloqueos exclusivos `SELECT... FOR UPDATE` sobre el índice primario (*clustered index*) respetando sin excepción el siguiente protocolo de 3 pasos:
  1. **Paso 1 — Bloqueo de `producto` por PK ascendente:**
     ```sql
     SELECT id_producto, es_perecedero, stock_total
     FROM producto
     WHERE id_producto IN (:idsProductos)
     ORDER BY id_producto ASC
     FOR UPDATE;
     ```
  2. **Paso 2 — Bloqueo de `lote_producto` candidatos estrictamente por PK ascendente:**
     ```sql
     SELECT id_lote_producto, id_producto, codigo_lote, fecha_vencimiento,
            fecha_ingreso, stock_actual, costo_compra_unitario,
            porcentaje_descuento_urgencia, id_estado_alerta
     FROM lote_producto
     WHERE id_producto IN (:idsProductos)
       AND stock_actual > 0
       AND id_estado_alerta <> 4
       AND (fecha_vencimiento IS NULL OR fecha_vencimiento > CURRENT_DATE)
     ORDER BY id_lote_producto ASC
     FOR UPDATE;
     ```
  3. **Paso 3 — Ordenamiento FEFO / FIFO en memoria (Java 21):**
     Con las filas de `producto` y `lote_producto` ya bloqueadas de forma determinista por clave primaria, el servicio de dominio en Java ordena la colección en memoria (`Comparator.comparing(LoteProducto::getFechaVencimiento).thenComparing(LoteProducto::getIdLoteProducto)` cuando `es_perecedero = true`, o `Comparator.comparing(LoteProducto::getFechaIngreso).thenComparing(LoteProducto::getIdLoteProducto)` cuando `es_perecedero = false`) y ejecuta el algoritmo de partición *Split-Batch*.

---

## 3. Decisión

Se adopta la **Opción B**, enmendando parcialmente la Sección 2 de `ADR-006` y unificando el protocolo en `definicion_proyecto.md` y `SRS_Product_Blueprint_LSSPVI.md` (`RNF-01`, `BR-07`, `BR-08`, `BR-09`).

---

## 4. Consecuencias

* **Eliminación matemática de *deadlocks* `AB-BA`:** Al existir un único grafo dirigido acíclico de adquisición de bloqueos (`producto.id_producto ASC -> lote_producto.id_lote_producto ASC`), dos transacciones concurrentes nunca pueden bloquear los mismos recursos en orden inverso.
* **Costo computacional despreciable en memoria:** Un producto en tienda tiene típicamente entre 1 y 10 lotes activos; ordenar $< 10$ objetos en memoria en Java 21 toma nanosegundos y mantiene el tiempo de respuesta de liquidación POS muy por debajo de `< 300 ms` (`RNF-04`).
