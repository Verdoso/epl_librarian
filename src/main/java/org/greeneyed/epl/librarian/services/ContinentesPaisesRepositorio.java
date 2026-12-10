package org.greeneyed.epl.librarian.services;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDateTime;
import java.util.Collection;
import java.util.HashMap;
import java.util.Map;

import org.greeneyed.epl.librarian.model.ContinentesPais;
import org.greeneyed.epl.librarian.model.EstadoContinentes;
import org.greeneyed.epl.librarian.model.Pais;
import org.greeneyed.epl.librarian.services.PaisesAutoresRepositorio.ErrorPaisesAutores;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * Guarda en la base de datos de la aplicación ({@link BaseDatosLibrarian}) los
 * continentes de los países encontrados en Wikidata que no están en la lista
 * que se distribuye, y también los países sin continente, para no repetir su
 * búsqueda.
 */
@Component
@Slf4j
@RequiredArgsConstructor(onConstructor = @__({ @Autowired }))
public class ContinentesPaisesRepositorio {

  private static final String LEE_TODOS = "SELECT pais, continentes, estado, actualizado FROM continentes_pais";
  private static final String GUARDA = """
      INSERT INTO continentes_pais (pais, continentes, estado, actualizado)
      VALUES (?, ?, ?, ?)
      ON CONFLICT (pais) DO UPDATE SET
        continentes = excluded.continentes,
        estado = excluded.estado,
        actualizado = excluded.actualizado
      """;

  private final BaseDatosLibrarian baseDatos;

  /**
   * Devuelve todos los países guardados.
   *
   * @return continentes por país; vacío si la base de datos no existe o no se
   *         puede leer
   */
  public Map<String, ContinentesPais> leeTodos() {
    Map<String, ContinentesPais> continentes = new HashMap<>();
    if (!baseDatos.existe()) {
      return continentes;
    }
    try (Connection con = baseDatos.conexion(); PreparedStatement ps = con.prepareStatement(LEE_TODOS); ResultSet rs = ps.executeQuery()) {
      while (rs.next()) {
        ContinentesPais continentesPais = new ContinentesPais(rs.getString(1), Pais.separa(rs.getString(2)),
            EstadoContinentes.valueOf(rs.getString(3)), LocalDateTime.parse(rs.getString(4)));
        continentes.put(continentesPais.pais(), continentesPais);
      }
    } catch (SQLException | RuntimeException e) {
      log.error("Error leyendo los continentes de los países: {}", e.getMessage());
      log.debug("Error detallado", e);
    }
    return continentes;
  }

  /**
   * Guarda los continentes de varios países en una sola transacción, sustituyendo
   * los que ya hubiera.
   *
   * @param continentes países a guardar
   * @throws ErrorPaisesAutores si no se pueden guardar
   */
  public synchronized void guarda(Collection<ContinentesPais> continentes) {
    if (continentes.isEmpty()) {
      return;
    }
    try (Connection con = baseDatos.conexion()) {
      con.setAutoCommit(false);
      try (PreparedStatement ps = con.prepareStatement(GUARDA)) {
        for (ContinentesPais continentesPais : continentes) {
          ps.setString(1, continentesPais.pais());
          ps.setString(2, continentesPais.continentes()
              .isEmpty() ? null : String.join(Pais.SEPARADOR, continentesPais.continentes()));
          ps.setString(3, continentesPais.estado()
              .name());
          ps.setString(4, continentesPais.actualizado()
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
      throw new ErrorPaisesAutores("Error guardando los continentes de " + continentes.size() + " países", e);
    }
  }
}
