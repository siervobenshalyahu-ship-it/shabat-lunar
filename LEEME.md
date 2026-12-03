# Shabat Lunar: cómo obtener el APK

1. Crea un repositorio nuevo en github.com.
2. Sube TODO el contenido de esta carpeta, incluida la carpeta oculta `.github`
   (si no se sube, usa "Add file > Create new file", escribe `.github/workflows/apk.yml` y pega su contenido).
3. Abre la pestaña **Actions** y espera a que "Crear APK" termine en verde.
4. Entra en esa ejecución y descarga **ShabatLunar-apk** (abajo, en Artifacts).
5. Descomprime, copia `app-debug.apk` al teléfono, ábrelo y permite instalar apps de origen desconocido.
6. Abre la app, acepta las notificaciones y pulsa "Probar la alarma ahora".

Requiere Android 8 o superior. Es un APK de prueba (debug): para instalar una versión
compilada después, puede que tengas que desinstalar la anterior.

## Reloj de sol
Muestra la sombra de una vara según la posición del sol en tu latitud y longitud.
Las 12 horas del día se reparten entre el amanecer y el atardecer. El norte está arriba.
