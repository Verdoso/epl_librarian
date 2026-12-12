package org.greeneyed.epl.librarian.services;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDateTime;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.greeneyed.epl.librarian.model.EstadoPaisAutor;
import org.greeneyed.epl.librarian.model.PaisAutor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * Guarda en la base de datos de la aplicación ({@link BaseDatosLibrarian}) el
 * país de los autores, tanto el encontrado en Wikidata como el fijado a mano, y
 * también los autores no encontrados, para no repetir su búsqueda.
 */
@Component
@Slf4j
@RequiredArgsConstructor(onConstructor = @__({ @Autowired }))
public class PaisesAutoresRepositorio {

  private static final String LEE_TODOS = "SELECT nombre, id_wikidata, pais, estado, actualizado FROM pais_autor";
  private static final String LEE = LEE_TODOS + " WHERE nombre IN (%s)";
  private static final String GUARDA = """
      INSERT INTO pais_autor (nombre, id_wikidata, pais, estado, actualizado)
      VALUES (?, ?, ?, ?, ?)
      ON CONFLICT (nombre) DO UPDATE SET
        id_wikidata = excluded.id_wikidata,
        pais = excluded.pais,
        estado = excluded.estado,
        actualizado = excluded.actualizado
      """;
  /** Los resultados de una búsqueda nunca sustituyen un país fijado a mano. */
  private static final String GUARDA_BUSQUEDA = GUARDA + " WHERE pais_autor.estado <> 'MANUAL'";
  private static final String BORRA = "DELETE FROM pais_autor WHERE nombre = ?";

  /**
   * Error al guardar el país de los autores o los continentes de los países.
   */
  public static class ErrorPaisesAutores extends RuntimeException {
    private static final long serialVersionUID = 1L;

    ErrorPaisesAutores(String mensaje, Throwable causa) {
      super(mensaje, causa);
    }
  }

  private final BaseDatosLibrarian baseDatos;

  /**
   * Devuelve todos los autores guardados.
   *
   * @return autores guardados por nombre; vacío si la base de datos no existe o
   *         no se puede leer
   */
  public Map<String, PaisAutor> leeTodos() {
    return lee(LEE_TODOS, List.of());
  }

  /**
   * Devuelve los autores guardados de entre los indicados.
   *
   * @param nombres nombres de los autores
   * @return autores guardados por nombre; vacío si la base de datos no existe o
   *         no se puede leer
   */
  public Map<String, PaisAutor> lee(Collection<String> nombres) {
    if (nombres.isEmpty()) {
      return Map.of();
    }
    return lee(LEE.formatted(String.join(",", Collections.nCopies(nombres.size(), "?"))), nombres);
  }

  private Map<String, PaisAutor> lee(String sentencia,
      Collection<String> nombres) {
    Map<String, PaisAutor> paises = new HashMap<>();
    if (!baseDatos.existe()) {
      return paises;
    }
    try (Connection con = baseDatos.conexion(); PreparedStatement ps = con.prepareStatement(sentencia)) {
      int indice = 1;
      for (String nombre : nombres) {
        ps.setString(indice++, nombre);
      }
      try (ResultSet rs = ps.executeQuery()) {
        while (rs.next()) {
          PaisAutor paisAutor = new PaisAutor(rs.getString(1), rs.getString(2), rs.getString(3), EstadoPaisAutor.valueOf(rs.getString(4)),
              LocalDateTime.parse(rs.getString(5)));
          paises.put(paisAutor.nombre(), paisAutor);
        }
      }
    } catch (SQLException | RuntimeException e) {
      log.error("Error leyendo los países de los autores: {}", e.getMessage());
      log.debug("Error detallado", e);
    }
    return paises;
  }

  /**
   * Guarda el resultado de una búsqueda en una sola transacción, sustituyendo el
   * que ya hubiera de cada autor salvo si su país se ha fijado a mano.
   *
   * @param paises autores a guardar
   * @throws ErrorPaisesAutores si no se pueden guardar
   */
  public void guardaBusqueda(Collection<PaisAutor> paises) {
    guarda(GUARDA_BUSQUEDA, paises);
  }

  /**
   * Guarda el país fijado a mano de un autor, sustituyendo el que hubiera.
   *
   * @param paisAutor autor a guardar
   * @throws ErrorPaisesAutores si no se puede guardar
   */
  public void guardaManual(PaisAutor paisAutor) {
    guarda(GUARDA, List.of(paisAutor));
  }

  private synchronized void guarda(String sentencia,
      Collection<PaisAutor> paises) {
    if (paises.isEmpty()) {
      return;
    }
    try (Connection con = baseDatos.conexion()) {
      con.setAutoCommit(false);
      try (PreparedStatement ps = con.prepareStatement(sentencia)) {
        for (PaisAutor paisAutor : paises) {
          ps.setString(1, paisAutor.nombre());
          ps.setString(2, paisAutor.idWikidata());
          ps.setString(3, paisAutor.pais());
          ps.setString(4, paisAutor.estado()
              .name());
          ps.setString(5, paisAutor.actualizado()
              .toString());
          ps.addBatch();
        }
        ps.executeBatch();
        con.commit();
      } catch (SQLException e) {
        con.rollback();
        throw e;
      }
    } catch (SQLException e) {
      throw new ErrorPaisesAutores("Error guardando el país de " + paises.size() + " autores", e);
    }
  }

  /**
   * Borra el país guardado de un autor, para que se vuelva a buscar.
   *
   * @param nombre nombre del autor
   * @throws ErrorPaisesAutores si no se puede borrar
   */
  public synchronized void borra(String nombre) {
    try (Connection con = baseDatos.conexion(); PreparedStatement ps = con.prepareStatement(BORRA)) {
      ps.setString(1, nombre);
      ps.executeUpdate();
    } catch (SQLException e) {
      throw new ErrorPaisesAutores("Error borrando el país del autor " + nombre, e);
    }
  }
}
