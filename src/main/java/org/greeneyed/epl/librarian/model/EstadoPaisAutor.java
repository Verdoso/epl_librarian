package org.greeneyed.epl.librarian.model;

/**
 * Resultado de la búsqueda del país de un autor.
 */
public enum EstadoPaisAutor {
  /** Se ha encontrado un único autor con país. */
  ENCONTRADO,
  /** No se ha encontrado el autor, o no tiene país. */
  NO_ENCONTRADO,
  /** Hay varios autores con ese nombre y no se puede saber cuál es. */
  AMBIGUO,
  /**
   * El país lo ha fijado a mano el usuario o, en la lista inicial, se ha
   * corregido en desarrollo; no se vuelve a buscar.
   */
  MANUAL;

  /**
   * Indica si la búsqueda se puede repetir pasado un tiempo, por si la fuente se
   * ha completado.
   *
   * @return cierto para los autores no encontrados o ambiguos
   */
  public boolean esReintentable() {
    return this == NO_ENCONTRADO || this == AMBIGUO;
  }
}
