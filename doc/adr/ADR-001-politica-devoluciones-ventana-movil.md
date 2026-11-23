# ADR-001: Política de Devoluciones Post-Día mediante Ventana Móvil Configurable (Sin Frontera Mensual)

| Metadato | Valor |
| :--- | :--- |
| **ID de Decisión** | `ADR-001` |
| **Fecha** | 2026-11-06 |
| **Estado** | **Aprobado** |
| **Decisor** | Isaac Abraham De Ramón Pérez (Product Owner / Tech Lead) |
| **Documentos Afectados** | `definicion_proyecto.md`, `SRS_Product_Blueprint_LSSPVI.md`, `IADRP_DDL.sql` |
| **IDs Relacionados** | `BR-12`, `BR-13`, `RF-19`, |

---

## 1. Contexto y Problema

En la versión base (`Definición v2.0` / `SRS v1.0` / `DDL v2.0`), la regla de negocio `BR-12` y el requerimiento `RF-19` restringían las devoluciones post-día por garantía técnica **exclusivamente a ventas pagadas dentro del mismo mes calendario en curso**, argumentando que con ello se protegía la inmutabilidad de los cierres mensuales y de las sesiones de caja cerradas. Además, la tabla `devolucion_venta` incluía la restricción `chk_devolucion_mismo_mes_curso` (`CHECK (anio_mes_operacion = YEAR(fecha_devolucion)*100 + MONTH(fecha_devolucion))`).

Durante el diagnóstico técnico y de producto (Fase 1) se identificaron tres problemas críticos:
1. **Asimetría e injusticia comercial:** Una clienta (*lashista*) que adquiere un adhesivo el día 1 del mes tenía hasta 30 días para reportar un defecto de fábrica (ej. polimerización prematura), mientras que una clienta que compra el último día del mes tenía **0 días** de garantía post-día.
2. **Innecesariedad técnica de la frontera mensual:** La regla `BR-13` ya establece que **ninguna sesión de caja cerrada (`caja_sesion.id_estado_caja = CERRADA`) se modifica hacia atrás**; todo reembolso post-día impacta financieramente la `caja_sesion` activa (`ABIERTA`) del día en que se procesa la devolución. Por tanto, cruzar de un mes a otro no altera jamás los cierres contables históricos de meses cerrados.
3. **Limitación del `CHECK` en SQL:** Un `CHECK` en MariaDB no puede consultar otra tabla (`venta.fecha_pago`), por lo que `chk_devolucion_mismo_mes_curso` solo validaba que dos columnas de la misma fila (`anio_mes_operacion` y `fecha_devolucion`) coincidieran entre sí, sin verificar la fecha real de la venta original.

Adicionalmente, era necesario definir si en devoluciones post-día se aceptan productos intactos (por cambio de opinión) o únicamente productos con defecto de fábrica, y qué ocurre en cancelaciones del mismo turno cuando el producto ya no está intacto.

---

## 2. Opciones Consideradas

### Opción A (Seleccionada): Ventana móvil de $N$ días naturales configurables (`DIAS_MAX_DEVOLUCION`) sin frontera mensual; post-día solo por defecto de fábrica
* **Descripción:** Permitir devoluciones post-día dentro de una ventana móvil configurable de $N$ días naturales (`DIAS_MAX_DEVOLUCION`, valor por defecto `15` días, rango `1..90`) contados a partir de `venta.fecha_pago`, sin importar si la compra ocurrió en el mes calendario anterior. En post-día (`caja_sesion` original cerrada) **solo se aceptan devoluciones por defecto de fábrica (`DEFECTO_FABRICA`)**, enviando la pieza automáticamente a `merma`. El reintegro de producto `100% intacto` al lote original solo se permite en **cancelaciones dentro del mismo turno (`caja_sesion` abierta)**.
* **Ventajas:**
  * Trato equitativo a todas las clientas sin importar el día del mes en que compren.
  * Mantiene intacta la inmutabilidad contable e histórica gracias a `BR-13` (el egreso se contabiliza en la sesión y mes en que ocurre la devolución).
  * Protege la inocuidad cosmética: ningún adhesivo, serum o pigmento que haya salido de la tienda (expuesto a calor o humedad externa) vuelve jamás al stock vendible.
* **Desventajas:**
  * Requiere retirar `chk_devolucion_mismo_mes_curso` y `SOLO_DEVOLUCIONES_MES_EN_CURSO`, trasladando la validación de plazo a la capa de servicio Java y a un *trigger* `BEFORE INSERT` en MariaDB (`trg_devolucion_venta_before_insert`).

### Opción B: Ventana móvil de $N$ días aceptando tanto defecto de fábrica como producto intacto en herramientas no perecederas
* **Ventajas:** Permite cambios comerciales post-día en pinzas o espejos.
* **Desventajas:** Introduce complejidad condicional en mostrador y riesgo de reingresar al inventario productos cosméticos cuya cadena de conservación no puede verificarse tras salir de la sucursal.

### Opción C: Mantener la frontera mensual estricta actual
* **Ventajas:** Sin cambios en documentos ni DDL.
* **Desventajas:** Penaliza las compras de fin de mes y mantiene una restricción artificial sin justificación contable real.

---

## 3. Decisión

Se adopta la **Opción A**:
1. Se reemplaza la frontera mensual por el parámetro configurable `DIAS_MAX_DEVOLUCION` (tipo `INT`, rango `1..90`, valor por defecto `15`, módulo `DEVOLUCIONES`).
2. Se retira el parámetro `SOLO_DEVOLUCIONES_MES_EN_CURSO` y la restricción `chk_devolucion_mismo_mes_curso`.
3. La validación `DATEDIFF(DATE(fecha_devolucion), DATE(venta.fecha_pago)) <= DIAS_MAX_DEVOLUCION` se ejecuta de forma obligatoria en la capa de servicio transaccional y en el *trigger* `trg_devolucion_venta_before_insert` de MariaDB.
4. En cancelaciones del **mismo turno (`caja_sesion` abierta)**: si la pieza está intacta, reingresa al lote original; si presenta defecto de fábrica detectado en mostrador, se registra su baja automática en `merma` (`DEFECTO_FABRICA`); si fue abierta o dañada por el cliente sin defecto de origen, se rechaza la cancelación de esa línea.

---

## 4. Consecuencias

* **Integridad contable:** Los reportes mensuales (`RF-22`) reflejan las devoluciones en el periodo en que se desembolsan (`devolucion_venta.anio_mes_operacion`), preservando al 100% los cierres de meses anteriores.
