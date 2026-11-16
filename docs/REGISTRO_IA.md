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
| 3 | Lógica de negocio, servicios y reglas RN-01 a RN-06 (Apartado 3.3) | Antigravity (Gemini 3.8) | Desarrollar los servicios de dominio (`AuthService`, `TiendaService`, `BibliotecaService`, `AdminService`, `IaService`), blindando todas las reglas de negocio y tolerancia a fallos. | Se integró el control estricto de cupos de alquiler (RN-01), cómputo semanal y recargo por mora a 1,50 €/día (RN-02), revocación a los 3 días con sanción (RN-03), reasignación prioritaria FIFO (RN-04), canje de puntos (RN-05) y no duplicidad (RN-06). En `IaService` se implementó `HttpClient` asíncrono con timeout de 4s y un motor de fallback algorítmico local para garantizar disponibilidad total ante caídas de red o falta de API key (RNF-05). |
| 4 | Capa de presentación visual JavaFX y navegación (Apartados 3.2 y 3.3) | Antigravity (Gemini 3.8) | Diseñar vistas FXML (`login`, `tienda`, `biblioteca`, `admin`), controladores JavaFX, hoja de estilo CSS y gestor `ViewNavigator`. | Se aceptó la separación por capas donde los controladores delegan en los servicios. Se incorporaron modales interactivos para cálculo de semanas de alquiler, renderizado de semáforo visual por colores (RNF-06), botón de autocompletado con IA y accesos rápidos de prueba para facilitar la corrección y evaluación. |

---

*(Este registro se irá ampliando progresivamente en cada fase del desarrollo, documentando generación de código, refactorizaciones y optimizaciones).*
