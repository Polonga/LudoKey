# Game License Manager (Proyecto Integral II)

> **Autor:** Pablo Lozano  
> **Curso:** 2º DAM - DAIA (Curso 2026/27)  
> **Estado:** Fase II - Generación, Refactorización y Optimización  

---

## 1. Descripción del Proyecto

**Game License Manager** es una plataforma de escritorio desarrollada en Java para la gestión integral y distribución de licencias y claves digitales de videojuegos.

El sistema se basa en dos modalidades comerciales complementarias:
1. **Adquisición definitiva:** Compra tradicional de códigos digitales con asignación permanente al usuario a precio completo.
2. **Alquiler por licencia temporal:** Acceso a títulos por periodos tasados en semanas (p. ej., tarifas semanales de 5 €), con caducidad programada y revocación desatendida al vencer el plazo si no se abona renovación.

### Características destacadas:
* **Catálogo interactivo y Tienda:** Exploración visual con filtrado tradicional y búsqueda semántica en lenguaje natural mediante Inteligencia Artificial (API Google Gemini).
* **Área "Mi Biblioteca":** Gestión de títulos adquiridos, seguimiento de licencias temporales mediante indicadores de estado tipo semáforo (activo, vence hoy, suspendido) y gestión de prórrogas/reactivaciones.
* **Control de demoras y cortesía:** Periodo de gracia de hasta 3 días naturales tras el vencimiento con recargo diario de mora (1,50 €/día) antes de la revocación definitiva.
* **Cola de Reservas automatizada (FIFO):** Reasignación prioritaria de claves liberadas a los usuarios en lista de espera ante roturas de stock.
* **Panel de Administración:** Gestión de inventario de claves digitales, alta de videojuegos con autocompletado de fichas técnicas mediante IA (sinopsis, género, PEGI) y supervisión del almacén de códigos.

---

## 2. Tecnologías Utilizadas

* **Lenguaje:** Java 21 (LTS).
* **Interfaz Gráfica:** JavaFX 21 + Scene Builder (FXML y CSS).
* **Persistencia y BBDD:** MySQL 8.x con JDBC directo y pool de conexiones de alto rendimiento **HikariCP** (con fallback automático a **H2 embebido** en modo MySQL para ejecución local sin servidor).
* **Seguridad:** Cifrado unidireccional de contraseñas con **BCrypt** (jBCrypt).
* **Inteligencia Artificial:** API REST de Google Gemini vía `java.net.http.HttpClient` asíncrono con control de *timeout* (4s).
* **Gestión de Dependencias y Construcción:** Apache Maven.
* **Control de Versiones:** Git y GitHub.

---

## 3. Arquitectura del Sistema

La aplicación sigue una arquitectura limpia desacoplada en capas:

```
src/main/java/com/pablo/gamestore/
├── model/        # Entidades del dominio (Videojuego, ClaveDigital, Cliente, etc.)
├── dao/          # Capa de Acceso a Datos (Interfaces y repositorios JDBC)
├── service/      # Capa de Lógica de Negocio y Reglas (RN-01 a RN-06, llamadas IA)
├── controller/   # Controladores JavaFX vinculados a las vistas FXML
├── util/         # Configuración técnica (HikariCP, seguridad BCrypt, cliente HTTP)
└── App.java      # Punto de entrada JavaFX
```

---

## 4. Requisitos y Ejecución

### Prerrequisitos:
* **JDK 21** o superior instalado y configurado en el `PATH` (`JAVA_HOME`).
* **Maven 3.8+** (o ejecutar a través de VS Code / IntelliJ IDEA).
* Servidor **MySQL 8.x** activo (o utilizar la base de datos embebida H2 automática).

### Configuración de credenciales:
Copiar el archivo `.env.example` a `.env` y configurar las credenciales correspondientes:
```bash
cp .env.example .env
```

### Ejecución con Maven:
Para compilar y ejecutar la aplicación:
```bash
mvn clean compile
mvn javafx:run
```

### Ejecución en Visual Studio Code:
1. Abrir la carpeta raíz del proyecto en VS Code.
2. Asegurarse de tener instalado el *Extension Pack for Java*.
3. Acceder a la pestaña **Run and Debug** (`Ctrl + Shift + D`) y seleccionar **"Ejecutar Aplicación (JavaFX)"**.
