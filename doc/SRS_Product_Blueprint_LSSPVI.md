# Especificación de Requerimientos de Software (SRS) & Architecture Blueprint
## Proyecto: Lash Store — Sistema de Punto de Venta e Inventario (LSSPVI)

| Metadato | Valor |
| :--- | :--- |
| **Nombre del Sistema** | Lash Store: Sistema de Punto de Venta e Inventario |
| **Siglas** | **LSSPVI** |
| **Código de Documento** | `DDTIC_DSJ_SRS_LSSPVI_2026` |
| **Product Owner / Tech Lead** | Isaac Abraham De Ramón Pérez |
| **Aprobó** | Isaac Abraham De Ramón Pérez (Product Owner) |
| **Estado del Documento** | Especificación consolidada del MVP (Release 1.0) |
| **Fecha de Emisión** | Noviembre 2026 |
| **Idioma, Moneda y Zona Horaria** | Español (`es-MX`) / Peso Mexicano (`MXN`) / `America/Mexico_City` |

---

## 1. Resumen Ejecutivo y Objetivos de Negocio (KPIs de Éxito)

### 1.1 Visión del Producto y Problema de Negocio
**Lash Store (LSSPVI)** es una aplicación web empresarial desarrollada en **Java 21 LTS (`Spring Boot 4.1.2`)** diseñada para gobernar de extremo a extremo la operación comercial, el inventario por lotes perecederos y no perecederos, y el control financiero de una tienda especializada en insumos profesionales de belleza y cosmética (extensiones de pestañas, adhesivos de grado médico, serums, pigmentos y herramientas de precisión).

El sistema resuelve cuatro dolores críticos que erosionan la rentabilidad del negocio:
1. **Pérdida financiera por caducidad de insumos perecederos:** Los adhesivos, serums y pigmentos tienen ventanas de vida útil estrictas; vender un insumo vencido destruye la reputación técnica ante las *lashistas*, mientras que no rotarlo a tiempo convierte el capital de trabajo en pérdida total (merma).
2. **Cuellos de botella en mostrador y fricción omnicanal (`WHATSAPP` / `MESSENGER` / `FACEBOOK`):** En horas pico, cuando la misma persona asesora técnicamente y cobra, se forman filas y se pierden ventas. En paralelo, el flujo constante de cotizaciones por redes sociales genera "secuestro de inventario" (apartados informales que nunca se pagan) o desabasto cruzado con el mostrador físico.
3. **Fugas patrimoniales, mermas no auditadas y descuentos discrecionales:** Ausencia de evidencia documental/fotográfica cuando se reportan productos dañados, faltantes o garantías, así como falta de control sobre quién autoriza precios de liquidación o quién cambia manualmente un lote sugerido por FEFO.
4. **Incertidumbre en el corte de caja y cierres contables:** Falta de trazabilidad en pagos por transferencia bancaria, arqueos de efectivo susceptibles a ajustes manuales y riesgo de alterar sesiones de caja históricas cerradas ante devoluciones posteriores.

> [!IMPORTANT]
> **Principio Rector de Gobierno Parametrizable por Contexto vs. Invariantes de Seguridad (`BR-01`):**
> Toda variable operativa que gobierne tiempos, umbrales, porcentajes, límites o requisitos de validación en los flujos de negocio **debe ser configurable en caliente por el Administrador directamente desde la vista del módulo correspondiente** (`GLOBAL`, `INVENTARIO`, `PREVENTA_CARRITO`, `CAJA_POS`, `MERMAS`, `DEVOLUCIONES`), quedando cada cambio registrado en una bitácora de auditoría inmutable. Por el contrario, las **invariantes de integridad y seguridad** (como el bloqueo absoluto de lotes caducados `BR-05`, el no-secuestro de stock en pre-venta `BR-02` y la inmutabilidad de sesiones de caja cerradas `BR-13`) están blindadas en código y base de datos y **no pueden desactivarse por configuración**.

### 1.2 Objetivos Estratégicos y KPIs de Éxito

| ID KPI | Indicador Clave de Desempeño (KPI) | Fórmula / Métrica de Medición | Línea Base (Método de Captura) | Meta Operativa |
| :--- | :--- | :--- | :--- | :--- |
| **KPI-01** | **Reducción de Merma por Caducidad** | `(Costo de Lotes dados de baja por CADUCIDAD en el Mes / Valor Total del Inventario Promedio del Mes) × 100` | Por medir: levantamiento físico de inventario en `Semana 0` previo al arranque productivo. | `< 1.5%` mensual mediante salida anticipada en ventana de `PREVENTIVA` / `URGENCIA`. |
| **KPI-02** | **Tasa de Conversión de Carritos Pre-venta → Pago por Canal** | `(Carritos liquidados en estado PAGADO por canal / Total de carritos creados [PAGADO + CANCELADO] por canal) × 100` | Por medir: muestreo basal durante los primeros `15 días` de operación productiva desglosado por `canal_venta`; el bloqueo de unidades en pre-venta es `0` por invariante `BR-02`. | `≥ 85%` de conversión en `MOSTRADOR` y `≥ 60%` en canales de redes sociales (`requiere_logistica_entrega = TRUE`). |
| **KPI-03** | **Exactitud de Arqueo de Caja (Arqueo Ciego)** | `\|monto_final_efectivo_real − monto_final_efectivo_esperado\| <= TOLERANCIA_DESCUADRE_CAJA_MXN` | Por medir: registro de cierres de caja de las primeras `2 semanas` de operación con `TOLERANCIA_DESCUADRE_CAJA_MXN = 0.00 MXN`. | Desviación dentro del umbral `TOLERANCIA_DESCUADRE_CAJA_MXN` (def. `0.00 MXN`) en el `≥ 98%` de las sesiones de caja cerradas. |
| **KPI-04** | **Cumplimiento de Protocolo de Merma en SLA Diario** | `(Mermas completadas dentro del plazo [fecha_completado <= fecha_limite_evidencia] / Total de mermas iniciadas en el periodo) × 100` | Por medir: medición continua desde el día 1 de operación frente a trazabilidad manual previa. | `100%` de mermas documentadas con evidencia válida antes de `HORA_LIMITE_EVIDENCIA_MERMA` (`21:00` hrs). *(Las mermas que pasen a `INCUMPLIDA` cuentan como fallo de SLA aunque se regularicen después).* |
| **KPI-05** | **Integridad de Rotación FEFO y Exactitud por Lote** | **En POS:** `(1 − [Líneas con Override Manual de Lote / Total de líneas vendidas]) × 100`<br>**En Almacén:** `(Lotes auditados sin descuadre físico cruzado / Total de lotes en conteo cíclico semanal) × 100` | Por medir: conteo cíclico físico inicial en `Semana 0` y primera semana verificando coincidencia entre `lote_producto.stock_actual` y existencia física por `codigo_lote` en anaquel. | `≥ 95%` de apego a la sugerencia FEFO en POS y `≥ 95%` de exactitud física por lote en auditorías cíclicas semanales. |
| **KPI-06** | **Tiempo de Liquidación en Caja (POS)** | `Timestamp(fecha_pago) − Timestamp(Recuperación de Folio en Caja)` | Por medir: cronometraje presencial de `30 transacciones` en mostrador previo a la separación en dos estaciones. | `< 45 segundos` (p95) por transacción pre-armada en mostrador. |

---

## 2. Mapa de Procesos de Negocio y Máquinas de Estado

### 2.1 Proceso 1: Recepción Directa de Mercancía, Alta de Lotes FEFO/FIFO y Semáforo de Caducidad (`ADR-004`)
El inventario se gestiona por **Lotes Trazables (`lote_producto`)** con su propio costo de adquisición histórico y fecha de vencimiento (para productos perecederos, `es_perecedero = TRUE`) o fecha de ingreso para rotación **FIFO** (en herramientas no perecederas, `es_perecedero = FALSE`). Conforme a `ADR-004`, en el MVP la recepción es directa contra `lote_producto` y `marca`.

```mermaid
flowchart TD
    A["Llegada física de mercancía a Almacén"] --> B{"¿El producto ya existe en Catálogo?"}
    B -- "No" --> C["Registrar Producto (EAN-13, Marca, Categoría, es_perecedero, Stock Mínimo, Umbrales particulares)"]
    B -- "Sí" --> D["Registrar nuevo Lote (Código Lote, Cantidad, Costo Unitario, Fecha Vencimiento si es_perecedero=TRUE)"]
    C --> D
    D --> E["Transacción ACID (SELECT FOR UPDATE): Incrementar lote_producto.stock_actual y producto.stock_total"]
    E --> F{"¿producto.es_perecedero == TRUE?"}
    F -- "No (Herramienta)" --> G["Estado permanente NORMAL (Rotación FIFO por fecha_ingreso)"]
    F -- "Sí (Cosmético/Adhesivo)" --> H["Motor Híbrido evalúa Días Restantes vs. Umbrales de producto (prioridad sobre global)"]
    H --> I["Estado NORMAL (> dias_alerta_preventiva): Suma a stock_vendible"]
    H --> J["Estado PREVENTIVA (<= dias_alerta_preventiva): Prioridad visual FEFO + Suma a stock_vendible"]
    H --> K["Estado URGENCIA (<= dias_advertencia_urgencia): Habilita descuento Admin/Almacén + Suma a stock_vendible"]
    H --> L["Estado RETIRO (<= 0 Días / Vencido): Excluido de stock_vendible, bloqueo en POS y exigencia de Merma"]
```

### 2.2 Proceso 2: Venta Omnicanal en Dos Fases (Mostrador Físico y Redes Sociales)
Separa la labor consultiva de la transacción financiera para los 4 canales del catálogo `canal_venta`: `MOSTRADOR`, `WHATSAPP`, `MESSENGER` y `FACEBOOK`. Incorpora la validación sobre **`stock_vendible`**, la **Regla de Protección de Precio en Carrito Vigente**, las rutas de resolución ante **desabasto sobrevenido al momento del cobro** y el **protocolo único de bloqueo pesimista por clave primaria con ordenamiento FEFO/FIFO en memoria** (`ADR-007`).

```mermaid
sequenceDiagram
    autonumber
    actor Cliente as Clienta (Mostrador o WhatsApp/Messenger/FB)
    participant Asesor as Asesor de Ventas (Pre-venta)
    participant Sistema as LSSPVI (Motor Negocio + BD)
    participant Cajero as Operador de Ventas (Caja)

    Cliente->>Asesor: Solicita productos (en piso o por chat de redes sociales)
    Asesor->>Sistema: Busca productos (Nombre, Código de Barras, Categoría o Marca)
    Sistema-->>Asesor: Muestra stock_vendible (excluyendo RETIRO), prioriza Preventiva/Urgencia y sugiere Lote FEFO/FIFO
    Asesor->>Sistema: Arma Carrito seleccionando canal (MOSTRADOR, WHATSAPP, MESSENGER o FACEBOOK) y cliente_referencia
    Sistema-->>Asesor: Valida stock_vendible >= cantidad, pre-asigna lotes FEFO y genera venta PENDIENTE con expiración según canal
    alt Carrito abandonado (CURRENT_TIMESTAMP > fecha_expiracion_carrito)
        Sistema->>Sistema: Scheduler / Lazy Eval cambia estado a CANCELADO automáticamente (precio cotizado pierde vigencia)
    else Cliente confirma y pasa a Pago dentro de la vigencia del carrito
        Cliente->>Cajero: Presenta Folio de Pedido y realiza el pago (1 método de pago — ADR-003)
        Cajero->>Sistema: Recupera Folio en POS, confirma lote físico (o registra Override con motivo auditado) y Método de Pago
        opt Pago con Transferencia o Tarjeta (requiere_referencia_bancaria = TRUE)
            Cajero->>Sistema: Captura referencia_pago obligatoria
        end
        Sistema->>Sistema: Transacción ACID (SELECT FOR UPDATE en producto id_producto ASC y lote_producto id_lote_producto ASC — ADR-007): Revalida stock_vendible
        alt stock_vendible suficiente en lotes vigentes
            Sistema->>Sistema: Ordena FEFO/FIFO en memoria, aplica Split-Batch, respeta precio máximo garantizado (o menor si entró en URGENCIA), descuenta stock_actual y stock_total y pasa a PAGADO
            Sistema-->>Cajero: Emite comprobante de venta
        else Desabasto sobrevenido (stock_vendible < cantidad solicitada)
            Sistema-->>Cajero: Bloquea cobro e informa unidades faltantes
            Cajero->>Sistema: Ejecuta ruta elegida por clienta: (a) Ajustar cantidad al stock_vendible actual, (b) Sustituir producto, o (c) Cancelar carrito (DESABASTO_EN_CAJA)
        end
    end
```

### 2.3 Proceso 3: Gestión de Mermas Diferibles con SLA Diario, Protocolo para `AJUSTE_FALTANTE` y Regularización de `INCUMPLIDA`

1. **Detección e Inicio Inmediato (`PENDIENTE_EVIDENCIA`):**
   - Cuando `ALMACEN` o `ADMIN` detecta un lote en estado de `RETIRO` (`CADUCIDAD`), o ocurre un `DANO_FISICO`, `DEFECTO_FABRICA` o `AJUSTE_FALTANTE`, inicia el registro de merma seleccionando producto, lote (validado mediante FK compuesta `(id_producto, id_lote_producto)`) y cantidad.
   - **Efecto transaccional inmediato (`BR-10`):** En ese mismo instante se descuenta atómicamente `lote_producto.stock_actual` y `producto.stock_total` para impedir que el artículo sea vendido.
2. **Diferenciación Probatoria según Motivo de Merma:**
   - **Para `CADUCIDAD`, `DANO_FISICO` y `DEFECTO_FABRICA`:** Se exige adjuntar mínimo `MINIMO_FOTOS_EVIDENCIA_MERMA` (def. `1`) fotografías del producto físico dañado/vencido mostrando su etiqueta de lote, almacenadas en `Garage` y servidas vía `imgproxy`.
   - **Para `AJUSTE_FALTANTE` (pieza físicamente inexistente):** Dado que no es posible fotografiar un objeto extraviado, el sistema exige **doble validación mancomunada** (`id_usuario` de `ALMACEN` que reporta + autorización *in-situ* por PIN de un `ADMIN` registrada en `merma.id_usuario_autoriza_merma`) y adjuntar en `evidencia_archivo` la fotografía o escaneo del **Acta de Conteo Físico de Inventario firmada por ambos usuarios**.
3. **Ventana Diferible Durante el Día (`SLA` Diario) y Transición a `INCUMPLIDA`:**
   - El responsable tiene hasta la hora límite diaria configurada (`HORA_LIMITE_EVIDENCIA_MERMA`, def. `21:00` hrs en zona `America/Mexico_City`) para completar la carga de evidencia y observaciones, pasando el registro a `COMPLETADA` (`fecha_completado = CURRENT_TIMESTAMP`).
   - Si el reloj rebasa `fecha_limite_evidencia` sin haberse completado los requisitos, el motor híbrido cambia el estado a `INCUMPLIDA`, marca `alerta_admin_enviada = TRUE` y dispara una **Alerta Urgente en el Tablero del Administrador**.
4. **Resolución y Regularización de Mermas en Estado `INCUMPLIDA`:**
   - `INCUMPLIDA` es un **estado de excepción auditable, no un bloqueo permanente**. Para cerrar el incidente, `ALMACEN` o `ADMIN` debe cargar la evidencia faltante (o el acta administrativa de sanción/descuento si el empleado extravió el insumo dañado) junto con la autorización de `ADMIN` (`id_usuario_autoriza_merma`).
   - Al hacerlo, la merma transiciona de `INCUMPLIDA -> COMPLETADA` registrando `fecha_completado = CURRENT_TIMESTAMP` (que será `> fecha_limite_evidencia`) y conservando de forma inmutable `alerta_admin_enviada = TRUE` y el evento en `bitacora_auditoria`, de modo que el incumplimiento original sigue contabilizándose en `KPI-04`.

### 2.4 Proceso 4: Política Escalonada de Cancelaciones y Devoluciones en Ventana Móvil (`ADR-001`)

Concilia la higiene cosmética y el trato justo a las clientas con la inmutabilidad absoluta de las sesiones de caja históricas (`BR-13`).

```mermaid
flowchart TD
    A["Solicitud de Cancelación o Devolución"] --> B{"¿En qué estado se encuentra la operación?"}
    B -- "1. Carrito PENDIENTE" --> C["Cancelación Libre (Manual por Asesor/Cajero o Automática por Expiración)"]
    C --> D["Estado pasa a CANCELADO (Sin impacto en stock ni en caja)"]

    B -- "2. Venta PAGADO (Mismo Turno / Caja ABIERTA)" --> E["Exige autorización por PIN de ADMIN (Separación de Funciones RF-02)"]
    E --> F{"¿Cuál es el estado físico de la pieza?"}
    F -- "a) 100% Intacta y Sellada" --> G["Transacción ACID: Anula cobro en caja_sesion activa, venta pasa a CANCELADO y reintegra piezas al lote original"]
    F -- "b) Defecto de Fábrica detectado en mostrador" --> H["Se procesa garantía: Reembolsa en caja_sesion activa y genera baja automática en MERMA (DEFECTO_FABRICA) sin volver al stock vendible"]
    F -- "c) Abierta o dañada por el cliente" --> I["RECHAZO: Por higiene cosmética no procede cancelación de pieza alterada por cliente"]

    B -- "3. Venta PAGADO (Post-Día / Caja Original CERRADA)" --> J{"¿Cumple DATEDIFF(hoy, venta.fecha_pago) <= DIAS_MAX_DEVOLUCION y es por DEFECTO_FABRICA?"}
    J -- "No (Excede ventana móvil o no es defecto de fábrica)" --> K["RECHAZO ESTRICTO (Validado en Servicio Java y Trigger SQL trg_devolucion_venta_before_insert)"]
    J -- "Sí (Dentro de ventana móvil de N días y por defecto técnico)" --> L["Exige PIN de ADMIN + Reporte de Devolución + Mínimo MINIMO_FOTOS_EVIDENCIA_DEVOLUCION fotos en Garage"]
    L --> M["Inmutabilidad Histórica (BR-13): La caja_sesion original CERRADA jamás se modifica"]
    M --> N["Se registra devolucion_venta afectando la caja_sesion ABIERTA del día actual"]
    N --> O["La pieza defectuosa NO vuelve al stock: genera registro automático en MERMA (DEFECTO_FABRICA)"]
```

### 2.5 Proceso 5: Apertura Única, Conciliación y Corte de Caja Diario (Arqueo Ciego)
1. **Apertura de Turno (`ABIERTA`):** El `CAJERO` inicia sesión de caja registrando el fondo fijo inicial en efectivo (`monto_inicial_efectivo`). El servicio transaccional y la columna virtual generada `cajero_abierto_uq INT GENERATED ALWAYS AS (IF(id_estado_caja = 1, id_cajero, NULL)) VIRTUAL` con restricción única `CONSTRAINT uq_caja_sesion_unica_abierta UNIQUE (cajero_abierto_uq)` garantizan a nivel de bloqueo de índice B-Tree de `InnoDB` que **un cajero jamás pueda tener más de una sesión en estado `ABIERTA` simultáneamente**, cerrando cualquier condición de carrera ante peticiones concurrentes.
2. **Operación y Conciliación de Medios Electrónicos (`ADR-003`):** Cada venta se liquida con un único método de pago y es validada en base de datos por los *triggers* `trg_venta_validar_caja_bi` y `trg_venta_validar_caja_bu` para asegurar que toda venta asociada a una sesión o que transicione hacia/desde `PAGADO` apunte exclusivamente a una `caja_sesion` `ABIERTA`. Los cobros en `EFECTIVO` suman a `total_ventas_efectivo`; los cobros por `TRANSFERENCIA`, `TARJETA_DEBITO` o `TARJETA_CREDITO` exigen capturar `referencia_pago` (`BR-14`). Los reembolsos en efectivo por devoluciones procesadas durante el turno suman a `total_reembolsos_devolucion` y descuentan del efectivo esperado en gaveta (`monto_final_efectivo_esperado = monto_inicial_efectivo + total_ventas_efectivo - reembolsos_en_efectivo`).
3. **Arqueo Ciego al Cierre (`CERRADA`) y Fórmulas Exactas de Utilidad:**
   - Al ejecutar el cierre, si `ARQUEO_CIEGO_ACTIVO = TRUE`, la interfaz oculta `monto_final_efectivo_esperado`.
   - El `CAJERO` cuenta físicamente el efectivo e ingresa `monto_final_efectivo_real`.
   - El sistema calcula `diferencia_efectivo = monto_final_efectivo_real - monto_final_efectivo_esperado`. Si `|diferencia_efectivo| > TOLERANCIA_DESCUADRE_CAJA_MXN` (def. `0.00`), exige nota justificativa obligatoria y emite alerta al `ADMIN`.
   - **Cálculo de Utilidad Contabilizando la Pieza Perdida en Devolución sin Doble Resta:**
     - En `detalle_venta`, `precio_venta_unitario` representa siempre el **precio unitario bruto de catálogo** (antes de descuento), `descuento_unitario` es el monto de descuento por pieza, y $\text{subtotal\_linea} = \text{cantidad} \times (\text{precio\_venta\_unitario} - \text{descuento\_unitario})$.
     - **Ganancia Neta de la Sesión de Caja (`caja_sesion.total_ganancia_neta`):** Resta el **`monto_reembolsado` completo** de cada devolución procesada en la sesión:
       $$\text{total\_ganancia\_neta} = \sum_{v \in \text{Ventas PAGADO de la sesión}} \sum_{d \in v} \text{cantidad}_d \times (\text{precio\_venta\_unitario}_d - \text{descuento\_unitario}_d - \text{costo\_compra\_unitario}_d) - \sum_{r \in \text{Devoluciones en la sesión}} \text{monto\_reembolsado}_r$$
       *(Identidad algebraica: Si se vende en $\$350$ un insumo con costo de $\$150$, la venta suma $+\$200$. Si se devuelve por defecto de fábrica, se reembolsan $\$350$ y la pieza se destruye en merma: al restar el `monto_reembolsado` completo de $\$350$, el resultado neto es $+\$200 - \$350 = -\$150$, reflejando exactamente la pérdida del costo histórico de la pieza dañada).*
     - **Utilidad Neta Operativa del Día / Mes Calendario (Reporte `RF-22`):** Dado que el costo de las piezas destruidas por devolución ya quedó descontado al restar `monto_reembolsado` en `total_ganancia_neta`, en el estado de resultados del periodo se restan únicamente las **mermas directas de almacén/mostrador** que no provienen de una devolución, filtrando con `NOT EXISTS` sobre `detalle_devolucion.id_merma_generada`:
       $$\text{Utilidad Neta del Periodo} = \sum_{s \in \text{Sesiones del Periodo}} \text{total\_ganancia\_neta}_s - \sum_{\substack{m \in \text{Mermas del Periodo} \\ \neg\exists\, dd \in \text{detalle\_devolucion} \,:\, dd.\text{id\_merma\_generada} = m.\text{id\_merma}}} \text{monto\_total\_perdida}_m$$
   - Una vez confirmado el arqueo, la sesión pasa a `CERRADA` y queda protegida contra modificaciones o borrado por `trg_caja_sesion_inmutable_update` (con comparación *null-safe* `<=>`) y `trg_caja_sesion_no_delete`.

---

### 2.6 Diagramas de Máquina de Estados (Ciclo de Vida de Entidades Críticas)

#### 2.6.1 Máquina de Estados de `venta` (Pre-venta, Liquidación POS y Cancelación / Garantía)

```mermaid
stateDiagram-v2
    [*] --> PENDIENTE: Asesor o Cajero crea carrito\n(Valida stock_vendible >= cantidad sin reservar stock)

    PENDIENTE --> PENDIENTE: Edición de líneas / Ajuste en Caja\npor desabasto sobrevenido
    PENDIENTE --> CANCELADO: Expiración automática (Scheduler/Lazy Eval)\ncuando CURRENT_TIMESTAMP > fecha_expiracion_carrito
    PENDIENTE --> CANCELADO: Cancelación manual libre por Asesor/Cajero\n(o por DESABASTO_EN_CAJA)
    PENDIENTE --> PAGADO: Liquidación atómica en POS (SELECT FOR UPDATE)\nDescuenta stock_actual y stock_total + Registra en caja_sesion ABIERTA

    PAGADO --> CANCELADO: Cancelación en el MISMO turno (caja_sesion ABIERTA)\ncon PIN de ADMIN y pieza 100% intacta (Reintegra stock al lote)
    PAGADO --> PAGADO: Garantía Post-Día (o defecto en turno) dentro de DIAS_MAX_DEVOLUCION\nGenera registro en devolucion_venta + Baja en merma (venta original sigue PAGADO con devolución asociada)

    CANCELADO --> [*]
```

#### 2.6.2 Máquina de Estados de `merma` (SLA Diario, Incumplimiento y Regularización Auditada)

```mermaid
stateDiagram-v2
    [*] --> PENDIENTE_EVIDENCIA: Inicio de baja por ALMACEN/ADMIN (BR-10)\nDescuento atómico inmediato de lote_producto.stock_actual y producto.stock_total

    PENDIENTE_EVIDENCIA --> COMPLETADA: Carga de >= MINIMO_FOTOS_EVIDENCIA_MERMA en Garage\n(o Acta firmada + PIN ADMIN en AJUSTE_FALTANTE)\nantes de fecha_limite_evidencia (21:00 hrs)

    PENDIENTE_EVIDENCIA --> INCUMPLIDA: Reloj supera fecha_limite_evidencia sin evidencia completa\n(Scheduler/Lazy Eval marca alerta_admin_enviada = TRUE y notifica a ADMIN)

    INCUMPLIDA --> COMPLETADA: Regularización Extemporánea Auditada\nCarga tardía de fotos/acta + Revisión y PIN de ADMIN\n(Conserva alerta_admin_enviada = TRUE y fecha_completado > fecha_limite_evidencia para KPI-04)

    COMPLETADA --> [*]
```

#### 2.6.3 Máquina de Estados de `caja_sesion` (Turno Único, Operación y Cierre Inmutable)

```mermaid
stateDiagram-v2
    [*] --> ABIERTA: Cajero abre turno con monto_inicial_efectivo >= 0\n(Columna generada cajero_abierto_uq con UNIQUE uq_caja_sesion_unica_abierta)

    ABIERTA --> ABIERTA: 1. Cobro de venta PAGADO (validado por trg_venta_validar_caja_bi/bu)\n2. Cancelación en mismo turno (con PIN ADMIN)\n3. Reembolso de devolucion_venta post-día (con PIN ADMIN, BR-13)

    ABIERTA --> CERRADA: Ejecución de Arqueo Ciego (BR-14)\nCajero captura monto_final_efectivo_real a ciegas\nCalcula diferencia_efectivo y total_ganancia_neta\n(Nota obligatoria y alerta si supera TOLERANCIA_DESCUADRE_CAJA_MXN)

    CERRADA --> CERRADA: Revisión financiera por ADMIN (id_admin_auditor)\nMontos contables inmutables (protegidos por trg_caja_sesion_inmutable_update con <=> y trg_caja_sesion_no_delete)
```

---

## 3. Catálogo Formal de Reglas de Negocio, Parámetros e Invariantes

### 3.1 Catálogo de Reglas de Negocio (`BR-01` a `BR-15`)

| ID Regla | Nombre de la Regla | Definición Operativa y Técnica | Naturaleza de Gobierno (Parámetro vs. Invariante) |
| :--- | :--- | :--- | :--- |
| **BR-01** | **Gobierno Parametrizable por Contexto** | Ningún umbral de tiempo, porcentaje de descuento, cantidad mínima de evidencias o tolerancia operativa estará codificado en duro (*hardcoded*). Todo parámetro se administra en la pantalla de su propio módulo (`modulo_sistema`), mientras que las invariantes de seguridad son inmutables. | Tabla `configuracion_sistema` (ver Sección 3.2). |
| **BR-02** | **No-Reserva en Pre-venta y Validación sobre Stock Vendible** | Los pedidos en estado `PENDIENTE` (`MOSTRADOR`, `WHATSAPP`, `MESSENGER`, `FACEBOOK`) verifican que **`stock_vendible >= cantidad`** (excluyendo lotes en `RETIRO`) al armarse, pero **no descuentan ni bloquean** el inventario físico hasta su liquidación en Caja. | **Invariante arquitectónica no configurable.** |
| **BR-03** | **Expiración Automática de Carritos por Tipo de Canal** | Todo carrito en estado `PENDIENTE` que supere el tiempo máximo configurado para su tipo de canal sin ser cobrado en Caja cambiará automáticamente a `CANCELADO`, perdiendo vigencia el precio cotizado. | `MINUTOS_EXPIRACION_CARRITO_MOSTRADOR` (def. `30`) y `MINUTOS_EXPIRACION_CARRITO_REDES` (def. `120`) en módulo `PREVENTA_CARRITO`. |
| **BR-04** | **Semáforo Algorítmico de Caducidad y Regla de No-Perecederos** | Si `producto.es_perecedero = TRUE`, `fecha_vencimiento` es obligatoria y el lote se clasifica según `Días Restantes = DATEDIFF(fecha_vencimiento, CURRENT_DATE)` en `NORMAL`, `PREVENTIVA`, `URGENCIA` o `RETIRO`, evaluando con prioridad los umbrales de `producto` sobre los globales. Si `es_perecedero = FALSE`, `fecha_vencimiento` es `NULL` y el lote permanece en `NORMAL`. | `DIAS_ALERTA_PREVENTIVA` (def. `60`) y `DIAS_ADVERTENCIA_URGENCIA` (def. `30`) en módulo `INVENTARIO` + columnas por fila en `producto`. |
| **BR-05** | **Bloqueo Total de Lotes Caducados** | Cuando un lote perecedero alcanza `fecha_vencimiento <= CURRENT_DATE` (estado `RETIRO`), sus existencias se restan inmediatamente de `stock_vendible` y queda estrictamente prohibida su selección en Carrito y su cobro en POS, exigiendo su paso a Merma (`CADUCIDAD`). | **Invariante de seguridad e inocuidad no configurable.** |
| **BR-06** | **Gobierno de Descuentos por Urgencia y Protección de Precio en Carrito** | El `ASESOR` y el `CAJERO` tienen prohibido modificar precios o aplicar descuentos discrecionales. Los descuentos para lotes en `URGENCIA` solo pueden ser configurados o autorizados por `ADMIN` o `ALMACEN`. Mientras un carrito `PENDIENTE` no expire, el precio neto cotizado se respeta como precio máximo garantizado; si al cobrar el lote asignado tiene un descuento mayor, se aplica el precio menor. | `DESCUENTO_URGENCIA_DEFAULT_PCT` (def. `15.00%`) en módulo `INVENTARIO` y `lote_producto.porcentaje_descuento_urgencia`. |
| **BR-07** | **Asignación FEFO/FIFO Asistida y Override Auditado** | Al armar un carrito o cobrarlo, el sistema asigna por defecto el lote con vencimiento más próximo (**FEFO** en perecederos) o ingreso más antiguo (**FIFO** en no perecederos). Si el operador cambia manualmente a otro lote vigente (*override*), el sistema exige capturar un **motivo obligatorio**, registra el evento en `bitacora_auditoria` y, si el lote elegido está en `URGENCIA`, exige PIN de `ADMIN` o `ALMACEN`. | **Invariante operativa con auditoría obligatoria.** |
| **BR-08** | **Partición Multi-Lote (Split-Batch FEFO) y Resolución de Desabasto** | En `PENDIENTE` se proyecta la asignación FEFO; al cobrar en Caja (`PAGADO` bajo `SELECT... FOR UPDATE`), si la cantidad supera el `stock_actual` del primer lote vigente, el motor divide el renglón en `detalle_venta` entre los lotes vigentes necesarios conservando el costo histórico de cada lote. Si el `stock_vendible` total ya no alcanza, detiene el cobro y ofrece ajuste parcial, sustitución o cancelación. | **Invariante del motor transaccional POS.** |
| **BR-09** | **Invariante de Sincronización de Stock Físico y Stock Vendible** | En todo momento, `producto.stock_total` es igual a $\sum \text{lote\_producto.stock\_actual}$ de todos sus lotes con `activo = TRUE` (existencia física en almacén), mientras que `stock_vendible` es la suma de `stock_actual` de lotes activos cuyo estado sea `NORMAL`, `PREVENTIVA` o `URGENCIA`. Toda afectación ocurre en la misma transacción ACID. | **Invariante transaccional ACID (Desnormalización controlada ).** |
| **BR-10** | **Descuento Inmediato en Merma Diferida** | Al iniciar un reporte de merma (estado `PENDIENTE_EVIDENCIA`), el inventario (`lote_producto.stock_actual` y `producto.stock_total`) se descuenta en ese mismo instante dentro de la transacción ACID para evitar que el producto dañado, caducado o faltante sea vendido mientras se suben las evidencias. | **Invariante transaccional del módulo de Mermas.** |
| **BR-11** | **Evidencia Fotográfica, Acta para Faltantes, SLA Diario y Regularización** | Mermas por `CADUCIDAD`, `DANO_FISICO` y `DEFECTO_FABRICA` exigen mínimo `MINIMO_FOTOS_EVIDENCIA_MERMA` fotos en `Garage`; mermas por `AJUSTE_FALTANTE` exigen doble firma (`ALMACEN` + PIN `ADMIN`) y foto/escaneo del Acta de Conteo Físico firmada. Si vence `HORA_LIMITE_EVIDENCIA_MERMA` sin completarse, pasa a `INCUMPLIDA` con alerta a `ADMIN`; desde `INCUMPLIDA` puede regularizarse a `COMPLETADA` con carga extemporánea y firma de `ADMIN`. | `MINIMO_FOTOS_EVIDENCIA_MERMA` (def. `1`) y `HORA_LIMITE_EVIDENCIA_MERMA` (def. `21:00`) en módulo `MERMAS`. |
| **BR-12** | **Ventana Móvil de Devoluciones Post-Día por Defecto de Fábrica** | Una venta `PAGADO` con sesión de caja cerrada solo puede devolverse dentro de los **`DIAS_MAX_DEVOLUCION` días naturales posteriores a `venta.fecha_pago`**, exclusivamente por motivo `DEFECTO_FABRICA`, con autorización de `ADMIN` y mínimo `MINIMO_FOTOS_EVIDENCIA_DEVOLUCION` fotos. | `DIAS_MAX_DEVOLUCION` (def. `15`) y `MINIMO_FOTOS_EVIDENCIA_DEVOLUCION` (def. `2`) en módulo `DEVOLUCIONES`. |
| **BR-13** | **Inmutabilidad de Caja Histórica y Destino de Pieza Devuelta** | Ninguna devolución post-día modifica una `caja_sesion` en estado `CERRADA`. El reembolso se registra en la `caja_sesion` `ABIERTA` del día en que ocurre la devolución y la pieza con defecto se envía automáticamente a `merma` (`DEFECTO_FABRICA`). En cancelaciones del **mismo turno**, solo piezas intactas vuelven al lote; piezas con defecto van a `merma` y piezas abiertas por el cliente se rechazan. | **Invariante contable e higiénica protegida por servicio y *triggers* SQL.** |
| **BR-14** | **Arqueo Ciego con Tolerancia Configurable y Referencia Bancaria** | Al cerrar caja, si `ARQUEO_CIEGO_ACTIVO = TRUE`, el cajero captura el efectivo físico contado sin ver el monto esperado. Si `\|diferencia_efectivo\| > TOLERANCIA_DESCUADRE_CAJA_MXN`, exige nota justificativa y dispara alerta a `ADMIN`. Todo pago cuyo método tenga `requiere_referencia_bancaria = TRUE` exige capturar `referencia_pago`. | `ARQUEO_CIEGO_ACTIVO` (def. `TRUE`), `TOLERANCIA_DESCUADRE_CAJA_MXN` (def. `0.00`) en módulo `CAJA_POS`, y columna `metodo_pago.requiere_referencia_bancaria`. |
| **BR-15** | **Bitácora Inmutable de Auditoría (`Append-Only`) y Rate-Limiting de PIN** | Todo cambio de configuración, precios, descuentos de urgencia, *override* de lote FEFO, estados de merma, devoluciones, cierres de caja o intentos de PIN genera un registro `Append-Only` con JSON previo y nuevo, protegido por triggers SQL (`RNF-07`). Las autorizaciones por PIN se bloquean tras `MAX_INTENTOS_PIN_SUPERVISOR` fallos consecutivos (`RNF-08`). | `MAX_INTENTOS_PIN_SUPERVISOR` (def. `3`) y `MINUTOS_BLOQUEO_PIN_SUPERVISOR` (def. `15`) en módulo `GLOBAL`. |

---

### 3.2 Separación entre Invariantes del Sistema y Tabla Maestra de Parámetros Configurables

#### A. Invariantes Arquitectónicas y de Negocio (No Configurables)
Las siguientes reglas constituyen pilares estructurales del sistema y **no residen en `configuracion_sistema`** para impedir que una modificación accidental en base de datos vulnere la seguridad sanitaria o contable:
1. **Bloqueo estricto de lotes caducados (`BR-05`):** Ningún usuario ni rol puede vender un lote con `fecha_vencimiento <= CURRENT_DATE` o en estado `RETIRO`.
2. **No-reserva de inventario en Pre-venta (`BR-02`):** Los carritos `PENDIENTE` nunca descuentan `stock_actual` ni `stock_total`.
3. **Sincronización transaccional `stock_total` y `stock_vendible` y protocolo único de bloqueo (`BR-09`, `RNF-01`, `ADR-007`):** Mantenida estrictamente bajo transacciones ACID con `SELECT... FOR UPDATE` bloqueando siempre primero `producto` (`ORDER BY id_producto ASC`) y después `lote_producto` (`ORDER BY id_lote_producto ASC`), calculando el orden FEFO/FIFO en memoria en Java.
4. **Descuento atómico inmediato al iniciar merma (`BR-10`):** El stock disminuye al crearse el registro en `PENDIENTE_EVIDENCIA`.
5. **Inmutabilidad de sesiones de caja cerradas y de la bitácora de auditoría (`BR-13`, `BR-15`, `RNF-07`):** Reforzada mediante *triggers* en MariaDB (`trg_caja_sesion_inmutable_update` con comparación *null-safe* `<=>`, `trg_caja_sesion_no_delete`, `trg_venta_validar_caja_bi`, `trg_venta_validar_caja_bu`, `trg_bitacora_auditoria_no_update`, `trg_bitacora_auditoria_no_delete`).

#### B. Tabla Maestra de Parámetros Configurables (`configuracion_sistema`)
Todos los parámetros listados a continuación coinciden **1 a 1** con los registros semilla de `configuracion_sistema` en [IADRP_DDL.sql](IADRP_DDL.sql):

| # | Clave en `configuracion_sistema` | Módulo (`modulo_sistema`) | Tipo de Dato | Rango / Dominio Válido | Valor por Defecto |Editable en Vista | Regla de Precedencia y Comportamiento |
| :-: | :--- | :---: | :---: | :--- | :---: | :---: | :--- |
| 1 | `EMPRESA_NOMBRE` | `GLOBAL` (`1`) | `STRING` | Longitud `3..100` caracteres no vacíos | `'Lash Store Studio'` | `TRUE` | Encabezado de tickets, reportes y vistas del sistema. |
| 2 | `MONEDA_DEFECTO` | `GLOBAL` (`1`) | `STRING` | Código ISO 4217 (`'MXN'`) | `'MXN'` | `TRUE` | Moneda base para todos los importes financieros. |
| 3 | `ZONA_HORARIA_OPERATIVA` | `GLOBAL` (`1`) | `STRING` | Identificador IANA válido (`'America/Mexico_City'`) | `'America/Mexico_City'` | `FALSE` | Referencia oficial para `CURRENT_DATE`, expiración de carritos y corte diario de SLA (`RNF-06`). |
| 4 | `MAX_INTENTOS_PIN_SUPERVISOR` | `GLOBAL` (`1`) | `INT` | Entero en rango `1..10` | `'3'` | `TRUE` | Número máximo de intentos fallidos consecutivos de PIN *in-situ* antes de bloquear temporalmente al supervisor (`RNF-08`). |
| 5 | `MINUTOS_BLOQUEO_PIN_SUPERVISOR` | `GLOBAL` (`1`) | `INT` | Entero en rango `5..120` (minutos) | `'15'` | `TRUE` | Duración del bloqueo temporal de autorización por PIN tras alcanzar `MAX_INTENTOS_PIN_SUPERVISOR` (`RNF-08`). |
| 6 | `DIAS_ALERTA_PREVENTIVA` | `INVENTARIO` (`2`) | `INT` | Entero en rango `15..365` y `> DIAS_ADVERTENCIA_URGENCIA` | `'60'` | `TRUE` | **Precedencia Producto > Global:** Sirve como valor por defecto al crear un nuevo producto perecedero; en tiempo de ejecución del semáforo (`BR-04`), **prevalece `producto.dias_alerta_preventiva`**. |
| 7 | `DIAS_ADVERTENCIA_URGENCIA` | `INVENTARIO` (`2`) | `INT` | Entero en rango `1..180` y `< DIAS_ALERTA_PREVENTIVA` | `'30'` | `TRUE` | **Precedencia Producto > Global:** Sirve como valor por defecto al crear un producto; en la evaluación del semáforo (`BR-04`), **prevalece `producto.dias_advertencia_urgencia`**. |
| 8 | `DESCUENTO_URGENCIA_DEFAULT_PCT` | `INVENTARIO` (`2`) | `DECIMAL` | Decimal en rango `0.00..90.00` (%) | `'15.00'` | `TRUE` | Porcentaje sugerido inicialmente en la interfaz cuando `ADMIN` o `ALMACEN` habilita promoción en un lote en `URGENCIA`; prevalece el valor guardado en `lote_producto.porcentaje_descuento_urgencia`. |
| 9 | `MINUTOS_EXPIRACION_CARRITO_MOSTRADOR` | `PREVENTA_CARRITO` (`3`) | `INT` | Entero en rango `5..240` (minutos) | `'30'` | `TRUE` | Aplica a carritos `PENDIENTE` cuyo canal tenga `requiere_logistica_entrega = FALSE` (`MOSTRADOR`) al calcular `fecha_expiracion_carrito`. |
| 10 | `MINUTOS_EXPIRACION_CARRITO_REDES` | `PREVENTA_CARRITO` (`3`) | `INT` | Entero en rango `15..1440` (minutos) | `'120'` | `TRUE` | Aplica a carritos `PENDIENTE` cuyo canal tenga `requiere_logistica_entrega = TRUE` (`WHATSAPP`, `MESSENGER`, `FACEBOOK`). |
| 11 | `ARQUEO_CIEGO_ACTIVO` | `CAJA_POS` (`4`) | `BOOLEAN` | `'TRUE'` o `'FALSE'` | `'TRUE'` | `TRUE` | Cuando es `'TRUE'`, oculta en la vista del cajero el `monto_final_efectivo_esperado` antes de confirmar el cierre de turno (`BR-14`). |
| 12 | `TOLERANCIA_DESCUADRE_CAJA_MXN` | `CAJA_POS` (`4`) | `DECIMAL` | Decimal en rango `0.00..100.00` (MXN) | `'0.00'` | `TRUE` | Umbral máximo de `\|diferencia_efectivo\|` aceptado sin alerta crítica; superarlo exige nota justificativa y alerta a `ADMIN` (`KPI-03`, `BR-14`). |
| 13 | `MINIMO_FOTOS_EVIDENCIA_MERMA` | `MERMAS` (`5`) | `INT` | Entero en rango `1..5` | `'1'` | `TRUE` | Cantidad mínima de archivos en `evidencia_archivo` para pasar una merma a `COMPLETADA` (`BR-11`). |
| 14 | `HORA_LIMITE_EVIDENCIA_MERMA` | `MERMAS` (`5`) | `TIME` | Formato 24h `'00:00'` a `'23:59'` (`America/Mexico_City`) | `'21:00'` | `TRUE` | Hora límite del día de registro para subir evidencias de merma antes de pasar a `INCUMPLIDA` (`BR-11`). |
| 15 | `DIAS_MAX_DEVOLUCION` | `DEVOLUCIONES` (`6`) | `INT` | Entero en rango `1..90` (días naturales) | `'15'` | `TRUE` | Ventana móvil máxima desde `venta.fecha_pago` para admitir una devolución post-día por defecto de fábrica (`BR-12`, `ADR-001`). |
| 16 | `MINIMO_FOTOS_EVIDENCIA_DEVOLUCION` | `DEVOLUCIONES` (`6`) | `INT` | Entero en rango `1..5` | `'2'` | `TRUE` | Cantidad mínima de fotografías obligatorias en `evidencia_archivo` para registrar una devolución en `devolucion_venta` (`BR-12`). |

---

### 3.3 Criterios de Aceptación Formales (Formato *Given / When / Then*)

#### 3.3.1 Criterios de Aceptación para `BR-03` (Expiración Automática de Carritos por Canal)
* **Escenario 1 (Expiración automática de carrito de mostrador por *Scheduler*):**
  * **Given** que el parámetro `MINUTOS_EXPIRACION_CARRITO_MOSTRADOR` está configurado en `30` minutos y existe un carrito con folio `VTA-20261106-010` en estado `PENDIENTE` para el canal `MOSTRADOR` creado a las `10:00:00` (`fecha_expiracion_carrito = 10:30:00`),
  * **When** el reloj del sistema (`America/Mexico_City`) alcanza las `10:30:01` y se ejecuta el ciclo del *Scheduler* (o una consulta reactiva *Lazy Evaluation*),
  * **Then** el sistema cambia automáticamente el estado de la venta a `CANCELADO`, registra `fecha_cancelacion = CURRENT_TIMESTAMP` y `motivo_cancelacion = 'EXPIRACION_AUTOMATICA_SLA'`, sin alterar `lote_producto.stock_actual` ni `producto.stock_total`.
* **Escenario 2 (Vigencia extendida en carrito de redes sociales dentro del plazo):**
  * **Given** que el parámetro `MINUTOS_EXPIRACION_CARRITO_REDES` está configurado en `120` minutos y existe un carrito `PENDIENTE` de canal `WHATSAPP` creado a las `10:00:00` (`fecha_expiracion_carrito = 12:00:00`),
  * **When** el `CAJERO` recupera el folio en el módulo POS a las `11:15:00` (75 minutos después de su creación),
  * **Then** el carrito continúa activo en estado `PENDIENTE`, conserva el precio máximo garantizado cotizado originalmente y permite proceder a su liquidación.
* **Escenario 3 (Caso de Error — Intento de cobro en POS de un carrito que acaba de expirar):**
  * **Given** un carrito en estado `PENDIENTE` cuyo `fecha_expiracion_carrito` fue a las `12:00:00` y que aún tenía la pantalla abierta en la estación de Caja,
  * **When** el `CAJERO` presiona "Confirmar Cobro" a las `12:00:05`,
  * **Then** la validación reactiva (*Lazy Evaluation*) dentro de la transacción detecta `CURRENT_TIMESTAMP > fecha_expiracion_carrito`, transiciona inmediatamente el carrito a `CANCELADO`, **rechaza el cobro** mostrando el mensaje de error `"El carrito ha superado el tiempo límite de vigencia y fue cancelado; genere una nueva cotización"`, y no realiza ningún cargo ni descuento de inventario.

#### 3.3.2 Criterios de Aceptación para `BR-05` (Bloqueo Total de Lotes Caducados en `RETIRO`)
* **Escenario 1 (Exclusión automática de lote caducado del `stock_vendible` y sugerencia del siguiente lote FEFO):**
  * **Given** un producto perecedero con dos lotes activos: `LOT-A` con `5` unidades y `fecha_vencimiento = CURRENT_DATE` (estado `RETIRO`) y `LOT-B` con `10` unidades y `fecha_vencimiento = CURRENT_DATE + 45 días` (estado `PREVENTIVA`),
  * **When** el `ASESOR` consulta el producto en el buscador de Pre-venta,
  * **Then** el sistema muestra `stock_total = 15`, **`stock_vendible = 10`**, oculta/bloquea `LOT-A` para selección comercial y sugiere automáticamente `LOT-B` como lote FEFO.
* **Escenario 2 (Caso de Error — Intento de agregar o cobrar un producto cuyo único stock pertenece a lotes en `RETIRO`):**
  * **Given** un producto cuyo `stock_total` es `8` unidades, pero las `8` unidades pertenecen a un lote con `fecha_vencimiento <= CURRENT_DATE` (`id_estado_alerta = RETIRO`, por lo que `stock_vendible = 0`),
  * **When** un `ASESOR` intenta agregar `1` unidad al carrito o un `CAJERO` intenta cobrarlo en venta directa,
  * **Then** el sistema **bloquea estrictamente la operación** lanzando el error de dominio `"Operación rechazada (BR-05): El producto no cuenta con stock vendible vigente; las existencias en almacén se encuentran caducadas en estado de RETIRO y requieren baja por merma"`.
* **Escenario 3 (Caso de Error — Lote que vence en la medianoche entre el armado del carrito nocturno y el intento de cobro):**
  * **Given** un carrito `PENDIENTE` armado con un lote que vencía ese día, o cuya fecha del servidor cambió a `CURRENT_DATE >= fecha_vencimiento` antes del pago,
  * **When** se intenta liquidar en POS,
  * **Then** la validación con bloqueo pesimista verifica `fecha_vencimiento > CURRENT_DATE`, marca el lote como `RETIRO`, impide descontar de dicho lote y, si no existen otros lotes vigentes para cubrir la compra, aborta el cobro informando al cajero.

#### 3.3.3 Criterios de Aceptación para `BR-08` (Partición Multi-Lote *Split-Batch FEFO*, Protección de Precio y Desabasto)
* **Escenario 1 (Partición automática *Split-Batch FEFO* entre dos lotes vigentes con distinto costo y descuento):**
  * **Given** que el producto `"Adhesivo Gold"` (precio catálogo `$350.00`) tiene dos lotes vigentes: `LOT-01` en `URGENCIA` (`stock_actual = 2`, costo `$140.00`, descuento urgencia `15%` = `$52.50`) y `LOT-02` en `NORMAL` (`stock_actual = 10`, costo `$150.00`, descuento `0%`),
  * **When** se liquida en POS una venta directa por `5` unidades de `"Adhesivo Gold"`,
  * **Then** el motor transaccional divide automáticamente el pedido en **2 filas de `detalle_venta`** bajo el mismo `id_venta`:
    1. Fila 1: `id_lote_producto = LOT-01`, `cantidad = 2`, `precio_venta_unitario = 350.00`, `descuento_unitario = 52.50`, `costo_compra_unitario = 140.00`, `subtotal_linea = 595.00` (dejando `LOT-01.stock_actual = 0`).
    2. Fila 2: `id_lote_producto = LOT-02`, `cantidad = 3`, `precio_venta_unitario = 350.00`, `descuento_unitario = 0.00`, `costo_compra_unitario = 150.00`, `subtotal_linea = 1050.00` (dejando `LOT-02.stock_actual = 7`).
    Y actualiza atómicamente `producto.stock_total` de `12` a `7`.
* **Escenario 2 (Protección de precio máximo garantizado cuando el lote en `URGENCIA` se agota antes de cobrar un carrito vigente):**
  * **Given** un carrito `PENDIENTE` vigente (no expirado) donde se cotizó `1` unidad del `LOT-01` en `URGENCIA` a precio neto de `$297.50` (`$350.00 - $52.50`), y antes de que la clienta pague en caja otro cliente compra la última unidad de `LOT-01`, quedando disponible solo `LOT-02` (`NORMAL`),
  * **When** el `CAJERO` liquida el carrito vigente en POS,
  * **Then** el sistema reasigna la salida física al `LOT-02` (con `costo_compra_unitario = 150.00`), pero **respeta el precio neto cotizado de `$297.50`** (`descuento_unitario = 52.50`) por la Regla de Protección de Precio en Carrito Vigente, registrando la reasignación en `bitacora_auditoria`.
* **Escenario 3 (Caso de Error — Desabasto sobrevenido al intentar cobrar un carrito `PENDIENTE`):**
  * **Given** un carrito `PENDIENTE` que solicita `6` unidades de un producto, pero al momento de ejecutar `SELECT... FOR UPDATE` en Caja la suma de lotes vigentes (`stock_vendible`) cayó a solo `3` unidades porque otra venta se liquidó segundos antes,
  * **When** el `CAJERO` intenta ejecutar el cobro,
  * **Then** el sistema **hace rollback de la liquidación y bloquea el cobro**, mostrando en pantalla que solo existen `3` unidades vendibles y exigiendo que el cajero elija explícitamente entre: (a) ajustar la línea del carrito a `3` unidades con confirmación de la clienta, (b) sustituir por otro artículo, o (c) cancelar el carrito con motivo `DESABASTO_EN_CAJA`.

#### 3.3.4 Criterios de Aceptación para `BR-10 / BR-11` (Merma Diferida, SLA Diario, `INCUMPLIDA` y `AJUSTE_FALTANTE`)
* **Escenario 1 (Inicio de merma diferida con descuento inmediato y cierre dentro del SLA diario):**
  * **Given** que `HORA_LIMITE_EVIDENCIA_MERMA = '21:00'` y `MINIMO_FOTOS_EVIDENCIA_MERMA = 1`, y el lote `LOT-SERUM-01` tiene `stock_actual = 10` (`producto.stock_total = 10`),
  * **When** el usuario de `ALMACEN` inicia a las `13:00` hrs una merma por `2` unidades con motivo `DANO_FISICO` sin adjuntar fotos en ese instante,
  * **Then** el sistema crea el registro en estado `PENDIENTE_EVIDENCIA` con `fecha_limite_evidencia = HOY 21:00:00` y **descuenta en ese mismo acto** `stock_actual = 8` y `stock_total = 8`; y cuando a las `17:30` hrs `ALMACEN` sube `1` fotografía válida a `Garage`, el sistema calcula el hash `SHA-256`, persiste la fila en `evidencia_archivo` y transiciona la merma a `COMPLETADA`.
* **Escenario 2 (Caso de Error / Excepción Operativa — Vencimiento del SLA diario y transición a `INCUMPLIDA` con posterior regularización):**
  * **Given** una merma en estado `PENDIENTE_EVIDENCIA` con `fecha_limite_evidencia = HOY 21:00:00` que no tiene el mínimo de fotografías cargadas en `evidencia_archivo`,
  * **When** el reloj alcanza las `21:00:01`,
  * **Then** el sistema cambia automáticamente su estado a `INCUMPLIDA`, establece `alerta_admin_enviada = TRUE`, publica una Alerta Urgente en el tablero del `ADMIN` y registra el incumplimiento en `bitacora_auditoria` (contabilizando como fallo en `KPI-04`); posteriormente, cuando `ALMACEN` sube la foto faltante con autorización por PIN de `ADMIN`, el estado pasa a `COMPLETADA` conservando `alerta_admin_enviada = TRUE` y `fecha_completado > fecha_limite_evidencia`.
* **Escenario 3 (Caso de Error — Intento de registrar o completar un `AJUSTE_FALTANTE` sin firma de `ADMIN` o sin Acta de Conteo):**
  * **Given** que `ALMACEN` selecciona el motivo `AJUSTE_FALTANTE` por `1` unidad faltante en anaquel,
  * **When** intenta completar el registro sin la autorización *in-situ* (PIN) de un usuario con rol `ADMIN` (`id_usuario_autoriza_merma IS NULL`) o sin adjuntar la imagen del Acta de Conteo Físico firmada,
  * **Then** el sistema **rechaza la transición a `COMPLETADA`** mostrando el error `"Las mermas por AJUSTE_FALTANTE requieren obligatoriamente validación mancomunada (PIN de Administrador) y carga del Acta de Conteo Físico firmada"`.

#### 3.3.5 Criterios de Aceptación para `BR-12 / BR-13` (Devoluciones Post-Día en Ventana Móvil, Inmutabilidad de Caja y Merma Automática)
* **Escenario 1 (Devolución post-día exitosa cruzando frontera de mes pero dentro de la ventana móvil `DIAS_MAX_DEVOLUCION = 15`):**
  * **Given** que `DIAS_MAX_DEVOLUCION = 15`, `MINIMO_FOTOS_EVIDENCIA_DEVOLUCION = 2`, y existe una venta `PAGADO` el **`25 de octubre de 2026`** (en la `caja_sesion #10`, actualmente `CERRADA`),
  * **When** el **`05 de noviembre de 2026`** (`11` días naturales después, ya en el mes siguiente) la clienta acude por defecto de fábrica (`DEFECTO_FABRICA`), el `CAJERO` adjunta `2` fotografías a `Garage` y un `ADMIN` autoriza con su PIN sobre la `caja_sesion #22` (`ABIERTA` el 5 de noviembre),
  * **Then** el sistema permite la devolución (`11 <= 15`), inserta `devolucion_venta` con `id_caja_sesion_afectada = 22`, **mantiene 100% intacta la `caja_sesion #10` de octubre**, descuenta el reembolso en la `caja_sesion #22`, y crea automáticamente un registro en `merma` (`motivo = DEFECTO_FABRICA`, estado `COMPLETADA` vinculado a las fotos) sin incrementar `lote_producto.stock_actual` ni `producto.stock_total`.
* **Escenario 2 (Caso de Error — Rechazo de devolución post-día fuera de la ventana móvil `DIAS_MAX_DEVOLUCION`):**
  * **Given** que `DIAS_MAX_DEVOLUCION = 15` y una venta fue pagada hace `16` días naturales (`DATEDIFF(CURRENT_DATE, DATE(venta.fecha_pago)) = 16`),
  * **When** se intenta registrar una `devolucion_venta` (ya sea desde la aplicación o mediante inserción directa en SQL),
  * **Then** tanto el servicio transaccional Java como el *trigger* `trg_devolucion_venta_before_insert` **abortan la operación** lanzando el error `"Operación rechazada (BR-12): La venta supera la ventana máxima permitida de 15 días naturales para devoluciones por garantía"`.
* **Escenario 3 (Caso de Error — Rechazo de autorización por rol `ALMACEN` o intento de devolver pieza abierta por el cliente):**
  * **Given** una solicitud de cancelación en turno o devolución post-día en mostrador,
  * **When** un usuario con rol `ALMACEN` ingresa su PIN de supervisor en el modal de autorización (o el motivo indicado es cambio de opinión / pieza abierta por la clienta en post-día),
  * **Then** el sistema **rechaza la autorización** con el mensaje `"Violación de Separación de Funciones (RF-02 / BR-12): Solo un usuario con rol ADMIN puede autorizar cancelaciones de ventas pagadas o devoluciones, y en post-día solo proceden garantías por DEFECTO_FABRICA"`.

#### 3.3.6 Criterios de Aceptación para `BR-14` (Arqueo Ciego con Tolerancia Configurable y Referencia Bancaria)
* **Escenario 1 (Arqueo ciego exacto o dentro de `TOLERANCIA_DESCUADRE_CAJA_MXN`):**
  * **Given** una `caja_sesion` `ABIERTA` con `monto_inicial_efectivo = 500.00`, `total_ventas_efectivo = 1200.00`, `total_ventas_transferencia = 800.00` y `reembolsos_efectivo = 100.00` (por lo que `monto_final_efectivo_esperado = 1600.00`), y con `ARQUEO_CIEGO_ACTIVO = TRUE` y `TOLERANCIA_DESCUADRE_CAJA_MXN = 5.00`,
  * **When** el `CAJERO` inicia el cierre de turno (sin ver los `$1,600.00` esperados) e ingresa `monto_final_efectivo_real = 1598.00`,
  * **Then** el sistema calcula `diferencia_efectivo = -2.00`, verifica que `|-2.00| <= 5.00`, cierra la sesión (`id_estado_caja = CERRADA`) sin disparar alerta de incumplimiento y persiste la utilidad neta en `caja_sesion` y `bitacora_auditoria`.
* **Escenario 2 (Caso de Error / Excepción — Descuadre de efectivo que rebasa `TOLERANCIA_DESCUADRE_CAJA_MXN` sin nota justificativa):**
  * **Given** la misma sesión con `monto_final_efectivo_esperado = 1600.00` y `TOLERANCIA_DESCUADRE_CAJA_MXN = 0.00`,
  * **When** el `CAJERO` captura `monto_final_efectivo_real = 1550.00` (`diferencia_efectivo = -50.00`) dejando el campo `notas` vacío,
  * **Then** el sistema **impide completar el cierre** hasta que el cajero capture una explicación obligatoria en `notas`; una vez ingresada la nota, cierra la sesión en estado `CERRADA` y genera una **Alerta de Auditoría de Descuadre de Caja** para el `ADMIN` en `bitacora_auditoria`.
* **Escenario 3 (Caso de Error — Intento de liquidar venta con Transferencia o Tarjeta sin `referencia_pago`):**
  * **Given** un cobro en POS donde el `CAJERO` selecciona el método de pago `TRANSFERENCIA` (o `TARJETA_DEBITO` / `TARJETA_CREDITO`, los cuales tienen `requiere_referencia_bancaria = TRUE`),
  * **When** intenta confirmar el pago dejando `referencia_pago` nulo o en blanco,
  * **Then** el sistema **rechaza la transacción** con el error `"El método de pago seleccionado exige capturar obligatoriamente el folio o referencia bancaria (SPEI / Autorización de terminal)"`.

---

## 4. Matriz de Roles y Permisos (RACI)

### 4.1 Definición de Perfiles Operativos
El sistema soporta asignación múltiple de roles por usuario (`usuario_rol`) con cambio de perfil activo en sesión y **autorización *in-situ* (elevación puntual mediante PIN/credenciales de supervisor protegida con *rate-limiting* `RNF-08`)** respetando una estricta **Separación de Funciones (SoD)**:
* **`ADMIN` (Administrador General):** Dueño del negocio / Gerente. Acceso total, gobierno de parámetros en cada vista, **autorizador exclusivo por PIN en operaciones financieras de Caja, Cancelaciones de ventas pagadas, Devoluciones y Mermas por `AJUSTE_FALTANTE`**, auditoría financiera, conciliación bancaria y resolución de alertas de incumplimiento.
* **`ALMACEN` (Gestión de Inventario):** Responsable del catálogo, recepción de lotes, etiquetado físico FEFO/FIFO, configuración/autorización de promociones en lotes de `URGENCIA` (`BR-06`) y gestión/documentación fotográfica de mermas. **Tiene estrictamente prohibido autorizar cancelaciones de ventas o devoluciones en caja.**
* **`ASESOR` (Asesor de Ventas — Piso y Redes Sociales):** Personal de atención consultiva en mostrador y canales digitales (`WHATSAPP`, `MESSENGER`, `FACEBOOK`). Consulta `stock_vendible`, verifica códigos de lote FEFO/FIFO y estructura carritos `PENDIENTE`.
* **`CAJERO` (Operador de Ventas — POS):** Responsable de la apertura de su sesión única de caja, recuperación y cobro de carritos o venta directa, captura de referencias bancarias, ejecución de cancelaciones/devoluciones (bajo PIN de `ADMIN`) y cierre con arqueo ciego.

### 4.2 Matriz RACI por Proceso y Operación
*Convención: **R** = Responsible (Ejecuta), **A** = Accountable (Aprobador/Dueño), **C** = Consulted (Consultado), **I** = Informed (Informado), **—** = Sin acceso.*

| Operación / Funcionalidad del Sistema | `ADMIN` | `ALMACEN` | `ASESOR` | `CAJERO` |
| :--- | :---: | :---: | :---: | :---: |
| **Configurar variables y umbrales en la vista de cada módulo (`RF-03`)** | **A / R** | I | I | I |
| **Alta/Edición de Productos, Marcas, Categorías y Lotes (`RF-05`, `RF-06`)** | **A** | **R** | I | I |
| **Configurar/Autorizar descuento de salida en lotes en `URGENCIA` (`BR-06`, `RF-08`)** | **A / R** | **R** *(Autoriza en Inv.)* | I | I |
| **Consultar `stock_vendible`, ver alertas preventivas y armar Carrito (`PENDIENTE`) (`RF-09`, `RF-10`)** | I | C | **R** | **R** *(venta directa)* |
| **Liquidar Carrito en POS, cobrar y descontar stock por FEFO/FIFO (`RF-12`, `RF-13`, `RF-14`)** | **A** | — | — | **R** |
| **Ejecutar *override* manual de lote vigente con motivo auditado (`BR-07`)** | **A** *(PIN si lote es URGENCIA)* | **C** *(PIN si lote es URGENCIA)* | **R** *(con motivo)* | **R** *(con motivo)* |
| **Iniciar baja por Merma (`CADUCIDAD`, `DANO_FISICO`, `DEFECTO_FABRICA`) y subir fotos (`RF-16`, `RF-17`)** | **A** | **R** | — | — |
| **Registrar y completar Merma por `AJUSTE_FALTANTE` con Acta de Conteo (`BR-11`)** | **A** *(Autoriza con PIN)* | **R** *(Reporta y sube Acta)* | — | — |
| **Auditar y regularizar Mermas `INCUMPLIDA` fuera de SLA diario (`RF-18`)** | **A / R** *(Autoriza cierre)* | **R** *(Carga tardía)* | — | — |
| **Cancelar venta `PAGADO` dentro de la misma sesión de caja abierta (`RF-02`, `RF-19`)** | **A** *(Único que autoriza con PIN)* | — *(Prohibido )* | — | **R** |
| **Registrar Devolución post-día dentro de `DIAS_MAX_DEVOLUCION` con fotos (`RF-02`, `RF-19`)** | **A / R** *(Único que autoriza con PIN)* | I *(Merma automática)* | — | **R** *(Con PIN de Admin)* |
| **Ejecutar Arqueo Ciego de Caja al cierre de turno (`BR-14`, `RF-15`)** | **A** *(Audita descuadres)* | — | — | **R** |
| **Consultar Cierre de Caja Diario/Mensual, Utilidad Neta y Bitácora (`RF-04`, `RF-22`)** | **A / R** | — | — | — |

---

## 5. Especificación de Requerimientos Funcionales y No Funcionales

### 5.1 Requerimientos Funcionales (`RF-01` a `RF-22`)

#### Módulo 1: Seguridad, Usuarios, Auditoría y Gobierno Contextual (`GLOBAL`)
* **RF-01 (Autenticación y Multi-Rol):** El sistema debe autenticar usuarios mediante credenciales cifradas (`BCrypt` costo $\ge 12$ / `Argon2id`) y permitir seleccionar o alternar entre los roles asignados a su cuenta (`usuario_rol`) sin exponer funciones no autorizadas. *(Vinculado a: `BR-01`, `BR-15`, `RNF-08`)*
* **RF-02 (Autorización In-Situ por Supervisor con Separación de Funciones):** En operaciones sensibles el sistema debe presentar un modal de autorización *in-situ* mediante PIN de supervisor sin cerrar la sesión activa del operador, aplicando una estricta separación de funciones: **(a)** para **cancelación de venta `PAGADO` en mismo turno, registro de `devolucion_venta` post-día, validación de merma por `AJUSTE_FALTANTE` y regularización de merma `INCUMPLIDA`**, **únicamente un usuario con rol `ADMIN`** puede autorizar; **(b)** para **habilitar descuentos en lotes en `URGENCIA` o autorizar un *override* manual hacia un lote en `URGENCIA`**, pueden autorizar **`ADMIN` o `ALMACEN`**. *(Vinculado a: `BR-06`, `BR-07`, `BR-11`, `BR-12`, `BR-13`, `BR-15`, `RNF-08`)*
* **RF-03 (Paneles de Configuración Contextual por Módulo):** Cada vista principal del sistema (`GLOBAL`, `INVENTARIO`, `PREVENTA_CARRITO`, `CAJA_POS`, `MERMAS`, `DEVOLUCIONES`) debe incluir una sección de configuración exclusiva para el rol `ADMIN` donde pueda modificar en tiempo real las variables operativas de ese módulo (validadas contra su tipo y rango de la Sección 3.2). *(Vinculado a: `BR-01`, `BR-15`)*
* **RF-04 (Bitácora de Auditoría Inmutable):** El sistema debe registrar automáticamente en `bitacora_auditoria` cualquier cambio de parámetros en `configuracion_sistema`, modificación de precios, autorización de descuento en `URGENCIA`, *override* manual de lote FEFO, inicio/completado/incumplimiento/regularización de mermas, devoluciones, cierres de caja e intentos de PIN de supervisor, guardando el estado previo y nuevo en formato JSON. *(Vinculado a: `BR-01`, `BR-07`, `BR-15`, `RNF-07`)*

#### Módulo 2: Catálogo, Lotes y Logística de Caducidad (`INVENTARIO`)
* **RF-05 (CRUD de Catálogo Cosmético y Precedencia de Umbrales):** Permitir el alta, edición, baja lógica y búsqueda de productos, categorías y marcas (con datos de contacto del proveedor/fabricante según `ADR-004`), soportando código de barras (`EAN-13` o interno), indicador `es_perecedero`, `stock_minimo` y umbrales particulares de alerta (`producto.dias_alerta_preventiva`, `producto.dias_advertencia_urgencia`), los cuales se inicializan con los valores globales de `configuracion_sistema` pero **tienen prioridad sobre estos** en la evaluación del semáforo. *(Vinculado a: `BR-01`, `BR-04`, `BR-09`)*
* **RF-06 (Gestión de Lotes FEFO/FIFO y Costos Históricos):** Permitir el ingreso directo de lotes asociados a un producto (`ADR-004`) con su `codigo_lote`, `fecha_vencimiento` (obligatoria si `es_perecedero = TRUE` y `NULL` si `es_perecedero = FALSE`), `stock_inicial`, `stock_actual` y `costo_compra_unitario`, actualizando atómicamente `producto.stock_total` en la misma transacción ACID. *(Vinculado a: `BR-04`, `BR-09`, `RNF-01`)*
* **RF-07 (Clasificación Automática de Criticidad de Caducidad y Stock Vendible):** Clasificar y actualizar el estado de cada lote perecedero en `NORMAL`, `PREVENTIVA`, `URGENCIA` o `RETIRO` (manteniendo los no perecederos en `NORMAL`), destacando visualmente en el catálogo los lotes en `PREVENTIVA` y `URGENCIA`, y **excluyendo de inmediato los lotes en `RETIRO` del cálculo de `stock_vendible`** además de bloquearlos en Carrito y POS. *(Vinculado a: `BR-02`, `BR-04`, `BR-05`, `BR-09`, `RNF-02`, `RNF-06`)*
* **RF-08 (Precios Promocionales para Lotes en Urgencia):** Permitir exclusivamente a `ADMIN` y `ALMACEN` habilitar un `porcentaje_descuento_urgencia` sobre lotes en estado `URGENCIA` (sugiriendo por defecto `DESCUENTO_URGENCIA_DEFAULT_PCT`), el cual se aplicará automáticamente cuando ese lote sea asignado a una línea de venta y quedará auditado con `id_usuario_autoriza_descuento`. *(Vinculado a: `BR-06`, `BR-15`)*

#### Módulo 3: Atención Omnicanal y Pre-venta (`PREVENTA_CARRITO`)
* **RF-09 (Búsqueda Ágil sobre Stock Vendible y Visibilidad FEFO/FIFO):** Proveer al `ASESOR` y al `CAJERO` un buscador instantáneo por nombre, código de barras, categoría o marca que muestre la existencia física (`stock_total`), el **stock comercialmente disponible (`stock_vendible`)**, el precio vigente y el **Código de Lote sugerido por FEFO** (o **FIFO** por `fecha_ingreso` si `es_perecedero = FALSE`). *(Vinculado a: `BR-02`, `BR-05`, `BR-07`, `BR-09`, `RNF-05`)*
* **RF-10 (Armado de Carrito Temporal para los 4 Canales de Venta):** Permitir estructurar pedidos en estado `PENDIENTE` seleccionando uno de los **4 canales del catálogo `canal_venta` (`MOSTRADOR`, `WHATSAPP`, `MESSENGER`, `FACEBOOK`)** y capturando `cliente_referencia` (obligatorio cuando `requiere_logistica_entrega = TRUE`, `ADR-002`), validando `stock_vendible >= cantidad` y pre-asignando lotes FEFO en `detalle_venta` sin descontar ni reservar el inventario físico. *(Vinculado a: `BR-02`, `BR-07`, `BR-08`)*
* **RF-11 (Expiración Parametrizable de Carritos por Tipo de Canal):** Cancelar automáticamente (`PENDIENTE -> CANCELADO`) todo carrito cuyo tiempo desde `fecha_creacion` supere `MINUTOS_EXPIRACION_CARRITO_MOSTRADOR` (para `MOSTRADOR`) o `MINUTOS_EXPIRACION_CARRITO_REDES` (para `WHATSAPP`, `MESSENGER`, `FACEBOOK`). *(Vinculado a: `BR-01`, `BR-03`, `RNF-02`, `RNF-06`)*

#### Módulo 4: Punto de Venta (POS), Lotes FEFO y Control de Caja (`CAJA_POS`)
* **RF-12 (Recuperación de Carritos y Venta Directa en Mostrador):** Permitir al `CAJERO` buscar carritos `PENDIENTE` vigentes por folio o `cliente_referencia`, o bien iniciar una **venta directa en mostrador** (en cuyo caso el sistema asigna automáticamente `venta.id_asesor = venta.id_cajero`). *(Vinculado a: `BR-02`, `BR-03`, `RNF-05`)*
* **RF-13 (Asignación FEFO con Partición Multi-Lote, Protección de Precio, Override Auditado y Manejo de Desabasto):** Al procesar el cobro en Caja bajo el protocolo único de bloqueo pesimista (`SELECT... FOR UPDATE` por clave primaria con ordenamiento FEFO/FIFO en memoria, `ADR-007`), revalidar la vigencia y disponibilidad real de los lotes:
  1. Si un lote no cubre la cantidad total, dividir automáticamente la línea en `detalle_venta` entre los lotes vigentes necesarios (*Split-Batch FEFO*, `BR-08`).
  2. Respetar el precio neto cotizado en un carrito vigente como **precio máximo garantizado**, o aplicar el precio menor si el lote asignado entró en `URGENCIA` (`BR-06`).
  3. Permitir cambiar manualmente a otro lote vigente (*override*) únicamente capturando un **motivo obligatorio** y registrándolo en `bitacora_auditoria` (exigiendo PIN de `ADMIN`/`ALMACEN` si el lote destino está en `URGENCIA`, `BR-07`).
  4. Si el `stock_vendible` total ya no alcanza al momento del cobro, detener la transacción y permitir al cajero ajustar la cantidad disponible, sustituir el producto o cancelar el carrito con motivo `DESABASTO_EN_CAJA`. *(Vinculado a: `BR-05`, `BR-06`, `BR-07`, `BR-08`, `BR-09`, `BR-15`, `RNF-01`)*
* **RF-14 (Liquidación Atómica con Método Único y Referencia Bancaria):** Procesar el cobro mediante un método de pago único por venta (`EFECTIVO`, `TRANSFERENCIA`, `TARJETA_DEBITO`, `TARJETA_CREDITO`, `ADR-003`). Cuando `metodo_pago.requiere_referencia_bancaria = TRUE`, exigir obligatoriamente el campo `referencia_pago`. Al confirmar, descontar atómicamente `lote_producto.stock_actual` y `producto.stock_total` y actualizar los acumulados de la `caja_sesion` activa. *(Vinculado a: `BR-09`, `BR-14`, `RNF-01`)*
* **RF-15 (Apertura de Sesión Única y Cierre de Caja con Arqueo Ciego):** Exigir una `caja_sesion` `ABIERTA` para cobrar (validada por `trg_venta_validar_caja_bi/bu`), impidiendo mediante la columna virtual generada `cajero_abierto_uq` y su índice `UNIQUE` que un mismo `id_cajero` tenga más de una sesión `ABIERTA` a la vez. En el cierre de turno, solicitar a ciegas `monto_final_efectivo_real` (si `ARQUEO_CIEGO_ACTIVO = TRUE`), calcular `diferencia_efectivo` y `total_ganancia_neta` restando el `monto_reembolsado` completo de las devoluciones, y si `|diferencia_efectivo| > TOLERANCIA_DESCUADRE_CAJA_MXN`, exigir nota justificativa y disparar alerta de auditoría al `ADMIN`. *(Vinculado a: `BR-13`, `BR-14`, `BR-15`)*

#### Módulo 5: Mermas Diferibles, Evidencias Multimedia y Devoluciones (`MERMAS` y `DEVOLUCIONES`)
* **RF-16 (Registro de Merma Diferible con Descuento Inmediato):** Permitir a `ALMACEN` o `ADMIN` registrar una merma (`CADUCIDAD`, `DANO_FISICO`, `DEFECTO_FABRICA`, `AJUSTE_FALTANTE`) descontando el stock en el acto (`BR-10`) y dejándola en estado `PENDIENTE_EVIDENCIA` con `fecha_limite_evidencia` calculada a la `HORA_LIMITE_EVIDENCIA_MERMA` del mismo día. *(Vinculado a: `BR-09`, `BR-10`, `BR-11`, `RNF-01`)*
* **RF-17 (Carga de Evidencia Fotográfica o Acta de Conteo vía Garage + `imgproxy`):** Para `CADUCIDAD`, `DANO_FISICO` y `DEFECTO_FABRICA`, exigir la carga de al menos `MINIMO_FOTOS_EVIDENCIA_MERMA` fotografías del insumo y observaciones detalladas. Para **`AJUSTE_FALTANTE`**, exigir autorización *in-situ* por PIN de `ADMIN` (`merma.id_usuario_autoriza_merma`) y la carga de la imagen/escaneo del **Acta de Conteo Físico firmada mancomunadamente** para pasar la merma a `COMPLETADA`. *(Vinculado a: `BR-11`, `BR-15`, `RNF-03`)*
* **RF-18 (Vigilancia de SLA Diario y Regularización de Mermas `INCUMPLIDA`):** Si al llegar `HORA_LIMITE_EVIDENCIA_MERMA` existen mermas en `PENDIENTE_EVIDENCIA`, transicionarlas a `INCUMPLIDA`, marcar `alerta_admin_enviada = TRUE` y emitir alerta prioritaria al `ADMIN`. Permitir que una merma `INCUMPLIDA` sea regularizada posteriormente a `COMPLETADA` mediante la carga tardía de evidencia y autorización de `ADMIN`, conservando `alerta_admin_enviada = TRUE` y `fecha_completado > fecha_limite_evidencia` para preservar la métrica histórica de `KPI-04`. *(Vinculado a: `BR-11`, `BR-15`, `RNF-02`, `RNF-06`)*
* **RF-19 (Cancelación en Mismo Turno vs. Devolución Post-Día en Ventana Móvil):** Con autorización exclusiva por PIN de `ADMIN` (`RF-02`):
  1. **En el mismo turno (`caja_sesion` `ABIERTA`):** Permitir cancelar una venta `PAGADO` reintegrando al lote original únicamente las piezas **100% intactas**; si la pieza presenta defecto de fábrica detectado en mostrador, generar baja automática en `merma` (`DEFECTO_FABRICA`); si fue abierta/dañada por el cliente, rechazar la cancelación.
  2. **En días posteriores (`caja_sesion` original `CERRADA`):** Permitir registrar una `devolucion_venta` **dentro de la ventana móvil de `DIAS_MAX_DEVOLUCION` días naturales desde `venta.fecha_pago`** (`ADR-001`), exclusivamente por `DEFECTO_FABRICA`, exigiendo mínimo `MINIMO_FOTOS_EVIDENCIA_DEVOLUCION` fotos en `Garage`, afectando financieramente la `caja_sesion` activa del día actual (dejando inmutable la caja histórica, `BR-13`) y enviando automáticamente la pieza defectuosa a `merma`. *(Vinculado a: `BR-09`, `BR-10`, `BR-12`, `BR-13`, `BR-15`, `RNF-01`, `RNF-03`)*

#### Módulo 6: Reportes Ejecutivos y Operativos
* **RF-20 (Tablero Crítico de Caducidad, Stock Vendible Bajo y Mermas Incumplidas):** Vista consolidada de lotes en `URGENCIA`/`RETIRO`, productos con **`stock_vendible <= stock_minimo`** y mermas en estado `PENDIENTE_EVIDENCIA` o `INCUMPLIDA`. *(Vinculado a: `BR-04`, `BR-05`, `BR-09`, `BR-11`)*
* **RF-21 (Reporte de Existencias, Mermas y Devoluciones con Visor `imgproxy`):** Consulta filtrable del inventario por lote (mostrando `stock_total` y `stock_vendible`) y del historial de mermas/devoluciones con visualización rápida de fotografías y actas optimizadas por `imgproxy`. *(Vinculado a: `BR-04`, `BR-09`, `BR-11`, `BR-12`, `RNF-03`, `RNF-05`)*
* **RF-22 (Reporte de Cierre de Caja por Sesión, Diario y Consolidado Mensual):** Estado de resultados operativo con ingresos brutos por canal y método de pago (con sus referencias bancarias), diferencias de arqueo ciego frente a `TOLERANCIA_DESCUADRE_CAJA_MXN`, costo de lo vendido por lote (`COGS`), pérdidas por mermas directas y cálculo exacto tanto de la **Ganancia Neta por Sesión de Caja** (restando el `monto_reembolsado` completo) como de la **Utilidad Neta Operativa Diaria y Mensual** filtrando mermas directas con `NOT EXISTS (SELECT 1 FROM detalle_devolucion dd WHERE dd.id_merma_generada = m.id_merma)` para contabilizar el costo de las piezas destruidas sin doble resta. *(Vinculado a: `BR-06`, `BR-08`, `BR-13`, `BR-14`)*

---

### 5.2 Requerimientos No Funcionales y de Calidad (`RNF-01` a `RNF-10`)

* **RNF-01 (Aislamiento Transaccional ACID y Jerarquía Única de Bloqueo Pesimista — `ADR-007`):** El motor de persistencia (`MariaDB 11 InnoDB`) y la capa de servicio Java (`Spring Boot 4.1.2`) deben ejecutar toda liquidación de venta, alta de lote, merma y devolución bajo transacciones ACID (`READ COMMITTED` / `REPEATABLE READ`), utilizando `SELECT... FOR UPDATE` bajo un **único orden jerárquico determinista en todo el sistema (`ADR-007`)**: primero se bloquean las filas de `producto` en orden `id_producto ASC` y después se bloquean los lotes de `lote_producto` estrictamente por clave primaria en orden **`id_lote_producto ASC`**, calculando el orden FEFO (`fecha_vencimiento ASC`) o FIFO (`fecha_ingreso ASC`) **en memoria en Java**. Esto erradica de raíz *race conditions*, *overselling* y *deadlocks* `AB-BA` entre ventas y mermas concurrentes.
* **RNF-02 (Motor Híbrido de Reglas Temporales — Defensa en Profundidad):** La evaluación de tiempos (caducidad de lotes `BR-04`/`BR-05`, expiración de carritos `BR-03` y SLA de mermas `BR-11`) debe operar mediante un `@Scheduled` en segundo plano en la capa de aplicación Java combinado con validación reactiva (*Lazy Evaluation*) en cada consulta y transacción crítica.
* **RNF-03 (Arquitectura Desacoplada de Almacenamiento Multimedia — `Garage` + `imgproxy`):** Queda prohibido almacenar archivos binarios (`BLOB`) en la base de datos relacional. Las fotografías y actas de evidencia se persistirán en **Garage (Object Storage compatible con S3)** y serán procesadas y servidas a través de **`imgproxy`** (conversión automática a `WebP`/`AVIF`, redimensionado y URLs firmadas HMAC), registrando en `evidencia_archivo` únicamente sus metadatos y el hash `SHA-256`.
* **RNF-04 (Arquitectura Modular en Capas y Stack Estándar):** Separación estricta entre Capa de Exposición / Presentación (`API REST con Spring Web MVC + DTOs` con mensajes y validaciones en español para clientes web/móviles de escritorio y tabletas), Capa de Aplicación/Dominio (Servicios transaccionales Java 21, Motor FEFO/FIFO en memoria, Scheduler y Auditoría) y Capa de Persistencia/Integración (`Spring Data JPA` + `JdbcClient`/`NamedParameterJdbcTemplate` + Cliente S3 `Garage`, `ADR-006`, `ADR-007`).
* **RNF-05 (Rendimiento y Tiempos de Respuesta):** Las búsquedas de catálogo (`stock_vendible`) y recuperación de folios en POS deben responder en `< 300 ms` (p95), y las miniaturas de evidencia servidas vía `imgproxy` en `< 200 ms` (p95) en red local.
* **RNF-06 (Estandarización de Zona Horaria Oficial — `America/Mexico_City`):** El huso horario IANA `America/Mexico_City` debe configurarse de forma persistente en tres niveles: (1) en el servidor `MariaDB` mediante `default-time-zone = 'America/Mexico_City'` en `my.cnf` / `docker-compose.yml` (con las tablas IANA `mysql.time_zone_name` cargadas mediante `mariadb-tzinfo-to-sql /usr/share/zoneinfo | mariadb -u root mysql`), (2) en la cadena de conexión JDBC del driver oficial **MariaDB Connector/J 3.x** (`org.mariadb.jdbc.Driver`) utilizando la propiedad nativa **`timezone=America/Mexico_City`** (`jdbc:mariadb://localhost:3306/lash_store?timezone=America/Mexico_City`; nota: `serverTimezone` corresponde a MySQL Connector/J y no aplica en MariaDB Connector/J 3.x), y (3) en el arranque de la JVM (`-Duser.timezone=America/Mexico_City` y `TimeZone.setDefault(...)`), además de ejecutar en el DDL `SET SESSION time_zone = 'America/Mexico_City'` con manejador `CONTINUE HANDLER FOR 1298` hacia `'-06:00'` para entornos locales sin tablas IANA cargadas.
* **RNF-07 (Garantía Técnica de Inmutabilidad `Append-Only` y Protección de Cajas Cerradas en BD):** La inmutabilidad de `bitacora_auditoria` (`BR-15`) y de las sesiones de caja `CERRADA` (`BR-13`) debe estar blindada a nivel del motor `MariaDB` mediante: (1) revocación de privilegios `UPDATE, DELETE, DROP, TRUNCATE` sobre `bitacora_auditoria` para el usuario SQL de la aplicación; (2) los *triggers* `trg_bitacora_auditoria_no_update` y `trg_bitacora_auditoria_no_delete`; (3) los *triggers* `trg_caja_sesion_inmutable_update` (utilizando el operador *null-safe* `NOT (NEW.col <=> OLD.col)`) y `trg_caja_sesion_no_delete`; y (4) los *triggers* `trg_venta_validar_caja_bi` y `trg_venta_validar_caja_bu` que impiden asociar ventas nuevas o cancelar ventas sobre sesiones de caja en estado `CERRADA`.
* **RNF-08 (Seguridad de Credenciales y Rate-Limiting de PIN de Supervisor):** Las contraseñas (`password_hash`) y los PIN de autorización *in-situ* (`pin_supervisor_hash`) deben almacenarse cifrados con `BCrypt` (factor de costo $\ge 12$). El endpoint de autorización *in-situ* (`RF-02`) debe contabilizar los intentos fallidos consecutivos por supervisor; al alcanzar `MAX_INTENTOS_PIN_SUPERVISOR` (def. `3`), bloqueará la autorización por PIN de ese supervisor durante `MINUTOS_BLOQUEO_PIN_SUPERVISOR` (def. `15` minutos) y registrará una alerta de seguridad crítica en `bitacora_auditoria`.
* **RNF-09 (Política de Respaldos Automatizados 3-2-1 y Recuperación):** El entorno debe ejecutar diariamente al cierre de jornada (`23:00` hrs `America/Mexico_City`) un respaldo transaccional consistente de `MariaDB` (`mysqldump --single-transaction --routines --triggers` o `mariabackup`) junto con la sincronización incremental del bucket `lash-store-evidencias` de `Garage` (`rclone sync` / `aws s3 sync`), conservando 3 copias en 2 medios distintos y 1 copia cifrada fuera del servidor principal, cumpliendo con un **RPO (Recovery Point Objective) $\le 24$ horas** (o $\le 15$ min con *binary log* activo) y un **RTO (Recovery Time Objective) $\le 2$ horas**.
* **RNF-10 (Plan de Contingencia Operativa ante Caída de Red o Servidor):**
  1. **Caída de enlace a Internet con red local (`LAN`) activa:** Dado que los contenedores (`Spring Boot`, `MariaDB`, `Garage`, `imgproxy`) corren en el servidor local de la sucursal, la operación en piso (`PREVENTA_CARRITO`, `CAJA_POS`, `INVENTARIO`, `MERMAS`) continúa al `100%` sin interrupción; para pedidos de redes sociales o transferencias SPEI, el personal verifica el pago desde red celular móvil y captura el folio/referencia en el POS local.
  2. **Indisponibilidad temporal del servidor local:** Se activa el protocolo de **Talonario Físico de Contingencia Foliado**: el asesor/cajero inspecciona visualmente la fecha de caducidad impresa en el envase (manteniendo el bloqueo estricto de caducados `BR-05`), anota en el talonario el `codigo_lote` físico entregado, cantidad, precio y `referencia_pago`, y al restablecerse el servidor captura los folios de contingencia en orden cronológico estricto antes de ejecutar el arqueo ciego del turno.

---

## 6. Arquitectura del Sistema de Información y Modelo de Datos

### 6.1 Diagrama de Arquitectura de Componentes y Stack Tecnológico (`ADR-006`, `ADR-007`)

```mermaid
flowchart TB
    subgraph Clientes["Estaciones de Trabajo en Sucursal (Clientes Consumidores de API REST)"]
        UI_Asesor["Tablet / PC: Asesor de Ventas (Piso y Redes)"]
        UI_Cajero["Estación POS: Cajero (Mostrador)"]
        UI_Almacen["Estación Almacén: Inventario, Lotes y Mermas"]
        UI_Admin["Consola Administrador: Gobierno por Vista, Reportes y Auditoría"]
    end

    subgraph Backend["Aplicación Empresarial LSSPVI — Java 21 LTS + Spring Boot 4.1.2 (TZ: America/Mexico_City)"]
        Auth["Spring Security 6 (RBAC Multi-Rol, BCrypt Cost 12,\nElevación In-Situ por PIN con Rate-Limiting RNF-08)"]
        Web["Capa Web API REST (Controladores @RestController + DTOs)"]

        subgraph Servicios["Capa de Lógica de Negocio (@Transactional ACID)"]
            SrvCat["Servicio Catálogo, Lotes FEFO/FIFO y Stock Vendible"]
            SrvPos["Servicio Pre-venta y POS (Split-Batch, Precio Garantizado, Override Auditado)"]
            SrvMerma["Servicio Mermas Diferibles, Acta Faltantes y Devoluciones (Ventana Móvil)"]
            SrvCaja["Servicio Sesiones de Caja Única y Arqueo Ciego"]
            SrvConfig["Servicio Configuración Contextual y Bitácora Append-Only"]
            Scheduler["Motor @Scheduled + Lazy Evaluation (Expiración Carritos / Caducidad / SLA 21:00)"]
        end

        DAO["Capa de Persistencia Híbrida:\nSpring Data JPA (CRUD) + JdbcClient / SELECT FOR UPDATE por PK (ADR-007)"]
        StorageClient["Cliente S3 (AWS SDK for Java v2 para Garage)\n+ Generador de Hash SHA-256 y URLs Firmadas HMAC"]
    end

    subgraph Infraestructura["Infraestructura en Contenedores (docker-compose.yml)"]
        DB[("MariaDB 11.x (InnoDB, utf8mb4)\n24 Tablas + Vista v_inventario_stock_vendible\n+ 9 Triggers de Integridad e Inmutabilidad")]
        Blob[("Garage Object Storage (S3)\nBucket: lash-store-evidencias\n(Fotos de Mermas, Devoluciones y Actas)")]
        ImgProxy["Servidor darthsim/imgproxy\nConversión al vuelo a WebP y Redimensionado (< 200 ms)"]
    end

    Clientes --> Auth
    Auth --> Web
    Web --> Servicios
    Scheduler --> SrvPos
    Scheduler --> SrvCat
    Scheduler --> SrvMerma
    Servicios --> DAO
    DAO --> DB
    SrvMerma --> StorageClient
    StorageClient --> Blob
    ImgProxy --> Blob
    Clientes -. "Visualización optimizada WebP (URL firmada)".-> ImgProxy
```

### 6.2 Matriz de Sistema de Información (Entradas, Procesamiento, Salidas y Persistencia)

| Subsistema | Entradas (Inputs) | Procesamiento y Reglas de Validación | Salidas (Outputs) | Persistencia (BD + Storage) |
| :--- | :--- | :--- | :--- | :--- |
| **1. Recepción y Lotes (`INVENTARIO`)** | Datos del producto (`EAN-13`, marca, categoría, `es_perecedero`), código de lote, cantidad, costo unitario, fecha de vencimiento (si `es_perecedero=TRUE`). | Valida unicidad `(id_producto, codigo_lote)`, calcula estado inicial de alerta dando prioridad a los umbrales de `producto` sobre `configuracion_sistema` y suma a `stock_total` y `stock_vendible` en transacción ACID. | Etiqueta/Código de lote visual y alerta en tablero si ingresa en ventana preventiva/urgencia. | `producto`, `lote_producto`, `estado_alerta`, `bitacora_auditoria`. |
| **2. Pre-venta (`PREVENTA_CARRITO`)** | Selección de artículos, cantidades, canal (`MOSTRADOR`, `WHATSAPP`, `MESSENGER`, `FACEBOOK`) y `cliente_referencia` (obligatorio en redes, `ADR-002`). | Verifica **`stock_vendible >= cantidad`**, sugiere lote por FEFO (o FIFO si `es_perecedero=FALSE`), congela precio máximo garantizado y asigna `fecha_expiracion_carrito` según el canal. | Folio único de carrito `PENDIENTE` y resumen de pre-asignación FEFO para caja. | `venta` (`PENDIENTE`), `detalle_venta`. |
| **3. Liquidación POS (`CAJA_POS`)** | Folio de carrito (o venta directa donde `id_asesor = id_cajero`), método de pago único (`ADR-003`), `monto_recibido` o `referencia_pago`, y motivo si hay *override* de lote. | `SELECT... FOR UPDATE` en orden `id_producto ASC`, luego `id_lote_producto ASC` (`ADR-007`), revalida no-expiración y `stock_vendible`, ordena FEFO/FIFO en memoria, ejecuta *Split-Batch* (o flujo de desabasto si ya no alcanza), aplica precio garantizado o menor si entró en `URGENCIA`, descuenta `stock_actual` y `stock_total` y suma a la `caja_sesion` activa. | Comprobante de venta `PAGADO` con códigos de lote entregados y cambio. | `venta` (`PAGADO`), `detalle_venta`, `lote_producto`, `producto`, `caja_sesion`, `bitacora_auditoria`. |
| **4. Mermas Diferibles (`MERMAS`)** | Producto, lote, cantidad, motivo (`CADUCIDAD`, `DANO_FISICO`, `DEFECTO_FABRICA`, `AJUSTE_FALTANTE`); fotos del insumo o Acta firmada + PIN de `ADMIN` (en `AJUSTE_FALTANTE`). | Descuenta stock al instante en `PENDIENTE_EVIDENCIA` (`BR-10`). Sube archivo a `Garage`, calcula `SHA-256` y valida SLA (`21:00` hrs). Si vence pasa a `INCUMPLIDA`; permite regularizar `INCUMPLIDA -> COMPLETADA` con carga tardía y PIN `ADMIN`. | Confirmación de merma `COMPLETADA` o Alerta Urgente al Admin si pasa a `INCUMPLIDA`. | `merma`, `evidencia_archivo`, `bitacora_auditoria` + Objeto en `Garage` servido por `imgproxy`. |
| **5. Devoluciones (`DEVOLUCIONES`)** | Folio de venta `PAGADO`, PIN exclusivo de `ADMIN`, motivo `DEFECTO_FABRICA`, líneas devueltas y mínimo `MINIMO_FOTOS_EVIDENCIA_DEVOLUCION` fotos. | En mismo turno: pieza intacta vuelve al lote, pieza con defecto va a `merma`. En post-día: valida en servicio y *trigger* SQL que **`DATEDIFF(hoy, venta.fecha_pago) <= DIAS_MAX_DEVOLUCION`**; deja intacta la caja cerrada (`BR-13`), afecta la `caja_sesion` activa y envía la pieza a `merma`. | Comprobante de devolución/reembolso y registro automático de `merma` (`DEFECTO_FABRICA`). | `devolucion_venta`, `detalle_devolucion`, `merma`, `evidencia_archivo`, `caja_sesion` (actual), `bitacora_auditoria`. |
| **6. Corte de Caja (`CAJA_POS`)** | Efectivo físico contado a ciegas (`monto_final_efectivo_real`) y `notas` (obligatorias si supera `TOLERANCIA_DESCUADRE_CAJA_MXN`). | Compara contra `monto_final_efectivo_esperado`, calcula `diferencia_efectivo` y `total_ganancia_neta` restando `monto_reembolsado` completo, y bloquea la sesión permanentemente (`CERRADA`). | Reporte de Arqueo Ciego y Estado de Resultados por Sesión, Día y Mes (`RF-22`). | `caja_sesion` (`CERRADA`), `bitacora_auditoria`. |

---

### 6.3 Modelo de Datos Relacional Consolidado (**24 Tablas** en 3FN con Desnormalización Controlada)

El esquema relacional `lash_store` definido en [IADRP_DDL.sql](IADRP_DDL.sql) consta exactamente de **24 tablas** (`6` de Seguridad/Gobierno + `9` Catálogos 3FN + `4` de Inventario/Lotes/Evidencias + `5` de Caja/POS/Garantías) más **1 vista operativa (`v_inventario_stock_vendible`)** y **`9 *triggers*` de integridad e inmutabilidad** bajo motor `InnoDB` (`utf8mb4_unicode_ci`):

```mermaid
erDiagram
    USUARIO ||--o{ USUARIO_ROL: "tiene"
    ROL ||--o{ USUARIO_ROL: "asignado_a"
    CATEGORIA ||--o{ PRODUCTO: "clasifica"
    MARCA ||--o{ PRODUCTO: "fabrica"
    PRODUCTO ||--o{ LOTE_PRODUCTO: "contiene_stock_en"
    ESTADO_ALERTA ||--o{ LOTE_PRODUCTO: "semaforo_caducidad"
    USUARIO |o--o{ LOTE_PRODUCTO: "autoriza_descuento_urgencia"

    USUARIO ||--o{ CAJA_SESION: "opera_como_cajero"
    USUARIO |o--o{ CAJA_SESION: "audita_arqueo_ciego"
    ESTADO_CAJA ||--o{ CAJA_SESION: "estado"

    CAJA_SESION |o--o{ VENTA: "registra_cobro"
    CANAL_VENTA ||--o{ VENTA: "origen_omnicanal"
    USUARIO ||--o{ VENTA: "arma_carrito_asesor"
    USUARIO |o--o{ VENTA: "cobra_cajero"
    USUARIO |o--o{ VENTA: "autoriza_cancelacion_admin"
    ESTADO_VENTA ||--o{ VENTA: "ciclo_vida"
    METODO_PAGO |o--o{ VENTA: "forma_pago_unica"

    VENTA ||--|{ DETALLE_VENTA: "desglosa_particion_lote"
    PRODUCTO ||--o{ DETALLE_VENTA: "vendido_en"
    LOTE_PRODUCTO ||--o{ DETALLE_VENTA: "fk_compuesta_producto_lote"

    PRODUCTO ||--o{ MERMA: "baja_inventario"
    LOTE_PRODUCTO ||--o{ MERMA: "fk_compuesta_producto_lote"
    MOTIVO_MERMA ||--o{ MERMA: "causa_baja"
    ESTADO_MERMA ||--o{ MERMA: "sla_evidencia"
    USUARIO ||--o{ MERMA: "reporta_almacen"
    USUARIO |o--o{ MERMA: "autoriza_admin_faltante_o_incumplida"

    VENTA ||--o{ DEVOLUCION_VENTA: "garantia_ventana_movil"
    CAJA_SESION ||--o{ DEVOLUCION_VENTA: "afecta_caja_actual"
    METODO_PAGO ||--o{ DEVOLUCION_VENTA: "medio_reembolso"
    USUARIO ||--o{ DEVOLUCION_VENTA: "procesa_cajero"
    USUARIO ||--o{ DEVOLUCION_VENTA: "autoriza_admin"
    DEVOLUCION_VENTA ||--|{ DETALLE_DEVOLUCION: "lineas_devueltas"
    DETALLE_VENTA ||--o{ DETALLE_DEVOLUCION: "fk_compuesta_linea_producto_lote"
    MERMA |o--o| DETALLE_DEVOLUCION: "genera_merma_defecto"

    MERMA |o--o{ EVIDENCIA_ARCHIVO: "respaldada_por_fotos_o_acta"
    DEVOLUCION_VENTA |o--o{ EVIDENCIA_ARCHIVO: "respaldada_por_fotos"
    USUARIO ||--o{ EVIDENCIA_ARCHIVO: "sube_evidencia"

    MODULO_SISTEMA ||--o{ CONFIGURACION_SISTEMA: "agrupa_por_vista"
    USUARIO |o--o{ CONFIGURACION_SISTEMA: "modifica_parametro"
    MODULO_SISTEMA ||--o{ BITACORA_AUDITORIA: "contexto_evento"
    USUARIO ||--o{ BITACORA_AUDITORIA: "ejecuta_accion"
    USUARIO |o--o{ BITACORA_AUDITORIA: "autoriza_in_situ"
```

#### Especificación de Ajustes Clave de Ingeniería en el Esquema SQL (`IADRP_DDL.sql`)

1. **Declaración Formal de Desnormalización Controlada sobre Base 3FN:**
   - Todas las tablas catálogo y transaccionales eliminan dependencias parciales y transitivas no controladas. Sin embargo, para cumplir con `RNF-05` (`< 300 ms` en buscador POS) y garantizar cierres contables inmutables (`BR-13`), se mantienen tres estructuras de **desnormalización controlada**:
     - **`producto.stock_total`:** Equivale a $\sum \text{lote\_producto.stock\_actual}$ de los lotes activos del producto. Se mantiene 100% consistente porque toda alta de lote, cobro POS, cancelación en turno y registro de merma actualiza ambas tablas dentro de la misma transacción ACID bajo bloqueo pesimista (`SELECT... FOR UPDATE`). Adicionalmente, la vista SQL `v_inventario_stock_vendible` calcula en tiempo real tanto `stock_total` como `stock_vendible` (excluyendo `RETIRO`).
     - **`lote_producto.id_estado_alerta`:** Materializa el estado del semáforo (`NORMAL`, `PREVENTIVA`, `URGENCIA`, `RETIRO`) para formar parte del índice compuesto `idx_lote_producto_fefo (id_producto, activo, id_estado_alerta, fecha_vencimiento)`. Es actualizado por el motor híbrido (*Scheduler* + *Lazy Evaluation*) y validado para no perecederos por los *triggers* `trg_lote_producto_perecedero_bi/bu`.
     - **Totales financieros en `caja_sesion` e importes calculados en `detalle_venta` / `merma`:** Se persisten como *snapshot* contable histórico al cerrar cada operación.

2. **Integridad Referencial Cruzada mediante Foreign Keys Compuestas:**
   - En `lote_producto` se define `CONSTRAINT uq_lote_producto_id_compuesto UNIQUE (id_producto, id_lote_producto)` y en `detalle_venta` se define `CONSTRAINT uq_detalle_venta_id_compuesto UNIQUE (id_detalle_venta, id_producto, id_lote_producto)`.
   - De este modo, `detalle_venta`, `merma` y `detalle_devolucion` utilizan **Foreign Keys compuestas** (`FOREIGN KEY (id_producto, id_lote_producto) REFERENCES lote_producto (id_producto, id_lote_producto)`), haciendo físicamente imposible en el motor InnoDB asociar a una venta, merma o devolución un lote que pertenezca a otro producto distinto.

3. **Dónde Vive la Regla de Ventana Móvil de Devoluciones (`ADR-001`):**
   - Dado que una restricción `CHECK` en SQL no puede consultar otra tabla (`venta.fecha_pago`), la regla `BR-12` (ventana móvil `DIAS_MAX_DEVOLUCION`) se hace cumplir en **dos capas defensivas**:
     1. **Capa de Servicio Transaccional Java (`SrvMerma`):** Verifica `venta.id_estado_venta == PAGADO`, calcula los días naturales transcurridos en zona `America/Mexico_City` contra el parámetro `DIAS_MAX_DEVOLUCION` y valida que las cantidades devueltas acumuladas no excedan `detalle_venta.cantidad`.
     2. **Trigger en Base de Datos (`trg_devolucion_venta_before_insert`):** Antes de insertar en `devolucion_venta`, consulta `venta.fecha_pago` y `venta.id_estado_venta` y lee el valor vigente de `DIAS_MAX_DEVOLUCION` en `configuracion_sistema`; si la venta no está en estado `PAGADO` o si `DATEDIFF(DATE(NEW.fecha_devolucion), DATE(v_fecha_pago)) > v_dias_max`, aborta con `SIGNAL SQLSTATE '45000'`.

4. **Soporte de Validación Mancomunada en `merma` y Metadatos de Rango en `configuracion_sistema`:**
   - En `merma` se define `id_usuario_autoriza_merma INT NULL` (`FK -> usuario`) para registrar la firma *in-situ* del `ADMIN` en bajas por `AJUSTE_FALTANTE` y en la regularización de mermas `INCUMPLIDA`.
   - En `configuracion_sistema` se definen las columnas `rango_valido VARCHAR(100) NOT NULL` y `valor_defecto VARCHAR(250) NOT NULL` para documentar y validar en base de datos el dominio permitido de los 16 parámetros configurables de la Sección 3.2.

5. **Columna Generada `UNIQUE` para Sesión Única y Catálogo de 9 Triggers Activos:**
   - **Sesión única por cajero sin trigger:** La invariante se delega exclusivamente a la columna virtual generada `cajero_abierto_uq INT GENERATED ALWAYS AS (IF(id_estado_caja = 1, id_cajero, NULL)) VIRTUAL` con la restricción `CONSTRAINT uq_caja_sesion_unica_abierta UNIQUE (cajero_abierto_uq)`. **Justificación:** un `SELECT COUNT(*)` dentro de un trigger no bloquea el rango de índice bajo lecturas concurrentes y no se dispara en sentencias `UPDATE`, mientras que el índice `UNIQUE` B-Tree de InnoDB serializa atómicamente cualquier `INSERT` o `UPDATE` concurrente del mismo `id_cajero` cuando `id_estado_caja = 1` (permitiendo múltiples sesiones cerradas gracias a la semántica SQL de `NULL` en índices `UNIQUE`), lo que hace innecesario un trigger adicional.
   - **Conteo exacto de los 9 *triggers* en `IADRP_DDL.sql`:**
     1. `trg_bitacora_auditoria_no_update` (`BEFORE UPDATE ON bitacora_auditoria`)
     2. `trg_bitacora_auditoria_no_delete` (`BEFORE DELETE ON bitacora_auditoria`)
     3. `trg_caja_sesion_inmutable_update` (`BEFORE UPDATE ON caja_sesion`, con operador *null-safe* `<=>`)
     4. `trg_caja_sesion_no_delete` (`BEFORE DELETE ON caja_sesion`)
     5. `trg_venta_validar_caja_bi` (`BEFORE INSERT ON venta`)
     6. `trg_venta_validar_caja_bu` (`BEFORE UPDATE ON venta`)
     7. `trg_lote_producto_perecedero_bi` (`BEFORE INSERT ON lote_producto`)
     8. `trg_lote_producto_perecedero_bu` (`BEFORE UPDATE ON lote_producto`)
     9. `trg_devolucion_venta_before_insert` (`BEFORE INSERT ON devolucion_venta`)

---

## 7. Plan de Alcance por Fases: Walking Skeleton, Entrega del Diplomado (12 Semanas) y Evolución Post-MVP (`ADR-005`)

Conforme a las decisiones **`ADR-005`**, **`ADR-006`** y **`ADR-007`**, el alcance entregable del Diplomado integra la totalidad de los **6 módulos (`RF-01` a `RF-22`) y las 24 tablas** del sistema sobre el stack `Spring Boot 4.1.2 + Java 21 + MariaDB 11 + Garage + imgproxy`, ejecutado en **12 semanas (6 iteraciones de 2 semanas)** a partir de un **Walking Skeleton** inicial.

### 7.1 Alcance Entregable del Diplomado (Release 1.0 Integral — Plan de 12 Semanas)

| Iteración | Semanas | Nombre de la Iteración | Entregables Técnicos y Requerimientos Cubiertos (`RF` / `RNF` / `BR`) |
| :---: | :---: | :--- | :--- |
| **Iteración 0** | **Semanas 1–2** | **Walking Skeleton (Esqueleto Funcional de Punta a Punta)** | • Orquestación `docker-compose.yml` levantando `MariaDB 11` (`--default-time-zone=America/Mexico_City` con tablas IANA), `Garage` (con bucket `lash-store-evidencias`) e `imgproxy` (`ADR-006`, `RNF-03`, `RNF-06`).<br>• Ejecución íntegra de `IADRP_DDL.sql` (24 tablas, vista `v_inventario_stock_vendible`, **9 *triggers*** y datos semilla, `RNF-07`).<br>• Esqueleto API REST `Spring Boot 4.1.2` (sin capa de seguridad inicial): consulta de 1 producto mostrando `stock_vendible` y lote FEFO, liquidación atómica de 1 venta directa en una `caja_sesion` abierta con `SELECT... FOR UPDATE` por PK (`ADR-007`, `RNF-01`) y subida/visualización de 1 imagen de prueba vía `Garage` + `imgproxy`. |
| **Iteración 1** | **Semanas 3–4** | **Catálogo, Lotes FEFO/FIFO, Semáforo en 4 Estados y Gobierno Contextual** | • CRUD de productos, categorías, marcas y alta de lotes con costos históricos (`RF-05`, `RF-06`, `ADR-004`).<br>• **Semáforo de Caducidad en 4 Estados (`NORMAL`, `PREVENTIVA`, `URGENCIA`, `RETIRO`)** mediante motor híbrido `@Scheduled` + *Lazy Evaluation* con precedencia de umbrales por producto (`BR-04`, `BR-05`, `RF-07`, `RNF-02`).<br>• Configuración de descuentos en `URGENCIA` (`BR-06`, `RF-08`).<br>• Paneles de configuración contextual por vista y bitácora `Append-Only` (`BR-01`, `BR-15`, `RF-03`, `RF-04`). |
| **Iteración 2** | **Semanas 5–6** | **Pre-venta Omnicanal y Motor POS (*Split-Batch FEFO*)** | • Buscador sobre `stock_vendible` y armado de carritos `PENDIENTE` para `MOSTRADOR`, `WHATSAPP`, `MESSENGER` y `FACEBOOK` (`BR-02`, `RF-09`, `RF-10`, `ADR-002`).<br>• Expiración diferenciada por tipo de canal (`BR-03`, `RF-11`).<br>• Cobro POS con partición multi-lote (*Split-Batch FEFO*), protección de precio máximo garantizado en carrito vigente, *override* manual de lote con motivo auditado, rutas de resolución de desabasto en caja y captura obligatoria de `referencia_pago` en método único (`BR-07`, `BR-08`, `BR-14`, `RF-12`, `RF-13`, `RF-14`, `ADR-003`). |
| **Iteración 3** | **Semanas 7–8** | **Arqueo Ciego y Mermas Diferibles con SLA Multimedia** | • Apertura de sesión única por cajero (`cajero_abierto_uq`) y cierre con arqueo ciego y validación de `TOLERANCIA_DESCUADRE_CAJA_MXN` (`BR-14`, `RF-15`).<br>• Baja inmediata de stock en merma diferible (`BR-10`, `RF-16`), carga de fotos a `Garage` + `imgproxy` (`RF-17`), registro de doble responsable y Acta para `AJUSTE_FALTANTE` y vigilancia/regularización de mermas `INCUMPLIDA` (`BR-11`, `RF-18`). |
| **Iteración 4** | **Semanas 9–10** | **Cancelaciones y Devoluciones en Ventana Móvil** | • Cancelaciones en mismo turno diferenciando pieza intacta vs. defecto de fábrica y devoluciones post-día dentro de la ventana móvil `DIAS_MAX_DEVOLUCION` con envío automático a merma e inmutabilidad de cajas cerradas (`BR-12`, `BR-13`, `RF-19`, `ADR-001`). |
| **Iteración 5** | **Semanas 11–12** | **Reportes Ejecutivos, Capa de Seguridad Final, Concurrencia y Cierre** | • Tablero crítico (`RF-20`), reporte de existencias y visor de evidencias `imgproxy` (`RF-21`), y reporte financiero por sesión, diario y mensual con filtro `NOT EXISTS` de mermas por devolución (`RF-22`).<br>• **Capa de seguridad al final de todo:** `Spring Security 6`, login multi-rol RBAC (`RF-01`), elevación *in-situ* por PIN con *rate-limiting* tras `MAX_INTENTOS_PIN_SUPERVISOR` intentos (`RF-02`, `RNF-08`) y protección de endpoints por rol.<br>• Script de respaldo automatizado 3-2-1 (`RNF-09`), manual de contingencia offline (`RNF-10`), pruebas de concurrencia sobre `SELECT... FOR UPDATE` (`RNF-05`) y entrega final del Diplomado. |

### 7.2 Evolución Futura (Post-MVP / Release 2.0+)
Capacidades programadas para una fase posterior una vez estabilizada la operación del Release 1.0 en la sucursal:
1. **Padrón de Clientes (`cliente`), Historial de Recompra y Listas de Precios de Mayoreo para *Lashistas* (`ADR-002`).**
2. **Soporte de Pagos Mixtos / Divididos (`venta_pago` 1:N) en una misma transacción POS (`ADR-003`).**
3. **Módulo de Proveedores (`proveedor`) y Órdenes de Compra con Recepción Parcial (`ADR-004`).**
4. **Integración Automatizada con WhatsApp Business API / Meta Webhook:** Creación asistida de pre-carritos desde conversaciones de WhatsApp/Messenger y envío automático del folio de pago al chat de la clienta.
5. **Conciliación Automática de Transferencias SPEI (CoDi / Webhook Bancario):** Validación automática de la clave de rastreo SPEI sin depender de la conciliación visual del estado de cuenta por el Administrador.
6. **Impresión Térmica de Etiquetas de Lote (QR / Code-128) y Escaneo en Caja:** Generación de etiquetas adheribles al recibir lotes en almacén para que el cajero escanee directamente el código del lote físico al entregar el producto (automatizando al 100% la medición de `KPI-05`).
7. **Arquitectura Multi-Sucursal y Facturación Electrónica (`CFDI 4.0`).**

---

## 8. Matriz de Trazabilidad Integral (`KPI ↔ BR ↔ RF ↔ RNF ↔ Tablas DDL`)

La siguiente matriz verifica formalmente que **cada Regla de Negocio (`BR-01` a `BR-15`) está implementada por al menos un Requerimiento Funcional (`RF`)**, **cada Requerimiento Funcional (`RF-01` a `RF-22`) responde al menos a una Regla de Negocio**, y todos los elementos mapean directamente a las **24 tablas** y **9 triggers** de [IADRP_DDL.sql](IADRP_DDL.sql):

| Regla de Negocio (`BR`) | KPI(s) Asociado(s) | Requerimiento(s) Funcional(es) (`RF`) | Requerimiento(s) No Funcional(es) (`RNF`) | Tablas e Índices / Triggers en `IADRP_DDL.sql` |
| :--- | :---: | :--- | :--- | :--- |
| **BR-01** (Gobierno Parametrizable por Contexto) | Todos (`KPI-01`..`KPI-06`) | `RF-01`, `RF-03`, `RF-04`, `RF-05`, `RF-11` | `RNF-04`, `RNF-07` | `modulo_sistema`, `configuracion_sistema`, `rol`, `usuario`, `usuario_rol`, `bitacora_auditoria` |
| **BR-02** (No-Reserva en Pre-venta y Validación sobre `stock_vendible`) | `KPI-02`, `KPI-06` | `RF-07`, `RF-09`, `RF-10`, `RF-12` | `RNF-01`, `RNF-05` | `venta`, `detalle_venta`, `canal_venta`, `producto`, `lote_producto`, `v_inventario_stock_vendible` |
| **BR-03** (Expiración Automática de Carritos por Canal) | `KPI-02` | `RF-11`, `RF-12` | `RNF-02`, `RNF-06` | `venta` (`idx_venta_carrito_expiracion`), `estado_venta`, `canal_venta`, `configuracion_sistema` |
| **BR-04** (Semáforo Algorítmico en 4 Estados y No-Perecederos) | `KPI-01`, `KPI-05` | `RF-05`, `RF-06`, `RF-07`, `RF-20`, `RF-21` | `RNF-02`, `RNF-06` | `producto`, `lote_producto` (`idx_lote_producto_fefo`, `trg_lote_producto_perecedero_bi/bu`), `estado_alerta`, `categoria`, `marca`, `configuracion_sistema` |
| **BR-05** (Bloqueo Total de Lotes Caducados en `RETIRO`) | `KPI-01`, `KPI-05` | `RF-07`, `RF-09`, `RF-13`, `RF-20` | `RNF-01`, `RNF-02`, `RNF-06`, `RNF-10` | `lote_producto`, `estado_alerta`, `v_inventario_stock_vendible`, `venta`, `detalle_venta` |
| **BR-06** (Gobierno de Descuentos por Urgencia y Precio Garantizado) | `KPI-01` | `RF-02`, `RF-08`, `RF-13`, `RF-22` | `RNF-01`, `RNF-08` | `lote_producto` (`porcentaje_descuento_urgencia`, `id_usuario_autoriza_descuento`), `detalle_venta`, `usuario`, `configuracion_sistema`, `bitacora_auditoria` |
| **BR-07** (Asignación FEFO/FIFO Asistida y Override Auditado) | `KPI-05`, `KPI-06` | `RF-02`, `RF-04`, `RF-09`, `RF-10`, `RF-13` | `RNF-01`, `RNF-05`, `RNF-07` | `lote_producto`, `detalle_venta`, `bitacora_auditoria` (`OVERRIDE_LOTE_FEFO`) |
| **BR-08** (Partición Multi-Lote *Split-Batch FEFO* y Desabasto) | `KPI-05`, `KPI-06` | `RF-10`, `RF-13`, `RF-22` | `RNF-01`, `RNF-05` | `detalle_venta` (`uq_detalle_venta_producto_lote`, `fk_detalle_venta_producto_lote`), `lote_producto`, `venta` |
| **BR-09** (Sincronización Transaccional `stock_total` y `stock_vendible`) | `KPI-01`, `KPI-05` | `RF-05`, `RF-06`, `RF-07`, `RF-09`, `RF-13`, `RF-14`, `RF-16`, `RF-19`, `RF-20`, `RF-21` | `RNF-01`, `RNF-04` | `producto` (`stock_total`, `stock_minimo`), `lote_producto` (`stock_actual`, `uq_lote_producto_id_compuesto`), `v_inventario_stock_vendible` |
| **BR-10** (Descuento Inmediato en Merma Diferida) | `KPI-01`, `KPI-04` | `RF-16`, `RF-19` | `RNF-01` | `merma` (`fk_merma_producto_lote`), `motivo_merma`, `estado_merma`, `lote_producto`, `producto` |
| **BR-11** (Evidencia Fotográfica, Acta para Faltantes y SLA Diario) | `KPI-04` | `RF-02`, `RF-16`, `RF-17`, `RF-18`, `RF-20`, `RF-21` | `RNF-02`, `RNF-03`, `RNF-05`, `RNF-06`, `RNF-09` | `merma` (`idx_merma_sla_estado`, `id_usuario_autoriza_merma`), `estado_merma`, `motivo_merma`, `evidencia_archivo`, `configuracion_sistema`, `bitacora_auditoria` |
| **BR-12** (Ventana Móvil de Devoluciones Post-Día `DIAS_MAX_DEVOLUCION`) | `KPI-03`, `KPI-04` | `RF-02`, `RF-19`, `RF-21` | `RNF-01`, `RNF-03`, `RNF-06`, `RNF-08` | `devolucion_venta` (`trg_devolucion_venta_before_insert`), `detalle_devolucion` (`fk_detalle_devolucion_linea_compuesta`), `venta`, `evidencia_archivo`, `configuracion_sistema` |
| **BR-13** (Inmutabilidad de Caja Histórica y Destino de Devolución) | `KPI-03` | `RF-15`, `RF-19`, `RF-22` | `RNF-01`, `RNF-07` | `caja_sesion` (`trg_caja_sesion_inmutable_update`, `trg_caja_sesion_no_delete`), `venta` (`trg_venta_validar_caja_bi/bu`), `estado_caja`, `devolucion_venta` (`id_caja_sesion_afectada`), `detalle_devolucion` (`id_merma_generada`), `merma` |
| **BR-14** (Arqueo Ciego con Tolerancia y Referencia Bancaria) | `KPI-03`, `KPI-06` | `RF-14`, `RF-15`, `RF-22` | `RNF-01`, `RNF-10` | `caja_sesion` (`cajero_abierto_uq`, `uq_caja_sesion_unica_abierta`), `estado_caja`, `venta` (`referencia_pago`), `metodo_pago` (`requiere_referencia_bancaria`), `configuracion_sistema` |
| **BR-15** (Bitácora Inmutable `Append-Only` y Rate-Limiting de PIN) | `KPI-03`, `KPI-04`, `KPI-05` | `RF-01`, `RF-02`, `RF-03`, `RF-04`, `RF-08`, `RF-13`, `RF-15`, `RF-17`, `RF-18`, `RF-19` | `RNF-07`, `RNF-08`, `RNF-09` | `bitacora_auditoria` (`idx_bitacora_fecha_modulo`, `trg_bitacora_auditoria_no_update`, `trg_bitacora_auditoria_no_delete`), `usuario` (`pin_supervisor_hash`), `configuracion_sistema` |
