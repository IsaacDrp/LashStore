# Universidad Nacional Autónoma de México
### Dirección General de Cómputo y de Tecnologías de Información y Comunicación (DGTIC)
### Dirección de Docencia en TIC
### Desarrollo de Sistemas con Tecnología Java

---

# Definición del Sistema

| Nombre del Sistema | Siglas |
| :--- | :--- |
| **Lash Store: Sistema de punto de venta e inventario** | **LSSPVI** |

---

## Definición del sistema

Aplicación web empresarial desarrollada en **Java 21 LTS (`Spring Boot 4.1.2`)** diseñada para la administración integral del inventario por lotes y el punto de venta omnicanal de productos profesionales de belleza y cosméticos (extensiones de pestañas, adhesivos de grado médico, serums, pigmentos y herramientas). El sistema centraliza el control estricto de existencias bajo criterio **FEFO** (*First Expired, First Out*) para productos perecederos y **FIFO** (*First In, First Out*) para herramientas no perecederas, costos históricos por lote y un semáforo dinámico de alertas de caducidad en **4 estados (`NORMAL`, `PREVENTIVA`, `URGENCIA`, `RETIRO`)**. Permite la operación segmentada mediante **4 roles (`ADMIN`, `ALMACEN`, `ASESOR`, `CAJERO`)** con gobierno parametrizable por vista y bitácora inmutable de auditoría (`Append-Only`), facilitando que el personal de atención (en mostrador físico y redes sociales como `WHATSAPP`, `MESSENGER` y `FACEBOOK`) estructure pedidos temporales ("carritos") validados contra el **stock vendible (`stock_vendible`)** con expiración configurable por tipo de canal que son transferidos al módulo de caja para su liquidación atómica, control de mermas con evidencia fotográfica o acta mancomunada, devoluciones dentro de una ventana móvil configurable de días y arqueo ciego de caja.

---

## Definición de requerimientos del Sistema (funcionales, no funcionales, calidad)

### 1. Gestión del Catálogo, Lotes FEFO/FIFO y Semáforo de Caducidad
* **Administración del Catálogo y Lotes (CRUD) (`RF-05`, `RF-06`):** Permitir el registro, modificación, baja lógica y consulta de productos de belleza, códigos de barras (`EAN-13` / interno), indicador `es_perecedero`, categorización cosmética, marcas (con datos de contacto del proveedor/fabricante) y lotes individuales con trazabilidad de costo unitario histórico y fecha de vencimiento (obligatoria cuando `es_perecedero = TRUE` y `NULL` cuando `es_perecedero = FALSE`).
* **Logística de Caducidad y Alertas (Semáforo en 4 Estados) (`BR-04`, `BR-05`, `RF-07`, `RF-08`):** Monitorear de forma activa la fecha de vencimiento de cada lote perecedero mediante evaluación híbrida (*Scheduler* + *Lazy Evaluation*) bajo huso horario `America/Mexico_City`, dando prioridad a los umbrales específicos del producto (`producto.dias_alerta_preventiva` y `producto.dias_advertencia_urgencia`) sobre los umbrales globales por defecto (`DIAS_ALERTA_PREVENTIVA` y `DIAS_ADVERTENCIA_URGENCIA`) y clasificando su estado automáticamente:
  * **Stock Regular (`NORMAL`):** Lote con vigencia óptima (`Días Restantes > dias_alerta_preventiva`) o lote de producto no perecedero (`es_perecedero = FALSE`).
  * **Alerta Preventiva (`PREVENTIVA`):** El lote se aproxima a su fecha de vencimiento (`dias_advertencia_urgencia < Días Restantes <= dias_alerta_preventiva`, ej. ≤ 60 días configurables); se prioriza su visibilidad en el catálogo para incentivar su salida natural bajo rotación FEFO.
  * **Advertencia de Urgencia (`URGENCIA`):** El lote está muy cerca de caducar (`0 < Días Restantes <= dias_advertencia_urgencia`, ej. ≤ 30 días configurables); habilita descuentos o promociones de liquidación (`porcentaje_descuento_urgencia`) **configurados o autorizados exclusivamente por el Administrador (`ADMIN`) o Almacén (`ALMACEN`)** (nunca de forma discrecional por el Asesor ni el Cajero, `BR-06`).
  * **Alerta de Retiro (`RETIRO`):** El lote ha caducado (`fecha_vencimiento <= CURRENT_DATE`); el sistema **excluye inmediatamente sus unidades del `stock_vendible`**, bloquea estrictamente su selección en Carrito y su cobro en POS (`BR-05`, invariante de seguridad no configurable), y exige su baja bajo el concepto de merma (`CADUCIDAD`).
* **Separación entre Existencia Física Total (`stock_total`) y Stock Vendible (`stock_vendible`) (`BR-02`, `BR-09`, `RF-09`, `RF-20`):**
  * **`producto.stock_total` (Existencia Física Total):** Suma exacta de `lote_producto.stock_actual` de todos los lotes activos (`activo = TRUE`) en almacén, incluyendo aquellos en estado `RETIRO` que aún no han sido dados de baja mediante un registro de `merma`.
  * **`stock_vendible` (Existencia Comercialmente Disponible):** Suma de `lote_producto.stock_actual` únicamente de los lotes activos cuyo estado sea `NORMAL`, `PREVENTIVA` o `URGENCIA` (y con `fecha_vencimiento > CURRENT_DATE` cuando `es_perecedero = TRUE`). Toda validación de disponibilidad en Pre-venta, POS y alertas de desabasto opera exclusivamente sobre `stock_vendible`.
* **Control de Stock Mínimo (`RF-20`):** Alertas visuales en el tablero crítico cuando `stock_vendible <= stock_minimo` para prevenir el desabasto comercial de productos clave.

### 2. Proceso de Venta Omnicanal en Dos Estaciones (Pre-venta y POS)
* **Configuración del Carrito Omnicanal (Pre-venta sin Secuestro de Stock) (`BR-02`, `BR-03`, `RF-09`, `RF-10`, `RF-11`):** Permitir la búsqueda ágil de productos y el armado de carritos en estado `PENDIENTE` identificando los **4 canales del catálogo `canal_venta`**: **`MOSTRADOR`** (`requiere_logistica_entrega = FALSE`) y los canales de redes sociales **`WHATSAPP`**, **`MESSENGER`** y **`FACEBOOK`** (`requiere_logistica_entrega = TRUE`, donde capturar `cliente_referencia` es obligatorio). El carrito valida `stock_vendible >= cantidad`, pre-asigna y sugiere el código de lote por **FEFO** (o **FIFO** en no perecederos), pero **no descuenta ni reserva stock físico** hasta su pago en caja y cuenta con un **tiempo de expiración configurable diferenciado por tipo de canal** (`MINUTOS_EXPIRACION_CARRITO_MOSTRADOR`, def. 30 min; `MINUTOS_EXPIRACION_CARRITO_REDES`, def. 120 min) tras el cual cambia automáticamente a `CANCELADO`.
* **Regla de Protección de Precio en Carrito Vigente (`BR-06`, `BR-08`, `RF-13`):** Mientras un carrito `PENDIENTE` no haya expirado (`CURRENT_TIMESTAMP <= fecha_expiracion_carrito`), el precio neto unitario cotizado al cliente se respeta como **precio máximo garantizado** (incluso si al liquidar en POS el lote en `URGENCIA` se agotó y la partición multi-lote asigna piezas de un lote `NORMAL`). Si al cobrar en caja el lote asignado entró en `URGENCIA` con un descuento mayor al cotizado originalmente, se aplica el **precio menor** en beneficio de la clienta.
* **Procesamiento, Partición Multi-Lote, Override Auditado y Liquidación en Caja (POS) (`BR-07`, `BR-08`, `BR-14`, `RF-12`, `RF-13`, `RF-14`):** Interfaz optimizada para recuperar carritos por folio/cliente o realizar venta directa (donde `venta.id_asesor = venta.id_cajero`). Soporta:
  * **Partición automática multi-lote (*Split-Batch FEFO*):** Cuando una compra abarca existencias de dos o más lotes vigentes del mismo producto, divide automáticamente los renglones en `detalle_venta` preservando el costo histórico de cada lote.
  * **Override manual de lote controlado y auditado:** Si el operador entrega físicamente un lote vigente distinto al sugerido por FEFO, el sistema exige capturar un **motivo obligatorio** y registra el evento en `bitacora_auditoria` (`OVERRIDE_LOTE_FEFO`); si el lote elegido manualmente está en `URGENCIA` (con descuento), requiere autorización *in-situ* de `ADMIN` o `ALMACEN`.
  * **Manejo de desabasto sobrevenido al cobrar en Caja:** Si al ejecutar el bloqueo pesimista (`SELECT ... FOR UPDATE`) el `stock_vendible` ya no cubre la cantidad del carrito `PENDIENTE`, el POS detiene el cobro y permite al cajero: (a) ajustar la cantidad al `stock_vendible` disponible con acuerdo del cliente, (b) sustituir el artículo, o (c) cancelar el carrito con motivo `DESABASTO_EN_CAJA`.
  * **Liquidación con método de pago único:** Procesa un método de pago por venta (`EFECTIVO`, `TRANSFERENCIA`, `TARJETA_DEBITO`, `TARJETA_CREDITO`), exige **folio/referencia bancaria** (`referencia_pago`) cuando `requiere_referencia_bancaria = TRUE`, y ejecuta el descuento atómico de `lote_producto.stock_actual` y `producto.stock_total`.
* **Corte de Caja con Arqueo Ciego (`BR-14`, `RF-15`):** Al cerrar la sesión de caja (`ABIERTA -> CERRADA`), el cajero ingresa a ciegas el efectivo físico contado (`monto_final_efectivo_real`) sin visualizar el monto esperado por el sistema (`monto_final_efectivo_esperado`), registrando automáticamente la diferencia (`diferencia_efectivo`). Si `|diferencia_efectivo| > TOLERANCIA_DESCUADRE_CAJA_MXN` (def. `0.00 MXN`), el sistema exige nota justificativa y emite alerta de auditoría al Administrador.

### 3. Protocolo de Mermas Diferibles y Devoluciones con Evidencia Multimedia
* **Mermas Diferibles con SLA Diario, Evidencia Fotográfica y Protocolo para Faltantes (`BR-10`, `BR-11`, `RF-16`, `RF-17`, `RF-18`):** Soporta bajas por `CADUCIDAD`, `DANO_FISICO`, `DEFECTO_FABRICA` y `AJUSTE_FALTANTE`.
  * Al iniciar la merma (`PENDIENTE_EVIDENCIA`) se descuenta inmediatamente el stock (`lote_producto.stock_actual` y `producto.stock_total`) para evitar ventas accidentales, permitiendo diferir la carga de evidencias dentro del mismo día antes de la hora límite (`HORA_LIMITE_EVIDENCIA_MERMA`, def. `21:00` hrs).
  * **Requisitos probatorios diferenciados por motivo:** Para `CADUCIDAD`, `DANO_FISICO` y `DEFECTO_FABRICA` se exige subir al menos `MINIMO_FOTOS_EVIDENCIA_MERMA` (def. `1`) fotografías del producto y su código de lote. Para **`AJUSTE_FALTANTE`** (donde la pieza no existe físicamente), se exige **doble validación mancomunada (`ALMACEN` que reporta + autorización PIN de `ADMIN` en `id_usuario_autoriza_merma`)** y adjuntar en `evidencia_archivo` la fotografía o escaneo del **Acta de Conteo Físico firmada por ambos responsables**.
  * **Vigilancia de SLA y Regularización Extemporánea:** Si se rebasa la hora límite sin completar la evidencia, el registro pasa a `INCUMPLIDA`, marca `alerta_admin_enviada = TRUE` y dispara una **Alerta Urgente al Administrador**. Una merma `INCUMPLIDA` puede transicionar posteriormente a `COMPLETADA` mediante la carga extemporánea de la evidencia y revisión de `ADMIN`, conservando permanentemente la marca `alerta_admin_enviada = TRUE` y `fecha_completado > fecha_limite_evidencia` en la bitácora y en el cálculo del `KPI-04`.
* **Política Escalonada de Cancelaciones y Devoluciones (`BR-12`, `BR-13`, `RF-19`):**
  * **Carritos `PENDIENTE`:** Cancelación libre manual por el asesor/cajero o automática por expiración (`PENDIENTE -> CANCELADO`), sin impacto en inventario ni en caja.
  * **Ventas `PAGADO` en el mismo turno (Sesión de Caja `ABIERTA`):** Cancelación ejecutada por el Cajero y **autorizada exclusivamente por `ADMIN` mediante PIN *in-situ*** (`RF-02`).
    * Si la pieza está **100% intacta y sellada**, se anula el cobro en la sesión activa y la cantidad reingresa al lote original (`lote_producto.stock_actual` y `producto.stock_total`).
    * Si la pieza presenta **defecto de fábrica detectado en mostrador** (`DEFECTO_FABRICA`), se reembolsa en la sesión activa y el sistema genera automáticamente su baja en `merma` sin reintegrarla al stock vendible.
    * Si la pieza fue **abierta o dañada por el cliente** sin defecto de origen, se rechaza la cancelación por higiene cosmética.
  * **Devoluciones Post-Día por Garantía Técnica (Ventana Móvil de $N$ Días):** Permitidas para ventas en estado `PAGADO` dentro de una **ventana móvil configurable de `DIAS_MAX_DEVOLUCION` días naturales (por defecto `15` días, rango `1..90`) contados a partir de `venta.fecha_pago`**, sin importar si la venta ocurrió en el mes calendario inmediato anterior, y **únicamente por motivo de defecto técnico de fábrica (`DEFECTO_FABRICA`)**. La inmutabilidad histórica queda protegida por `BR-13`: la `caja_sesion` original cerrada jamás se modifica; el reembolso afecta la `caja_sesion` activa del día actual, exige autorización de `ADMIN`, reporte completo con al menos `MINIMO_FOTOS_EVIDENCIA_DEVOLUCION` (def. `2`) fotografías en `Blob Storage` y envía automáticamente la pieza defectuosa a `merma`.

### 4. Seguridad, Gobierno Contextual y Auditoría
> **Orden de implementación:** La capa de seguridad (`Spring Security 6`, autenticación RBAC `RF-01`, elevación *in-situ* por PIN `RF-02` y *rate-limiting* `RNF-08`) se implementa **al final de todo**, una vez construidos y validados los módulos funcionales y reportes. Durante las iteraciones previas los endpoints operan sin bloqueo de autenticación/autorización, conservando el `id_usuario` explícito para auditoría y trazabilidad.

* **Separación Estricta de Funciones por Roles (`RF-01`, `RF-02`, `RF-03`):**
  * **Administrador General (`ADMIN`):** Acceso total, parametrización de variables operativas directamente desde la vista de cada módulo (`modulo_sistema`), autorización exclusiva mediante PIN *in-situ* de cancelaciones en caja, devoluciones post-día y mermas por `AJUSTE_FALTANTE`, auditoría financiera, conciliación bancaria y atención de alertas de incumplimiento.
  * **Gestión de Inventario (`ALMACEN`):** Altas y modificaciones de productos y lotes, configuración/autorización de descuentos en lotes de `URGENCIA` (`BR-06`) y gestión documentada de mermas (sin permisos para autorizar cancelaciones de ventas ni devoluciones de efectivo en caja).
  * **Asesor de Ventas (`ASESOR`):** Consulta de catálogo (`stock_vendible`), verificación de código de lote FEFO/FIFO y estructuración de carritos en piso y redes sociales (sin permisos para alterar precios ni cobrar).
  * **Operador de Ventas (`CAJERO`):** Apertura de sesión única de caja activa garantizada a nivel de índice único por la columna generada `cajero_abierto_uq`, cobro de carritos/ventas directas, registro de referencias bancarias y arqueo ciego al cierre.
* **Elevación In-Situ Protegida y Bitácora Inmutable (`Append-Only`) (`BR-15`, `RF-02`, `RF-04`, `RNF-07`, `RNF-08`):** Soporte de autorización en mostrador mediante PIN/credenciales de supervisor con límite de intentos fallidos (`MAX_INTENTOS_PIN_SUPERVISOR`, def. 3 intentos antes de bloqueo temporal de 15 minutos) y registro inmutable en `bitacora_auditoria` (protegido contra `UPDATE`/`DELETE` por permisos de BD y *triggers* SQL) ante cualquier cambio de configuración, precio, descuento, *override* manual de lote FEFO, merma, devolución o arqueo de caja.

---

### Requerimientos No Funcionales y de Calidad
* **Arquitectura Modular Desacoplada y Stack Tecnológico (`RNF-04`):** Aplicación construida en **Java 21 LTS** con **Spring Boot 4.1.2**, **Spring Security 6** (`BCrypt` costo 12), **API REST con DTOs (`Spring Web MVC` / `@RestController` + `Bean Validation`)**, persistencia híbrida (**Spring Data JPA / Hibernate** para catálogos + **JDBC / Pessimistic Locking** para el motor transaccional FEFO/POS) y base de datos **MariaDB 11 (`InnoDB`)** normalizada en **Tercera Forma Normal (3FN) con desnormalización controlada**.
* **Consistencia Transaccional ACID y Protocolo Único de Bloqueo Pesimista (`RNF-01`):** Uso de motor `InnoDB` con aislamiento `READ COMMITTED` / `REPEATABLE READ` y una **jerarquía única de bloqueo pesimista determinista (`SELECT ... FOR UPDATE`)**: primero se bloquea `producto` (`ORDER BY id_producto ASC`) y luego `lote_producto` estrictamente por clave primaria (`ORDER BY id_lote_producto ASC`), calculando el orden FEFO/FIFO en memoria en Java para erradicar condiciones de carrera (*race conditions*), *overselling* y *deadlocks* `AB-BA` entre ventas y mermas concurrentes.
* **Motor Híbrido de Reglas Temporales y Estandarización de Zona Horaria (`RNF-02`, `RNF-06`):** Evaluación combinada mediante `@Scheduled` en segundo plano y validación reactiva (*Lazy Evaluation*) operando estrictamente bajo el huso horario **`America/Mexico_City`** configurado de forma persistente en el servidor MariaDB (`default-time-zone = 'America/Mexico_City'` en `my.cnf` con tablas IANA cargadas mediante `mariadb-tzinfo-to-sql`), en la URL de conexión JDBC del driver **MariaDB Connector/J 3.x** (`jdbc:mariadb://.../lash_store?timezone=America/Mexico_City`) y en el arranque de la JVM (`-Duser.timezone=America/Mexico_City`), garantizando consistencia absoluta en `CURRENT_DATE`, expiración de carritos y corte diario de SLA (`21:00` hrs).
* **Almacenamiento Multimedia Desacoplado (`Garage Blob Storage` + `imgproxy`) (`RNF-03`, `RNF-05`):** Cero almacenamiento de binarios (`BLOB`) en la base de datos relacional. Las fotografías de mermas y devoluciones residen en **Garage (compatible con S3)**, se sirven optimizadas en formato `WebP` en `< 200 ms` mediante **`imgproxy`** (orquestados vía `docker-compose.yml`) y se referencian en `evidencia_archivo` con validación criptográfica `SHA-256`.
* **Inmutabilidad en Base de Datos, Respaldos y Contingencia Operativa (`RNF-07`, `RNF-09`, `RNF-10`):**
  * Protección `Append-Only` de `bitacora_auditoria` y bloqueo de modificación o borrado de sesiones de caja `CERRADA` (usando comparación *null-safe* `NOT (NEW.col <=> OLD.col)` en `trg_caja_sesion_inmutable_update`, bloqueo de borrado en `trg_caja_sesion_no_delete`, y validación de sesión abierta en `venta` mediante `trg_venta_validar_caja_bi`/`bu` y en `devolucion_venta` mediante `trg_devolucion_venta_before_insert`, sumando **9 triggers** en MariaDB) y privilegios SQL restringidos (`RNF-07`).
  * Política de respaldos diarios automatizados **3-2-1** de MariaDB (`mysqldump --single-transaction`) y del bucket de `Garage` con `RPO <= 24 horas` y `RTO <= 2 horas` (`RNF-09`).
  * Operación continua en red local (`LAN`) ante caídas de Internet y protocolo de **Talonario Físico de Contingencia Foliado** (con verificación visual obligatoria de caducidad y código de lote) ante indisponibilidad temporal del servidor (`RNF-10`).

---

## Alcance del Sistema y Plan de Entrega (12 Semanas)

El sistema gobierna la operación integral de una sucursal de productos de belleza (mostrador presencial y pedidos gestionados por redes sociales con logística de entrega manual). El alcance entregable del Diplomado comprende los **6 módulos funcionales (`RF-01` a `RF-22`), las 24 tablas del modelo relacional y el despliegue en contenedores (`MariaDB` + `Garage` + `imgproxy`)**, ejecutados en un plan de **12 semanas (6 iteraciones quincenales)** que inicia en las Semanas 1–2 con un **Walking Skeleton** funcional de extremo a extremo (sin capa de seguridad inicial) y concluye implementando la **capa de seguridad completa (`Spring Security 6`, RBAC `RF-01`, PIN *in-situ* `RF-02` y `RNF-08`) al final de todo**.

> **Exclusiones del MVP (Diferidas a Fase Post-MVP / Release 2.0+):** No incluye padrón/CRM de clientes ni listas de precios de mayoreo, pagos mixtos divididos en un mismo ticket, catálogo de proveedores ni módulo de órdenes de compra, pasarelas de cobro automatizadas en línea, bots conversacionales automáticos de redes sociales (Webhooks de Meta), conciliación automática SPEI/CoDi, impresión térmica de etiquetas QR por lote ni timbrado fiscal de facturación electrónica (`CFDI 4.0`).

---

## Estructura de Datos Normalizada (24 Tablas en 3FN con Desnormalización Controlada — `IADRP_DDL.sql`)

El esquema relacional consta exactamente de **24 tablas** (`6 + 9 + 4 + 5 = 24`), **1 vista operativa (`v_inventario_stock_vendible`)** y **9 triggers** en motor `InnoDB`:

1. **Seguridad y Gobierno (6 tablas):** `rol`, `usuario`, `usuario_rol`, `modulo_sistema`, `configuracion_sistema`, `bitacora_auditoria`.
2. **Catálogos de Dominio en 3FN (9 tablas):** `categoria`, `marca`, `estado_alerta`, `estado_caja`, `estado_venta`, `canal_venta`, `metodo_pago`, `motivo_merma`, `estado_merma`.
3. **Inventario, Lotes y Evidencias (4 tablas):** `producto`, `lote_producto`, `merma`, `evidencia_archivo`.
4. **Caja, POS y Garantías (5 tablas):** `caja_sesion` (con columna virtual generada `cajero_abierto_uq` e índice `UNIQUE`), `venta`, `detalle_venta` (con restricción compuesta `UNIQUE(id_venta, id_producto, id_lote_producto)` y FK compuesta hacia `lote_producto`), `devolucion_venta`, `detalle_devolucion`.

> **Declaración de Desnormalización Controlada:** Aunque todas las entidades de dominio respetan la Tercera Forma Normal (3FN), se mantienen de forma deliberada tres conjuntos de atributos derivados por razones de rendimiento (`< 300 ms` en buscador POS) e inmutabilidad de cierres contables: (1) `producto.stock_total` (sincronizado dentro de la misma transacción ACID con `SELECT ... FOR UPDATE` en cada movimiento de `lote_producto.stock_actual`), (2) `lote_producto.id_estado_alerta` (materializado por el motor híbrido *Scheduler* + *Lazy Evaluation* para indexación en `idx_lote_producto_fefo`), y (3) los montos acumulados de cierre en `caja_sesion` e importes de línea en `detalle_venta` y `merma` (congelados como *snapshot* financiero histórico).

---

## Reportes Requeridos

1. **Reporte de Existencias e Inventario General por Lote (FEFO/FIFO) (`RF-21`):** Estatus actual de la existencia física (`stock_total`), el stock comercialmente disponible (`stock_vendible`) y el desglose por lote para planeación de compras.
2. **Tablero Crítico de Caducidad, Stock Bajo y SLA de Mermas (`RF-20`):** Filtro prioritario que consolida lotes en `URGENCIA` o `RETIRO`, productos con `stock_vendible <= stock_minimo` y mermas en estado `PENDIENTE_EVIDENCIA` o `INCUMPLIDA`.
3. **Reporte Auditado de Mermas y Devoluciones (con Visor `imgproxy`) (`RF-21`):** Historial filtrable de bajas y garantías con sus fotografías de evidencia (o actas firmadas en `AJUSTE_FALTANTE`), hash `SHA-256`, responsable, autorizador y monto de pérdida.
4. **Cierre de Caja Diario (Arqueo Ciego) y Consolidado Mensual (`RF-22`):** Resumen de ingresos por canal (`MOSTRADOR`, `WHATSAPP`, `MESSENGER`, `FACEBOOK`) y método de pago (con referencias bancarias para conciliación), diferencia de arqueo ciego frente a `TOLERANCIA_DESCUADRE_CAJA_MXN` y cálculo desglosado en dos niveles **(por Sesión de Caja y por Día/Mes Calendario)** contabilizando el costo de las piezas destruidas por devolución sin doble resta:
   * **Ganancia Neta de Sesión de Caja (`caja_sesion.total_ganancia_neta`):** Resta el `monto_reembolsado` completo de cada devolución procesada en el turno (lo cual anula el margen bruto de la venta original y descuenta exactamente el `costo_compra_unitario` de la pieza defectuosa enviada a merma):
     $$\text{Ganancia Sesión} = \sum_{\text{líneas pagadas}} \text{cantidad} \times (\text{precio\_venta\_unitario}_{\text{bruto}} - \text{descuento\_unitario} - \text{costo\_compra\_unitario}) - \sum_{\text{devoluciones en la sesión}} \text{monto\_reembolsado}$$
   * **Utilidad Neta Operativa (Diaria y Consolidada Mensual):** Dado que el costo de las piezas devueltas y enviadas a merma ya quedó descontado en `Ganancia Sesión`, en el estado de resultados del periodo solo se restan las **mermas directas de almacén/mostrador** que no provienen de una devolución (`NOT EXISTS` contra `detalle_devolucion.id_merma_generada`):
     $$\text{Utilidad Neta Periodo} = \sum \text{Ganancia Neta de Sesiones del Periodo} - \sum_{\neg\exists\, dd \,:\, dd.\text{id\_merma\_generada} = m.\text{id\_merma}} \text{monto\_total\_perdida}_m$$

---

## Módulos del Sistema

| Código Módulo | Nombre del Módulo | Descripción Funcional y Parámetros Gobernables en Vista |
| :--- | :--- | :--- |
| **`GLOBAL`** | **Usuarios, Seguridad y Auditoría** | Autenticación multi-rol, elevación *in-situ* por PIN de supervisor con bloqueo tras `MAX_INTENTOS_PIN_SUPERVISOR` (`3`) intentos fallidos (`MINUTOS_BLOQUEO_PIN_SUPERVISOR = 15`), configuración de sucursal (`EMPRESA_NOMBRE`, `MONEDA_DEFECTO`, `ZONA_HORARIA_OPERATIVA`) y consulta de `bitacora_auditoria`. |
| **`INVENTARIO`** | **Inventario, Lotes y Caducidades** | Alta de mercancía y lotes FEFO/FIFO, semáforo algorítmico en 4 estados y configuración en vista de umbrales por defecto (`DIAS_ALERTA_PREVENTIVA`, `DIAS_ADVERTENCIA_URGENCIA`) y descuento sugerido de salida (`DESCUENTO_URGENCIA_DEFAULT_PCT`), con precedencia de los umbrales específicos de cada `producto`. |
| **`PREVENTA_CARRITO`** | **Atención Omnicanal y Carrito** | Buscador ágil para asesores sobre `stock_vendible` (`MOSTRADOR`, `WHATSAPP`, `MESSENGER`, `FACEBOOK`), sugerencia de lote FEFO/FIFO, protección de precio cotizado en carrito vigente y configuración de `MINUTOS_EXPIRACION_CARRITO_MOSTRADOR` y `MINUTOS_EXPIRACION_CARRITO_REDES`. |
| **`CAJA_POS`** | **Punto de Venta y Corte de Caja** | Recuperación de carritos, cobro con partición multi-lote (*Split-Batch*), *override* manual de lote con motivo auditado, resolución de desabasto en caja, captura de referencia bancaria, arqueo ciego y configuración de `ARQUEO_CIEGO_ACTIVO` y `TOLERANCIA_DESCUADRE_CAJA_MXN`. |
| **`MERMAS`** | **Control de Mermas y SLA Fotográfico** | Baja atómica inmediata, flujo diferible durante el día con fotos en `Garage` + `imgproxy` (o doble firma y acta en `AJUSTE_FALTANTE`), regularización auditada de mermas `INCUMPLIDA` y configuración en vista de `HORA_LIMITE_EVIDENCIA_MERMA` y `MINIMO_FOTOS_EVIDENCIA_MERMA`. |
| **`DEVOLUCIONES`** | **Garantías y Devoluciones** | Gestión de cancelaciones en turno abierto (autorizadas exclusivamente por `ADMIN`) y devoluciones post-día por defecto de fábrica dentro de la ventana móvil `DIAS_MAX_DEVOLUCION` (def. 15 días) con mínimo `MINIMO_FOTOS_EVIDENCIA_DEVOLUCION` (def. 2) fotos y generación automática de merma. |

---

## Control del Documento

| Campo | Valor |
| :--- | :--- |
| **Responsable del Sistema (Autor)** | Isaac Abraham De Ramón Pérez |
| **Aprobó** | Isaac Abraham De Ramón Pérez (Product Owner) |
| **Versión consolidada** | MVP Release 1.0 |
| **Código del Documento** | `DDTIC_DSJ_IE_2026` |
