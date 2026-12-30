# CancioneroMX (Android)

Aplicativo cancionero para iglesias, coros y ministerios de alabanza, desarrollado en **Kotlin + Jetpack Compose + Material 3 + Firebase** (`Auth`, `Cloud Firestore` y `Storage`).

Funciona **con internet en tiempo real** para que todos los usuarios vean desde sus propios teléfonos las canciones, acordes, pistas **MP3** y partituras PDF que suba el administrador.

## Funciones principales

- **Inicio de sesión y roles** (`Firebase Authentication` + `Firestore`):
  - **Administrador (`ADMIN`)**: puede subir, editar y eliminar canciones (con su **pista MP3** y partitura PDF) y gestionar repertorios.
  - **Usuario (`USER`)**: solo lectura; puede buscar y abrir canciones, ver letra y acordes, cambiar de tono, ver PDF, reproducir la pista MP3 de cada canción y seguir repertorios.
- **3 apartados principales**:
  1. **Cancionero**: buscador rápido + filtro **Todas**, lista numerada sincronizada en vivo.
  2. **Repertorios**: listas ordenadas para misas, cultos o ensayos con navegación *Anterior / Siguiente*.
  3. **Perfil**: muestra **Nombre**, **Correo**, **Rol**, **Versión del app (`v1.1.0`)**, preferencias de tema/notación y **Cerrar sesión**.
- **Pistas de audio (solo `.mp3`)**:
  - Al subir una canción, el administrador adjunta su archivo **`.mp3`** (validación estricta de formato MP3).
  - La pista se almacena en Firebase Storage y cualquier usuario la reproduce en streaming desde el teléfono con barra de progreso, velocidad (`0.75x`, `1x`, `1.25x`), repetición y retroceso de 5 segundos.
- **Acordes y transposición**:
  - Soporta formato **ChordPro** (`[G]Sublime [C]gracia`) y líneas de acordes sobre la letra.
  - Mostrar/ocultar acordes, transponer **- / + semitonos** y alternar entre **Americana (`C D E`)** y **Latina (`Do Re Mi`)**.

## Cómo conectar tu proyecto de Firebase

1. Entra a [Firebase Console](https://console.firebase.google.com/) y crea un proyecto gratuito.
2. Agrega una app **Android** con este nombre de paquete exacto:
   ```
   com.iglesia.cancionero
   ```
3. Descarga **`google-services.json`** y colócalo en `app/google-services.json` (luego recompila el APK).
4. Activa estos 3 servicios en Firebase Console:
   - **Authentication → Sign-in method → Email/Password** (Habilitar).
   - **Cloud Firestore** (crear base de datos y pegar las reglas de [`firebase/firestore.rules`](firebase/firestore.rules)).
   - **Firebase Storage** (crear bucket y pegar las reglas de [`firebase/storage.rules`](firebase/storage.rules)).
5. **Cómo nombrar un Administrador (`ADMIN`)**:
   - Crea tu cuenta desde la app (o desde Firebase Authentication).
   - En **Firestore → colección `users` → tu documento**, cambia el campo `role` de `"USER"` a **`"ADMIN"`**.

## Descargar APK

Puedes descargar **`CancioneroIglesia.apk`** (`CancioneroMX v1.1.0`, Android 8.0+ / `minSdk 26`) desde:

- [Descargar CancioneroIglesia.apk](https://github.com/trabajor2023-source/CancioneroIglesia/raw/main/releases/CancioneroIglesia.apk)

*(Nota: requiere haber agregado `app/google-services.json` y recompilado para conectarse a tu propio proyecto de Firebase.)*
