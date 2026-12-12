# EventoTCH

**EventoTCH** es un sistema web monolítico basado en la arquitectura MVC, diseñado para centralizar y automatizar la organización de eventos en el Instituto Tecnológico de Chilpancingo.

## Características Principales

El sistema permite:
*   **Administrar** espacios y categorías.
*   **Agendar** eventos con validación estricta de fechas y prevención de traslapes en la agenda.
*   **Gestionar** inscripciones controlando el aforo mediante una lista de espera automatizada (FIFO).
*   **Registrar** la asistencia diaria a través de códigos QR (generados dinámicamente) o de forma manual.
*   **Notificar** automáticamente a los inscritos en caso de cancelaciones de eventos.
*   **Generar** reportes estadísticos con exportación a PDF y descarga de constancias.

## Tecnologías Utilizadas

*   **Backend:** Java 17, Spring Boot, Spring Data JPA
*   **Frontend:** Thymeleaf, Bootstrap 5
*   **Base de Datos:** MySQL
*   **Otros:** ZXing (Códigos QR), OpenPDF (Constancias), Docker

## ¿Cómo ejecutar el proyecto?

Si cuentas con Docker instalado, puedes levantar el proyecto y la base de datos con un solo comando:

```bash
docker-compose up --build
