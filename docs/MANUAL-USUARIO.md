# Manual de usuario

**OtamaTab** · tablaturas de guitarra y Guitar Pro convertidas en tabs para Otamatone
Versión del documento: diciembre de 2026 · app 0.5.1 · Android 8.0 o superior

Este manual explica cómo usar OtamaTab paso a paso: preparar tu Otamatone, abrir una canción, escucharla, practicarla y guardarla. Si quieres saber cómo está hecha la app, revisa el [Manual del desarrollador](MANUAL-DESARROLLADOR.md). This manual is also available [in English](USER-MANUAL.md).

---

## Contenido

1. [Qué es OtamaTab](#1-qué-es-otamatab)
2. [Instalar y actualizar](#2-instalar-y-actualizar)
3. [Antes de empezar: calibrar y marcar el tallo](#3-antes-de-empezar-calibrar-y-marcar-el-tallo)
4. [Escribir o pegar una tab](#4-escribir-o-pegar-una-tab)
5. [Abrir un archivo de Guitar Pro o MIDI](#5-abrir-un-archivo-de-guitar-pro-o-midi)
6. [Leer la tab para Otamatone](#6-leer-la-tab-para-otamatone)
7. [Escuchar y practicar](#7-escuchar-y-practicar)
8. [Tocar yo](#8-tocar-yo)
9. [Modo práctica](#9-modo-práctica)
10. [Guardar y Mis tabs](#10-guardar-y-mis-tabs)
11. [Compartir y exportar](#11-compartir-y-exportar)
12. [Preguntas frecuentes](#12-preguntas-frecuentes)
13. [Privacidad](#13-privacidad)

---

## 1. Qué es OtamaTab

El Otamatone no tiene trastes ni teclas: la nota depende de dónde presionas el tallo. Por eso las partituras y las tablaturas de guitarra no sirven directamente.

OtamaTab toma una melodía de guitarra y te dice **dónde pegar marcas en el tallo** y **en qué orden tocarlas**. Cada nota distinta de la canción es una marca numerada: la **1** es la más grave (arriba, cerca de la cabeza) y la última es la más aguda (abajo, cerca de la cara).

Al abrirla, una animación corta arma el Otamatone y canta; tócala para saltarla.

La app tiene cinco pantallas en el menú de abajo:

| Pantalla | Para qué sirve |
|---|---|
| **Tab** | Escribir o abrir una canción, ver sus marcas, escucharla y practicarla |
| **Mis tabs** | Las canciones que guardaste |
| **Afinador** | Encontrar en el tallo el lugar exacto de cada marca |
| **Calibrar** | Decirle a la app qué notas alcanza tu Otamatone |
| **Acerca** | Ver la versión, buscar una más nueva, elegir el tema y abrir la página web o el repositorio |

**Tema e idioma.** La app sigue al teléfono: si tiene el tema oscuro activado, se ve oscura. Para dejarla siempre igual, elige **Claro** u **Oscuro** en **Acerca → Tema**; **Sistema** vuelve a seguir al teléfono. El idioma también sigue al teléfono: si está en español, sale en español, y en cualquier otro idioma sale en inglés, con las notas como C, D, E en vez de Do, Re, Mi. Desde Android 13 puedes elegir el idioma solo para OtamaTab en Ajustes → Apps → OtamaTab → Idioma. Las tabs compartidas sirven entre teléfonos en español y en inglés.

## 2. Instalar y actualizar

1. Desde el teléfono, entra a [la última versión](https://github.com/Jose94D/OtamaTab/releases/latest) y descarga `OtamaTab.apk`.
2. Ábrelo. La primera vez Android pide permitir "instalar apps desconocidas" para el navegador o la app de archivos: acéptalo y vuelve atrás.
3. Presiona **Instalar**.

**Para actualizar**, no hace falta volver a GitHub. Al abrir la app, si hay una versión nueva aparece el aviso **"Hay una versión nueva"** con sus novedades:

1. Presiona **Actualizar**. La app descarga la versión nueva.
2. La primera vez Android dice que no puede instalar apps de este origen: toca **Configuración**, activa **Permitir de esta fuente** y vuelve atrás.
3. Presiona **Actualizar** en el aviso de Android. Si aparece Google Play Protect, es porque la app no viene de Play Store: elige **Más detalles → Instalar sin analizar** o deja que la analice.

**Más tarde** cierra el aviso y no vuelve a preguntar por esa versión durante un día. Si sale otra versión más nueva, avisa enseguida. Sin internet no aparece nada.

Para revisar cuando quieras, abre **Acerca**: muestra la versión que tienes y, si hay una más nueva, el botón **Actualizar**.

También puedes actualizar a mano, instalando el `.apk` nuevo encima del anterior: tus tabs, tempos y calibración se conservan. No desinstales la app antes, porque desinstalar borra todo lo guardado. Si vas a desinstalarla o cambiar de teléfono, primero haz un respaldo (ver [Guardar y Mis tabs](#10-guardar-y-mis-tabs)).

## 3. Antes de empezar: calibrar y marcar el tallo

Hazlo una vez, con el Otamatone encendido y en un lugar sin ruido. La app te pedirá permiso para usar el micrófono: sin él no puede escucharte.

### 3.1 Calibrar

<img src="capturas/calibrar.png" width="230" align="right" alt="Pantalla Calibrar con el interruptor Low, Mid o High, los pasos Arriba y Abajo, la nota que se oye y los ajustes de nota grave y aguda">

Cada Otamatone suena un poco distinto. Calibrar le dice a la app cuál es tu nota más grave y tu nota más aguda.

1. Abre **Calibrar** y elige la misma posición que tiene el interruptor de tu Otamatone: **Low**, **Mid** o **High**.
2. **Arriba:** presiona el tallo junto a la cabeza (la nota más grave). Cuando la franja "Oigo" muestre la nota, toca **Usar** en la fila **Grave**.
3. **Abajo:** presiona cerca de la cara (la nota más aguda) y toca **Usar** en la fila **Aguda**.
4. Si alguna nota no queda bien, ajústala con **−** y **+**.
5. Toca **Guardar**.

Repite los pasos con las otras posiciones que uses: cada una guarda su propia calibración. Hasta que la midas, la app usa un rango aproximado:

| Posición | Rango aproximado |
|---|---|
| **Low** | La#1 a Do4 |
| **Mid** | Sol#3 a Si5 |
| **High** | La#5 a La#7 |

**De fábrica** vuelve al rango aproximado de la posición elegida. El rango que usas se ve siempre arriba a la derecha en la pantalla Tab; tócalo para volver a Calibrar.

<br clear="right">

### 3.2 Pegar las marcas con el Afinador

<img src="capturas/afinador.png" width="230" align="right" alt="Pantalla Afinador con las marcas arriba, el objetivo Do5 y el medidor de grave a agudo">

Con una canción abierta en Tab, el Afinador te guía para encontrar cada marca:

1. Abre **Afinador**. Arriba están las marcas de la canción.
2. Presiona el tallo y escucha lo que dice la app:
   - **Sube un poco el dedo:** hacia la cabeza.
   - **Baja un poco el dedo:** hacia la cara.
   - **¡Afinado!** y la cara sonríe: pega ahí un trozo de cinta y escríbele el número.
3. Por defecto la app sigue la marca más cercana a lo que tocas. Para trabajar una marca en particular, tócala arriba; tócala otra vez para volver al modo automático.

Usa cinta de papel o pegatinas pequeñas: se despegan sin dañar el tallo y puedes cambiarlas para cada canción.

### 3.3 Plantilla para imprimir

Si prefieres partir de una guía en papel, toca el tallo dibujado en **Tab** para abrir **Marcas en el tallo**. Ahí elige **Normal** o **Deluxe** y toca **Imprimir plantilla**. Se abre la pantalla de imprimir de Android, que también puede guardar un PDF.

1. Imprime a tamaño real (100 %, sin ajustar a la página). La línea de arriba de la hoja debe medir 5 cm.
2. Recorta la tira. Mide lo mismo que la parte negra del tallo.
3. Ponla junto al tallo, con el borde de arriba en la punta de arriba (cerca de la cola), y pega cada marca en su línea.
4. Revisa cada marca con el Afinador. La plantilla sale de tu calibración y de las hojas de práctica oficiales del Otamatone, pero cada unidad, y sus pilas, suenan un poco distinto.

Las notas agudas quedan más juntas: unos 10 mm entre las de arriba y unos 2 o 3 mm entre las de abajo, cerca de la cara.

<br clear="right">

## 4. Escribir o pegar una tab

La tarjeta de arriba de **Tab** reúne todo lo que prepara la canción: el texto, abrir, guardar, compartir, el interruptor y el tono. Tócala para abrirla o plegarla; plegada, muestra el nombre y un resumen ("Mid · 6 marcas · 12 compases"). Si no hay canción, aparece abierta.

El cuadro de texto acepta tablaturas escritas así, separadas por espacios:

| Escribes | Significa |
|---|---|
| `e3`, `B1`, `G0` | Una nota: la cuerda y el traste. Las cuerdas son `E A D G B e`; la `e` minúscula es la más aguda |
| `-` | Alarga la nota anterior un tiempo (`---` = tres tiempos) |
| `.` | Un tiempo de silencio (`...` = tres) |
| `G7h`, `G7/`, `G7b`, `G7~`, `G7o` | Un adorno, pegado a la nota: ligada a la siguiente, desliza a la siguiente, estirón, vibrato y abrir la boca. Se pueden juntar (`G7b~`) |
| `\|` | Fin de compás |
| `# Coro` | En una línea sola: empieza una sección llamada "Coro" |
| `// texto` | En una línea sola: un comentario que la app ignora |
| `// compás 18` | En una línea sola: lo que sigue es el compás 18 de la canción. Sirve cuando la tab empieza más tarde o vuelve atrás |

Ejemplo:

```text
# Verso
e0 e0 e1 e3 | e3 e1 e0 B3 | B1 B1 B3 e0 | e0 - B3 B3 -
```

Debajo aparece la tab para Otamatone al instante. Si algo no se entiende, la app te dice qué palabra revisar.

### 4.1 Pegar una tab de internet

También puedes pegar las tablaturas comunes de seis líneas, las que se ven en páginas de tabs:

```text
e|-------0-----|
B|---1-------1-|
G|-2---2-------|
D|-------------|
A|-0-----------|
E|-------------|
```

La app las pasa sola al formato de arriba:

- **Acordes:** de un acorde queda la nota más aguda, que suele ser la melodía.
- **Ritmo:** casi nunca viene escrito, así que la app lo calcula con la separación entre los números. Revisa los `-` y corrígelos si hace falta.
- **Adornos:** se entienden `h` y `p` (ligada), `/`, `\` y `s` (deslizamiento), `b` (estirón) y `~` (vibrato).
- **Secciones:** las líneas como `[Coro]` se vuelven secciones.
- **Otras líneas:** la letra y los nombres de acordes se borran.
- **Afinación:** la letra al inicio de cada línea dice cómo está afinada esa cuerda, por ejemplo `D|` en Drop D o `Eb|` medio tono abajo. Si las líneas no tienen letra, se lee como afinación estándar.

## 5. Abrir un archivo de Guitar Pro o MIDI

<img src="capturas/importar.png" width="230" align="right" alt="Diálogo para elegir el instrumento de un archivo de Guitar Pro, con la cantidad de notas de cada uno y las opciones de voz y acordes">

OtamaTab abre archivos de Guitar Pro 3, 4, 5, 6 y 7/8 (`.gp3`, `.gp4`, `.gp5`, `.gpx`, `.gp`) y archivos MIDI (`.mid`).

1. En **Tab**, abre la tarjeta de arriba y toca **Abrir archivo**. Una ventana te recuerda qué archivos sirven; toca **Elegir archivo** y búscalo.
2. Si tiene varios instrumentos, elige cuál quieres tocar. Bajo cada uno ves cuántas notas tiene y si trae acordes o varias voces. La batería no aparece.
3. Opciones que pueden aparecer:
   - **Voz:** algunos instrumentos tienen dos melodías a la vez; elige cuál seguir.
   - **En acordes, toca la nota… Aguda / Grave:** el Otamatone toca una nota a la vez, así que de cada acorde se queda con una. La aguda suele ser la melodía.

La app toma el tempo real de la canción, la afinación, la cejilla y las secciones del archivo (Intro, Coro…), que pasan a ser partes para practicar.

**En un MIDI**, cada pista (y cada canal dentro de una pista) es un instrumento; el canal 10, la batería, no aparece. Las notas grabadas tocando, que nunca caen justo en el pulso, se acomodan al ritmo más cercano, pulso por pulso: el swing y los tresillos quedan como tresillos, y lo recto como corcheas o semicorcheas. Los marcadores del MIDI pasan a ser secciones. Un MIDI no trae cuerdas ni adornos: la app escribe cada nota en la cuerda más aguda que la alcanza, y no hay repeticiones que seguir porque el MIDI ya trae la canción entera.

**Desde otra app.** También puedes tocar el archivo en WhatsApp, el correo o Descargas y elegir OtamaTab, o usar **Compartir → OtamaTab**. Un `.gpx` puede ser también una ruta de GPS: en ese caso la app avisa que no es de Guitar Pro.

**Repeticiones.** Los compases entre signos de repetición se tocan las veces que dice el archivo, y cada final alternativo suena solo en su vuelta. Los compases repetidos conservan su número, así que la tab puede ir del 8 de vuelta al 1. En las partes, un trozo repetido aparece una sola vez. También se siguen las repeticiones dentro de otras y los saltos *D.C.* (desde el comienzo), *D.S.* (desde el signo), *al Coda* y *al Fine*, como los toca Guitar Pro.

Si el instrumento entra más tarde, la app se salta los compases en silencio del comienzo, pero conserva los números del archivo: si entra en el compás 18, la tab empieza en el 18.

Si la tab que tenías abierta no está guardada, antes de reemplazarla la app pregunta si quieres guardarla. Lo mismo pasa al abrir otra desde **Mis tabs** o al crear una nueva.

Después de importar, la tarjeta se pliega. Para ver o cambiar el texto de la tab, ábrela y toca **Editar**.

<br clear="right">

## 6. Leer la tab para Otamatone

<img src="capturas/tab.png" width="230" align="right" alt="Pantalla Tab con la canción plegada, las partes, el tallo en una franja, la tab en filas de dos compases y la barra para escuchar abajo">

**El tallo** aparece acostado en una franja, con las marcas y su nota (por ejemplo, *1 = Do5*): a la izquierda lo grave y a la derecha lo agudo. Tócalo para verlo completo y de pie, con el nombre de todas las notas.

**La tab** es la canción con los números de las marcas:

- **Círculo con número:** presiona esa marca.
- **Altura:** mientras más abajo está el círculo, más aguda es la nota, igual que en el tallo. La línea gris une las notas para seguir el movimiento.
- **Barra de color después del círculo:** mantén la nota; mientras más larga la barra, más tiempo.
- **Adornos**, cuando la canción los trae. **Escuchar** también los toca, para que oigas cómo suenan. La tarjeta de arriba, abierta, recuerda qué significa cada uno:
  - **Curva** hasta la nota siguiente: ligada. Pasa a la otra marca sin cortar el sonido.
  - **Línea gruesa** hasta la nota siguiente: desliza el dedo por el tallo sin soltarlo.
  - **Flecha hacia abajo:** estirón. Baja un poco el dedo hacia la cara, para que la nota suba.
  - **Onda:** vibrato. Mueve el dedo de un lado a otro mientras suena.
  - **Círculo naranja** abajo a la derecha: abre la boca del Otamatone en esa nota (el "uá"). Esta señal la pones tú: **mantén pulsada una nota** para ponerla o quitarla. Queda escrita en la tab como `o` y se guarda con ella.
- **Rayita gris:** un silencio. **"silencio · 4 compases"**: varios compases seguidos sin tocar.
- **Línea vertical:** fin de compás. El número de abajo es el compás, y el que suena se ilumina.

**Línea** muestra la canción en una sola fila que corre hacia el lado. **Filas** la muestra en renglones de dos compases, con el nombre de cada sección; un compás con muchas notas ocupa el renglón completo.

Con 10 marcas o más, las alturas quedan juntas. Elige una parte: solo se dibujan las marcas que usa.

**Interruptor**, en la tarjeta de arriba, indica en qué posición poner el de tu Otamatone. La **★** marca la más adecuada para la canción: casi siempre **Mid**, y **Low** si está escrita muy grave, como una línea de bajo. Solo recomienda otra si en esa se pierden menos notas. Si estás usando otra posición, un aviso lo dice aunque la tarjeta esté plegada, y con **Cambiar** pasas a la recomendada. Las marcas se calculan de nuevo, así que pégalas otra vez con el Afinador.

**Ajuste de tono.** La app mueve la canción por octavas hasta tu rango calibrado. Si así no cabe, la sube o la baja los semitonos justos; la tarjeta abierta dice cuántos. La tab de guitarra que escribiste no cambia.

**Tono − / +**, también en la tarjeta, sube o baja toda la canción un semitono. Úsalo si las marcas te quedan muy juntas, muy arriba o muy abajo. El cambio se guarda con la tab.

**Versión fácil**, en la misma tarjeta, deja la canción en solo 6 marcas: las más tocadas. Cada nota que no tiene marca pasa a la marca más cercana, así que la melodía cambia un poco, pero hay menos que aprender. Se guarda con cada tab, como una línea `// versión fácil` al principio del texto; apaga el interruptor para volver a la canción completa.

Si ves el aviso *"La melodía es más amplia que tu rango calibrado"*, algunas notas no caben en tu Otamatone: prueba otra voz, la nota grave de los acordes o practica solo una parte.

<br clear="right">

## 7. Escuchar y practicar

La barra de abajo siempre está a la vista: volver al inicio, escuchar, tempo y **Ajustes**, donde están Bucle, Metrónomo, Melodía y la velocidad.

- **Escuchar** (▶) toca la canción con un sonido parecido al Otamatone. La nota que suena se agranda en la tab y en el tallo, y la tab avanza sola. **Pausa** (❚❚) la detiene ahí mismo y el siguiente toque sigue desde esa nota.
- **Empezar desde una nota:** toca cualquier nota de la tab y Escuchar, o Tocar yo, parte desde ahí. Si la canción ya suena, salta a esa nota. El botón con la flecha hacia atrás vuelve al inicio. Con Bucle, solo la primera vuelta parte en tu nota.
- Antes de empezar suena una **cuenta de entrada** de cuatro pulsos: el botón muestra 4, 3, 2, 1.
- **BPM − / +** cambia el tempo; las tabs guardadas recuerdan el suyo.
- **Partes:** arriba del tallo, elige **Todo** o una parte (una sección, o grupos de 4 compases si la tab no tiene secciones). Una sección de más de 8 compases se divide en trozos parejos: un coro de 12 compases aparece como **Coro 1** y **Coro 2**, de 6 cada uno. Escuchar toca solo esa parte.
- **Bucle** repite la parte sin parar, ideal para un pasaje difícil. La cuenta de entrada suena solo la primera vez.
- **Metrónomo** agrega un clic en cada pulso.
- **Melodía** apagada deja de sonar la guía, pero la tab sigue avanzando: así tocas tú encima, con el metrónomo si quieres.
- **50% / 75% / 100%** baja la velocidad sin cambiar el tono.

Una forma de practicar: elige una parte, ponla en **Bucle** al **50%**, escúchala un par de veces, apaga la **Melodía** y tócala tú. Sube a 75% y luego a 100%.

## 8. Tocar yo

**Tocar yo** hace que la tab te espere: resalta la nota que toca, escucha tu Otamatone por el micrófono y avanza recién cuando tocas la nota correcta. Sobre la barra de abajo dice qué marca toca ("Toca la marca 3 (Mi5)").

- Toca cada nota con claridad y sin apuro; la app necesita oírla un momento.
- Si la canción repite una nota, suelta el tallo entre una y otra.
- **Parar** sale del modo. Funciona mejor en silencio y con el teléfono cerca del Otamatone.

## 9. Modo práctica

Toca **Práctica**, el botón amarillo sobre la tab, para una pantalla horizontal pensada para tocar con el teléfono apoyado:

- En el encabezado, **‹** a la izquierda vuelve a la pantalla normal, **Tocar yo** hace que la tab te espere, y a la derecha cambias de parte con **‹** y **›**.
- Debajo, el tallo acostado con las marcas; la que suena se agranda.
- Al centro, la parte actual.
- Abajo, los mismos controles: Escuchar, BPM, Bucle, Metrónomo, Melodía y velocidad.

<img src="capturas/modo-practica.png" width="600" alt="Modo práctica en horizontal, con el tallo acostado arriba, la parte Coro al centro y los controles abajo">

## 10. Guardar y Mis tabs

<img src="capturas/mis-tabs.png" width="230" align="right" alt="Pantalla Mis tabs con el buscador, el orden Recientes o A–Z y tres tabs guardadas">

- En **Tab**, abre la tarjeta de arriba, toca **Guardar**, escribe un nombre y confirma. Se guardan la tab y su tempo. Si usas un nombre que ya existe, la reemplaza.
- En **Mis tabs** está todo lo que guardaste. Cada tarjeta muestra cuántas marcas usa, de qué nota a qué nota y su tempo.
  - **Buscar por nombre…** filtra mientras escribes, sin importar mayúsculas ni acentos: "cancion" encuentra "Canción".
  - **Recientes** pone primero lo último que guardaste; **A–Z**, en orden alfabético.
  - Toca una tarjeta para abrirla en Tab.
  - El botón redondo con el ícono de compartir manda esa tab sin abrirla (ver [Compartir y exportar](#11-compartir-y-exportar)).
  - **Mantén presionada** una tarjeta para **renombrarla** o **borrarla**. Al renombrar se conservan el tempo y la fecha; borrar pide confirmación y no se puede deshacer.
  - **Nueva** abre una tab vacía.
- **Respaldar** guarda todas tus tabs, con su tempo, en un archivo `.json` donde elijas (Descargas, Drive…). **Restaurar** abre ese archivo y vuelve a agregar las tabs, en este u otro teléfono. Si ya tienes una tab con el mismo nombre, se reemplaza por la del respaldo; las demás no se tocan.

<br clear="right">

## 11. Compartir y exportar

<img src="capturas/compartir.png" width="230" align="right" alt="Menú de Android para compartir la tab con otras apps">

En **Tab**, abre la tarjeta de arriba: ahí están los botones siguientes. También puedes compartir una tab guardada directo desde su tarjeta en **Mis tabs**.

- **Compartir:** manda la tab como texto por WhatsApp, correo, Drive o cualquier app. El mensaje lleva el nombre, el tempo, las marcas, la tab para Otamatone y, al final, la tab de guitarra.
- **Exportar .txt:** guarda ese mismo texto como archivo en el teléfono.

**Quien recibe el mensaje puede pegarlo completo** en el cuadro de la pantalla Tab: la app ignora las líneas que empiezan con `//`, abre la canción y toma el tempo que trae el mensaje.

<br clear="right">

## 12. Preguntas frecuentes

**¿Necesito internet?**
No. Solo para descargar la app y para el aviso de versión nueva.

**¿Por qué la canción suena en otra octava que la original?**
La app mueve la melodía por octavas completas para que quede en el centro de lo que tu Otamatone alcanza. Sigue siendo la misma canción en el mismo tono, salvo que la app avise que tuvo que subirlo o bajarlo para que quepa.

**Las marcas me quedan muy juntas.**
Las notas agudas quedan más juntas en el tallo. Usa **Tono −** unas veces para bajar la canción, o prueba otra posición del interruptor.

**¿Se apaga la pantalla mientras toco?**
No, mientras suena la canción, en Tocar yo y en el modo práctica. El resto del tiempo se apaga como siempre.

**El Afinador o Tocar yo no me escuchan.**
Revisa que OtamaTab tenga permiso de micrófono (Ajustes de Android → Apps → OtamaTab → Permisos), sube el volumen del Otamatone y aléjate del ruido.

**Al abrir un Guitar Pro dice que el archivo está dañado.**
Ábrelo en Guitar Pro (o en un programa compatible) y guárdalo de nuevo como `.gp` o `.gp5`.

**¿El ritmo importado es exacto?**
Sí, para corcheas, semicorcheas, fusas y tresillos (también mezclados). Solo figuras muy poco comunes, como tresillos de fusas, se aproximan a la nota más cercana. Si una canción tiene tresillos, sus notas largas se dibujan con barras más cortas: la duración relativa sigue siendo la correcta.

**¿Puedo usarla con otro instrumento?**
Sirve para cualquier instrumento sin trastes al que le pegues marcas, pero la calibración y el sonido están pensados para el Otamatone.

## 13. Privacidad

- La app no tiene cuentas y no manda datos tuyos a ningún lado. Internet solo se usa para preguntarle a GitHub si hay una versión nueva y para descargarla si aceptas.
- El micrófono solo se usa en Afinador, Calibrar y Tocar yo. El sonido se analiza al momento y nunca se graba.
- Los archivos de Guitar Pro se abren con el selector de archivos de Android: la app solo ve el archivo que eliges.
- Tus tabs y tu calibración se guardan dentro del teléfono y se borran si desinstalas la app. El respaldo es un archivo que guardas tú, donde elijas.
