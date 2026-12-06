package org.greeneyed.epl.librarian.e2e.pagines;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

/**
 * Seccions del menú lateral de l'aplicació.
 */
@Getter
@RequiredArgsConstructor
public enum Seccio {

  /** Taula principal de llibres. */
  BIBLIOTECA("Biblioteca"),

  /** Llista d'autors. */
  AUTORS("Autores"),

  /** Llista de gèneres. */
  GENERES("Generos"),

  /** Llista d'idiomes. */
  IDIOMES("Idiomas"),

  /** Gràfics. */
  GRAFICS("Gráficos");

  /** Text de l'opció al menú. */
  private final String etiqueta;
}
