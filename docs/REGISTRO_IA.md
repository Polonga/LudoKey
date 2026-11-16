# Registro de Uso de Inteligencia Artificial en la Implementación

> **Proyecto:** Game License Manager  
> **Autor:** Pablo Lozano  
> **Módulo:** Desarrollo de Aplicaciones con Inteligencia Artificial (DAIA) - Curso 2026/27  

Este documento registra de forma cronológica y crítica las intervenciones más significativas realizadas con asistentes de IA durante la fase de desarrollo, refactorización y optimización del software, demostrando un uso responsable, analítico y justificado.

---

## Tabla de Registro de Actividades

| Nº | Tarea | Herramienta IA | Objetivo | Resultado y decisión |
|:--:|:------|:--------------|:---------|:---------------------|
| 1 | Estructuración inicial y configuración de entorno (Apartado 3.1) | Antigravity (Gemini 3.8) | Configurar el esqueleto base del proyecto Java 21, `pom.xml` con JavaFX/HikariCP y perfil para VS Code. | La IA propuso la inclusión de HikariCP y soporte desacoplado para SQLite/MySQL. Se aceptó la propuesta adaptando las dependencias exactas y asegurando compatibilidad con Java 21 y VS Code (`launch.json`). |
| 2 | Persistencia, esquema DDL y DAOs con transacciones (Apartado 3.2) | Antigravity (Gemini 3.8) | Generar el esquema SQL normalizado (`schema.sql`, `data.sql`), entidades POJO y DAOs con JDBC puro y control transaccional explícito. | Se aceptó la estructura del modelo normalizado (8 tablas, incluyendo entidad satélite `alquiler_detalles` 1:1). Se mejoró la propuesta incorporando en `DatabaseConnection` conmutación resiliente automática a H2 embebido en modo MySQL si el servidor local está inactivo, garantizando portabilidad absoluta en la evaluación. |

---

*(Este registro se irá ampliando progresivamente en cada fase del desarrollo, documentando generación de código, refactorizaciones y optimizaciones).*
