# Papu Gym — Guía Maestra y Reglas del Proyecto

Proyecto personal de tracking de entrenamiento en gimnasio (inspirado en Alpha Progression) diseñado como un **monorepo** con tres subproyectos independientes: un backend monolítico sencillo y dos frontends (Android + smartwatch Huawei).

---

## 1. Reglas de Comportamiento del Agente (OBLIGATORIAS)

- **Idioma:** Responde siempre en español.
- **Flujo de trabajo estricto:** Antes de crear, modificar o borrar archivos, aplica siempre el ciclo **Explorar → Planear → Esperar confirmación → Ejecutar**. No edites código sin aprobación explícita.
- **Cero alucinaciones:** Nunca inventes APIs, módulos del SDK, permisos, dependencias ni rutas de archivos. Si no estás seguro de si una API existe en HarmonyOS Lite Wearable o en el proyecto actual, dilo explícitamente o verifica primero los archivos reales del repositorio.
- **Calidad sin sobreingeniería:** Código limpio, modular, legible y con buenas prácticas de cada stack. Este es un proyecto de uso personal (1 usuario): **prohibido** meter microservicios, service discovery, colas de mensajes, arquitectura hexagonal excesiva o OAuth2/Keycloak complejo.
- **Alcance acotado:** Al trabajar en un subproyecto, no modifiques archivos de los otros subproyectos salvo que se indique explícitamente.

---

## 2. Estructura del Monorepo (`papu-gym/`)

| Carpeta | Estado | Stack | Rol |
| :--- | :--- | :--- | :--- |
| `papu-gym-watch/` | **Activo (spike HTTP 200 validado)** | HarmonyOS Lite Wearable (JS + HML + CSS, DevEco Studio) | Cliente ligero en Huawei Watch GT 5 para ejecutar la sesión en el gym (ver ejercicio/serie, ajustar peso/reps, marcar check, timer). |
| `papu-gym-api/` | Pendiente | Java 21 + Spring Boot 3 + Spring Data JPA + PostgreSQL + Flyway | Monolito REST único con lógica de negocio, persistencia y cálculo de métricas. |
| `papu-gym-android/` | Pendiente | Kotlin + Jetpack Compose + Retrofit + Room | Cliente principal en Samsung S25 FE para gestionar rutinas, historial, gráficas y entrenar con soporte offline-first. |

---

## 3. Reglas Críticas de `papu-gym-watch` (Huawei Watch GT 5 — ANTI-ALUCINACIONES)

Este subproyecto corre en **HarmonyOS Lite Wearable (LiteOS, Modelo FA)** sobre un **Huawei Watch GT 5** emparejado con un Samsung S25 FE vía Huawei Health. Ya se validó en hardware físico que el reloj puede hacer peticiones HTTPS reales (`HTTP 200`).

### Lo que ESTÁ PROHIBIDO usar aquí
- **NO** usar ArkTS, TypeScript (`.ets` / `.ts`) ni sintaxis del Modelo Stage.
- **NO** crear ni migrar a `module.json5` ni `app.json5`; este proyecto usa estrictamente el Modelo FA (`entry/src/main/config.json`).
- **NO** importar `@ohos.net.http`, `@kit.*`, `axios`, ni usar APIs de navegador (`window`, `document`, `fetch()` global, `localStorage`).
- **NO** agregar `reqPermissions` con `ohos.permission.INTERNET` en `entry/src/main/config.json`. **Comprobado en dispositivo físico:** agregar ese permiso provoca `Installation failed: 40. Invalid configuration file format` al instalar en el GT 5. `@system.fetch` funciona sin declarar ese permiso.
- **NO** cambiar `"compatibleSdkVersion"` en `papu-gym-watch/build-profile.json5` a `6.x` (provoca Error 40 en el reloj). Debe mantenerse en `"5.0.0(12)"`.
- **NO** borrar ni sobrescribir el bloque `signingConfigs` de `papu-gym-watch/build-profile.json5`.
- **NO** usar sintaxis JS moderna no soportada por el motor ligero (JerryScript) sin verificar compatibilidad (evitar `optional chaining` complejo, `async/await` nativo si falla al empaquetar, o dependencias npm pensadas para Node/Web). Preferir JS limpio y callbacks directos.

### Lo que SÍ se debe cumplir
- **Identidad del proyecto:**
  - `bundleName`: `com.momez.papugym.watch`
  - `deviceType`: `["liteWearable"]`
  - Estructura base: `entry/src/main/js/MainAbility/pages/<pantalla>/{<pantalla>.hml, <pantalla>.css, <pantalla>.js}`
- **Red:** Usar exclusivamente `import fetch from '@system.fetch';` sobre **HTTPS** (nunca HTTP en texto plano).
  - **Comprobado en dispositivo físico (GT 5):** `@system.fetch` enruta códigos HTTP distintos de `200` (por ejemplo `201 Created`) al callback `fail(data, 201)` en lugar de `success`, y puede no invocar `complete()` tras `fail()`. Por ello, todos los endpoints `/api/v1/watch/...` deben responder **`HTTP 200 OK`**, y el cliente del reloj debe liberar su estado de carga (`isLoading`/`isSaving`) tanto en `success` como en `fail`.
- **Límite estricto de payload:** `@system.fetch` tiene un tope de **6 KB** por petición/respuesta. Consumir solo endpoints dedicados `/api/v1/watch/...` con JSONs ultra compactos (objetivo `< 2 KB`).
- **UI/UX para reloj:** Pantalla circular (tema oscuro), controles grandes para usar en el gym, textos cortos sin desbordes y aprovechar componentes nativos compatibles con la corona giratoria (`list`, `slider`, `swiper`) cuando tenga sentido.

---

## 4. Reglas de `papu-gym-api` (Backend Monolítico Spring Boot)

- **Arquitectura:** Monolito REST sencillo en capas claras (`controller`, `service`, `repository`, `entity`, `dto`, `exception`). Sin microservicios.
- **Stack:** Java 21, Spring Boot 3.x, Maven, Spring Data JPA, PostgreSQL, Flyway (migraciones versionadas desde el inicio) y `docker-compose.yml` para entorno local.
- **Seguridad:** Proyecto de uso personal. Autenticación ligera sobre HTTPS mediante header `X-API-Key` (leído desde variable de entorno, nunca hardcodeado) o JWT simple si se requiere después.
- **Contrato de endpoints (dos familias en el mismo servicio):**
  - `/api/v1/...`: Endpoints completos para la app Android (gestión de planes, días, catálogo de ejercicios, historial detallado, estadísticas).
  - `/api/v1/watch/...`: Endpoints optimizados para el Watch GT 5 con DTOs mínimos (nombres cortos, sin metadatos innecesarios, respuestas siempre `< 2 KB`, y código de éxito **`HTTP 200 OK`** incluso en `POST` por compatibilidad con `@system.fetch`).
- **Reglas de dominio (referencia: Alpha Progression):**
  - **Separar plantilla de ejecución:** Distinguir claramente el plan teórico (`routine_plans`, `routine_days`, `routine_day_exercises`) del registro histórico real (`workout_sessions`, `workout_sets`).
  - **Pesos negativos obligatorios:** Los ejercicios asistidos (ej. *Assisted Pull-Ups*) registran contrapeso negativo (`-24.0 kg`, `-32.0 kg`). El campo `weight_kg` debe ser `DECIMAL(5,2)` permitiendo valores negativos, y el catálogo `exercises` debe incluir la bandera `is_assisted`.
  - **Series de calentamiento y descanso:** Soportar `is_warmup` en las series y `default_rest_seconds` (ej. `120`) por ejercicio en la rutina.
  - **Sin tablas redundantes:** El `10RM` / `1RM` estimado y el bloque de "sesión anterior" se calculan y consultan dinámicamente a partir de `workout_sessions` y `workout_sets`.

---

## 5. Reglas de `papu-gym-android` (App Samsung S25 FE)

- **Stack:** Kotlin, Jetpack Compose (Material 3, tema oscuro), Retrofit + OkHttp, Room (persistencia local para modo *offline-first* y sincronización cuando vuelva la señal en el gym), arquitectura MVVM limpia.
- **Flujo funcional base (MVP):**
  1. Vista principal con calendario semanal (indicadores de días entrenados), plan activo, número de semana y lista de días.
  2. Vista de detalle del día con lista de ejercicios, series/reps objetivo y botón **Start**.
  3. Vista de sesión activa con registro rápido de `KG` y `REPS` (selector rápido de incrementos + teclado numérico, soportando negativos), botón de check por serie, tarjeta de referencia de la sesión anterior y temporizador de descanso con botones `-` / `+` y vibración/notificación.

---

## 6. Seguridad e Higiene de Git

- **Nunca commitear secretos ni firmas:** Verificar que `.gitignore` excluya `*.p12`, `*.cer`, `*.p7b`, `*.csr`, `.env`, y credenciales locales.
- **Atención con `papu-gym-watch/