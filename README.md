<div align="center">

<img src="docs/images/logo.svg" width="96" alt="Logotipo de BrisaTV">

# BrisaTV

**Tus listas, tu televisor, sin complicaciones.**

Un reproductor IPTV para Android TV, rápido, elegante y pensado para el control remoto.

[Instalación](#instalación) · [Funciones](#todo-lo-que-puede-hacer) · [Control remoto](#control-remoto) · [Desarrollo](#para-desarrolladores)

<img src="docs/images/inicio.png" width="100%" alt="Inicio de BrisaTV: menú, canal en reproducción y lista de canales">

</div>

Agregue su lista M3U y empiece a ver. BrisaTV la organiza en canales, películas y series, y muestra **todas sus
entradas**, sin filtrarlas por nombre ni por marca.

## ¿Por qué BrisaTV?

- **La imagen no se corta.** Pase de la vista previa a pantalla completa sin que el canal vuelva a cargar.
- **Preparada para listas enormes.** Se prueba con más de 12.000 entradas, y basta mantener una flecha para recorrerlas.
- **Todo desde el control.** Cada función está a pocas pulsaciones, sin puntero ni teclado.
- **La lista sigue ahí.** Si el servidor de la lista no responde, se usa la última copia guardada.

## En un televisor real

<img src="docs/images/en-un-televisor.jpg" width="100%" alt="Foto de BrisaTV funcionando en un televisor, con un canal en vivo en la vista previa">

<sub>Foto de la aplicación en uso con la lista de un servidor doméstico. Los canales y marcas pertenecen a sus titulares y no
están vinculados con el proyecto.</sub>

## Todo lo que puede hacer

### TV en vivo, a su manera

Explore por colección, categoría o país. Guarde sus canales favoritos y fije hasta tres grupos en el menú.

<img src="docs/images/en-vivo.png" width="100%" alt="TV en vivo con grupos, canales y el botón de favoritos">

### Pantalla completa con todo a mano

Cambie de canal, vea qué sigue o guarde un favorito sin dejar de mirar.

<table>
  <tr>
    <td width="50%"><img src="docs/images/reproductor.png" alt="Reproductor con programa actual y botón de favorito"></td>
    <td width="50%"><img src="docs/images/lista-rapida.png" alt="Lista rápida de canales sobre el video"></td>
  </tr>
  <tr>
    <td align="center">Programa actual, el siguiente y favorito</td>
    <td align="center">Lista rápida sobre el video</td>
  </tr>
</table>

### Películas y series

BrisaTV las detecta en su lista, ordena las temporadas y recuerda dónde quedó.

<table>
  <tr>
    <td width="50%"><img src="docs/images/peliculas.png" alt="Catálogo de películas por género"></td>
    <td width="50%"><img src="docs/images/series.png" alt="Ficha de una serie con sus episodios"></td>
  </tr>
  <tr>
    <td align="center">Películas por género</td>
    <td align="center">Series por temporada</td>
  </tr>
</table>

### Guía y destacados

Consulte la programación en una línea de tiempo y retome lo que estaba viendo.

<table>
  <tr>
    <td width="50%"><img src="docs/images/guia.png" alt="Guía de programación por horario"></td>
    <td width="50%"><img src="docs/images/destacados.png" alt="Destacados con la sección Seguir viendo"></td>
  </tr>
  <tr>
    <td align="center">Guía de programación (requiere XMLTV)</td>
    <td align="center">Destacados y Seguir viendo</td>
  </tr>
</table>

<sub>Salvo la foto del televisor, las capturas usan canales, títulos e imágenes de ejemplo. BrisaTV no incluye ese contenido.</sub>

## Instalación

Necesita un equipo con **Android TV 7.0 o posterior**.

1. Copie `brisatv.apk` al televisor, ábralo y permita la instalación cuando Android lo solicite.
2. Entre en **Fuentes** y agregue la dirección `https://` de su lista M3U. La guía XMLTV es opcional.
3. Vuelva a Inicio, elija un canal y pulse **OK**. Pulse **OK** otra vez para verlo a pantalla completa.

> [!TIP]
> Para actualizar, instale el APK nuevo **sobre el anterior**. Si lo desinstala, perderá favoritos, historial y fuentes.

## Control remoto

| Dónde | Tecla | Acción |
|-------|-------|--------|
| **Listas** | Mantener OK en un canal o título | Agregar o quitar de Favoritos |
| | Mantener ↑ o ↓ en una lista larga | Avanzar rápido |
| **TV en vivo** | → sobre un canal | Ir al botón de favorito |
| | Mantener OK en un grupo | Fijarlo en el menú |
| **Viendo un canal** | ↑ ↓ o teclas de canal | Cambiar de canal |
| | Números | Ir directo a un canal |
| | ← | Abrir la lista rápida |
| | → y luego OK | Agregar o quitar de Favoritos |
| **Viendo una película** | OK | Pausar o reproducir |
| | ← → | Saltar; mantenga para ir más rápido |
| | ↓ y luego OK | Agregar o quitar de Favoritos |

**Atrás** vuelve a Inicio desde cualquier sección.

## Solución de problemas

| Lo que ve | Qué significa |
|-----------|---------------|
| **No compatible** | El canal usa un protocolo distinto de HTTP o HTTPS, como RTMP. Aparece en la lista, pero no se reproduce. |
| **No se pudo acceder a la transmisión** | El servidor del canal está caído, rechaza la conexión o hay un problema de red. |
| **Este dispositivo no puede reproducir la transmisión** | El formato no es compatible o la señal está protegida. |
| **Solo funcionan direcciones https://** | Las listas y guías deben usar HTTPS. Los canales que contienen pueden usar HTTP. |
| Un canal sin logotipo | Los logotipos solo se cargan por HTTPS. |

## Uso responsable

- BrisaTV **no proporciona canales**. Solo trae una pequeña lista de demostración con transmisiones públicas de prueba.
- Agregue únicamente fuentes cuyo contenido tenga derecho a ver.
- No elude DRM, autenticación ni suscripciones.
- Las transmisiones HTTP no van cifradas: [qué implica](docs/http-playback-review.md) (en inglés).

---

## Para desarrolladores

Kotlin, Compose para TV y Media3, con arquitectura hexagonal en dos módulos:

| Módulo | Contenido |
|--------|-----------|
| `:core` | Kotlin puro: reglas de dominio, puertos, casos de uso y lectores de M3U y XMLTV. |
| `:app` | Interfaz por función, sistema de diseño en `shared/design` y adaptadores en `shared/data`. |

### Compilar y probar

Requiere JDK 17 o posterior y el SDK de Android con la plataforma 37.2 y build tools 36.0.0. Indique la ruta del SDK en
`local.properties` (`sdk.dir=...`) o en `ANDROID_HOME`.

```bash
./gradlew :core:test
./gradlew :app:testDebugUnitTest   # pruebas con control remoto; genera app/build/screenshots
./gradlew :app:assembleRelease     # app/build/outputs/apk/release/app-release.apk
```

> [!WARNING]
> La versión release se firma **temporalmente con la clave de depuración local**. Cree una clave propia antes de
> distribuirla; cambiarla obliga a desinstalar la aplicación.

<details>
<summary><b>Publicar en el servidor doméstico</b></summary>

1. Suba `versionCode` y `versionName` en `app/build.gradle.kts`; luego pruebe y compile.
2. Ejecute `bash deploy/package.sh`, que crea `dist/brisatv-web.tar.gz` con el APK, la página de descarga y las sumas.
3. Copie ese archivo al servidor y descomprímalo.
4. Ejecute `bash brisatv-web/install.sh --dry-run` para revisar los cambios y `--apply` para publicar.

El instalador comprueba las sumas y guarda la versión anterior en `~/homelab-backups/brisatv`.

</details>

<details>
<summary><b>Decisiones de diseño</b></summary>

- `AppContainer` conecta todo a mano y `Catalog` guarda los canales y la guía que comparten las pantallas.
- Hay un solo reproductor: `PlaybackSession` decide qué se ve y `PlaybackStage` dibuja la única superficie de video.
- Una entrada es en vivo salvo que tenga una duración `#EXTINF` positiva o la dirección de un archivo de video. En ese
  caso es una película, o un episodio si el nombre contiene `S01E02` o `1x02`.
- `:core` evita las API de JVM que faltan en Android 7, como `java.time` y StAX.

</details>

<details>
<summary><b>Lista del servidor doméstico</b></summary>

«Toshiba HomeLab IPTV» (`HomeLab` en `:core`) se agrega una vez a cada instalación. Es la única lista que se descarga sin
HTTPS: la aplicación compara la dirección completa y nunca sigue sus redirecciones.

- La copia guardada se muestra al instante y se revalida con su ETag.
- Los grupos se separan con `;`. Los prefijos `Catalogo - `, `País - ` y `Categoría - ` se convierten en colecciones, países
  y categorías; el código de país sale del final del tvg-id. Sin prefijos, cada valor es una categoría.
- Todas las entradas se muestran. Las de protocolos no compatibles se marcan, y una opción de Fuentes, desactivada de forma
  predeterminada, permite ocultarlas.

</details>

## Créditos

*Big Buck Bunny*, *Sintel* y *Tears of Steel* © Blender Foundation, CC BY 3.0, desde los servidores públicos de prueba de
Mux, Shaka Player y Unified Streaming; y las transmisiones HLS de muestra de Apple. La tipografía Figtree se distribuye bajo
la SIL Open Font License (véase `app/src/main/assets/licenses`).
