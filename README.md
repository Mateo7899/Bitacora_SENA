<p align="center">
  <img src="docs/icono.png" alt="Ícono de Bitácora SENA" width="120">
</p>

<h1 align="center">Bitácora SENA</h1>

<p align="center">
  <b>El cuaderno del docente: clases, seguimientos y observaciones, siempre a la mano.</b>
</p>

<p align="center">
  <img alt="Android" src="https://img.shields.io/badge/Android-3DDC84?logo=android&logoColor=white">
  <img alt="Kotlin" src="https://img.shields.io/badge/Kotlin-7F52FF?logo=kotlin&logoColor=white">
  <img alt="Room" src="https://img.shields.io/badge/Room-SQLite-003B57?logo=sqlite&logoColor=white">
  <img alt="Material Components" src="https://img.shields.io/badge/Material-Components-757575?logo=materialdesign&logoColor=white">
  <img alt="Estado" src="https://img.shields.io/badge/estado-en%20desarrollo-orange">
</p>

---

## 📖 ¿Qué es?

**Bitácora SENA** es una aplicación móvil para Android pensada para el **docente**. Le permite registrar en un solo lugar lo que pasa en sus clases: las clases dictadas, los seguimientos que hace a sus fichas y las **observaciones** (aquello que no se cumple o que falla), para no depender de papeles sueltos ni de mensajes perdidos.

Todo funciona **sin internet y sin crear cuentas**: los datos se guardan en el propio celular.

> Proyecto académico, desarrollado como práctica de Ingeniería de Sistemas. No es una aplicación oficial del SENA.

## ✨ Funciones

| Módulo | Qué permite |
|---|---|
| 🏠 **Inicio** | Resumen del día: clases de hoy, observaciones pendientes, accesos rápidos, clases recientes y pendientes por resolver. |
| 📚 **Clases** | Crear, editar y borrar clases con ficha, tema, fecha y descripción opcional. Una clase con observaciones o seguimientos no se puede borrar, y la app avisa cuántos tiene. |
| 📝 **Observaciones** | Documentar lo que falló o no se cumplió, con su clase, fecha, descripción y estado (**Pendiente** o **Resuelta**). El estado se cambia con un toque desde la lista. |
| 📈 **Seguimientos** | Registrar el seguimiento de una clase con su detalle y su estado (**Abierto** o **Cerrado**). |
| 🕘 **Historial** | Todo mezclado y ordenado por fecha, con filtros por **ficha** y por **rango de fechas**. |
| 👤 **Perfil** | Nombre y área o programa del docente. El saludo de Inicio se personaliza: *"Hola, profe …"*. |
| 💾 **Copia de seguridad** | Exportar todos los datos a un archivo e importarlos de nuevo, con validación antes de reemplazar nada. |

## 📱 Capturas

<!-- Pon tus capturas en docs/screenshots/ con estos nombres (usa solo datos de ejemplo inventados). -->

| Inicio | Clases | Observaciones | Historial |
|:---:|:---:|:---:|:---:|
| <img src="docs/screenshots/inicio.png" width="200"> | <img src="docs/screenshots/clases.png" width="200"> | <img src="docs/screenshots/observaciones.png" width="200"> | <img src="docs/screenshots/historial.png" width="200"> |

## 🛠️ Tecnologías

- **Lenguaje:** Kotlin
- **Interfaz:** vistas XML con Material Components, un `Fragment` por pantalla y barra de navegación inferior
- **Datos:** Room (SQLite) con migraciones entre versiones, `Flow` y corrutinas
- **Perfil del docente:** `SharedPreferences`
- **Diseño:** Figma
- **Compilación:** Android Gradle Plugin 9, Gradle y KSP

## 🧭 Estructura del proyecto

```text
app/src/main/java/.../
├── data/     # Entidades, DAOs, base de datos Room y repositorios
└── ui/       # Pantallas (Fragments) y MainActivity
AGENTS.md     # Reglas del proyecto para los agentes de IA
.opencode/    # Definición de los agentes (orquestador, programador, revisor)
```

## 🤖 Cómo se construyó

Este proyecto se desarrolló con un **equipo de agentes de IA** trabajando dentro de Android Studio con [OpenCode](https://opencode.ai), mientras una persona decidía y aprobaba cada paso:

| Agente | Rol |
|---|---|
| **Orquestador** | Planifica cada función, reparte el trabajo y reporta. No escribe código. |
| **Programador** | Implementa los cambios en el proyecto. |
| **Revisor** | Audita el trabajo en modo lectura, sin modificar archivos. |

Las reglas del proyecto viven en [`AGENTS.md`](AGENTS.md) y los agentes en `.opencode/agents/`. El flujo de cada función fue siempre el mismo:

**plan → aprobación → implementación → revisión → pruebas manuales → commit**

## 🚀 Ejecutar el proyecto

**Requisitos:** una versión reciente de Android Studio (compatible con Android Gradle Plugin 9) y un emulador o celular con Android.

```bash
git clone https://github.com/TU-USUARIO/BitcoraSENA.git
```

1. Abre la carpeta en Android Studio y espera a que termine la sincronización de Gradle.
2. Elige un emulador o conecta tu celular con la depuración USB activada.
3. Pulsa **Run ▶**.

## 📦 Instalar el APK

Si solo quieres probar la app, descarga el APK desde la sección [**Releases**](../../releases) y ábrelo en tu celular.

Android pedirá permiso para **instalar apps desconocidas** y Play Protect puede mostrar un aviso por ser una app sin publicar en la tienda. Es normal.

## 🔒 Datos y privacidad

- Todo se guarda **localmente** en el dispositivo, sin cuentas ni servidores.
- Los archivos de copia de seguridad contienen toda la información registrada. Guárdalos en un lugar seguro y no los compartas.
- Las capturas y pruebas del repositorio usan **datos de ejemplo inventados**.

## 🗺️ Ideas a futuro

- [ ] Modo oscuro
- [ ] Cifrar las copias de seguridad
- [ ] Pruebas automatizadas

## 👤 Autor

**Mateo** · Ingeniería de Sistemas · Universidad Autónoma de Bucaramanga (UNAB)
