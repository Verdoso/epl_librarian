package org.greeneyed.epl.librarian.services;

/**
 * Evento que se publica cada vez que se reconstruye la lista de autores, al
 * cargar la biblioteca o sincronizar con Calibre. Los autores nuevos no tienen
 * país.
 */
public record AutoresRecopiladosEvent() {
}
