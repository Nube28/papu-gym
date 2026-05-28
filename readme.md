# Papu Gym

*La app de trackeo definitiva (aún en desarrollo).*

Papu Gym es una aplicación basada en una arquitectura de microservicios construida con Spring Boot 3 y Spring Cloud. Su objetivo es gestionar el entrenamiento de los usuarios, rutinas, historial y el catálogo de ejercicios de forma escalable.

##  Arquitectura
El proyecto está dividido en varios servicios independientes:
* **Config Server:** Centraliza las configuraciones (`.yml`) de todos los microservicios.
* **Eureka Discovery Server:** Registro y descubrimiento de los microservicios.
* **API Gateway:** Punto de entrada único para las peticiones del cliente.
* **Microservicios de Negocio:** (Ej. Usuarios, Rutinas/Entrenamiento, Catálogo de Ejercicios).

## Requisitos Previos
Para poder ejecutar este proyecto en tu máquina local, necesitas tener instalado:
* Java (JDK 17 o superior)
* Maven
* PostgreSQL
* (Opcional) Docker para levantar servicios adicionales como Zipkin o las bases de datos.

## Cómo ejecutar la aplicación (Paso a Paso)

Debido a la naturaleza de los microservicios, **el orden de ejecución es crítico**. No puedes simplemente correr los tests, necesitas iniciar las aplicaciones en tu IDE (como IntelliJ IDEA) o mediante la terminal (`mvn spring-boot:run`) en el siguiente orden:

1. **Bases de Datos:** Asegúrate de que PostgreSQL esté corriendo y las bases de datos (ahorita les digo como se llaman jeje) estén creadas.
2. **Config Server:** Inícialo primero para que el resto de los servicios sepan cómo configurarse.
3. **Eureka Server:** Inícialo y espera a que esté completamente levantado (puedes verificarlo entrando a `http://localhost:8761`).
4. **Microservicios de Negocio:** Arranca tus servicios (Usuarios, Entrenamiento, etc.). Deberías ver cómo se registran solos en el panel de Eureka.
5. **API Gateway:** Por último, arranca la puerta de enlace.