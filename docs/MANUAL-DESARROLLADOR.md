# Manual del desarrollador

**OtamaTab** · tablaturas de guitarra y Guitar Pro convertidas en tabs para Otamatone
Versión del documento: diciembre de 2026 · app 0.5.0 · Kotlin + Jetpack Compose · Android 8.0+ (API 26)

Este manual explica cómo está construida la app, por qué se tomaron sus decisiones técnicas y cómo trabajar en ella con seguridad: compilarla, entender sus flujos, probarla, publicarla y extenderla. Complementa al [README](../README.md), que presenta el producto, y al [Manual de usuario](MANUAL-USUARIO.md), que explica cómo se usa.

---

## Contenido

1. [Resumen del sistema](#1-resumen-del-sistema)
2. [Arquitectura](#2-arquitectura)
3. [Stack técnico](#3-stack-técnico)
4. [Puesta en marcha](#4-puesta-en-marcha)
5. [Estructura del código](#5-estructura-del-código)
6. [Formato de la tablatura](#6-formato-de-la-tablatura)
7. [Flujos principales](#7-flujos-principales)
8. [Lector de Guitar Pro](#8-lector-de-guitar-pro)
9. [Audio](#9-audio)
10. [Datos guardados](#10-datos-guardados)
11. [Interfaz](#11-interfaz)
12. [Pruebas](#12-pruebas)
13. [Publicar una versión](#13-publicar-una-versión)
14. [Guías de extensión](#14-guías-de-extensión)
15. [Convenciones](#15-convenciones)
16. [Decisiones técnicas](#16-decisiones-técnicas)
17. [Limitaciones conocidas y hoja de ruta](#17-limitaciones-conocidas-y-hoja-de-ruta)
18. [Solución de problemas](#18-solución-de-problemas)

---

## 1. Resumen del sistema

OtamaTab toma una melodía escrita para guitarra (a mano o desde un archivo de Guitar Pro) y la convierte en una **tab para Otamatone**: cada nota distinta de la melodía pasa a ser una marca numerada en el tallo, ordenadas de grave a aguda. Con eso ofrece:

- **Tab:** la conversión, las marcas del tallo, la tab numerada, partes para practicar, reproducción con un sonido parecido al Otamatone, metrónomo, cuenta de entrada, transponer, compartir y exportar.
- **Tocar yo:** la tab espera a que el usuario toque cada nota y avanza cuando la oye por el micrófono.
- **Mis tabs:** tabs guardadas con su tempo, con buscador y orden.
- **Afinador y Calibrar:** escuchan el Otamatone para pegar las marcas en el lugar correcto y para medir el rango real del instrumento.

Todo ocurre **dentro del teléfono**: no hay servidor ni cuentas. El micrófono se analiza al momento sin grabarse. Internet solo se usa para buscar una versión nueva en GitHub (ver 7.9).

## 2. Arquitectura

### 2.1 Vista general

```text
            ┌──────────────── MainActivity (una sola Activity) ────────────────┐
            │  App(): estado global + navegación por pestañas (Screen)        │
            │                                                                 │
 Usuario ──►│  Screens.kt   TabScreen · MisTabsScreen · AfinadorScreen ·      │
            │               CalibrarScreen        (Jetpack Compose)           │
            │      │                 │                     │                  │
            │      ▼                 ▼                     ▼                  │
            │  Otamatone.kt     GuitarPro.kt       rememberPitch()            │
            │  parse/convert    GP3–5, GP6, GP7/8  AudioRecord → detectPitch  │
            │  parts/timeline                                                 │
            │  synth/withClicks ──► play() ──► AudioTrack (streaming)         │
            │                                                                 │
            │  Store ──► SharedPreferences "otamatab" (tabs, tempos, rango)   │
            └─────────────────────────────────────────────────────────────────┘
```

### 2.2 Capas y responsabilidades

| Capa | Archivo | Qué hace | Depende de Android |
|---|---|---|---|
| Dominio | `Otamatone.kt` | Leer la tab, convertir a marcas, partes, línea de tiempo, sintetizador, clics, seguimiento de notas, detector de tono, compartir y transponer | No |
| Importación | `GuitarPro.kt` | Leer archivos de Guitar Pro 3 a 8 y escribirlos como tab de texto | No (solo `javax.xml` y `java.util.zip`) |
| Plataforma | `MainActivity.kt` | Activity, `Store`, estado global, permiso y lectura del micrófono, reproducción con `AudioTrack` | Sí |
| Pantallas | `Screens.kt` | Las cinco pantallas, diálogos y el modo práctica | Sí (Compose) |
| Dibujo | `Art.kt`, `Style.kt` | Caras y tallo del Otamatone, colores, fuentes, botones e íconos | Sí (Compose) |

### 2.3 Principios de diseño

- **El dominio no conoce Android.** `Otamatone` y `GuitarPro` son Kotlin puro: se prueban con JUnit en la JVM, sin emulador.
- **El texto es la fuente de verdad.** Todo (importar, transponer, compartir) termina en texto de tab. La pantalla vuelve a convertir el texto cada vez que cambia, así que no hay un segundo modelo que se desincronice.
- **Sin dependencias extra.** Solo AndroidX Activity Compose y Material 3. El lector de Guitar Pro, el sintetizador y el detector de tono son propios.
- **Lo mínimo que funcione.** Los límites conocidos se anotan en el código con comentarios `shortcut:` (ver [15. Convenciones](#15-convenciones)).

## 3. Stack técnico

| Pieza | Elección |
|---|---|
| Lenguaje | Kotlin, JDK 17 |
| Interfaz | Jetpack Compose, Material 3 (BOM 2026.09.00), `activity-compose` 1.13.0 |
| Compilación | Gradle con AGP 9.4.1, `compileSdk`/`targetSdk` 37, `minSdk` 26 |
| Optimización | R8 (`isMinifyEnabled`, `isShrinkResources`) en la versión release |
| Persistencia | `SharedPreferences` con JSON (`org.json`) |
| Audio | `AudioTrack` en modo streaming (salida) y `AudioRecord` (micrófono), 44 100 Hz mono 16 bits |
| Pruebas | JUnit 4 |
| Fuentes | Nunito y Zen Maru Gothic, incluidas en la app (licencia OFL) |

## 4. Puesta en marcha

### 4.1 Requisitos

- Android Studio reciente, que incluye el JDK 17 y el SDK de Android. Hace falta la API 37 instalada.
- Para probar en un teléfono: Android 8.0 o superior con la depuración USB activada.

### 4.2 Abrir y compilar

**Desde Android Studio:** *File → Open*, elige la carpeta del proyecto y presiona ▶ (Run).

**Desde la terminal** (en Windows usa `gradlew.bat`):

```bash
./gradlew assembleDebug        # APK de prueba: app/build/outputs/apk/debug/app-debug.apk
./gradlew assembleRelease      # APK optimizado: app/build/outputs/apk/release/app-release.apk
./gradlew testDebugUnitTest    # pruebas
```

Android Studio crea `local.properties` con la ruta del SDK. Ese archivo es personal y está en `.gitignore`.

### 4.3 Probar en el emulador

Cualquier emulador con API 26 o superior sirve. Algunas recetas útiles con `adb`:

```bash
adb install -r app/build/outputs/apk/debug/app-debug.apk
adb shell pm grant com.otamatab android.permission.RECORD_AUDIO   # dar el micrófono sin el diálogo
adb push app/src/test/resources/gp/serenade.gpx /sdcard/Download/  # un Guitar Pro para importar
```

Para cargar tabs de prueba sin escribirlas, en la versión **debug** se puede reemplazar el archivo de preferencias:

```bash
adb push otamatab.xml /data/local/tmp/
adb shell "run-as com.otamatab sh -c 'mkdir -p shared_prefs && cp /data/local/tmp/otamatab.xml shared_prefs/otamatab.xml'"
```

El formato del archivo está en [10. Datos guardados](#10-datos-guardados). `run-as` no funciona con la versión release.

> El micrófono del emulador no recibe sonido real: Afinador, Calibrar y Tocar yo se pueden abrir pero no detectan notas. Pruébalos en un teléfono con un Otamatone.

## 5. Estructura del código

```
app/src/main/java/com/otamatab/
├── MainActivity.kt   Activity, Store (preferencias), App() con la navegación, rememberMic(),
│                     rememberPitch() y play()
├── Screens.kt        Menu, TabScreen (con el modo práctica y los diálogos), MisTabsScreen,
│                     AfinadorScreen, CalibrarScreen y AcercaScreen
├── Otamatone.kt      object Otamatone: tr() (textos en dos idiomas) y object Otamatone: parse,
│                     convert, parts, measures, rows, timeline, synth, withClicks,
│                     Follow, detectPitch, shareText, transpose
├── GuitarPro.kt      object GuitarPro: read() y los lectores GP3–5, GP6 (.gpx) y GP7/8 (.gp)
├── PlayOrder.kt      object PlayOrder: orden de repeticiones y saltos (de alphaTab, MPL-2.0)
├── Stem.kt           object Stem: plantilla del tallo en PDF (PdfDocument) que se manda a imprimir (PrintManager)
├── Update.kt         object Update (newer, notes, check, download, install) y los diálogos UpdateCheck y UpdateDialog
├── Intro.kt          Animación de apertura (Intro)
├── Art.kt            Face (caras), tallo, StemMarks (vertical), StemLine y StemStrip (horizontales), MeasureView (un compás), MarkDot,
│                     CalibStem y Gauge (medidor del afinador)
└── Style.kt          Colores de los dos temas, colores de las marcas, fuentes, fondo de puntos, toyCard, ToyButton,
                      íconos SVG y encabezado
app/src/main/res/font/       Nunito y Zen Maru Gothic
app/src/main/assets/licenses Licencias de las fuentes
app/src/test/java/com/otamatab/
├── OtamatoneTest.kt  Conversión, partes, seguimiento, sintetizador, clics, compartir y transponer
├── GuitarProTest.kt  Los tres formatos, voces, acordes, tempo, secciones y cejilla
└── UpdateTest.kt     Comparación de versiones, novedades del release y "Más tarde"
app/src/test/resources/gp/   Archivos de Guitar Pro de prueba (origen en SOURCES.txt)
docs/                        Manuales, banner, capturas y el script del banner
```

## 6. Formato de la tablatura

La tab de texto es lo que el usuario escribe, lo que produce el importador y lo que se guarda y comparte. Se separa por espacios:

| Elemento | Ejemplo | Significado |
|---|---|---|
| Nota | `e0`, `B3`, `G12` | Cuerda + traste. Cuerdas en afinación estándar: `E` (Mi2, MIDI 40), `A` 45, `D` 50, `G` 55, `B` 59, `e` 64 |
| Adornos | `G7h`, `G7/`, `G7b~` | Letras de `Otamatone.FX` pegadas a la nota (`Tok.Note.fx`): `h` ligada, `/` desliza a la siguiente, `b` estirón, `~` vibrato, `o` abrir la boca (lo pone el usuario manteniendo pulsada una nota: `Otamatone.toggleFx`). Las versiones hasta la 0.3.1 no las entienden |
| Mantener | `-` o `---` | Alarga la nota anterior un tiempo por cada guion |
| Silencio | `.` o `...` | Un tiempo de silencio por cada punto |
| Compás | `\|` | Separa compases |
| Sección | `# Coro` | Línea completa: empieza una sección con nombre, que se vuelve una parte |
| Comentario | `// texto` | Línea completa que se ignora (la usa el texto de Compartir) |
| Número de compás | `// compás 18`, `// bar 18` | El compás que sigue lleva ese número (`Tok.At`): la tab empieza más tarde, o una repetición vuelve atrás. Es un comentario, así las versiones anteriores abren la tab igual |

Al pegar o escribir, `Otamatone.fromSixLines` cambia los bloques de seis líneas (`e|--0--3--|`, la cuerda aguda arriba) por este formato: en un acorde gana la cuerda más aguda; la duración de cada nota sale de la distancia hasta la siguiente, dividida por la distancia más común (entre 1 y 8 casilleros); `|` en cuatro o más cuerdas es un compás; `h`/`p`, `/`/`\`/`s`, `b` y `~`/`v` después del traste son adornos; `[Coro]` pasa a `# Coro`; lo demás que no sea tab de la app se borra. `MainActivity` lo aplica con `Otamatone.edited` solo cuando entran 30 caracteres o más de una vez, como al pegar: escrita a mano, la tab se convertiría a medio escribir.

Un salto de línea también cierra un compás. Cualquier otra palabra produce el error *No entiendo "…"*. Cada "tiempo" de la tab es un casillero (slot); cuántos casilleros forman un pulso lo dice `perBeat` (ver [9.1](#91-tempo)).

## 7. Flujos principales

### 7.1 Conversión (`Otamatone.convert`)

1. `parse` convierte el texto en tokens (`Note(midi)`, `Hold`, `Rest`, `Bar`, `Newline`, `Section`).
2. Se mueve toda la melodía por **octavas completas** para que su centro quede en el centro del rango calibrado (`low`–`high`, por defecto el de Mid). Si así no cabe pero el rango alcanza, se corre los semitonos mínimos para que entre; `Result.key` dice cuántos y la pantalla lo avisa.
3. Las marcas son las notas distintas, ordenadas de grave a aguda: la marca 1 es la más grave.
4. La tab numerada reemplaza cada nota por el número de su marca.
5. `fits` es falso si alguna nota queda fuera del rango calibrado; la pantalla muestra un aviso.

**Interruptor (`Setting`).** Low (34–60), Mid (56–83) y High (82–106) son las notas que alcanzan tanto el Standard como el Deluxe según [estas mediciones](https://www.lesswrong.com/posts/WahFJkcXZBM936rLh), hechas con una unidad de cada modelo; cada uno llega un poco más lejos. `bestSetting` elige la posición donde quedan menos semitonos fuera y, a igualdad, prefiere Mid, o Low si el centro de la canción está bajo Do3 (MIDI 48).

`App()` vuelve a convertir cada vez que cambia el texto o el rango, con `remember(text, low, high)`.

### 7.2 Partes (`Otamatone.parts`)

- Si la tab tiene líneas `# Sección`, cada sección es una parte. Los compases antes de la primera forman "Inicio". Una sección de más de `maxBars` (8) compases se corta en trozos parejos con número: 9 compases dan "Coro 1" (5) y "Coro 2" (4), no 8 + 1.
- Si no, se agrupan de a 4 compases con etiquetas "c. 1–4", "c. 5–8"… Un salto de numeración empieza un grupo nuevo, y una parte igual a otra (misma etiqueta y mismas notas) se lista una vez.
- La parte elegida se reproduce sola; "Todo" reproduce la tab completa. `Otamatone.bars` cuenta los compases (sin las secciones) para el resumen de la tarjeta.

**Compases en pantalla.** `measures` convierte los tokens en `Measure` (número, sección, casilleros y notas con su posición y largo). Una nota que sigue desde el compás anterior queda con `held`, y un compás de más de 8 pulsos, como el de una tab escrita sin `|`, se corta cada 8. `rows` los reparte en renglones: de a dos si caben, los silenciosos seguidos en uno solo y cada sección en un renglón nuevo. La vista Línea usa la misma función con un compás por elemento.

### 7.3 Reproducción (`play`)

1. `timeline` reduce los tokens a pares (nota o silencio, casilleros). `timelineFrom` hace lo mismo desde la nota elegida, y si cae a mitad de un pulso agrega antes el silencio que falta.
2. `synth` genera el audio de la melodía; sin "Melodía" se usa silencio del mismo largo.
3. `withClicks` antepone la cuenta de entrada (4 pulsos, solo la primera vez; en bucle no se repite) y, con "Metrónomo", un clic en cada pulso.
4. `AudioTrack` recibe el audio en pedazos. Cada 25 ms se lee `playbackHeadPosition`, de donde salen `onCount` (4, 3, 2, 1) y `onBeat` (el casillero que suena).
5. La pantalla convierte el casillero en la nota resaltada con un arreglo precalculado (`soundAt`) y desplaza la lista hasta ella.

La velocidad (50/75/100%) multiplica el BPM antes de llamar a `play`.

### 7.4 Tocar yo (`Otamatone.Follow`)

- `rememberPitch` lee el micrófono en bloques de 4 096 muestras (~93 ms) y entrega la frecuencia, o `null` si hay silencio.
- `Follow.hear` avanza a la siguiente nota cuando oye la esperada **2 veces seguidas** a menos de **0,6 semitonos**.
- Si la siguiente nota es igual a la anterior, primero exige una pausa (silencio u otra nota), para que una nota larga no cuente doble.

### 7.5 Afinador y Calibrar

- **Detector de tono (`detectPitch`):** variante de YIN. Ignora señales débiles (RMS < 0,01) y busca entre 50 y 4 500 Hz (de Low a High) con interpolación parabólica.
- **Afinador:** elige la marca más cercana a lo que oye (o la que toque el usuario) y muestra la desviación en cents. Dentro de ±15 cents cuenta como afinado y la cara sonríe.
- **Calibrar:** el usuario toca la nota más grave y la más aguda de su Otamatone y presiona "Usar" en cada una; hay un rango por posición del interruptor y "Guardar" guarda los tres. "De fábrica" vuelve al rango aproximado de la posición elegida.

### 7.6 Transponer (`Otamatone.transpose`)

Sube o baja cada nota del **texto** un semitono y la reescribe en la cuerda más aguda que puede tocarla. Como cambia el texto, guardar y compartir conservan el nuevo tono. Las líneas `#` y `//` no se tocan. No se puede bajar de Mi2 (cuerda `E` al aire).

### 7.7 Compartir y exportar (`Otamatone.shareText`)

El mensaje tiene un encabezado con el título y el tempo (`// OtamaTab · Título · 94 BPM`, más ` · 2 casillas por pulso` cuando `perBeat` > 1; se acepta hasta 24; desde un teléfono en inglés dice `slots per beat`, y `sharedTempo` lee los dos), las marcas, la tab numerada (todo como comentarios `//`) y al final la tab de guitarra. Como los comentarios se ignoran al leer, **el mensaje completo se puede pegar de vuelta** en OtamaTab. "Compartir" (en Tab y en cada tarjeta de Mis tabs) usa `Intent.ACTION_SEND` a través de `shareTab`; "Exportar .txt" usa el selector de archivos de Android (`CreateDocument`).

Al cambiar el texto de la tab, `App()` busca ese encabezado con `Otamatone.sharedTempo`. Si aparece uno nuevo (distinto al del texto anterior), aplica su tempo. Así, pegar un mensaje trae su tempo, pero seguir escribiendo en él no pisa el BPM que el usuario haya cambiado después.

### 7.8 Respaldar y restaurar

En Mis tabs, "Respaldar" escribe `Store.backup()` en un archivo que el usuario elige (`CreateDocument`), y "Restaurar" lee uno (`OpenDocument`) y lo pasa a `Store.restore()`. El formato es:

```json
{ "otamatab": 1, "tabs": { "Nombre": "e0 e1 …" }, "tempos": { "Nombre": [94, 2] }, "dates": { "Nombre": 1766000000000 } }
```

`restore` exige la clave `otamatab` y un objeto `tabs`; si faltan, lanza *"Ese archivo no es un respaldo de OtamaTab."*. Agrega las tabs encima de las existentes (mismo nombre = se reemplaza) y descarta tempos fuera de rango, porque uno roto haría fallar Mis tabs al mostrarlo.

### 7.9 Buscar actualizaciones (`Update`)

Al abrir la app, `UpdateCheck()` (que reintenta a los 5, 15 y 45 segundos si no hay conexión) pide `api.github.com/repos/Jose94D/OtamaTab/releases/latest` y compara su `tag_name` con el `versionName` instalado (`Update.newer`, número por número, así `0.1.10` > `0.1.9`). Si es más nueva, muestra el diálogo con las novedades: `Update.notes` toma la primera sección del texto del release (hasta el siguiente título `##`, así "Instalar" queda fuera; en inglés, la sección `## What's new` si el release la trae, y si no, la misma en español) y le quita las marcas de Markdown. "Actualizar" descarga el primer `.apk` adjunto a `cacheDir/update/` y lo abre con `ACTION_VIEW` a través de un `FileProvider` (`res/xml/files.xml` solo expone esa carpeta). Android pide el permiso de instalar desde OtamaTab (`REQUEST_INSTALL_PACKAGES`) y confirma la actualización. Sin conexión o con cualquier error, el chequeo no muestra nada.

`AcercaScreen` usa el mismo `Update.check` cada vez que se abre y el mismo `UpdateDialog`, pero muestra los tres casos: al día, versión disponible o sin conexión (`check` lanza el error y cada pantalla decide). No toma en cuenta "Más tarde".

Depende de que cada release tenga la etiqueta `vX.Y.Z` y el APK adjunto, y de que el APK esté firmado con la misma llave que la versión instalada (ver la nota de firma en 13).

### 7.10 Animación de apertura (`Intro`)

`setContent` muestra `Intro` antes de `App()` (un `rememberSaveable`, así no se repite al girar ni al volver a la app). Un solo `Animatable` de 0 a 1 en 3,2 s mueve toda la escena y cada parte toma su tramo con `phase`: la cara aparece con un rebote, crece el tallo (`drawStem`), caen cinco marcas con su anillo, la boca canta (`drawFace` con `Mouth.Open`) mientras salen dos notas, y sube el nombre. Un toque la salta; con las animaciones del sistema desactivadas termina al instante. El tema `Theme.OtamaTab` pone el color del fondo (`@color/page`, con su versión oscura en `values-night`) también en la pantalla de inicio de Android, para que no haya un salto de color. Es el mismo esquema que la intro de RecetarioCafe.

## 8. Lector de Guitar Pro

`GuitarPro.read(bytes, voice, low)` reconoce el formato por los primeros bytes:

| Formato | Cómo se reconoce | Cómo se lee |
|---|---|---|
| GP7/8 `.gp` | Empieza con `PK` (zip) | Se extrae `Content/score.gpif` (XML) |
| GP6 `.gpx` | Empieza con `BCF` | Se descomprime BCFZ, se recorre el sistema de archivos BCFS en sectores de 0x1000 y se extrae `score.gpif` |
| MIDI `.mid` | Empieza con `MThd` | `readMidi`: cada pista y canal es un instrumento (canal 10 = batería); tempo, compases (`0x58`) y marcadores (`0x06`) salen de cualquier pista. Los inicios se ajustan a la grilla más gruesa que queda cerca (error medio < 0,02 negras). Si ninguna sirve, el MIDI se grabó tocando: cada pulso de cada pista elige entre 1, 2, 3 y 4 casilleros la que da menor error más 0,015 × casilleros por nota, y dos inicios en el mismo punto cuestan 1; así el swing y los tresillos quedan en tercios y lo recto en corcheas o semicorcheas; cada inicio es un golpe que dura hasta el siguiente o hasta que todas sus notas callan, y lo que cruza una barra sigue como ligadura. Los MIDI con tiempo SMPTE se rechazan |
| GP3, GP4, GP5 | Cualquier otro | Lector binario de la cabecera, pistas, compases y golpes |

En todos los casos:

- **Altura de cada nota** = afinación de la cuerda + traste, con la **cejilla** sumada a la afinación (Guitar Pro cuenta los trastes desde la cejilla, igual que alphaTab). La **cejilla parcial** no cambia nada: para las cuerdas que tapa, Guitar Pro escribe los trastes absolutos, contados desde la cejuela (así lo dice su documentación de [afinación](https://www.guitar-pro.com/docs/gp8/score/track-settings/track-tuning)).
- **Baterías** se descartan (por conjunto de instrumento, canal 10 o referencia `drm`).
- **Voces y acordes:** se guardan todas las voces y todas las notas de cada acorde; `voice` elige la voz y `low` toma la nota más grave del acorde en vez de la más aguda.
- **Ritmo:** toda la pista usa una sola grilla: la más gruesa, de 2 a 24 casilleros por negra (`GuitarPro.MAX_PER_BEAT`), en la que todas las notas empiezan y terminan exactamente: 2 para corcheas, 3 para tresillos, 4 para semicorcheas, 12 para semicorcheas con tresillos, 5, 10 o 20 para quintillos, 16 para semifusas, 24 para tresillos de fusa… Solo lo que no cabe en ninguna (garrapateas, septillos de fusa) se aproxima a la de menor error. Ese número queda como `perBeat`. En pantalla, el ancho de cada compás depende de sus dos notas más cercanas (`Measure.gap`), no de la grilla.
- **Compases:** los silenciosos antes de la primera nota y después de la última se quitan; si faltan al comienzo, la tab parte con `barLine` para conservar la numeración del archivo.
- **Repeticiones:** cada lector junta los signos (`Signs`) y `playOrder` da el orden en que suenan los compases (`PlayOrder.kt`, el único archivo bajo licencia MPL-2.0 en vez de MIT), portado de `MidiPlaybackController` de alphaTab (licencia MPL-2.0): un signo de cierre sin apertura vuelve al comienzo del grupo, una apertura dentro de una repetición abierta empieza una repetición interior, y con finales alternativos cada pasada toca solo los suyos. Los saltos (`Signs.marks`, con los nombres de Guitar Pro 6+; GP5 guarda el compás de cada uno en la cabecera, en el orden de `GP5_MARKS`) se siguen una sola vez y, dentro de una repetición, en su última pasada; después del salto las repeticiones se tocan una vez, con su último final. *Al Coda* va de *Da Coda* hasta *Coda*, y *Al Fine* termina en *Fine*. GP3 y GP4 no guardan saltos. `unfold` copia los compases en ese orden, con su número y su sección, para todas las pistas. Con más de 5000 compases se ignoran las repeticiones, para que un archivo roto no cuelgue la app.
- **Adornos:** cada `Hit` lleva los suyos: ligado (hammer/pull), slide hacia la nota siguiente (1 y 2; los que entran o salen sin destino se ignoran), bend y vibrato, de la nota o de todo el golpe. Los de un tramo ligado pasan a la nota que lo empezó. `MeasureView` los dibuja; el sonido todavía no los imita.
- **Secciones:** los marcadores del archivo pasan a líneas `# Nombre`; sin marcadores, 4 compases por línea.
- **Tempo:** el del archivo, limitado a 30–300 BPM.

Un archivo corto o malformado lanza `IndexOutOfBoundsException` internamente, que `read` convierte en el mensaje *"El archivo está dañado o es de una versión que no conozco."*

## 9. Audio

### 9.1 Tempo

El tempo se guarda como par `(bpm, perBeat)`. `bpm` cuenta **pulsos** y `perBeat` dice cuántos casilleros de la tab caben en uno. La reproducción usa `bpm × perBeat × velocidad` casilleros por minuto. Las tabs escritas a mano usan `perBeat = 1`; las importadas, entre 2 y 12 (ver [8](#8-lector-de-guitar-pro)).

### 9.2 Sintetizador (`Otamatone.synth`)

Imita la voz del Otamatone:

- Onda de pulso angosta (ciclo 0,32), con un filtro resonante de estado variable que hace de "boca": se abre rápido al empezar cada nota y queda entreabierto.
- Entrada desde 0,8 semitonos abajo, o deslizamiento desde la nota anterior cuando se tocan.
- Vibrato de 5,6 Hz y 0,22 semitonos que entra a los 0,18 s.
- Rampa de volumen de 12 ms al entrar y 25 ms al salir.
- Adornos, que llegan en cada `Otamatone.Step` de la línea de tiempo: `~` vibrato de 6 Hz y 0,5 semitonos desde el comienzo; `b` sube un tono en 0,25 s como máximo (los lectores no guardan cuánto sube el estirón); `/` se desliza hasta la nota siguiente en el último 60 % de la nota; `h` y `/` pasan a la siguiente sin rampa de salida ni de entrada ni boca nueva; `o` abre la boca entera en 0,22 s ("uá").

### 9.3 Reproducción en streaming

`AudioTrack` va en `MODE_STREAM` con un búfer de ~0,5 s: un búfer estático del tamaño de la canción falla en algunos teléfonos con temas largos. La canción completa se genera antes de empezar, así que un tema muy largo tarda uno o dos segundos en arrancar.

## 10. Datos guardados

Todo vive en `SharedPreferences` con el nombre `otamatab`, administrado por la clase `Store`:

| Clave | Tipo | Contenido |
|---|---|---|
| `current` | String | Texto de la tab abierta en la pantalla Tab |
| `name` | String | Nombre de esa tab (vacío si no tiene) |
| `bpm`, `perBeat` | Int | Tempo de la tab abierta |
| `setting` | String | Posición del interruptor: `Low`, `Mid` o `High` (por defecto `Mid`) |
| `lowMid`, `highMid` y sus pares `Low` y `High` | Int | Rango calibrado de cada posición, en MIDI; no están si se usa el de fábrica. Hasta la 0.1.9 había un solo par `low`/`high`: `Store` lo pasa a la posición más cercana al abrir |
| `tabs` | String (JSON) | Objeto nombre → texto de cada tab guardada |
| `tempos` | String (JSON) | Objeto nombre → `[bpm, perBeat]` |
| `dates` | String (JSON) | Objeto nombre → milisegundos del último guardado |
| `laterVersion`, `laterAt` | String, Long | Versión a la que se le dijo "Más tarde" y cuándo; esa versión no se vuelve a ofrecer en 24 horas (`Update.waiting`) |

Las tabs guardadas antes de que existieran `tempos` o `dates` se abren a 100 BPM y van al final en "Recientes".

Ejemplo de archivo para cargar en el emulador:

```xml
<?xml version='1.0' encoding='utf-8' standalone='yes' ?>
<map>
    <string name="current">e0 e0 e1 e3 | e3 e1 e0 B3</string>
    <int name="bpm" value="90" />
    <int name="perBeat" value="1" />
    <string name="tabs">{&quot;Mi melodía&quot;:&quot;e0 e1 e3&quot;}</string>
    <string name="tempos">{&quot;Mi melodía&quot;:[90,1]}</string>
    <string name="dates">{&quot;Mi melodía&quot;:1000}</string>
</map>
```

## 11. Interfaz

### 11.1 Navegación y estado

- Una sola Activity con cinco pestañas (`enum class Screen`) y un menú inferior. El botón atrás vuelve a Tab.
- El estado global (texto, nombre, rango, tempo, tabs guardadas) vive en `App()` y se pasa a cada pantalla con lambdas.
- El manifiesto declara `configChanges` para rotación y tamaño, así el modo práctica gira a horizontal **sin reiniciar la Activity ni cortar el audio**. El tema y el idioma no están ahí: al cambiarlos, Android recrea la Activity y la app los toma.

### 11.2 Estilo

- `Style.kt` define los colores fijos (azul marino, crema, naranja, rosa…) y los siete colores de las marcas, que se repiten en ciclo.
- **Modo oscuro:** lo que cambia con el tema se pide por su papel: `Ink` (texto y opciones elegidas), `Edge` (bordes y sombras), `Page`, `Card`, `Soft` (campos), `Muted`, `Track`, `Glow` (el compás que suena y los avisos), `OrangeText` y `TealText`. `MainActivity` fija `dark` en `onCreate` según `Theme.saved` (Sistema, Claro u Oscuro, se elige en Acerca). `Theme.use` guarda la elección y recrea la actividad; desde Android 12 también se la pasa al sistema, para que la pantalla de arranque combine. Encabezado, menú, botones amarillos y marcas blancas se ven igual en los dos temas, por eso usan `Navy`, `Cream` y `Color.White` directamente. En una pantalla nueva usa los papeles, no los colores fijos.
- `toyCard` y `ToyButton` dan el aspecto de juguete: bordes gruesos y sombra sólida.
- Los íconos son trazos SVG en `Icons` y se dibujan con `SvgIcon`: no hay archivos de imagen.
- Las caras del Otamatone (`Face`) se dibujan con trazos en `Art.kt`, en cinco colores (`Edition`).

- `Modifier.keepScreenOn()` mantiene la pantalla encendida mientras suena la canción, en Tocar yo y en el modo práctica. El modo práctica es un `Dialog` con su propia ventana, por eso lo lleva aparte.
- `Header` es el encabezado de todas las pantallas; con `compact = true` ocupa menos alto, para el modo práctica en horizontal.

- **Pantalla Tab:** la tarjeta plegable (`unfolded`) lleva lo que prepara la canción; partes, tallo, tab y barra de abajo son para tocar. Plegada, la tab ocupa el alto que queda y la página no se desplaza; abierta, o si la pantalla es muy baja, se desplaza entera. Si el texto tiene errores se usa un `Result` vacío para que el cuadro no pierda el foco.
- `MeasureView` dibuja un compás: `lane` dice la altura de cada nota entre las marcas de la parte elegida, de grave (arriba) a agudo (abajo), como en el tallo.

### 11.3 Rendimiento en canciones largas

- La tab se dibuja con `LazyColumn` (vista Filas) y `LazyRow` (vista Línea y modo práctica): solo existe lo que se ve.
- Lo que depende de cada token (qué nota suena en cada casillero, marca, altura y compases) se calcula una vez con `remember`.
- La lista se desplaza sola hasta la nota que suena con `animateScrollToItem`.

### 11.4 Idiomas

Cada texto se escribe en los dos idiomas donde se usa: `tr("Guardar", "Save")`. Sale en español si el idioma de la app es español y en inglés en cualquier otro caso. Se usa esto y no `strings.xml` porque los mensajes de `Otamatone` y `GuitarPro` son Kotlin puro, sin acceso a los recursos de Android. `res/xml/locales.xml` hace que Android 13 o superior ofrezca el idioma en los ajustes de la app. Para un tercer idioma convendría pasar a recursos de Android.

### 11.5 Accesibilidad

- Todos los botones de opción (menú inferior, partes, Línea/Filas, Bucle, Metrónomo, Melodía, velocidad, Recientes/A–Z, marcas del afinador y opciones de importación) declaran `selected` para los lectores de pantalla.
- El campo de la tab ("Tab de guitarra"), el buscador ("Buscar tab") y los botones redondos tienen descripción. Los dos "Usar" de Calibrar dicen qué nota fijan, la pulsación larga de las tarjetas se anuncia como "Renombrar o borrar" y la animación de apertura como "Saltar la animación". Para revisar que ningún control quede sin nombre: `uiautomator dump` en cada pantalla y buscar nodos `clickable` sin `text` ni `content-desc` propio o de sus hijos.

## 12. Pruebas

### 12.1 Estrategia

Se prueba el **dominio** (`Otamatone` y `GuitarPro`) con JUnit en la JVM, porque ahí está la lógica que se puede romper sin que se note. Las pantallas se prueban a mano en el emulador.

### 12.2 Qué cubren

- **`OtamatoneTest` (27):** conversión y marcas con centrado por octavas, rango calibrado, línea de tiempo que une las notas mantenidas, rechazo de texto inválido, detector de tono con una onda pura, partes por compases y por secciones (con las secciones largas divididas y la cuenta de compases), compases y renglones de la pantalla, números de compás con saltos y partes repetidas, seguimiento de notas (Tocar yo), silencios y volumen del sintetizador, adornos que se oyen (estirón y deslizamiento, medidos con el detector de tono), cuenta de entrada y metrónomo, compartir y volver a leer (con su tempo), tabs pegadas de seis líneas, posición de las marcas en el tallo, versión fácil, poner y quitar la señal de abrir la boca, transponer, búsqueda sin acentos (`plain`), ajuste de tono, interruptor recomendado, detección de todas las notas de Low a High con el sonido del sintetizador, y la app en inglés (notas, mensaje compartido que se lee en español, novedades). Las pruebas corren en español sea cual sea el idioma del computador (`user.language` en `build.gradle.kts`).
- **`UpdateTest` (3):** que `newer` compare las versiones como números y no como texto, que `notes` deje solo la primera sección en texto simple, y que después de "Más tarde" la misma versión espere un día pero una más nueva se ofrezca al tiro.
- **`GuitarProTest` (18):** GP3, GP4 con su marcador de sección, GP5 (primera voz), GP7 con tresillos y quintillos exactos en una grilla de 15, una pista sin figuras raras que queda en grilla de 2, GP6 frente al mismo tema en GP7, lista de instrumentos sin batería, números de compás del archivo, adornos, repeticiones, repeticiones dentro de otras, finales alternativos y saltos D.C., D.S., Coda y Fine (casos de las pruebas de alphaTab, un archivo GP5 con saltos, reglas sueltas y la misma canción en GP5, GP6 y GP7), que cada pista se pueda convertir, un MIDI armado en la prueba (tempo, 3/4, marcador, notas corridas, acorde, nota que cruza la barra y batería), un MIDI tocado a mano con swing, tresillo y semicorcheas, rechazo de archivos que no son Guitar Pro, otra voz y nota grave de los acordes, tempo real, y la cejilla (se rearma un `.gp` con `CapoFret` cambiado y se comprueba que todas las notas suben 2 semitonos; con `PartialCapoFret` en todas las cuerdas, que no cambian).

Los archivos de `app/src/test/resources/gp/` vienen de los datos de prueba de alphaTab; el detalle está en `SOURCES.txt`.

### 12.3 Comandos

```bash
./gradlew testDebugUnitTest                            # todas
./gradlew testDebugUnitTest --tests '*GuitarProTest*'  # una clase
```

Los resultados quedan en `app/build/test-results/testDebugUnitTest/` y el informe en `app/build/reports/tests/`.

## 13. Publicar una versión

1. Sube `versionCode` (un número más) y `versionName` en `app/build.gradle.kts`.
2. Corre las pruebas y compila: `./gradlew testDebugUnitTest assembleRelease`.
3. Instala `app-release.apk` en un emulador o teléfono y revisa al menos: importar un Guitar Pro, escuchar y abrir las cinco pantallas. R8 puede romper código que use reflexión.
4. Haz commit y push.
5. En GitHub: *Releases → Draft a new release*, etiqueta `vX.Y.Z`, notas con una sección `## Novedades`, otra `## What's new` en inglés y al final `## Instalar`, y el APK renombrado a `OtamaTab.apk`. El README enlaza a `releases/latest`, y las apps instaladas ven la nueva versión en ese mismo enlace la próxima vez que se abren: no publiques como *latest* un release sin el APK.

> **Firma:** los teléfonos solo aceptan una actualización firmada con **la misma llave** que la versión instalada, y una llave perdida no se puede volver a crear. Por eso la llave vive fuera del repositorio y `keystore.properties` (en la raíz, ignorado por git) dice dónde está:
>
> ```properties
> storeFile=C:/Users/<usuario>/.android/debug.keystore
> storePassword=android
> keyAlias=androiddebugkey
> keyPassword=android
> ```
>
> Hasta la 0.1.8 los releases se firman con la llave de depuración de la máquina de desarrollo (huella SHA-256 `85:2E:6B:6B:…:88:AD`), así que el archivo apunta a ella. **Respalda esa llave** (pendrive, nube o gestor de contraseñas): con ella y estas cuatro líneas se puede compilar en cualquier computador. Sin `keystore.properties`, `assembleRelease` deja un `app-release-unsigned.apk` que no se instala, en vez de firmar en silencio con otra llave. Comprueba la huella con `apksigner verify --print-certs`.
>
> Para Google Play hace falta otra llave (Play no acepta llaves de depuración), y las instalaciones desde Play y desde GitHub no podrán actualizarse entre sí.

## 14. Guías de extensión

### 14.1 Agregar un formato de importación

1. Escribe un lector que devuelva `Pair<List<Raw>, Double>` (pistas y tempo), como `readGpif` o `readBinary`.
2. Agrégalo al `when` de `GuitarPro.read`, reconociendo el formato por sus primeros bytes.
3. `toTrack` se encarga del resto: voz, acordes, grilla, secciones y texto.
4. Suma un archivo de prueba a `app/src/test/resources/gp/` y una prueba en `GuitarProTest`.

### 14.2 Cambiar el sonido

Todo está en `Otamatone.synth`. La prueba `synth` de `OtamatoneTest` comprueba que los silencios queden en cero y que el volumen no sature: córrela después de cambiar algo. Para escucharlo sin teléfono, escribe el `ShortArray` a un `.wav` desde una prueba.

### 14.3 Agregar una pantalla

1. Agrega un valor a `enum class Screen` con su etiqueta e ícono.
2. Crea el `@Composable` en `Screens.kt` y agrégalo al `when (screen)` de `App()`.
3. Si necesita datos guardados, agrégalos a `Store`.

### 14.4 Guardar un dato nuevo

Agrega una propiedad o un mapa JSON a `Store`, siguiendo `tempos` y `dates`: lectura con valor por defecto, para que las instalaciones anteriores sigan funcionando, y limpieza en `deleteTab` si es por tab.

## 15. Convenciones

- **Idioma:** la interfaz y los mensajes de error están en español e inglés con `tr(es, en)`; el código, los nombres y los comentarios, en inglés.
- **Comentarios:** solo explican el porqué que el código no muestra, en una línea.
- **Atajos conocidos:** cuando algo tiene un límite aceptado se anota con `// shortcut: <el límite>, <cuándo mejorarlo>`. Hoy no queda ninguno.
- **Errores para el usuario:** se lanzan como `IllegalArgumentException` con un mensaje en los dos idiomas (`tr`); la pantalla los muestra en el diálogo "Ups".
- **Sin dependencias nuevas** para lo que se resuelve en pocas líneas.

## 16. Decisiones técnicas

| Decisión | Por qué |
|---|---|
| Kotlin nativo con Compose | Acceso directo y de baja latencia al micrófono y al audio, sin capas intermedias. |
| Lector de Guitar Pro propio | Las librerías existentes son grandes o para otras plataformas; solo hacen falta notas, ritmo, tempo, afinación y marcadores. |
| La tab de texto como formato único | Una sola representación que el usuario puede leer, editar, guardar y compartir; importar y transponer solo producen texto. |
| Mover por octavas y cambiar el tono solo si no cabe | Mantiene la tonalidad siempre que se puede. |
| Marcas = notas distintas de la canción | El Otamatone no tiene trastes: el usuario pega solo las marcas que la canción usa. |
| `SharedPreferences` + JSON | Pocas tabs de texto corto; una base de datos no aportaría nada. |
| Audio en streaming | Un búfer estático grande falla en algunos teléfonos con canciones largas. |
| Release firmada con la llave de depuración, declarada en `keystore.properties` | Cambiar de llave obligaría a desinstalar. Basta con respaldarla; Google Play necesitará una propia. |

## 17. Limitaciones conocidas y hoja de ruta

**Limitaciones:**

- La grilla de ritmo es una por pista y llega a 24 casilleros por negra: solo se aproximan figuras más cortas aún. Una sola figura rara (un quintillo) afina la grilla de toda la pista, lo que alarga el texto de la tab.
- La cejilla parcial se interpreta según la documentación de Guitar Pro, sin un archivo real que la use para comprobarlo.
- La canción se genera completa antes de sonar.
- El largo del tallo del Deluxe es una estimación; la plantilla pide revisar cada marca con el Afinador.
- El estirón suena siempre de un tono: los lectores no guardan cuánto sube.
- La versión fácil (`Otamatone.easy`, `convert(simple = true)`) deja las `EASY_MARKS` notas más tocadas y mueve las demás a la más cercana. Se activa por tab con la línea `// versión fácil` (o `// easy version`) en el texto (`isEasy`, `withEasy`), así viaja al guardar y compartir y las versiones anteriores la ignoran.
- Las tabs de seis líneas toman la afinación de la letra de cada línea (la octava más cercana a la estándar) y su ritmo se adivina por los espacios.
- Los MIDI grabados tocando se ajustan a tercios o cuartos de pulso como mucho: los tresillos de semicorchea y las notas muy rápidas tocadas a mano se aproximan.

**Próximos pasos:**

1. ~~Repeticiones de Guitar Pro y abrir archivos desde otras apps.~~ Listo.
2. ~~Mostrar los adornos del archivo: ligados, estirones y vibratos.~~ Listo.
3. ~~Pegar tablaturas comunes de seis líneas (`e|--0--3--|`).~~ Listo.
4. ~~Abrir archivos MIDI.~~ Listo.
5. ~~Versión fácil (menos marcas) y señales para abrir la boca.~~ Listo.
6. ~~Plantilla imprimible del tallo, a tamaño real.~~ Listo.

**Plantilla del tallo.** `Otamatone.stemMm` pone cada nota a `bar · (1 − 2^(−s/12)) / (1 − 2^(−R/12))` mm de la punta de arriba del tallo negro. `s` son los semitonos sobre la nota más grave calibrada y `R` el rango calibrado. El modelo supone que el tallo es una resistencia y el circuito un oscilador RC, así que el período crece con el largo. Se ajustó a las dos hojas de práctica oficiales de Maywa Denki, que son A4 a tamaño real: *Cumpleaños feliz* y *Himno de la alegría*. Quedó dentro de unos 3 mm, el error del dibujo. Además, le da al tallo 29,7 semitonos, en línea con los 29 a 31 que midió jefftk. El tallo negro del normal mide 142 mm en esas hojas. El del Deluxe no está publicado: se escala por la altura de los instrumentos (440 y 270 mm).

Más adelante:

- Llave de firma propia y publicación en Google Play.

## 18. Solución de problemas

| Síntoma | Causa probable | Qué hacer |
|---|---|---|
| *"No entiendo "…""* al escribir una tab | Una palabra que no es nota, `-`, `.` ni `\|` | Revisa la nota: cuerda en `EADGBe` (la `e` minúscula es la aguda) y traste de 0 a 99. |
| *"El archivo está dañado o es de una versión que no conozco."* | Archivo cortado, protegido o de un formato no soportado | Ábrelo en Guitar Pro y guárdalo de nuevo como `.gp` o `.gp5`. |
| *"El archivo no tiene instrumentos con notas."* | Solo tiene batería o pistas vacías | Elige otro archivo. |
| Aviso "La melodía es más amplia que tu rango calibrado" | La melodía abarca más de lo que el Otamatone alcanza | Usa otra voz, la nota grave de los acordes o una parte de la canción. |
| El APK nuevo no se instala encima del anterior | Fue firmado con otra llave | Revisa `keystore.properties` y la huella con `apksigner verify --print-certs`. Si la llave se perdió, solo queda desinstalar (respalda las tabs antes). |
| `assembleRelease` deja `app-release-unsigned.apk` | Falta `keystore.properties` | Créalo como dice [13. Publicar una versión](#13-publicar-una-versión). |
| Afinador o Tocar yo no detectan nada | Sin permiso de micrófono, o en el emulador | Da el permiso en Ajustes de Android; prueba en un teléfono real. |
| `run-as: package not debuggable` | Se instaló la versión release | Instala `app-debug.apk` para cargar preferencias de prueba. |
| Las pruebas fallan tras tocar `synth` | Saturación o ruido en los silencios | Revisa la prueba `synth` de `OtamatoneTest`, que indica el valor que se salió del rango. |
