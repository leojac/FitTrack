# FitTrack

App para llevar el registro de entrenamientos de dos (o más) personas desde **un mismo celular Android**. Todo se guarda en el propio teléfono, sin cuentas ni internet.

## Qué hace

- **Entrenar**: botón **+ Agregar** para sumar un ejercicio o cargar una rutina, eligiendo para quién. Cada ejercicio tiene series con repeticiones y peso distintos (7, 6, 5…), se puede marcar como terminado y se contrae para ver solo el que estás haciendo.
- **Cronómetro de descanso**: al terminar suena una alarma real (aunque el celular esté bloqueado) y muestra la cuenta regresiva en la notificación. Se puede pausar o detener.
- **Rutinas**: se arman una vez y se cargan cada día. El botón de crear rutina queda fijo arriba.
- **Historial y récords (PR)**: por día, con filtro por persona y búsqueda. Incluye 1RM estimado (Epley). Se puede compartir como CSV por WhatsApp u otra app.
- **Cálculo**: porcentaje de un peso, y conversión kg ↔ lb.
- **Configuración**: personas, mis ejercicios, volumen/vibración de la alarma, respaldo y limpieza de datos.
- **Respaldo**: *Compartir respaldo* envía un archivo con **todo el historial** o **solo un día**. Para restaurar, abre el archivo, copia el texto y pégalo en Configuración > Restaurar. Un respaldo completo reemplaza todo; el de un día se suma sin borrar nada.

## Instalar sin Android Studio

El APK ya compilado va en la carpeta [`apk/`](apk/) (`apk/FitTrack.apk`).

1. Pasa `FitTrack.apk` al celular (WhatsApp, Drive o cable USB).
2. Ábrelo y acepta "instalar apps de esta fuente".
3. Al abrir la app, permite las **Notificaciones**.

Si ya tenías una versión instalada, se actualiza encima y conserva los datos.

## Cómo funciona

- Es una app web de un solo archivo (`app/src/main/assets/index.html`: HTML + CSS + JS) dentro de un **WebView** de Android.
- Los datos viven en `localStorage` del WebView (clave `bitacora-entreno-v1`).
- La parte nativa (Java, `app/src/main/java/com/bitacora/entreno/`) hace lo que la web no puede:
  - `TimerBridge`, `TimerState`, `TimerReceiver`, `AlarmService`, `AlarmPlayer`: programan la alarma con `AlarmManager` y la hacen sonar en un servicio en primer plano.
  - `TimerNotifications`: notificación con la cuenta regresiva.
  - `FileBridge`: compartir archivos (CSV, respaldos) y guardar en Descargas.
  - `MainActivity`: carga el HTML con `WebViewAssetLoader`.

## Cómo levantar el proyecto

Requisitos: **Android Studio** (reciente) y un celular Android 8.0+ o un emulador.

1. Descomprime el zip y abre la carpeta `FitTrack` con **File > Open**.
2. Espera a que termine el **Gradle Sync**.
   - Si dice *Incompatible Gradle JVM*: **Settings > Build, Execution, Deployment > Build Tools > Gradle > Gradle JDK** y elige **jbr-21** o **17** (no 25).
   - Si dice *SDK location not found*: crea `local.properties` con `sdk.dir=C:/Users/TU_USUARIO/AppData/Local/Android/Sdk` (Windows) o abre Android Studio y deja que lo cree.
3. En el celular activa **Opciones de desarrollador > Depuración USB** (o empareja por Wi-Fi) y conéctalo. Debe aparecer en la barra superior.
4. Pulsa **Run ▶**.

### Generar el APK

**Build > Build Bundle(s) / APK(s) > Build APK(s)**. El archivo queda en `app/build/outputs/apk/debug/app-debug.apk`. Cópialo a `apk/` con el nombre `FitTrack.apk` (la carpeta `build/` está ignorada por Git y se borra al limpiar el proyecto, por eso no se guarda ahí).

## Si la alarma no suena

- Permite **Notificaciones** para FitTrack (Configuración de la app > Permitir notificaciones).
- Sube el **volumen de alarma** del celular (Ajustes > Sonido).
- Quita el ahorro de batería para FitTrack si el sistema la retrasa.

## Editar la app

Casi todo está en `app/src/main/assets/index.html`. Cambia ahí y vuelve a correr. Nombre visible: `app/src/main/res/values/strings.xml`.

## Datos técnicos

AGP 8.5.2, Gradle 8.7, compileSdk/targetSdk 34, minSdk 26, applicationId `com.bitacora.entreno`.
