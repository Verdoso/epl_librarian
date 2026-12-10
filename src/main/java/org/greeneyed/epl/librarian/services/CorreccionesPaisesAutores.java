package org.greeneyed.epl.librarian.services;

import java.io.IOException;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.util.Map;
import java.util.TreeMap;

import org.greeneyed.epl.librarian.model.EstadoPaisAutor;
import org.greeneyed.epl.librarian.model.PaisAutor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import lombok.extern.slf4j.Slf4j;

/**
 * Lleva a la lista inicial del código fuente ({@link SemillaPaisesAutores}) los
 * países que se fijan a mano en desarrollo, para que se incluyan en la próxima
 * versión.
 * <p>
 * Solo actúa si la propiedad {@code actualizar_paises_autores} indica el
 * fichero de la lista, normalmente
 * {@code src/main/resources/paises-autores.tsv.gz}. Un país fijado a mano se
 * guarda en la lista con el estado {@link EstadoPaisAutor#MANUAL}, y borrarlo
 * quita al autor de la lista para que se vuelva a buscar en Wikidata.
 */
@Component
@Slf4j
public class CorreccionesPaisesAutores {

  private final Path fichero;

  /**
   * Crea el registro de correcciones.
   *
   * @param fichero fichero de la lista inicial en el código fuente que se
   *                actualiza, o vacío para no actualizar ninguno
   */
  public CorreccionesPaisesAutores(@Value("${actualizar_paises_autores:}") String fichero) {
    this.fichero = fichero == null || fichero.isBlank() ? null : Path.of(fichero.strip());
  }

  /**
   * Registra en la lista inicial el país fijado a mano de un autor. Un error al
   * escribir la lista solo se registra en el log: el país ya está guardado en la
   * base de datos de la aplicación.
   *
   * @param nombre nombre exacto del autor
   * @param pais   país fijado a mano, o nulo si se ha borrado
   */
  public synchronized void registra(String nombre,
      String pais) {
    if (fichero == null) {
      return;
    }
    try {
      Map<String, PaisAutor> lista = new TreeMap<>(SemillaPaisesAutores.lee(fichero));
      if (aplica(lista, nombre, pais, LocalDateTime.now())) {
        SemillaPaisesAutores.escribe(lista.values(), fichero);
        log.info("Actualizado en {} el país del autor {}: {}", fichero, nombre, pais == null ? "se volverá a buscar" : pais);
      } else {
        log.debug("Sin cambios en {} para el autor {}", fichero, nombre);
      }
    } catch (IOException e) {
      log.error("Error actualizando el país del autor {} en {}: {}", nombre, fichero, e.getMessage());
      log.debug("Error detallado", e);
    }
  }

  /**
   * Aplica a la lista el país fijado a mano de un autor. Al borrarlo, solo se
   * quita el autor si estaba fijado a mano: un país de Wikidata se conserva.
   *
   * @param lista  autores de la lista inicial por nombre; se modifica
   * @param nombre nombre exacto del autor
   * @param pais   país fijado a mano, o nulo si se ha borrado
   * @param ahora  momento de la corrección
   * @return cierto si la lista ha cambiado
   */
  static boolean aplica(Map<String, PaisAutor> lista,
      String nombre,
      String pais,
      LocalDateTime ahora) {
    PaisAutor actual = lista.get(nombre);
    if (actual != null && actual.estado() == EstadoPaisAutor.MANUAL && pais != null && pais.equals(actual.pais())) {
      return false;
    }
    if (pais == null) {
      return actual != null && actual.estado() == EstadoPaisAutor.MANUAL && lista.remove(nombre) != null;
    }
    lista.put(nombre, new PaisAutor(nombre, null, pais, EstadoPaisAutor.MANUAL, ahora));
    return true;
  }
}
