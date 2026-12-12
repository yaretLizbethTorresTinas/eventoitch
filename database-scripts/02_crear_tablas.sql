-- =====================================================================
-- EventoITCH - Script 02: tablas, llaves primarias, foráneas e índices
-- Requiere haber ejecutado antes 01_crear_base_datos.sql
-- Todas las tablas llevan "estatus" (1 = activo, 0 = baja lógica).
-- =====================================================================
USE eventoitch;

-- ---------- Usuarios ------------------------------------------------
CREATE TABLE IF NOT EXISTS usuario (
    id                  BIGINT       NOT NULL AUTO_INCREMENT,
    estatus             INT          NOT NULL DEFAULT 1,
    nombre              VARCHAR(100) NOT NULL,
    apellidos           VARCHAR(120) NOT NULL,
    numero_control_rfc  VARCHAR(20)  NOT NULL,
    email               VARCHAR(120) NULL,
    telefono            VARCHAR(20)  NULL,
    fotografia          VARCHAR(255) NULL,
    password            VARCHAR(100) NULL COMMENT 'BCrypt; los invitados no tienen contraseña',
    tipo_usuario        VARCHAR(20)  NOT NULL,
    PRIMARY KEY (id),
    UNIQUE KEY uk_usuario_clave (numero_control_rfc),
    CONSTRAINT ck_usuario_tipo CHECK (tipo_usuario IN
        ('ESTUDIANTE','DOCENTE','ADMINISTRADOR','ORGANIZADOR','INVITADO'))
) ENGINE=InnoDB;

-- ---------- Catálogos -----------------------------------------------
CREATE TABLE IF NOT EXISTS categoria (
    id                  BIGINT       NOT NULL AUTO_INCREMENT,
    estatus             INT          NOT NULL DEFAULT 1,
    nombre              VARCHAR(60)  NOT NULL,
    descripcion         VARCHAR(255) NULL,
    color_identificador VARCHAR(7)   NOT NULL COMMENT 'Color hexadecimal, ej. #2563EB',
    PRIMARY KEY (id),
    UNIQUE KEY uk_categoria_nombre (nombre)
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS espacio (
    id                  BIGINT       NOT NULL AUTO_INCREMENT,
    estatus             INT          NOT NULL DEFAULT 1,
    nombre              VARCHAR(100) NOT NULL,
    foto_lugar          VARCHAR(255) NULL,
    tipo                VARCHAR(20)  NOT NULL,
    capacidad           INT          NOT NULL,
    es_al_aire_libre    TINYINT(1)   NOT NULL DEFAULT 0,
    ubicacion_fisica    VARCHAR(200) NULL,
    estado              VARCHAR(20)  NOT NULL DEFAULT 'DISPONIBLE',
    PRIMARY KEY (id),
    UNIQUE KEY uk_espacio_nombre (nombre),
    CONSTRAINT ck_espacio_tipo CHECK (tipo IN ('AULA','AUDITORIO','CANCHA','LABORATORIO')),
    CONSTRAINT ck_espacio_estado CHECK (estado IN ('DISPONIBLE','MANTENIMIENTO'))
) ENGINE=InnoDB;

-- ---------- Eventos y agenda ----------------------------------------
CREATE TABLE IF NOT EXISTS evento (
    id                              BIGINT       NOT NULL AUTO_INCREMENT,
    estatus                         INT          NOT NULL DEFAULT 1,
    titulo                          VARCHAR(150) NOT NULL,
    descripcion                     TEXT         NULL,
    categoria_id                    BIGINT       NOT NULL,
    espacio_id                      BIGINT       NOT NULL,
    organizador_id                  BIGINT       NOT NULL,
    cupo_maximo                     INT          NOT NULL,
    es_al_aire_libre                TINYINT(1)   NOT NULL DEFAULT 0,
    porcentaje_asistencia_minima    INT          NULL DEFAULT 80,
    estado                          VARCHAR(20)  NOT NULL DEFAULT 'PROGRAMADO',
    PRIMARY KEY (id),
    UNIQUE KEY uk_evento_titulo (titulo),
    CONSTRAINT fk_evento_categoria   FOREIGN KEY (categoria_id)   REFERENCES categoria (id),
    CONSTRAINT fk_evento_espacio     FOREIGN KEY (espacio_id)     REFERENCES espacio (id),
    CONSTRAINT fk_evento_organizador FOREIGN KEY (organizador_id) REFERENCES usuario (id),
    CONSTRAINT ck_evento_estado CHECK (estado IN ('PROGRAMADO','EN_RIESGO','MANTENIDO',
        'REPROGRAMADO','CAMBIO_UBICACION','CANCELADO','FINALIZADO'))
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS agenda (
    id                      BIGINT      NOT NULL AUTO_INCREMENT,
    estatus                 INT         NOT NULL DEFAULT 1,
    evento_id               BIGINT      NOT NULL,
    espacio_id              BIGINT      NOT NULL,
    fecha                   DATE        NOT NULL,
    hora_inicio             TIME        NOT NULL,
    hora_fin                TIME        NOT NULL,
    estado_disponibilidad   VARCHAR(20) NOT NULL DEFAULT 'RESERVADO',
    PRIMARY KEY (id),
    KEY ix_agenda_espacio_fecha (espacio_id, fecha),
    CONSTRAINT fk_agenda_evento  FOREIGN KEY (evento_id)  REFERENCES evento (id),
    CONSTRAINT fk_agenda_espacio FOREIGN KEY (espacio_id) REFERENCES espacio (id),
    CONSTRAINT ck_agenda_disp CHECK (estado_disponibilidad IN ('RESERVADO','LIBERADO'))
) ENGINE=InnoDB;

-- ---------- Participación -------------------------------------------
CREATE TABLE IF NOT EXISTS inscripcion (
    id                  BIGINT      NOT NULL AUTO_INCREMENT,
    estatus             INT         NOT NULL DEFAULT 1,
    evento_id           BIGINT      NOT NULL,
    estudiante_id       BIGINT      NOT NULL COMMENT 'Persona inscrita (estudiante, docente o invitado)',
    fecha_inscripcion   DATETIME(6) NOT NULL,
    estado              VARCHAR(20) NOT NULL,
    PRIMARY KEY (id),
    UNIQUE KEY uk_inscripcion_evento_persona (evento_id, estudiante_id),
    CONSTRAINT fk_inscripcion_evento  FOREIGN KEY (evento_id)     REFERENCES evento (id),
    CONSTRAINT fk_inscripcion_usuario FOREIGN KEY (estudiante_id) REFERENCES usuario (id),
    CONSTRAINT ck_inscripcion_estado CHECK (estado IN ('SOLICITADA','RECHAZADA','INSCRITO',
        'EN_LISTA_ESPERA','CANCELADO'))
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS codigo_qr (
    id                  BIGINT       NOT NULL AUTO_INCREMENT,
    estatus             INT          NOT NULL DEFAULT 1,
    inscripcion_id      BIGINT       NOT NULL,
    codigo_hash         VARCHAR(255) NOT NULL,
    qr_imagen_base64    LONGTEXT     NULL,
    fecha_generacion    DATETIME(6)  NULL,
    fecha_expiracion    DATETIME(6)  NULL,
    fue_usado           TINYINT(1)   NOT NULL DEFAULT 0,
    PRIMARY KEY (id),
    UNIQUE KEY uk_qr_inscripcion (inscripcion_id),
    UNIQUE KEY uk_qr_hash (codigo_hash),
    CONSTRAINT fk_qr_inscripcion FOREIGN KEY (inscripcion_id) REFERENCES inscripcion (id)
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS asistencia (
    id                  BIGINT      NOT NULL AUTO_INCREMENT,
    estatus             INT         NOT NULL DEFAULT 1,
    inscripcion_id      BIGINT      NOT NULL,
    evento_id           BIGINT      NOT NULL,
    estudiante_id       BIGINT      NOT NULL,
    fecha_hora_entrada  DATETIME(6) NOT NULL,
    metodo_validacion   VARCHAR(20) NOT NULL,
    asistio             TINYINT(1)  NOT NULL DEFAULT 1,
    PRIMARY KEY (id),
    KEY ix_asistencia_inscripcion_fecha (inscripcion_id, fecha_hora_entrada),
    CONSTRAINT fk_asistencia_inscripcion FOREIGN KEY (inscripcion_id) REFERENCES inscripcion (id),
    CONSTRAINT fk_asistencia_evento      FOREIGN KEY (evento_id)      REFERENCES evento (id),
    CONSTRAINT fk_asistencia_usuario     FOREIGN KEY (estudiante_id)  REFERENCES usuario (id),
    CONSTRAINT ck_asistencia_metodo CHECK (metodo_validacion IN ('QR','MANUAL'))
) ENGINE=InnoDB;

-- ---------- Seguimiento ---------------------------------------------
CREATE TABLE IF NOT EXISTS constancia (
    id                  BIGINT      NOT NULL AUTO_INCREMENT,
    estatus             INT         NOT NULL DEFAULT 1,
    estudiante_id       BIGINT      NOT NULL,
    evento_id           BIGINT      NOT NULL,
    folio_unico         VARCHAR(40) NOT NULL,
    fecha_emision       DATETIME(6) NOT NULL,
    url_documento_pdf   VARCHAR(255) NULL,
    plantilla_usada     VARCHAR(60) NULL,
    PRIMARY KEY (id),
    UNIQUE KEY uk_constancia_folio (folio_unico),
    CONSTRAINT fk_constancia_usuario FOREIGN KEY (estudiante_id) REFERENCES usuario (id),
    CONSTRAINT fk_constancia_evento  FOREIGN KEY (evento_id)     REFERENCES evento (id)
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS notificacion (
    id              BIGINT       NOT NULL AUTO_INCREMENT,
    estatus         INT          NOT NULL DEFAULT 1,
    usuario_id      BIGINT       NOT NULL,
    titulo          VARCHAR(150) NOT NULL,
    mensaje         TEXT         NULL,
    tipo            VARCHAR(20)  NOT NULL,
    fecha_envio     DATETIME(6)  NOT NULL,
    leido           TINYINT(1)   NOT NULL DEFAULT 0,
    PRIMARY KEY (id),
    KEY ix_notificacion_usuario (usuario_id, leido),
    CONSTRAINT fk_notificacion_usuario FOREIGN KEY (usuario_id) REFERENCES usuario (id),
    CONSTRAINT ck_notificacion_tipo CHECK (tipo IN ('EMAIL','SISTEMA'))
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS clima (
    id                      BIGINT      NOT NULL AUTO_INCREMENT,
    estatus                 INT         NOT NULL DEFAULT 1,
    evento_id               BIGINT      NOT NULL,
    fecha_evento            DATE        NULL,
    ciudad                  VARCHAR(80) NULL,
    latitud                 DOUBLE      NULL,
    longitud                DOUBLE      NULL,
    temperatura             DOUBLE      NULL,
    probabilidad_lluvia     INT         NULL,
    condicion_climatica     VARCHAR(80) NULL,
    velocidad_viento        DOUBLE      NULL,
    fecha_consulta          DATETIME(6) NULL,
    alerta_riesgo           TINYINT(1)  NOT NULL DEFAULT 0,
    PRIMARY KEY (id),
    CONSTRAINT fk_clima_evento FOREIGN KEY (evento_id) REFERENCES evento (id)
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS reporte (
    id                  BIGINT       NOT NULL AUTO_INCREMENT,
    estatus             INT          NOT NULL DEFAULT 1,
    tipo_reporte        VARCHAR(40)  NOT NULL,
    parametros_filtro   VARCHAR(500) NULL,
    fecha_generacion    DATETIME(6)  NOT NULL,
    datos_resumen       LONGTEXT     NULL,
    PRIMARY KEY (id),
    CONSTRAINT ck_reporte_tipo CHECK (tipo_reporte IN ('EVENTOS_POR_CATEGORIA',
        'ASISTENCIA_POR_EVENTO','OCUPACION_ESPACIOS','PARTICIPACION_ESTUDIANTES'))
) ENGINE=InnoDB;
