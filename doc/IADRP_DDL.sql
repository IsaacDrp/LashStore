-- ============================================================================
-- UNIVERSIDAD NACIONAL AUTÓNOMA DE MÉXICO (UNAM) - DGTIC
-- DIPLOMADO: DESARROLLO DE SISTEMAS CON TECNOLOGÍA JAVA
-- PROYECTO FINAL: Lash Store - Sistema de Punto de Venta e Inventario (LSSPVI)
-- ALUMNO / PRODUCT OWNER: Isaac Abraham De Ramón Pérez
-- DOCENTE / REVISIÓN ACADÉMICA: Mario Hernández
-- ARCHIVO: IADRP_DDL.sql (Script completo de instalación limpia — MVP Release 1.0)
-- ALINEADO A: definicion_proyecto.md · SRS_Product_Blueprint_LSSPVI.md · ADR-001 a ADR-007
-- ============================================================================

SET NAMES utf8mb4;
-- Estandarización de zona horaria oficial.
-- Nota de despliegue en los 3 niveles:
--   1. Servidor MariaDB (my.cnf / docker-compose): --default-time-zone=America/Mexico_City
--      con las tablas IANA (mysql.time_zone_name) pobladas mediante:
--      mariadb-tzinfo-to-sql /usr/share/zoneinfo | mariadb -u root mysql
--   2. URL JDBC de MariaDB Connector/J 3.x (org.mariadb.jdbc.Driver):
--      jdbc:mariadb://localhost:3306/lash_store?timezone=America/Mexico_City
--      (Nota: el parámetro 'timezone' es el nativo de MariaDB Connector/J 3.x; 'serverTimezone' pertenece a MySQL Connector/J).
--   3. Arranque de la JVM: -Duser.timezone=America/Mexico_City
-- En la sesión del script se aplica 'America/Mexico_City' con manejador para ERROR 1298
-- (en caso de ejecutarse en una instancia local donde aún no se hayan cargado las tablas IANA):
DELIMITER $$
BEGIN NOT ATOMIC
    DECLARE CONTINUE HANDLER FOR 1298
    BEGIN
        SET SESSION time_zone = '-06:00';
        SELECT 'AVISO: Las tablas de zonas horarias IANA (mysql.time_zone_name) no están cargadas en el servidor; usando respaldo de sesión -06:00.' AS aviso_zona_horaria;
    END;
    SET SESSION time_zone = 'America/Mexico_City';
END$$
DELIMITER ;

DROP DATABASE IF EXISTS lash_store;
CREATE DATABASE IF NOT EXISTS lash_store
    CHARACTER SET utf8mb4
    COLLATE utf8mb4_unicode_ci;

USE lash_store;

-- ============================================================================
-- 1. SEGURIDAD, CONTROL DE ACCESO Y GOBIERNO POR MÓDULO (Tablas 1 a 4 de 24)
-- ============================================================================

-- 1.1 ROL (Tabla 1/24)
CREATE TABLE rol (
    id_rol INT AUTO_INCREMENT,
    nombre VARCHAR(50) NOT NULL,
    codigo VARCHAR(20) NOT NULL,
    descripcion VARCHAR(250) DEFAULT '',
    activo BOOLEAN NOT NULL DEFAULT TRUE,
    PRIMARY KEY (id_rol),
    CONSTRAINT uq_rol_nombre UNIQUE (nombre),
    CONSTRAINT uq_rol_codigo UNIQUE (codigo)
) ENGINE=InnoDB;

-- 1.2 USUARIO (Tabla 2/24)
-- pin_supervisor_hash cifrado con BCrypt (costo >= 12).
-- Por separación de funciones:
--   * ADMIN: autoriza con PIN en Caja (cancelaciones), Devoluciones, Mermas AJUSTE_FALTANTE / INCUMPLIDA y Descuentos URGENCIA.
--   * ALMACEN: su PIN solo puede autorizar descuentos o overrides hacia lotes en URGENCIA en Inventario (prohibido en Caja/Devoluciones).
CREATE TABLE usuario (
    id_usuario INT AUTO_INCREMENT,
    username VARCHAR(50) NOT NULL,
    password_hash VARCHAR(255) NOT NULL,
    pin_supervisor_hash VARCHAR(255) NULL,
    nombre_completo VARCHAR(100) NOT NULL,
    email VARCHAR(100) NOT NULL,
    telefono VARCHAR(20) DEFAULT '',
    activo BOOLEAN NOT NULL DEFAULT TRUE,
    fecha_registro DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id_usuario),
    CONSTRAINT uq_usuario_username UNIQUE (username),
    CONSTRAINT uq_usuario_email UNIQUE (email)
) ENGINE=InnoDB;

-- 1.3 USUARIO_ROL (Tabla 3/24 — Asociación N:M multi-perfil)
CREATE TABLE usuario_rol (
    id_usuario INT NOT NULL,
    id_rol INT NOT NULL,
    PRIMARY KEY (id_usuario, id_rol),
    CONSTRAINT fk_usuario_rol_usuario
        FOREIGN KEY (id_usuario)
        REFERENCES usuario (id_usuario)
        ON DELETE CASCADE
        ON UPDATE CASCADE,
    CONSTRAINT fk_usuario_rol_rol
        FOREIGN KEY (id_rol)
        REFERENCES rol (id_rol)
        ON DELETE RESTRICT
        ON UPDATE CASCADE
) ENGINE=InnoDB;

-- 1.4 MODULO_SISTEMA (Tabla 4/24 — Catálogo de vistas administrables BR-01)
CREATE TABLE modulo_sistema (
    id_modulo_sistema INT AUTO_INCREMENT,
    codigo VARCHAR(30) NOT NULL,
    nombre VARCHAR(60) NOT NULL,
    ruta_vista VARCHAR(100) NOT NULL,
    descripcion VARCHAR(250) DEFAULT '',
    activo BOOLEAN NOT NULL DEFAULT TRUE,
    PRIMARY KEY (id_modulo_sistema),
    CONSTRAINT uq_modulo_sistema_codigo UNIQUE (codigo),
    CONSTRAINT uq_modulo_sistema_nombre UNIQUE (nombre)
) ENGINE=InnoDB;

-- ============================================================================
-- 2. CATÁLOGOS NORMALIZADOS DE DOMINIO EN 3FN (Tablas 5 a 13 de 24)
-- ============================================================================

-- 2.1 CATEGORIA (Tabla 5/24)
CREATE TABLE categoria (
    id_categoria INT AUTO_INCREMENT,
    nombre VARCHAR(50) NOT NULL,
    descripcion VARCHAR(250) DEFAULT '',
    activo BOOLEAN NOT NULL DEFAULT TRUE,
    PRIMARY KEY (id_categoria),
    CONSTRAINT uq_categoria_nombre UNIQUE (nombre)
) ENGINE=InnoDB;

-- 2.2 MARCA (Tabla 6/24 — Incluye contacto de proveedor/fabricante según ADR-004)
CREATE TABLE marca (
    id_marca INT AUTO_INCREMENT,
    nombre VARCHAR(50) NOT NULL,
    contacto VARCHAR(100) DEFAULT '',
    telefono VARCHAR(20) DEFAULT '',
    activo BOOLEAN NOT NULL DEFAULT TRUE,
    PRIMARY KEY (id_marca),
    CONSTRAINT uq_marca_nombre UNIQUE (nombre)
) ENGINE=InnoDB;

-- 2.3 ESTADO_ALERTA (Tabla 7/24 — Semáforo algorítmico en 4 estados: NORMAL, PREVENTIVA, URGENCIA, RETIRO —)
CREATE TABLE estado_alerta (
    id_estado_alerta INT AUTO_INCREMENT,
    codigo VARCHAR(20) NOT NULL,
    nombre VARCHAR(50) NOT NULL,
    descripcion VARCHAR(250) DEFAULT '',
    activo BOOLEAN NOT NULL DEFAULT TRUE,
    PRIMARY KEY (id_estado_alerta),
    CONSTRAINT uq_estado_alerta_codigo UNIQUE (codigo),
    CONSTRAINT uq_estado_alerta_nombre UNIQUE (nombre)
) ENGINE=InnoDB;

-- 2.4 ESTADO_CAJA (Tabla 8/24 — ABIERTA, CERRADA)
CREATE TABLE estado_caja (
    id_estado_caja INT AUTO_INCREMENT,
    codigo VARCHAR(20) NOT NULL,
    nombre VARCHAR(50) NOT NULL,
    descripcion VARCHAR(250) DEFAULT '',
    activo BOOLEAN NOT NULL DEFAULT TRUE,
    PRIMARY KEY (id_estado_caja),
    CONSTRAINT uq_estado_caja_codigo UNIQUE (codigo),
    CONSTRAINT uq_estado_caja_nombre UNIQUE (nombre)
) ENGINE=InnoDB;

-- 2.5 ESTADO_VENTA (Tabla 9/24 — PENDIENTE, PAGADO, CANCELADO)
CREATE TABLE estado_venta (
    id_estado_venta INT AUTO_INCREMENT,
    codigo VARCHAR(20) NOT NULL,
    nombre VARCHAR(50) NOT NULL,
    descripcion VARCHAR(250) DEFAULT '',
    activo BOOLEAN NOT NULL DEFAULT TRUE,
    PRIMARY KEY (id_estado_venta),
    CONSTRAINT uq_estado_venta_codigo UNIQUE (codigo),
    CONSTRAINT uq_estado_venta_nombre UNIQUE (nombre)
) ENGINE=InnoDB;

-- 2.6 CANAL_VENTA (Tabla 10/24 — MOSTRADOR, WHATSAPP, MESSENGER, FACEBOOK —)
CREATE TABLE canal_venta (
    id_canal_venta INT AUTO_INCREMENT,
    codigo VARCHAR(20) NOT NULL,
    nombre VARCHAR(50) NOT NULL,
    requiere_logistica_entrega BOOLEAN NOT NULL DEFAULT FALSE,
    descripcion VARCHAR(250) DEFAULT '',
    activo BOOLEAN NOT NULL DEFAULT TRUE,
    PRIMARY KEY (id_canal_venta),
    CONSTRAINT uq_canal_venta_codigo UNIQUE (codigo),
    CONSTRAINT uq_canal_venta_nombre UNIQUE (nombre)
) ENGINE=InnoDB;

-- 2.7 METODO_PAGO (Tabla 11/24 — EFECTIVO, TRANSFERENCIA, TARJETA_DEBITO, TARJETA_CREDITO — ADR-003)
CREATE TABLE metodo_pago (
    id_metodo_pago INT AUTO_INCREMENT,
    codigo VARCHAR(20) NOT NULL,
    nombre VARCHAR(50) NOT NULL,
    requiere_referencia_bancaria BOOLEAN NOT NULL DEFAULT FALSE,
    descripcion VARCHAR(250) DEFAULT '',
    activo BOOLEAN NOT NULL DEFAULT TRUE,
    PRIMARY KEY (id_metodo_pago),
    CONSTRAINT uq_metodo_pago_codigo UNIQUE (codigo),
    CONSTRAINT uq_metodo_pago_nombre UNIQUE (nombre)
) ENGINE=InnoDB;

-- 2.8 MOTIVO_MERMA (Tabla 12/24 — CADUCIDAD, DANO_FISICO, DEFECTO_FABRICA, AJUSTE_FALTANTE)
CREATE TABLE motivo_merma (
    id_motivo_merma INT AUTO_INCREMENT,
    codigo VARCHAR(30) NOT NULL,
    nombre VARCHAR(60) NOT NULL,
    descripcion VARCHAR(250) DEFAULT '',
    activo BOOLEAN NOT NULL DEFAULT TRUE,
    PRIMARY KEY (id_motivo_merma),
    CONSTRAINT uq_motivo_merma_codigo UNIQUE (codigo),
    CONSTRAINT uq_motivo_merma_nombre UNIQUE (nombre)
) ENGINE=InnoDB;

-- 2.9 ESTADO_MERMA (Tabla 13/24 — PENDIENTE_EVIDENCIA, COMPLETADA, INCUMPLIDA)
CREATE TABLE estado_merma (
    id_estado_merma INT AUTO_INCREMENT,
    codigo VARCHAR(30) NOT NULL,
    nombre VARCHAR(60) NOT NULL,
    descripcion VARCHAR(250) DEFAULT '',
    activo BOOLEAN NOT NULL DEFAULT TRUE,
    PRIMARY KEY (id_estado_merma),
    CONSTRAINT uq_estado_merma_codigo UNIQUE (codigo),
    CONSTRAINT uq_estado_merma_nombre UNIQUE (nombre)
) ENGINE=InnoDB;

-- ============================================================================
-- 3. PRODUCTOS, LOTES FEFO/FIFO Y MERMAS DIFERIBLES (Tablas 14 a 16 de 24)
-- ============================================================================

-- 3.1 PRODUCTO (Tabla 14/24)
-- * stock_total: Desnormalización controlada que representa la Existencia Física Total
--   en almacén (suma de stock_actual de lotes activos, incluyendo RETIRO pendientes de baja).
--   El Stock Vendible (excluyendo RETIRO) se expone en v_inventario_stock_vendible.
-- * Precedencia de umbrales: dias_alerta_preventiva y dias_advertencia_urgencia
--   del producto tienen prioridad sobre los parámetros globales de configuracion_sistema.
CREATE TABLE producto (
    id_producto INT AUTO_INCREMENT,
    codigo_barras VARCHAR(50) NOT NULL,
    nombre VARCHAR(100) NOT NULL,
    descripcion VARCHAR(250) DEFAULT '',
    precio_compra_ultimo DECIMAL(10,2) NOT NULL,
    precio_venta_sugerido DECIMAL(10,2) NOT NULL,
    stock_total INT NOT NULL DEFAULT 0,
    stock_minimo INT NOT NULL DEFAULT 5,
    es_perecedero BOOLEAN NOT NULL DEFAULT TRUE,
    dias_alerta_preventiva INT NOT NULL DEFAULT 60,
    dias_advertencia_urgencia INT NOT NULL DEFAULT 30,
    imagen_object_key VARCHAR(255) NULL,
    activo BOOLEAN NOT NULL DEFAULT TRUE,
    id_categoria INT NOT NULL,
    id_marca INT NOT NULL,
    PRIMARY KEY (id_producto),
    CONSTRAINT fk_producto_categoria
        FOREIGN KEY (id_categoria)
        REFERENCES categoria (id_categoria)
        ON DELETE RESTRICT
        ON UPDATE CASCADE,
    CONSTRAINT fk_producto_marca
        FOREIGN KEY (id_marca)
        REFERENCES marca (id_marca)
        ON DELETE RESTRICT
        ON UPDATE CASCADE,
    CONSTRAINT uq_producto_codigo_barras
        UNIQUE (codigo_barras),
    CONSTRAINT chk_producto_precio_compra
        CHECK (precio_compra_ultimo >= 0),
    CONSTRAINT chk_producto_precio_venta
        CHECK (precio_venta_sugerido >= 0),
    CONSTRAINT chk_producto_stock_total
        CHECK (stock_total >= 0),
    CONSTRAINT chk_producto_stock_minimo
        CHECK (stock_minimo >= 0),
    CONSTRAINT chk_producto_umbrales_alerta
        CHECK (dias_alerta_preventiva >= dias_advertencia_urgencia AND dias_advertencia_urgencia >= 0)
) ENGINE=InnoDB;

-- 3.2 LOTE_PRODUCTO (Tabla 15/24)
-- * Incluye uq_lote_producto_id_compuesto UNIQUE (id_producto, id_lote_producto) para
--   garantizar integridad referencial cruzada en detalle_venta, merma y detalle_devolucion.
-- * id_estado_alerta es desnormalización controlada mantenida por Scheduler + Lazy Evaluation.
CREATE TABLE lote_producto (
    id_lote_producto INT AUTO_INCREMENT,
    codigo_lote VARCHAR(50) NOT NULL,
    fecha_ingreso DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    fecha_vencimiento DATE NULL,
    stock_inicial INT NOT NULL,
    stock_actual INT NOT NULL,
    costo_compra_unitario DECIMAL(10,2) NOT NULL,
    porcentaje_descuento_urgencia DECIMAL(5,2) NOT NULL DEFAULT 0.00,
    id_usuario_autoriza_descuento INT NULL,
    id_estado_alerta INT NOT NULL DEFAULT 1,
    activo BOOLEAN NOT NULL DEFAULT TRUE,
    id_producto INT NOT NULL,
    PRIMARY KEY (id_lote_producto),
    CONSTRAINT fk_lote_producto_producto
        FOREIGN KEY (id_producto)
        REFERENCES producto (id_producto)
        ON DELETE RESTRICT
        ON UPDATE CASCADE,
    CONSTRAINT fk_lote_producto_estado_alerta
        FOREIGN KEY (id_estado_alerta)
        REFERENCES estado_alerta (id_estado_alerta)
        ON DELETE RESTRICT
        ON UPDATE CASCADE,
    CONSTRAINT fk_lote_producto_usuario_descuento
        FOREIGN KEY (id_usuario_autoriza_descuento)
        REFERENCES usuario (id_usuario)
        ON DELETE RESTRICT
        ON UPDATE CASCADE,
    CONSTRAINT uq_lote_producto_codigo
        UNIQUE (id_producto, codigo_lote),
    -- Clave candidata compuesta para FKs de tablas hijas
    CONSTRAINT uq_lote_producto_id_compuesto
        UNIQUE (id_producto, id_lote_producto),
    CONSTRAINT chk_lote_stock_inicial
        CHECK (stock_inicial > 0),
    CONSTRAINT chk_lote_stock_actual
        CHECK (stock_actual >= 0 AND stock_actual <= stock_inicial),
    CONSTRAINT chk_lote_costo_compra
        CHECK (costo_compra_unitario >= 0),
    CONSTRAINT chk_lote_descuento_urgencia
        CHECK (porcentaje_descuento_urgencia >= 0.00 AND porcentaje_descuento_urgencia <= 100.00)
) ENGINE=InnoDB;

CREATE INDEX idx_lote_producto_fefo
    ON lote_producto (id_producto, activo, id_estado_alerta, fecha_vencimiento, fecha_ingreso);

-- 3.3 MERMA (Tabla 16/24)
-- * Agrega id_usuario_autoriza_merma (FK -> usuario) para la doble firma obligatoria en
--   AJUSTE_FALTANTE y en la regularización extemporánea de mermas INCUMPLIDA.
-- * Usa FK compuesta fk_merma_producto_lote hacia lote_producto(id_producto, id_lote_producto).
CREATE TABLE merma (
    id_merma INT AUTO_INCREMENT,
    cantidad INT NOT NULL,
    costo_unitario_historico DECIMAL(10,2) NOT NULL,
    monto_total_perdida DECIMAL(10,2) NOT NULL,
    observaciones VARCHAR(500) DEFAULT '',
    fecha_registro DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    fecha_limite_evidencia DATETIME NOT NULL,
    fecha_completado DATETIME NULL,
    alerta_admin_enviada BOOLEAN NOT NULL DEFAULT FALSE,
    id_motivo_merma INT NOT NULL DEFAULT 1,
    id_estado_merma INT NOT NULL DEFAULT 1,
    id_producto INT NOT NULL,
    id_lote_producto INT NOT NULL,
    id_usuario INT NOT NULL,
    -- Usuario ADMIN que valida AJUSTE_FALTANTE o cierre de INCUMPLIDA
    id_usuario_autoriza_merma INT NULL,
    PRIMARY KEY (id_merma),
    CONSTRAINT fk_merma_motivo
        FOREIGN KEY (id_motivo_merma)
        REFERENCES motivo_merma (id_motivo_merma)
        ON DELETE RESTRICT
        ON UPDATE CASCADE,
    CONSTRAINT fk_merma_estado
        FOREIGN KEY (id_estado_merma)
        REFERENCES estado_merma (id_estado_merma)
        ON DELETE RESTRICT
        ON UPDATE CASCADE,
    CONSTRAINT fk_merma_producto
        FOREIGN KEY (id_producto)
        REFERENCES producto (id_producto)
        ON DELETE RESTRICT
        ON UPDATE CASCADE,
    -- FK compuesta que impide asociar un lote de otro producto
    CONSTRAINT fk_merma_producto_lote
        FOREIGN KEY (id_producto, id_lote_producto)
        REFERENCES lote_producto (id_producto, id_lote_producto)
        ON DELETE RESTRICT
        ON UPDATE CASCADE,
    CONSTRAINT fk_merma_usuario
        FOREIGN KEY (id_usuario)
        REFERENCES usuario (id_usuario)
        ON DELETE RESTRICT
        ON UPDATE CASCADE,
    CONSTRAINT fk_merma_usuario_autoriza
        FOREIGN KEY (id_usuario_autoriza_merma)
        REFERENCES usuario (id_usuario)
        ON DELETE RESTRICT
        ON UPDATE CASCADE,
    CONSTRAINT chk_merma_cantidad
        CHECK (cantidad > 0),
    CONSTRAINT chk_merma_costo_unitario
        CHECK (costo_unitario_historico >= 0),
    CONSTRAINT chk_merma_monto_total
        CHECK (monto_total_perdida >= 0)
) ENGINE=InnoDB;

CREATE INDEX idx_merma_sla_estado
    ON merma (id_estado_merma, fecha_limite_evidencia);

-- ============================================================================
-- 4. CAJA, VENTAS OMNICANAL Y DEVOLUCIONES EN VENTANA MÓVIL (Tablas 17 a 21 de 24)
-- ============================================================================

-- 4.1 CAJA_SESION (Tabla 17/24)
-- * Garantiza a prueba de concurrencia que un cajero solo pueda tener 1 sesión ABIERTA
--   mediante la columna virtual generada cajero_abierto_uq = IF(id_estado_caja = 1, id_cajero, NULL)
--   y su índice UNIQUE uq_caja_sesion_unica_abierta.
-- * En total_ganancia_neta se resta el monto_reembolsado completo de las devoluciones procesadas en la sesión.
-- * Protegida tras el cierre por trg_caja_sesion_inmutable_update (con operador null-safe <=>)
--   y trg_caja_sesion_no_delete (BR-13, RNF-07).
CREATE TABLE caja_sesion (
    id_caja_sesion INT AUTO_INCREMENT,
    fecha_apertura DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    fecha_cierre DATETIME NULL,
    monto_inicial_efectivo DECIMAL(10,2) NOT NULL DEFAULT 0.00,
    monto_final_efectivo_esperado DECIMAL(10,2) NOT NULL DEFAULT 0.00,
    monto_final_efectivo_real DECIMAL(10,2) NOT NULL DEFAULT 0.00,
    diferencia_efectivo DECIMAL(10,2) NOT NULL DEFAULT 0.00,
    total_ventas_efectivo DECIMAL(10,2) NOT NULL DEFAULT 0.00,
    total_ventas_transferencia DECIMAL(10,2) NOT NULL DEFAULT 0.00,
    total_ventas_tarjeta DECIMAL(10,2) NOT NULL DEFAULT 0.00,
    total_reembolsos_devolucion DECIMAL(10,2) NOT NULL DEFAULT 0.00,
    total_ingresos_brutos DECIMAL(10,2) NOT NULL DEFAULT 0.00,
    total_ganancia_neta DECIMAL(10,2) NOT NULL DEFAULT 0.00,
    id_estado_caja INT NOT NULL DEFAULT 1,
    notas VARCHAR(250) DEFAULT '',
    id_cajero INT NOT NULL,
    id_admin_auditor INT NULL,
    -- Vale id_cajero si está ABIERTA (1) y NULL si está CERRADA (2)
    cajero_abierto_uq INT GENERATED ALWAYS AS (IF(id_estado_caja = 1, id_cajero, NULL)) VIRTUAL,
    PRIMARY KEY (id_caja_sesion),
    CONSTRAINT fk_caja_sesion_cajero
        FOREIGN KEY (id_cajero)
        REFERENCES usuario (id_usuario)
        ON DELETE RESTRICT
        ON UPDATE CASCADE,
    CONSTRAINT fk_caja_sesion_admin_auditor
        FOREIGN KEY (id_admin_auditor)
        REFERENCES usuario (id_usuario)
        ON DELETE RESTRICT
        ON UPDATE CASCADE,
    CONSTRAINT fk_caja_sesion_estado
        FOREIGN KEY (id_estado_caja)
        REFERENCES estado_caja (id_estado_caja)
        ON DELETE RESTRICT
        ON UPDATE CASCADE,
    -- Bloqueo de unicidad a nivel de índice InnoDB para sesión abierta única
    CONSTRAINT uq_caja_sesion_unica_abierta
        UNIQUE (cajero_abierto_uq),
    CONSTRAINT chk_caja_monto_inicial
        CHECK (monto_inicial_efectivo >= 0),
    CONSTRAINT chk_caja_reembolsos
        CHECK (total_reembolsos_devolucion >= 0)
) ENGINE=InnoDB;

CREATE INDEX idx_caja_sesion_cajero_estado
    ON caja_sesion (id_cajero, id_estado_caja);

-- 4.2 VENTA (Tabla 18/24)
-- * En venta directa en mostrador sin carrito previo, id_asesor = id_cajero.
-- * id_usuario_autoriza_cancelacion debe corresponder exclusivamente a un ADMIN.
CREATE TABLE venta (
    id_venta INT AUTO_INCREMENT,
    folio VARCHAR(30) NOT NULL,
    id_canal_venta INT NOT NULL DEFAULT 1,
    id_estado_venta INT NOT NULL DEFAULT 1,
    id_metodo_pago INT NULL,
    cliente_referencia VARCHAR(100) DEFAULT '',
    referencia_pago VARCHAR(100) NULL,
    subtotal DECIMAL(10,2) NOT NULL DEFAULT 0.00,
    impuesto DECIMAL(10,2) NOT NULL DEFAULT 0.00,
    descuento DECIMAL(10,2) NOT NULL DEFAULT 0.00,
    total DECIMAL(10,2) NOT NULL DEFAULT 0.00,
    monto_recibido DECIMAL(10,2) NULL,
    cambio_devuelto DECIMAL(10,2) NULL,
    fecha_creacion DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    fecha_expiracion_carrito DATETIME NULL,
    fecha_pago DATETIME NULL,
    fecha_cancelacion DATETIME NULL,
    motivo_cancelacion VARCHAR(250) DEFAULT '',
    id_asesor INT NOT NULL,
    id_cajero INT NULL,
    id_usuario_autoriza_cancelacion INT NULL,
    id_caja_sesion INT NULL,
    PRIMARY KEY (id_venta),
    CONSTRAINT fk_venta_canal
        FOREIGN KEY (id_canal_venta)
        REFERENCES canal_venta (id_canal_venta)
        ON DELETE RESTRICT
        ON UPDATE CASCADE,
    CONSTRAINT fk_venta_estado
        FOREIGN KEY (id_estado_venta)
        REFERENCES estado_venta (id_estado_venta)
        ON DELETE RESTRICT
        ON UPDATE CASCADE,
    CONSTRAINT fk_venta_metodo_pago
        FOREIGN KEY (id_metodo_pago)
        REFERENCES metodo_pago (id_metodo_pago)
        ON DELETE RESTRICT
        ON UPDATE CASCADE,
    CONSTRAINT fk_venta_asesor
        FOREIGN KEY (id_asesor)
        REFERENCES usuario (id_usuario)
        ON DELETE RESTRICT
        ON UPDATE CASCADE,
    CONSTRAINT fk_venta_cajero
        FOREIGN KEY (id_cajero)
        REFERENCES usuario (id_usuario)
        ON DELETE RESTRICT
        ON UPDATE CASCADE,
    CONSTRAINT fk_venta_usuario_cancela
        FOREIGN KEY (id_usuario_autoriza_cancelacion)
        REFERENCES usuario (id_usuario)
        ON DELETE RESTRICT
        ON UPDATE CASCADE,
    CONSTRAINT fk_venta_caja_sesion
        FOREIGN KEY (id_caja_sesion)
        REFERENCES caja_sesion (id_caja_sesion)
        ON DELETE RESTRICT
        ON UPDATE CASCADE,
    CONSTRAINT uq_venta_folio
        UNIQUE (folio),
    CONSTRAINT chk_venta_subtotal
        CHECK (subtotal >= 0),
    CONSTRAINT chk_venta_descuento
        CHECK (descuento >= 0),
    CONSTRAINT chk_venta_total
        CHECK (total >= 0)
) ENGINE=InnoDB;

CREATE INDEX idx_venta_carrito_expiracion
    ON venta (id_estado_venta, fecha_expiracion_carrito);

-- 4.3 DETALLE_VENTA (Tabla 19/24)
-- * precio_venta_unitario es siempre el precio unitario BRUTO de lista (antes de descuento);
--   subtotal_linea = cantidad * (precio_venta_unitario - descuento_unitario).
-- * Incorpora FK compuesta fk_detalle_venta_producto_lote y clave candidata compuesta
--   uq_detalle_venta_id_compuesto para integridad con detalle_devolucion.
CREATE TABLE detalle_venta (
    id_detalle_venta INT AUTO_INCREMENT,
    cantidad INT NOT NULL,
    precio_venta_unitario DECIMAL(10,2) NOT NULL,
    descuento_unitario DECIMAL(10,2) NOT NULL DEFAULT 0.00,
    costo_compra_unitario DECIMAL(10,2) NOT NULL DEFAULT 0.00,
    subtotal_linea DECIMAL(10,2) NOT NULL,
    id_venta INT NOT NULL,
    id_producto INT NOT NULL,
    id_lote_producto INT NOT NULL,
    PRIMARY KEY (id_detalle_venta),
    CONSTRAINT fk_detalle_venta_venta
        FOREIGN KEY (id_venta)
        REFERENCES venta (id_venta)
        ON DELETE CASCADE
        ON UPDATE CASCADE,
    CONSTRAINT fk_detalle_venta_producto
        FOREIGN KEY (id_producto)
        REFERENCES producto (id_producto)
        ON DELETE RESTRICT
        ON UPDATE CASCADE,
    -- FK compuesta hacia lote_producto
    CONSTRAINT fk_detalle_venta_producto_lote
        FOREIGN KEY (id_producto, id_lote_producto)
        REFERENCES lote_producto (id_producto, id_lote_producto)
        ON DELETE RESTRICT
        ON UPDATE CASCADE,
    CONSTRAINT uq_detalle_venta_producto_lote
        UNIQUE (id_venta, id_producto, id_lote_producto),
    -- Clave candidata compuesta para FK desde detalle_devolucion
    CONSTRAINT uq_detalle_venta_id_compuesto
        UNIQUE (id_detalle_venta, id_producto, id_lote_producto),
    CONSTRAINT chk_detalle_venta_cantidad
        CHECK (cantidad > 0),
    CONSTRAINT chk_detalle_venta_precio_venta
        CHECK (precio_venta_unitario >= 0),
    CONSTRAINT chk_detalle_venta_descuento
        CHECK (descuento_unitario >= 0 AND descuento_unitario <= precio_venta_unitario),
    CONSTRAINT chk_detalle_venta_subtotal
        CHECK (subtotal_linea >= 0)
) ENGINE=InnoDB;

-- 4.4 DEVOLUCION_VENTA (Tabla 20/24)
-- * Se elimina chk_devolucion_mismo_mes_curso
--   porque la política ahora usa la ventana móvil DIAS_MAX_DEVOLUCION (def. 15 días)
--   y porque un CHECK no puede leer venta.fecha_pago.
-- * La validación real contra venta.fecha_pago vive en el servicio Java y en el
--   trigger BEFORE INSERT trg_devolucion_venta_before_insert.
-- * anio_mes_operacion se conserva como atributo contable de indexación para reportes mensuales.
CREATE TABLE devolucion_venta (
    id_devolucion_venta INT AUTO_INCREMENT,
    folio_devolucion VARCHAR(30) NOT NULL,
    fecha_devolucion DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    anio_mes_operacion INT NOT NULL,
    -- Días naturales transcurridos desde venta.fecha_pago (calculado en trigger/servicio)
    dias_transcurridos_compra INT NOT NULL DEFAULT 0,
    monto_reembolsado DECIMAL(10,2) NOT NULL DEFAULT 0.00,
    referencia_reembolso VARCHAR(100) DEFAULT '',
    motivo VARCHAR(250) NOT NULL,
    observaciones VARCHAR(500) DEFAULT '',
    id_venta INT NOT NULL,
    id_caja_sesion_afectada INT NOT NULL,
    id_metodo_reembolso INT NOT NULL,
    id_usuario_procesa INT NOT NULL,
    id_usuario_autoriza INT NOT NULL,
    PRIMARY KEY (id_devolucion_venta),
    CONSTRAINT fk_devolucion_venta_original
        FOREIGN KEY (id_venta)
        REFERENCES venta (id_venta)
        ON DELETE RESTRICT
        ON UPDATE CASCADE,
    CONSTRAINT fk_devolucion_caja_afectada
        FOREIGN KEY (id_caja_sesion_afectada)
        REFERENCES caja_sesion (id_caja_sesion)
        ON DELETE RESTRICT
        ON UPDATE CASCADE,
    CONSTRAINT fk_devolucion_metodo_reembolso
        FOREIGN KEY (id_metodo_reembolso)
        REFERENCES metodo_pago (id_metodo_pago)
        ON DELETE RESTRICT
        ON UPDATE CASCADE,
    CONSTRAINT fk_devolucion_usuario_procesa
        FOREIGN KEY (id_usuario_procesa)
        REFERENCES usuario (id_usuario)
        ON DELETE RESTRICT
        ON UPDATE CASCADE,
    CONSTRAINT fk_devolucion_usuario_autoriza
        FOREIGN KEY (id_usuario_autoriza)
        REFERENCES usuario (id_usuario)
        ON DELETE RESTRICT
        ON UPDATE CASCADE,
    CONSTRAINT uq_devolucion_folio
        UNIQUE (folio_devolucion),
    CONSTRAINT chk_devolucion_monto
        CHECK (monto_reembolsado >= 0),
    CONSTRAINT chk_devolucion_dias_transcurridos
        CHECK (dias_transcurridos_compra >= 0)
) ENGINE=InnoDB;

-- 4.5 DETALLE_DEVOLUCION (Tabla 21/24)
-- * En devoluciones post-día es_defecto_fabrica es siempre TRUE (ADR-001) y genera merma obligatoria.
-- * Usa FK compuesta fk_detalle_devolucion_linea_compuesta hacia detalle_venta(id_detalle_venta, id_producto, id_lote_producto).
CREATE TABLE detalle_devolucion (
    id_detalle_devolucion INT AUTO_INCREMENT,
    cantidad_devuelta INT NOT NULL,
    monto_linea_reembolsado DECIMAL(10,2) NOT NULL,
    es_defecto_fabrica BOOLEAN NOT NULL DEFAULT TRUE,
    id_devolucion_venta INT NOT NULL,
    id_detalle_venta INT NOT NULL,
    id_producto INT NOT NULL,
    id_lote_producto INT NOT NULL,
    id_merma_generada INT NULL,
    PRIMARY KEY (id_detalle_devolucion),
    CONSTRAINT fk_detalle_devolucion_encabezado
        FOREIGN KEY (id_devolucion_venta)
        REFERENCES devolucion_venta (id_devolucion_venta)
        ON DELETE CASCADE
        ON UPDATE CASCADE,
    -- FK compuesta hacia detalle_venta
    CONSTRAINT fk_detalle_devolucion_linea_compuesta
        FOREIGN KEY (id_detalle_venta, id_producto, id_lote_producto)
        REFERENCES detalle_venta (id_detalle_venta, id_producto, id_lote_producto)
        ON DELETE RESTRICT
        ON UPDATE CASCADE,
    CONSTRAINT fk_detalle_devolucion_producto
        FOREIGN KEY (id_producto)
        REFERENCES producto (id_producto)
        ON DELETE RESTRICT
        ON UPDATE CASCADE,
    CONSTRAINT fk_detalle_devolucion_producto_lote
        FOREIGN KEY (id_producto, id_lote_producto)
        REFERENCES lote_producto (id_producto, id_lote_producto)
        ON DELETE RESTRICT
        ON UPDATE CASCADE,
    CONSTRAINT fk_detalle_devolucion_merma
        FOREIGN KEY (id_merma_generada)
        REFERENCES merma (id_merma)
        ON DELETE RESTRICT
        ON UPDATE CASCADE,
    CONSTRAINT uq_detalle_devolucion_linea
        UNIQUE (id_devolucion_venta, id_detalle_venta),
    CONSTRAINT chk_detalle_devolucion_cantidad
        CHECK (cantidad_devuelta > 0),
    CONSTRAINT chk_detalle_devolucion_monto
        CHECK (monto_linea_reembolsado >= 0)
) ENGINE=InnoDB;

-- ============================================================================
-- 5. EVIDENCIA MULTIMEDIA, CONFIGURACIÓN Y AUDITORÍA (Tablas 22 a 24 de 24)
-- ============================================================================

-- 5.1 EVIDENCIA_ARCHIVO (Tabla 22/24)
-- Respalda fotografías de mermas/devoluciones y Actas de Conteo Físico en AJUSTE_FALTANTE
CREATE TABLE evidencia_archivo (
    id_evidencia_archivo INT AUTO_INCREMENT,
    object_key VARCHAR(255) NOT NULL,
    url_imgproxy VARCHAR(500) NOT NULL,
    nombre_original VARCHAR(150) NOT NULL,
    mime_type VARCHAR(50) NOT NULL DEFAULT 'image/webp',
    tamano_bytes BIGINT NOT NULL,
    hash_sha256 CHAR(64) NOT NULL,
    descripcion VARCHAR(250) DEFAULT '',
    fecha_carga DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    id_merma INT NULL,
    id_devolucion_venta INT NULL,
    id_usuario_carga INT NOT NULL,
    PRIMARY KEY (id_evidencia_archivo),
    -- ON UPDATE RESTRICT en fk_evidencia_merma y fk_evidencia_devolucion:
    -- MariaDB rechaza con ERROR 1901 la restricción CHECK (chk_evidencia_origen_exclusivo) sobre columnas
    -- involucradas en claves foráneas con acción referencial en cascada (ON UPDATE CASCADE).
    CONSTRAINT fk_evidencia_merma
        FOREIGN KEY (id_merma)
        REFERENCES merma (id_merma)
        ON DELETE RESTRICT
        ON UPDATE RESTRICT,
    CONSTRAINT fk_evidencia_devolucion
        FOREIGN KEY (id_devolucion_venta)
        REFERENCES devolucion_venta (id_devolucion_venta)
        ON DELETE RESTRICT
        ON UPDATE RESTRICT,
    CONSTRAINT fk_evidencia_usuario_carga
        FOREIGN KEY (id_usuario_carga)
        REFERENCES usuario (id_usuario)
        ON DELETE RESTRICT
        ON UPDATE CASCADE,
    CONSTRAINT uq_evidencia_object_key
        UNIQUE (object_key),
    CONSTRAINT chk_evidencia_tamano
        CHECK (tamano_bytes > 0),
    CONSTRAINT chk_evidencia_origen_exclusivo
        CHECK (
            (id_merma IS NOT NULL AND id_devolucion_venta IS NULL)
            OR (id_merma IS NULL AND id_devolucion_venta IS NOT NULL)
        )
) ENGINE=InnoDB;

-- 5.2 CONFIGURACION_SISTEMA (Tabla 23/24)
-- Agrega rango_valido y valor_defecto para documentar formalmente el dominio de cada parámetro.
CREATE TABLE configuracion_sistema (
    id_configuracion INT AUTO_INCREMENT,
    clave VARCHAR(60) NOT NULL,
    valor VARCHAR(250) NOT NULL,
    tipo_dato VARCHAR(20) NOT NULL DEFAULT 'STRING',
    -- Rango/dominio válido y valor por defecto
    rango_valido VARCHAR(100) NOT NULL DEFAULT 'NO_VACIO',
    valor_defecto VARCHAR(250) NOT NULL DEFAULT '',
    editable_en_vista BOOLEAN NOT NULL DEFAULT TRUE,
    descripcion VARCHAR(250) DEFAULT '',
    fecha_actualizacion DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    id_modulo_sistema INT NOT NULL DEFAULT 1,
    id_usuario_modifico INT NULL,
    PRIMARY KEY (id_configuracion),
    CONSTRAINT fk_configuracion_modulo
        FOREIGN KEY (id_modulo_sistema)
        REFERENCES modulo_sistema (id_modulo_sistema)
        ON DELETE RESTRICT
        ON UPDATE CASCADE,
    CONSTRAINT fk_configuracion_usuario
        FOREIGN KEY (id_usuario_modifico)
        REFERENCES usuario (id_usuario)
        ON DELETE RESTRICT
        ON UPDATE CASCADE,
    CONSTRAINT uq_configuracion_clave
        UNIQUE (clave)
) ENGINE=InnoDB;

-- 5.3 BITACORA_AUDITORIA (Tabla 24/24 — Append-Only Audit Log: BR-15, RF-04, RNF-07)
CREATE TABLE bitacora_auditoria (
    id_bitacora_auditoria BIGINT AUTO_INCREMENT,
    fecha_evento DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    accion VARCHAR(80) NOT NULL,
    entidad_afectada VARCHAR(50) NOT NULL,
    id_registro_afectado VARCHAR(50) NOT NULL,
    valor_anterior_json JSON NULL,
    valor_nuevo_json JSON NULL,
    ip_origen VARCHAR(45) NOT NULL DEFAULT '127.0.0.1',
    id_modulo_sistema INT NOT NULL,
    id_usuario INT NOT NULL,
    id_usuario_autorizador INT NULL,
    PRIMARY KEY (id_bitacora_auditoria),
    CONSTRAINT fk_bitacora_modulo
        FOREIGN KEY (id_modulo_sistema)
        REFERENCES modulo_sistema (id_modulo_sistema)
        ON DELETE RESTRICT
        ON UPDATE CASCADE,
    CONSTRAINT fk_bitacora_usuario
        FOREIGN KEY (id_usuario)
        REFERENCES usuario (id_usuario)
        ON DELETE RESTRICT
        ON UPDATE CASCADE,
    CONSTRAINT fk_bitacora_autorizador
        FOREIGN KEY (id_usuario_autorizador)
        REFERENCES usuario (id_usuario)
        ON DELETE RESTRICT
        ON UPDATE CASCADE
) ENGINE=InnoDB;

CREATE INDEX idx_bitacora_fecha_modulo
    ON bitacora_auditoria (fecha_evento, id_modulo_sistema);

-- ============================================================================
-- 6. VISTA OPERATIVA: SEPARACIÓN DE STOCK_TOTAL VS. STOCK_VENDIBLE
-- ============================================================================

CREATE OR REPLACE VIEW v_inventario_stock_vendible AS
SELECT
    p.id_producto,
    p.codigo_barras,
    p.nombre,
    p.imagen_object_key,
    p.es_perecedero,
    p.precio_venta_sugerido,
    p.stock_minimo,
    p.stock_total AS stock_fisico_total,
    COALESCE(SUM(
        CASE
            WHEN lp.activo = TRUE
                 AND lp.id_estado_alerta IN (1, 2, 3) -- NORMAL (1), PREVENTIVA (2), URGENCIA (3)
                 AND (p.es_perecedero = FALSE OR lp.fecha_vencimiento > CURRENT_DATE)
            THEN lp.stock_actual
            ELSE 0
        END
    ), 0) AS stock_vendible,
    COALESCE(SUM(
        CASE
            WHEN lp.activo = TRUE
                 AND (lp.id_estado_alerta = 4 OR (p.es_perecedero = TRUE AND lp.fecha_vencimiento <= CURRENT_DATE))
            THEN lp.stock_actual
            ELSE 0
        END
    ), 0) AS stock_bloqueado_retiro,
    CASE
        WHEN COALESCE(SUM(
            CASE
                WHEN lp.activo = TRUE
                     AND lp.id_estado_alerta IN (1, 2, 3)
                     AND (p.es_perecedero = FALSE OR lp.fecha_vencimiento > CURRENT_DATE)
                THEN lp.stock_actual
                ELSE 0
            END
        ), 0) <= p.stock_minimo THEN TRUE
        ELSE FALSE
    END AS alerta_stock_vendible_bajo
FROM producto p
LEFT JOIN lote_producto lp
    ON lp.id_producto = p.id_producto
GROUP BY
    p.id_producto,
    p.codigo_barras,
    p.nombre,
    p.imagen_object_key,
    p.es_perecedero,
    p.precio_venta_sugerido,
    p.stock_minimo,
    p.stock_total;

-- ============================================================================
-- 7. TRIGGERS DEFENSIVOS DE INTEGRIDAD E INMUTABILIDAD (9 Triggers Activos)
--    * Bitácora append-only: trg_bitacora_auditoria_no_update / _no_delete.
--    * Caja: trg_caja_sesion_inmutable_update (comparación null-safe <=>) y trg_caja_sesion_no_delete.
--    * Venta: trg_venta_validar_caja_bi / _bu (solo sobre caja_sesion ABIERTA).
--    * Lotes: trg_lote_producto_perecedero_bi / _bu. Devoluciones: trg_devolucion_venta_before_insert.
--    * La sesión única por cajero se garantiza con cajero_abierto_uq + UNIQUE, sin trigger.
-- ============================================================================

DELIMITER //

-- 7.1 Inmutabilidad Append-Only en bitacora_auditoria (Prohibir UPDATE — RNF-07)
CREATE TRIGGER trg_bitacora_auditoria_no_update
BEFORE UPDATE ON bitacora_auditoria
FOR EACH ROW
BEGIN
    SIGNAL SQLSTATE '45000'
        SET MESSAGE_TEXT = 'Violacion de inmutabilidad (BR-15 / RNF-07): bitacora_auditoria es estrictamente Append-Only y no permite UPDATE.';
END //

-- 7.2 Inmutabilidad Append-Only en bitacora_auditoria (Prohibir DELETE — RNF-07)
CREATE TRIGGER trg_bitacora_auditoria_no_delete
BEFORE DELETE ON bitacora_auditoria
FOR EACH ROW
BEGIN
    SIGNAL SQLSTATE '45000'
        SET MESSAGE_TEXT = 'Violacion de inmutabilidad (BR-15 / RNF-07): bitacora_auditoria es estrictamente Append-Only y no permite DELETE.';
END //

-- 7.3 Inmutabilidad de sesiones de caja CERRADA con comparación null-safe <=>
CREATE TRIGGER trg_caja_sesion_inmutable_update
BEFORE UPDATE ON caja_sesion
FOR EACH ROW
BEGIN
    -- Si la sesión ya estaba CERRADA (id_estado_caja = 2), solo se permite asignar id_admin_auditor o notas de auditoría.
    -- Se utiliza NOT (NEW.col <=> OLD.col) para detectar cambios desde o hacia NULL sin huecos lógicos.
    IF OLD.id_estado_caja = 2 THEN
        IF NOT (NEW.id_estado_caja <=> 2)
           OR NOT (NEW.fecha_apertura <=> OLD.fecha_apertura)
           OR NOT (NEW.fecha_cierre <=> OLD.fecha_cierre)
           OR NOT (NEW.id_cajero <=> OLD.id_cajero)
           OR NOT (NEW.monto_inicial_efectivo <=> OLD.monto_inicial_efectivo)
           OR NOT (NEW.monto_final_efectivo_esperado <=> OLD.monto_final_efectivo_esperado)
           OR NOT (NEW.monto_final_efectivo_real <=> OLD.monto_final_efectivo_real)
           OR NOT (NEW.diferencia_efectivo <=> OLD.diferencia_efectivo)
           OR NOT (NEW.total_ventas_efectivo <=> OLD.total_ventas_efectivo)
           OR NOT (NEW.total_ventas_transferencia <=> OLD.total_ventas_transferencia)
           OR NOT (NEW.total_ventas_tarjeta <=> OLD.total_ventas_tarjeta)
           OR NOT (NEW.total_reembolsos_devolucion <=> OLD.total_reembolsos_devolucion)
           OR NOT (NEW.total_ingresos_brutos <=> OLD.total_ingresos_brutos)
           OR NOT (NEW.total_ganancia_neta <=> OLD.total_ganancia_neta) THEN
            SIGNAL SQLSTATE '45000'
                SET MESSAGE_TEXT = 'Violacion contable (BR-13 / RNF-07): Una caja_sesion en estado CERRADA es inmutable en sus fechas, cajero e importes.';
        END IF;
    END IF;
END //

-- 7.4 Prohibición de borrado físico en caja_sesion
CREATE TRIGGER trg_caja_sesion_no_delete
BEFORE DELETE ON caja_sesion
FOR EACH ROW
BEGIN
    SIGNAL SQLSTATE '45000'
        SET MESSAGE_TEXT = 'Violacion contable (BR-13 / RNF-07): No se permite eliminar registros de caja_sesion.';
END //

-- 7.5 Validación de sesión de caja ABIERTA al insertar una venta
CREATE TRIGGER trg_venta_validar_caja_bi
BEFORE INSERT ON venta
FOR EACH ROW
BEGIN
    DECLARE v_estado_caja INT;

    -- Si se asocia una caja_sesion, debe estar ABIERTA (id_estado_caja = 1)
    IF NEW.id_caja_sesion IS NOT NULL THEN
        SELECT id_estado_caja INTO v_estado_caja
        FROM caja_sesion
        WHERE id_caja_sesion = NEW.id_caja_sesion;

        IF v_estado_caja <> 1 THEN
            SIGNAL SQLSTATE '45000'
                SET MESSAGE_TEXT = 'Violacion contable (BR-13 / RF-15): No se puede asociar una venta nueva a una caja_sesion CERRADA.';
        END IF;
    END IF;

    -- Si la venta nace directamente como PAGADO (2), exige caja_sesion, cajero, método de pago y fecha_pago
    IF NEW.id_estado_venta = 2 THEN
        IF NEW.id_caja_sesion IS NULL OR NEW.id_cajero IS NULL OR NEW.id_metodo_pago IS NULL OR NEW.fecha_pago IS NULL THEN
            SIGNAL SQLSTATE '45000'
                SET MESSAGE_TEXT = 'Regla POS (RF-14 / RF-15): Una venta en estado PAGADO exige id_caja_sesion ABIERTA, id_cajero, id_metodo_pago y fecha_pago.';
        END IF;
    END IF;
END //

-- 7.6 Validación de sesión de caja ABIERTA al liquidar o cancelar una venta
CREATE TRIGGER trg_venta_validar_caja_bu
BEFORE UPDATE ON venta
FOR EACH ROW
BEGIN
    DECLARE v_estado_caja_old INT;
    DECLARE v_estado_caja_new INT;

    -- Si la venta ya estaba PAGADO (2), su caja_sesion original debe seguir ABIERTA para permitir cancelación en turno o cambios
    IF OLD.id_estado_venta = 2 THEN
        SELECT id_estado_caja INTO v_estado_caja_old
        FROM caja_sesion
        WHERE id_caja_sesion = OLD.id_caja_sesion;

        IF v_estado_caja_old <> 1 THEN
            SIGNAL SQLSTATE '45000'
                SET MESSAGE_TEXT = 'Violacion contable (BR-13 / RF-19): La caja_sesion de esta venta ya fue CERRADA; las garantias post-dia deben registrarse en devolucion_venta.';
        END IF;
    END IF;

    -- Si se asigna o cambia id_caja_sesion, la sesión destino debe estar ABIERTA
    IF NEW.id_caja_sesion IS NOT NULL AND NOT (NEW.id_caja_sesion <=> OLD.id_caja_sesion) THEN
        SELECT id_estado_caja INTO v_estado_caja_new
        FROM caja_sesion
        WHERE id_caja_sesion = NEW.id_caja_sesion;

        IF v_estado_caja_new <> 1 THEN
            SIGNAL SQLSTATE '45000'
                SET MESSAGE_TEXT = 'Violacion contable (BR-13 / RF-15): No se puede liquidar una venta sobre una caja_sesion CERRADA.';
        END IF;
    END IF;

    -- Si pasa a PAGADO (2), exige caja_sesion, cajero, método de pago y fecha_pago
    IF NEW.id_estado_venta = 2 THEN
        IF NEW.id_caja_sesion IS NULL OR NEW.id_cajero IS NULL OR NEW.id_metodo_pago IS NULL OR NEW.fecha_pago IS NULL THEN
            SIGNAL SQLSTATE '45000'
                SET MESSAGE_TEXT = 'Regla POS (RF-14 / RF-15): Una venta en estado PAGADO exige id_caja_sesion ABIERTA, id_cajero, id_metodo_pago y fecha_pago.';
        END IF;
    END IF;
END //

-- 7.7 Validación de fecha_vencimiento según es_perecedero en lote_producto (INSERT — BR-04)
CREATE TRIGGER trg_lote_producto_perecedero_bi
BEFORE INSERT ON lote_producto
FOR EACH ROW
BEGIN
    DECLARE v_es_perecedero BOOLEAN DEFAULT TRUE;
    SELECT es_perecedero INTO v_es_perecedero
    FROM producto
    WHERE id_producto = NEW.id_producto;

    IF v_es_perecedero = TRUE AND NEW.fecha_vencimiento IS NULL THEN
        SIGNAL SQLSTATE '45000'
            SET MESSAGE_TEXT = 'Regla de lote (BR-04): Los productos perecederos exigen fecha_vencimiento obligatoria (NOT NULL).';
    END IF;

    IF v_es_perecedero = FALSE THEN
        SET NEW.fecha_vencimiento = NULL;
        SET NEW.id_estado_alerta = 1; -- Permanece en NORMAL (rotación FIFO)
    END IF;
END //

-- 7.8 Validación de fecha_vencimiento según es_perecedero en lote_producto (UPDATE — BR-04)
CREATE TRIGGER trg_lote_producto_perecedero_bu
BEFORE UPDATE ON lote_producto
FOR EACH ROW
BEGIN
    DECLARE v_es_perecedero BOOLEAN DEFAULT TRUE;
    SELECT es_perecedero INTO v_es_perecedero
    FROM producto
    WHERE id_producto = NEW.id_producto;

    IF v_es_perecedero = TRUE AND NEW.fecha_vencimiento IS NULL THEN
        SIGNAL SQLSTATE '45000'
            SET MESSAGE_TEXT = 'Regla de lote (BR-04): Los productos perecederos exigen fecha_vencimiento obligatoria (NOT NULL).';
    END IF;

    IF v_es_perecedero = FALSE THEN
        SET NEW.fecha_vencimiento = NULL;
        SET NEW.id_estado_alerta = 1;
    END IF;
END //

-- 7.9 Validación de Ventana Móvil de Devoluciones Post-Día contra venta.fecha_pago (BR-12)
CREATE TRIGGER trg_devolucion_venta_before_insert
BEFORE INSERT ON devolucion_venta
FOR EACH ROW
BEGIN
    DECLARE v_estado_venta INT;
    DECLARE v_fecha_pago DATETIME;
    DECLARE v_dias_max INT DEFAULT 15;
    DECLARE v_dias_transcurridos INT;
    DECLARE v_estado_caja_afectada INT;

    -- 1. Obtener estado y fecha_pago de la venta original
    SELECT id_estado_venta, fecha_pago
    INTO v_estado_venta, v_fecha_pago
    FROM venta
    WHERE id_venta = NEW.id_venta;

    IF v_estado_venta <> 2 OR v_fecha_pago IS NULL THEN
        SIGNAL SQLSTATE '45000'
            SET MESSAGE_TEXT = 'Operacion rechazada (BR-12): Solo se permiten devoluciones sobre ventas en estado PAGADO.';
    END IF;

    -- 2. Verificar que la caja_sesion afectada esté ABIERTA (BR-13)
    SELECT id_estado_caja INTO v_estado_caja_afectada
    FROM caja_sesion
    WHERE id_caja_sesion = NEW.id_caja_sesion_afectada;

    IF v_estado_caja_afectada <> 1 THEN
        SIGNAL SQLSTATE '45000'
            SET MESSAGE_TEXT = 'Operacion rechazada (BR-13): La devolucion debe registrarse sobre una sesion de caja ABIERTA del dia actual.';
    END IF;

    -- 3. Leer ventana móvil DIAS_MAX_DEVOLUCION desde configuracion_sistema
    SELECT CAST(valor AS UNSIGNED) INTO v_dias_max
    FROM configuracion_sistema
    WHERE clave = 'DIAS_MAX_DEVOLUCION'
    LIMIT 1;

    SET v_dias_transcurridos = DATEDIFF(DATE(NEW.fecha_devolucion), DATE(v_fecha_pago));

    IF v_dias_transcurridos < 0 OR v_dias_transcurridos > v_dias_max THEN
        SIGNAL SQLSTATE '45000'
            SET MESSAGE_TEXT = 'Operacion rechazada (BR-12 / ADR-001): La venta excede la ventana movil maxima de dias permitida (DIAS_MAX_DEVOLUCION).';
    END IF;

    SET NEW.dias_transcurridos_compra = v_dias_transcurridos;
    SET NEW.anio_mes_operacion = (YEAR(NEW.fecha_devolucion) * 100 + MONTH(NEW.fecha_devolucion));
END //

DELIMITER ;

-- ============================================================================
-- 8. INSERCIÓN DE DATOS SEMILLA CONSISTENTES (DATA SEEDING —)
-- ============================================================================

-- 8.1 Roles del Sistema (4 roles)
INSERT INTO rol (id_rol, nombre, codigo, descripcion) VALUES
(1, 'Administrador General', 'ADMIN', 'Acceso total, gobierno de parámetros por vista, autorización PIN exclusiva en Caja/Devoluciones/Faltantes y auditoría'),
(2, 'Gestión de Inventario', 'ALMACEN', 'Gestión de productos, lotes FEFO/FIFO, descuentos de urgencia y mermas (sin permisos de autorización en Caja)'),
(3, 'Asesor de Ventas', 'ASESOR', 'Consulta de stock_vendible y armado de carritos en piso y redes sociales'),
(4, 'Operador de Ventas', 'CAJERO', 'Liquidación POS, apertura única de caja, cobro con referencia y arqueo ciego');

-- 8.2 Usuarios Iniciales
-- Hashes BCrypt reales y verificables (costo = 12, longitud = 60 caracteres) listos para login en Walking Skeleton:
--   * admin    -> password: AdminLash2026!   | PIN supervisor: 9999
--   * almacen1 -> password: AlmacenLash2026! | PIN supervisor: 8888
--   * asesor1  -> password: AsesorLash2026!  | PIN supervisor: NULL
--   * cajero1  -> password: CajeroLash2026!  | PIN supervisor: NULL
INSERT INTO usuario (id_usuario, username, password_hash, pin_supervisor_hash, nombre_completo, email, telefono) VALUES
(1, 'admin', '$2a$12$GBxMxCH5IhvLDJXYJDGBzOlQ4GmSNF.yYlgWRjona1inLXLdyx.xe', '$2a$12$S/mnyS1dx8OUkpf3SUC0sep0RVMX6OixCCPOC/hzoR9jFPznspAhC', 'Isaac Abraham De Ramón Pérez', 'admin@lashstore.com', '5551234567'),
(2, 'almacen1', '$2a$12$i1ueAiwULwafHJEkGv4k.uvyqOiItztdmcdoY1FRoV1C5u3NuwFvC', '$2a$12$M7HeUuKimSKph5KTCdXvOuCKDl.oBf40oxNYGyw8MSazKEdBn7ITO', 'María López Santiago', 'almacen@lashstore.com', '5559876543'),
(3, 'asesor1', '$2a$12$RxS0tJkjAKAX6hp5wtBjG.JQmpYShS053Iol1/eSOUx52p5IHbc6m', NULL, 'Sofía Hernández Morales', 'sofia@lashstore.com', '5554567890'),
(4, 'cajero1', '$2a$12$/k1x1Z6JekO9iqAtnGhdGO.m.E5P3DP4z0xbHVmN0RSXv9uhd6RLa', NULL, 'Carlos Gómez Juárez', 'carlos@lashstore.com', '5557890123');

-- 8.3 Asignación de Roles
INSERT INTO usuario_rol (id_usuario, id_rol) VALUES
(1, 1),
(2, 2),
(3, 3),
(4, 4);

-- 8.4 Módulos del Sistema (6 módulos)
INSERT INTO modulo_sistema (id_modulo_sistema, codigo, nombre, ruta_vista, descripcion) VALUES
(1, 'GLOBAL', 'Usuarios, Seguridad y Auditoría', '/admin/configuracion', 'Parámetros generales de sucursal, zona horaria y seguridad de PIN'),
(2, 'INVENTARIO', 'Inventario, Lotes y Caducidades', '/inventario/configuracion', 'Umbrales globales por defecto del semáforo de caducidad y descuento sugerido de urgencia'),
(3, 'PREVENTA_CARRITO', 'Atención Omnicanal y Carrito', '/preventa/configuracion', 'Tiempos de expiración de carritos en mostrador físico y redes sociales'),
(4, 'CAJA_POS', 'Punto de Venta y Corte de Caja', '/pos/configuracion', 'Reglas de arqueo ciego y tolerancia de descuadre en efectivo'),
(5, 'MERMAS', 'Control de Mermas y SLA Fotográfico', '/mermas/configuracion', 'Mínimo de evidencias en Garage y hora límite diaria de cierre de merma'),
(6, 'DEVOLUCIONES', 'Garantías y Devoluciones', '/devoluciones/configuracion', 'Ventana móvil de días para devoluciones post-día por defecto de fábrica y mínimo de fotos');

-- 8.5 Catálogo de Categorías
INSERT INTO categoria (id_categoria, nombre, descripcion) VALUES
(1, 'Pestañas y Cejas', 'Extensiones de pestañas, blisters y pigmentos de cejas'),
(2, 'Pegamentos y Adhesivos', 'Adhesivos profesionales de secado rápido y bonder'),
(3, 'Cuidado Facial', 'Serums, shampoos espumosos y limpiadores cosméticos'),
(4, 'Herramientas', 'Pinzas aisladoras, espejos y cepillos de acero (no perecederos)');

-- 8.6 Catálogo de Marcas
INSERT INTO marca (id_marca, nombre, contacto, telefono) VALUES
(1, 'Lash Master Pro', 'Lic. Brenda Flores', '5550001111'),
(2, 'Beauty Glow', 'Ing. Roberto Silva', '5550002222'),
(3, 'Neicher Professional', 'C. Mónica Ruiz', '5550003333');

-- 8.7 Catálogo: Estado de Alerta de Caducidad (4 estados —)
INSERT INTO estado_alerta (id_estado_alerta, codigo, nombre, descripcion) VALUES
(1, 'NORMAL', 'Stock Regular', 'Lote con vigencia óptima (> dias_alerta_preventiva) o producto no perecedero'),
(2, 'PREVENTIVA', 'Alerta Preventiva', 'Próximo a caducar (<= dias_alerta_preventiva); visibilidad prioritaria FEFO'),
(3, 'URGENCIA', 'Advertencia de Urgencia', 'Muy cerca de vencer (<= dias_advertencia_urgencia); aplica promoción autorizada por Admin o Almacén'),
(4, 'RETIRO', 'Alerta de Retiro', 'Lote caducado (<= CURRENT_DATE); excluido de stock_vendible, bloqueado en POS y exige merma');

-- 8.8 Catálogo: Estado de Caja (2 estados)
INSERT INTO estado_caja (id_estado_caja, codigo, nombre, descripcion) VALUES
(1, 'ABIERTA', 'Sesión Abierta', 'Caja activa para cobro, cancelaciones en turno y reembolsos de devolución'),
(2, 'CERRADA', 'Sesión Cerrada', 'Caja cerrada e inmutable tras arqueo ciego');

-- 8.9 Catálogo: Estado de Venta (3 estados)
INSERT INTO estado_venta (id_estado_venta, codigo, nombre, descripcion) VALUES
(1, 'PENDIENTE', 'Pendiente en Carrito', 'Pedido armado sobre stock_vendible esperando liquidación en caja (no reserva stock)'),
(2, 'PAGADO', 'Liquidado / Cobrado', 'Transacción completada en POS y stock descontado por FEFO/FIFO'),
(3, 'CANCELADO', 'Venta Cancelada', 'Carrito expirado/cancelado o venta anulada en el mismo turno abierto');

-- 8.10 Catálogo: Canal de Venta Omnicanal (4 canales —)
INSERT INTO canal_venta (id_canal_venta, codigo, nombre, requiere_logistica_entrega, descripcion) VALUES
(1, 'MOSTRADOR', 'Mostrador Físico', FALSE, 'Atención presencial en piso de tienda'),
(2, 'WHATSAPP', 'WhatsApp Business', TRUE, 'Pedido gestionado por chat de WhatsApp y confirmado para pago'),
(3, 'MESSENGER', 'Facebook Messenger', TRUE, 'Pedido gestionado por bandeja de Messenger'),
(4, 'FACEBOOK', 'Facebook Page / Social', TRUE, 'Pedido originado en publicaciones o catálogo de Facebook');

-- 8.11 Catálogo: Método de Pago (4 métodos — ADR-003)
INSERT INTO metodo_pago (id_metodo_pago, codigo, nombre, requiere_referencia_bancaria, descripcion) VALUES
(1, 'EFECTIVO', 'Efectivo', FALSE, 'Pago en moneda de curso legal en mostrador'),
(2, 'TRANSFERENCIA', 'Transferencia Electrónica', TRUE, 'SPEI o transferencia bancaria; exige folio/clave de rastreo'),
(3, 'TARJETA_DEBITO', 'Tarjeta de Débito', TRUE, 'Cobro mediante terminal bancaria; exige número de autorización'),
(4, 'TARJETA_CREDITO', 'Tarjeta de Crédito', TRUE, 'Cobro mediante terminal bancaria; exige número de autorización');

-- 8.12 Catálogo: Motivo de Merma (4 motivos —)
INSERT INTO motivo_merma (id_motivo_merma, codigo, nombre, descripcion) VALUES
(1, 'CADUCIDAD', 'Caducidad de Lote', 'Baja obligatoria por vencimiento de fecha de caducidad (exige foto de lote)'),
(2, 'DANO_FISICO', 'Daño Físico en Tienda', 'Envase roto, derramado o dañado en mostrador/almacén (exige foto de pieza)'),
(3, 'DEFECTO_FABRICA', 'Defecto de Fábrica / Garantía', 'Insumo seco, polimerizado o devuelto por garantía técnica (exige foto)'),
(4, 'AJUSTE_FALTANTE', 'Ajuste por Faltante', 'Diferencia negativa en conteo físico (exige PIN de ADMIN y Acta de Conteo firmada)');

-- 8.13 Catálogo: Estado de Merma (3 estados —)
INSERT INTO estado_merma (id_estado_merma, codigo, nombre, descripcion) VALUES
(1, 'PENDIENTE_EVIDENCIA', 'Pendiente de Evidencia (Diferida)', 'Stock descontado; pendiente de subir evidencia a Garage antes de las 21:00 hrs'),
(2, 'COMPLETADA', 'Evidencia y Reporte Completado', 'Cumplió con fotografías o Acta firmada en Garage (en tiempo o por regularización auditada)'),
(3, 'INCUMPLIDA', 'SLA Diario Incumplido (Alerta Admin)', 'Expiró el plazo diario sin evidencia completa; requiere regularización con firma de Admin');

-- 8.14 Catálogo de Productos
-- * Producto 1: Lote 1 (10) + Lote 2 (9) = 19
-- * Producto 2: Lote 3 (stock_inicial 15 - 1 en merma - 1 en venta = 13) -> stock_total = 13
-- * Producto 3: Lote 4 (10) = 10
INSERT INTO producto (id_producto, codigo_barras, nombre, descripcion, precio_compra_ultimo, precio_venta_sugerido, stock_total, stock_minimo, es_perecedero, dias_alerta_preventiva, dias_advertencia_urgencia, id_categoria, id_marca) VALUES
(1, '7501234567890', 'Adhesivo Lash Master Gold 5ml', 'Adhesivo de secado rápido 1s grado médico', 150.00, 350.00, 19, 5, TRUE, 60, 30, 2, 1),
(2, '7501234567891', 'Serum Nutritivo de Cejas 10ml', 'Serum orgánico de crecimiento y fortalecimiento', 120.00, 280.00, 13, 3, TRUE, 60, 30, 3, 2),
(3, '7501234567892', 'Pinza Tornasol Curva Tipo J', 'Pinza de precisión en acero japonés para volumen ruso', 80.00, 190.00, 10, 2, FALSE, 0, 0, 4, 3);

-- 8.15 Lotes de Producto
-- Fechas relativas a CURRENT_DATE para que el estado de alerta coincida siempre con la regla BR-04:
-- * Lote 1: +90 días -> NORMAL (id_estado_alerta = 1), stock_inicial = 10, stock_actual = 10
-- * Lote 2: +15 días -> URGENCIA (id_estado_alerta = 3, 15% desc.), stock_inicial = 10 - 1 (venta) = 9
-- * Lote 3: +45 días -> PREVENTIVA (id_estado_alerta = 2), stock_inicial = 15 - 1 (merma) - 1 (venta) = 13
-- * Lote 4: NULL (no perecedero) -> NORMAL (id_estado_alerta = 1), stock_inicial = 10, stock_actual = 10
INSERT INTO lote_producto (id_lote_producto, codigo_lote, fecha_vencimiento, stock_inicial, stock_actual, costo_compra_unitario, porcentaje_descuento_urgencia, id_usuario_autoriza_descuento, id_estado_alerta, id_producto) VALUES
(1, 'LOT-2026-01', DATE_ADD(CURRENT_DATE, INTERVAL 90 DAY), 10, 10, 150.00, 0.00, NULL, 1, 1),
(2, 'LOT-2026-02', DATE_ADD(CURRENT_DATE, INTERVAL 15 DAY), 10, 9, 150.00, 15.00, 2, 3, 1),
(3, 'LOT-SERUM-01', DATE_ADD(CURRENT_DATE, INTERVAL 45 DAY), 15, 13, 120.00, 0.00, NULL, 2, 2),
(4, 'LOT-PINZA-01', NULL, 10, 10, 80.00, 0.00, NULL, 1, 3);

-- 8.16 Sesión de Caja Activa
-- Cuadra exactamente con la Venta pagada en efectivo:
--   Línea 1 (Lote 2 en URGENCIA): bruto 350.00 - desc 52.50 = 297.50 (costo 150.00 -> ganancia 147.50)
--   Línea 2 (Lote 3 en PREVENTIVA): bruto 280.00 - desc 0.00 = 280.00 (costo 120.00 -> ganancia 160.00)
--   Total cobrado en efectivo = 577.50 | Ganancia Neta de la sesión = 307.50
INSERT INTO caja_sesion (id_caja_sesion, fecha_apertura, monto_inicial_efectivo, total_ventas_efectivo, total_ventas_transferencia, total_ingresos_brutos, total_ganancia_neta, id_estado_caja, id_cajero) VALUES
(1, CONCAT(CURRENT_DATE, ' 08:00:00'), 500.00, 577.50, 0.00, 577.50, 307.50, 1, 4);

-- 8.17 Ventas
INSERT INTO venta (id_venta, folio, id_canal_venta, id_estado_venta, id_metodo_pago, cliente_referencia, referencia_pago, subtotal, descuento, total, monto_recibido, cambio_devuelto, fecha_creacion, fecha_expiracion_carrito, fecha_pago, id_asesor, id_cajero, id_caja_sesion) VALUES
(1, 'VTA-SEED-001', 1, 2, 1, 'Mostrador - Cliente General', NULL, 630.00, 52.50, 577.50, 600.00, 22.50, CONCAT(CURRENT_DATE, ' 09:15:00'), CONCAT(CURRENT_DATE, ' 09:45:00'), CONCAT(CURRENT_DATE, ' 09:18:00'), 3, 4, 1),
(2, 'VTA-SEED-002', 2, 1, NULL, 'WA - Valeria Studio Lash (5551112233)', NULL, 350.00, 52.50, 297.50, NULL, NULL, CURRENT_TIMESTAMP, DATE_ADD(CURRENT_TIMESTAMP, INTERVAL 120 MINUTE), NULL, 3, NULL, NULL);

-- 8.18 Detalle de Venta
-- El Lote 2 aplica consistentemente su 15% de descuento de urgencia (52.50) tanto en la Venta como en el Carrito
INSERT INTO detalle_venta (id_detalle_venta, cantidad, precio_venta_unitario, descuento_unitario, costo_compra_unitario, subtotal_linea, id_venta, id_producto, id_lote_producto) VALUES
(1, 1, 350.00, 52.50, 150.00, 297.50, 1, 1, 2),
(2, 1, 280.00, 0.00, 120.00, 280.00, 1, 2, 3),
(3, 1, 350.00, 52.50, 150.00, 297.50, 2, 1, 2);

-- 8.19 Ejemplo de Merma Documentada con Evidencia en Garage + imgproxy
INSERT INTO merma (id_merma, cantidad, costo_unitario_historico, monto_total_perdida, observaciones, fecha_registro, fecha_limite_evidencia, fecha_completado, id_motivo_merma, id_estado_merma, id_producto, id_lote_producto, id_usuario, id_usuario_autoriza_merma) VALUES
(1, 1, 120.00, 120.00, 'Frasco de serum con gotero fracturado al desempacar caja en almacén.', CONCAT(CURRENT_DATE, ' 08:30:00'), CONCAT(CURRENT_DATE, ' 21:00:00'), CONCAT(CURRENT_DATE, ' 08:42:00'), 2, 2, 2, 3, 2, NULL);

-- 8.20 Evidencia Fotográfica en Garage + imgproxy asociada a la Merma
-- NOTA EXPLÍCITA: Este registro constituye un DATO SINTÉTICO DE PRUEBA (el archivo binario físico no está
-- incluido en el repositorio Git). El hash SHA-256 corresponde a un payload sintético WebP de 245,890 bytes
INSERT INTO evidencia_archivo (id_evidencia_archivo, object_key, url_imgproxy, nombre_original, mime_type, tamano_bytes, hash_sha256, descripcion, id_merma, id_devolucion_venta, id_usuario_carga) VALUES
(1, 'mermas/2026/11/merma-0001-foto-01.webp', '/imgproxy/sig/rs:fit:1080:1080/f:webp/plain/s3://lash-store-evidencias/mermas/2026/11/merma-0001-foto-01.webp', 'IMG_20261106_084110.jpg', 'image/webp', 245890, '3e83dcd2f6a2ad2834f2256fc0e15465d2792634133ae705e3a3e7a00d6a3fa1', '[DATO SINTÉTICO DE PRUEBA — objeto binario no incluido en el repositorio Git] Fotografía frontal mostrando fractura en el cuello del gotero y código LOT-SERUM-01.', 1, NULL, 2);

-- 8.21 Tabla Maestra de Configuración Contextual del Sistema (16 parámetros)
--   * Cada parámetro define tipo_dato, rango_valido y valor_defecto.
INSERT INTO configuracion_sistema (id_configuracion, clave, valor, tipo_dato, rango_valido, valor_defecto, editable_en_vista, descripcion, id_modulo_sistema, id_usuario_modifico) VALUES
(1, 'EMPRESA_NOMBRE', 'Lash Store Studio', 'STRING', 'LONGITUD 3..100', 'Lash Store Studio', TRUE, 'Razón social o nombre comercial del punto de venta', 1, 1),
(2, 'MONEDA_DEFECTO', 'MXN', 'STRING', 'ISO_4217 (MXN)', 'MXN', TRUE, 'Moneda de operación local', 1, 1),
(3, 'ZONA_HORARIA_OPERATIVA', 'America/Mexico_City', 'STRING', 'IANA_TZ (America/Mexico_City)', 'America/Mexico_City', FALSE, 'Zona horaria oficial para CURRENT_DATE, SLA de mermas y expiración de carritos (RNF-06)', 1, 1),
(4, 'MAX_INTENTOS_PIN_SUPERVISOR', '3', 'INT', '1..10', '3', TRUE, 'Máximo de intentos fallidos consecutivos de PIN in-situ antes de bloqueo temporal (RNF-08)', 1, 1),
(5, 'MINUTOS_BLOQUEO_PIN_SUPERVISOR', '15', 'INT', '5..120', '15', TRUE, 'Minutos de bloqueo de autorización por PIN tras agotar intentos fallidos (RNF-08)', 1, 1),
(6, 'DIAS_ALERTA_PREVENTIVA', '60', 'INT', '15..365 (> DIAS_ADVERTENCIA_URGENCIA)', '60', TRUE, 'Días límite globales por defecto para alerta preventiva; prevalece el umbral de cada producto', 2, 1),
(7, 'DIAS_ADVERTENCIA_URGENCIA', '30', 'INT', '1..180 (< DIAS_ALERTA_PREVENTIVA)', '30', TRUE, 'Días límite globales por defecto para advertencia de urgencia; prevalece el umbral de cada producto', 2, 1),
(8, 'DESCUENTO_URGENCIA_DEFAULT_PCT', '15.00', 'DECIMAL', '0.00..90.00', '15.00', TRUE, 'Porcentaje de descuento sugerido al habilitar promoción en lote en URGENCIA (BR-06)', 2, 1),
(9, 'MINUTOS_EXPIRACION_CARRITO_MOSTRADOR', '30', 'INT', '5..240', '30', TRUE, 'Minutos antes de expirar un carrito PENDIENTE originado en MOSTRADOR (BR-03)', 3, 1),
(10, 'MINUTOS_EXPIRACION_CARRITO_REDES', '120', 'INT', '15..1440', '120', TRUE, 'Minutos antes de expirar un carrito PENDIENTE originado en WHATSAPP, MESSENGER o FACEBOOK (BR-03)', 3, 1),
(11, 'ARQUEO_CIEGO_ACTIVO', 'TRUE', 'BOOLEAN', 'TRUE,FALSE', 'TRUE', TRUE, 'Oculta al cajero el monto esperado en efectivo durante el cierre de caja (BR-14)', 4, 1),
(12, 'TOLERANCIA_DESCUADRE_CAJA_MXN', '0.00', 'DECIMAL', '0.00..100.00', '0.00', TRUE, 'Umbral máximo de diferencia tolerada en arqueo ciego antes de exigir nota y disparar alerta (KPI-03, BR-14)', 4, 1),
(13, 'MINIMO_FOTOS_EVIDENCIA_MERMA', '1', 'INT', '1..5', '1', TRUE, 'Cantidad mínima de archivos de evidencia requeridos en Garage para completar una merma (BR-11)', 5, 1),
(14, 'HORA_LIMITE_EVIDENCIA_MERMA', '21:00', 'TIME', '00:00..23:59', '21:00', TRUE, 'Hora límite diaria (America/Mexico_City) para subir evidencia antes de pasar a INCUMPLIDA (BR-11)', 5, 1),
(15, 'DIAS_MAX_DEVOLUCION', '15', 'INT', '1..90', '15', TRUE, 'Ventana móvil máxima en días naturales desde venta.fecha_pago para devoluciones post-día por defecto de fábrica (BR-12, ADR-001)', 6, 1),
(16, 'MINIMO_FOTOS_EVIDENCIA_DEVOLUCION', '2', 'INT', '1..5', '2', TRUE, 'Cantidad mínima de fotos en Garage requeridas para procesar devolución post-día por garantía (BR-12)', 6, 1);

-- 8.22 Registro Inicial en Bitácora Inmutable de Auditoría
INSERT INTO bitacora_auditoria (accion, entidad_afectada, id_registro_afectado, valor_anterior_json, valor_nuevo_json, ip_origen, id_modulo_sistema, id_usuario, id_usuario_autorizador) VALUES
('AUTORIZACION_DESCUENTO_URGENCIA', 'lote_producto', '2', '{"porcentaje_descuento_urgencia": 0.00}', '{"porcentaje_descuento_urgencia": 15.00, "codigo_lote": "LOT-2026-02"}', '192.168.1.10', 2, 2, 1),
('COMPLETAR_MERMA_EVIDENCIA', 'merma', '1', '{"estado": "PENDIENTE_EVIDENCIA"}', '{"estado": "COMPLETADA", "object_key": "mermas/2026/11/merma-0001-foto-01.webp"}', '192.168.1.12', 5, 2, NULL);
