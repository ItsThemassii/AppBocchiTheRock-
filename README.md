# 🎸 Bocchi Fan — app de fans de *Bocchi the Rock!*

App para Android hecha con cariño por fans de **Bocchi the Rock!**: un juego de ritmo con las canciones
de Kessoku Band, fichas de los personajes, un reproductor con letras y mucho estilo "cuaderno con stickers".

**Versión 1.3.0** · Kotlin + Jetpack Compose · Android 8.0 o superior

<p align="center">
  <img src="docs/capturas/portada.png" width="230" alt="Portada">
  <img src="docs/capturas/elegir_cancion.png" width="230" alt="Elegir canción">
  <img src="docs/capturas/ajustes_oscuro.png" width="230" alt="Ajustes en tema oscuro">
</p>
<p align="center">
  <img src="docs/capturas/juego.png" width="700" alt="Juego de ritmo">
</p>
<p align="center">
  <img src="docs/capturas/resultados.png" width="700" alt="Resultados">
</p>

---

## ✨ Qué tiene

- 🎮 **Juego de ritmo** estilo *Guitar Hero* / *BanG Dream*
  - 5 carriles en perspectiva, en horizontal.
  - **Las notas se crean solas analizando el audio** (no hay que hacerlas a mano).
  - 4 dificultades: Fácil, Normal, Difícil y Experto.
  - Juicios PERFECT / GREAT / GOOD / BAD / MISS, combo, vida y puntuación de hasta 1 000 000 (más lo que ganes en Fever).
  - 🎆 **Fever**: los PERFECT llenan una barra; al activarla, 8 segundos de puntos dobles con luces de concierto.
  - 😳 **Personaje en vivo**: Bocchi (o la integrante que elijas) reacciona en una esquina a cómo vas jugando,
    con tus propias animaciones (o dibujada por código si no las pones).
  - 🎛️ **Modificadores**: espejo, notas al azar, sin perder y muerte súbita.
  - 🐢 **Modo práctica**: canción al 50, 75 o 100 % y repetición de una cuarta parte.
  - 📅 **Reto del día** con racha de días seguidos.
  - 🎯 **Sincronía**: mide si tocas antes o después y lo corrige (útil con Bluetooth).
  - 🎨 Notas con forma **clásica, de púa, de estrella o de cubo**.
  - Cut-ins de Kessoku Band cada 50 de combo, festejo de FULL COMBO / ALL PERFECT y récords por canción.
  - Fondos de concierto animados (uno al azar por canción).
  - 🎮 **Modo mando**: juega con un mando Bluetooth o USB (Xbox, PlayStation o una guitarra de Guitar Hero),
    con los botones de Guitar Hero por defecto: verde A, rojo B, amarillo Y, azul X y naranja LB
    (configurables; Start pausa y continúa).
  - ⌨️ **Modo teclado**: juega con un teclado Bluetooth o USB, con la tecla de cada carril configurable
    (por defecto D F ␣ J K; Esc pausa y Enter continúa).
  - ⭐ Canciones **favoritas** con estrella y filtro, y una tabla de **Puntajes** con los récords de cada
    canción en las 4 dificultades.
  - 📤 **Compartir resultado**: captura con puntuación, rango, dificultad y velocidad para enviarla por
    WhatsApp u otras redes.
- 📒 **Cuaderno de logros** con 18 stickers.
- 💖 **Tu integrante**: elige a una y cambian los colores de la app y quién sale en los combos.
- 🎂 **Cumpleaños** de los personajes en el menú.
- 👥 **Personajes**: 12 fichas con edad, estatura, cumpleaños, seiyū, biografía y curiosidades.
- 🎧 **Reproductor** con la portada de cada canción, aleatorio/repetir y **letras**: el botón *Buscar*
  abre el navegador, pegas la letra y se guarda. Si trae tiempos (LRC), se ilumina al ritmo.
- 🎵 **OST de fondo** en los menús y **sonidos de guitarra** con estrellitas al tocar cada botón.
- 🔄 **Actualizaciones por internet**: al abrir la app se busca una versión nueva en los Releases de GitHub;
  si la hay, avisa, la descarga e instala sin pasar por GitHub (también desde **Ajustes → Buscar actualización**).
- 🌙 **Tema claro y oscuro**, y textos en **español, inglés y japonés** (日本語), incluidas las fichas de los personajes.

---

## 🛠️ Cómo compilarla

**Necesitas:** JDK 17 y el Android SDK 35 (lo trae Android Studio).

```bash
git clone <url-de-este-repositorio>
cd "<carpeta>/BocchiFan"
./gradlew assembleDebug          # en Windows: gradlew.bat assembleDebug
```

El APK queda en `BocchiFan/app/build/outputs/apk/debug/app-debug.apk`.
Para instalarlo en un teléfono conectado por USB:

```bash
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

También puedes abrir la carpeta `BocchiFan/` en **Android Studio** y pulsar ▶ Run.

---

## 📁 Pon tu propio contenido

Por derechos de autor, **este repositorio no incluye música, GIFs ni imágenes del anime**.
La app funciona sin ellos (muestra diseños de reemplazo), pero para la experiencia completa pon tus
archivos en `contenido/` y vuelve a compilar:

| Carpeta | Qué va ahí |
|---|---|
| `contenido/canciones/<Álbum>/` | Canciones (.mp3) para **Jugar** y para el **reproductor**. Una subcarpeta por álbum. |
| `contenido/musica/` | El OST que suena de fondo en los menús. |
| `contenido/imagenes/personajes/` | Retratos: `bocchi.png`, `nijika.png`, `ryo.png`, `kita.png`… |
| `contenido/imagenes/escenario/` | GIFs de fondo del juego (una subcarpeta por escena). |
| `contenido/imagenes/carga/` | GIFs de la pantalla de carga. |
| `contenido/imagenes/derrota/` | GIFs que salen al perder: los de Bocchi sueltos y los de las demás en `nijika`, `ryo` y `kita`. |
| `contenido/imagenes/reacciones/` | Opcional: animaciones del personaje en vivo, en una carpeta por integrante (`bocchi`, `nijika`, `ryo`, `kita`) con `normal1`, `feliz1`, `nerviosa1`, `derretida1`… |
| `contenido/imagenes/bocchi/` | La Bocchi "cute" del menú. |

Cada carpeta tiene un `LEEME.txt` con los detalles. Las fichas de personajes están en
`contenido/datos/personajes.json` y se pueden editar.

---

## 🧭 ¿Cómo está hecha?

Toda la explicación, pensada para principiantes (estructura, cómo funciona el detector de ritmo, el
dibujo en perspectiva, la historia del proyecto…), está en **[ARQUITECTURA.md](ARQUITECTURA.md)**.

```
BocchiFan/       → proyecto Android (código Kotlin + Compose)
contenido/       → música, imágenes y datos que pone cada persona
herramientas/    → BocchiTools.java: genera los sonidos de guitarra y recorta stickers
docs/capturas/   → imágenes de este README
```

Pruebas automáticas (desde `BocchiFan/`):

```bash
./gradlew testDebugUnitTest      # lógica del juego, detector de golpes, letras
./gradlew recordRoborazziDebug   # capturas de todas las pantallas
```

---

## ⚠️ Aviso

Proyecto **de fans, no oficial y sin fines de lucro**, hecho para uso personal.
*Bocchi the Rock!*, sus personajes, su arte y su música pertenecen a sus respectivos dueños
(Aki Hamaji / Houbunsha / Aniplex / CloverWorks). Los datos de los personajes se consultaron en la
[Bocchi the Rock! Wiki](https://bocchi-the-rock.fandom.com/) y las biografías están escritas con
palabras propias. Los sonidos de la app se generaron por síntesis y el diseño es original.
El ícono de la app usa una imagen de Bocchi del anime, recortada como sticker (uso de fans).

---

<p align="center">Hecho con cariño, amor y tiempo xd por <b>Massi</b></p>
