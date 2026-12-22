# retrojav

Página web retro para jugar juegos estilo J2ME en el navegador.

## Juego incluido

- **Collider 4D** (`juegos/collider-4d.html`) — port HTML5 autocontenido (320x240).

## Estructura

- `index.html` — página principal (catálogo + visor).
- `juegos/` — archivos HTML de los juegos.

## Agregar un juego

1. Copia el archivo `.html` del juego dentro de `juegos/`.
2. En `index.html`, agrega una entrada en el arreglo `JUEGOS`:

```js
const JUEGOS = [
  { nombre: "Collider 4D", url: "juegos/collider-4d.html", desc: "Shooter 3D estilo J2ME (320x240)", icono: "4D" },
  { nombre: "Mi juego", url: "juegos/mi-juego.html", desc: "Descripción corta", icono: "J2" },
];
```

## Publicar en GitHub Pages

1. Crea un repo en GitHub (por ejemplo `retrojav`).
2. Sube estos archivos a la rama `main`.
3. En GitHub: **Settings → Pages → Build and deployment**.
4. En **Source** elige `Deploy from a branch`.
5. Selecciona rama `main` y carpeta `/ (root)`.
6. Guarda. Tu sitio quedará en `https://<tu-usuario>.github.io/retrojav/`.

## Uso local

Abre `index.html` en un navegador, o sirve la carpeta con un servidor estático:

```bash
python3 -m http.server 8000
```

Luego entra a `http://localhost:8000`.
