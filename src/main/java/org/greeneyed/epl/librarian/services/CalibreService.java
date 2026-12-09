package org.greeneyed.epl.librarian.services;

import java.io.File;
import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import org.greeneyed.epl.librarian.model.Libro;
import org.greeneyed.epl.librarian.model.LibroCalibre;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.sqlite.SQLiteConfig;

import jakarta.annotation.PostConstruct;
import lombok.Getter;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Service
@Slf4j
@RequiredArgsConstructor(onConstructor = @__({ @Autowired }))
public class CalibreService {

  @Getter
  enum CALIBRE_LANGUAGE {
    spa("Español"), eng("Inglés"), cat("Catalán"), deu("Alemán"), ita("Italiano"), fra("Francés"), epo("Esperanto"), eus("Euskera"), glg("Gallego"),
    por("Portugués"), swe("Sueco");

    private CALIBRE_LANGUAGE(String nombre) {
      this.nombre = nombre;
      this.eplLabel = Libro.flattenToAscii(nombre);
    }

    private final String nombre;
    private final String eplLabel;
  }

  @FunctionalInterface
  public static interface TriFunction<T, U, V, R> {

    R apply(T t,
        U u,
        V v);

    default <K> TriFunction<T, U, V, K> andThen(Function<? super R, ? extends K> after) {
      Objects.requireNonNull(after);
      return (T t,
          U u,
          V v) -> after.apply(apply(t, u, v));
    }
  }

  private final PreferencesService preferencesService;
  private Optional<File> calibreMetadata = null;
  private String url;
  private static final String TODOS_LOS_LIBROS_STMNT = """
       SELECT DISTINCT
       	group_concat(AUT.name, ' & '),
       	BOK.title,
       	BOK.id,
      	LNG.lang_code,
      	IDE.val epl_id,
      	SER.name serie,
      	BOK.series_index,
      	BOK.uuid,
      	RAT.rating,
      	COM.text,
      	(SELECT group_concat(TAG.name, ',')
      	   FROM books_tags_link TAGK
      	   INNER JOIN tags TAG
      	     ON TAG.id = TAGK.tag
      	   WHERE TAGK.book = BOK.id) generos
       FROM books BOK
       INNER JOIN books_authors_link LNK
         ON LNK.book = BOK.id
       INNER JOIN authors AUT
         ON AUT.id = LNK.author
       INNER JOIN books_languages_link LNGK
         ON LNGK.book = BOK.id
       INNER JOIN languages LNG
         ON LNG.id = LNGK.lang_code
       LEFT JOIN (SELECT * FROM identifiers WHERE type='epl') IDE
         ON IDE.book = BOK.ID
       LEFT JOIN books_series_link SERK
         ON SERK.book = BOK.id
       LEFT JOIN series SER
         ON SER.id = SERK.series
       LEFT JOIN books_ratings_link RATK
         ON RATK.book = BOK.id
       LEFT JOIN ratings RAT
         ON RAT.id = RATK.rating
       LEFT JOIN comments COM
         ON COM.book = BOK.id
       GROUP BY BOK.id
       ORDER BY BOK.id, LNK.id
      """;
  private static final String EPG_ID_COLUMN = """
      SELECT id
      FROM custom_columns
      WHERE label = 'epg_id'
      """;
  private static final String TODOS_LOS_LIBROS_EPG_ID_STMNT = """
       SELECT DISTINCT
       	group_concat(AUT.name, ' & '),
       	BOK.title,
       	BOK.id,
      	LNG.lang_code,
      	coalesce(IDE.val,CAST(IDG.value as integer) - 10000000) epl_id_2,
      	SER.name serie,
      	BOK.series_index,
      	BOK.uuid,
      	RAT.rating,
      	COM.text,
      	(SELECT group_concat(TAG.name, ',')
      	   FROM books_tags_link TAGK
      	   INNER JOIN tags TAG
      	     ON TAG.id = TAGK.tag
      	   WHERE TAGK.book = BOK.id) generos
       FROM books BOK
       INNER JOIN books_authors_link LNK
         ON LNK.book = BOK.id
       INNER JOIN authors AUT
         ON AUT.id = LNK.author
       INNER JOIN books_languages_link LNGK
         ON LNGK.book = BOK.id
       INNER JOIN languages LNG
         ON LNG.id = LNGK.lang_code
       LEFT JOIN (SELECT * FROM identifiers WHERE type='epl') IDE
         ON IDE.book = BOK.ID
       LEFT JOIN books_series_link SERK
         ON SERK.book = BOK.id
       LEFT JOIN series SER
         ON SER.id = SERK.series
       LEFT JOIN books_ratings_link RATK
         ON RATK.book = BOK.id
       LEFT JOIN ratings RAT
         ON RAT.id = RATK.rating
       LEFT JOIN comments COM
         ON COM.book = BOK.id
       LEFT JOIN custom_column_%s IDG
         ON IDG.book  = BOK.ID
       GROUP BY BOK.id
       ORDER BY BOK.id, LNK.id
      """;

  private static final String INSERT_EPL_ID = """
      INSERT INTO identifiers
      	(book,type,val)
      VALUES
      	(?,'epl',?)
      """;

  @Getter
  private boolean enabled = false;
  @Getter
  private boolean updating = false;

  @PostConstruct
  public void postConstruct() {
    calibreMetadata = preferencesService.getBDDCalibre();
    if (calibreMetadata.isPresent()) {
      try {
        log.debug("Path to DB: {}", calibreMetadata.get()
            .getCanonicalPath());
        url = "jdbc:sqlite:" + calibreMetadata.get()
            .getCanonicalPath();
        try (Connection con = DriverManager.getConnection(url, sqliteConfig().toProperties());
            PreparedStatement ps = con.prepareStatement("SELECT COUNT(1) FROM books");
            ResultSet rs = ps.executeQuery()) {
          enabled = true;
          log.info("Integraci\u00f3n con Calibre activada{}. ( Detectados {} libros )",
              preferencesService.isUpdatingCalibre() ? "( con actualización )" : "( solo lectura )", rs.getInt(1));
        }
      } catch (Exception e) {
        log.error("Error comprobando integraci\u00f3n con Calibre: {}", e.getMessage());
      }
    }
  }

  private SQLiteConfig sqliteConfig() {
    SQLiteConfig sqLiteConfig = new SQLiteConfig();
    sqLiteConfig.setReadOnly(!preferencesService.isUpdatingCalibre());
    return sqLiteConfig;
  }

  private static CALIBRE_LANGUAGE idiomaCalibre(String languageCode,
      Set<String> idiomasDesconocidos) {
    CALIBRE_LANGUAGE calibreLanguage = null;
    if (languageCode != null) {
      try {
        calibreLanguage = CALIBRE_LANGUAGE.valueOf(languageCode);
      } catch (IllegalArgumentException e) {
        idiomasDesconocidos.add(languageCode);
      }
    }
    return calibreLanguage;
  }

  /**
   * Recorre los libros de Calibre y devuelve cada uno con los identificadores de
   * EPL que le corresponden, ya sea por el identificador guardado o buscándolos
   * por título, autores e idioma. Si Calibre está en modo actualización, guarda
   * el identificador de los libros encontrados con una única coincidencia.
   *
   * @param searchAndUpdateAction búsqueda que, dados título, autores e idioma,
   *                              devuelve los identificadores de EPL coincidentes
   *                              o nulo
   * @return libros de Calibre con sus identificadores de EPL
   */
  public List<LibroCalibre> updateLibros(TriFunction<String, String, CALIBRE_LANGUAGE, List<Integer>> searchAndUpdateAction) {
    List<LibroCalibre> librosCalibre = new ArrayList<>();
    if (enabled) {
      String todosLosLibrosStmnt = sentenciaTodosLosLibros();
      try (Connection con = DriverManager.getConnection(url, sqliteConfig().toProperties());
          PreparedStatement insert = con.prepareStatement(INSERT_EPL_ID);
          PreparedStatement ps = con.prepareStatement(todosLosLibrosStmnt);
          ResultSet rs = ps.executeQuery()) {
        boolean needsToInsert = false;
        Set<String> idiomasDesconocidos = new HashSet<>();
        Set<String> etiquetasIgnoradas = normalizadas(preferencesService.getEtiquetasCalibreIgnoradas());
        while (rs.next()) {
          String autores = rs.getString(1);
          String titulo = rs.getString(2);
          Integer calibreId = (Integer) rs.getObject(3);
          String languageCode = rs.getString(4);
          CALIBRE_LANGUAGE calibreLanguage = idiomaCalibre(languageCode, idiomasDesconocidos);
          String eplId = rs.getString(5);
          List<Integer> idsEpl;
          if (eplId != null) {
            idsEpl = identificadorEplGuardado(eplId, titulo, autores);
          } else {
            idsEpl = searchAndUpdateAction.apply(titulo, autores, calibreLanguage);
            needsToInsert |= preparaInsercion(insert, calibreId, titulo, idsEpl);
          }
          String coleccion = rs.getString(6);
          librosCalibre.add(
              new LibroCalibre(calibreId, titulo, autores, nombreIdioma(calibreLanguage, languageCode), coleccion, volumen(rs.getObject(7)), idsEpl)
                  .withUuid(rs.getString(8))
                  .withPuntuacionCalibre(puntuacion(rs.getObject(9)))
                  .withNotasCalibre(textoPlano(rs.getString(10)))
                  .withGeneros(sinEtiquetasIgnoradas(rs.getString(11), etiquetasIgnoradas)));
        }
        if (!idiomasDesconocidos.isEmpty()) {
          log.warn("Idiomas de Calibre no reconocidos, notifícalos y los añadiremos a la lista: {}", idiomasDesconocidos);
        }
        if (needsToInsert) {
          try {
            insert.executeBatch();
          } catch (SQLException e) {
            log.error("Error actualizando Calibre: {}", e.getMessage());
          }
        }
      } catch (Exception e) {
        log.error("Error comprobando libros en base de datos de Calibre: {}", e.getMessage());
        log.debug("Error detallado", e);
      }
    }
    return librosCalibre;
  }

  private String sentenciaTodosLosLibros() {
    String todosLosLibrosStmnt = TODOS_LOS_LIBROS_STMNT;
    try (Connection con = DriverManager.getConnection(url, sqliteConfig().toProperties());
        Statement findEgpIDColumn = con.createStatement();
        ResultSet rs = findEgpIDColumn.executeQuery(EPG_ID_COLUMN);) {
      if (rs.next()) {
        String columnNumber = rs.getString(1);
        log.info("Detectada columna almacenando el identificador EPG: {}", columnNumber);
        todosLosLibrosStmnt = TODOS_LOS_LIBROS_EPG_ID_STMNT.formatted(columnNumber);
      } else {
        log.info("No se han detectado metadatos extra del plugin de Calibre");
      }
    } catch (Exception e) {
      log.warn("Error averiguando la columna especial del plugin del Calibre: {}", e.getMessage());
    }
    return todosLosLibrosStmnt;
  }

  private static List<Integer> identificadorEplGuardado(String eplId,
      String titulo,
      String autores) {
    try {
      return List.of(Integer.parseInt(eplId));
    } catch (NumberFormatException e) {
      log.error("Error detectando identificador EPL en calibre del libro {} ({}) no tiene el formato correcto () ha de ser un entero: {}", titulo,
          autores, eplId);
      return List.of();
    }
  }

  private boolean preparaInsercion(PreparedStatement insert,
      Integer calibreId,
      String titulo,
      List<Integer> ids) {
    if (ids == null || ids.isEmpty()) {
      return false;
    }
    if (ids.size() > 1) {
      log.warn("El libro {} ({}) de Calibre coincide con varios libros de EPL {}: no se guarda su identificador", titulo, calibreId, ids);
      return false;
    }
    if (!preferencesService.isUpdatingCalibre()) {
      return false;
    }
    Integer detectedEplId = ids.get(0);
    try {
      log.debug("Detectado el libro {} {} -> {} en Calibre", titulo, calibreId, detectedEplId);
      insert.setInt(1, calibreId);
      insert.setInt(2, detectedEplId);
      insert.addBatch();
      return true;
    } catch (SQLException e) {
      log.error("Error actualizando identificador en Calibre: {}({}), {} -> {}", calibreId, titulo, detectedEplId, e.getMessage());
      return false;
    }
  }

  private static BigDecimal volumen(Object indiceSerie) {
    if (indiceSerie instanceof Number numero) {
      BigDecimal volumen = BigDecimal.valueOf(numero.doubleValue())
          .stripTrailingZeros();
      return volumen.scale() < 0 ? volumen.setScale(0) : volumen;
    }
    return null;
  }

  /**
   * Calibre guarda la puntuación de 0 a 10, en medias estrellas: se convierte a
   * estrellas, de 0 a 5. Una puntuación 0 equivale a no tener puntuación.
   */
  private static BigDecimal puntuacion(Object puntuacionCalibre) {
    if (puntuacionCalibre instanceof Number numero && numero.intValue() > 0) {
      return BigDecimal.valueOf(numero.intValue())
          .divide(BigDecimal.valueOf(2))
          .stripTrailingZeros();
    }
    return null;
  }

  /**
   * Calibre guarda las notas en HTML: se convierten a texto plano, conservando
   * los saltos de línea de párrafos y saltos explícitos.
   */
  static String textoPlano(String html) {
    if (html == null) {
      return null;
    }
    String texto = html.replaceAll("(?i)<br\\s*/?>|</p>|</div>|</li>", "\n")
        .replaceAll("<[^>]*>", "")
        .replace("&nbsp;", " ")
        .replace("&lt;", "<")
        .replace("&gt;", ">")
        .replace("&quot;", "\"")
        .replace("&#39;", "'")
        .replace("&amp;", "&")
        .replaceAll("[ \\t]*\n[ \\t]*", "\n")
        .replaceAll("\n{3,}", "\n\n")
        .trim();
    return texto.isEmpty() ? null : texto;
  }

  private static Set<String> normalizadas(Set<String> etiquetas) {
    return etiquetas.stream()
        .map(Libro::flattenToAscii)
        .collect(Collectors.toSet());
  }

  /**
   * Quita de las etiquetas de un libro las que no se han de tratar como géneros,
   * comparándolas sin acentos ni mayúsculas.
   *
   * @param etiquetas             etiquetas del libro separadas por comas, o nulo
   * @param ignoradasNormalizadas etiquetas ignoradas, ya normalizadas
   * @return etiquetas restantes separadas por comas, o nulo si no queda ninguna
   */
  static String sinEtiquetasIgnoradas(String etiquetas,
      Set<String> ignoradasNormalizadas) {
    if (etiquetas == null || ignoradasNormalizadas.isEmpty()) {
      return etiquetas;
    }
    String restantes = Stream.of(etiquetas.split(","))
        .map(String::trim)
        .filter(etiqueta -> !etiqueta.isEmpty() && !ignoradasNormalizadas.contains(Libro.flattenToAscii(etiqueta)))
        .collect(Collectors.joining(","));
    return restantes.isEmpty() ? null : restantes;
  }

  private static String nombreIdioma(CALIBRE_LANGUAGE calibreLanguage,
      String languageCode) {
    return calibreLanguage != null ? calibreLanguage.getNombre() : languageCode;
  }
}
