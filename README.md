# Lash Store — Sistema de Punto de Venta e Inventario (LSSPVI)

Proyecto final del **Diplomado en Desarrollo de Sistemas con Tecnología Java** (DGTIC, UNAM).

Punto de venta e inventario para una tienda de insumos de extensiones de pestañas: catálogos,
lotes con caducidad, mermas con evidencia, turnos de caja, ventas y devoluciones.

**Stack:** Java 21 · Spring Boot 4 · Spring Data JPA · MariaDB 11

## Estructura

```text
app/      Backend Spring Boot: dominio JPA, repositorios y pruebas de integración
webapp/   Capa web Spring MVC + Thymeleaf (en construcción)
doc/      Definición, SRS, DDL, ADRs y guía de estilo
```

## Base de datos

```bash
mariadb < doc/IADRP_DDL.sql
```

## Ejecutar `app`

Las credenciales se leen de variables de entorno (`DB_USER`, `DB_PASSWORD`, `DB_HOST`, `DB_NAME`)
o de `app/config/application.properties`, que no se versiona.

```bash
cd app
./mvnw spring-boot:run
./mvnw test   # pruebas de integración: requieren MariaDB (usan la base lash_store_test)
```

## Autor

Isaac Abraham De Ramón Pérez
