<p align="center">
  <img src="docs/banner.png" alt="OtamaTab: tablaturas de guitarra y Guitar Pro convertidas en tabs para Otamatone">
</p>

App Android que convierte tablaturas de guitarra y archivos de **Guitar Pro** en tabs para **Otamatone**: cada nota pasa a ser una marca numerada en el tallo, ya calibrada para tu instrumento. Escuchas cómo suena, practicas por partes y la app te sigue con el micrófono mientras tocas.

Funciona **100% dentro del teléfono**: sin servidor, sin cuentas y sin internet. Las tabs, el tempo y la calibración se guardan en el dispositivo.

> **Estado:** todas las funciones principales andan y están probadas en el emulador. Falta probar el sonido y el seguimiento con micrófono en un celular real con un Otamatone de verdad.

## Capturas

<!-- Sin tabla: en una tabla GitHub ajusta cada columna al texto y las imágenes quedan de distinto tamaño. -->
<p align="center">
  <img src="docs/capturas/tab.png" width="210" alt="Pantalla Tab: la tab para Otamatone en filas con las secciones Verso, Coro y Final, la marca 5 resaltada mientras suena, y los controles de tempo, bucle, metrónomo, melodía, velocidad y Tocar yo">
  <img src="docs/capturas/importar.png" width="210" alt="Importar un Guitar Pro: elegir el instrumento (Lead, Rhythm, Bass, Keyboard) y si en los acordes se toca la nota aguda o la grave">
  <img src="docs/capturas/tocar-yo.png" width="210" alt="Tocar yo: la tab espera la marca 3 (Mi5), resaltada en la sección Verso, con el botón Parar">
  <img src="docs/capturas/compartir.png" width="210" alt="Compartir: el menú de Android con el texto de la tab, sus marcas y la tab para Otamatone por secciones">
</p>
<p align="center">
  <img src="docs/capturas/mis-tabs.png" width="210" alt="Mis tabs: buscador, orden Recientes o A–Z y tres tabs guardadas con sus marcas, rango y tempo">
  <img src="docs/capturas/afinador.png" width="210" alt="Afinador: marcas 1 a 6 arriba, objetivo Do5 en la marca 1 y el medidor de grave a agudo">
  <img src="docs/capturas/calibrar.png" width="210" alt="Calibrar: el tallo con las marcas de arriba y abajo, la nota que se oye y los ajustes de nota grave y aguda">
</p>
<p align="center">
  <img src="docs/capturas/modo-practica.png" width="700" alt="Modo práctica en horizontal: la parte Coro sonando con la marca 4 resaltada en el tallo y en la tab, Tocar yo arriba, y abajo tempo, bucle, metrónomo, melodía y velocidad">
</p>

- **Tab:** pegas o importas la tablatura y aparece la tab para Otamatone, con las marcas del tallo, la nota que suena resaltada y la vista en filas o en una sola línea.
- **Compartir:** manda la tab como texto por cualquier app (WhatsApp, correo, Drive…), con las marcas, la tab para Otamatone y la de guitarra para pegarla en OtamaTab.
- **Mis tabs:** buscador por nombre, orden por recientes o alfabético, y en cada tarjeta las marcas, el rango y el tempo.
- **Afinador y Calibrar:** escuchan el Otamatone por el micrófono para afinarlo y para medir dónde cae cada nota en tu tallo.
- **Modo práctica:** pantalla horizontal con el tallo acostado, una parte a la vez y los controles a mano.
- **Interfaz:** Material 3 con colores y caras de Otamatone, fuentes redondeadas Nunito y Zen Maru Gothic incluidas en la app.

## Funciones

**Ya funcionan:**

- **Convertir tablaturas** escritas a mano o pegadas: `cuerda + traste` (`e3`, `B1`…), `-` alarga la nota, `.` es silencio y `|` separa compases. Las líneas con `#` marcan secciones y las con `//` son comentarios.
- **Importar Guitar Pro** 3, 4, 5, 6 (`.gpx`) y 7/8 (`.gp`): eliges el instrumento, la voz y si en los acordes se toca la nota aguda o la grave. Se respetan la afinación de cada pista, la cejilla y el tempo real de la canción, y las secciones del archivo pasan a ser partes. Las baterías se descartan solas.
- **Calibración:** la app mide con el micrófono qué nota da cada marca de tu tallo, y la tab se arma con esas marcas.
- **Escuchar** con un sonido parecido al Otamatone, con su "boca" que se abre, deslizamiento entre notas y vibrato. La nota que suena se resalta en la tab y en el tallo, y la tab avanza sola.
- **Practicar por partes:** partes de 4 compases o por sección, bucle, velocidad 50/75/100%, tempo ajustable, cuenta de entrada, metrónomo y opción de silenciar la melodía para tocar encima.
- **Tocar yo:** la tab espera a que toques cada nota en el Otamatone y avanza cuando la oye.
- **Transponer** de a un semitono desde la pantalla.
- **Guardar** tabs con su tempo, buscarlas y ordenarlas.
- **Compartir** la tab como texto (incluye la guitarra, así quien la recibe puede pegarla en la app) o **exportarla** a un `.txt`.
- **Canciones largas:** la tab solo dibuja lo que se ve y el audio se envía de a poco, así que temas de cientos de compases siguen fluidos.

**Próximos pasos:**

- Probar el sonido y "Tocar yo" en un celular real.
- Compartir directo desde Mis tabs.
- Recuperar el tempo al pegar una tab compartida.

## Privacidad

- El micrófono solo se usa en Afinador, Calibrar y Tocar yo, y el audio se analiza al momento: nunca se graba ni sale del teléfono.
- La app no pide permiso de internet.
- Los archivos de Guitar Pro se leen con el selector de archivos de Android: la app solo ve el archivo que eliges.

## Tecnología

| Pieza | Elección |
|---|---|
| Lenguaje e interfaz | Kotlin + Jetpack Compose (Material 3) |
| Lector de Guitar Pro | Propio en Kotlin, sin dependencias: binario GP3–5, sistema de archivos comprimido de GP6 y `score.gpif` de GP7/8 |
| Sonido | Sintetizador propio (onda de pulso con filtro de estado variable) sobre `AudioTrack` en streaming |
| Detección de nota | Micrófono con `AudioRecord` y detector de tono propio |
| Almacenamiento | `SharedPreferences` (tabs, tempos, fechas y calibración) |
| Android mínimo | 8.0 (API 26) |

## Instalar

Requiere Android 8.0 o superior.

1. Descarga el `.apk` de [la última versión](https://github.com/Jose94D/OtamaTab/releases/latest), o compílalo (ver **Compilar**) y cópialo al teléfono.
2. Ábrelo. La primera vez Android pide permitir "instalar apps desconocidas" para la app de archivos: acéptalo y vuelve atrás.
3. Presiona **Instalar**. Al abrir OtamaTab, calibra tu Otamatone en **Calibrar** antes de la primera tab.

Para actualizar, instala el `.apk` nuevo encima del anterior: las tabs y la calibración se conservan.

## Compilar

Requisitos: Android Studio reciente (incluye el JDK 17 y el SDK de Android con la API 37).

**Desde Android Studio:** *File → Open*, elige la carpeta del proyecto y presiona ▶ (Run).

**Desde la terminal:**

```bash
./gradlew assembleDebug
```

El APK queda en `app/build/outputs/apk/debug/app-debug.apk`. Las pruebas se corren con `./gradlew test`.

## Estructura

```
app/src/main/java/com/otamatab/
├── MainActivity.kt          Punto de entrada, navegación, almacenamiento, audio y micrófono
├── Screens.kt               Pantallas: Tab, Mis tabs, Afinador y Calibrar
├── Otamatone.kt             Lector de tablaturas, conversión a marcas, partes, sintetizador, seguimiento, compartir y transponer
├── GuitarPro.kt             Lector de Guitar Pro 3 a 8
├── Art.kt                   Dibujo del Otamatone: caras, tallo y marcas
└── Style.kt                 Colores, fuentes y componentes de la interfaz
app/src/main/assets/licenses/  Licencias de las fuentes (OFL)
app/src/test/
├── java/com/otamatab/       Pruebas del conversor y del lector de Guitar Pro (23)
└── resources/gp/            Archivos de Guitar Pro de prueba (ver SOURCES.txt)
docs/
├── banner.png               Banner de este README
├── herramientas/banner.py   Script que dibuja el banner (Python + Pillow)
└── capturas/                Imágenes de este README
```

## Nota de uso

App personal sin relación con Maywa Denki ni con los fabricantes del Otamatone. Las canciones con derechos de autor no vienen incluidas: cada quien importa las tablaturas que tiene. Los archivos de prueba de Guitar Pro provienen de los datos de prueba de alphaTab, y las fuentes Nunito y Zen Maru Gothic se distribuyen bajo la SIL Open Font License.
