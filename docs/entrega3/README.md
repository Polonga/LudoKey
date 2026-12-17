# Proyecto Integral III: Pruebas y detección de errores

**LudoKey** · Pablo Lozano · DAIA · Curso 2026/27

Revisión de calidad de la aplicación desarrollada en las entregas 1 y 2: pruebas automatizadas, cobertura, depuración, análisis estático y auditoría de seguridad asistida por IA.

**Informe completo en PDF** (el mismo que se entrega en Classroom): [LudoKey - Proyecto III Pruebas - Pablo Lozano Becerra.pdf](LudoKey%20-%20Proyecto%20III%20Pruebas%20-%20Pablo%20Lozano%20Becerra.pdf)

## Resumen

| Indicador | Antes (entrega 2) | Después (entrega 3) |
|---|---|---|
| Métodos de prueba | 30 | **126** (199 ejecuciones con las parametrizadas) |
| Pruebas con Mockito | 0 | 5 clases, 83 ejecuciones |
| Pruebas de integración (H2 en memoria) | 1 clase | 2 clases, 28 ejecuciones |
| Cobertura de líneas del código de lógica (sin interfaz JavaFX) | 70,8 % | **85,5 %** |
| Cobertura de ramas del código de lógica | 50,2 % | **70,7 %** |
| Avisos de SpotBugs + FindSecBugs | 90 | **0** (12 avisos de 6 tipos corregidos en el código; el resto, falsos positivos justificados uno a uno) |
| Defectos funcionales encontrados y corregidos | — | 2 (D-01 PEGI, D-02 comodines del buscador) |
| Errores introducidos a propósito que detectan las pruebas | — | 6 de 6 |
| Hallazgos de seguridad confirmados y corregidos | — | 8 de 12 (los otros 4 se documentan como riesgo aceptado) |

## Documentos

1. [Estrategia y casos de prueba](01-estrategia-de-pruebas.md) (Bloque 1)
2. [Pruebas automatizadas y cobertura con JaCoCo](02-pruebas-y-cobertura.md) (Bloque 2, entregables 2 y 3)
3. [Calidad y depuración: defectos y análisis estático](03-calidad-y-depuracion.md) (Bloque 3, entregable 4)
4. [Auditoría de seguridad asistida por IA](04-auditoria-de-seguridad.md) (Bloque 4, entregable 5)
5. [Registro de uso de IA](05-registro-uso-ia.md) (entregable 6)

Para ejecutar la aplicación y las pruebas, consulta el [README principal](../../README.md#pruebas-automatizadas-entrega-3).
