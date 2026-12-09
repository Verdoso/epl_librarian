package org.greeneyed.epl.librarian.e2e.paginas;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

/**
 * Secciones del menú lateral de la aplicación.
 */
@Getter
@RequiredArgsConstructor
public enum Seccion {

  /** Tabla principal de libros. */
  BIBLIOTECA("Biblioteca"),

  /**
   * Libros de la biblioteca de Calibre. Solo aparece con la integración con
   * Calibre habilitada.
   */
  CALIBRE("Calibre"),

  /** Lista de autores. */
  AUTORES("Autores"),

  /** Lista de géneros. */
  GENEROS("Generos"),

  /** Lista de idiomas. */
  IDIOMAS("Idiomas"),

  /** Gráficos. */
  GRAFICOS("Gráficos");

  /** Texto de la opción en el menú. */
  private final String etiqueta;
}
