# Vaso de Takumi

App de Android inspirada en **Initial D**. En la serie, Takumi Fujiwara baja el monte Akina
entregando tofu con un vaso de agua en el carro, y tiene que llegar sin regar ni una gota.
Así aprende a manejar suave sin darse cuenta.

Esta app pone ese vaso en tu celular. La idea es **mejorar tu técnica de conducción y dejar de
ser tan brusco al manejar**: frenar progresivo, acelerar con calma y entrar limpio a las curvas.
Si el agua se riega, fuiste brusco.

<p>
  <img src="docs/menu.png" width="240" alt="Menú con el personaje elegido y los 6 niveles">
  <img src="docs/curva.png" width="240" alt="Vaso inclinado en una curva a la izquierda">
  <img src="docs/regando.png" width="240" alt="Vaso regándose al acelerar en curva">
</p>

## Qué hace

- **Vaso 3D** que se inclina con la fuerza G, con agua que chapotea y se riega.
- **Círculo de fuerzas G** en todas las direcciones, con tu máximo en frenada, acelerada y curvas.
  La línea roja punteada marca lo que aguanta el agua que te queda.
- **6 niveles** de dificultad y una clasificación según cuánta agua riegues.

## Niveles

Cuanto más lleno el vaso, menos fuerza aguanta:

| Nivel | Agua | Fuerza sostenida que aguanta |
|---|---|---|
| 1. Iggy | 50 % | 1.71 G |
| 2. Iketani | 65 % | 1.20 G |
| 3. Keisuke | 75 % | 0.86 G |
| 4. Ryosuke | 85 % | 0.51 G |
| 5. Takumi | 92 % | 0.27 G |
| 6. Bunta | 97 % | 0.10 G |

Un movimiento brusco riega antes de llegar a ese límite, porque el agua chapotea.
Empiezas clasificado en el nivel que elegiste y bajas uno por cada 15 ml regados.

## Cómo se usa

1. Pon el celular **vertical** en un soporte firme, con la pantalla hacia ti.
2. Elige un nivel y toca **Arrancar** con el carro quieto: esa posición se toma como el vaso derecho.
3. Maneja suave y, al parar, mira cómo te fue.

## Seguridad

No mires ni toques el celular mientras manejas: revisa el resultado con el carro detenido.
La app es para manejar más suave, no para correr. Respeta los límites de velocidad y las normas de
tránsito. Las medidas son aproximadas.

## Compilar

Necesitas Android Studio con JDK 17 o superior y el SDK de Android 35.
Abre la carpeta del proyecto y ejecútala en un celular con Android 8.0 o superior y acelerómetro
(el giroscopio es opcional, pero mejora el movimiento del agua).

Está hecha en Kotlin, sin dependencias externas en la app.

## Cambiar las imágenes de los personajes

Los retratos incluidos son ilustraciones propias. Para usar tus imágenes, ponlas en
`app/src/main/assets/personajes/` con el nombre del personaje en minúsculas (`takumi.png`, `bunta.jpg`…)
y vuelve a compilar. Sirven `.png`, `.jpg` y `.webp`; se ven mejor en PNG con fondo transparente.

---

Proyecto de fans, sin relación oficial con Initial D ni con sus autores.
