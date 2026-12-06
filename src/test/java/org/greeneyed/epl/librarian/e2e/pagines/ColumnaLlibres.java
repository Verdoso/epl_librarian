package org.greeneyed.epl.librarian.e2e.pagines;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

/**
 * Columnes de la taula de llibres.
 */
@Getter
@RequiredArgsConstructor
public enum ColumnaLlibres {

  /** Títol. */
  TITOL("Titulo", "titulo..."),

  /** Col·lecció i volum. */
  COLLECCIO("Coleccion", "colección..."),

  /** Autor o autors. */
  AUTOR("Autor", "autor..."),

  /** Idioma. */
  IDIOMA("Idiomas", "idioma..."),

  /** Gèneres. */
  GENERES("Generos", "genero..."),

  /** Data de publicació a ePubLibre. */
  PUBLICACIO("En epub.", null),

  /** Presència a la biblioteca de Calibre. */
  CALIBRE("Calibre", null),

  /** Llibre descartat. */
  DESCART("Descarte", null);

  /** Text de la capçalera. */
  private final String etiqueta;

  /** Text d'ajuda del camp de filtre, o nul si la columna no es pot filtrar. */
  private final String textAjudaFiltre;
}
