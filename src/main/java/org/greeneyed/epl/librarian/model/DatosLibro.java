package org.greeneyed.epl.librarian.model;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonInclude.Include;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Datos propios que el usuario guarda de un libro: su puntuación y sus notas.
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@JsonInclude(Include.NON_NULL)
public class DatosLibro {

  /** Puntuación mínima, en estrellas. */
  public static final int PUNTUACION_MINIMA = 1;

  /** Puntuación máxima, en estrellas. */
  public static final int PUNTUACION_MAXIMA = 5;

  /** Longitud máxima de las notas, en caracteres. */
  public static final int LONGITUD_MAXIMA_NOTAS = 4000;

  private Integer puntuacion;

  private String notas;

  /**
   * Indica si no hay ningún dato guardado.
   *
   * @return verdadero si no hay puntuación ni notas
   */
  @JsonIgnore
  public boolean isVacio() {
    return puntuacion == null && (notas == null || notas.isBlank());
  }
}
