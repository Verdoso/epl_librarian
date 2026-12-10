package org.greeneyed.epl.librarian.model;

/**
 * Origen de los continentes de un país.
 */
public enum EstadoContinentes {
  /** Revisados a mano en la lista de continentes que se distribuye. */
  REVISADO,
  /** Encontrados en Wikidata, sin revisar. */
  ENCONTRADO,
  /** No se han encontrado en Wikidata. */
  NO_ENCONTRADO
}
