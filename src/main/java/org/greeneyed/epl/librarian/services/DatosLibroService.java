package org.greeneyed.epl.librarian.services;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Types;
import java.time.LocalDateTime;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.greeneyed.epl.librarian.model.DatosLibro;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * Guarda los datos propios de los libros (puntuación y notas) en la base de
 * datos de la aplicación ({@link BaseDatosLibrarian}). La base de datos de
 * Calibre no se modifica. La base de datos se crea la primera vez que se guarda
 * algo.
 */
@Service
@Slf4j
@RequiredArgsConstructor(onConstructor = @__({ @Autowired }))
public class DatosLibroService {

  private static final String LEE_TODOS_LOS_DATOS = "SELECT uuid_calibre, puntuacion, notas FROM datos_libro";
  private static final String LEE_DATOS = LEE_TODOS_LOS_DATOS + " WHERE uuid_calibre IN (%s)";
  private static final String GUARDA_DATOS = """
      INSERT INTO datos_libro (uuid_calibre, id_epl, puntuacion, notas, actualizado)
      VALUES (?, ?, ?, ?, ?)
      ON CONFLICT (uuid_calibre) DO UPDATE SET
        id_epl = excluded.id_epl,
        puntuacion = excluded.puntuacion,
        notas = excluded.notas,
        actualizado = excluded.actualizado
      """;
  private static final String BORRA_DATOS = "DELETE FROM datos_libro WHERE uuid_calibre = ?";

  /**
   * Error al leer o guardar los datos propios de los libros.
   */
  public static class ErrorDatosLibro extends RuntimeException {
    private static final long serialVersionUID = 1L;

    ErrorDatosLibro(String mensaje, Throwable causa) {
      super(mensaje, causa);
    }
  }

  private final BaseDatosLibrarian baseDatos;

  /**
   * Devuelve los datos propios guardados de los libros indicados.
   *
   * @param uuids identificadores (uuid de Calibre) de los libros
   * @return datos de los libros que tienen alguno, por uuid
   */
  public Map<String, DatosLibro> obtener(Collection<String> uuids) {
    if (uuids.isEmpty()) {
      return Collections.emptyMap();
    }
    return lee(LEE_DATOS.formatted(String.join(",", Collections.nCopies(uuids.size(), "?"))), uuids);
  }

  /**
   * Devuelve los datos propios guardados de todos los libros.
   *
   * @return datos de los libros que tienen alguno, por uuid
   */
  public Map<String, DatosLibro> obtenerTodos() {
    return lee(LEE_TODOS_LOS_DATOS, List.of());
  }

  private Map<String, DatosLibro> lee(String sentencia,
      Collection<String> uuids) {
    if (!baseDatos.existe()) {
      return Collections.emptyMap();
    }
    Map<String, DatosLibro> datos = new HashMap<>();
    try (Connection con = baseDatos.conexion(); PreparedStatement ps = con.prepareStatement(sentencia)) {
      int indice = 1;
      for (String uuid : uuids) {
        ps.setString(indice++, uuid);
      }
      try (ResultSet rs = ps.executeQuery()) {
        while (rs.next()) {
          datos.put(rs.getString(1), new DatosLibro((Integer) rs.getObject(2), rs.getString(3)));
        }
      }
    } catch (SQLException e) {
      log.error("Error leyendo los datos propios de los libros: {}", e.getMessage());
      log.debug("Error detallado", e);
    }
    return datos;
  }

  /**
   * Valida y guarda los datos propios de un libro. Si no queda ningún dato, borra
   * los que hubiera.
   *
   * @param uuid  identificador (uuid de Calibre) del libro
   * @param idEpl identificador de EPL del libro, o nulo si no se conoce
   * @param datos puntuación y notas; una puntuación 0 equivale a no tener
   *              puntuación
   * @return datos guardados, normalizados, o nulo si se han borrado
   * @throws IllegalArgumentException si los datos no son válidos
   * @throws ErrorDatosLibro          si no se pueden guardar
   */
  public synchronized DatosLibro guardar(String uuid,
      Integer idEpl,
      DatosLibro datos) {
    DatosLibro normalizados = normaliza(datos);
    try (Connection con = baseDatos.conexion()) {
      if (normalizados.isVacio()) {
        borra(con, uuid);
        return null;
      }
      inserta(con, uuid, idEpl, normalizados);
      return normalizados;
    } catch (SQLException e) {
      throw new ErrorDatosLibro("Error guardando los datos propios del libro " + uuid, e);
    }
  }

  /**
   * Comprueba que los datos son válidos y los normaliza: una puntuación 0 pasa a
   * nula y las notas se recortan, quedando nulas si están vacías.
   *
   * @param datos datos a normalizar
   * @return datos normalizados
   * @throws IllegalArgumentException si la puntuación está fuera de rango o las
   *                                  notas son demasiado largas
   */
  static DatosLibro normaliza(DatosLibro datos) {
    Integer puntuacion = datos.getPuntuacion();
    if (puntuacion != null && puntuacion == 0) {
      puntuacion = null;
    }
    if (puntuacion != null && (puntuacion < DatosLibro.PUNTUACION_MINIMA || puntuacion > DatosLibro.PUNTUACION_MAXIMA)) {
      throw new IllegalArgumentException(
          "La puntuación ha de estar entre " + DatosLibro.PUNTUACION_MINIMA + " y " + DatosLibro.PUNTUACION_MAXIMA + ", o ser 0 para quitarla");
    }
    String notas = datos.getNotas() == null ? null
        : datos.getNotas()
            .strip();
    if (notas != null && notas.length() > DatosLibro.LONGITUD_MAXIMA_NOTAS) {
      throw new IllegalArgumentException("Las notas no pueden superar los " + DatosLibro.LONGITUD_MAXIMA_NOTAS + " caracteres");
    }
    return new DatosLibro(puntuacion, notas == null || notas.isEmpty() ? null : notas);
  }

  private static void inserta(Connection con,
      String uuid,
      Integer idEpl,
      DatosLibro datos) throws SQLException {
    try (PreparedStatement ps = con.prepareStatement(GUARDA_DATOS)) {
      ps.setString(1, uuid);
      setEnteroONulo(ps, 2, idEpl);
      setEnteroONulo(ps, 3, datos.getPuntuacion());
      ps.setString(4, datos.getNotas());
      ps.setString(5, LocalDateTime.now()
          .toString());
      ps.executeUpdate();
    }
  }

  private static void borra(Connection con,
      String uuid) throws SQLException {
    try (PreparedStatement ps = con.prepareStatement(BORRA_DATOS)) {
      ps.setString(1, uuid);
      ps.executeUpdate();
    }
  }

  private static void setEnteroONulo(PreparedStatement ps,
      int indice,
      Integer valor) throws SQLException {
    if (valor == null) {
      ps.setNull(indice, Types.INTEGER);
    } else {
      ps.setInt(indice, valor);
    }
  }
}
