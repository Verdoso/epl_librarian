package org.greeneyed.epl.librarian.services;

import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.io.OutputStreamWriter;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.Collection;
import java.util.Comparator;
import java.util.Map;
import java.util.TreeMap;
import java.util.zip.GZIPInputStream;
import java.util.zip.GZIPOutputStream;

import org.greeneyed.epl.librarian.model.EstadoPaisAutor;
import org.greeneyed.epl.librarian.model.PaisAutor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import lombok.extern.slf4j.Slf4j;

/**
 * Lista inicial del país de los autores del catálogo, generada en desarrollo y
 * distribuida con la aplicación ({@value #RECURSO}), para que cada usuario solo
 * busque en Wikidata los autores nuevos.
 * <p>
 * Es un fichero de texto comprimido con gzip, con una línea por autor y los
 * campos separados por tabuladores: nombre, identificador de Wikidata, país,
 * estado y fecha de la búsqueda. Los campos vacíos son nulos. Las líneas que
 * empiezan por {@code #} son comentarios. Los autores con estado
 * {@link EstadoPaisAutor#MANUAL} son correcciones hechas en desarrollo.
 */
@Component
@Slf4j
public class SemillaPaisesAutores {

  /** Recurso del classpath con la lista inicial que se distribuye. */
  public static final String RECURSO = "paises-autores.tsv.gz";

  private static final String SEPARADOR = "\t";
  private static final String COMENTARIO = "#";
  private static final String CABECERA = "# nombre\tid_wikidata\tpais\testado\tfecha";
  private static final int CAMPOS = 5;

  private final String recurso;
  private volatile Map<String, PaisAutor> entradas;

  /**
   * Crea la lista inicial a partir de un recurso del classpath.
   *
   * @param recurso nombre del recurso; por defecto, {@value #RECURSO}
   */
  public SemillaPaisesAutores(@Value("${lista_inicial_paises_autores:" + RECURSO + "}") String recurso) {
    this.recurso = recurso;
  }

  /**
   * Devuelve los autores de la lista inicial, leyéndola la primera vez.
   *
   * @return autores por nombre; vacío si la aplicación no incluye la lista o no
   *         se puede leer
   */
  public Map<String, PaisAutor> entradas() {
    Map<String, PaisAutor> leidas = entradas;
    if (leidas == null) {
      synchronized (this) {
        if (entradas == null) {
          entradas = leeRecurso();
        }
        leidas = entradas;
      }
    }
    return leidas;
  }

  private Map<String, PaisAutor> leeRecurso() {
    try (InputStream contenido = SemillaPaisesAutores.class.getClassLoader()
        .getResourceAsStream(recurso)) {
      if (contenido == null) {
        log.info("La aplicación no incluye la lista inicial de países de los autores ({})", recurso);
        return Map.of();
      }
      Map<String, PaisAutor> leidas = lee(contenido);
      log.info("Leída la lista inicial con el país de {} autores", leidas.size());
      return leidas;
    } catch (IOException e) {
      log.error("Error leyendo la lista inicial de países de los autores: {}", e.getMessage());
      log.debug("Error detallado", e);
      return Map.of();
    }
  }

  /**
   * Lee una lista de países de autores comprimida. Las líneas mal formadas se
   * ignoran.
   *
   * @param entrada contenido comprimido con gzip
   * @return autores por nombre, ordenados por nombre
   * @throws IOException si no se puede leer o descomprimir
   */
  public static Map<String, PaisAutor> lee(InputStream entrada) throws IOException {
    Map<String, PaisAutor> leidas = new TreeMap<>();
    try (BufferedReader lector = new BufferedReader(new InputStreamReader(new GZIPInputStream(entrada), StandardCharsets.UTF_8))) {
      String linea;
      while ((linea = lector.readLine()) != null) {
        if (!linea.isBlank() && !linea.startsWith(COMENTARIO)) {
          PaisAutor paisAutor = interpretaLinea(linea);
          if (paisAutor == null) {
            log.warn("Línea ignorada de la lista de países de los autores: {}", linea);
          } else {
            leidas.put(paisAutor.nombre(), paisAutor);
          }
        }
      }
    }
    return leidas;
  }

  private static PaisAutor interpretaLinea(String linea) {
    String[] campos = linea.split(SEPARADOR, -1);
    if (campos.length != CAMPOS || campos[0].isBlank()) {
      return null;
    }
    try {
      return new PaisAutor(campos[0], nuloSiVacio(campos[1]), nuloSiVacio(campos[2]), EstadoPaisAutor.valueOf(campos[3]), LocalDate.parse(campos[4])
          .atStartOfDay());
    } catch (IllegalArgumentException | DateTimeParseException e) {
      return null;
    }
  }

  /**
   * Lee una lista de países de autores comprimida de un fichero.
   *
   * @param fichero fichero de la lista
   * @return autores por nombre, ordenados por nombre; vacío si el fichero no
   *         existe
   * @throws IOException si no se puede leer o descomprimir
   */
  public static Map<String, PaisAutor> lee(Path fichero) throws IOException {
    if (!Files.exists(fichero)) {
      return new TreeMap<>();
    }
    try (InputStream entrada = Files.newInputStream(fichero)) {
      return lee(entrada);
    }
  }

  /**
   * Escribe una lista de países de autores comprimida, ordenada por nombre.
   *
   * @param paises autores a escribir
   * @param salida destino del contenido comprimido con gzip
   * @throws IOException si no se puede escribir
   */
  public static void escribe(Collection<PaisAutor> paises,
      OutputStream salida) throws IOException {
    try (Writer escritor = new BufferedWriter(new OutputStreamWriter(new GZIPOutputStream(salida), StandardCharsets.UTF_8))) {
      escritor.write(CABECERA);
      escritor.write('\n');
      for (PaisAutor paisAutor : paises.stream()
          .sorted(Comparator.comparing(PaisAutor::nombre))
          .toList()) {
        escritor.write(String.join(SEPARADOR, limpia(paisAutor.nombre()), limpia(paisAutor.idWikidata()), limpia(paisAutor.pais()), paisAutor.estado()
            .name(),
            paisAutor.actualizado()
                .toLocalDate()
                .toString()));
        escritor.write('\n');
      }
    }
  }

  /**
   * Escribe una lista de países de autores comprimida en un fichero,
   * sustituyéndolo de una vez para no dejarlo a medias si falla.
   *
   * @param paises  autores a escribir
   * @param fichero fichero de la lista; se crea su directorio si no existe
   * @throws IOException si no se puede escribir
   */
  public static void escribe(Collection<PaisAutor> paises,
      Path fichero) throws IOException {
    Path absoluto = fichero.toAbsolutePath();
    Files.createDirectories(absoluto.getParent());
    Path temporal = absoluto.resolveSibling(absoluto.getFileName() + ".tmp");
    try (OutputStream salida = Files.newOutputStream(temporal)) {
      escribe(paises, salida);
    }
    Files.move(temporal, absoluto, StandardCopyOption.REPLACE_EXISTING);
  }

  private static String limpia(String valor) {
    return valor == null ? "" : valor.replaceAll("[\\t\\r\\n]", " ");
  }

  private static String nuloSiVacio(String valor) {
    return valor.isEmpty() ? null : valor;
  }
}
