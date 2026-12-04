-- ============================================================================
-- ESQUEMA RECONSTRUIDO DEL SISTEMA ORIGINAL (v1)
-- ----------------------------------------------------------------------------
-- IMPORTANTE: el repositorio original no incluía el esquema. Este archivo se
-- dedujo leyendo las consultas SQL del código Java. Los NOMBRES de tablas y
-- columnas son exactos; los TIPOS, las claves y los valores por defecto son
-- suposiciones razonables y deben contrastarse con la base real del autor.
-- Sirve como punto de partida para la migración V1 de la Etapa 2, no como
-- esquema final (el esquema nuevo unifica usuarios y agrega roles).
-- ============================================================================

SET NAMES utf8mb4;
CREATE DATABASE IF NOT EXISTS SaludXpertTest CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
USE SaludXpertTest;

-- Usada por el login (IniciarSesionDAO) y por UsuariosDAO.
CREATE TABLE users (
    id               INT AUTO_INCREMENT PRIMARY KEY,   -- no aparece en el código
    nombre           VARCHAR(100) NOT NULL,
    apellido         VARCHAR(100) NOT NULL,
    cedula           VARCHAR(20)  NOT NULL,
    correo           VARCHAR(150) NOT NULL,
    genero           VARCHAR(20)  NOT NULL,
    numero_telefono  VARCHAR(20)  NOT NULL,
    `contraseña`     VARCHAR(100) NOT NULL              -- hash BCrypt (60 caracteres)
);

-- Usada por el registro de pacientes (PacienteDAO.registrarPaciente).
-- El código tiene dos variantes: RegistrarseDB inserta solo 7 columnas y
-- PacienteDAO inserta 15. Aquí se usa la más completa.
CREATE TABLE Paciente (
    id_paciente           INT AUTO_INCREMENT PRIMARY KEY,
    nombre                VARCHAR(100) NOT NULL,
    apellido              VARCHAR(100) NOT NULL,
    numero_telefono       VARCHAR(20),
    cedula                VARCHAR(20),
    correo                VARCHAR(150),
    genero                VARCHAR(20),
    estatura              DOUBLE,                        -- la interfaz la lee como entero (centímetros)
    peso                  DOUBLE,
    `contraseña`          VARCHAR(100),
    nombre_seguro         VARCHAR(100),
    enfermedades          TEXT,
    antecedentes_medicos  TEXT,
    tipo_sangre           VARCHAR(10),
    fecha_de_nacimiento   DATE,                          -- los comentarios del DAO dicen fecha_nacimiento
    direccion             VARCHAR(255)
);

CREATE TABLE especialidades (
    id_especialidad  INT AUTO_INCREMENT PRIMARY KEY,   -- no aparece en el código
    nombre           VARCHAR(100) NOT NULL,
    descripcion      TEXT
);

CREATE TABLE doctores (
    id_doctor        INT AUTO_INCREMENT PRIMARY KEY,
    nombre           VARCHAR(100) NOT NULL,
    apellidos        VARCHAR(100) NOT NULL,
    especialidad     VARCHAR(100),                       -- guarda el nombre, no un id
    telefono         VARCHAR(20),
    correo           VARCHAR(150),
    fecha_registro   DATE,
    Edad             INT,
    Genero           VARCHAR(20),
    Cedula           VARCHAR(20),
    `contraseña`     VARCHAR(100)
);

CREATE TABLE recepcionista (
    id_recepcionista INT AUTO_INCREMENT PRIMARY KEY,
    nombre           VARCHAR(100) NOT NULL,
    apellidos        VARCHAR(100) NOT NULL,
    correo           VARCHAR(150),
    telefono         VARCHAR(20),
    genero           VARCHAR(20),
    Edad             INT,
    Cedula           VARCHAR(20),
    fecha_registro   DATE,
    `contraseña`     VARCHAR(100)
);

-- El INSERT del código no incluye id_cita ni estado: se asume AUTO_INCREMENT
-- y un valor por defecto. Los estados que muestra la interfaz del doctor son
-- "Pendiente", "En curso" y "Finalizado"; además hay tablas de canceladas.
CREATE TABLE Citas (
    id_cita              INT AUTO_INCREMENT PRIMARY KEY,
    id_paciente          INT NOT NULL,
    id_doctor            INT NOT NULL,
    fecha_cita_agendada  DATE NOT NULL,
    hora                 VARCHAR(10) NOT NULL,           -- el código envía texto
    motivo_consulta      TEXT,
    estado               VARCHAR(20) NOT NULL DEFAULT 'Pendiente',
    FOREIGN KEY (id_paciente) REFERENCES Paciente(id_paciente),
    FOREIGN KEY (id_doctor)   REFERENCES doctores(id_doctor)
);
