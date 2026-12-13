# Traducción al Español para Severed Chains (The Legend of Dragoon)

Paquete de traducción al **español neutro latinoamericano** para **Severed Chains 3.0.x** (el port nativo para PC de *The Legend of Dragoon*).

## ¿Qué incluye?
- **Menús, opciones, tiendas, controles y guardado/carga** (`lang/core.es.lang`, `lang/unpacker.es.lang`, `lang/turnorder.es.lang`).
- **Equipamiento, objetos, bienes, hechizos, añadidos y estados alterados** (`lang/lod.es.lang`).
- **Menú principal en español** (`gfx/ui/title_menu.png`: *Nueva Campaña, Continuar, Opciones, Acerca de, Salir*).
- **Más de 13,390 diálogos de la historia de los 4 discos** (`lang/dialogues.es.tsv`), conservando colores, pausas y nombres de personajes.
- **Soporte completo de caracteres españoles** (`á é í ó ú ñ ü ¿ ¡ Á É Í Ó Ú Ñ Ü`) mediante el parche `patch/LodString.java`.

---

## Requisitos
1. Tener **Severed Chains** descargado y ejecutado al menos una vez (para que ya exista la carpeta `jdk25` y hayas descomprimido tus ISOs de EE. UU.).
2. **Cerrar el juego** antes de ejecutar el instalador.

---

## Cómo aplicarlo (paso a paso)

1. Descarga este repositorio (**Code → Download ZIP**) y descomprímelo en cualquier carpeta.
2. Ejecuta **`instalar-espanol.bat`**.
   - Si lo descomprimiste *dentro* de la carpeta de Severed Chains, lo detectará automáticamente.
   - Si lo descomprimiste en otro lado, arrastra la carpeta de Severed Chains a la ventana negra y pulsa **Enter**.
3. Abre Severed Chains normalmente (`launch.bat`).
4. En el menú principal, ve a **Options → User Interface → Language** y selecciona **`español`**.
5. ¡Listo! Tanto los menús como los diálogos de la historia aparecerán en español.

> **Nota sobre actualizaciones:** si actualizas Severed Chains con el actualizador oficial del juego, el `.jar` y el menú principal se restaurarán a la versión original. Solo vuelve a ejecutar `instalar-espanol.bat` (con el juego cerrado) para reaplicar el parche al instante.

---

## Cómo desinstalar
Ejecuta **`desinstalar-espanol.bat`** para restaurar el `.jar` original (`.bak`), el menú principal en inglés (`title_menu.en.png`) y eliminar los archivos de idioma español.

---

## Estructura del paquete
- `lang/*.es.lang` — Traducciones oficiales de interfaz, objetos, equipo, hechizos y añadidos.
- `lang/dialogues.es.tsv` — Diccionario de diálogos de los 4 discos (`inglés<TAB>español`, editable en cualquier editor UTF-8).
- `gfx/ui/title_menu.png` — Imagen del menú de título en español.
- `patch/LodString.java` — Parche ligero que habilita tildes/`ñ`/`¿`/`¡` y traduce diálogos al vuelo cuando el idioma activo es `es`.
- `instalar-espanol.bat` / `desinstalar-espanol.bat` — Instalador y desinstalador automáticos para Windows.
