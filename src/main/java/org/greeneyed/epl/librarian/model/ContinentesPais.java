package org.greeneyed.epl.librarian.model;

import java.time.LocalDateTime;
import java.util.List;

/**
 * Continentes de un país.
 *
 * @param pais        nombre del país, como aparece en el país de los autores
 * @param continentes continentes del país; vacío si no se conocen
 * @param estado      origen de los continentes
 * @param actualizado momento de la búsqueda, o nulo en la lista que se
 *                    distribuye
 */
public record ContinentesPais(String pais, List<String> continentes, EstadoContinentes estado, LocalDateTime actualizado) {

  /**
   * Crea los continentes de un país con una copia inmutable de la lista.
   *
   * @param pais        nombre del país
   * @param continentes continentes del país; nulo equivale a vacío
   * @param estado      origen de los continentes
   * @param actualizado momento de la búsqueda, o nulo
   */
  public ContinentesPais {
    continentes = continentes == null ? List.of() : List.copyOf(continentes);
  }
}
