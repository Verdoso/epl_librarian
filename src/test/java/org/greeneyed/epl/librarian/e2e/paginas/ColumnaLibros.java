package org.greeneyed.epl.librarian.e2e.paginas;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

/**
 * Columnas de la tabla de libros.
 */
@Getter
@RequiredArgsConstructor
public enum ColumnaLibros {

  /** Título. */
  TITULO("Titulo", "titulo..."),

  /** Colección y volumen. */
  COLECCION("Coleccion", "colección..."),

  /** Autor o autores. */
  AUTOR("Autor", "autor..."),

  /** Idioma. */
  IDIOMA("Idiomas", "idioma..."),

  /** Géneros. */
  GENEROS("Generos", "genero..."),

  /** Fecha de publicación en ePubLibre. */
  PUBLICACION("En epub.", null),

  /** Presencia en la biblioteca de Calibre. */
  CALIBRE("Calibre", null),

  /** Libro descartado. */
  DESCARTE("Descarte", null);

  /** Texto de la cabecera. */
  private final String etiqueta;

  /**
   * Texto de ayuda del campo de filtro, o nulo si la columna no se puede filtrar.
   */
  private final String textoAyudaFiltro;
}
