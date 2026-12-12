package org.greeneyed.epl.librarian.services;

import java.io.File;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.List;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * Base de datos SQLite propia de la aplicación, en el mismo directorio que las
 * preferencias. Guarda los datos que no son de Calibre ni de ePubLibre (datos
 * propios de los libros, países de los autores) y lleva su esquema a la última
 * versión la primera vez que se conecta. El fichero se crea la primera vez que
 * se abre una conexión.
 */
@Component
@Slf4j
@RequiredArgsConstructor(onConstructor = @__({ @Autowired }))
public class BaseDatosLibrarian {

  static final String NOMBRE_BDD = "librarian.db";

  /**
   * Sentencias que llevan el esquema de cada versión a la siguiente. Solo se
   * pueden añadir al final.
   */
  private static final List<String> MIGRACIONES = List.of("""
      CREATE TABLE IF NOT EXISTS datos_libro (
        uuid_calibre TEXT PRIMARY KEY,
        id_epl INTEGER,
        puntuacion INTEGER,
        notas TEXT,
        actualizado TEXT NOT NULL
      )
      """, """
      CREATE TABLE IF NOT EXISTS pais_autor (
        nombre TEXT PRIMARY KEY,
        id_wikidata TEXT,
        pais TEXT,
        estado TEXT NOT NULL,
        actualizado TEXT NOT NULL
      )
      """, """
      CREATE TABLE IF NOT EXISTS continentes_pais (
        pais TEXT PRIMARY KEY,
        continentes TEXT,
        estado TEXT NOT NULL,
        actualizado TEXT NOT NULL
      )
      """);

  private static final String CREA_VERSION_ESQUEMA = "CREATE TABLE IF NOT EXISTS version_esquema (version INTEGER NOT NULL)";
  private static final String LEE_VERSION_ESQUEMA = "SELECT MAX(version) FROM version_esquema";
  private static final String GUARDA_VERSION_ESQUEMA = "INSERT INTO version_esquema (version) VALUES (?)";

  private final PreferencesService preferencesService;

  private boolean esquemaActualizado = false;

  /**
   * Indica si la base de datos ya existe, para no crearla solo para leer.
   *
   * @return cierto si el fichero de la base de datos existe
   */
  public boolean existe() {
    return fichero().exists();
  }

  /**
   * Abre una conexión con la base de datos, creándola si no existe y actualizando
   * su esquema si hace falta.
   *
   * @return conexión, que el llamante ha de cerrar
   * @throws SQLException si no se puede crear el directorio, conectar o
   *                      actualizar el esquema
   */
  public Connection conexion() throws SQLException {
    File fichero = fichero();
    if (!fichero.getParentFile()
        .exists()
        && !fichero.getParentFile()
            .mkdirs()) {
      throw new SQLException("No se ha podido crear el directorio " + fichero.getParent());
    }
    Connection con = DriverManager.getConnection("jdbc:sqlite:" + fichero.getAbsolutePath());
    try {
      actualizaEsquema(con);
    } catch (SQLException e) {
      con.close();
      throw e;
    }
    return con;
  }

  private File fichero() {
    return new File(preferencesService.getDirectorioDatos(), NOMBRE_BDD);
  }

  private synchronized void actualizaEsquema(Connection con) throws SQLException {
    if (esquemaActualizado) {
      return;
    }
    try (Statement st = con.createStatement()) {
      st.executeUpdate(CREA_VERSION_ESQUEMA);
      int version;
      try (ResultSet rs = st.executeQuery(LEE_VERSION_ESQUEMA)) {
        version = rs.next() ? rs.getInt(1) : 0;
      }
      for (int siguiente = version; siguiente < MIGRACIONES.size(); siguiente++) {
        st.executeUpdate(MIGRACIONES.get(siguiente));
        guardaVersion(con, siguiente + 1);
        log.info("Esquema de {} actualizado a la versión {}", NOMBRE_BDD, siguiente + 1);
      }
    }
    esquemaActualizado = true;
  }

  private static void guardaVersion(Connection con,
      int version) throws SQLException {
    try (PreparedStatement ps = con.prepareStatement(GUARDA_VERSION_ESQUEMA)) {
      ps.setInt(1, version);
      ps.executeUpdate();
    }
  }
}
