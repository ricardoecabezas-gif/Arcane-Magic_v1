# Báculo Celestial 2.0 (Celestial Staff) — Forge 1.20.1

Mod para **Minecraft 1.20.1 + Forge 47.x**, compatible con **OptiFine** (con o sin shaders): todo se dibuja con
partículas, entidades y overlays de Forge/vanilla, sin mixins.

## Crafteo
| Objeto | Receta |
|---|---|
| **Vara Cromada** | Palo + Lingote de hierro (sin forma, en cualquier casilla) |
| **Corazón Marino Cristalizado** | Corazón del mar + Diamante (sin forma) |
| **Báculo Celestial** | Fila 1: Hierro · Corazón Marino Cristalizado · Hierro<br>Fila 2: _ · Vara Cromada · _<br>Fila 3: _ · Vara Cromada · _ |

## Cómo se usa
* **L** (con el báculo en la mano) → abre la **rueda de hechizos**. Mueve el ratón hacia el hechizo y haz click,
  o mantén L, apunta y suéltala. Las teclas 1-6 también sirven. ESC cierra sin cambiar.
  (Mientras sostienes el báculo, la L no abre "Progresos". La tecla se puede cambiar en Controles.)
* **Mantén click derecho** → carga el hechizo elegido (aparece su círculo mágico). **Suelta** → lo lanza.
* Abajo a la izquierda se ve el hechizo elegido, su enfriamiento y tu **maná** (100, se recupera 4/s).

## Hechizos
| Hechizo | Rareza | Maná | Qué hace |
|---|---|---|---|
| Estallido Celestial | Mítico | 70 | El original: carga 3 s → explosión de 50x50. Viene aprendido con el báculo. |
| Sanación | Poco común | 20 | Carga 1 s → cura 8 corazones, quita efectos negativos y fuego, regeneración, cura aliados cercanos. Pilar de luz verde. |
| Bola de Fuego | Raro | 25 | Se forma sobre tu cabeza y crece mientras cargas (hasta 2.5 s). Al soltar sale disparada; al chocar explota, prende fuego y deja suelo quemado con bloques de magma. |
| Picos de Hielo | Raro | 25 | Una ola de picos de hielo brota del suelo hacia donde miras (8–18 bloques según la carga) y deja congelados a los enemigos hasta 5 s dentro de un bloque de hielo. |
| Lanza de Tierra | Épico | 30 | Un trozo del suelo sale frente a ti, gira cada vez más rápido y se transforma en un pico; con la carga completa, suelta y sale disparado hacia donde apuntas: **12 de daño (6 corazones)**, ignora armadura. |
| Tormenta del Juicio | Legendario | 100 | Al cargar empieza a llover fuerte y aparece un círculo mágico donde apuntas; cada vez caen más rayos según la carga y aparecen círculos apilados en el cielo. Al soltar caen todos los rayos de golpe → impact frame con "Crimson Moon" → **explosión de 150x150** con la explosión de Megumin (desde el segundo 7 del audio). |

## Grimorios (libros de hechizos)
* Aparecen en cofres de: mazmorras, minas abandonadas, templos del desierto y la jungla, puestos de saqueadores,
  portales en ruinas, naufragios, tesoros enterrados, iglús, ruinas submarinas y templos de aldea
  (y con más probabilidad en bibliotecas de fortalezas, mansiones, ciudades antiguas, bastiones, fortalezas del Nether y ciudades del End).
* **Click derecho** con el libro en la mano → aprendes el hechizo y el libro se consume. Los hechizos aprendidos se conservan al morir.
* En creativo están todos en la pestaña "Báculo Celestial".

## Efectos
* Círculos mágicos texturizados (runas + geometría) que giran en sentidos opuestos y brillan (mezcla aditiva).
* **Impact frames** (inversión de color, fondo negro/blanco con líneas de velocidad) en Tormenta del Juicio,
  Estallido Celestial, Bola de Fuego con carga completa e impacto de la Lanza de Tierra.
  Si eres fotosensible desactívalos con `impactFrames = false`.

## Compilar (obtener el .jar)
1. Instala **JDK 17** (Temurin / Adoptium).
2. En esta carpeta: `gradlew.bat build` (Windows) o `./gradlew build` (Linux/Mac).
3. El mod queda en `build/libs/celestialstaff-2.0.0.jar` → cópialo a `.minecraft/mods`.

Para probarlo: `gradlew runClient`. La primera vez descarga Forge/Minecraft y tarda unos minutos.

## Configuración
* `config/celestialstaff-common.toml`: maná (máximo, regeneración, multiplicador de coste), daño y tamaño de cada hechizo,
  radio de la tormenta (75 = 150x150), si las explosiones rompen bloques, si cambia el clima, libros en cofres...
* `config/celestialstaff-client.toml`: densidad de partículas (baja a 0.3 si va lento), temblor de cámara,
  impact frames, HUD.

## Notas
* La explosión de 150x150 se reparte en ~3 segundos para no congelar el servidor, pero es muy pesada:
  si va lento pon `stormDestroyBlocks = false` (solo daño y efectos) o baja `stormRadius`.
* No se tocan bedrock ni bloques indestructibles, ni chunks sin cargar.
* Los rayos de tu propia tormenta no te dañan y durante tus explosiones recibes resistencia y caída lenta.
