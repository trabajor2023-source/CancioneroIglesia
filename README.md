# Cancionero Iglesia (Android)

Aplicativo cancionero para iglesias, coros y ministerios de alabanza, desarrollado en **Kotlin + Jetpack Compose + Material 3 + Room**. Funciona **100% sin conexión** y permite subir archivos de música (audio) y partituras/letras (PDF o texto) directamente desde el dispositivo.

## Funciones principales

- **Subir música y archivos desde el equipo** (`Subir canción`):
  - **Audio** (`MP3`, `M4A`, `WAV`, `OGG`, etc.): se copia al almacenamiento interno privado de la app para reproducirse offline aunque borres el original de Descargas.
  - **Partitura / letra en PDF**: visor offline integrado con cambio de páginas y zoom (`PdfRenderer`).
  - **Importación de letra** desde archivos `.txt` / `.cho` (ChordPro).
- **Acordes y transposición**:
  - Soporta formato **ChordPro** (`[G]Sublime [C]gracia`) y también líneas de acordes encima de la letra.
  - Botón para **mostrar/ocultar acordes**.
  - **Transposición de tono (`-` / `+`)**, incluyendo acordes con bajo (`G/B`), séptimas (`Dm7`, `G7`) y botón para volver al tono original.
  - Cambio rápido entre **Notación Americana (`C D E`)** y **Notación Latina (`Do Re Mi`)**.
- **Modo lectura / ensayo**:
  - Ajuste de tamaño de fuente (`A-` / `A+`), **auto-scroll**, **mantener pantalla encendida**, y reproductor de audio integrado con **velocidad (`0.75x`, `1x`, `1.25x`)**, **repetición en bucle** y retroceso de 5 segundos.
  - Tema **Claro cálido** y **Oscuro santuario** (ideal para iglesias con poca luz).
- **Búsqueda, categorías y repertorios**:
  - Filtro instantáneo por título, número, autor, fragmento de letra, categoría litúrgica (*Entrada, Perdón, Gloria, Salmo / Aleluya, Ofertorio, Santo, Comunión, Adoración, Alabanza, Mariana, Navidad, Salida*), favoritas, con audio y con PDF.
  - **Repertorios / listas de culto** (ej. *Misa Domingo 10am*) con orden editable y navegación *Anterior / Siguiente*.
- **Respaldo y exportación offline**:
  - **Respaldo completo (`.zip`)**: incluye todas las canciones, repertorios y los archivos de audio y PDF adjuntos para compartirlos con otros integrantes del coro.
  - **Respaldo ligero (`.json`)**: solo letras, acordes, metadatos y repertorios.
  - **Importación** de respaldos `.zip` o `.json`.
- **Catálogo inicial incluido**: 10 himnos y cantos litúrgicos tradicionales en dominio público listos desde el primer inicio.

## Descargar APK

Puedes descargar **`CancioneroIglesia.apk`** (`1.4 MB`, Android 8.0+ / `minSdk 26`) directamente aquí:

- [Descargar CancioneroIglesia.apk](https://github.com/trabajor2023-source/CancioneroIglesia/raw/main/releases/CancioneroIglesia.apk)

Al instalarlo en tu celular, acepta la opción de **instalar apps desconocidas** (el APK está firmado con el certificado de depuración para instalación directa).

Si compilas localmente:
- APK compacto (R8): `app/build/outputs/apk/release/app-release.apk`
- APK depuración: `app/build/outputs/apk/debug/app-debug.apk`

## Cómo compilar / abrir en Android Studio

1. Abre la carpeta `CancioneroIglesia` en **Android Studio** (requiere JDK 17+ y Android SDK 35).
2. Espera a que sincronice Gradle y ejecuta en un emulador o dispositivo físico (`minSdk 26`, Android 8.0+).
3. Desde línea de comandos:
   ```bash
   gradle testDebugUnitTest assembleDebug assembleRelease
   ```
