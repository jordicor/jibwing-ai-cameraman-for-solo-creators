# Jibwing — Operador de cámara con IA para creadores en solitario

**Tu equipo de rodaje. Incluso cuando grabas en solitario.**

[English](README.md) · **Español** · [日本語](README.ja.md) · [한국어](README.ko.md) · [Deutsch](README.de.md)

[![Claudia graba sola en una azotea: su IA le sugiere medio paso hacia la luz, hace zoom 2x y empieza a grabar](docs/images/jibwing-rooftop.webp)](https://youtu.be/0fi3qzldwiQ)

Cuando te grabas a ti mismo, estás justo en el único sitio desde el que no puedes juzgar el plano. Jibwing te pone una IA detrás de la cámara. Mira a través de tu DJI Osmo Pocket 3, tú le hablas por los auriculares y la conversación sigue mientras te colocas en tu marca. Puedes preguntarle cómo te da la luz en la cara y, un minuto después, pedirle que suba un poco el encuadre y empiece a grabar.

La IA es uno de los modelos punteros, el que tú elijas: Claude, Gemini, GPT o Grok. Le hablas como le hablarías a alguien de tu equipo, del plano o de cualquier otra cosa, y no hay comandos que aprender.

Jibwing es una app de Android más un pequeño servidor que montas tú. Es libre y de código abierto, con licencia MIT, y usa tu propia cuenta de IA, así que pagas directamente al proveedor por lo que uses.

## Míralo en acción

| <a href="https://youtu.be/0fi3qzldwiQ"><img src="docs/images/ad-rooftop.jpg" width="230" alt="One-woman crew: Claudia graba sola en una azotea"></a> | <a href="https://youtu.be/0EyBk-kMTGQ"><img src="docs/images/ad-scout.jpg" width="230" alt="Where should I film? Claudia busca sitio en un parque con su IA"></a> | <a href="https://youtube.com/shorts/C7TV2X1HXIY"><img src="docs/images/ad-whisper.jpg" height="129" alt="Shhh... Claudia le susurra a su IA en una biblioteca"></a> |
| --- | --- | --- |
| **En la azotea** (0:29). Mochi le sugiere medio paso hacia la luz. Claudia pide zoom 2x y que empiece a grabar, y Mochi confirma que la toma se ha guardado. | **Buscando un sitio tranquilo** (0:54). Prueban un banco a contraluz, una fuente ruidosa y unas escaleras más tranquilas. Antes de seguirla, Mochi le pide que levante cuatro dedos. | **Un susurro en la biblioteca** (0:15). Desde el otro lado de la sala, Claudia susurra «Mochi… closer» por sus auriculares. El encuadre se cierra y solo ella oye la respuesta. |

Mochi es el nombre del asistente en estos vídeos. Al tuyo le pones el nombre que quieras y lo llamas por ese nombre.

### Are We Rolling?

<a href="https://youtu.be/SBn1annhzdc"><img src="docs/images/are-we-rolling.jpg" width="720" alt="Are We Rolling?, el videoclip de Claudia"></a>

Claudia también ha sacado una canción de todo esto. [**Are We Rolling?**](https://youtu.be/SBn1annhzdc) (2:54) es su videoclip completo, grabado por ella sola en una azotea al atardecer, en un callejón de Seúl, en una calle de Tokio de noche, en un parque y en una biblioteca. Atento a las palomas.

## Qué puede hacer

Jibwing conecta el modelo con la cámara, los micrófonos y el móvil. Quien piensa es el propio modelo, así que puede comentar tu guion, razonar sobre una escena, contestarte algo que no tenga nada que ver con grabar o buscarlo en internet. Cuando tiene que actuar, usa las herramientas de Jibwing: echa un vistazo nuevo, mide la imagen o el sonido, mueve la Pocket, empieza a grabar y comprueba el resultado antes de decirte que ha funcionado.

### Una conversación de verdad

Llámalo por su nombre, interrúmpelo a media frase y sigue preguntando como harías con una persona. Puedes pasarte diez minutos con tu introducción y luego decir «vale, un poco más cerca y graba» sin cambiar de modo. Pídele que recuerde una nota sobre el sitio y la tendrá la próxima vez. También conoce la app: pregúntale qué sabe hacer o dónde está un ajuste y te contesta con la guía de Jibwing, en tu idioma.

### Mide el plano

«¿Qué tal me da la luz en la cara?» Toma una imagen nueva de la Pocket y la mide: histogramas RGB y de luminancia, cuánta imagen cae en sombras o en altas luces, el brillo en una cuadrícula de 3x3 y el detalle de bordes. Puede comparar tu cara con el fondo para explicarte por qué un sitio a contraluz no funciona y luego sugerirte dónde ponerte.

### Escucha el sitio

«¿Hay mucho ruido aquí?» Graba 30 segundos de sonido ambiente, o 60 si el ruido va y viene, y si quieres también una muestra de tu voz. Te da el nivel, los picos y las bandas de frecuencia, y te dice qué micrófono ha medido. El análisis se hace en tu servidor. Compara la fuente y las escaleras con números antes de elegir.

### Maneja la Pocket 3

Giro horizontal y vertical, zoom y parada. Por wifi inicia y detiene la grabación de la propia Pocket en la microSD, comprueba que de verdad está grabando y después confirma que la toma se ha guardado. Mientras la Pocket graba, el asistente se aparta para que tu narración quede fuera de la conversación, y solo vuelve a responder si haces una pausa y lo llamas por su nombre. Lee y cambia ajustes como la exposición y el balance de blancos, y los vuelve a leer para confirmar el cambio. Si el encuadre puede mejorar, o bien mueve la cámara por su cuenta o bien te pide que te muevas tú, porque sabe que la Pocket puede girar, inclinarse y hacer zoom, pero no mover el trípode. Con la Pocket conectada por USB como webcam tienes la vista previa, el giro horizontal y vertical y el encuadre manual.

### Sigue a quien se lo pide

Antes de activar ActiveTrack, te pide que levantes un número aleatorio de dedos para saber a quién seguir. Guarda una referencia de tu cara solo para esa sesión y, cuando la Pocket fija el seguimiento, revisa una imagen nueva: tiene que haber una sola cara en el recuadro de seguimiento, y ser la correcta. Si esa comprobación falla, deja de seguir. «Sígueme otra vez» te recupera. Para seguir un objeto («sigue a ese globo rojo»), lo localiza en una vista nueva y te pide que lo confirmes diciendo un código de dos cifras.

### Explora la escena y recupera un plano

Con el trípode quieto, la Pocket puede recorrer unos 240 grados en seis vistas, volver al punto de partida y guardar un mapa de la escena durante la sesión. Más tarde, con «vuelve a las escaleras» gira hacia allí y echa un vistazo nuevo para comprobar el encuadre. Si activas las imágenes de sugerencia en el servidor, también puede crear una imagen de una pose o una composición sugerida a partir de la vista actual y mostrarla en tu móvil, donde con un toque se reduce a una esquina para compararla con el plano en directo.

### Tú eliges cómo oye, habla y ve

El micrófono y la salida de voz de la IA se eligen por separado. Usa los auriculares para las dos cosas y nadie más la oirá. ¿Diriges a tus amigos en una quedada? Pon su voz en el altavoz del móvil para que les diga a todos dónde colocarse, mientras tú le sigues hablando por los auriculares. También puedes pedirle que cambie durante la conversación.

Además de la Pocket, puede mirar por la cámara delantera o trasera del móvil si se lo permites. Enséñale el entorno con el móvil mientras la Pocket mantiene el plano. Con Gemini Live puedes elegir turnos rápidos, más de 70 idiomas con razonamiento opcional o conversación continua dúplex, y activar el asesoramiento visual: la IA recibe hasta una imagen de la Pocket por segundo (incluso mientras habla en modo dúplex) y habla por su cuenta cuando ve algo que merece la pena corregir.

## Cómo funciona

```mermaid
flowchart LR
    pocket["DJI Osmo Pocket 3"] <-->|"wifi + Bluetooth, o USB"| phone["Móvil Android<br/>app Jibwing"]
    earbuds["Tus auriculares"] <-->|"voz"| phone
    phone <-->|"WebSocket seguro"| server["Tu servidor<br/>Jibwing + Opticnerve"]
    server <-->|"tu clave de API"| ai["El proveedor de IA que elijas<br/>Claude, Gemini, GPT, Grok"]
```

La app maneja la Pocket y lleva el audio de la conversación. Tu servidor guarda las claves de API, reconoce el nombre del asistente antes de abrir una conversación, hace las mediciones de imagen y sonido, y habla con el proveedor de IA. El móvil solo recibe un token de emparejamiento. La Pocket graba tu vídeo en su propia microSD.

## Tus datos

Jibwing no tiene cuenta ni servicio en la nube propio: funciona en tu móvil y en tu servidor. Para hablar contigo y ver el plano, envía al proveedor de IA que elegiste, con tu cuenta, el audio, las imágenes y las instrucciones que necesita. El reconocimiento de su nombre y la comparación de caras para el seguimiento se hacen en tu servidor, y la referencia facial se guarda en memoria solo durante esa sesión.

## Empieza

**Qué necesitas**

- Un móvil con Android 13 o superior. No hay app para iOS.
- Una DJI Osmo Pocket 3.
- Un ordenador o servidor tuyo con Python 3.11+, [uv](https://docs.astral.sh/uv/) y ffmpeg. El móvil llega a él a través de una dirección HTTPS/WSS de confianza: tu propio certificado, un proxy inverso o un túnel.
- Una cuenta en un proveedor de IA. La guía usa ElevenLabs Agents, que con una sola clave cubre la escucha, el modelo (Claude por defecto) y la voz. Gemini Live y OpenAI Realtime también funcionan, igual que xAI, aunque Grok no puede ver imágenes. Gemini y Grok buscan en internet por su cuenta; Claude y GPT buscan a través de un plan de ChatGPT con la sesión iniciada en tu servidor con `jibwing chatgpt login`.

Jibwing en sí es gratis. Tu proveedor de IA te cobra por lo que uses. Hoy montar el servidor requiere algo de trabajo, y más adelante puede llegar una opción alojada «enchufar y listo» para quien prefiera ahorrárselo. Alojándolo tú tienes todo lo que hace Jibwing.

Probado con los móviles Galaxy S25 Ultra y Galaxy S22 Ultra, una DJI Osmo Pocket 3 y unos Galaxy Buds3 Pro.

**Instalación**

Instala el servidor y su motor desde la versión publicada:

```sh
uv tool install "jibwing @ https://github.com/jordicor/jibwing-ai-cameraman-for-solo-creators/archive/refs/tags/v0.2.1.zip"
```

Después instala en tu móvil el APK de esa misma [versión en GitHub](https://github.com/jordicor/jibwing-ai-cameraman-for-solo-creators/releases). Con la ruta HTTPS/WSS lista, configura y arranca el servidor (sustituye la dirección y la ruta del archivo):

```sh
jibwing setup --hearing                 # local recognition of the assistant's name
jibwing secrets set ELEVENLABS_API_KEY  # asks for the key with hidden input
jibwing models fetch                    # face models, only needed for person following
jibwing start --gateway --provider elevenlabs --public-url wss://YOUR_SERVER/session --pairing-file /YOUR_PRIVATE_DIRECTORY/jibwing-pairing.json
```

Importa el archivo de emparejamiento en la app, conecta la Pocket, empieza una conversación y di el nombre del asistente. La [guía de primeros pasos](docs/getting-started.md) explica cada paso, incluidos la ruta segura y los demás proveedores.

## Documentación

- [Primeros pasos](docs/getting-started.md): servidor, pasarela segura, agente de ElevenLabs y compilación de Android.
- [La app de Android](docs/app.md): sus pantallas, la configuración y el audio.
- [Referencia del acompañante](docs/companion.md): la conversación, sus proveedores y las herramientas de la IA.

Estas guías están en inglés.

Jibwing es un pequeño paquete de Python fijado a Opticnerve v0.3.0, más la app de Android. [Opticnerve](https://github.com/jordicor/opticnerve) es el motor abierto que conecta los ojos de una cámara con cerebros de IA, y [MyCamIsAlive](https://github.com/jordicor/mycamisalive) lo usa para cámaras domésticas. Nada del motor queda bloqueado.

## Licencia y contribuciones

MIT. Los modelos y las dependencias de terceros mantienen sus propias licencias: el modelo facial ArcFace que se usa para seguir a personas solo admite uso no comercial. Jibwing es un proyecto independiente, sin relación con DJI ni respaldo suyo. DJI, Osmo y ActiveTrack son marcas de SZ DJI Technology Co., Ltd., y los demás nombres de productos pertenecen a sus dueños.

Los errores, las ideas y las experiencias de rodajes reales son bienvenidos en [issues](https://github.com/jordicor/jibwing-ai-cameraman-for-solo-creators/issues), igual que los pull requests.

## Quién está detrás

**Un laboratorio de OjoCentauri.** OjoCentauri es la división de IA de Acerting Art Inc., con sede en Florida. Jibwing es obra de [Jordi Cor](https://jordicor.com).

Jordi graba sonido en exteriores, normalmente solo, con una cabeza binaural Neumann KU100 y cámaras de cine. Ese es el trabajo que hay detrás de Acerting Art en YouTube (433.000 suscriptores, más de 318 millones de visualizaciones). Además, fue consultor YouTube Certified y trabajó con más de 30 canales, entre ellos el del FC Barcelona. Jibwing es el equipo de rodaje que nunca tuvo.

Sigue el desarrollo: [YouTube](https://youtube.com/@JordiCor) · [LinkedIn](https://www.linkedin.com/in/jordicor/) · [X](https://x.com/jordicor)

Más del laboratorio: [GranSabio](https://gransabio.jordicor.com), además de Aurvek, Axiotheon, KatariShoji y Atagia en [jordicor.com](https://jordicor.com).
